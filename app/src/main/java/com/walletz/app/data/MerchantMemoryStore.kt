package com.walletz.app.data

import android.content.Context

/**
 * Offline auto-learning merchant memory backed by SharedPreferences.
 * Learns `normalizedTitle + txType -> (category, walletSource)` every time the user saves a
 * transaction, so repeated merchants auto-fill category & pocket with higher priority than
 * static keyword rules.
 */
object MerchantMemoryStore {
    private const val PREFS_NAME = "walletz_merchant_memory"
    private const val KEY_PREFIX = "m_"
    private const val MAX_ENTRIES = 200

    data class LearnedMerchant(
        val category: String,
        val walletSource: String
    )

    private fun normalizeTitle(raw: String): String =
        raw.trim()
            .lowercase()
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    fun learn(
        context: Context,
        title: String,
        type: String,
        category: String,
        walletSource: String
    ) {
        if (type == CategoryCatalog.TYPE_TRANSFER) return
        val normCategory = CategoryCatalog.normalizeCategory(category)
        if (normCategory == CategoryCatalog.CATEGORY_ADJUSTMENT || normCategory == CategoryCatalog.CATEGORY_TRANSFER) return
        val normTitle = normalizeTitle(title)
        if (normTitle.length < 2) return
        val normWallet = CategoryCatalog.normalizeWalletSource(walletSource)

        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = "$KEY_PREFIX$type|$normTitle"
        val now = System.currentTimeMillis()
        val encoded = "$normCategory|$normWallet|$now"

        val editor = prefs.edit().putString(key, encoded)
        // Evict oldest entries if store exceeds MAX_ENTRIES
        val all = prefs.all
        if (all.size >= MAX_ENTRIES) {
            val oldestKeys = all.entries
                .filter { it.key.startsWith(KEY_PREFIX) && it.key != key }
                .mapNotNull { entry ->
                    val ts = (entry.value as? String)?.substringAfterLast('|')?.toLongOrNull() ?: 0L
                    entry.key to ts
                }
                .sortedBy { it.second }
                .take((all.size - MAX_ENTRIES) + 16)
            for ((oldKey, _) in oldestKeys) {
                editor.remove(oldKey)
            }
        }
        editor.apply()
    }

    fun lookup(context: Context, title: String, type: String): LearnedMerchant? {
        if (type == CategoryCatalog.TYPE_TRANSFER) return null
        val normTitle = normalizeTitle(title)
        if (normTitle.length < 2) return null

        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val exactKey = "$KEY_PREFIX$type|$normTitle"
        prefs.getString(exactKey, null)?.let { parseEntry(it) }?.let { return it }

        // Fallback: longest learned merchant title contained as a word/prefix match inside normTitle
        val typePrefix = "$KEY_PREFIX$type|"
        var bestMatch: Pair<Int, LearnedMerchant>? = null
        for ((k, v) in prefs.all) {
            if (!k.startsWith(typePrefix)) continue
            val rawVal = v as? String ?: continue
            val learnedTitle = k.removePrefix(typePrefix)
            if (learnedTitle.length < 3) continue
            val matches = normTitle.startsWith(learnedTitle) ||
                normTitle.contains(" $learnedTitle") ||
                (normTitle.length >= 4 && learnedTitle.startsWith(normTitle))
            if (matches) {
                val parsed = parseEntry(rawVal) ?: continue
                val score = learnedTitle.length
                if (bestMatch == null || score > bestMatch.first) {
                    bestMatch = score to parsed
                }
            }
        }
        return bestMatch?.second
    }

    private fun parseEntry(raw: String): LearnedMerchant? {
        val parts = raw.split('|')
        if (parts.size < 2) return null
        val category = parts[0].trim()
        val wallet = parts[1].trim()
        if (category.isEmpty() || wallet.isEmpty()) return null
        return LearnedMerchant(category = category, walletSource = wallet)
    }
}
