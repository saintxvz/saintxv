package com.walletz.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.walletz.app.data.CategoryCatalog
import com.walletz.app.data.WalletzDatabase
import com.walletz.app.data.WalletzRepository
import com.walletz.app.data.entity.NeedEntity
import com.walletz.app.data.entity.PocketEntity
import com.walletz.app.data.entity.TransactionEntity
import com.walletz.app.ui.compose.formatLiveRupiahInput
import com.walletz.app.util.BalanceCalculator
import com.walletz.app.util.BalanceSummary
import com.walletz.app.util.CsvBackupUtils
import com.walletz.app.util.CurrencyUtils
import com.walletz.app.util.DocxReportGenerator
import com.walletz.app.util.PocketBalance
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.zip.ZipInputStream

/**
 * Tes regresi untuk butir "Verifikasi Pasca-Perbaikan" di task.md:
 * paste angka (#14), impor CSV Cash/Need (#7, #8), penyesuaian saldo dari data segar (#2),
 * dan ekspor DOCX ke stream yang menolak flush setelah ditutup (#3).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TaskAuditRegressionTest {

    private lateinit var context: Context
    private lateinit var db: WalletzDatabase
    private lateinit var repo: WalletzRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, WalletzDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        WalletzDatabase.seedDefaultPockets(db.openHelper.writableDatabase)
        repo = WalletzRepository(db.walletzDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    // --- #14 parsing angka ---

    @Test
    fun parseAmount_usThousandsComma_isNotTreatedAsFraction() {
        assertEquals(CurrencyUtils.ParseResult.Success(1_500L), CurrencyUtils.parseAmountDetailed("1,500"))
        assertEquals(CurrencyUtils.ParseResult.Success(1_500_000L), CurrencyUtils.parseAmountDetailed("1,500,000"))
        // Pecahan sungguhan tetap dibuang.
        assertEquals(CurrencyUtils.ParseResult.Success(1L), CurrencyUtils.parseAmountDetailed("1,5"))
        assertEquals(CurrencyUtils.ParseResult.Success(1_500L), CurrencyUtils.parseAmountDetailed("1.500,50"))
        assertEquals(CurrencyUtils.ParseResult.Success(1_500L), CurrencyUtils.parseAmountDetailed("1,500.50"))
    }

    @Test
    fun parseAmount_rpPrefixedNegative_keepsMinusOnlyWhenAllowed() {
        assertEquals(
            CurrencyUtils.ParseResult.Success(-50_000L),
            CurrencyUtils.parseAmountDetailed("Rp -50.000", allowNegative = true)
        )
        assertTrue(CurrencyUtils.parseAmountDetailed("Rp -50.000", allowNegative = false) is CurrencyUtils.ParseResult.Invalid)
    }

    @Test
    fun formatLiveRupiahInput_pasteHandlesUsCommaAndRpNegative() {
        assertEquals("1.500", formatLiveRupiahInput("1,500", allowNegative = false, isPaste = true))
        assertEquals("1.500.000", formatLiveRupiahInput("1,500,000", allowNegative = false, isPaste = true))
        assertEquals("-50.000", formatLiveRupiahInput("Rp -50.000", allowNegative = true, isPaste = true))
        assertEquals("50.000", formatLiveRupiahInput("Rp -50.000", allowNegative = false, isPaste = true))
    }

    // --- #7 impor pocket ---

    @Test
    fun csvImport_pocketNameIsCappedAtMaxLength() {
        val longName = "P".repeat(CategoryCatalog.MAX_POCKET_NAME_LENGTH + 20)
        val csv = "[POCKETS]\nID,Name,SortOrder,Icon,ColorHex\n1,$longName,0,cash,#D8C9A3\n"
        val parsed = CsvBackupUtils.parseFullCsv(csv)
        assertEquals(1, parsed.pockets.size)
        assertTrue(parsed.pockets.first().name.length <= CategoryCatalog.MAX_POCKET_NAME_LENGTH)
    }

    @Test
    fun replaceAllData_forcesCashToSortOrderZero() = runTest {
        val imported = listOf(
            PocketEntity(id = 1, name = "Dompet Kuliah", sortOrder = 0),
            PocketEntity(id = 2, name = "BCA", sortOrder = 1),
            PocketEntity(id = 3, name = CategoryCatalog.WALLET_TUNAI, sortOrder = 2)
        )
        repo.replaceAllData(emptyList(), emptyList(), imported)

        val pockets = repo.getAllPocketsOnce()
        val cash = pockets.first { CategoryCatalog.isCashPocket(it) }
        assertEquals(0, cash.sortOrder)
        assertTrue(CategoryCatalog.isCashPocket(pockets.first()))
        // Tidak ada dua pocket dengan sortOrder sama.
        assertEquals(pockets.size, pockets.map { it.sortOrder }.toSet().size)
    }

    // --- #8 impor Need ---

    @Test
    fun replaceAllData_unfulfilledNeedWithLinkedTx_dropsLinkAndCanBeToggled() = runTest {
        val tx = TransactionEntity(
            id = 10,
            title = "Buku",
            amount = 50_000L,
            type = CategoryCatalog.TYPE_EXPENSE,
            category = "Study",
            timestamp = 1_700_000_000_000L,
            needId = 1,
            walletSource = CategoryCatalog.WALLET_TUNAI
        )
        val need = NeedEntity(
            id = 1,
            name = "Buku",
            estimatedCost = 50_000L,
            category = "Study",
            isFulfilled = false,
            createdAt = 1_700_000_000_000L,
            linkedTxId = 10
        )
        repo.replaceAllData(listOf(tx), listOf(need))

        val imported = repo.getAllNeedsOnce().single()
        assertFalse(imported.isFulfilled)
        assertNull(imported.linkedTxId)

        val toggled = repo.toggleNeedFulfilledDetailed(imported)
        assertTrue(toggled.isNowFulfilled)
        val after = repo.getNeedById(imported.id)
        assertNotNull(after)
        assertTrue(after!!.isFulfilled)
        assertNotNull(after.linkedTxId)
    }

    // --- #2 penyesuaian saldo dari data segar ---

    @Test
    fun adjustment_fromFreshTransactions_landsExactlyOnTarget() = runTest {
        val now = 1_700_000_000_000L
        repo.insertTransaction(
            TransactionEntity(
                title = "Gaji",
                amount = 300_000L,
                type = CategoryCatalog.TYPE_INCOME,
                category = "Salary / Freelance",
                timestamp = now,
                walletSource = CategoryCatalog.WALLET_TUNAI
            )
        )
        // Transaksi masuk "setelah snapshot UI basi": delta harus dihitung dari DB, bukan dari snapshot.
        repo.insertTransaction(
            TransactionEntity(
                title = "Bonus",
                amount = 200_000L,
                type = CategoryCatalog.TYPE_INCOME,
                category = "Salary / Freelance",
                timestamp = now + 1_000L,
                walletSource = CategoryCatalog.WALLET_TUNAI
            )
        )

        val pockets = repo.getAllPocketsOnce()
        val names = pockets.map { it.name }
        val recorded = BalanceCalculator
            .calculatePocketBalances(repo.getAllTransactionsOnce(), names)
            .associate { it.walletSource to it.balance }
        assertEquals(500_000L, recorded[CategoryCatalog.WALLET_TUNAI])

        val target = mapOf(CategoryCatalog.WALLET_TUNAI to 120_000L)
        val adjustments = BalanceCalculator.buildPocketAdjustmentTransactions(
            recordedPocketBalances = recorded,
            targetPocketBalances = target,
            defaultTitle = "Adjustment",
            note = "",
            timestamp = now + 2_000L,
            walletOrder = names
        )
        assertTrue(adjustments.isNotEmpty())
        repo.adjustPocketBalances(adjustments)

        val finalBalance = BalanceCalculator
            .calculatePocketBalances(repo.getAllTransactionsOnce(), names)
            .first { it.walletSource == CategoryCatalog.WALLET_TUNAI }
            .balance
        assertEquals(120_000L, finalBalance)
    }

    // --- #3 ekspor DOCX ke stream ketat ---

    /** Meniru provider SAF yang melempar IOException bila flush/write dipanggil setelah close. */
    private class StrictStream : ByteArrayOutputStream() {
        var closed = false
            private set

        override fun write(b: Int) {
            if (closed) throw IOException("write after close")
            super.write(b)
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            if (closed) throw IOException("write after close")
            super.write(b, off, len)
        }

        override fun flush() {
            if (closed) throw IOException("flush after close")
            super.flush()
        }

        override fun close() {
            closed = true
        }
    }

    @Test
    fun writeMonthlyReportDocx_toStrictStream_writesValidZipAndClosesOnce() {
        val input = DocxReportGenerator.MonthlyReportInput(
            monthLabel = "Test",
            isIndonesian = false,
            pocketBalances = listOf(PocketBalance("Cash", 50_000L, 100_000L, 50_000L)),
            periodSummary = BalanceSummary(balance = 50_000L, income = 100_000L, expense = 50_000L),
            overallBalance = 50_000L,
            openingBalance = 0L,
            monthTransactions = listOf(
                TransactionEntity(1, "Gaji", 100_000L, CategoryCatalog.TYPE_INCOME, "Salary / Freelance", "", 1_700_000_000_000L, walletSource = "Cash"),
                TransactionEntity(2, "Makan", 50_000L, CategoryCatalog.TYPE_EXPENSE, "Food & Drinks", "", 1_700_000_001_000L, walletSource = "Cash")
            ),
            monthNeeds = emptyList()
        )
        val out = StrictStream()
        DocxReportGenerator.writeMonthlyReportDocx(out, input)
        assertTrue(out.closed)

        val entries = mutableListOf<String>()
        ZipInputStream(out.toByteArray().inputStream()).use { zip ->
            var e = zip.nextEntry
            while (e != null) {
                entries += e.name
                e = zip.nextEntry
            }
        }
        assertTrue(entries.containsAll(listOf("[Content_Types].xml", "_rels/.rels", "word/document.xml")))

        // exportTo di ViewModel membungkus flush pasca-write dengan try/catch IOException.
        var swallowed = false
        try { out.flush() } catch (_: IOException) { swallowed = true }
        assertTrue(swallowed)
    }
}
