package com.walletz.app

import com.walletz.app.data.CategoryCatalog
import com.walletz.app.data.entity.TransactionEntity
import com.walletz.app.util.BalanceCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BalanceCalculatorTest {

    private val cash = CategoryCatalog.WALLET_TUNAI
    private val shopee = CategoryCatalog.WALLET_SHOPEEPAY
    private val ovo = CategoryCatalog.WALLET_OVO

    private fun income(id: Long, amount: Long, wallet: String = cash) = TransactionEntity(
        id = id, title = "Income $id", amount = amount, type = CategoryCatalog.TYPE_INCOME,
        category = "Allowance", timestamp = id * 1000L, walletSource = wallet
    )

    private fun expense(id: Long, amount: Long, wallet: String = cash) = TransactionEntity(
        id = id, title = "Expense $id", amount = amount, type = CategoryCatalog.TYPE_EXPENSE,
        category = "Food & Drinks", timestamp = id * 1000L, walletSource = wallet
    )

    /** Pasangan transfer: kaki keluar di [from] (id [outId]), kaki masuk di [to] (id [inId]). */
    private fun transferPair(
        outId: Long,
        inId: Long,
        amount: Long,
        from: String,
        to: String,
        group: String = "g-$outId"
    ): List<TransactionEntity> {
        val out = TransactionEntity(
            id = outId, title = "Transfer", amount = amount, type = CategoryCatalog.TYPE_TRANSFER,
            category = CategoryCatalog.CATEGORY_TRANSFER, timestamp = outId * 1000L,
            walletSource = from, transferGroupId = group, transferPeerWallet = to, isTransferOut = true
        )
        val inn = out.copy(
            id = inId, walletSource = to, transferPeerWallet = from, isTransferOut = false
        )
        return listOf(out, inn)
    }

    @Test
    fun findOverdraft_blocksDeletingIncomeWhoseFundsWereSpent() {
        val inc = income(1, 100_000L)
        val all = listOf(inc, expense(2, 80_000L))

        val result = BalanceCalculator.findOverdraft(all, removed = listOf(inc), added = emptyList())

        assertNotNull(result)
        assertEquals(cash, result!!.first)
        assertEquals(-80_000L, result.second)
    }

    @Test
    fun findOverdraft_allowsDeletingIncomeWhoseFundsAreUnspent() {
        val extra = income(3, 50_000L)
        val all = listOf(income(1, 100_000L), expense(2, 80_000L), extra)

        // Saldo 70.000; hapus income 50.000 -> 20.000, masih tidak negatif.
        assertNull(BalanceCalculator.findOverdraft(all, removed = listOf(extra), added = emptyList()))
    }

    @Test
    fun findOverdraft_blocksLoweringIncomeBelowWhatWasSpent() {
        val inc = income(1, 100_000L)
        val all = listOf(inc, expense(2, 80_000L))

        val lowered = BalanceCalculator.findOverdraft(
            all, removed = listOf(inc), added = listOf(inc.copy(amount = 70_000L))
        )
        assertEquals(cash to -10_000L, lowered)

        // Menurunkan sampai 90.000 masih cukup menutup belanja 80.000.
        assertNull(
            BalanceCalculator.findOverdraft(
                all, removed = listOf(inc), added = listOf(inc.copy(amount = 90_000L))
            )
        )
    }

    @Test
    fun findOverdraft_blocksMovingIncomeToAnotherPocketWhenSourcePocketWasSpent() {
        val inc = income(1, 100_000L)
        val all = listOf(inc, expense(2, 80_000L))

        val result = BalanceCalculator.findOverdraft(
            all, removed = listOf(inc), added = listOf(inc.copy(walletSource = ovo))
        )

        assertEquals(cash to -80_000L, result)
    }

    @Test
    fun findOverdraft_blocksDeletingTransferWhoseIncomingFundsWereSpent() {
        val legs = transferPair(outId = 2, inId = 3, amount = 100_000L, from = cash, to = shopee)
        val all = listOf(income(1, 200_000L)) + legs + expense(4, 80_000L, shopee)

        // Kedua kaki transfer dihapus: Cash pulih, tetapi ShopeePay kehilangan dana yang sudah dibelanjakan.
        val result = BalanceCalculator.findOverdraft(all, removed = legs, added = emptyList())

        assertEquals(shopee to -80_000L, result)
    }

    @Test
    fun findOverdraft_allowsDeletingTransferWhenIncomingFundsAreUntouched() {
        val legs = transferPair(outId = 2, inId = 3, amount = 100_000L, from = cash, to = shopee)
        // Belanja 30.000 dilakukan di Cash, jadi dana yang masuk ke ShopeePay belum tersentuh.
        val all = listOf(income(1, 200_000L)) + legs + expense(4, 30_000L, cash)

        assertNull(BalanceCalculator.findOverdraft(all, removed = legs, added = emptyList()))
    }

    @Test
    fun findOverdraft_doesNotBlockWhenPocketWasAlreadyNegativeAndChangeIsNotWorse() {
        // Cash sudah -50.000 (data lama): income 10.000, belanja 60.000.
        val inc = income(1, 10_000L)
        val spent = expense(2, 60_000L)
        val all = listOf(inc, spent)

        // Edit tanpa mengubah nominal: tidak lebih buruk -> lolos.
        assertNull(
            BalanceCalculator.findOverdraft(all, removed = listOf(spent), added = listOf(spent.copy(title = "Rename")))
        )
        // Hapus belanja: membaik -> lolos.
        assertNull(BalanceCalculator.findOverdraft(all, removed = listOf(spent), added = emptyList()))
        // Menurunkan income: memperburuk -> tetap diblokir.
        assertEquals(
            cash to -55_000L,
            BalanceCalculator.findOverdraft(all, removed = listOf(inc), added = listOf(inc.copy(amount = 5_000L)))
        )
    }

    @Test
    fun findOverdraft_checksEveryPocketTouchedByATransferEdit() {
        val legs = transferPair(outId = 2, inId = 3, amount = 100_000L, from = cash, to = shopee)
        val all = listOf(income(1, 200_000L)) + legs + expense(4, 80_000L, shopee)

        // Ganti transfer lama (Cash -> ShopeePay 100rb) menjadi Cash -> OVO 100rb:
        // ShopeePay kehilangan dana masuk yang sudah dibelanjakan.
        val replacement = transferPair(outId = 0, inId = 0, amount = 100_000L, from = cash, to = ovo, group = "new")
        val result = BalanceCalculator.findOverdraft(all, removed = legs, added = replacement)

        assertEquals(shopee to -80_000L, result)
    }

    @Test
    fun findOverdraft_ignoresNewEntitiesWithoutIdWhenRemoving() {
        val all = listOf(income(1, 100_000L))

        // Transaksi baru (id 0) tidak ada di database: tidak ada yang dibuang, hanya ditambah.
        assertNull(BalanceCalculator.findOverdraft(all, removed = emptyList(), added = listOf(income(0, 5_000L))))
        assertEquals(
            cash to -50_000L,
            BalanceCalculator.findOverdraft(all, removed = emptyList(), added = listOf(expense(0, 150_000L)))
        )
    }
}
