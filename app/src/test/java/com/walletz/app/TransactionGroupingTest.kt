package com.walletz.app

import com.walletz.app.data.CategoryCatalog
import com.walletz.app.data.entity.TransactionEntity
import com.walletz.app.util.buildSevenDaySpendingSeries
import com.walletz.app.util.dayStartMillis
import com.walletz.app.util.groupTransactionsByDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class TransactionGroupingTest {

    private fun timestampAt(year: Int, month: Int, day: Int, hour: Int, minute: Int, second: Int = 0, millis: Int = 0): Long {
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, second)
            set(Calendar.MILLISECOND, millis)
        }.timeInMillis
    }

    private fun tx(
        id: Long,
        timestamp: Long,
        amount: Long = 10_000L,
        type: String = CategoryCatalog.TYPE_EXPENSE,
        category: String = "Food & Drinks"
    ) = TransactionEntity(
        id = id,
        title = "Tx $id",
        amount = amount,
        type = type,
        category = category,
        timestamp = timestamp
    )

    // --- Grouping ---

    @Test
    fun groupTransactionsByDay_emptyList_returnsEmpty() {
        assertTrue(groupTransactionsByDay(emptyList()).isEmpty())
    }

    @Test
    fun groupTransactionsByDay_singleDay_groupsTogether() {
        val day = timestampAt(2026, Calendar.DECEMBER, 5, 0, 0, 0, 0)
        val t1 = tx(1L, timestampAt(2026, Calendar.DECEMBER, 5, 18, 30))
        val t2 = tx(2L, timestampAt(2026, Calendar.DECEMBER, 5, 9, 15))

        val groups = groupTransactionsByDay(listOf(t1, t2))

        assertEquals(1, groups.size)
        assertEquals(day, groups[0].dayStart)
        assertEquals(listOf(t1, t2), groups[0].items)
    }

    @Test
    fun groupTransactionsByDay_midnightAndEndOfDay_stayInSameDayAndPreserveDescOrder() {
        val day5Start = timestampAt(2026, Calendar.DECEMBER, 5, 0, 0, 0, 0)
        val day4Start = timestampAt(2026, Calendar.DECEMBER, 4, 0, 0, 0, 0)

        val tEndOfDay5 = tx(1L, timestampAt(2026, Calendar.DECEMBER, 5, 23, 59, 59, 999))
        val tNoonDay5 = tx(2L, timestampAt(2026, Calendar.DECEMBER, 5, 12, 0, 0, 0))
        val tMidnightDay5 = tx(3L, timestampAt(2026, Calendar.DECEMBER, 5, 0, 0, 0, 0))
        val tEndOfDay4 = tx(4L, timestampAt(2026, Calendar.DECEMBER, 4, 23, 59, 59, 999))

        val groups = groupTransactionsByDay(listOf(tEndOfDay5, tNoonDay5, tMidnightDay5, tEndOfDay4))

        assertEquals(2, groups.size)
        assertEquals(day5Start, groups[0].dayStart)
        assertEquals(listOf(tEndOfDay5, tNoonDay5, tMidnightDay5), groups[0].items)
        assertEquals(day4Start, groups[1].dayStart)
        assertEquals(listOf(tEndOfDay4), groups[1].items)
    }

    // --- Seven day spending series ---

    @Test
    fun buildSevenDaySpendingSeries_emptyOrNoExpenses_returnsAllZeroFractions() {
        val now = timestampAt(2026, Calendar.DECEMBER, 5, 14, 0)
        val incomeOnly = listOf(
            tx(1L, now, amount = 500_000L, type = CategoryCatalog.TYPE_INCOME, category = "Salary")
        )

        val emptySeries = buildSevenDaySpendingSeries(emptyList(), nowMillis = now)
        val incomeSeries = buildSevenDaySpendingSeries(incomeOnly, nowMillis = now)

        assertEquals(7, emptySeries.size)
        assertEquals(7, incomeSeries.size)
        emptySeries.forEach { day ->
            assertEquals(0f, day.fraction, 0.0001f)
            assertNull(day.topCategoryKey)
        }
        incomeSeries.forEach { day ->
            assertEquals(0f, day.fraction, 0.0001f)
            assertNull(day.topCategoryKey)
        }
    }

    @Test
    fun buildSevenDaySpendingSeries_normalizesFractionsPicksTopCategoryAndIgnoresIncome() {
        val now = timestampAt(2026, Calendar.DECEMBER, 10, 15, 0)
        val todayStart = dayStartMillis(now)

        // Hari ini (slot 6): total expense 100.000 (Transport 70.000, Food 30.000); income 999.000 diabaikan
        val todayExp1 = tx(1L, timestampAt(2026, Calendar.DECEMBER, 10, 10, 0), amount = 30_000L, category = "Food & Drinks")
        val todayExp2 = tx(2L, timestampAt(2026, Calendar.DECEMBER, 10, 11, 0), amount = 70_000L, category = "Transport")
        val todayIncome = tx(3L, timestampAt(2026, Calendar.DECEMBER, 10, 12, 0), amount = 999_000L, type = CategoryCatalog.TYPE_INCOME, category = "Salary")

        // 2 hari lalu (slot 4): total expense 50.000 (Bills)
        val twoDaysAgo = tx(4L, timestampAt(2026, Calendar.DECEMBER, 8, 9, 0), amount = 50_000L, category = "Bills")

        val series = buildSevenDaySpendingSeries(
            listOf(todayExp1, todayExp2, todayIncome, twoDaysAgo),
            nowMillis = now
        )

        assertEquals(7, series.size)
        assertEquals(todayStart, series[6].dayStart)
        assertEquals(1.0f, series[6].fraction, 0.0001f)
        assertEquals("Transport", series[6].topCategoryKey)

        assertEquals(0.5f, series[4].fraction, 0.0001f)
        assertEquals("Bills", series[4].topCategoryKey)

        // Hari tanpa pengeluaran tetap 0 dan null
        assertEquals(0f, series[0].fraction, 0.0001f)
        assertNull(series[0].topCategoryKey)
    }

    @Test
    fun buildSevenDaySpendingSeries_boundaryDay6Included_day7AndDay8Ignored() {
        val now = timestampAt(2026, Calendar.DECEMBER, 10, 12, 0)

        // Batas dalam jendela 7 hari (daysAgo == 6, yaitu 4 Desember 00:00:00.000): HARUS masuk di slot 0
        val day6Midnight = tx(1L, timestampAt(2026, Calendar.DECEMBER, 4, 0, 0, 0, 0), amount = 40_000L, category = "Food & Drinks")
        // Batas luar jendela 7 hari (daysAgo == 7, yaitu 3 Desember 23:59:59.999): HARUS diabaikan
        val day7EndOfDay = tx(2L, timestampAt(2026, Calendar.DECEMBER, 3, 23, 59, 59, 999), amount = 200_000L, category = "Shopping")
        // Lebih lama lagi (daysAgo == 8, yaitu 2 Desember): HARUS diabaikan oleh pre-filter
        val day8 = tx(3L, timestampAt(2026, Calendar.DECEMBER, 2, 12, 0), amount = 500_000L, category = "Bills")

        val series = buildSevenDaySpendingSeries(
            listOf(day6Midnight, day7EndOfDay, day8),
            nowMillis = now
        )

        assertEquals(7, series.size)
        assertEquals(1.0f, series[0].fraction, 0.0001f)
        assertEquals("Food & Drinks", series[0].topCategoryKey)
        for (i in 1..6) {
            assertEquals(0f, series[i].fraction, 0.0001f)
            assertNull(series[i].topCategoryKey)
        }
    }
}
