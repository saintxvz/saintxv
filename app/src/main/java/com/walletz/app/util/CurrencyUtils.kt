package com.walletz.app.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import kotlin.math.abs

object CurrencyUtils {
    private val symbols = DecimalFormatSymbols().apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    }
    // DecimalFormat tidak thread-safe; laporan DOCX memformat angka dari Dispatchers.IO sementara UI thread
    // juga memformat. Satu instance per thread.
    // (ThreadLocal.withInitial baru ada di API 26, minSdk proyek ini 24, jadi pakai subclass.)
    private val formatterLocal: ThreadLocal<DecimalFormat> = object : ThreadLocal<DecimalFormat>() {
        override fun initialValue(): DecimalFormat = DecimalFormat("#,###", symbols)
    }

    sealed class ParseResult {
        data class Success(val amount: Long) : ParseResult()
        object Empty : ParseResult()
        object Overflow : ParseResult()
        object Invalid : ParseResult()
    }

    fun formatRupiah(amount: Long): String {
        val absVal = if (amount == Long.MIN_VALUE) Long.MAX_VALUE else abs(amount)
        val formatted = formatterLocal.get()!!.format(absVal)
        return if (amount < 0) "-Rp $formatted" else "Rp $formatted"
    }

    fun formatSignedRupiah(amount: Long, isIncome: Boolean): String {
        val absVal = if (amount == Long.MIN_VALUE) Long.MAX_VALUE else abs(amount)
        val formatted = formatterLocal.get()!!.format(absVal)
        return if (isIncome) "+Rp $formatted" else "-Rp $formatted"
    }

    fun formatPlainNumber(amount: Long): String {
        val absVal = if (amount == Long.MIN_VALUE) Long.MAX_VALUE else abs(amount)
        val formatted = formatterLocal.get()!!.format(absVal)
        return if (amount < 0) "-$formatted" else formatted
    }

    /** Digit maksimum yang diterima field nominal (batas simpan 1e15 = 16 digit). */
    const val MAX_AMOUNT_DIGITS = 16

    /**
     * Buang bagian pecahan dari [cleaned] (hanya berisi 0-9 . ,). Aturan: koma terakhir = pecahan
     * ("1.500,50"), atau titik/koma terakhir diikuti 1-2 digit tanpa titik pemisah ribuan sebelumnya
     * ("1500.50"). Koma/titik yang diikuti tepat 3 digit dianggap pemisah ribuan ("1,500"), bukan pecahan.
     * Dipakai bersama oleh parsing simpan dan paste di field agar hasilnya selalu sama.
     */
    fun stripDecimalFraction(cleaned: String): String {
        val lastComma = cleaned.lastIndexOf(',')
        val lastDot = cleaned.lastIndexOf('.')
        val lastSep = maxOf(lastComma, lastDot)
        if (lastSep < 0) return cleaned
        val decimals = cleaned.substring(lastSep + 1)
        val beforeSep = cleaned.substring(0, lastSep)
        val isLikelyDecimal = when {
            // Koma setelah titik: format "1.500,50" → koma selalu pecahan.
            // Wajib ada titik sebelumnya; tanpa titik ("1,500") biarkan jatuh ke aturan 3 digit.
            lastDot >= 0 && lastComma > lastDot -> true
            // Tepat 3 digit setelah separator tanpa titik lain sebelumnya: kemungkinan pemisah ribuan
            // ("1,500") bukan pecahan, jadi BUKAN desimal.
            decimals.length == 3 && !beforeSep.contains('.') && !beforeSep.contains(',') -> false
            // 1-2 digit tanpa titik sebelum separator: kemungkinan pecahan ("1500.50").
            decimals.length in 1..2 && !beforeSep.contains('.') -> true
            else -> false
        }
        return if (isLikelyDecimal) beforeSep else cleaned
    }

    fun parseAmountDetailed(input: String, allowNegative: Boolean = false): ParseResult {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return ParseResult.Empty

        // Hapus awalan Rp/rp dan spasi supaya "Rp -50.000" ter-parse dengan benar.
        val stripped = trimmed.replace(Regex("^[Rr][Pp]\\s*"), "").trim()
        val isNegative = stripped.startsWith("-")
        if (isNegative && !allowNegative) {
            return ParseResult.Invalid
        }

        var cleaned = stripped.replace(Regex("[^0-9.,]"), "")
        if (cleaned.isEmpty()) return ParseResult.Invalid

        cleaned = stripDecimalFraction(cleaned)

        val digits = cleaned.replace(Regex("[^0-9]"), "")
        if (digits.isEmpty()) return ParseResult.Invalid

        val parsed = digits.toLongOrNull() ?: return ParseResult.Overflow
        if (parsed > 1_000_000_000_000_000L) return ParseResult.Overflow

        val finalValue = if (isNegative) -parsed else parsed
        return ParseResult.Success(finalValue)
    }

    fun parseAmount(input: String, allowNegative: Boolean = false): Long {
        return when (val res = parseAmountDetailed(input, allowNegative)) {
            is ParseResult.Success -> res.amount
            else -> 0L
        }
    }
}
