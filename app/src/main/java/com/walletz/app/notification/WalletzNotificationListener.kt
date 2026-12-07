package com.walletz.app.notification

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.runtime.Immutable
import com.walletz.app.data.CategoryCatalog
import com.walletz.app.data.MerchantMemoryStore
import com.walletz.app.util.CurrencyUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

@Immutable
data class PendingDraft(
    val id: String,
    val title: String,
    val amount: Long,
    val type: String,
    val category: String,
    val walletSource: String,
    val timestamp: Long,
    val rawSourceApp: String = ""
)

/**
 * Local offline store for transaction drafts captured from e-wallet & bank notifications.
 */
object PendingDraftStore {
    private const val PREFS_NAME = "walletz_pending_drafts"
    private const val KEY_DRAFTS_JSON = "drafts_json"
    private const val MAX_DRAFTS = 12
    private const val DEDUP_WINDOW_MS = 60_000L

    private val _drafts = MutableStateFlow<List<PendingDraft>>(emptyList())
    val drafts: StateFlow<List<PendingDraft>> = _drafts.asStateFlow()

    @Volatile
    private var loaded = false

    fun load(context: Context) {
        if (loaded) return
        reload(context)
    }

    fun reload(context: Context) {
        synchronized(this) {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString(KEY_DRAFTS_JSON, null)
            _drafts.value = parseJson(raw)
            loaded = true
        }
    }

    fun addDraft(context: Context, draft: PendingDraft) {
        load(context)
        synchronized(this) {
            val current = _drafts.value
            val isDuplicate = current.any { existing ->
                existing.amount == draft.amount &&
                    existing.type == draft.type &&
                    existing.walletSource.equals(draft.walletSource, ignoreCase = true) &&
                    kotlin.math.abs(existing.timestamp - draft.timestamp) <= DEDUP_WINDOW_MS
            }
            if (isDuplicate) return
            val updated = (listOf(draft) + current).take(MAX_DRAFTS)
            _drafts.value = updated
            persist(context, updated)
        }
    }

    fun removeDraft(context: Context, draftId: String) {
        load(context)
        synchronized(this) {
            val updated = _drafts.value.filterNot { it.id == draftId }
            _drafts.value = updated
            persist(context, updated)
        }
    }

    fun clearAll(context: Context) {
        load(context)
        synchronized(this) {
            _drafts.value = emptyList()
            persist(context, emptyList())
        }
    }

    fun isNotificationAccessEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ).orEmpty()
        if (enabled.isBlank()) return false
        val expected = ComponentName(context, WalletzNotificationListener::class.java).flattenToString()
        val shortExpected = ComponentName(context, WalletzNotificationListener::class.java).flattenToShortString()
        return enabled.split(':').any { entry ->
            entry.equals(expected, ignoreCase = true) ||
                entry.equals(shortExpected, ignoreCase = true) ||
                entry.contains(WalletzNotificationListener::class.java.name, ignoreCase = true)
        }
    }

    private fun persist(context: Context, list: List<PendingDraft>) {
        val arr = JSONArray()
        for (d in list) {
            val obj = JSONObject()
            obj.put("id", d.id)
            obj.put("title", d.title)
            obj.put("amount", d.amount)
            obj.put("type", d.type)
            obj.put("category", d.category)
            obj.put("walletSource", d.walletSource)
            obj.put("timestamp", d.timestamp)
            obj.put("rawSourceApp", d.rawSourceApp)
            arr.put(obj)
        }
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_DRAFTS_JSON, arr.toString()).apply()
    }

    private fun parseJson(raw: String?): List<PendingDraft> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val title = obj.optString("title").takeIf { it.isNotBlank() } ?: continue
                    val amount = obj.optLong("amount", 0L)
                    if (amount <= 0L) continue
                    add(
                        PendingDraft(
                            id = id,
                            title = title,
                            amount = amount,
                            type = obj.optString("type", CategoryCatalog.TYPE_EXPENSE),
                            category = obj.optString("category", "Other"),
                            walletSource = obj.optString("walletSource", CategoryCatalog.WALLET_TUNAI),
                            timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                            rawSourceApp = obj.optString("rawSourceApp", "")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}

/**
 * 100% offline NotificationListenerService that parses local Indonesian e-wallet & bank
 * transaction notifications (ShopeePay standalone & Shopee, GoPay standalone & Gojek, OVO, DANA,
 * BCA, Mandiri, BRI, BNI, Jago, SeaBank, Blu, etc.) into 1-tap pending drafts.
 */
class WalletzNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName?.lowercase() ?: return
        val walletName = resolveWalletForPackage(pkg) ?: return

        val extras = sbn.notification?.extras ?: return
        val notifTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val plainText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
        val textLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.joinToString(" ") { it.toString().trim() }
            .orEmpty()

        val notifText = listOf(bigText, plainText, textLines, subText)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" ")

        val combined = "$notifTitle $notifText".trim()
        if (combined.length < 5) return

        val parsed = parseNotification(
            context = applicationContext,
            walletName = walletName,
            notifTitle = notifTitle,
            notifText = notifText,
            timestamp = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis()
        ) ?: return

        PendingDraftStore.addDraft(applicationContext, parsed)
    }

    companion object {
        private val SUPPORTED_PACKAGES: Map<String, String> = mapOf(
            "com.shopee.id" to CategoryCatalog.WALLET_SHOPEEPAY,
            "com.shopeepay.id" to CategoryCatalog.WALLET_SHOPEEPAY,
            "com.airpay.indonesia" to CategoryCatalog.WALLET_SHOPEEPAY,
            "ovo.id" to CategoryCatalog.WALLET_OVO,
            "com.gojek.app" to "GoPay",
            "com.gojek.gopay" to "GoPay",
            "id.dana" to "DANA",
            "com.telkom.mwallet" to "LinkAja",
            "com.bca" to "BCA",
            "com.bca.mybca.omni.android" to "BCA",
            "id.bmri.livin" to "Mandiri",
            "id.co.bri.brimo" to "BRI",
            "src.com.bni" to "BNI",
            "id.bni.wondr" to "BNI",
            "com.jago.digitalbanking" to "Jago",
            "id.co.bankbkemobile.digitalbank" to "SeaBank",
            "com.bcadigital.blu" to "Blu",
            "co.id.bankbsi.superapp" to "BSI",
            "com.bsi.mobile" to "BSI",
            "com.cimbniaga.octo" to "CIMB"
        )

        private fun resolveWalletForPackage(pkgLower: String): String? {
            SUPPORTED_PACKAGES[pkgLower]?.let { return it }
            return when {
                pkgLower.contains("shopeepay") -> CategoryCatalog.WALLET_SHOPEEPAY
                pkgLower == "ovo.id" || pkgLower.startsWith("ovo.") || pkgLower.contains(".ovo") -> CategoryCatalog.WALLET_OVO
                pkgLower.contains("gopay") -> "GoPay"
                pkgLower.contains("dana") && pkgLower.startsWith("id.") -> "DANA"
                pkgLower.contains("livin") -> "Mandiri"
                pkgLower.contains("brimo") -> "BRI"
                pkgLower.contains("mybca") -> "BCA"
                pkgLower.contains("seabank") -> "SeaBank"
                else -> null
            }
        }

        private val AMOUNT_REGEX = Regex(
            "(?:Rp\\.?|IDR)\\s*([0-9]{1,3}(?:[.,][0-9]{3})+(?:[.,][0-9]{1,2})?|[0-9]{3,12})",
            RegexOption.IGNORE_CASE
        )

        private val MERCHANT_REGEX = Regex(
            "(?:\\bdi\\s+|\\bke\\s+|\\bat\\s+|\\bto\\s+|merchant\\s*[:\\-]\\s*)([\\p{L}\\p{N}&'.,\\- ]{2,36})",
            RegexOption.IGNORE_CASE
        )

        private val IGNORE_KEYWORDS = listOf(
            "otp", "kode verifikasi", "verification code", "jangan berikan",
            "promo", "diskon", "voucher", "gratis ongkir", "klaim sekarang",
            "menangkan", "cashback hingga", "yuk belanja", "flash sale",
            "jatuh tempo", "pengingat", "reminder", "tawaran", "spin", "koin"
        )

        private val INCOME_KEYWORDS = listOf(
            "diterima", "terima dana", "menerima", "dana masuk", "uang masuk", "saldo masuk",
            "saldo bertambah", "bertambah", "transfer masuk", "top up berhasil", "top-up berhasil",
            "isi saldo berhasil", "isi saldo", "berhasil menerima", "received", "credited",
            "incoming transfer", "pengembalian dana", "refund berhasil"
        )

        private val EXPENSE_KEYWORDS = listOf(
            "bayar", "membayar", "pembayaran", "dibayar", "transaksi", "qris", "beli",
            "pembelian", "transfer berhasil", "berhasil transfer", "berhasil dikirim",
            "berhasil ditransfer", "transfer ke", "kirim ke", "terpotong", "uang keluar",
            "debit", "paid", "payment", "purchase", "keluar", "berhasil ke"
        )

        internal fun parseNotification(
            context: Context,
            walletName: String,
            notifTitle: String,
            notifText: String,
            timestamp: Long
        ): PendingDraft? {
            val combined = "$notifTitle $notifText".trim()
            val lower = combined.lowercase()

            val isIncome = INCOME_KEYWORDS.any { lower.contains(it) }
            val isExpense = EXPENSE_KEYWORDS.any { lower.contains(it) }
            if (!isIncome && !isExpense) return null
            if (IGNORE_KEYWORDS.any { lower.contains(it) }) return null

            val amountMatch = AMOUNT_REGEX.find(combined) ?: return null
            val rawAmount = amountMatch.groupValues.getOrNull(1)?.trim().orEmpty()
            val parsedAmount = CurrencyUtils.parseAmount(rawAmount)
            if (parsedAmount < 500L || parsedAmount > 500_000_000L) return null

            val txType = if (isIncome && !lower.contains("qris") && !lower.contains("pembayaran") && !lower.contains("membayar")) {
                CategoryCatalog.TYPE_INCOME
            } else {
                CategoryCatalog.TYPE_EXPENSE
            }

            val merchant = extractMerchant(notifTitle, notifText, walletName, lower)
            val learned = MerchantMemoryStore.lookup(context, merchant, txType)
            val category = learned?.category
                ?: CategoryCatalog.suggestCategoryForTitle(merchant, txType)
                ?: "Other"
            val resolvedWallet = learned?.walletSource ?: walletName

            return PendingDraft(
                id = UUID.randomUUID().toString(),
                title = merchant,
                amount = parsedAmount,
                type = txType,
                category = category,
                walletSource = resolvedWallet,
                timestamp = timestamp,
                rawSourceApp = walletName
            )
        }

        private fun extractMerchant(
            notifTitle: String,
            notifText: String,
            walletName: String,
            lowerCombined: String
        ): String {
            val match = MERCHANT_REGEX.find(notifText) ?: MERCHANT_REGEX.find(notifTitle)
            if (match != null) {
                val raw = match.groupValues[1]
                    .split(Regex("\\s+(?:sebesar|senilai|dengan|pada|tanggal|menggunakan|via|rp|idr)\\b", RegexOption.IGNORE_CASE))
                    .firstOrNull()
                    ?.trim(' ', '.', ',', '-', ':', ';')
                    .orEmpty()
                if (raw.length >= 2) {
                    return CategoryCatalog.takeSafe(raw, 40)
                }
            }
            if (lowerCombined.contains("qris")) {
                return "QRIS $walletName"
            }
            val cleanTitle = notifTitle.trim()
            if (cleanTitle.length in 3..40 && !cleanTitle.equals(walletName, ignoreCase = true)) {
                return cleanTitle
            }
            return "$walletName Transaction"
        }
    }
}
