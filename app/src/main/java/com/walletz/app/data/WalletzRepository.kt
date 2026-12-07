package com.walletz.app.data

import android.content.Context
import com.walletz.app.data.dao.WalletzDao
import com.walletz.app.data.entity.NeedEntity
import com.walletz.app.data.entity.PocketEntity
import com.walletz.app.data.entity.TransactionEntity
import com.walletz.app.util.DateSyncUtils
import kotlinx.coroutines.flow.Flow

class WalletzRepository(private val daoProvider: () -> WalletzDao) {

    constructor(context: Context) : this({ WalletzDatabase.getInstance(context).walletzDao() })
    constructor(dao: WalletzDao) : this({ dao })

    private val dao: WalletzDao
        get() = daoProvider()

    fun observeAllPockets(): Flow<List<PocketEntity>> = dao.observeAllPockets()

    suspend fun getAllPocketsOnce(): List<PocketEntity> = dao.getAllPocketsOnce()

    suspend fun ensureDefaultPocketsIfEmpty() = dao.ensureDefaultPocketsIfEmpty()

    suspend fun ensureCashPocketExists() = dao.ensureCashPocketExists()

    suspend fun addPocket(
        name: String,
        iconKey: String,
        colorHex: String
    ): WalletzDao.PocketMutationResult = dao.addPocketAtomic(name, iconKey, colorHex)

    suspend fun renamePocket(
        pocketId: Long,
        newName: String,
        iconKey: String? = null,
        colorHex: String? = null
    ): Pair<WalletzDao.PocketMutationResult, String?> =
        dao.renamePocketAtomic(pocketId, newName, iconKey, colorHex)

    suspend fun movePocketOrder(pocketId: Long, moveUp: Boolean) =
        dao.movePocketOrderAtomic(pocketId, moveUp)

    suspend fun deletePocket(pocketId: Long): Pair<WalletzDao.PocketMutationResult, String?> =
        dao.deletePocketAtomic(pocketId)

    suspend fun countTransactionsForWallet(walletName: String): Int =
        dao.countTransactionsForWallet(walletName)

    fun observeAllTransactions(): Flow<List<TransactionEntity>> = dao.observeAllTransactions()

    fun observeTransactionsByWallet(walletSource: String): Flow<List<TransactionEntity>> =
        dao.observeTransactionsByWallet(CategoryCatalog.normalizeWalletSource(walletSource))

    fun observeAllNeeds(): Flow<List<NeedEntity>> = dao.observeAllNeeds()


    suspend fun getAllTransactionsOnce(): List<TransactionEntity> = dao.getAllTransactionsOnce()

    suspend fun getAllNeedsOnce(): List<NeedEntity> = dao.getAllNeedsOnce()

    suspend fun getNeedById(id: Long): NeedEntity? = dao.getNeedById(id)

    /** Transaksi, needs, dan pockets dari satu transaksi DB: ekspor/backup tidak memuat data setengah baru. */
    suspend fun getSnapshot(): WalletzDao.DataSnapshot = dao.getSnapshotAtomic()


    suspend fun getTransactionsByTransferGroup(groupId: String): List<TransactionEntity> =
        dao.getTransactionsByTransferGroup(groupId)

    suspend fun insertTransaction(tx: TransactionEntity): Long =
        dao.insertTransaction(tx.copy(walletSource = CategoryCatalog.normalizeWalletSource(tx.walletSource)))

    suspend fun updateTransaction(tx: TransactionEntity) =
        dao.updateTransaction(tx.copy(walletSource = CategoryCatalog.normalizeWalletSource(tx.walletSource)))

    suspend fun saveSingleTransaction(
        existingId: Long?,
        existingTransferGroupId: String?,
        title: String,
        amount: Long,
        type: String,
        category: String,
        note: String,
        timestamp: Long,
        needId: Long?,
        walletSource: String
    ) {
        dao.saveSingleTransactionAtomic(
            existingId = existingId,
            existingTransferGroupId = existingTransferGroupId,
            title = title,
            amount = amount,
            type = type,
            category = category,
            note = note,
            timestamp = timestamp,
            needId = needId,
            walletSource = walletSource
        )
    }

    suspend fun saveTransferPair(
        existingGroupId: String?,
        title: String,
        amount: Long,
        fromWallet: String,
        toWallet: String,
        note: String,
        timestamp: Long,
        existingSingleId: Long? = null
    ): Boolean {
        return dao.saveTransferPairAtomic(
            existingGroupId = existingGroupId,
            title = title,
            amount = amount,
            fromWallet = fromWallet,
            toWallet = toWallet,
            note = note,
            timestamp = timestamp,
            existingSingleId = existingSingleId
        )
    }

    suspend fun deleteTransaction(tx: TransactionEntity): WalletzDao.DeletedTransactionResult =
        dao.deleteTransactionAtomic(tx)

    suspend fun restoreTransactions(
        items: List<TransactionEntity>,
        needToRefulfill: NeedEntity? = null
    ) {
        dao.restoreTransactionsAtomic(items, needToRefulfill)
    }

    suspend fun insertNeed(need: NeedEntity): Long = dao.insertNeed(need)

    suspend fun updateNeed(need: NeedEntity) = dao.updateNeed(need)

    /** Simpan Need; bila sudah terpenuhi, transaksi pengeluaran tertaut ikut disinkronkan. */
    suspend fun updateNeedAndLinkedTx(need: NeedEntity) = dao.updateNeedAndLinkedTxAtomic(need)

    /** Hapus Need dan lepas `need_id` di transaksi tertaut. */
    suspend fun deleteNeed(need: NeedEntity) = dao.deleteNeedAtomic(need)

    /** Undo hapus Need: masukkan lagi dan pulihkan tautan `need_id` bila transaksinya masih ada. */
    suspend fun restoreNeed(need: NeedEntity): Long = dao.restoreNeedAtomic(need)

    suspend fun toggleNeedFulfilled(
        need: NeedEntity,
        note: String = "",
        walletSource: String = CategoryCatalog.WALLET_TUNAI
    ): Boolean = toggleNeedFulfilledDetailed(need, note, walletSource).isNowFulfilled

    /** Seperti [toggleNeedFulfilled], plus hasil hapus transaksi tertaut saat uncheck (bahan Undo). */
    suspend fun toggleNeedFulfilledDetailed(
        need: NeedEntity,
        note: String = "",
        walletSource: String = CategoryCatalog.WALLET_TUNAI
    ): WalletzDao.NeedToggleResult {
        return dao.toggleNeedFulfilledAtomic(
            needId = need.id,
            note = note,
            timestamp = DateSyncUtils.nowMillis(),
            walletSource = walletSource
        )
    }

    suspend fun deleteTransactionsInRange(startInclusive: Long, endExclusive: Long): Int {
        return dao.deleteTransactionsInRangeAtomic(startInclusive, endExclusive)
    }

    suspend fun adjustPocketBalances(adjustments: List<TransactionEntity>) {
        dao.adjustPocketBalancesAtomic(adjustments)
    }

    suspend fun replaceAllData(
        transactions: List<TransactionEntity>,
        needs: List<NeedEntity>,
        importedPockets: List<PocketEntity> = emptyList()
    ) {
        dao.replaceAllDataWithRemap(
            rawTransactions = transactions,
            rawNeeds = needs,
            importedPockets = importedPockets
        )
    }
}
