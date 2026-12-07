package com.walletz.app.util

import android.content.Context
import com.walletz.app.data.CategoryCatalog
import com.walletz.app.data.MerchantMemoryStore
import com.walletz.app.data.entity.PocketEntity
import kotlin.math.roundToLong

/**
 * 100% offline natural-language one-line transaction parser.
 * Examples:
 * - "Kopi kenangan 28k shopeepay" -> EXPENSE, 28_000, ShopeePay, "Kopi Kenangan"
 * - "Bensin 50rb cash" -> EXPENSE, 50_000, Cash, "Bensin"
 * - "+Gaji 5.5jt bca" -> INCOME, 5_500_000, BCA, "Gaji"
 * - "masuk freelance 1,2jt ovo" -> INCOME, 1_200_000, OVO, "Freelance"
 */
object NaturalTxParser {

    data class ParsedNaturalTx(
        val title: String,
        val amount: Long,
        val type: String,
        val walletSource: String,
        val category: String
    )

    private val AMOUNT_TOKEN_REGEX = Regex(
        "^(?:[Rr][Pp]\\.?\\s*)?([0-9]+(?:[.,][0-9]+)*)(k|rb|ribu|jt|juta|m)?$",
        RegexOption.IGNORE_CASE
    )

    private val INCOME_CUES = setOf(
        "gaji", "salary", "masuk", "terima", "bonus", "thr",
        "freelance", "beasiswa", "dividen", "cashback", "hadiah",
        "uang saku", "allowance", "kiriman", "income", "pemasukan"
    )

    private val WALLET_ALIASES: Map<String, String> = mapOf(
        "cash" to CategoryCatalog.WALLET_TUNAI,
        "tunai" to CategoryCatalog.WALLET_TUNAI,
        "spay" to CategoryCatalog.WALLET_SHOPEEPAY,
        "shopeepay" to CategoryCatalog.WALLET_SHOPEEPAY,
        "shopee" to CategoryCatalog.WALLET_SHOPEEPAY,
        "ovo" to CategoryCatalog.WALLET_OVO,
        "gopay" to "GoPay",
        "dana" to "DANA",
        "bca" to "BCA",
        "bri" to "BRI",
        "brimo" to "BRI",
        "mandiri" to "Mandiri",
        "livin" to "Mandiri",
        "bni" to "BNI",
        "seabank" to "SeaBank",
        "jago" to "Jago",
        "blu" to "Blu",
        "tabungan" to "Savings",
        "savings" to "Savings",
        "darurat" to "Emergency",
        "emergency" to "Emergency"
    )

    fun parse(
        context: Context,
        rawInput: String,
        activePockets: List<PocketEntity>,
        defaultWallet: String
    ): ParsedNaturalTx? {
        val trimmed = rawInput.trim()
        if (trimmed.length < 3) return null

        val explicitIncome = trimmed.startsWith("+")
        val cleanedInput = trimmed.removePrefix("+").removePrefix("-").trim()
        val rawTokens = cleanedInput.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (rawTokens.isEmpty()) return null

        var detectedAmount: Long? = null
        var amountTokenIdx = -1
        for (i in rawTokens.indices) {
            val parsed = parseAmountToken(rawTokens[i])
            if (parsed != null && parsed > 0L) {
                detectedAmount = parsed
                amountTokenIdx = i
                break
            }
        }
        val finalAmount = detectedAmount ?: return null

        // Detect pocket/wallet from tokens (preferring exact match to activePockets)
        var detectedWallet: String? = null
        var walletTokenIdx = -1
        for (i in rawTokens.indices.reversed()) {
            if (i == amountTokenIdx) continue
            val lower = rawTokens[i].lowercase().trim(',', '.', ';', ':')
            val activeDirect = activePockets.firstOrNull {
                it.name.equals(lower, ignoreCase = true)
            }?.name
            if (activeDirect != null) {
                detectedWallet = activeDirect
                walletTokenIdx = i
                break
            }
            val alias = WALLET_ALIASES[lower]
            if (alias != null) {
                val matchedActive = activePockets.firstOrNull {
                    it.name.equals(alias, ignoreCase = true)
                }?.name
                if (matchedActive != null) {
                    detectedWallet = matchedActive
                    walletTokenIdx = i
                    break
                }
            }
        }

        // Remaining tokens form title
        val titleTokens = rawTokens.filterIndexed { idx, _ ->
            idx != amountTokenIdx && idx != walletTokenIdx
        }
        val lowerAll = cleanedInput.lowercase()
        val isIncome = explicitIncome ||
            titleTokens.any { it.lowercase() in INCOME_CUES } ||
            INCOME_CUES.any { it.contains(' ') && lowerAll.contains(it) }

        val txType = if (isIncome) CategoryCatalog.TYPE_INCOME else CategoryCatalog.TYPE_EXPENSE

        // Strip leading helper words like "masuk" or "beli" from display title if other words exist
        val cleanedTitleTokens = if (titleTokens.size > 1 && titleTokens.first().lowercase() in setOf("masuk", "beli", "bayar", "buat")) {
            titleTokens.drop(1)
        } else {
            titleTokens
        }
        val rawTitle = cleanedTitleTokens.joinToString(" ").trim()
        val title = if (rawTitle.isNotEmpty()) {
            rawTitle.split(" ").joinToString(" ") { word ->
                word.replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase() else ch.toString() }
            }
        } else {
            if (isIncome) "Income" else "Expense"
        }

        val learned = MerchantMemoryStore.lookup(context, title, txType)
        val resolvedWallet = detectedWallet
            ?: learned?.walletSource?.takeIf { lw -> activePockets.any { it.name.equals(lw, ignoreCase = true) } }
            ?: defaultWallet

        val availableCategories = CategoryCatalog.categoriesForType(txType)
        val resolvedCategory = (
            learned?.category
                ?: CategoryCatalog.suggestCategoryForTitle(title, txType)
                ?: "Other"
            ).takeIf { it in availableCategories } ?: "Other"

        return ParsedNaturalTx(
            title = CategoryCatalog.takeSafe(title, 48),
            amount = finalAmount,
            type = txType,
            walletSource = resolvedWallet,
            category = resolvedCategory
        )
    }

    private fun parseAmountToken(token: String): Long? {
        val cleaned = token.trim(',', ';', ':')
        val match = AMOUNT_TOKEN_REGEX.matchEntire(cleaned) ?: return null
        val numStr = match.groupValues[1]
        val suffix = match.groupValues[2].lowercase()

        if (suffix.isEmpty()) {
            // Require at least 3 digits or grouping separator so "2" in "kopi 2 gelas" isn't mistaken for Rp 2
            val digitsOnly = numStr.replace(".", "").replace(",", "")
            if (digitsOnly.length < 3) return null
            return CurrencyUtils.parseAmount(numStr).takeIf { it in 100L..1_000_000_000_000L }
        }

        val multiplier = when (suffix) {
            "k", "rb", "ribu" -> 1_000.0
            "jt", "juta", "m" -> 1_000_000.0
            else -> return null
        }
        val normalized = numStr.replace(",", ".")
        val base = normalized.toDoubleOrNull() ?: return null
        val result = (base * multiplier).roundToLong()
        return result.takeIf { it in 100L..1_000_000_000_000L }
    }
}
