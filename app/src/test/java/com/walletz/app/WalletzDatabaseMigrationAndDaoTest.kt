package com.walletz.app

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.walletz.app.data.CategoryCatalog
import com.walletz.app.data.WalletzDatabase
import com.walletz.app.data.WalletzRepository
import com.walletz.app.data.dao.WalletzDao
import com.walletz.app.data.entity.NeedEntity
import com.walletz.app.data.entity.PocketEntity
import com.walletz.app.data.entity.TransactionEntity
import com.walletz.app.util.BalanceCalculator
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WalletzDatabaseMigrationAndDaoTest {

    private lateinit var context: Context
    private lateinit var db: WalletzDatabase
    private lateinit var repo: WalletzRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, WalletzDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        // DB in-memory tidak memakai SEED_CALLBACK produksi: seed pocket default secara eksplisit
        // (idempotent: INSERT OR IGNORE pada nama unik).
        WalletzDatabase.seedDefaultPockets(db.openHelper.writableDatabase)
        repo = WalletzRepository(db.walletzDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun migrations_v1ToV6_preserveExistingDataSeedPocketsAndValidateSchema() {
        val dbName = "migration_test.db"
        context.deleteDatabase(dbName)

        // Create v1 database manually
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(sqDb: SupportSQLiteDatabase) {
                    sqDb.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS transactions (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            title TEXT NOT NULL,
                            amount INTEGER NOT NULL,
                            type TEXT NOT NULL,
                            category TEXT NOT NULL,
                            note TEXT NOT NULL,
                            timestamp INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    sqDb.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS needs (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            name TEXT NOT NULL,
                            estimated_cost INTEGER NOT NULL,
                            category TEXT NOT NULL,
                            is_fulfilled INTEGER NOT NULL,
                            created_at INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    sqDb.execSQL(
                        "INSERT INTO transactions (id, title, amount, type, category, note, timestamp) VALUES (1, 'Nasi Goreng', 15000, 'EXPENSE', 'Makan & Minum', '', 1700000000000)"
                    )
                }

                override fun onUpgrade(sqDb: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val rawDb = helper.writableDatabase
        WalletzDatabase.MIGRATION_1_2.migrate(rawDb)
        WalletzDatabase.MIGRATION_2_3.migrate(rawDb)
        WalletzDatabase.MIGRATION_3_4.migrate(rawDb)
        // Pocket kustom dari data lama (v4): wallet yang hanya muncul di transaksi harus ditemukan
        // oleh MIGRATION_4_5 dan dijadikan pocket, dengan nama yang sudah dinormalisasi.
        rawDb.execSQL(
            "INSERT INTO transactions (title, amount, type, category, note, timestamp, walletSource, is_transfer_out) " +
                "VALUES ('Top Up', 5000, 'EXPENSE', 'Lainnya', 'Dari daftar kebutuhan', 1700000001000, 'gopay', 0)"
        )
        WalletzDatabase.MIGRATION_4_5.migrate(rawDb)
        // Simulasikan data v5 dengan pocket Tabungan/Darurat serta judul penyesuaian & catatan sistem lama
        rawDb.execSQL("INSERT INTO pockets (name, sort_order, icon_key, color_hex) VALUES ('Tabungan', 4, 'savings', '#5FD3A0')")
        rawDb.execSQL(
            "INSERT INTO transactions (title, amount, type, category, note, timestamp, walletSource, is_transfer_out) " +
                "VALUES ('Penyesuaian Saldo (Tabungan)', 25000, 'INCOME', 'Penyesuaian', 'Penyesuaian saldo manual', 1700000002000, 'Tabungan', 0)"
        )
        WalletzDatabase.MIGRATION_5_6.migrate(rawDb)
        WalletzDatabase.MIGRATION_6_7.migrate(rawDb)
        rawDb.version = WalletzDatabase.DB_VERSION
        rawDb.close()

        // Open with Room to verify full schema validation against WalletzDatabase v5 (termasuk tabel pockets)
        val migratedRoomDb = Room.databaseBuilder(context, WalletzDatabase::class.java, dbName)
            .addMigrations(
                WalletzDatabase.MIGRATION_1_2,
                WalletzDatabase.MIGRATION_2_3,
                WalletzDatabase.MIGRATION_3_4,
                WalletzDatabase.MIGRATION_4_5,
                WalletzDatabase.MIGRATION_5_6,
                WalletzDatabase.MIGRATION_6_7
            )
            .allowMainThreadQueries()
            .build()

        runTest {
            val txs = migratedRoomDb.walletzDao().getAllTransactionsOnce().sortedBy { it.timestamp }
            assertEquals(3, txs.size)
            assertEquals("Nasi Goreng", txs[0].title)
            assertEquals("Food & Drinks", txs[0].category)
            assertEquals(CategoryCatalog.WALLET_TUNAI, txs[0].walletSource)
            assertFalse(txs[0].isTransferOut)
            assertNull(txs[0].transferGroupId)

            assertEquals("From needs list", txs[1].note)
            assertEquals("GoPay", txs[1].walletSource)

            assertEquals("Balance Adjustment (Savings)", txs[2].title)
            assertEquals(CategoryCatalog.CATEGORY_ADJUSTMENT, txs[2].category)
            assertEquals("Manual balance adjustment", txs[2].note)
            assertEquals("Savings", txs[2].walletSource)

            val pockets = migratedRoomDb.walletzDao().getAllPocketsOnce()
            assertEquals(
                listOf(
                    CategoryCatalog.WALLET_TUNAI,
                    CategoryCatalog.WALLET_SHOPEEPAY,
                    CategoryCatalog.WALLET_OVO,
                    "GoPay",
                    "Savings"
                ),
                pockets.map { it.name }
            )
            assertEquals(listOf(0, 1, 2, 3, 4), pockets.map { it.sortOrder })
        }

        migratedRoomDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun needConversionToggleAndUndo_maintainAtomicConsistency() = runTest {
        val needId = repo.insertNeed(
            NeedEntity(
                name = "Buku Algoritma",
                estimatedCost = 85_000L,
                category = "Study & Tasks",
                createdAt = 1000L
            )
        )
        val insertedNeed = repo.getAllNeedsOnce().first { it.id == needId }

        // Check need -> records expense and links transaction
        val firstToggle = repo.toggleNeedFulfilled(insertedNeed, "Dari daftar", CategoryCatalog.WALLET_SHOPEEPAY)
        assertTrue(firstToggle)

        val updatedNeed = repo.getAllNeedsOnce().first { it.id == needId }
        assertTrue(updatedNeed.isFulfilled)
        val linkedTxId = updatedNeed.linkedTxId
        assertNotNull(linkedTxId)

        val linkedTx = repo.getAllTransactionsOnce().first { it.id == linkedTxId }
        assertEquals(CategoryCatalog.WALLET_SHOPEEPAY, linkedTx.walletSource)

        // Delete transaction -> unfulfills need, then Undo -> re-fulfills need
        val deleteRes = repo.deleteTransaction(linkedTx)
        assertNotNull(deleteRes.unfulfilledNeed)
        assertFalse(repo.getAllNeedsOnce().first { it.id == needId }.isFulfilled)

        repo.restoreTransactions(deleteRes.deletedTransactions, deleteRes.unfulfilledNeed)
        val reFulfilledNeed = repo.getAllNeedsOnce().first { it.id == needId }
        assertTrue(reFulfilledNeed.isFulfilled)
        assertNotNull(reFulfilledNeed.linkedTxId)

        // Uncheck need -> deletes linked expense transaction & restores balance
        val uncheckRes = repo.toggleNeedFulfilled(reFulfilledNeed, "Dari daftar", CategoryCatalog.WALLET_SHOPEEPAY)
        assertFalse(uncheckRes)
        val uncheckedNeed = repo.getAllNeedsOnce().first { it.id == needId }
        assertFalse(uncheckedNeed.isFulfilled)
        assertNull(uncheckedNeed.linkedTxId)
        assertTrue(repo.getAllTransactionsOnce().isEmpty())

        // Re-check need -> creates new expense transaction & deducts balance again
        val recheckRes = repo.toggleNeedFulfilled(uncheckedNeed, "Dari daftar", CategoryCatalog.WALLET_OVO)
        assertTrue(recheckRes)
        val recheckedNeed = repo.getAllNeedsOnce().first { it.id == needId }
        assertTrue(recheckedNeed.isFulfilled)
        assertNotNull(recheckedNeed.linkedTxId)
        val newTx = repo.getAllTransactionsOnce().single()
        assertEquals(CategoryCatalog.WALLET_OVO, newTx.walletSource)
    }

    @Test
    fun transferPair_savesDeletesAndRestoresAtomically() = runTest {
        repo.saveTransferPair(
            existingGroupId = null,
            title = "Top Up OVO",
            amount = 200_000L,
            fromWallet = CategoryCatalog.WALLET_TUNAI,
            toWallet = CategoryCatalog.WALLET_OVO,
            note = "Transfer harian",
            timestamp = 5000L
        )

        val txs = repo.getAllTransactionsOnce()
        assertEquals(2, txs.size)
        val groupId = txs[0].transferGroupId
        assertNotNull(groupId)
        assertEquals(groupId, txs[1].transferGroupId)

        // Deleting one row deletes the entire paired transfer
        val delRes = repo.deleteTransaction(txs[0])
        assertEquals(2, delRes.deletedTransactions.size)
        assertTrue(repo.getAllTransactionsOnce().isEmpty())

        // Undo restores both rows
        repo.restoreTransactions(delRes.deletedTransactions)
        assertEquals(2, repo.getAllTransactionsOnce().size)
    }

    @Test
    fun replaceAllData_remapsNeedAndTransactionIds() = runTest {
        val oldNeed = NeedEntity(
            id = 999L,
            name = "Mouse Wireless",
            estimatedCost = 120_000L,
            category = "Study & Tasks",
            isFulfilled = true,
            createdAt = 1000L,
            linkedTxId = 888L
        )
        val oldTx = TransactionEntity(
            id = 888L,
            title = "Mouse Wireless",
            amount = 120_000L,
            type = CategoryCatalog.TYPE_EXPENSE,
            category = "Study & Tasks",
            timestamp = 2000L,
            needId = 999L,
            walletSource = CategoryCatalog.WALLET_OVO
        )
        repo.replaceAllData(
            transactions = listOf(oldTx),
            needs = listOf(oldNeed)
        )

        val newNeed = repo.getAllNeedsOnce().single()
        val newTx = repo.getAllTransactionsOnce().single()

        assertEquals(newTx.id, newNeed.linkedTxId)
        assertEquals(newNeed.id, newTx.needId)
    }

    // --- Pocket kustom ---

    @Test
    fun addPocket_normalizesAliasesRejectsDuplicatesAndCapsLength() = runTest {
        // "cash" adalah alias "Tunai": harus ditolak sebagai duplikat, bukan disimpan sebagai pocket
        // yang transaksinya tidak akan pernah cocok.
        assertEquals(WalletzDao.PocketMutationResult.DUPLICATE_NAME, repo.addPocket("cash", "cash", "#D8C9A3"))
        assertEquals(WalletzDao.PocketMutationResult.EMPTY_NAME, repo.addPocket("   ", "cash", "#D8C9A3"))

        assertEquals(WalletzDao.PocketMutationResult.SUCCESS, repo.addPocket("  gopay ", "card", "#5FD3A0"))
        assertEquals(WalletzDao.PocketMutationResult.DUPLICATE_NAME, repo.addPocket("GOPAY", "card", "#5FD3A0"))

        val long = "A".repeat(CategoryCatalog.MAX_POCKET_NAME_LENGTH + 16)
        assertEquals(WalletzDao.PocketMutationResult.SUCCESS, repo.addPocket(long, "bank", "#60A5FA"))

        val names = repo.getAllPocketsOnce().map { it.name }
        assertEquals(
            listOf(
                CategoryCatalog.WALLET_TUNAI,
                CategoryCatalog.WALLET_SHOPEEPAY,
                CategoryCatalog.WALLET_OVO,
                "GoPay",
                "A".repeat(CategoryCatalog.MAX_POCKET_NAME_LENGTH)
            ),
            names
        )
    }

    @Test
    fun renamePocket_cascadesToTransactionsTransferPeersAndAdjustmentTitles() = runTest {
        assertEquals(WalletzDao.PocketMutationResult.SUCCESS, repo.addPocket("Dompet", "cash", "#D8C9A3"))
        val dompetId = repo.getAllPocketsOnce().first { it.name == "Dompet" }.id

        repo.insertTransaction(
            TransactionEntity(
                title = "Jajan", amount = 10_000L, type = CategoryCatalog.TYPE_EXPENSE,
                category = "Food & Drinks", timestamp = 1000L, walletSource = "Dompet"
            )
        )
        repo.insertTransaction(
            TransactionEntity(
                title = "Penyesuaian (Dompet)", amount = 500L, type = CategoryCatalog.TYPE_INCOME,
                category = CategoryCatalog.CATEGORY_ADJUSTMENT, timestamp = 2000L, walletSource = "Dompet"
            )
        )
        repo.saveTransferPair(
            existingGroupId = null, title = "Isi Dompet", amount = 20_000L,
            fromWallet = CategoryCatalog.WALLET_TUNAI, toWallet = "Dompet", note = "", timestamp = 3000L
        )
        // Input "bca" harus tersimpan sebagai "BCA" (sama dengan normalisasi transaksi).
        val (result, oldName) = repo.renamePocket(dompetId, "bca")
        assertEquals(WalletzDao.PocketMutationResult.SUCCESS, result)
        assertEquals("Dompet", oldName)
        assertEquals("BCA", repo.getAllPocketsOnce().first { it.id == dompetId }.name)

        val txs = repo.getAllTransactionsOnce()
        assertEquals(0, txs.count { it.walletSource.equals("Dompet", ignoreCase = true) })
        assertEquals(0, txs.count { it.transferPeerWallet.equals("Dompet", ignoreCase = true) })
        assertEquals(3, txs.count { it.walletSource == "BCA" })
        assertEquals(
            "Penyesuaian (BCA)",
            txs.first { it.category == CategoryCatalog.CATEGORY_ADJUSTMENT }.title
        )

        // Rename ke nama pocket lain (case-insensitive) ditolak.
        assertEquals(
            WalletzDao.PocketMutationResult.DUPLICATE_NAME,
            repo.renamePocket(dompetId, "tunai").first
        )
    }

    @Test
    fun deletePocket_mergesTransactionsIntoCashAndGuardsLastPocket() = runTest {
        assertEquals(WalletzDao.PocketMutationResult.SUCCESS, repo.addPocket("Dompet", "cash", "#D8C9A3"))
        val dompetId = repo.getAllPocketsOnce().first { it.name == "Dompet" }.id
        repo.insertTransaction(
            TransactionEntity(
                title = "Jajan", amount = 10_000L, type = CategoryCatalog.TYPE_EXPENSE,
                category = "Food & Drinks", timestamp = 1000L, walletSource = "Dompet"
            )
        )
        assertEquals(1, repo.countTransactionsForWallet("Dompet"))

        val (result, deletedName) = repo.deletePocket(dompetId)
        assertEquals(WalletzDao.PocketMutationResult.SUCCESS, result)
        assertEquals("Dompet", deletedName)
        assertEquals(
            listOf(CategoryCatalog.WALLET_TUNAI, CategoryCatalog.WALLET_SHOPEEPAY, CategoryCatalog.WALLET_OVO),
            repo.getAllPocketsOnce().map { it.name }
        )
        assertEquals(CategoryCatalog.WALLET_TUNAI, repo.getAllTransactionsOnce().single().walletSource)

        // Hapus semua pocket selain Tunai: yang tersisa hanya Tunai.
        repo.getAllPocketsOnce().drop(1).forEach { repo.deletePocket(it.id) }
        val last = repo.getAllPocketsOnce().single()
        assertEquals(CategoryCatalog.WALLET_TUNAI, last.name)

        // Tunai terkunci: tidak bisa dihapus meskipun tinggal satu-satunya pocket.
        assertEquals(WalletzDao.PocketMutationResult.LOCKED_POCKET, repo.deletePocket(last.id).first)
        assertEquals(1, repo.getAllPocketsOnce().size)
        assertEquals(CategoryCatalog.WALLET_TUNAI, repo.getAllTransactionsOnce().single().walletSource)
    }

    @Test
    fun cashPocket_isLockedAgainstRenameEditAndDelete() = runTest {
        val cash = repo.getAllPocketsOnce().first { CategoryCatalog.isCashPocket(it) }

        // Rename, ganti ikon/warna, dan hapus semuanya ditolak.
        assertEquals(
            WalletzDao.PocketMutationResult.LOCKED_POCKET,
            repo.renamePocket(cash.id, "Dompet Utama").first
        )
        assertEquals(
            WalletzDao.PocketMutationResult.LOCKED_POCKET,
            repo.renamePocket(cash.id, CategoryCatalog.WALLET_TUNAI, "bank", "#60A5FA").first
        )
        assertEquals(WalletzDao.PocketMutationResult.LOCKED_POCKET, repo.deletePocket(cash.id).first)

        val after = repo.getAllPocketsOnce().first { it.id == cash.id }
        assertEquals(cash, after)
    }

    @Test
    fun ensureCashPocketExists_restoresDeletedCashAtTopAndReattachesTransactions() = runTest {
        // Simulasi data lama: Cash sempat dihapus langsung dari tabel (sebelum fitur kunci).
        val cash = repo.getAllPocketsOnce().first { CategoryCatalog.isCashPocket(it) }
        db.walletzDao().deletePocket(cash)
        repo.insertTransaction(
            TransactionEntity(
                title = "Jajan", amount = 5_000L, type = CategoryCatalog.TYPE_EXPENSE,
                category = "Food & Drinks", timestamp = 1000L, walletSource = "tunai"
            )
        )
        assertTrue(repo.getAllPocketsOnce().none { CategoryCatalog.isCashPocket(it) })

        repo.ensureCashPocketExists()

        val pockets = repo.getAllPocketsOnce()
        assertEquals(CategoryCatalog.WALLET_TUNAI, pockets.first().name)
        assertEquals(listOf(0, 1, 2), pockets.map { it.sortOrder })
        assertEquals(1, pockets.count { CategoryCatalog.isCashPocket(it) })
        assertEquals(CategoryCatalog.WALLET_TUNAI, repo.getAllTransactionsOnce().single().walletSource)

        // Idempotent: panggilan kedua tidak membuat duplikat.
        repo.ensureCashPocketExists()
        assertEquals(1, repo.getAllPocketsOnce().count { CategoryCatalog.isCashPocket(it) })
    }

    @Test
    fun replaceAllData_alwaysKeepsCashPocketEvenWhenImportOmitsIt() = runTest {
        val imported = PocketEntity(id = 3L, name = "Savings", sortOrder = 0, iconKey = "savings", colorHex = "#5FD3A0")
        repo.replaceAllData(transactions = emptyList(), needs = emptyList(), importedPockets = listOf(imported))

        val names = repo.getAllPocketsOnce().map { it.name }
        assertEquals(listOf(CategoryCatalog.WALLET_TUNAI, "Savings"), names)
    }

    @Test
    fun replaceAllData_importsPocketsAndCreatesPocketsForReferencedWallets() = runTest {
        val importedPocket = PocketEntity(
            id = 7L, name = "Savings", sortOrder = 0, iconKey = "savings", colorHex = "#5FD3A0"
        )
        val tx = TransactionEntity(
            id = 1L, title = "Bayar", amount = 1_000L, type = CategoryCatalog.TYPE_EXPENSE,
            category = "Other", timestamp = 1000L, walletSource = "dana"
        )

        repo.replaceAllData(
            transactions = listOf(tx),
            needs = emptyList(),
            importedPockets = listOf(importedPocket)
        )

        val pockets = repo.getAllPocketsOnce()
        // Pocket dari CSV dipertahankan; wallet yang hanya muncul di transaksi dibuatkan pocket;
        // Cash terkunci selalu ada di urutan teratas meski tidak ada di backup.
        assertEquals(listOf(CategoryCatalog.WALLET_TUNAI, "Savings", "DANA"), pockets.map { it.name })
        assertEquals("DANA", repo.getAllTransactionsOnce().single().walletSource)
    }

    @Test
    fun restoreTransactions_recreatesMissingPocketInsteadOfLeavingOrphanWallet() = runTest {
        assertEquals(WalletzDao.PocketMutationResult.SUCCESS, repo.addPocket("Dompet", "cash", "#D8C9A3"))
        val dompetId = repo.getAllPocketsOnce().first { it.name == "Dompet" }.id
        repo.insertTransaction(
            TransactionEntity(
                title = "Jajan", amount = 10_000L, type = CategoryCatalog.TYPE_EXPENSE,
                category = "Food & Drinks", timestamp = 1000L, walletSource = "Dompet"
            )
        )

        // Hapus transaksi, lalu hapus pocket-nya sebelum Undo ditekan.
        val deleted = repo.deleteTransaction(repo.getAllTransactionsOnce().single())
        repo.deletePocket(dompetId)
        assertTrue(repo.getAllPocketsOnce().none { it.name == "Dompet" })

        repo.restoreTransactions(deleted.deletedTransactions)

        assertEquals("Dompet", repo.getAllTransactionsOnce().single().walletSource)
        assertTrue(repo.getAllPocketsOnce().any { it.name == "Dompet" })
    }

    @Test
    fun deleteTransactionsInRange_unfulfillsLinkedNeedsAndRestoresOnUndo() = runTest {
        val needId = repo.insertNeed(
            NeedEntity(
                name = "Kuota Bulanan",
                estimatedCost = 50_000L,
                category = "Other",
                createdAt = 1_000L
            )
        )
        val need = repo.getAllNeedsOnce().first { it.id == needId }
        repo.toggleNeedFulfilled(need, "Reset test", CategoryCatalog.WALLET_TUNAI)

        val linkedTx = repo.getAllTransactionsOnce().single()
        assertTrue(repo.getAllNeedsOnce().first { it.id == needId }.isFulfilled)

        val deletedCount = repo.deleteTransactionsInRange(0L, Long.MAX_VALUE)
        assertEquals(1, deletedCount)
        assertTrue(repo.getAllTransactionsOnce().isEmpty())

        val afterResetNeed = repo.getAllNeedsOnce().first { it.id == needId }
        assertFalse(afterResetNeed.isFulfilled)
        assertNull(afterResetNeed.linkedTxId)

        // Undo reset bulan -> transaksi & status pemenuhan kebutuhan ikut pulih
        repo.restoreTransactions(listOf(linkedTx))
        val restoredNeed = repo.getAllNeedsOnce().first { it.id == needId }
        assertTrue(restoredNeed.isFulfilled)
        assertNotNull(restoredNeed.linkedTxId)
    }

    @Test
    fun saveSingleTransaction_clearsNeedLinkWhenConvertedToIncome() = runTest {
        val needId = repo.insertNeed(
            NeedEntity(
                name = "Flashdisk",
                estimatedCost = 75_000L,
                category = "Study & Tasks",
                createdAt = 1_000L
            )
        )
        val need = repo.getAllNeedsOnce().first { it.id == needId }
        repo.toggleNeedFulfilled(need, "", CategoryCatalog.WALLET_TUNAI)
        val tx = repo.getAllTransactionsOnce().single()

        repo.saveSingleTransaction(
            existingId = tx.id,
            existingTransferGroupId = null,
            title = "Refund Flashdisk",
            amount = 75_000L,
            type = CategoryCatalog.TYPE_INCOME,
            category = "Other",
            note = "Konversi ke pemasukan",
            timestamp = tx.timestamp,
            needId = null,
            walletSource = CategoryCatalog.WALLET_TUNAI
        )

        val updatedTx = repo.getAllTransactionsOnce().single()
        assertEquals(CategoryCatalog.TYPE_INCOME, updatedTx.type)
        assertNull(updatedTx.needId)

        val unlinkedNeed = repo.getAllNeedsOnce().first { it.id == needId }
        assertFalse(unlinkedNeed.isFulfilled)
        assertNull(unlinkedNeed.linkedTxId)
    }

    @Test
    fun deletePocket_movesToCashEvenIfNotFirst() = runTest {
        assertEquals(WalletzDao.PocketMutationResult.SUCCESS, repo.addPocket("Dompet", "cash", "#D8C9A3"))
        val dompetId = repo.getAllPocketsOnce().first { it.name == "Dompet" }.id
        repo.insertTransaction(
            TransactionEntity(
                title = "Jajan", amount = 10_000L, type = CategoryCatalog.TYPE_EXPENSE,
                category = "Food & Drinks", timestamp = 1000L, walletSource = "Dompet"
            )
        )

        // Simulasi data lama: Cash pernah digeser ke bawah sehingga pocket pertama bukan Cash.
        val cash = repo.getAllPocketsOnce().first { CategoryCatalog.isCashPocket(it) }
        db.walletzDao().updatePocket(cash.copy(sortOrder = 10))
        assertEquals(CategoryCatalog.WALLET_SHOPEEPAY, repo.getAllPocketsOnce().first().name)

        val (result, _) = repo.deletePocket(dompetId)
        assertEquals(WalletzDao.PocketMutationResult.SUCCESS, result)

        // Transaksi harus pindah ke Cash, bukan ke pocket pertama (ShopeePay).
        assertEquals(CategoryCatalog.WALLET_TUNAI, repo.getAllTransactionsOnce().single().walletSource)
        assertEquals(0, repo.countTransactionsForWallet(CategoryCatalog.WALLET_SHOPEEPAY))
    }

    @Test
    fun movePocketOrder_keepsCashLockedAtTop() = runTest {
        suspend fun names() = repo.getAllPocketsOnce().map { it.name }
        val pockets = repo.getAllPocketsOnce()
        val cash = pockets.first { CategoryCatalog.isCashPocket(it) }
        val shopee = pockets.first { it.name == CategoryCatalog.WALLET_SHOPEEPAY }
        val ovo = pockets.first { it.name == CategoryCatalog.WALLET_OVO }
        val original = listOf(CategoryCatalog.WALLET_TUNAI, CategoryCatalog.WALLET_SHOPEEPAY, CategoryCatalog.WALLET_OVO)
        assertEquals(original, names())

        // Cash tidak bisa digeser; pocket di bawah Cash tidak bisa naik menimpa posisi 0.
        repo.movePocketOrder(cash.id, moveUp = false)
        assertEquals(original, names())
        repo.movePocketOrder(shopee.id, moveUp = true)
        assertEquals(original, names())

        // Pocket lain tetap bisa saling bertukar.
        repo.movePocketOrder(ovo.id, moveUp = true)
        assertEquals(
            listOf(CategoryCatalog.WALLET_TUNAI, CategoryCatalog.WALLET_OVO, CategoryCatalog.WALLET_SHOPEEPAY),
            names()
        )
    }

    @Test
    fun deletePocket_convertsLegacyUngroupedTransfers() = runTest {
        assertEquals(WalletzDao.PocketMutationResult.SUCCESS, repo.addPocket("Dompet", "cash", "#D8C9A3"))
        val dompetId = repo.getAllPocketsOnce().first { it.name == "Dompet" }.id
        repo.insertTransaction(
            TransactionEntity(
                title = "Gaji", amount = 100_000L, type = CategoryCatalog.TYPE_INCOME,
                category = "Allowance", timestamp = 1000L, walletSource = CategoryCatalog.WALLET_TUNAI
            )
        )
        // Transfer lama TANPA transferGroupId (disisipkan langsung; impor CSV kini menolak data seperti ini).
        repo.insertTransaction(
            TransactionEntity(
                title = "Pindah", amount = 40_000L, type = CategoryCatalog.TYPE_TRANSFER,
                category = CategoryCatalog.CATEGORY_TRANSFER, timestamp = 2000L,
                walletSource = CategoryCatalog.WALLET_TUNAI, transferPeerWallet = "Dompet", isTransferOut = true
            )
        )
        repo.insertTransaction(
            TransactionEntity(
                title = "Pindah", amount = 40_000L, type = CategoryCatalog.TYPE_TRANSFER,
                category = CategoryCatalog.CATEGORY_TRANSFER, timestamp = 2000L,
                walletSource = "Dompet", transferPeerWallet = CategoryCatalog.WALLET_TUNAI, isTransferOut = false
            )
        )
        val totalBefore = BalanceCalculator.calculateSummary(repo.getAllTransactionsOnce()).balance
        assertEquals(100_000L, totalBefore)

        val (result, _) = repo.deletePocket(dompetId)
        assertEquals(WalletzDao.PocketMutationResult.SUCCESS, result)

        val after = repo.getAllTransactionsOnce()
        // Tidak ada lagi baris dengan walletSource == transferPeerWallet.
        assertTrue(
            after.none {
                it.transferPeerWallet != null &&
                    it.walletSource.equals(it.transferPeerWallet, ignoreCase = true)
            }
        )
        assertTrue(after.none { it.type == CategoryCatalog.TYPE_TRANSFER })
        // Kaki keluar -> Expense, kaki masuk -> Income, keduanya Adjustment (tidak masuk statistik).
        val converted = after.filter { it.title == "Pindah" }
        assertEquals(2, converted.size)
        assertTrue(converted.all { it.category == CategoryCatalog.CATEGORY_ADJUSTMENT })
        assertEquals(CategoryCatalog.TYPE_EXPENSE, converted.single { it.timestamp == 2000L && it.type == CategoryCatalog.TYPE_EXPENSE }.type)
        assertEquals(1, converted.count { it.type == CategoryCatalog.TYPE_INCOME })
        assertTrue(converted.all { it.transferPeerWallet == null && !it.isTransferOut })
        assertTrue(after.all { it.walletSource == CategoryCatalog.WALLET_TUNAI })
        // Efek saldo tetap: total sama, dan seluruhnya kini ada di Cash.
        assertEquals(totalBefore, BalanceCalculator.calculatePocketBalance(after, CategoryCatalog.WALLET_TUNAI))
        // Penyesuaian tidak dihitung sebagai pemasukan/pengeluaran.
        val summary = BalanceCalculator.calculateSummary(after)
        assertEquals(100_000L, summary.income)
        assertEquals(0L, summary.expense)
    }

    @Test
    fun updateNeedAndLinkedTx_syncsTransaction() = runTest {
        repo.insertTransaction(
            TransactionEntity(
                title = "Gaji", amount = 500_000L, type = CategoryCatalog.TYPE_INCOME,
                category = "Allowance", timestamp = 500L, walletSource = CategoryCatalog.WALLET_TUNAI
            )
        )
        val needId = repo.insertNeed(
            NeedEntity(name = "Buku", estimatedCost = 85_000L, category = "Study & Tasks", createdAt = 1000L)
        )
        val need = repo.getAllNeedsOnce().first { it.id == needId }
        assertTrue(repo.toggleNeedFulfilled(need, "Dari daftar", CategoryCatalog.WALLET_TUNAI))
        val fulfilled = repo.getAllNeedsOnce().first { it.id == needId }
        val linkedId = fulfilled.linkedTxId!!
        val before = repo.getAllTransactionsOnce().first { it.id == linkedId }
        assertEquals(415_000L, BalanceCalculator.calculatePocketBalance(repo.getAllTransactionsOnce(), CategoryCatalog.WALLET_TUNAI))

        repo.updateNeedAndLinkedTx(
            fulfilled.copy(name = "Buku Baru", estimatedCost = 120_000L, category = "Food & Drinks")
        )

        val syncedNeed = repo.getAllNeedsOnce().first { it.id == needId }
        assertEquals("Buku Baru", syncedNeed.name)
        assertEquals(linkedId, syncedNeed.linkedTxId)
        assertTrue(syncedNeed.isFulfilled)
        val syncedTx = repo.getAllTransactionsOnce().first { it.id == linkedId }
        assertEquals("Buku Baru", syncedTx.title)
        assertEquals(120_000L, syncedTx.amount)
        assertEquals("Food & Drinks", syncedTx.category)
        // Field lain tidak berubah.
        assertEquals(before.walletSource, syncedTx.walletSource)
        assertEquals(before.timestamp, syncedTx.timestamp)
        assertEquals(needId, syncedTx.needId)
        assertEquals(CategoryCatalog.TYPE_EXPENSE, syncedTx.type)
        // Saldo pocket menyesuaikan nominal baru: 500.000 - 120.000.
        assertEquals(
            380_000L,
            BalanceCalculator.calculatePocketBalance(repo.getAllTransactionsOnce(), CategoryCatalog.WALLET_TUNAI)
        )
    }

    @Test
    fun updateNeedAndLinkedTx_leavesTransactionsAloneForUnfulfilledNeed() = runTest {
        val needId = repo.insertNeed(
            NeedEntity(name = "Mouse", estimatedCost = 50_000L, category = "Study & Tasks", createdAt = 1000L)
        )
        repo.insertTransaction(
            TransactionEntity(
                title = "Lain", amount = 1_000L, type = CategoryCatalog.TYPE_EXPENSE,
                category = "Other", timestamp = 1000L
            )
        )
        val need = repo.getAllNeedsOnce().first { it.id == needId }

        repo.updateNeedAndLinkedTx(need.copy(name = "Mouse Gaming", estimatedCost = 90_000L))

        val updated = repo.getAllNeedsOnce().first { it.id == needId }
        assertEquals("Mouse Gaming", updated.name)
        assertEquals(90_000L, updated.estimatedCost)
        assertFalse(updated.isFulfilled)
        val tx = repo.getAllTransactionsOnce().single()
        assertEquals("Lain", tx.title)
        assertEquals(1_000L, tx.amount)
    }

    @Test
    fun deleteNeedAndRestore_clearsAndRestoresNeedIdOnLinkedTransaction() = runTest {
        val needId = repo.insertNeed(
            NeedEntity(name = "Buku", estimatedCost = 85_000L, category = "Study & Tasks", createdAt = 1000L)
        )
        val need = repo.getAllNeedsOnce().first { it.id == needId }
        assertTrue(repo.toggleNeedFulfilled(need, "Dari daftar", CategoryCatalog.WALLET_TUNAI))
        val fulfilled = repo.getAllNeedsOnce().first { it.id == needId }
        val linkedId = fulfilled.linkedTxId!!
        assertEquals(needId, repo.getAllTransactionsOnce().first { it.id == linkedId }.needId)

        // Hapus Need: transaksi tetap ada tetapi tidak lagi menunjuk Need yang sudah tidak ada.
        repo.deleteNeed(fulfilled)
        assertTrue(repo.getAllNeedsOnce().isEmpty())
        assertNull(repo.getAllTransactionsOnce().first { it.id == linkedId }.needId)

        // Undo: Need dan tautannya kembali.
        repo.restoreNeed(fulfilled)
        val restored = repo.getAllNeedsOnce().single()
        assertEquals(needId, restored.id)
        assertTrue(restored.isFulfilled)
        assertEquals(linkedId, restored.linkedTxId)
        assertEquals(needId, repo.getAllTransactionsOnce().first { it.id == linkedId }.needId)
    }

    @Test
    fun restoreNeed_unfulfillsNeedWhenLinkedTransactionIsGone() = runTest {
        val needId = repo.insertNeed(
            NeedEntity(name = "Buku", estimatedCost = 85_000L, category = "Study & Tasks", createdAt = 1000L)
        )
        val need = repo.getAllNeedsOnce().first { it.id == needId }
        assertTrue(repo.toggleNeedFulfilled(need, "Dari daftar", CategoryCatalog.WALLET_TUNAI))
        val fulfilled = repo.getAllNeedsOnce().first { it.id == needId }

        repo.deleteNeed(fulfilled)
        // Transaksi tertaut dihapus pengguna sebelum undo ditekan.
        db.walletzDao().deleteTransactionById(fulfilled.linkedTxId!!)

        repo.restoreNeed(fulfilled)
        val restored = repo.getAllNeedsOnce().single()
        assertFalse(restored.isFulfilled)
        assertNull(restored.linkedTxId)
    }

    @Test
    fun replaceAllData_unfulfillsNeedWhenLinkedTransactionIsMissing() = runTest {
        val need = NeedEntity(
            id = 999L,
            name = "Mouse Wireless",
            estimatedCost = 120_000L,
            category = "Study & Tasks",
            isFulfilled = true,
            createdAt = 1000L,
            linkedTxId = 888L // transaksi 888 tidak ikut diimpor
        )
        repo.replaceAllData(transactions = emptyList(), needs = listOf(need))

        val restored = repo.getAllNeedsOnce().single()
        assertFalse(restored.isFulfilled)
        assertNull(restored.linkedTxId)
    }

    @Test
    fun deleteTransaction_twice_returnsNothingToUndoForSingleAndTransfer() = runTest {
        // Transfer: panggilan kedua menemukan grup kosong -> tidak ada kaki yatim untuk di-Undo.
        repo.saveTransferPair(
            existingGroupId = null, title = "Top Up", amount = 10_000L,
            fromWallet = CategoryCatalog.WALLET_TUNAI, toWallet = CategoryCatalog.WALLET_OVO,
            note = "", timestamp = 1000L
        )
        val leg = repo.getAllTransactionsOnce().first()
        assertEquals(2, repo.deleteTransaction(leg).deletedTransactions.size)
        assertTrue(repo.deleteTransaction(leg).deletedTransactions.isEmpty())

        // Tunggal: sama, tidak boleh menghasilkan Undo yang menggandakan baris.
        val id = repo.insertTransaction(
            TransactionEntity(
                title = "Kopi", amount = 5_000L, type = CategoryCatalog.TYPE_EXPENSE,
                category = "Food & Drinks", timestamp = 2000L
            )
        )
        val single = repo.getAllTransactionsOnce().first { it.id == id }
        assertEquals(1, repo.deleteTransaction(single).deletedTransactions.size)
        assertTrue(repo.deleteTransaction(single).deletedTransactions.isEmpty())
        assertTrue(repo.getAllTransactionsOnce().isEmpty())
    }

    @Test
    fun deleteTransaction_doesNotUnfulfillNeedLinkedToAnotherTransaction() = runTest {
        val needId = repo.insertNeed(
            NeedEntity(name = "Buku", estimatedCost = 50_000L, category = "Study & Tasks", createdAt = 1L)
        )
        repo.toggleNeedFulfilled(repo.getAllNeedsOnce().first { it.id == needId }, "", CategoryCatalog.WALLET_TUNAI)
        val need = repo.getAllNeedsOnce().first { it.id == needId }
        val ownerId = need.linkedTxId!!

        // Transaksi lain dengan needId sama (mis. hasil impor): hapus tidak boleh membatalkan Need.
        val strayId = repo.insertTransaction(
            TransactionEntity(
                title = "Stray", amount = 1_000L, type = CategoryCatalog.TYPE_EXPENSE,
                category = "Other", timestamp = 3000L, needId = needId
            )
        )
        val stray = repo.getAllTransactionsOnce().first { it.id == strayId }
        val res = repo.deleteTransaction(stray)
        assertNull(res.unfulfilledNeed)
        val after = repo.getAllNeedsOnce().first { it.id == needId }
        assertTrue(after.isFulfilled)
        assertEquals(ownerId, after.linkedTxId)
    }

    @Test
    fun saveSingleTransaction_editOfNonOwnerDoesNotUnfulfillNeed() = runTest {
        val needId = repo.insertNeed(
            NeedEntity(name = "Pulsa", estimatedCost = 20_000L, category = "Other", createdAt = 1L)
        )
        repo.toggleNeedFulfilled(repo.getAllNeedsOnce().first { it.id == needId }, "", CategoryCatalog.WALLET_TUNAI)
        val ownerId = repo.getAllNeedsOnce().first { it.id == needId }.linkedTxId!!

        val strayId = repo.insertTransaction(
            TransactionEntity(
                title = "Stray", amount = 1_000L, type = CategoryCatalog.TYPE_EXPENSE,
                category = "Other", timestamp = 3000L, needId = needId
            )
        )
        // Edit stray: lepas needId. Need milik transaksi lain harus tetap terpenuhi.
        repo.saveSingleTransaction(
            existingId = strayId, existingTransferGroupId = null, title = "Stray", amount = 1_000L,
            type = CategoryCatalog.TYPE_EXPENSE, category = "Other", note = "", timestamp = 3000L,
            needId = null, walletSource = CategoryCatalog.WALLET_TUNAI
        )
        val after = repo.getAllNeedsOnce().first { it.id == needId }
        assertTrue(after.isFulfilled)
        assertEquals(ownerId, after.linkedTxId)
    }

    @Test
    fun uncheckNeed_returnsDeletedTransactionForUndo() = runTest {
        val needId = repo.insertNeed(
            NeedEntity(name = "Sepatu", estimatedCost = 100_000L, category = "Other", createdAt = 1L)
        )
        repo.toggleNeedFulfilled(repo.getAllNeedsOnce().first { it.id == needId }, "", CategoryCatalog.WALLET_TUNAI)
        val fulfilled = repo.getAllNeedsOnce().first { it.id == needId }

        val result = repo.toggleNeedFulfilledDetailed(fulfilled, "", CategoryCatalog.WALLET_TUNAI)
        assertFalse(result.isNowFulfilled)
        val deletion = result.deletion
        assertNotNull(deletion)
        assertEquals(1, deletion!!.deletedTransactions.size)
        assertNotNull(deletion.unfulfilledNeed)
        assertTrue(repo.getAllTransactionsOnce().isEmpty())

        // Undo memulihkan transaksi dan status Need.
        repo.restoreTransactions(deletion.deletedTransactions, deletion.unfulfilledNeed)
        assertEquals(1, repo.getAllTransactionsOnce().size)
        assertTrue(repo.getAllNeedsOnce().first { it.id == needId }.isFulfilled)
    }

    @Test
    fun saveTransferPair_returnsFalseForSamePocketOrNonPositiveAmount() = runTest {
        assertFalse(
            repo.saveTransferPair(
                existingGroupId = null, title = "x", amount = 1_000L,
                fromWallet = CategoryCatalog.WALLET_TUNAI, toWallet = "cash", note = "", timestamp = 1L
            )
        )
        assertFalse(
            repo.saveTransferPair(
                existingGroupId = null, title = "x", amount = 0L,
                fromWallet = CategoryCatalog.WALLET_TUNAI, toWallet = CategoryCatalog.WALLET_OVO,
                note = "", timestamp = 1L
            )
        )
        assertTrue(repo.getAllTransactionsOnce().isEmpty())
        assertTrue(
            repo.saveTransferPair(
                existingGroupId = null, title = "x", amount = 1_000L,
                fromWallet = CategoryCatalog.WALLET_TUNAI, toWallet = CategoryCatalog.WALLET_OVO,
                note = "", timestamp = 1L
            )
        )
    }

    @Test
    fun deletePocket_renamesAdjustmentTitleSuffixToFallback() = runTest {
        assertEquals(WalletzDao.PocketMutationResult.SUCCESS, repo.addPocket("Dompet", "cash", "#D8C9A3"))
        val dompetId = repo.getAllPocketsOnce().first { it.name == "Dompet" }.id
        repo.insertTransaction(
            TransactionEntity(
                title = "Balance Adjustment (Dompet)", amount = 500L, type = CategoryCatalog.TYPE_INCOME,
                category = CategoryCatalog.CATEGORY_ADJUSTMENT, timestamp = 2000L, walletSource = "Dompet"
            )
        )
        assertEquals(WalletzDao.PocketMutationResult.SUCCESS, repo.deletePocket(dompetId).first)
        val tx = repo.getAllTransactionsOnce().single()
        assertEquals(CategoryCatalog.WALLET_TUNAI, tx.walletSource)
        assertEquals("Balance Adjustment (${CategoryCatalog.WALLET_TUNAI})", tx.title)
    }

    @Test
    fun snapshot_returnsTransactionsNeedsAndPocketsTogether() = runTest {
        repo.insertTransaction(
            TransactionEntity(
                title = "A", amount = 1L, type = CategoryCatalog.TYPE_INCOME,
                category = "Other", timestamp = 1L
            )
        )
        repo.insertNeed(NeedEntity(name = "N", estimatedCost = 1L, category = "Other", createdAt = 1L))
        val snap = repo.getSnapshot()
        assertEquals(1, snap.transactions.size)
        assertEquals(1, snap.needs.size)
        assertTrue(snap.pockets.isNotEmpty())
    }

    @Test
    fun getInstance_returnsSingleInstanceUnderConcurrentAccess() {
        val field = WalletzDatabase::class.java.getDeclaredField("INSTANCE").apply { isAccessible = true }
        (field.get(null) as? WalletzDatabase)?.close()
        field.set(null, null)

        val threads = 16
        val start = java.util.concurrent.CountDownLatch(1)
        val pool = java.util.concurrent.Executors.newFixedThreadPool(threads)
        try {
            val futures = (1..threads).map {
                pool.submit<WalletzDatabase> {
                    start.await()
                    WalletzDatabase.getInstance(context)
                }
            }
            start.countDown()
            val instances = futures.map { it.get(10, java.util.concurrent.TimeUnit.SECONDS) }
            assertEquals(1, instances.map { System.identityHashCode(it) }.toSet().size)
        } finally {
            pool.shutdownNow()
            (field.get(null) as? WalletzDatabase)?.close()
            field.set(null, null)
        }
    }
}
