package com.walletz.app.util

import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateSyncUtils {
    private val enLocale = Locale.ENGLISH
    private val idLocale = Locale.Builder().setLanguage("in").setRegion("ID").build()

    @Volatile
    private var testLocaleOverride: Boolean? = null

    var activeIsIndonesian: Boolean
        get() = testLocaleOverride ?: Locale.getDefault().language.lowercase(Locale.ROOT).let { it == "in" || it == "id" }
        set(value) { testLocaleOverride = value }

    private fun displayLocale(): Locale = if (activeIsIndonesian) idLocale else enLocale

    enum class PeriodUnit {
        DAY,
        MONTH
    }

    fun nowMillis(): Long = System.currentTimeMillis()

    private val formattersLocal: ThreadLocal<HashMap<String, SimpleDateFormat>> =
        object : ThreadLocal<HashMap<String, SimpleDateFormat>>() {
            override fun initialValue(): HashMap<String, SimpleDateFormat> = HashMap(8)
        }

    private val calendarLocal: ThreadLocal<Calendar> =
        object : ThreadLocal<Calendar>() {
            override fun initialValue(): Calendar = Calendar.getInstance()
        }

    private fun cachedFormat(pattern: String, locale: Locale, millis: Long): String {
        val key = "$pattern|${locale.toLanguageTag()}"
        val map = formattersLocal.get()!!
        val sdf = map[key] ?: SimpleDateFormat(pattern, locale).also { map[key] = it }
        return sdf.format(Date(millis))
    }

    private fun isSameYearAsNow(millis: Long): Boolean {
        val cal = calendarLocal.get()!!
        cal.timeInMillis = nowMillis()
        val nowYear = cal.get(Calendar.YEAR)
        cal.timeInMillis = millis
        return cal.get(Calendar.YEAR) == nowYear
    }

    fun formatHeaderDate(millis: Long): String =
        cachedFormat("EEE, d MMM", displayLocale(), millis)

    fun formatGroupHeaderDate(millis: Long): String {
        val pattern = if (isSameYearAsNow(millis)) "EEE, d MMM" else "EEE, d MMM yyyy"
        return cachedFormat(pattern, displayLocale(), millis)
    }

    fun formatMonthLabel(millis: Long): String = formatMonthLabel(millis, activeIsIndonesian)

    fun formatMonthLabel(millis: Long, isIndonesian: Boolean): String =
        cachedFormat("MMMM yyyy", if (isIndonesian) idLocale else enLocale, millis)

    fun formatShortMonthLabel(millis: Long): String = formatShortMonthLabel(millis, activeIsIndonesian)

    fun formatShortMonthLabel(millis: Long, isIndonesian: Boolean): String =
        cachedFormat("MMM yyyy", if (isIndonesian) idLocale else enLocale, millis)

    fun formatTransactionDate(millis: Long): String =
        cachedFormat("dd MMM yyyy • HH:mm", displayLocale(), millis)

    /** Time only for transaction rows already grouped under a date header. */
    fun formatTimeOnly(millis: Long): String =
        cachedFormat("HH:mm", displayLocale(), millis)

    fun formatCompactTransactionDate(millis: Long): String {
        val pattern = if (isSameYearAsNow(millis)) "dd MMM, HH:mm" else "dd MMM yy, HH:mm"
        return cachedFormat(pattern, displayLocale(), millis)
    }

    /** Apple Wallet-style row date: Today / Yesterday / "4 Dec" (without time). */
    fun formatRelativeOrShortDate(millis: Long, isIndonesian: Boolean = activeIsIndonesian): String {
        val now = nowMillis()
        val todayStart = dayStartMillis(now)
        val yesterdayStart = dayStartMillis(todayStart - 1L)
        val targetStart = dayStartMillis(millis)
        return when (targetStart) {
            todayStart -> if (isIndonesian) "Hari Ini" else "Today"
            yesterdayStart -> if (isIndonesian) "Kemarin" else "Yesterday"
            else -> {
                val pattern = if (isSameYearAsNow(millis)) "d MMM" else "d MMM yy"
                cachedFormat(pattern, if (isIndonesian) idLocale else enLocale, millis)
            }
        }
    }


    /** Varian eksplisit (tidak bergantung flag global) untuk dokumen yang bahasanya ditentukan pemanggil. */
    fun formatDateOnly(millis: Long, isIndonesian: Boolean): String =
        cachedFormat("dd MMM yyyy", if (isIndonesian) idLocale else enLocale, millis)

    /** Format ekspor CSV: ISO-8601 dengan milidetik dan offset zona waktu (mis. 2026-11-19T14:30:00.123+07:00). */
    private const val CSV_TIMESTAMP_PATTERN = "yyyy-MM-dd'T'HH:mm:ss.SSSXXX"

    /** Format CSV lama (tanpa zona waktu dan milidetik). Hanya dibaca saat impor. */
    private const val LEGACY_CSV_TIMESTAMP_PATTERN = "yyyy-MM-dd HH:mm:ss"

    fun formatCsvTimestamp(millis: Long): String {
        val sdf = SimpleDateFormat(CSV_TIMESTAMP_PATTERN, Locale.US)
        return sdf.format(Date(millis))
    }

    /**
     * Strict timestamp parser for CSV import (T13).
     * Mencoba format baru (dengan offset zona waktu) lebih dulu, lalu format lama sebagai fallback;
     * format lama dibaca di zona waktu perangkat seperti sebelumnya.
     * Returns null when malformed or blank instead of silently substituting current time.
     */
    fun parseCsvTimestampStrict(str: String): Long? {
        val trimmed = str.trim()
        if (trimmed.isEmpty()) return null
        return parseStrict(trimmed, CSV_TIMESTAMP_PATTERN)
            ?: parseStrict(trimmed, LEGACY_CSV_TIMESTAMP_PATTERN)
    }

    /** Tahun terkecil yang diterima impor CSV; "26-11-19" (tahun 26 M) hampir pasti salah format. */
    private const val MIN_CSV_YEAR = 1000

    private fun parseStrict(text: String, pattern: String): Long? {
        return try {
            val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                isLenient = false
            }
            val pos = ParsePosition(0)
            val date = sdf.parse(text, pos) ?: return null
            // parse(String, ParsePosition) berhenti di teks sisa tanpa error: wajib habis terbaca.
            if (pos.errorIndex >= 0 || pos.index != text.length) return null
            val year = Calendar.getInstance().apply { time = date }.get(Calendar.YEAR)
            if (year < MIN_CSV_YEAR) return null
            date.time
        } catch (ignored: Exception) {
            null
        }
    }

    fun parseCsvTimestamp(str: String): Long {
        return parseCsvTimestampStrict(str) ?: nowMillis()
    }

    /**
     * Returns half-open interval from startInclusive up to endExclusive.
     */
    fun getPeriodBounds(anchorMillis: Long, unit: PeriodUnit): Pair<Long, Long> {
        val startCal = Calendar.getInstance().apply {
            timeInMillis = anchorMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (unit == PeriodUnit.MONTH) {
                set(Calendar.DAY_OF_MONTH, 1)
            }
        }
        val endCal = (startCal.clone() as Calendar).apply {
            when (unit) {
                PeriodUnit.DAY -> add(Calendar.DAY_OF_MONTH, 1)
                PeriodUnit.MONTH -> add(Calendar.MONTH, 1)
            }
        }
        return Pair(startCal.timeInMillis, endCal.timeInMillis)
    }

    fun getDayBounds(year: Int, month: Int, dayOfMonth: Int): Pair<Long, Long> {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, dayOfMonth)
        }
        return getPeriodBounds(cal.timeInMillis, PeriodUnit.DAY)
    }

    fun getMonthBounds(year: Int, month: Int): Pair<Long, Long> {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return getPeriodBounds(cal.timeInMillis, PeriodUnit.MONTH)
    }
}
