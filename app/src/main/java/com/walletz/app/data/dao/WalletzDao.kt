package com.walletz.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.walletz.app.data.CategoryCatalog
import com.walletz.app.data.entity.NeedEntity
import com.walletz.app.data.entity.PocketEntity
import com.walletz.app.data.entity.TransactionEntity
import com.walletz.app.util.DateSyncUtils
import kotlinx.coroutines.flow.Flow
import java.util.UUID

@Dao
interface WalletzDao {

    data class DeletedTransactionResult(
        val deletedTransactions: List<TransactionEntity>,
        val unfulfilledNeed: NeedEntity?
    )

    /** Hasil toggle Need. [deletion] terisi saat uncheck menghapus transaksi tertaut (bahan Undo). */
    data class NeedToggleResult(
        val isNowFulfilled: Boolean,
        val deletion: DeletedTransactionResult? = null
    )

    /** Potret transaksi, needs, dan pockets yang dibaca dalam satu transaksi DB (konsisten). */
    data class DataSnapshot(
        val transactions: List<TransactionEntity>,
        val needs: List<NeedEntity>,
        val pockets: List<PocketEntity>
    )

    enum class PocketMutationResult {
        SUCCESS,
        EMPTY_NAME,
        DUPLICATE_NAME,
        NOT_FOUND,
        LAST_POCKET_GUARD,
        /** Pocket Cash/Tunai terkunci: tidak bisa di-rename, diedit, atau dihapus. */
        LOCKED_POCKET
    }

    // --- Pockets ---
    @Query("SELECT * FROM pockets ORDER BY sort_order ASC, id ASC")
    fun observeAllPockets(): Flow<List<PocketEntity>>

    @Query("SELECT * FROM pockets ORDER BY sort_order ASC, id ASC")
    suspend fun getAllPocketsOnce(): List<PocketEntity>

    @Query("SELECT * FROM pockets WHERE id = :id LIMIT 1")
    suspend fun getPocketById(id: Long): PocketEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPocket(pocket: PocketEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPockets(list: List<PocketEntity>)

    @Update
    suspend fun updatePocket(pocket: PocketEntity)

    @Delete
    suspend fun deletePocket(pocket: PocketEntity)

    @Query("DELETE FROM pockets")
    suspend fun clearAllPockets()

    @Query("UPDATE transactions SET walletSource = :newName WHERE LOWER(TRIM(walletSource)) = LOWER(TRIM(:oldName))")
    suspend fun renameWalletInTransactions(oldName: String, newName: String)

    @Query("UPDATE transactions SET transfer_peer_wallet = :newName WHERE transfer_peer_wallet IS NOT NULL AND LOWER(TRIM(transfer_peer_wallet)) = LOWER(TRIM(:oldName))")
    suspend fun renamePeerWalletInTransactions(oldName: String, newName: String)

    @Query("SELECT COUNT(*) FROM transactions WHERE LOWER(TRIM(walletSource)) = LOWER(TRIM(:walletName))")
    suspend fun countTransactionsForWallet(walletName: String): Int

    @Transaction
    suspend fun ensureDefaultPocketsIfEmpty() {
        if (getAllPocketsOnce().isEmpty()) {
            insertPockets(CategoryCatalog.defaultPocketEntities())
        }
        ensureCashPocketExists()
    }

    /**
     * Cash/Tunai = pocket utama yang terkunci (tidak bisa dihapus/di-rename). Fungsi ini menjamin
     * pocket tersebut SELALU ada: dipanggil saat app dibuka, saat import, dan saat pocket dibuat/dipulihkan.
     * Untuk data lama yang pocket Cash-nya sempat dihapus, pocket dibuat ulang di urutan paling atas
     * dan transaksi "Cash" yang sudah ada otomatis terhubung kembali ke pocket ini (cocok lewat nama).
     */
    @Transaction
    suspend fun ensureCashPocketExists() {
        cleanupOrphanedNeedLinks()
        val current = getAllPocketsOnce()
        if (current.any { CategoryCatalog.isCashPocket(it) }) return
        current.forEachIndexed { index, pocket ->
            updatePocket(pocket.copy(sortOrder = index + 1))
        }
        val cash = CategoryCatalog.defaultPocketEntities().first()
        insertPocket(cash.copy(sortOrder = 0))
    }

    @Transaction
    suspend fun ensurePocketsExist(walletNames: Collection<String>) {
        val current = getAllPocketsOnce()
        val known = current.map { it.name.trim().lowercase() }.toMutableSet()
        var nextOrder = (current.maxOfOrNull { it.sortOrder } ?: -1) + 1
        for (raw in walletNames) {
            val name = CategoryCatalog.normalizeWalletSource(raw)
            if (name.isNotBlank() && known.add(name.lowercase())) {
                val preset = CategoryCatalog.inferPresetForName(name)
                insertPocket(
                    PocketEntity(
                        name = name,
                        sortOrder = nextOrder++,
                        iconKey = preset.iconKey,
                        colorHex = preset.colorHex
                    )
                )
            }
        }
    }

    @Transaction
    suspend fun addPocketAtomic(
        rawName: String,
        iconKey: String,
        colorHex: String
    ): PocketMutationResult {
        ensureCashPocketExists()
        val trimmed = CategoryCatalog.canonicalPocketName(rawName)
        if (trimmed.isEmpty()) return PocketMutationResult.EMPTY_NAME

        val existing = getAllPocketsOnce()
        if (existing.any { it.name.trim().equals(trimmed, ignoreCase = true) }) {
            return PocketMutationResult.DUPLICATE_NAME
        }
        val nextOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
        insertPocket(
            PocketEntity(
                name = trimmed,
                sortOrder = nextOrder,
                iconKey = iconKey.ifBlank { CategoryCatalog.ICON_CASH },
                colorHex = colorHex.ifBlank { "#D8C9A3" }
            )
        )
        return PocketMutationResult.SUCCESS
    }

    @Transaction
    suspend fun renamePocketAtomic(
        pocketId: Long,
        rawNewName: String,
        newIconKey: String? = null,
        newColorHex: String? = null
    ): Pair<PocketMutationResult, String?> {
        val all = getAllPocketsOnce()
        val target = all.firstOrNull { it.id == pocketId } ?: return PocketMutationResult.NOT_FOUND to null

        // Pocket Cash/Tunai terkunci: nama, ikon, dan warnanya tidak boleh diubah.
        if (CategoryCatalog.isCashPocket(target)) return PocketMutationResult.LOCKED_POCKET to null

        val trimmed = CategoryCatalog.canonicalPocketName(rawNewName)
        if (trimmed.isEmpty()) return PocketMutationResult.EMPTY_NAME to null

        if (all.any { it.id != pocketId && it.name.trim().equals(trimmed, ignoreCase = true) }) {
            return PocketMutationResult.DUPLICATE_NAME to null
        }

        val oldName = target.name
        updatePocket(
            target.copy(
                name = trimmed,
                iconKey = newIconKey?.takeIf { it.isNotBlank() } ?: target.iconKey,
                colorHex = newColorHex?.takeIf { it.isNotBlank() } ?: target.colorHex
            )
        )

        if (oldName != trimmed) {
            renameWalletInTransactions(oldName, trimmed)
            renamePeerWalletInTransactions(oldName, trimmed)

            val txs = getAllTransactionsOnce()
            for (tx in txs) {
                if (tx.category == CategoryCatalog.CATEGORY_ADJUSTMENT) {
                    val renamed = CategoryCatalog.renameAdjustmentTitleSuffix(tx.title, oldName, trimmed)
                    if (renamed != null) updateTransaction(tx.copy(title = renamed))
                }
            }
        }
        return PocketMutationResult.SUCCESS to oldName
    }

    @Transaction
    suspend fun movePocketOrderAtomic(pocketId: Long, moveUp: Boolean) {
        val ordered = getAllPocketsOnce().toMutableList()
        val idx = ordered.indexOfFirst { it.id == pocketId }
        if (idx == -1) return
        val targetIdx = if (moveUp) idx - 1 else idx + 1
        if (targetIdx !in ordered.indices) return

        // Cash/Tunai terkunci di posisi paling atas: tidak boleh digeser, dan pocket lain tidak
        // boleh menimpa posisi 0 selagi Cash di sana. Hapus pocket mengandalkan Cash sebagai tujuan.
        val moving = ordered.getOrNull(idx) ?: return
        if (CategoryCatalog.isCashPocket(moving)) return
        if (targetIdx == 0 && CategoryCatalog.isCashPocket(ordered[0])) return

        val item = ordered.removeAt(idx)
        ordered.add(targetIdx, item)
        ordered.forEachIndexed { index, pocket ->
            if (pocket.sortOrder != index) {
                updatePocket(pocket.copy(sortOrder = index))
            }
        }
    }

    @Transaction
    suspend fun deletePocketAtomic(pocketId: Long): Pair<PocketMutationResult, String?> {
        val all = getAllPocketsOnce()
        val target = all.firstOrNull { it.id == pocketId } ?: return PocketMutationResult.NOT_FOUND to null

        // Pocket Cash/Tunai terkunci: tidak boleh dihapus dalam kondisi apa pun.
        if (CategoryCatalog.isCashPocket(target)) return PocketMutationResult.LOCKED_POCKET to null

        if (all.size <= 1) return PocketMutationResult.LAST_POCKET_GUARD to null

        val remaining = all.filter { it.id != pocketId }
        // Transaksi pocket yang dihapus selalu pindah ke Cash. Urutan pocket tidak boleh menentukan tujuan.
        val fallback = remaining.firstOrNull { CategoryCatalog.isCashPocket(it) } ?: remaining.first()

        // Transfer antara pocket yang dihapus dan fallback akan jadi fallback -> fallback (self-transfer).
        // Efek bersih transfer itu nol pada saldo fallback, jadi kedua kakinya aman dihapus bersama.
        val targetNorm = CategoryCatalog.normalizeWalletSource(target.name)
        val fallbackNorm = CategoryCatalog.normalizeWalletSource(fallback.name)
        val allTransactions = getAllTransactionsOnce()
        val collidingGroupIds = allTransactions
            .filter { tx ->
                tx.type == CategoryCatalog.TYPE_TRANSFER &&
                    !tx.transferGroupId.isNullOrBlank() &&
                    !tx.transferPeerWallet.isNullOrBlank()
            }
            .filter { tx -> CategoryCatalog.isWalletPair(tx.walletSource, tx.transferPeerWallet, targetNorm, fallbackNorm) }
            .mapNotNull { it.transferGroupId }
            .toSet()
        collidingGroupIds.forEach { deleteTransactionsByTransferGroup(it) }

        // Transfer lama TANPA transferGroupId antara pocket ini dan fallback tidak bisa dihapus berpasangan.
        // Ubah tiap kaki jadi penyesuaian (keluar = Expense, masuk = Income) sebelum rename: efek saldo
        // tiap pocket tetap sama, dan tidak ada baris fallback -> fallback yang tersisa.
        allTransactions
            .filter { tx ->
                tx.type == CategoryCatalog.TYPE_TRANSFER &&
                    tx.transferGroupId.isNullOrBlank() &&
                    !tx.transferPeerWallet.isNullOrBlank() &&
                    CategoryCatalog.isWalletPair(tx.walletSource, tx.transferPeerWallet, targetNorm, fallbackNorm)
            }
            .forEach { tx ->
                updateTransaction(
                    tx.copy(
                        type = if (tx.isTransferOut) CategoryCatalog.TYPE_EXPENSE else CategoryCatalog.TYPE_INCOME,
                        category = CategoryCatalog.CATEGORY_ADJUSTMENT,
                        transferPeerWallet = null,
                        isTransferOut = false
                    )
                )
            }

        renameWalletInTransactions(target.name, fallback.name)
        renamePeerWalletInTransactions(target.name, fallback.name)

        // Judul penyesuaian "... (NamaPocket)" ikut diganti ke pocket tujuan (sama seperti renamePocketAtomic).
        getAllTransactionsOnce().forEach { tx ->
            if (tx.category == CategoryCatalog.CATEGORY_ADJUSTMENT) {
                val renamed = CategoryCatalog.renameAdjustmentTitleSuffix(tx.title, target.name, fallback.name)
                if (renamed != null) updateTransaction(tx.copy(title = renamed))
            }
        }

        deletePocket(target)
        remaining.forEachIndexed { index, pocket ->
            if (pocket.sortOrder != index) {
                updatePocket(pocket.copy(sortOrder = index))
            }
        }
        return PocketMutationResult.SUCCESS to target.name
    }

    // --- Transactions ---
    @Query("SELECT * FROM transactions ORDER BY timestamp DESC, id DESC")
    fun observeAllTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE walletSource = :walletSource ORDER BY timestamp DESC, id DESC")
    fun observeTransactionsByWallet(walletSource: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC, id DESC")
    suspend fun getAllTransactionsOnce(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getTransactionById(id: Long): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE transfer_group_id = :groupId ORDER BY is_transfer_out DESC, id ASC")
    suspend fun getTransactionsByTransferGroup(groupId: String): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(tx: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(list: List<TransactionEntity>)

    @Update
    suspend fun updateTransaction(tx: TransactionEntity)

    @Delete
    suspend fun deleteTransaction(tx: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransactionById(id: Long)

    @Query("DELETE FROM transactions WHERE transfer_group_id = :groupId")
    suspend fun deleteTransactionsByTransferGroup(groupId: String)

    @Query("DELETE FROM transactions WHERE timestamp >= :startInclusive AND timestamp < :endExclusive")
    suspend fun deleteTransactionsInRange(startInclusive: Long, endExclusive: Long): Int

    @Query("UPDATE needs SET is_fulfilled = 0, linked_tx_id = NULL WHERE linked_tx_id IN (SELECT id FROM transactions WHERE timestamp >= :startInclusive AND timestamp < :endExclusive)")
    suspend fun unfulfillNeedsLinkedInRange(startInclusive: Long, endExclusive: Long)

    @Query("UPDATE needs SET is_fulfilled = 0, linked_tx_id = NULL WHERE linked_tx_id IS NOT NULL AND linked_tx_id NOT IN (SELECT id FROM transactions)")
    suspend fun cleanupOrphanedNeedLinks()

    @Transaction
    suspend fun deleteTransactionsInRangeAtomic(startInclusive: Long, endExclusive: Long): Int {
        unfulfillNeedsLinkedInRange(startInclusive, endExclusive)
        val deletedCount = deleteTransactionsInRange(startInclusive, endExclusive)
        cleanupOrphanedNeedLinks()
        return deletedCount
    }

    @Query("DELETE FROM transactions")
    suspend fun clearAllTransactions()

    // --- Needs ---
    @Query("SELECT * FROM needs ORDER BY is_fulfilled ASC, id DESC")
    fun observeAllNeeds(): Flow<List<NeedEntity>>

    @Query("SELECT * FROM needs ORDER BY is_fulfilled ASC, id DESC")
    suspend fun getAllNeedsOnce(): List<NeedEntity>

    @Query("SELECT * FROM needs WHERE id = :id LIMIT 1")
    suspend fun getNeedById(id: Long): NeedEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNeed(need: NeedEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNeeds(list: List<NeedEntity>)

    @Update
    suspend fun updateNeed(need: NeedEntity)

    @Delete
    suspend fun deleteNeed(need: NeedEntity)

    @Query("UPDATE transactions SET need_id = NULL WHERE need_id = :needId")
    suspend fun clearNeedIdOnTransactions(needId: Long)

    /** Hapus Need sekaligus melepas `need_id` di transaksi tertaut agar tidak ada referensi yatim. */
    @Transaction
    suspend fun deleteNeedAtomic(need: NeedEntity) {
        clearNeedIdOnTransactions(need.id)
        deleteNeed(need)
    }

    /**
     * Pasang kembali `need_id` pada transaksi [txId] (dipakai undo hapus Need). Tidak berefek bila
     * transaksi itu sudah tidak ada.
     */
    @Query("UPDATE transactions SET need_id = :needId WHERE id = :txId")
    suspend fun setNeedIdOnTransaction(txId: Long, needId: Long)

    /**
     * Undo hapus Need: masukkan lagi Need, lalu bila transaksi tertautnya masih ada, pasang kembali
     * `need_id`-nya. Bila transaksi sudah hilang, tautan dilepas (Need kembali belum terpenuhi)
     * supaya tidak menyisakan `linked_tx_id` yatim.
     */
    @Transaction
    suspend fun restoreNeedAtomic(need: NeedEntity): Long {
        val linkedTxId = need.linkedTxId
        val linkedExists = linkedTxId != null && getTransactionById(linkedTxId) != null
        val restored = if (linkedTxId != null && !linkedExists) {
            need.copy(isFulfilled = false, linkedTxId = null)
        } else {
            need
        }
        val newId = insertNeed(restored)
        if (linkedExists) {
            // Jangan rebut transaksi yang sudah ditautkan ke Need lain: hanya pasang ulang bila
            // transaksi belum punya need_id atau masih menunjuk ke Need lama yang sedang dipulihkan.
            val currentNeedId = getTransactionById(linkedTxId)?.needId
            if (currentNeedId == null || currentNeedId == need.id) {
                setNeedIdOnTransaction(linkedTxId, newId)
            }
        }
        return newId
    }

    /**
     * Simpan perubahan Need. Bila Need sudah terpenuhi, transaksi pengeluaran tertaut ikut disinkronkan
     * (judul, nominal, kategori) supaya laporan dan saldo cocok dengan daftar kebutuhan.
     */
    @Transaction
    suspend fun updateNeedAndLinkedTxAtomic(need: NeedEntity) {
        updateNeed(need)
        val txId = need.linkedTxId ?: return
        if (!need.isFulfilled) return
        val tx = getTransactionById(txId) ?: return
        updateTransaction(
            tx.copy(title = need.name, amount = need.estimatedCost, category = need.category)
        )
    }

    @Query("DELETE FROM needs")
    suspend fun clearAllNeeds()

    /** Baca transaksi, needs, dan pockets sekaligus dalam satu transaksi DB agar ekspor tidak setengah baru. */
    @Transaction
    suspend fun getSnapshotAtomic(): DataSnapshot =
        DataSnapshot(
            transactions = getAllTransactionsOnce(),
            needs = getAllNeedsOnce(),
            pockets = getAllPocketsOnce()
        )

    @Transaction
    suspend fun toggleNeedFulfilledAtomic(
        needId: Long,
        note: String = "",
        timestamp: Long = DateSyncUtils.nowMillis(),
        walletSource: String = CategoryCatalog.WALLET_TUNAI
    ): NeedToggleResult {
        val currentNeed = getNeedById(needId) ?: return NeedToggleResult(isNowFulfilled = false)
        return if (!currentNeed.isFulfilled) {
            if (currentNeed.linkedTxId != null) return NeedToggleResult(isNowFulfilled = false)
            val txId = insertTransaction(
                TransactionEntity(
                    title = currentNeed.name,
                    amount = currentNeed.estimatedCost,
                    type = CategoryCatalog.TYPE_EXPENSE,
                    category = currentNeed.category,
                    note = note,
                    timestamp = timestamp,
                    needId = currentNeed.id,
                    walletSource = CategoryCatalog.normalizeWalletSource(walletSource)
                )
            )
            updateNeed(currentNeed.copy(isFulfilled = true, linkedTxId = txId))
            NeedToggleResult(isNowFulfilled = true)
        } else {
            // Uncheck = hapus transaksi tertaut lewat jalur hapus biasa, sehingga hasilnya bisa di-Undo.
            val linkedTx = currentNeed.linkedTxId?.let { getTransactionById(it) }
            val deletion = linkedTx?.let { deleteTransactionAtomic(it) }
            // Tautan putus (transaksi sudah hilang) atau Need tidak ikut terbebas: pastikan belum terpenuhi.
            getNeedById(needId)?.takeIf { it.isFulfilled || it.linkedTxId != null }?.let {
                updateNeed(it.copy(isFulfilled = false, linkedTxId = null))
            }
            NeedToggleResult(isNowFulfilled = false, deletion = deletion)
        }
    }

    @Transaction
    suspend fun deleteTransactionAtomic(tx: TransactionEntity): DeletedTransactionResult {
        val groupId = tx.transferGroupId
        if (!groupId.isNullOrBlank()) {
            // Grup sudah kosong (hapus dobel): tidak ada yang dihapus, jadi tidak ada yang bisa di-Undo.
            val groupItems = getTransactionsByTransferGroup(groupId)
            if (groupItems.isNotEmpty()) deleteTransactionsByTransferGroup(groupId)
            return DeletedTransactionResult(deletedTransactions = groupItems, unfulfilledNeed = null)
        }

        // Hapus dobel transaksi tunggal: baris sudah tidak ada, jangan hasilkan Undo yang menggandakan.
        if (tx.id > 0L && getTransactionById(tx.id) == null) {
            return DeletedTransactionResult(deletedTransactions = emptyList(), unfulfilledNeed = null)
        }

        deleteTransaction(tx)
        var unfulfilledNeed: NeedEntity? = null
        val linkedNeedId = tx.needId
        if (linkedNeedId != null) {
            val need = getNeedById(linkedNeedId)
            // Hanya Need yang tertaut ke transaksi INI yang dibatalkan; Need milik transaksi lain dibiarkan.
            if (need != null && need.isFulfilled && need.linkedTxId == tx.id) {
                unfulfilledNeed = need
                updateNeed(need.copy(isFulfilled = false, linkedTxId = null))
            }
        }
        return DeletedTransactionResult(deletedTransactions = listOf(tx), unfulfilledNeed = unfulfilledNeed)
    }

    @Transaction
    suspend fun restoreTransactionsAtomic(
        items: List<TransactionEntity>,
        needToRefulfill: NeedEntity?
    ) {
        if (items.isEmpty()) return
        val normalizedItems = items.map {
            it.copy(
                walletSource = CategoryCatalog.normalizeWalletSource(it.walletSource),
                transferPeerWallet = it.transferPeerWallet?.let { peer ->
                    CategoryCatalog.normalizeWalletSource(peer)
                }
            )
        }
        // Undo bisa terjadi setelah pocket asal dihapus/di-rename. Tanpa ini transaksi kembali ke
        // wallet yang tidak punya pocket (muncul sebagai saldo "yatim" yang tidak bisa dikelola).
        ensurePocketsExist(
            normalizedItems.flatMap { listOfNotNull(it.walletSource, it.transferPeerWallet) }
        )
        for (item in normalizedItems) {
            val restoredId = insertTransaction(item)
            val linkedNeedId = item.needId ?: needToRefulfill?.id?.takeIf { normalizedItems.size == 1 }
            if (linkedNeedId != null) {
                val currentNeed = getNeedById(linkedNeedId)
                if (currentNeed != null) {
                    updateNeed(currentNeed.copy(isFulfilled = true, linkedTxId = restoredId))
                }
            }
        }
    }

    @Transaction
    suspend fun saveSingleTransactionAtomic(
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
        val normalizedWallet = CategoryCatalog.normalizeWalletSource(walletSource)
        val sanitizedNeedId = if (type == CategoryCatalog.TYPE_EXPENSE) needId else null

        if (!existingTransferGroupId.isNullOrBlank()) {
            deleteTransactionsByTransferGroup(existingTransferGroupId)
            val newId = insertTransaction(
                TransactionEntity(
                    title = title,
                    amount = amount,
                    type = type,
                    category = category,
                    note = note,
                    timestamp = timestamp,
                    needId = sanitizedNeedId,
                    walletSource = normalizedWallet
                )
            )
            // Konversi transfer → transaksi biasa: sinkronkan Need jika ada.
            if (sanitizedNeedId != null) {
                val need = getNeedById(sanitizedNeedId)
                if (need != null && (!need.isFulfilled || need.linkedTxId == null)) {
                    updateNeed(need.copy(isFulfilled = true, linkedTxId = newId))
                }
            }
            return
        }

        if (existingId == null || existingId == 0L) {
            val newId = insertTransaction(
                TransactionEntity(
                    title = title,
                    amount = amount,
                    type = type,
                    category = category,
                    note = note,
                    timestamp = timestamp,
                    needId = sanitizedNeedId,
                    walletSource = normalizedWallet
                )
            )
            // Transaksi baru tertaut ke Need: tandai Need sebagai terpenuhi.
            if (sanitizedNeedId != null) {
                val need = getNeedById(sanitizedNeedId)
                if (need != null && (!need.isFulfilled || need.linkedTxId == null)) {
                    updateNeed(need.copy(isFulfilled = true, linkedTxId = newId))
                }
            }
        } else {
            val oldTx = getTransactionById(existingId)
            val oldNeedId = oldTx?.needId
            if (oldNeedId != null && oldNeedId != sanitizedNeedId) {
                val need = getNeedById(oldNeedId)
                // Hanya batalkan Need yang tertaut ke transaksi ini, bukan Need milik transaksi lain.
                if (need != null && need.isFulfilled && need.linkedTxId == existingId) {
                    updateNeed(need.copy(isFulfilled = false, linkedTxId = null))
                }
            }
            if (sanitizedNeedId != null && sanitizedNeedId != oldNeedId) {
                val newNeed = getNeedById(sanitizedNeedId)
                // Jangan rebut Need yang sudah terpenuhi oleh transaksi lain.
                if (newNeed != null && (!newNeed.isFulfilled || newNeed.linkedTxId == null)) {
                    updateNeed(newNeed.copy(isFulfilled = true, linkedTxId = existingId))
                }
            }
            updateTransaction(
                TransactionEntity(
                    id = existingId,
                    title = title,
                    amount = amount,
                    type = type,
                    category = category,
                    note = note,
                    timestamp = timestamp,
                    needId = sanitizedNeedId,
                    walletSource = normalizedWallet
                )
            )
        }
    }

    @Transaction
    suspend fun saveTransferPairAtomic(
        existingGroupId: String?,
        title: String,
        amount: Long,
        fromWallet: String,
        toWallet: String,
        note: String,
        timestamp: Long,
        existingSingleId: Long? = null
    ): Boolean {
        val normalizedFrom = CategoryCatalog.normalizeWalletSource(fromWallet)
        val normalizedTo = CategoryCatalog.normalizeWalletSource(toWallet)
        if (normalizedFrom.equals(normalizedTo, ignoreCase = true) || amount <= 0L) return false

        if (existingSingleId != null && existingSingleId > 0L) {
            val oldSingle = getTransactionById(existingSingleId)
            if (oldSingle != null) {
                deleteTransactionAtomic(oldSingle)
            }
        }

        val groupId = existingGroupId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        if (!existingGroupId.isNullOrBlank()) {
            deleteTransactionsByTransferGroup(existingGroupId)
        }

        val outTx = TransactionEntity(
            title = title,
            amount = amount,
            type = CategoryCatalog.TYPE_TRANSFER,
            category = CategoryCatalog.CATEGORY_TRANSFER,
            note = note,
            timestamp = timestamp,
            walletSource = normalizedFrom,
            transferGroupId = groupId,
            transferPeerWallet = normalizedTo,
            isTransferOut = true
        )
        val inTx = TransactionEntity(
            title = title,
            amount = amount,
            type = CategoryCatalog.TYPE_TRANSFER,
            category = CategoryCatalog.CATEGORY_TRANSFER,
            note = note,
            timestamp = timestamp,
            walletSource = normalizedTo,
            transferGroupId = groupId,
            transferPeerWallet = normalizedFrom,
            isTransferOut = false
        )
        insertTransactions(listOf(outTx, inTx))
        return true
    }

    @Transaction
    suspend fun adjustPocketBalancesAtomic(adjustments: List<TransactionEntity>) {
        if (adjustments.isNotEmpty()) {
            insertTransactions(
                adjustments.map {
                    it.copy(walletSource = CategoryCatalog.normalizeWalletSource(it.walletSource))
                }
            )
        }
    }

    @Transaction
    suspend fun replaceAllDataWithRemap(
        rawTransactions: List<TransactionEntity>,
        rawNeeds: List<NeedEntity>,
        importedPockets: List<PocketEntity> = emptyList()
    ) {
        clearAllTransactions()
        clearAllNeeds()

        val oldToNewNeedId = mutableMapOf<Long, Long>()
        val insertedNeeds = mutableListOf<Pair<NeedEntity, Long?>>()

        for (need in rawNeeds) {
            val oldNeedId = need.id
            val oldLinkedTxId = need.linkedTxId
            val newNeedId = insertNeed(
                need.copy(
                    id = 0L,
                    linkedTxId = null
                )
            )
            if (oldNeedId > 0L) {
                oldToNewNeedId[oldNeedId] = newNeedId
            }
            insertedNeeds.add(need.copy(id = newNeedId) to oldLinkedTxId)
        }

        val oldToNewTxId = mutableMapOf<Long, Long>()
        val oldToNewTransferGroup = mutableMapOf<String, String>()

        for (tx in rawTransactions) {
            val oldTxId = tx.id
            val remappedNeedId = tx.needId?.let { oldToNewNeedId[it] }
            val remappedGroup = tx.transferGroupId?.let { oldGrp ->
                oldToNewTransferGroup.getOrPut(oldGrp) { UUID.randomUUID().toString() }
            }
            val newTxId = insertTransaction(
                tx.copy(
                    id = 0L,
                    needId = remappedNeedId,
                    walletSource = CategoryCatalog.normalizeWalletSource(tx.walletSource),
                    transferGroupId = remappedGroup,
                    transferPeerWallet = tx.transferPeerWallet?.let { CategoryCatalog.normalizeWalletSource(it) }
                )
            )
            if (oldTxId > 0L) {
                oldToNewTxId[oldTxId] = newTxId
            }
        }

        for ((insertedNeed, oldLinkedTxId) in insertedNeeds) {
            if (oldLinkedTxId != null) {
                val remappedTxId = oldToNewTxId[oldLinkedTxId]
                val nowFulfilled = insertedNeed.isFulfilled && remappedTxId != null
                updateNeed(
                    insertedNeed.copy(
                        // Need yang tidak terpenuhi tidak boleh memiliki linkedTxId (konsistensi data).
                        linkedTxId = if (nowFulfilled) remappedTxId else null,
                        // Tautan putus (transaksi tidak ikut terimpor): Need kembali belum terpenuhi.
                        isFulfilled = nowFulfilled
                    )
                )
            } else if (insertedNeed.isFulfilled) {
                // Need terpenuhi tapi tidak ada linkedTxId: batalkan status terpenuhi supaya tidak terkunci.
                updateNeed(insertedNeed.copy(isFulfilled = false, linkedTxId = null))
            }
        }

        if (importedPockets.isNotEmpty()) {
            clearAllPockets()
            val deduped = mutableListOf<PocketEntity>()
            val seen = mutableSetOf<String>()
            importedPockets.sortedBy { it.sortOrder }.forEach { p ->
                val norm = CategoryCatalog.normalizeWalletSource(p.name)
                if (seen.add(norm.lowercase())) {
                    deduped.add(
                        p.copy(
                            id = 0L,
                            name = norm,
                            sortOrder = deduped.size
                        )
                    )
                }
            }
            insertPockets(deduped)
        } else {
            ensureDefaultPocketsIfEmpty()
        }

        val currentPockets = getAllPocketsOnce().toMutableList()
        val existingKeys = currentPockets.map { it.name.lowercase() }.toMutableSet()
        var orderCounter = (currentPockets.maxOfOrNull { it.sortOrder } ?: -1) + 1
        val referencedWallets = buildList {
            rawTransactions.forEach { tx ->
                add(CategoryCatalog.normalizeWalletSource(tx.walletSource))
                tx.transferPeerWallet?.let { add(CategoryCatalog.normalizeWalletSource(it)) }
            }
        }
        for (wallet in referencedWallets) {
            if (wallet.isNotBlank() && existingKeys.add(wallet.lowercase())) {
                val preset = CategoryCatalog.inferPresetForName(wallet)
                insertPocket(
                    PocketEntity(
                        name = wallet,
                        sortOrder = orderCounter++,
                        iconKey = preset.iconKey,
                        colorHex = preset.colorHex
                    )
                )
            }
        }

        // Backup CSV lama bisa tidak memuat Cash; pocket terkunci itu harus tetap ada.
        ensureCashPocketExists()

        // Normalisasi sortOrder Cash ke 0 setelah import supaya Cash selalu di posisi pertama.
        // Semua pocket lain yang sebelumnya di sortOrder <= 0 digeser ke atas secara atomik.
        val allPocketsAfterImport = getAllPocketsOnce()
        val cashPocket = allPocketsAfterImport.firstOrNull { CategoryCatalog.isCashPocket(it) }
        if (cashPocket != null && cashPocket.sortOrder != 0) {
            // Pocket dengan sortOrder < cashPocket.sortOrder tidak terpengaruh (sudah di atas Cash).
            // Pocket dengan sortOrder >= 0 dan < cashPocket.sortOrder dinaikkan satu slot.
            allPocketsAfterImport.forEach { p ->
                if (!CategoryCatalog.isCashPocket(p) && p.sortOrder >= 0 && p.sortOrder < cashPocket.sortOrder) {
                    updatePocket(p.copy(sortOrder = p.sortOrder + 1))
                }
            }
            updatePocket(cashPocket.copy(sortOrder = 0))
        }
    }

    @Transaction
    suspend fun replaceAllData(
        transactions: List<TransactionEntity>,
        needs: List<NeedEntity>
    ) {
        replaceAllDataWithRemap(transactions, needs)
    }
}
