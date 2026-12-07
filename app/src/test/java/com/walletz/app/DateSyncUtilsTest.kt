package com.walletz.app

import com.walletz.app.util.DateSyncUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class DateSyncUtilsTest {

    @Test
    fun getDayBounds_returnsHalfOpen24HourInterval() {
        val (start, endExclusive) = DateSyncUtils.getDayBounds(2026, Calendar.NOVEMBER, 19)
        assertEquals(24L * 3600L * 1000L, endExclusive - start)
    }

    @Test
    fun getMonthBounds_handlesDecemberYearRollover() {
        val (start, endExclusive) = DateSyncUtils.getMonthBounds(2026, Calendar.DECEMBER)
        val expectedNextYearStart = Calendar.getInstance().apply {
            set(2027, Calendar.JANUARY, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        assertEquals(expectedNextYearStart, endExclusive)
        assertEquals(31L * 24L * 3600L * 1000L, endExclusive - start)
    }

    @Test
    fun parseCsvTimestampStrict_rejectsMalformedTimestamps() {
        assertNull(DateSyncUtils.parseCsvTimestampStrict(""))
        assertNull(DateSyncUtils.parseCsvTimestampStrict("2026-99-99 25:00:00"))
        assertNull(DateSyncUtils.parseCsvTimestampStrict("invalid-date"))
        assertNotNull(DateSyncUtils.parseCsvTimestampStrict("2026-11-19 14:30:00"))
    }

    @Test
    fun parseCsvTimestampStrict_rejectsTrailingGarbageAndTinyYears() {
        assertNull(DateSyncUtils.parseCsvTimestampStrict("2026-11-19 14:30:00 garbage"))
        assertNull(DateSyncUtils.parseCsvTimestampStrict("2026-11-19 14:30:00Z"))
        assertNull(DateSyncUtils.parseCsvTimestampStrict("2026-11-19T14:30:00.123+07:00x"))
        assertNull(DateSyncUtils.parseCsvTimestampStrict("26-11-19 14:30:00"))
        assertNotNull(DateSyncUtils.parseCsvTimestampStrict("  2026-11-19 14:30:00  "))
        assertNotNull(DateSyncUtils.parseCsvTimestampStrict("2026-11-19T14:30:00.123+07:00"))
    }

    @Test
    fun csvTimestamp_roundTripsAcrossTimeZones() {
        val original = TimeZone.getDefault()
        try {
            val millis = 1_700_000_000_123L
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Jakarta"))
            val text = DateSyncUtils.formatCsvTimestamp(millis)
            assertTrue("offset zona waktu harus ikut tertulis: $text", text.endsWith("+07:00"))
            assertTrue("milidetik harus ikut tertulis: $text", text.contains(".123"))

            // Impor di perangkat lain dengan zona waktu berbeda: instan waktu identik sampai milidetik.
            TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"))
            assertEquals(millis, DateSyncUtils.parseCsvTimestampStrict(text))

            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            assertEquals(millis, DateSyncUtils.parseCsvTimestampStrict(text))
        } finally {
            TimeZone.setDefault(original)
        }
    }

    @Test
    fun csvTimestamp_stillImportsLegacyFormatInDeviceTimeZone() {
        val original = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Jakarta"))
            val expected = Calendar.getInstance().apply {
                clear()
                set(2026, Calendar.NOVEMBER, 19, 14, 30, 0)
            }.timeInMillis
            assertEquals(expected, DateSyncUtils.parseCsvTimestampStrict("2026-11-19 14:30:00"))
            // Format baru tetap ketat: tanggal/jam mustahil ditolak.
            assertNull(DateSyncUtils.parseCsvTimestampStrict("2026-13-40T25:00:00.000+07:00"))
        } finally {
            TimeZone.setDefault(original)
        }
    }
}
