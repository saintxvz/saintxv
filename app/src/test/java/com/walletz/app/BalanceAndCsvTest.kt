package com.walletz.app

import com.walletz.app.data.CategoryCatalog
import com.walletz.app.data.entity.NeedEntity
import com.walletz.app.data.entity.PocketEntity
import com.walletz.app.data.entity.TransactionEntity
import com.walletz.app.util.BalanceCalculator
import com.walletz.app.util.CsvBackupUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BalanceAndCsvTest {

    @Test
    fun calculateSummary_computesAccurateNetIncomeAndExpense() {
        val txs = listOf(
            TransactionEntity(1, "Allowance", 1_000_000L, CategoryCatalog.TYPE_INCOME, "Allowance", "", 1000L, walletSource = CategoryCatalog.WALLET_TUNAI),
            TransactionEntity(2, "Makan", 35_000L, CategoryCatalog.TYPE_EXPENSE, "Food & Drinks", "", 2000L, walletSource = CategoryCatalog.WALLET_SHOPEEPAY),
            TransactionEntity(3, "Print", 15_000L, CategoryCatalog.TYPE_EXPENSE, "Study & Tasks", "", 3000L, walletSource = CategoryCatalog.WALLET_OVO)
        )
        val summary = BalanceCalculator.calculateSummary(txs)
        assertEquals(1_000_000L, summary.income)
        assertEquals(50_000L, summary.expense)
        assertEquals(950_000L, summary.balance)
    }

    @Test
    fun calculateSummaryAndBreakdown_excludeAdjustmentsAndTransfersFromIncomeExpense() {
        val txs = listOf(
            TransactionEntity(1, "Saldo Awal Bulan (Tunai)", 500_000L, CategoryCatalog.TYPE_INCOME, CategoryCatalog.CATEGORY_ADJUSTMENT, "", 1000L, walletSource = CategoryCatalog.WALLET_TUNAI),
            TransactionEntity(2, "Gaji", 2_000_000L, CategoryCatalog.TYPE_INCOME, "Salary / Freelance", "", 2000L, walletSource = CategoryCatalog.WALLET_TUNAI),
            TransactionEntity(3, "Makan", 50_000L, CategoryCatalog.TYPE_EXPENSE, "Food & Drinks", "", 3000L, walletSource = CategoryCatalog.WALLET_TUNAI),
            TransactionEntity(4, "Penyesuaian Saldo (OVO)", 10_000L, CategoryCatalog.TYPE_EXPENSE, CategoryCatalog.CATEGORY_ADJUSTMENT, "", 4000L, walletSource = CategoryCatalog.WALLET_OVO),
            TransactionEntity(5, "Transfer Tunai → ShopeePay", 300_000L, CategoryCatalog.TYPE_TRANSFER, CategoryCatalog.CATEGORY_TRANSFER, "", 5000L, walletSource = CategoryCatalog.WALLET_TUNAI, transferGroupId = "g1", transferPeerWallet = CategoryCatalog.WALLET_SHOPEEPAY, isTransferOut = true),
            TransactionEntity(6, "Transfer Tunai → ShopeePay", 300_000L, CategoryCatalog.TYPE_TRANSFER, CategoryCatalog.CATEGORY_TRANSFER, "", 5000L, walletSource = CategoryCatalog.WALLET_SHOPEEPAY, transferGroupId = "g1", transferPeerWallet = CategoryCatalog.WALLET_TUNAI, isTransferOut = false)
        )

        val summary = BalanceCalculator.calculateSummary(txs)
        assertEquals(2_000_000L, summary.income)
        assertEquals(50_000L, summary.expense)
        assertEquals(2_440_000L, summary.balance)

        val stats = BalanceCalculator.calculateExpenseBreakdown(txs)
        assertEquals(1, stats.size)
        assertEquals("Food & Drinks", stats[0].category)
        assertEquals(50_000L, stats[0].totalAmount)
    }

    @Test
    fun calculatePocketBalances_handlesTransfersBetweenPockets() {
        val txs = listOf(
            TransactionEntity(1, "Gaji", 1_000_000L, CategoryCatalog.TYPE_INCOME, "Salary / Freelance", "", 1000L, walletSource = CategoryCatalog.WALLET_TUNAI),
            TransactionEntity(2, "Top Up ShopeePay", 250_000L, CategoryCatalog.TYPE_TRANSFER, CategoryCatalog.CATEGORY_TRANSFER, "", 2000L, walletSource = CategoryCatalog.WALLET_TUNAI, transferGroupId = "grp1", transferPeerWallet = CategoryCatalog.WALLET_SHOPEEPAY, isTransferOut = true),
            TransactionEntity(3, "Top Up ShopeePay", 250_000L, CategoryCatalog.TYPE_TRANSFER, CategoryCatalog.CATEGORY_TRANSFER, "", 2000L, walletSource = CategoryCatalog.WALLET_SHOPEEPAY, transferGroupId = "grp1", transferPeerWallet = CategoryCatalog.WALLET_TUNAI, isTransferOut = false),
            TransactionEntity(4, "Jajan", 40_000L, CategoryCatalog.TYPE_EXPENSE, "Food & Drinks", "", 3000L, walletSource = CategoryCatalog.WALLET_SHOPEEPAY)
        )

        val pockets = BalanceCalculator.calculatePocketBalances(txs).associateBy { it.walletSource }
        assertEquals(750_000L, pockets[CategoryCatalog.WALLET_TUNAI]?.balance)
        assertEquals(210_000L, pockets[CategoryCatalog.WALLET_SHOPEEPAY]?.balance)
        assertEquals(0L, pockets[CategoryCatalog.WALLET_OVO]?.balance)
        assertEquals(960_000L, BalanceCalculator.calculateSummary(txs).balance)
    }

    @Test
    fun buildPocketAdjustmentTransactions_computesDeltasPerPocket() {
        val recorded = mapOf(
            CategoryCatalog.WALLET_TUNAI to 100_000L,
            CategoryCatalog.WALLET_SHOPEEPAY to 250_000L,
            CategoryCatalog.WALLET_OVO to 50_000L
        )
        val targets = mapOf(
            CategoryCatalog.WALLET_TUNAI to 120_000L,
            CategoryCatalog.WALLET_SHOPEEPAY to 200_000L,
            CategoryCatalog.WALLET_OVO to 50_000L
        )

        val adjustments = BalanceCalculator.buildPocketAdjustmentTransactions(
            recordedPocketBalances = recorded,
            targetPocketBalances = targets,
            defaultTitle = "Penyesuaian Saldo",
            note = "Cek aktual",
            timestamp = 10_000L
        )

        assertEquals(2, adjustments.size)

        val tunaiAdj = adjustments.first { it.walletSource == CategoryCatalog.WALLET_TUNAI }
        assertEquals(CategoryCatalog.TYPE_INCOME, tunaiAdj.type)
        assertEquals(20_000L, tunaiAdj.amount)
        assertEquals(CategoryCatalog.CATEGORY_ADJUSTMENT, tunaiAdj.category)

        val shopeeAdj = adjustments.first { it.walletSource == CategoryCatalog.WALLET_SHOPEEPAY }
        assertEquals(CategoryCatalog.TYPE_EXPENSE, shopeeAdj.type)
        assertEquals(50_000L, shopeeAdj.amount)
        assertEquals(CategoryCatalog.CATEGORY_ADJUSTMENT, shopeeAdj.category)
    }

    @Test
    fun csvBackup_roundTripsTransferAndNeedLinks() {
        val txs = listOf(
            TransactionEntity(10, "=SUM(1,2)", 25_000L, CategoryCatalog.TYPE_EXPENSE, "Food & Drinks", "+evil, note", 1_700_000_000_000L, needId = 77L, walletSource = CategoryCatalog.WALLET_SHOPEEPAY),
            TransactionEntity(11, "Transfer Tunai → OVO", 100_000L, CategoryCatalog.TYPE_TRANSFER, CategoryCatalog.CATEGORY_TRANSFER, "", 1_700_000_001_000L, walletSource = CategoryCatalog.WALLET_TUNAI, transferGroupId = "tx-grp-9", transferPeerWallet = CategoryCatalog.WALLET_OVO, isTransferOut = true),
            TransactionEntity(12, "Transfer Tunai → OVO", 100_000L, CategoryCatalog.TYPE_TRANSFER, CategoryCatalog.CATEGORY_TRANSFER, "", 1_700_000_001_000L, walletSource = CategoryCatalog.WALLET_OVO, transferGroupId = "tx-grp-9", transferPeerWallet = CategoryCatalog.WALLET_TUNAI, isTransferOut = false)
        )
        val needs = listOf(
            NeedEntity(77L, "@Kabel LAN", 25_000L, "Study & Tasks", true, 1_700_000_000_000L, linkedTxId = 10L)
        )

        val csv = CsvBackupUtils.buildFullCsv(txs, needs)
        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(csv.contains("\"'=SUM(1,2)\""))
        assertFalse(csv.contains("[RECURRING]"))

        val parsed = CsvBackupUtils.parseFullCsv(csv)
        assertEquals(0, parsed.skippedRows)
        assertEquals(3, parsed.transactions.size)
        assertEquals("=SUM(1,2)", parsed.transactions[0].title)
        assertEquals("+evil, note", parsed.transactions[0].note)
        assertEquals(77L, parsed.transactions[0].needId)
        assertEquals(CategoryCatalog.TYPE_TRANSFER, parsed.transactions[1].type)
        assertEquals("tx-grp-9", parsed.transactions[1].transferGroupId)
        assertTrue(parsed.transactions[1].isTransferOut)
        assertFalse(parsed.transactions[2].isTransferOut)

        assertEquals(1, parsed.needs.size)
        assertEquals(77L, parsed.needs[0].id)
        assertEquals(10L, parsed.needs[0].linkedTxId)
    }

    @Test
    fun csvBackup_ignoresLegacyRecurringSectionWithoutCountingOrLeakingIntoOtherSections() {
        val legacyCsv = """
            [TRANSACTIONS]
            ID,Date,Type,Title,Category,Amount,Note,NeedID,WalletSource,TransferGroupID,TransferPeerWallet,IsTransferOut
            1,2026-11-19 10:00:00,Expense,"Kopi","Food & Drinks",18000,"",,"Cash",,,0

            [NEEDS]
            ID,Name,EstimatedCost,Category,Fulfilled,CreatedAt,LinkedTxID
            7,"Mouse",120000,"Study & Tasks",0,2026-11-19 09:00:00,

            [RECURRING]
            ID,Title,Amount,Type,Category,Cycle,NextDue,WalletSource,AnchorDay
            5,"Kos Bulanan",750000,Expense,"Rent & Bills",MONTHLY,2026-12-01 00:00:00,"Cash",1
            6,"Rusak",abc,Expense,"Other",NOPE,not-a-date,"Cash",0
        """.trimIndent()

        val parsed = CsvBackupUtils.parseFullCsv(legacyCsv)
        assertEquals(1, parsed.transactions.size)
        assertEquals(1, parsed.needs.size)
        assertEquals("Mouse", parsed.needs[0].name)
        assertEquals(0, parsed.skippedRows)
        assertEquals(0, parsed.invalidDateRows)
    }

    @Test
    fun csvBackup_supportsLegacyCsvWithoutWalletSource() {
        val legacyCsv = """
            [TRANSACTIONS]
            ID,Tanggal,Tipe,Judul,Kategori,Nominal,Catatan,NeedID
            1,2026-11-19 10:00:00,Pengeluaran,"Kopi","Food & Drinks",18000,"",
        """.trimIndent()

        val parsed = CsvBackupUtils.parseFullCsv(legacyCsv)
        assertEquals(0, parsed.skippedRows)
        assertEquals(1, parsed.transactions.size)
        assertEquals("Kopi", parsed.transactions[0].title)
        assertEquals(CategoryCatalog.WALLET_TUNAI, parsed.transactions[0].walletSource)
    }

    @Test
    fun csvBackup_skipsMalformedDatesAndInvalidAmountsAndReportsCounts() {
        val dirtyCsv = """
            [TRANSACTIONS]
            ID,Tanggal,Tipe,Judul,Kategori,Nominal,Catatan,NeedID,WalletSource
            1,not-a-date,Pengeluaran,"Rusak Tanggal","Food & Drinks",15000,"",,Tunai
            2,2026-11-19 10:00:00,Pengeluaran,"Nominal Nol","Food & Drinks",0,"",,Tunai
            3,2026-11-19 11:00:00,Pemasukan,"Valid","Allowance",50000,"",,OVO

            [NEEDS]
            ID,Nama,EstimasiBiaya,Kategori,Terpenuhi,CreatedAt,LinkedTxID
            1,"",10000,"Other",0,2026-11-19 10:00:00,
            2,"Buku",30000,"Study & Tasks",0,2026-11-19 10:00:00,
        """.trimIndent()

        val parsed = CsvBackupUtils.parseFullCsv(dirtyCsv)
        assertEquals(1, parsed.transactions.size)
        assertEquals(1, parsed.needs.size)
        assertEquals(3, parsed.skippedRows)
        assertEquals(1, parsed.invalidDateRows)
    }

    @Test
    fun csvBackup_handlesEmptyAndNonWalletzContentGracefully() {
        val emptyRes = CsvBackupUtils.parseFullCsv("")
        assertEquals(0, emptyRes.totalValidCount)

        val randomText = CsvBackupUtils.parseFullCsv("hello,world,this,is,not,walletz")
        assertEquals(0, randomText.totalValidCount)
        assertEquals(1, randomText.skippedRows)
    }

    @Test
    fun calculatePeriodBalances_carriesPreviousMonthBalanceIntoNewMonth() {
        val t = CategoryCatalog.WALLET_TUNAI
        val sp = CategoryCatalog.WALLET_SHOPEEPAY
        val previousMonth = listOf(
            TransactionEntity(1, "Allowance", 1_000_000L, CategoryCatalog.TYPE_INCOME, "Allowance", "", 1000L, walletSource = t),
            TransactionEntity(2, "Makan", 200_000L, CategoryCatalog.TYPE_EXPENSE, "Food & Drinks", "", 2000L, walletSource = t),
            TransactionEntity(3, "Top Up", 300_000L, CategoryCatalog.TYPE_TRANSFER, CategoryCatalog.CATEGORY_TRANSFER, "", 3000L, walletSource = t, transferGroupId = "g1", transferPeerWallet = sp, isTransferOut = true),
            TransactionEntity(4, "Top Up", 300_000L, CategoryCatalog.TYPE_TRANSFER, CategoryCatalog.CATEGORY_TRANSFER, "", 3000L, walletSource = sp, transferGroupId = "g1", transferPeerWallet = t, isTransferOut = false)
        )
        val thisMonth = listOf(
            TransactionEntity(5, "Kopi", 50_000L, CategoryCatalog.TYPE_EXPENSE, "Food & Drinks", "", 9000L, walletSource = sp)
        )

        val result = BalanceCalculator.calculatePeriodBalances(thisMonth, previousMonth)

        // saldo awal 800.000 (500.000 Tunai + 300.000 ShopeePay), bulan ini keluar 50.000
        assertEquals(750_000L, result.summary.balance)
        assertEquals(0L, result.summary.income)
        assertEquals(50_000L, result.summary.expense)
        val byWallet = result.pockets.associate { it.walletSource to it.balance }
        assertEquals(500_000L, byWallet[t])
        assertEquals(250_000L, byWallet[sp])
        assertEquals(0L, byWallet[CategoryCatalog.WALLET_OVO])
        // pemasukan/pengeluaran per pocket tetap milik bulan ini saja
        assertEquals(50_000L, result.pockets.first { it.walletSource == sp }.expense)
        assertEquals(0L, result.pockets.first { it.walletSource == t }.income)
    }

    @Test
    fun calculatePeriodBalances_withoutOpeningMatchesPlainCalculation() {
        val txs = listOf(
            TransactionEntity(1, "Allowance", 400_000L, CategoryCatalog.TYPE_INCOME, "Allowance", "", 1000L, walletSource = CategoryCatalog.WALLET_TUNAI),
            TransactionEntity(2, "Makan", 25_000L, CategoryCatalog.TYPE_EXPENSE, "Food & Drinks", "", 2000L, walletSource = CategoryCatalog.WALLET_OVO)
        )
        val result = BalanceCalculator.calculatePeriodBalances(txs, emptyList())
        assertEquals(BalanceCalculator.calculateSummary(txs), result.summary)
        assertEquals(BalanceCalculator.calculatePocketBalances(txs), result.pockets)
    }

    @Test
    fun calculatePeriodBalances_negativeOpeningBalanceIsKept() {
        val opening = listOf(
            TransactionEntity(1, "Utang", 70_000L, CategoryCatalog.TYPE_EXPENSE, "Other", "", 1000L, walletSource = CategoryCatalog.WALLET_OVO)
        )
        val result = BalanceCalculator.calculatePeriodBalances(emptyList(), opening)
        assertEquals(-70_000L, result.summary.balance)
        assertEquals(-70_000L, result.pockets.first { it.walletSource == CategoryCatalog.WALLET_OVO }.balance)
    }

    @Test
    fun isInsufficientBalance_rejectsOnlyWhenTotalBalanceIsLessThanRequiredAmount() {
        assertTrue(BalanceCalculator.isInsufficientBalance(totalBalance = 100_000L, requiredAmount = 150_000L))
        assertFalse(BalanceCalculator.isInsufficientBalance(totalBalance = 100_000L, requiredAmount = 100_000L))
        assertFalse(BalanceCalculator.isInsufficientBalance(totalBalance = 100_000L, requiredAmount = 50_000L))

        val existingExpense = TransactionEntity(
            id = 10L,
            title = "Makan",
            amount = 50_000L,
            type = CategoryCatalog.TYPE_EXPENSE,
            category = "Food & Drinks",
            note = "",
            timestamp = 1000L,
            walletSource = CategoryCatalog.WALLET_TUNAI
        )
        // Saldo sisa 50rb setelah pengeluaran lama 50rb -> saldo efektif sebelum edit adalah 100rb
        assertFalse(BalanceCalculator.isInsufficientBalance(50_000L, 100_000L, existingExpense))
        assertTrue(BalanceCalculator.isInsufficientBalance(50_000L, 120_000L, existingExpense))
    }

    @Test
    fun csvBackup_roundTripsPocketsAndNormalizesNames() {
        val pockets = listOf(
            PocketEntity(1, "Cash", 1, "cash", "#D8C9A3"),
            PocketEntity(2, "+Dana Darurat", 0, "savings", "#5FD3A0"),
            PocketEntity(3, "gopay", 2, "card", "#5FD3A0")
        )
        val csv = CsvBackupUtils.buildFullCsv(emptyList(), emptyList(), pockets)
        assertTrue(csv.contains("[POCKETS]"))

        val parsed = CsvBackupUtils.parseFullCsv(csv)
        assertTrue(parsed.hasPocketsSection)
        assertEquals(0, parsed.skippedRows)
        // Tersimpan menurut sort_order; nama diformat ulang lewat normalizeWalletSource.
        assertEquals(
            listOf("+Dana Darurat", "Cash", "GoPay"),
            parsed.pockets.sortedBy { it.sortOrder }.map { it.name }
        )
        assertEquals("savings", parsed.pockets.first { it.name == "+Dana Darurat" }.iconKey)
    }

    @Test
    fun canonicalPocketName_matchesWalletNormalizationAndKeepsEmptyEmpty() {
        assertEquals("", CategoryCatalog.canonicalPocketName("   "))
        assertEquals("", CategoryCatalog.canonicalPocketName(null))
        assertEquals(CategoryCatalog.WALLET_TUNAI, CategoryCatalog.canonicalPocketName(" cash "))
        assertEquals("GoPay", CategoryCatalog.canonicalPocketName("go pay"))
        assertEquals("Dompet Harian", CategoryCatalog.canonicalPocketName("Dompet Harian"))
        assertEquals(
            CategoryCatalog.MAX_POCKET_NAME_LENGTH,
            CategoryCatalog.canonicalPocketName("X".repeat(100)).length
        )
    }


    @Test
    fun csvBackup_normalizesLegacyIndonesianAdjustmentTitlesAndBoilerplateNotes() {
        val legacyCsv = """
            [TRANSACTIONS]
            ID,Date,Type,Title,Category,Amount,Note,NeedID,WalletSource,TransferGroupID,TransferPeerWallet,IsTransferOut
            1,2026-03-01 10:00:00,Income,"Penyesuaian Saldo (Tunai)","Penyesuaian",50000,"Penyesuaian saldo manual",,"Tunai",,,0
            2,2026-03-02 11:00:00,Expense,"Penyesuaian Saldo (Tabungan)","Penyesuaian",10000,"Dari daftar kebutuhan",,"Tabungan",,,0
        """.trimIndent()

        val parsed = CsvBackupUtils.parseFullCsv(legacyCsv)
        assertEquals(0, parsed.skippedRows)
        assertEquals(2, parsed.transactions.size)

        assertEquals("Balance Adjustment (Cash)", parsed.transactions[0].title)
        assertEquals(CategoryCatalog.CATEGORY_ADJUSTMENT, parsed.transactions[0].category)
        assertEquals("Manual balance adjustment", parsed.transactions[0].note)
        assertEquals(CategoryCatalog.WALLET_TUNAI, parsed.transactions[0].walletSource)

        assertEquals("Balance Adjustment (Savings)", parsed.transactions[1].title)
        assertEquals("From needs list", parsed.transactions[1].note)
        assertEquals("Savings", parsed.transactions[1].walletSource)
    }

    @Test
    fun pocketBalanceCheck_blocksPocketWithInsufficientFundsEvenWhenTotalIsEnough() {
        val txs = listOf(
            TransactionEntity(1, "Allowance", 100_000L, CategoryCatalog.TYPE_INCOME, "Allowance", "", 1000L, walletSource = CategoryCatalog.WALLET_TUNAI)
        )
        val total = BalanceCalculator.calculateSummary(txs).balance
        val ovo = BalanceCalculator.calculatePocketBalance(txs, CategoryCatalog.WALLET_OVO)
        val tunai = BalanceCalculator.calculatePocketBalance(txs, CategoryCatalog.WALLET_TUNAI)

        // Total gabungan cukup, tetapi pocket OVO kosong: harus ditolak per pocket.
        assertFalse(BalanceCalculator.isInsufficientBalance(total, 50_000L))
        assertTrue(BalanceCalculator.isInsufficientBalance(ovo, 50_000L))
        assertFalse(BalanceCalculator.isInsufficientBalance(tunai, 50_000L))
        assertTrue(BalanceCalculator.isInsufficientBalance(tunai, 150_000L))
    }

    @Test
    fun pocketBalanceCheck_countsTransfersIntoThePocket() {
        val txs = listOf(
            TransactionEntity(1, "Allowance", 100_000L, CategoryCatalog.TYPE_INCOME, "Allowance", "", 1000L, walletSource = CategoryCatalog.WALLET_TUNAI),
            TransactionEntity(2, "Transfer Tunai → OVO", 60_000L, CategoryCatalog.TYPE_TRANSFER, CategoryCatalog.CATEGORY_TRANSFER, "", 2000L, walletSource = CategoryCatalog.WALLET_TUNAI, transferGroupId = "g1", transferPeerWallet = CategoryCatalog.WALLET_OVO, isTransferOut = true),
            TransactionEntity(3, "Transfer Tunai → OVO", 60_000L, CategoryCatalog.TYPE_TRANSFER, CategoryCatalog.CATEGORY_TRANSFER, "", 2000L, walletSource = CategoryCatalog.WALLET_OVO, transferGroupId = "g1", transferPeerWallet = CategoryCatalog.WALLET_TUNAI, isTransferOut = false)
        )
        assertEquals(60_000L, BalanceCalculator.calculatePocketBalance(txs, CategoryCatalog.WALLET_OVO))
        assertEquals(40_000L, BalanceCalculator.calculatePocketBalance(txs, CategoryCatalog.WALLET_TUNAI))
        assertFalse(BalanceCalculator.isInsufficientBalance(BalanceCalculator.calculatePocketBalance(txs, CategoryCatalog.WALLET_OVO), 60_000L))
        assertTrue(BalanceCalculator.isInsufficientBalance(BalanceCalculator.calculatePocketBalance(txs, CategoryCatalog.WALLET_TUNAI), 60_000L))
    }

    @Test
    fun effectiveAvailableForPocket_correctsExistingExpenseOnlyInSamePocket() {
        val existingTunaiExpense = TransactionEntity(
            id = 10L,
            title = "Makan",
            amount = 50_000L,
            type = CategoryCatalog.TYPE_EXPENSE,
            category = "Food & Drinks",
            note = "",
            timestamp = 1000L,
            walletSource = CategoryCatalog.WALLET_TUNAI
        )
        // Edit tetap di Tunai: pengeluaran lama 50rb dikembalikan ke saldo efektif.
        assertEquals(
            100_000L,
            BalanceCalculator.effectiveAvailableForPocket(50_000L, CategoryCatalog.WALLET_TUNAI, existingTunaiExpense)
        )
        // Dipindah ke OVO saat edit: transaksi lama (di Tunai) tidak memengaruhi saldo OVO.
        assertEquals(
            50_000L,
            BalanceCalculator.effectiveAvailableForPocket(50_000L, CategoryCatalog.WALLET_OVO, existingTunaiExpense)
        )
        // Transaksi baru (tanpa existing): saldo pocket apa adanya.
        assertEquals(
            50_000L,
            BalanceCalculator.effectiveAvailableForPocket(50_000L, CategoryCatalog.WALLET_OVO, null)
        )

        // Konversi Transfer Tunai -> OVO (60rb) menjadi pengeluaran:
        // Tunai (40rb) mendapat kembali 60rb -> 100rb; OVO (60rb) kehilangan 60rb -> 0rb.
        val transferOutRow = TransactionEntity(
            id = 20L,
            title = "Transfer Tunai → OVO",
            amount = 60_000L,
            type = CategoryCatalog.TYPE_TRANSFER,
            category = CategoryCatalog.CATEGORY_TRANSFER,
            note = "",
            timestamp = 2000L,
            walletSource = CategoryCatalog.WALLET_TUNAI,
            transferGroupId = "grp-1",
            transferPeerWallet = CategoryCatalog.WALLET_OVO,
            isTransferOut = true
        )
        val transferInRow = transferOutRow.copy(
            id = 21L,
            walletSource = CategoryCatalog.WALLET_OVO,
            transferPeerWallet = CategoryCatalog.WALLET_TUNAI,
            isTransferOut = false
        )
        assertEquals(100_000L, BalanceCalculator.effectiveAvailableForPocket(40_000L, CategoryCatalog.WALLET_TUNAI, transferOutRow))
        assertEquals(100_000L, BalanceCalculator.effectiveAvailableForPocket(40_000L, CategoryCatalog.WALLET_TUNAI, transferInRow))
        assertEquals(0L, BalanceCalculator.effectiveAvailableForPocket(60_000L, CategoryCatalog.WALLET_OVO, transferOutRow))
        assertEquals(0L, BalanceCalculator.effectiveAvailableForPocket(60_000L, CategoryCatalog.WALLET_OVO, transferInRow))
        assertEquals(25_000L, BalanceCalculator.effectiveAvailableForPocket(25_000L, CategoryCatalog.WALLET_SHOPEEPAY, transferOutRow))
    }

    @Test
    fun csvBackup_roundTripsMultilineNoteAndTitle() {
        val txs = listOf(
            TransactionEntity(20, "Baris1\nBaris2", 10_000L, CategoryCatalog.TYPE_EXPENSE, "Food & Drinks", "a\r\nb \"kutip\"\nc", 1_700_000_000_000L, walletSource = CategoryCatalog.WALLET_TUNAI),
            TransactionEntity(21, "Gaji", 50_000L, CategoryCatalog.TYPE_INCOME, "Salary", "", 1_700_000_002_000L, walletSource = CategoryCatalog.WALLET_TUNAI)
        )
        val parsed = CsvBackupUtils.parseFullCsv(CsvBackupUtils.buildFullCsv(txs, emptyList()))
        assertEquals(0, parsed.skippedRows)
        assertEquals(2, parsed.transactions.size)
        assertEquals("Baris1\nBaris2", parsed.transactions[0].title)
        assertEquals("a\r\nb \"kutip\"\nc", parsed.transactions[0].note)
        assertEquals("Gaji", parsed.transactions[1].title)
    }

    @Test
    fun csv_rejectsUnpairedTransferLegs() {
        fun leg(
            id: Long,
            amount: Long,
            wallet: String,
            peer: String?,
            group: String?,
            out: Boolean
        ) = TransactionEntity(
            id = id, title = "Transfer $id", amount = amount, type = CategoryCatalog.TYPE_TRANSFER,
            category = CategoryCatalog.CATEGORY_TRANSFER, note = "", timestamp = 1_700_000_000_000L + id,
            walletSource = wallet, transferGroupId = group, transferPeerWallet = peer, isTransferOut = out
        )

        val cash = CategoryCatalog.WALLET_TUNAI
        val ovo = CategoryCatalog.WALLET_OVO
        val txs = listOf(
            // Pasangan sah: harus lolos.
            leg(1, 100_000L, cash, ovo, "g-ok", true),
            leg(2, 100_000L, ovo, cash, "g-ok", false),
            // Kaki tunggal.
            leg(3, 50_000L, cash, ovo, "g-single", true),
            // Dua kaki beda nominal.
            leg(4, 10_000L, cash, ovo, "g-amount", true),
            leg(5, 20_000L, ovo, cash, "g-amount", false),
            // walletSource == transferPeerWallet.
            leg(6, 5_000L, cash, cash, "g-self", true),
            leg(7, 5_000L, cash, cash, "g-self", false),
            // transferGroupId kosong.
            leg(8, 7_000L, cash, ovo, null, true),
            // Dua kaki sama-sama "keluar".
            leg(10, 9_000L, cash, ovo, "g-both-out", true),
            leg(11, 9_000L, ovo, cash, "g-both-out", true),
            // Bukan transfer: tidak boleh ikut dibuang.
            TransactionEntity(
                id = 9, title = "Kopi", amount = 18_000L, type = CategoryCatalog.TYPE_EXPENSE,
                category = "Food & Drinks", note = "", timestamp = 1_700_000_000_009L, walletSource = cash
            )
        )

        val parsed = CsvBackupUtils.parseFullCsv(CsvBackupUtils.buildFullCsv(txs, emptyList()))

        assertEquals(listOf(1L, 2L, 9L), parsed.transactions.map { it.id })
        // 1 + 2 + 2 + 1 + 2 baris transfer yang dibuang.
        assertEquals(8, parsed.skippedRows)
        assertFalse(parsed.malformed)
        // Saldo total tetap seimbang: transfer yang lolos bernilai nol, sisanya hanya belanja 18.000.
        assertEquals(-18_000L, BalanceCalculator.calculateSummary(parsed.transactions).balance)
    }

    @Test
    fun csv_unterminatedQuote_limitsDamage() {
        val csv = """
            [TRANSACTIONS]
            ID,Date,Type,Title,Category,Amount,Note,NeedID,WalletSource,TransferGroupID,TransferPeerWallet,IsTransferOut
            1,2026-11-19 10:00:00,Expense,"Kopi","Food & Drinks",18000,"",,"Cash",,,0
            2,2026-11-19 11:00:00,Expense,"Rusak,Food & Drinks,5000,Cash,,,0
            3,2026-11-19 12:00:00,Expense,"Teh","Food & Drinks",7000,"",,"Cash",,,0
            4,2026-11-19 13:00:00,Income,"Gaji","Allowance",50000,"",,"Cash",,,0

            [NEEDS]
            ID,Name,EstimatedCost,Category,Fulfilled,CreatedAt,LinkedTxID
            7,"Mouse",120000,"Study & Tasks",0,2026-11-19 09:00:00,
        """.trimIndent()

        val parsed = CsvBackupUtils.parseFullCsv(csv)

        // Baris sebelum dan sesudah kerusakan tetap terbaca; hanya baris rusak yang hilang.
        assertEquals(listOf(1L, 3L, 4L), parsed.transactions.map { it.id })
        assertEquals(1, parsed.needs.size)
        assertEquals("Mouse", parsed.needs[0].name)
        assertEquals(1, parsed.skippedRows)
        assertTrue(parsed.malformed)

        // Kutip yatim di baris terakhir tanpa newline akhir juga terdeteksi.
        val lastLineBroken = "[TRANSACTIONS]\n" +
            "1,2026-11-19 10:00:00,Expense,\"Kopi\",\"Food & Drinks\",18000,\"\",,\"Cash\",,,0\n" +
            "2,2026-11-19 11:00:00,Expense,\"Rusak"
        val parsedLast = CsvBackupUtils.parseFullCsv(lastLineBroken)
        assertEquals(listOf(1L), parsedLast.transactions.map { it.id })
        assertEquals(1, parsedLast.skippedRows)
        assertTrue(parsedLast.malformed)
    }

    @Test
    fun csv_wellFormedFile_isNotMarkedMalformed() {
        val csv = CsvBackupUtils.buildFullCsv(
            listOf(
                TransactionEntity(
                    id = 1, title = "Baris1\nBaris2", amount = 10_000L, type = CategoryCatalog.TYPE_EXPENSE,
                    category = "Food & Drinks", note = "kutip \"ganda\"", timestamp = 1_700_000_000_000L
                )
            ),
            emptyList()
        )
        val parsed = CsvBackupUtils.parseFullCsv(csv)
        assertFalse(parsed.malformed)
        assertEquals(0, parsed.skippedRows)
        assertEquals(1, parsed.transactions.size)
    }

    @Test
    fun csv_sanitizeRoundTrip_apostropheCases() {
        val cases = listOf("-5", "'-5", "''-5", "=SUM(1,2)", "'=SUM(1,2)", "'abc", "abc", "", "'", "''", "+1", "@x")
        for (raw in cases) {
            assertEquals(
                "round-trip gagal untuk \"$raw\"",
                raw,
                CsvBackupUtils.unsanitizeFormulaCell(CsvBackupUtils.sanitizeFormulaCell(raw))
            )
        }

        // Yang berbahaya diberi awalan, termasuk yang sudah diawali apostrof; yang aman tidak disentuh.
        assertEquals("'-5", CsvBackupUtils.sanitizeFormulaCell("-5"))
        assertEquals("''-5", CsvBackupUtils.sanitizeFormulaCell("'-5"))
        assertEquals("'abc", CsvBackupUtils.sanitizeFormulaCell("'abc"))
        assertEquals("", CsvBackupUtils.sanitizeFormulaCell(""))

        // File lama tetap terbaca: '=... dan '-... kembali ke bentuk asalnya.
        assertEquals("=1+1", CsvBackupUtils.unsanitizeFormulaCell("'=1+1"))
        assertEquals("-5", CsvBackupUtils.unsanitizeFormulaCell("'-5"))
    }

    @Test
    fun csv_titleStartingWithApostropheAndDangerousCharSurvivesFullRoundTrip() {
        val txs = listOf(
            TransactionEntity(
                id = 1, title = "'-5 diskon", amount = 10_000L, type = CategoryCatalog.TYPE_EXPENSE,
                category = "Food & Drinks", note = "''=note", timestamp = 1_700_000_000_000L
            ),
            TransactionEntity(
                id = 2, title = "-5 diskon", amount = 10_000L, type = CategoryCatalog.TYPE_EXPENSE,
                category = "Food & Drinks", note = "", timestamp = 1_700_000_001_000L
            )
        )
        val parsed = CsvBackupUtils.parseFullCsv(CsvBackupUtils.buildFullCsv(txs, emptyList()))
        assertEquals(0, parsed.skippedRows)
        assertEquals("'-5 diskon", parsed.transactions[0].title)
        assertEquals("''=note", parsed.transactions[0].note)
        assertEquals("-5 diskon", parsed.transactions[1].title)
    }
}
