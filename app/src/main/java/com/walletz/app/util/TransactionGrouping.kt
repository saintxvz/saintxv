package com.walletz.app.util

import androidx.compose.runtime.Immutable
import com.walletz.app.data.CategoryCatalog
import com.walletz.app.data.entity.TransactionEntity
import java.util.Calendar

@Immutable
data class TxDayGroup(
    val dayStart: Long,
    val items: List<TransactionEntity>
)

@Immutable
data class SevenDayFlowRaw(
    val dayStart: Long,
    val fraction: Float,
    val topCategoryKey: String?,
    val amount: Long = 0L
)

fun dayStartMillis(timestamp: Long, cal: Calendar = Calendar.getInstance()): Long {
    cal.timeInMillis = timestamp
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}

fun groupTransactionsByDay(
    txs: List<TransactionEntity>
): List<TxDayGroup> {
    if (txs.isEmpty()) return emptyList()
    val cal = Calendar.getInstance()
    val groups = ArrayList<TxDayGroup>()
    var currentStart = Long.MIN_VALUE
    var bucket = ArrayList<TransactionEntity>()

    fun flush() {
        if (bucket.isEmpty()) return
        groups.add(
            TxDayGroup(
                dayStart = currentStart,
                items = bucket
            )
        )
        bucket = ArrayList()
    }

    for (tx in txs) {
        val start = dayStartMillis(tx.timestamp, cal)
        if (start != currentStart) {
            flush()
            currentStart = start
        }
        bucket.add(tx)
    }
    flush()
    return groups
}

fun buildSevenDaySpendingSeries(
    txs: List<TransactionEntity>,
    nowMillis: Long = DateSyncUtils.nowMillis()
): List<SevenDayFlowRaw> {
    val cal = Calendar.getInstance()
    val todayStart = dayStartMillis(nowMillis, cal)
    val dayMs = 86_400_000L
    val minTimestamp = todayStart - 8 * dayMs
    val totals = LongArray(7)
    val catTotals = Array(7) { HashMap<String, Long>() }
    for (tx in txs) {
        if (tx.type != CategoryCatalog.TYPE_EXPENSE) continue
        if (tx.timestamp < minTimestamp) continue
        val txDay = dayStartMillis(tx.timestamp, cal)
        val daysAgo = ((todayStart - txDay) / dayMs).toInt()
        if (daysAgo in 0..6) {
            val slot = 6 - daysAgo
            totals[slot] += tx.amount
            val map = catTotals[slot]
            map[tx.category] = (map[tx.category] ?: 0L) + tx.amount
        }
    }
    val maxVal = totals.maxOrNull() ?: 0L
    return List(7) { idx ->
        val dayMillis = todayStart - (6 - idx) * dayMs
        val frac = if (maxVal <= 0L) 0f else (totals[idx].toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
        val topCatKey = catTotals[idx].maxByOrNull { it.value }?.key
        SevenDayFlowRaw(
            dayStart = dayMillis,
            fraction = frac,
            topCategoryKey = topCatKey,
            amount = totals[idx]
        )
    }
}
