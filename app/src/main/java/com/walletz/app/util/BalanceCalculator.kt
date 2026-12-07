package com.walletz.app.util

import androidx.compose.runtime.Immutable
import com.walletz.app.data.CategoryCatalog
import com.walletz.app.data.entity.TransactionEntity
import kotlin.math.abs
import kotlin.math.roundToInt

@Immutable
data class BalanceSummary(
    val balance: Long,
    val income: Long,
    val expense: Long
)

@Immutable
data class PocketBalance(
    val walletSource: String,
    val balance: Long,
    val income: Long,
    val expense: Long
)

@Immutable
data class PeriodBalances(
    val summary: BalanceSummary,
    val pockets: List<PocketBalance>
)

@Immutable
data class CategoryStat(
    val category: String,
    val totalAmount: Long,
    val percentage: Int
)

@Immutable
data class ExpenseRatioResult(
    val fraction: Float,
    val percentUsed: Int,
    val isOverIncome: Boolean,
    val isEmpty: Boolean
)

object BalanceCalculator {

    fun calculateSummary(transactions: List<TransactionEntity>): BalanceSummary {
        var balance = 0L
        var income = 0L
        var expense = 0L
        for (tx in transactions) {
            val isTransfer = tx.type == CategoryCatalog.TYPE_TRANSFER
            val isAdjustment = tx.category == CategoryCatalog.CATEGORY_ADJUSTMENT

            if (isTransfer) {
                balance += if (tx.isTransferOut) -tx.amount else tx.amount
            } else if (tx.type == CategoryCatalog.TYPE_INCOME) {
                balance += tx.amount
                if (!isAdjustment) {
                    income += tx.amount
                }
            } else {
                balance -= tx.amount
                if (!isAdjustment) {
                    expense += tx.amount
                }
            }
        }
        return BalanceSummary(
            balance = balance,
            income = income,
            expense = expense
        )
    }

    fun calculatePocketBalances(
        transactions: List<TransactionEntity>,
        configuredPockets: List<String> = CategoryCatalog.WALLET_SOURCES
    ): List<PocketBalance> {
        val groupedByLower = transactions.groupBy {
            CategoryCatalog.normalizeWalletSource(it.walletSource).lowercase()
        }
        val orderedNames = mutableListOf<String>()
        val seenLower = mutableSetOf<String>()

        for (pocketName in configuredPockets) {
            val norm = CategoryCatalog.normalizeWalletSource(pocketName)
            if (seenLower.add(norm.lowercase())) {
                orderedNames.add(norm)
            }
        }
        for (tx in transactions) {
            val norm = CategoryCatalog.normalizeWalletSource(tx.walletSource)
            if (seenLower.add(norm.lowercase())) {
                orderedNames.add(norm)
            }
        }

        return orderedNames.map { source ->
            val summary = calculateSummary(groupedByLower[source.lowercase()].orEmpty())
            PocketBalance(
                walletSource = source,
                balance = summary.balance,
                income = summary.income,
                expense = summary.expense
            )
        }
    }

    fun calculatePeriodBalances(
        periodTransactions: List<TransactionEntity>,
        openingTransactions: List<TransactionEntity>,
        configuredPockets: List<String> = CategoryCatalog.WALLET_SOURCES
    ): PeriodBalances {
        val allNames = buildList {
            addAll(configuredPockets)
            openingTransactions.forEach { add(it.walletSource) }
            periodTransactions.forEach { add(it.walletSource) }
        }
        val openingByWalletLower = calculatePocketBalances(openingTransactions, allNames)
            .associate { it.walletSource.lowercase() to it.balance }
        val summary = calculateSummary(periodTransactions).let {
            it.copy(balance = it.balance + openingByWalletLower.values.sum())
        }
        val pockets = calculatePocketBalances(periodTransactions, allNames).map {
            it.copy(balance = it.balance + (openingByWalletLower[it.walletSource.lowercase()] ?: 0L))
        }
        return PeriodBalances(summary = summary, pockets = pockets)
    }

    fun calculatePocketBalance(transactions: List<TransactionEntity>, walletSource: String): Long {
        val normalized = CategoryCatalog.normalizeWalletSource(walletSource)
        val pocketTxs = transactions.filter {
            CategoryCatalog.normalizeWalletSource(it.walletSource).equals(normalized, ignoreCase = true)
        }
        return calculateSummary(pocketTxs).balance
    }

    fun buildPocketAdjustmentTransactions(
        recordedPocketBalances: Map<String, Long>,
        targetPocketBalances: Map<String, Long>,
        defaultTitle: String,
        note: String,
        timestamp: Long,
        walletOrder: List<String> = targetPocketBalances.keys.toList()
    ): List<TransactionEntity> {
        val adjustments = mutableListOf<TransactionEntity>()
        val orderedKeys = buildList {
            addAll(walletOrder)
            targetPocketBalances.keys.forEach { key ->
                if (none { it.equals(key, ignoreCase = true) }) add(key)
            }
        }
        for (source in orderedKeys) {
            val targetEntry = targetPocketBalances.entries.firstOrNull { it.key.equals(source, ignoreCase = true) }
                ?: continue
            val target = targetEntry.value
            val recorded = recordedPocketBalances.entries
                .firstOrNull { it.key.equals(source, ignoreCase = true) }?.value ?: 0L
            val delta = target - recorded
            if (delta != 0L) {
                val canonicalSource = CategoryCatalog.normalizeWalletSource(targetEntry.key)
                adjustments.add(
                    TransactionEntity(
                        title = "$defaultTitle ($canonicalSource)",
                        amount = abs(delta),
                        type = if (delta > 0L) CategoryCatalog.TYPE_INCOME else CategoryCatalog.TYPE_EXPENSE,
                        category = CategoryCatalog.CATEGORY_ADJUSTMENT,
                        note = note,
                        timestamp = timestamp,
                        walletSource = canonicalSource
                    )
                )
            }
        }
        return adjustments
    }

    fun effectiveAvailableBalance(
        totalBalance: Long,
        existingTransaction: TransactionEntity? = null
    ): Long {
        if (existingTransaction == null) return totalBalance
        return when (existingTransaction.type) {
            CategoryCatalog.TYPE_TRANSFER -> if (existingTransaction.isTransferOut) {
                totalBalance + existingTransaction.amount
            } else {
                totalBalance
            }
            CategoryCatalog.TYPE_INCOME -> totalBalance - existingTransaction.amount
            else -> totalBalance + existingTransaction.amount
        }
    }

    /**
     * Saldo pocket yang tersedia untuk pengeluaran baru di [walletSource]. Transaksi lama yang sedang
     * diedit hanya ikut dikoreksi bila memengaruhi pocket tujuan:
     * - Tunggal (Expense/Income): dikoreksi hanya jika berada di pocket yang sama.
     * - Transfer: jika diubah menjadi pengeluaran, pocket asal transfer mendapat kembali dana keluar
     *   (+amount) dan pocket tujuan transfer kehilangan dana masuk (-amount).
     */
    fun effectiveAvailableForPocket(
        pocketBalance: Long,
        walletSource: String,
        existingTransaction: TransactionEntity? = null
    ): Long {
        if (existingTransaction == null) return pocketBalance
        val targetNorm = CategoryCatalog.normalizeWalletSource(walletSource)
        if (existingTransaction.type == CategoryCatalog.TYPE_TRANSFER) {
            val mainNorm = CategoryCatalog.normalizeWalletSource(existingTransaction.walletSource)
            val peerNorm = CategoryCatalog.normalizeWalletSource(existingTransaction.transferPeerWallet)
            val outWallet = if (existingTransaction.isTransferOut) mainNorm else peerNorm
            val inWallet = if (existingTransaction.isTransferOut) peerNorm else mainNorm
            return when {
                outWallet.isNotBlank() && outWallet.equals(targetNorm, ignoreCase = true) ->
                    pocketBalance + existingTransaction.amount
                inWallet.isNotBlank() && inWallet.equals(targetNorm, ignoreCase = true) ->
                    pocketBalance - existingTransaction.amount
                else -> pocketBalance
            }
        }
        val sameWallet = CategoryCatalog.normalizeWalletSource(existingTransaction.walletSource)
            .equals(targetNorm, ignoreCase = true)
        return effectiveAvailableBalance(pocketBalance, existingTransaction.takeIf { sameWallet })
    }

    /**
     * Mengembalikan (pocket, saldoSesudah) bila perubahan membuat saldo pocket menjadi negatif
     * DAN lebih buruk dari sebelumnya; null bila aman.
     *
     * [removed] = transaksi yang hilang/diganti, [added] = transaksi pengganti/baru. Syarat
     * `now < before` mencegah memblokir pengguna yang datanya memang sudah negatif sebelumnya.
     */
    fun findOverdraft(
        all: List<TransactionEntity>,
        removed: Collection<TransactionEntity>,
        added: Collection<TransactionEntity>
    ): Pair<String, Long>? {
        val removedIds = removed.filter { it.id > 0L }.map { it.id }.toSet()
        val after = all.filter { it.id !in removedIds } + added
        val wallets = (removed + added)
            .map { CategoryCatalog.normalizeWalletSource(it.walletSource) }
            .distinctBy { it.lowercase() }
        for (w in wallets) {
            val before = calculatePocketBalance(all, w)
            val now = calculatePocketBalance(after, w)
            if (now < 0L && now < before) return w to now
        }
        return null
    }

    fun isInsufficientBalance(
        totalBalance: Long,
        requiredAmount: Long,
        existingTransaction: TransactionEntity? = null
    ): Boolean {
        return effectiveAvailableBalance(totalBalance, existingTransaction) < requiredAmount
    }

    fun calculateExpenseBreakdown(transactions: List<TransactionEntity>): List<CategoryStat> {
        val expenses = transactions.filter {
            it.type == CategoryCatalog.TYPE_EXPENSE &&
                it.category != CategoryCatalog.CATEGORY_ADJUSTMENT
        }
        val totalExpense = expenses.sumOf { it.amount }
        if (totalExpense <= 0L) return emptyList()

        val grouped = expenses
            .groupBy { it.category }
            .map { (cat, list) -> cat to list.sumOf { it.amount } }
            .sortedByDescending { it.second }
        if (grouped.isEmpty()) return emptyList()

        val rawPcts = grouped.map { (_, sum) -> (sum * 100.0) / totalExpense }
        val rounded = rawPcts.map { it.roundToInt().coerceIn(1, 100) }.toMutableList()
        val diff = 100 - rounded.sum()
        if (diff != 0 && rounded.isNotEmpty()) {
            val adjusted = (rounded[0] + diff).coerceIn(1, 100)
            rounded[0] = adjusted
        }
        return grouped.mapIndexed { idx, (cat, sum) ->
            CategoryStat(category = cat, totalAmount = sum, percentage = rounded[idx])
        }
    }

    fun calculateExpenseRatio(income: Long, expense: Long): ExpenseRatioResult {
        if (income <= 0L && expense <= 0L) {
            return ExpenseRatioResult(fraction = 0f, percentUsed = 0, isOverIncome = false, isEmpty = true)
        }
        if (income <= 0L || expense > income) {
            val pct = if (income > 0L) ((expense * 100.0) / income).roundToInt().coerceAtLeast(101) else 100
            return ExpenseRatioResult(fraction = 1f, percentUsed = pct, isOverIncome = true, isEmpty = false)
        }
        val fraction = (expense.toDouble() / income.toDouble()).toFloat().coerceIn(0f, 1f)
        val pct = (fraction * 100f).roundToInt().coerceIn(0, 100)
        return ExpenseRatioResult(fraction = fraction, percentUsed = pct, isOverIncome = false, isEmpty = false)
    }
}
