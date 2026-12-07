package com.walletz.app.ui

import androidx.compose.runtime.Immutable
import android.app.Application
import android.net.Uri
import android.provider.DocumentsContract
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.walletz.app.data.CategoryCatalog
import com.walletz.app.data.WalletzRepository
import com.walletz.app.data.dao.WalletzDao
import com.walletz.app.data.entity.NeedEntity
import com.walletz.app.data.entity.PocketEntity
import com.walletz.app.data.entity.TransactionEntity
import com.walletz.app.util.BalanceCalculator
import com.walletz.app.util.BalanceSummary
import com.walletz.app.util.CategoryStat
import com.walletz.app.util.CsvBackupUtils
import com.walletz.app.util.DateSyncUtils
import com.walletz.app.util.DocxReportGenerator
import com.walletz.app.util.PocketBalance
import com.walletz.app.util.SevenDayFlowRaw
import com.walletz.app.util.TxDayGroup
import com.walletz.app.util.buildSevenDaySpendingSeries
import com.walletz.app.util.dayStartMillis
import com.walletz.app.util.groupTransactionsByDay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

enum class PeriodMode {
    ALL,
    CURRENT_MONTH
}

@Immutable
data class WalletzUiState(
    val isLoading: Boolean = true,
    val isNeedsTab: Boolean = false,
    val periodMode: PeriodMode = PeriodMode.ALL,
    val typeFilter: String? = null,
    val categoryFilter: String? = null,
    val walletFilter: String? = null,
    // Kosong selama loading: default ShopeePay/OVO membuat chip yang sudah dihapus pengguna berkedip.
    val pockets: List<PocketEntity> = emptyList(),
    val periodTransactions: List<TransactionEntity> = emptyList(),
    val filteredTransactions: List<TransactionEntity> = emptyList(),
    val filteredTransactionIds: List<Long> = emptyList(),
    val txDayGroups: List<TxDayGroup> = emptyList(),
    val sevenDayFlow: List<SevenDayFlowRaw> = emptyList(),
    val needs: List<NeedEntity> = emptyList(),
    val totalBalance: Long = 0L,
    val balanceSummary: BalanceSummary = BalanceSummary(0L, 0L, 0L),
    val pocketBalances: List<PocketBalance> = emptyList(),
    /** Saldo seumur hidup per pocket (tidak terpengaruh filter periode); dasar cek "saldo tidak cukup". */
    val overallPocketBalances: List<PocketBalance> = emptyList(),
    val expenseStats: List<CategoryStat> = emptyList(),
    val unfulfilledNeedsTotal: Long = 0L,
    val restoreCount: Int = 0,
    val currentMonthTransactionCount: Int = 0,
    val activeMonthAnchorMillis: Long = DateSyncUtils.nowMillis(),
    val canStepMonthForward: Boolean = false,
    val canStepMonthBackward: Boolean = false,
    val activeMonthReportItemCount: Int = 0,
    /** Jumlah transaksi seumur hidup per pocket (key = nama lowercase), tidak terpengaruh filter periode. */
    val pocketTransactionCounts: Map<String, Int> = emptyMap()
)

class WalletzViewModel(
    application: Application,
    private val savedStateHandle: SavedStateHandle
) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = WalletzRepository(appContext)

    private val isNeedsTabFlow = savedStateHandle.getStateFlow("is_needs_tab", false)
    private val periodModeNameFlow = savedStateHandle.getStateFlow("period_mode", PeriodMode.ALL.name)
    private val monthOffsetFlow = savedStateHandle.getStateFlow("month_offset", 0)
    private val typeFilterFlow = savedStateHandle.getStateFlow<String?>("type_filter", null)
    private val categoryFilterFlow = savedStateHandle.getStateFlow<String?>("category_filter", null)
    private val walletFilterFlow = savedStateHandle.getStateFlow<String?>("wallet_filter", null)
    private val restoreCountFlow = MutableStateFlow(0)

    /**
     * Awal bulan berjalan. Perhitungan "bulan ini" di uiState memakai jam sistem di dalam combine, yang
     * hanya jalan saat ada emisi data; flow ini memaksa hitung ulang begitu bulan berganti saat app
     * dibiarkan terbuka (StateFlow membuang nilai yang sama, jadi hanya emisi saat bulan benar-benar ganti).
     */
    private val monthClockFlow = MutableStateFlow(currentMonthStartMillis())
    private val dayClockFlow = MutableStateFlow(currentDayStartMillis())

    private fun currentMonthStartMillis(): Long =
        DateSyncUtils.getPeriodBounds(DateSyncUtils.nowMillis(), DateSyncUtils.PeriodUnit.MONTH).first

    private fun currentDayStartMillis(): Long =
        dayStartMillis(DateSyncUtils.nowMillis())

    fun refreshClock() {
        monthClockFlow.value = currentMonthStartMillis()
        dayClockFlow.value = currentDayStartMillis()
    }

    // Channel berbuffer: event yang dikirim saat belum ada kolektor (rotasi, app di background)
    // tertahan lalu dikirim ke kolektor berikutnya, tidak hilang seperti SharedFlow tanpa replay.
    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    /**
     * Serialisasi semua aksi tulis yang diawali baca-saldo (check-then-write). Tanpa ini dua aksi hampir
     * bersamaan lolos cek yang sama lalu sama-sama menulis, dan pocket bisa jadi negatif.
     */
    private val writeMutex = Mutex()

    private fun launchWrite(block: suspend () -> Unit): Job =
        viewModelScope.launch(Dispatchers.IO) { writeMutex.withLock { block() } }

    sealed class UiEvent {
        data class ShowMessage(val message: String) : UiEvent()
        data class ShowUndoTransactions(
            val message: String,
            val deleted: List<TransactionEntity>,
            val needToRefulfill: NeedEntity? = null
        ) : UiEvent()
        data class ShowUndoNeed(val message: String, val deleted: NeedEntity) : UiEvent()
        data class ShowInsufficientBalance(
            val itemName: String,
            val requiredAmount: Long,
            val availableBalance: Long,
            val isNeed: Boolean
        ) : UiEvent()
    }

    val uiState: StateFlow<WalletzUiState>

    init {
        // Cash/Tunai adalah pocket terkunci yang harus selalu ada (termasuk untuk data lama
        // yang pocket Cash-nya pernah dihapus sebelum fitur kunci ada).
        viewModelScope.launch(Dispatchers.IO) {
            repository.ensureCashPocketExists()
            com.walletz.app.ui.compose.CategoryPreferences.warmUp(appContext)
        }

        val periodFilterFlow = periodModeNameFlow.map { periodModeName ->
            runCatching { PeriodMode.valueOf(periodModeName) }.getOrDefault(PeriodMode.ALL)
        }

        val txFilterFlow = combine(
            typeFilterFlow,
            categoryFilterFlow,
            walletFilterFlow
        ) { typeFilter, categoryFilter, walletFilter ->
            Triple(typeFilter, categoryFilter, walletFilter)
        }

        val coreDataFlow = combine(
            repository.observeAllTransactions(),
            repository.observeAllNeeds(),
            repository.observeAllPockets()
        ) { allTx, allNeeds, pockets ->
            CoreData(allTx, allNeeds, pockets)
        }

        data class GlobalMetrics(
            val core: CoreData,
            val activePockets: List<PocketEntity>,
            val configuredNames: List<String>,
            val overallTotalBalance: Long,
            val overallPocketBalances: List<PocketBalance>,
            val currentMonthTransactionCount: Int,
            val pocketTransactionCounts: Map<String, Int>,
            val unfulfilledNeedsTotal: Long
        )

        data class PeriodMetrics(
            val periodMode: PeriodMode,
            val periodTransactions: List<TransactionEntity>,
            val balanceSummary: BalanceSummary,
            val pocketBalances: List<PocketBalance>,
            val expenseStats: List<CategoryStat>,
            val sevenDayFlow: List<SevenDayFlowRaw>,
            val activeMonthAnchorMillis: Long,
            val canStepMonthForward: Boolean,
            val canStepMonthBackward: Boolean,
            val activeMonthReportItemCount: Int
        )

        data class FilteredTxMetrics(
            val typeFilter: String?,
            val categoryFilter: String?,
            val walletFilter: String?,
            val filteredTransactions: List<TransactionEntity>,
            val filteredTransactionIds: List<Long>,
            val txDayGroups: List<TxDayGroup>
        )

        val globalMetricsFlow = combine(
            coreDataFlow,
            monthClockFlow
        ) { core, _ ->
            val allTx = core.transactions
            val allNeeds = core.needs
            val activePockets = core.pockets.ifEmpty { CategoryCatalog.defaultPocketEntities().take(1) }
            val configuredNames = activePockets.map { it.name }
            val currentMonthBounds = DateSyncUtils.getPeriodBounds(DateSyncUtils.nowMillis(), DateSyncUtils.PeriodUnit.MONTH)

            var currentMonthCount = 0
            val pocketCounts = HashMap<String, Int>(activePockets.size + 2)
            for (tx in allTx) {
                if (tx.timestamp >= currentMonthBounds.first && tx.timestamp < currentMonthBounds.second) {
                    currentMonthCount++
                }
                val walletKey = CategoryCatalog.normalizeWalletSource(tx.walletSource).lowercase()
                pocketCounts[walletKey] = (pocketCounts[walletKey] ?: 0) + 1
            }

            var unfulfilledTotal = 0L
            for (need in allNeeds) {
                if (!need.isFulfilled) unfulfilledTotal += need.estimatedCost
            }

            GlobalMetrics(
                core = core,
                activePockets = activePockets,
                configuredNames = configuredNames,
                overallTotalBalance = BalanceCalculator.calculateSummary(allTx).balance,
                overallPocketBalances = BalanceCalculator.calculatePocketBalances(allTx, configuredNames),
                currentMonthTransactionCount = currentMonthCount,
                pocketTransactionCounts = pocketCounts,
                unfulfilledNeedsTotal = unfulfilledTotal
            )
        }.flowOn(Dispatchers.Default)

        val periodMetricsFlow = combine(
            globalMetricsFlow,
            periodFilterFlow,
            monthOffsetFlow,
            monthClockFlow,
            dayClockFlow
        ) { global, periodMode, monthOffset, _, _ ->
            val allTx = global.core.transactions
            val allNeeds = global.core.needs
            val nowMs = DateSyncUtils.nowMillis()
            val safeOffset = monthOffset.coerceAtMost(0)
            val anchorMs = if (safeOffset == 0) {
                nowMs
            } else {
                java.util.Calendar.getInstance().apply {
                    timeInMillis = nowMs
                    set(java.util.Calendar.DAY_OF_MONTH, 1)
                    add(java.util.Calendar.MONTH, safeOffset)
                }.timeInMillis
            }
            val bounds = when (periodMode) {
                PeriodMode.ALL -> null
                PeriodMode.CURRENT_MONTH -> DateSyncUtils.getPeriodBounds(anchorMs, DateSyncUtils.PeriodUnit.MONTH)
            }
            val reportAnchor = anchorMs
            val (repStart, repEnd) = DateSyncUtils.getPeriodBounds(reportAnchor, DateSyncUtils.PeriodUnit.MONTH)

            val periodTx: List<TransactionEntity>
            val openingTx: List<TransactionEntity>
            if (bounds != null) {
                val pList = ArrayList<TransactionEntity>()
                val oList = ArrayList<TransactionEntity>()
                for (tx in allTx) {
                    val ts = tx.timestamp
                    if (ts >= bounds.first && ts < bounds.second) {
                        pList.add(tx)
                    } else if (ts < bounds.first) {
                        oList.add(tx)
                    }
                }
                periodTx = pList
                openingTx = oList
            } else {
                periodTx = allTx
                openingTx = emptyList()
            }

            var repIncomeCount = 0
            var repExpenseCount = 0
            for (tx in allTx) {
                if (tx.timestamp >= repStart && tx.timestamp < repEnd && tx.category != CategoryCatalog.CATEGORY_ADJUSTMENT) {
                    if (tx.type == CategoryCatalog.TYPE_INCOME) repIncomeCount++
                    else if (tx.type == CategoryCatalog.TYPE_EXPENSE) repExpenseCount++
                }
            }
            var repNeedsCount = 0
            for (need in allNeeds) {
                if ((need.createdAt >= repStart && need.createdAt < repEnd) || !need.isFulfilled) {
                    repNeedsCount++
                }
            }

            val periodBalances = BalanceCalculator.calculatePeriodBalances(periodTx, openingTx, global.configuredNames)
            PeriodMetrics(
                periodMode = periodMode,
                periodTransactions = periodTx,
                balanceSummary = periodBalances.summary,
                pocketBalances = periodBalances.pockets,
                expenseStats = BalanceCalculator.calculateExpenseBreakdown(periodTx),
                sevenDayFlow = buildSevenDaySpendingSeries(periodTx, nowMillis = nowMs),
                activeMonthAnchorMillis = reportAnchor,
                canStepMonthForward = safeOffset < 0,
                canStepMonthBackward = allTx.any { it.timestamp < repStart },
                activeMonthReportItemCount = repIncomeCount + repExpenseCount + repNeedsCount
            )
        }.flowOn(Dispatchers.Default)

        val filteredTxFlow = combine(
            periodMetricsFlow,
            txFilterFlow
        ) { period, (typeFilter, categoryFilter, walletFilter) ->
            val filteredTx = if (typeFilter == null && categoryFilter == null && walletFilter == null) {
                period.periodTransactions
            } else {
                period.periodTransactions.filter { tx ->
                    val matchesType = typeFilter == null || tx.type == typeFilter
                    val matchesCat = categoryFilter == null || tx.category == categoryFilter
                    val matchesWallet = walletFilter == null ||
                        CategoryCatalog.normalizeWalletSource(tx.walletSource)
                            .equals(walletFilter, ignoreCase = true)
                    matchesType && matchesCat && matchesWallet
                }
            }
            val filteredTxIds = filteredTx.map { it.id }
            val txDayGroups = groupTransactionsByDay(filteredTx)
            FilteredTxMetrics(
                typeFilter = typeFilter,
                categoryFilter = categoryFilter,
                walletFilter = walletFilter,
                filteredTransactions = filteredTx,
                filteredTransactionIds = filteredTxIds,
                txDayGroups = txDayGroups
            )
        }.flowOn(Dispatchers.Default)

        uiState = combine(
            globalMetricsFlow,
            periodMetricsFlow,
            filteredTxFlow,
            isNeedsTabFlow,
            restoreCountFlow
        ) { global, period, filtered, isNeedsTab, restoreCount ->
            WalletzUiState(
                isLoading = false,
                isNeedsTab = isNeedsTab,
                periodMode = period.periodMode,
                typeFilter = filtered.typeFilter,
                categoryFilter = filtered.categoryFilter,
                walletFilter = filtered.walletFilter,
                pockets = global.activePockets,
                periodTransactions = period.periodTransactions,
                filteredTransactions = filtered.filteredTransactions,
                filteredTransactionIds = filtered.filteredTransactionIds,
                txDayGroups = filtered.txDayGroups,
                sevenDayFlow = period.sevenDayFlow,
                needs = global.core.needs,
                totalBalance = global.overallTotalBalance,
                balanceSummary = period.balanceSummary,
                pocketBalances = period.pocketBalances,
                overallPocketBalances = global.overallPocketBalances,
                expenseStats = period.expenseStats,
                unfulfilledNeedsTotal = global.unfulfilledNeedsTotal,
                restoreCount = restoreCount,
                currentMonthTransactionCount = global.currentMonthTransactionCount,
                activeMonthAnchorMillis = period.activeMonthAnchorMillis,
                canStepMonthForward = period.canStepMonthForward,
                canStepMonthBackward = period.canStepMonthBackward,
                activeMonthReportItemCount = period.activeMonthReportItemCount,
                pocketTransactionCounts = global.pocketTransactionCounts
            )
        }.flowOn(Dispatchers.Default) // hitung ulang daftar besar di luar main thread
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                // Baca nilai awal dari savedStateHandle supaya tab Needs dan filter lain tetap terpilih
                // setelah process death & recreation, sebelum combine pertama kali memancarkan.
                initialValue = WalletzUiState(
                    isNeedsTab = savedStateHandle.get<Boolean>("is_needs_tab") ?: false,
                    periodMode = savedStateHandle.get<String>("period_mode")
                        ?.let { runCatching { PeriodMode.valueOf(it) }.getOrNull() }
                        ?: PeriodMode.ALL,
                    typeFilter = savedStateHandle.get<String?>("type_filter"),
                    categoryFilter = savedStateHandle.get<String?>("category_filter"),
                    walletFilter = savedStateHandle.get<String?>("wallet_filter")
                )
            )
    }

    private data class CoreData(
        val transactions: List<TransactionEntity>,
        val needs: List<NeedEntity>,
        val pockets: List<PocketEntity>
    )

    fun setTabNeeds(isNeeds: Boolean) {
        savedStateHandle["is_needs_tab"] = isNeeds
    }

    fun setPeriodAll() {
        savedStateHandle["period_mode"] = PeriodMode.ALL.name
    }

    fun setPeriodCurrentMonth() {
        savedStateHandle["month_offset"] = 0
        savedStateHandle["period_mode"] = PeriodMode.CURRENT_MONTH.name
    }

    fun stepMonth(deltaMonths: Int) {
        if (deltaMonths < 0 && !uiState.value.canStepMonthBackward) return
        val next = ((monthOffsetFlow.value) + deltaMonths).coerceAtMost(0)
        savedStateHandle["month_offset"] = next
        savedStateHandle["period_mode"] = PeriodMode.CURRENT_MONTH.name
    }

    fun toggleTypeFilter(type: String) {
        val current = typeFilterFlow.value
        savedStateHandle["type_filter"] = if (current == type) null else type
    }

    fun toggleCategoryFilter(category: String) {
        val current = categoryFilterFlow.value
        savedStateHandle["category_filter"] = if (current == category) null else category
    }

    fun toggleWalletFilter(walletSource: String) {
        val normalized = CategoryCatalog.normalizeWalletSource(walletSource)
        val current = walletFilterFlow.value
        savedStateHandle["wallet_filter"] = if (current != null && current.equals(normalized, ignoreCase = true)) null else normalized
    }

    fun clearTypeAndCategoryFilters() {
        savedStateHandle["type_filter"] = null
        savedStateHandle["category_filter"] = null
        savedStateHandle["wallet_filter"] = null
    }

    fun addPocket(
        rawName: String,
        iconKey: String,
        colorHex: String,
        successMsg: String,
        duplicateMsg: String,
        emptyMsg: String
    ) {
        launchWrite {
            when (repository.addPocket(rawName, iconKey, colorHex)) {
                WalletzDao.PocketMutationResult.SUCCESS -> _events.send(UiEvent.ShowMessage(successMsg))
                WalletzDao.PocketMutationResult.DUPLICATE_NAME -> _events.send(UiEvent.ShowMessage(duplicateMsg))
                WalletzDao.PocketMutationResult.EMPTY_NAME -> _events.send(UiEvent.ShowMessage(emptyMsg))
                else -> Unit
            }
        }
    }

    fun renamePocket(
        pocketId: Long,
        rawNewName: String,
        iconKey: String? = null,
        colorHex: String? = null,
        successMsg: String,
        duplicateMsg: String,
        emptyMsg: String,
        lockedMsg: String
    ) {
        launchWrite {
            val (res, oldName) = repository.renamePocket(pocketId, rawNewName, iconKey, colorHex)
            when (res) {
                WalletzDao.PocketMutationResult.SUCCESS -> {
                    val newName = CategoryCatalog.canonicalPocketName(rawNewName)
                    if (oldName != null && walletFilterFlow.value.equals(oldName, ignoreCase = true)) {
                        // SavedStateHandle harus diubah dari main thread.
                        withContext(Dispatchers.Main.immediate) {
                            savedStateHandle["wallet_filter"] = newName
                        }
                    }
                    _events.send(UiEvent.ShowMessage(successMsg))
                }
                WalletzDao.PocketMutationResult.DUPLICATE_NAME -> _events.send(UiEvent.ShowMessage(duplicateMsg))
                WalletzDao.PocketMutationResult.EMPTY_NAME -> _events.send(UiEvent.ShowMessage(emptyMsg))
                WalletzDao.PocketMutationResult.LOCKED_POCKET ->
                    _events.send(UiEvent.ShowMessage(lockedMsg))
                else -> Unit
            }
        }
    }

    /** Menampilkan pesan singkat (Toast) dari UI, mis. saat item terkunci disentuh. */
    fun showMessage(message: String) {
        viewModelScope.launch { _events.send(UiEvent.ShowMessage(message)) }
    }

    fun movePocketOrder(pocketId: Long, moveUp: Boolean) {
        launchWrite {
            repository.movePocketOrder(pocketId, moveUp)
        }
    }

    fun deletePocket(
        pocketId: Long,
        successMsg: String,
        lastPocketGuardMsg: String,
        lockedMsg: String
    ) {
        launchWrite {
            val (res, deletedName) = repository.deletePocket(pocketId)
            when (res) {
                WalletzDao.PocketMutationResult.SUCCESS -> {
                    if (deletedName != null && walletFilterFlow.value.equals(deletedName, ignoreCase = true)) {
                        // SavedStateHandle harus diubah dari main thread.
                        withContext(Dispatchers.Main.immediate) {
                            savedStateHandle["wallet_filter"] = null
                        }
                    }
                    _events.send(UiEvent.ShowMessage(successMsg))
                }
                WalletzDao.PocketMutationResult.LAST_POCKET_GUARD ->
                    _events.send(UiEvent.ShowMessage(lastPocketGuardMsg))
                WalletzDao.PocketMutationResult.LOCKED_POCKET ->
                    _events.send(UiEvent.ShowMessage(lockedMsg))
                else -> Unit
            }
        }
    }

    fun saveTransaction(
        existingId: Long?,
        existingTransferGroupId: String? = null,
        title: String,
        amount: Long,
        type: String,
        category: String,
        note: String,
        timestamp: Long,
        needId: Long? = null,
        walletSource: String = CategoryCatalog.WALLET_TUNAI,
        savedMsg: String = "",
        filtersAdjustedMsg: String = ""
    ) {
        launchWrite {
            val normalizedWallet = CategoryCatalog.normalizeWalletSource(walletSource)
            val replacedGroupId = existingTransferGroupId?.takeIf { it.isNotBlank() }
            val isEditing = (existingId ?: 0L) > 0L || replacedGroupId != null
            // Transaksi baru non-expense (mis. income) tidak mungkin membuat saldo negatif: lewati cek.
            if (type == CategoryCatalog.TYPE_EXPENSE || isEditing) {
                val allTx = repository.getAllTransactionsOnce()
                val existingTx = existingId?.takeIf { it > 0L }?.let { id ->
                    allTx.firstOrNull { it.id == id }
                }
                if (type == CategoryCatalog.TYPE_EXPENSE) {
                    val pocketBalance = BalanceCalculator.calculatePocketBalance(allTx, normalizedWallet)
                    val availableBalance = BalanceCalculator.effectiveAvailableForPocket(
                        pocketBalance = pocketBalance,
                        walletSource = normalizedWallet,
                        existingTransaction = existingTx
                    )
                    if (availableBalance < amount) {
                        _events.send(
                            UiEvent.ShowInsufficientBalance(
                                itemName = title,
                                requiredAmount = amount,
                                availableBalance = availableBalance,
                                isNeed = false
                            )
                        )
                        return@launchWrite
                    }
                }
                // Edit semua tipe: transaksi lama (atau seluruh kaki transfer) diganti satu transaksi baru.
                // Sama seperti DAO: bila existingTransferGroupId terisi, seluruh grup diganti.
                val removed = if (replacedGroupId != null) {
                    allTx.filter { it.transferGroupId == replacedGroupId }
                } else {
                    listOfNotNull(existingTx)
                }
                val replacement = TransactionEntity(
                    title = title,
                    amount = amount,
                    type = type,
                    category = category,
                    note = note,
                    timestamp = timestamp,
                    needId = needId,
                    walletSource = normalizedWallet
                )
                if (emitOverdraftIfAny(allTx, removed, listOf(replacement), title)) return@launchWrite
            }
            repository.saveSingleTransaction(
                existingId = existingId,
                existingTransferGroupId = existingTransferGroupId,
                title = title,
                amount = amount,
                type = type,
                category = category,
                note = note,
                timestamp = timestamp,
                needId = needId,
                walletSource = normalizedWallet
            )
            revealSavedTransaction(type, category, listOf(normalizedWallet), timestamp, savedMsg, filtersAdjustedMsg)
        }
    }

    /**
     * Cek perubahan [removed] -> [added] terhadap [all]. Bila ada pocket yang jadi negatif dan lebih
     * buruk dari sebelumnya, kirim [UiEvent.ShowInsufficientBalance] dan kembalikan true (batalkan aksi).
     * Dialog memakai saldo pocket sebelum perubahan sebagai "tersedia" dan besar pengurangannya
     * sebagai "dibutuhkan", sehingga angka tersedia selalu lebih kecil dari yang dibutuhkan.
     */
    private suspend fun emitOverdraftIfAny(
        all: List<TransactionEntity>,
        removed: Collection<TransactionEntity>,
        added: Collection<TransactionEntity>,
        itemName: String
    ): Boolean {
        val (wallet, balanceAfter) = BalanceCalculator.findOverdraft(all, removed, added) ?: return false
        val balanceBefore = BalanceCalculator.calculatePocketBalance(all, wallet)
        _events.send(
            UiEvent.ShowInsufficientBalance(
                itemName = itemName,
                requiredAmount = balanceBefore - balanceAfter,
                availableBalance = balanceBefore,
                isNeed = false
            )
        )
        return true
    }

    /**
     * Dipanggil setelah transaksi BERHASIL disimpan (tidak dipanggil saat ditolak karena saldo kurang).
     *
     * Filter tipe/kategori/pocket/periode yang sedang aktif bisa menyembunyikan transaksi yang baru
     * disimpan sehingga terlihat "tidak terinput". Di sini hanya filter yang benar-benar menyembunyikan
     * transaksi itu yang dilonggarkan; filter yang masih cocok dibiarkan. Lalu pengguna diberi tahu
     * lewat pesan: pesan biasa, atau pesan khusus bila ada filter yang disesuaikan.
     */
    private suspend fun revealSavedTransaction(
        type: String,
        category: String,
        wallets: List<String>,
        timestamp: Long,
        savedMsg: String,
        filtersAdjustedMsg: String
    ) {
        // SavedStateHandle diubah di main thread (sama seperti semua setter filter lainnya).
        val message = withContext(Dispatchers.Main.immediate) {
            var adjusted = false

            val typeFilter = typeFilterFlow.value
            if (typeFilter != null && typeFilter != type) {
                savedStateHandle["type_filter"] = null
                adjusted = true
            }
            val categoryFilter = categoryFilterFlow.value
            if (categoryFilter != null && categoryFilter != category) {
                savedStateHandle["category_filter"] = null
                adjusted = true
            }
            val walletFilter = walletFilterFlow.value
            if (walletFilter != null && wallets.none { it.equals(walletFilter, ignoreCase = true) }) {
                savedStateHandle["wallet_filter"] = null
                adjusted = true
            }

            when (PeriodMode.valueOf(periodModeNameFlow.value)) {
                PeriodMode.ALL -> Unit
                PeriodMode.CURRENT_MONTH -> {
                    val (start, end) = DateSyncUtils.getPeriodBounds(
                        DateSyncUtils.nowMillis(),
                        DateSyncUtils.PeriodUnit.MONTH
                    )
                    if (timestamp < start || timestamp >= end) {
                        savedStateHandle["period_mode"] = PeriodMode.ALL.name
                        adjusted = true
                    }
                }
            }

            if (adjusted) filtersAdjustedMsg else savedMsg
        }
        if (message.isNotEmpty()) _events.send(UiEvent.ShowMessage(message))
    }

    fun saveTransfer(
        existingGroupId: String?,
        existingSingleId: Long?,
        title: String,
        amount: Long,
        fromWallet: String,
        toWallet: String,
        note: String,
        timestamp: Long,
        savedMsg: String = "",
        filtersAdjustedMsg: String = ""
    ) {
        launchWrite {
            val normalizedFrom = CategoryCatalog.normalizeWalletSource(fromWallet)
            val normalizedTo = CategoryCatalog.normalizeWalletSource(toWallet)
            if (!normalizedFrom.equals(normalizedTo, ignoreCase = true) && amount > 0L) {
                val allTx = repository.getAllTransactionsOnce()
                // Transaksi lama yang akan diganti (kaki transfer atau transaksi tunggal) dibuang dari
                // hitungan, lalu dua kaki baru ditambahkan. Pocket mana pun yang jadi negatif ditolak,
                // termasuk pocket tujuan lama yang dananya sudah dibelanjakan.
                val replacedSingle = existingSingleId?.takeIf { it > 0L }
                    ?.let { id -> allTx.firstOrNull { it.id == id } }
                val replacedGroupIds = setOfNotNull(
                    existingGroupId?.takeIf { it.isNotBlank() },
                    replacedSingle?.transferGroupId?.takeIf { it.isNotBlank() }
                )
                val removed = allTx.filter { tx ->
                    tx.id == replacedSingle?.id ||
                        (!tx.transferGroupId.isNullOrBlank() && tx.transferGroupId in replacedGroupIds)
                }
                val outLeg = TransactionEntity(
                    title = title,
                    amount = amount,
                    type = CategoryCatalog.TYPE_TRANSFER,
                    category = CategoryCatalog.CATEGORY_TRANSFER,
                    note = note,
                    timestamp = timestamp,
                    walletSource = normalizedFrom,
                    transferPeerWallet = normalizedTo,
                    isTransferOut = true
                )
                val inLeg = outLeg.copy(
                    walletSource = normalizedTo,
                    transferPeerWallet = normalizedFrom,
                    isTransferOut = false
                )
                if (emitOverdraftIfAny(allTx, removed, listOf(outLeg, inLeg), title)) return@launchWrite
            }
            val saved = repository.saveTransferPair(
                existingGroupId = existingGroupId,
                title = title,
                amount = amount,
                fromWallet = fromWallet,
                toWallet = toWallet,
                note = note,
                timestamp = timestamp,
                existingSingleId = existingSingleId
            )
            // Repo menolak diam-diam (pocket sama / nominal <= 0): jangan tampilkan pesan sukses palsu.
            if (!saved) return@launchWrite
            revealSavedTransaction(
                type = CategoryCatalog.TYPE_TRANSFER,
                category = CategoryCatalog.CATEGORY_TRANSFER,
                wallets = listOf(
                    CategoryCatalog.normalizeWalletSource(fromWallet),
                    CategoryCatalog.normalizeWalletSource(toWallet)
                ),
                timestamp = timestamp,
                savedMsg = savedMsg,
                filtersAdjustedMsg = filtersAdjustedMsg
            )
        }
    }

    fun deleteTransactionWithUndo(tx: TransactionEntity, undoMessage: String) {
        launchWrite {
            // Hapus transfer = hapus kedua kakinya (sama seperti DAO). Tolak bila ada pocket yang jadi negatif.
            val allTx = repository.getAllTransactionsOnce()
            val groupId = tx.transferGroupId
            val removed = if (!groupId.isNullOrBlank()) {
                allTx.filter { it.transferGroupId == groupId }
            } else {
                allTx.filter { it.id == tx.id }
            }
            // Sudah terhapus (mis. hapus dobel): tidak ada yang dihapus dan tidak ada yang bisa di-Undo.
            if (removed.isEmpty()) return@launchWrite
            if (emitOverdraftIfAny(allTx, removed, emptyList(), tx.title)) return@launchWrite
            val res = repository.deleteTransaction(tx)
            if (res.deletedTransactions.isEmpty()) return@launchWrite
            _events.send(
                UiEvent.ShowUndoTransactions(
                    message = undoMessage,
                    deleted = res.deletedTransactions,
                    needToRefulfill = res.unfulfilledNeed
                )
            )
        }
    }

    fun restoreTransactions(items: List<TransactionEntity>, needToRefulfill: NeedEntity? = null) {
        launchWrite {
            // Undo menambah transaksi lagi: tolak bila pocket jadi negatif (dana sudah terpakai sejak hapus).
            val allTx = repository.getAllTransactionsOnce()
            val itemName = items.firstOrNull()?.title.orEmpty()
            // removed = items: id yang sudah ada diganti (bukan dihitung dua kali) bila Undo terpicu dua kali.
            if (emitOverdraftIfAny(allTx, items, items, itemName)) return@launchWrite
            restoreCountFlow.update { it + 1 }
            repository.restoreTransactions(items, needToRefulfill)
        }
    }

    fun saveNeed(existing: NeedEntity?, name: String, cost: Long, category: String) {
        launchWrite {
            if (existing == null) {
                repository.insertNeed(
                    NeedEntity(
                        name = name,
                        estimatedCost = cost,
                        category = category,
                        isFulfilled = false,
                        createdAt = DateSyncUtils.nowMillis()
                    )
                )
            } else {
                val updated = existing.copy(
                    name = name,
                    estimatedCost = cost,
                    category = category
                )
                // Need terpenuhi: transaksi tertaut ikut berubah, jadi pastikan pocket-nya tidak jadi negatif
                // (mis. nominal dinaikkan melebihi saldo pocket transaksi itu).
                val linkedTxId = existing.linkedTxId
                if (existing.isFulfilled && linkedTxId != null) {
                    val allTx = repository.getAllTransactionsOnce()
                    val linkedTx = allTx.firstOrNull { it.id == linkedTxId }
                    if (linkedTx != null) {
                        val replacement = linkedTx.copy(title = name, amount = cost, category = category)
                        if (BalanceCalculator.findOverdraft(allTx, listOf(linkedTx), listOf(replacement)) != null) {
                            val pocketBalance = BalanceCalculator.calculatePocketBalance(allTx, linkedTx.walletSource)
                            _events.send(
                                UiEvent.ShowInsufficientBalance(
                                    itemName = name,
                                    requiredAmount = cost,
                                    availableBalance = BalanceCalculator.effectiveAvailableForPocket(
                                        pocketBalance = pocketBalance,
                                        walletSource = linkedTx.walletSource,
                                        existingTransaction = linkedTx
                                    ),
                                    isNeed = true
                                )
                            )
                            return@launchWrite
                        }
                    }
                }
                repository.updateNeedAndLinkedTx(updated)
            }
        }
    }

    fun toggleNeed(
        need: NeedEntity,
        note: String,
        fulfilledMsg: String,
        unlinkedMsg: String
    ) {
        launchWrite {
            // Snapshot Need dari UI bisa basi: status dan nominal dibaca ulang dari DB.
            val fresh = repository.getNeedById(need.id) ?: return@launchWrite
            // Status sudah berubah sejak diketuk (mis. diketuk dua kali): jangan balik arah.
            if (fresh.isFulfilled != need.isFulfilled) return@launchWrite
            // Pocket tujuan eksplisit: pocket filter aktif, kalau tidak ada maka Cash. Tidak bergantung
            // pada urutan pocket. Nama pocket disebut di pesan sukses supaya pengguna tahu ke mana dicatat.
            val targetWallet = uiState.value.walletFilter ?: CategoryCatalog.WALLET_TUNAI
            if (!fresh.isFulfilled) {
                // Cek ke saldo pocket yang benar-benar akan dipotong, bukan total gabungan semua pocket.
                val pocketBalance = BalanceCalculator.calculatePocketBalance(
                    repository.getAllTransactionsOnce(),
                    targetWallet
                )
                if (BalanceCalculator.isInsufficientBalance(pocketBalance, fresh.estimatedCost)) {
                    _events.send(
                        UiEvent.ShowInsufficientBalance(
                            itemName = fresh.name,
                            requiredAmount = fresh.estimatedCost,
                            availableBalance = pocketBalance,
                            isNeed = true
                        )
                    )
                    return@launchWrite
                }
            }
            val result = repository.toggleNeedFulfilledDetailed(fresh, note, targetWallet)
            if (result.isNowFulfilled) {
                // fulfilledMsg memuat satu placeholder %1$s untuk nama pocket.
                _events.send(
                    UiEvent.ShowMessage(
                        String.format(
                            fulfilledMsg,
                            CategoryCatalog.displayPocketName(targetWallet, DateSyncUtils.activeIsIndonesian)
                        )
                    )
                )
            } else {
                val deleted = result.deletion?.deletedTransactions.orEmpty()
                if (deleted.isNotEmpty()) {
                    // Uncheck menghapus transaksi tertaut: beri Undo supaya tidak hilang permanen.
                    _events.send(
                        UiEvent.ShowUndoTransactions(
                            message = unlinkedMsg,
                            deleted = deleted,
                            needToRefulfill = result.deletion?.unfulfilledNeed
                        )
                    )
                } else {
                    _events.send(UiEvent.ShowMessage(unlinkedMsg))
                }
            }
        }
    }

    fun deleteNeedWithUndo(need: NeedEntity, undoMessage: String) {
        launchWrite {
            repository.deleteNeed(need)
            _events.send(UiEvent.ShowUndoNeed(undoMessage, need))
        }
    }

    fun restoreNeed(need: NeedEntity) {
        launchWrite {
            restoreCountFlow.update { it + 1 }
            repository.restoreNeed(need)
        }
    }

    fun adjustPocketBalancesTo(
        targetPocketBalances: Map<String, Long>,
        customNote: String,
        defaultTitle: String,
        defaultNote: String,
        successMsg: String,
        unchangedMsg: String
    ) {
        launchWrite {
            // Baca saldo kini langsung dari DB supaya delta tidak dihitung dari snapshot UI yang basi
            // (mis. terbuka lama atau ada transaksi masuk setelah sheet dibuka).
            val freshTx = repository.getAllTransactionsOnce()
            val freshPockets = repository.getAllPocketsOnce()
            val configuredNames = freshPockets.map { it.name }
            val freshPocketBalances = BalanceCalculator.calculatePocketBalances(freshTx, configuredNames)
            val recordedMap = freshPocketBalances.associate { it.walletSource to it.balance }
            val walletOrder = freshPockets.map { it.name }
            val timestamp = DateSyncUtils.nowMillis()
            val adjustments = BalanceCalculator.buildPocketAdjustmentTransactions(
                recordedPocketBalances = recordedMap,
                targetPocketBalances = targetPocketBalances,
                defaultTitle = defaultTitle,
                note = customNote.ifBlank { defaultNote },
                timestamp = timestamp,
                walletOrder = walletOrder
            )
            if (adjustments.isEmpty()) {
                _events.send(UiEvent.ShowMessage(unchangedMsg))
                return@launchWrite
            }
            repository.adjustPocketBalances(adjustments)
            _events.send(UiEvent.ShowMessage(successMsg))
        }
    }

    suspend fun generateFullCsv(): String = withContext(Dispatchers.IO) {
        // Satu snapshot @Transaction: backup tidak memuat transaksi baru dengan needs/pockets lama.
        val snapshot = repository.getSnapshot()
        CsvBackupUtils.buildFullCsv(snapshot.transactions, snapshot.needs, pockets = snapshot.pockets)
    }

    fun previewCsvImport(rawCsv: String): CsvBackupUtils.CsvImportResult {
        return CsvBackupUtils.parseFullCsv(rawCsv)
    }

    fun applyCsvImport(
        parsed: CsvBackupUtils.CsvImportResult,
        successTemplate: String,
        skippedTemplate: String,
        errorMsg: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                writeMutex.withLock {
                    // Backup gagal (mis. disk penuh) = batal: data lama belum disentuh.
                    writeInternalAutoBackupCsv()
                    repository.replaceAllData(
                        transactions = parsed.transactions,
                        needs = parsed.needs,
                        importedPockets = parsed.pockets
                    )
                    // Seluruh data baru saja diganti: reset filter periode/tipe/kategori/dompet supaya hasil
                    // import langsung kelihatan (filter lama bisa menyembunyikannya sampai app dibuka ulang).
                    // SavedStateHandle ditulis dari main thread.
                    withContext(Dispatchers.Main) {
                        setPeriodAll()
                        clearTypeAndCategoryFilters()
                    }
                    val msg = if (parsed.skippedRows > 0) {
                        String.format(
                            skippedTemplate,
                            parsed.transactions.size,
                            parsed.needs.size,
                            parsed.skippedRows
                        )
                    } else {
                        String.format(
                            successTemplate,
                            parsed.transactions.size,
                            parsed.needs.size
                        )
                    }
                    _events.send(UiEvent.ShowMessage(msg))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(UiEvent.ShowMessage(errorMsg))
            }
        }
    }

    /**
     * Tulis CSV backup ke [uri] di viewModelScope: rotasi layar tidak membatalkan ekspor. Hasil dikirim
     * sebagai event (pesan sukses/gagal), jadi tetap sampai ke UI baru. File setengah jadi dihapus.
     */
    fun exportCsvTo(uri: Uri, successMsg: String, errorMsg: String): Job =
        exportTo(uri, successMsg, errorMsg) { out ->
            val csv = generateFullCsv()
            out.write(csv.toByteArray(Charsets.UTF_8))
        }

    fun exportDocxTo(uri: Uri, successMsg: String, errorMsg: String): Job =
        exportTo(uri, successMsg, errorMsg) { out ->
            val input = buildActiveMonthReportInput()
            DocxReportGenerator.writeMonthlyReportDocx(out, input)
        }

    private fun exportTo(
        uri: Uri,
        successMsg: String,
        errorMsg: String,
        write: suspend (java.io.OutputStream) -> Unit
    ): Job = viewModelScope.launch(Dispatchers.IO) {
        var completed = false
        try {
            val stream = appContext.contentResolver.openOutputStream(uri)
                ?: throw IOException("OutputStream null")
            stream.use { out ->
                write(out)
                // Flush hanya bila stream belum ditutup oleh write() (mis. ZipOutputStream.use di dalam).
                // Stream yang sudah ditutup akan melempar IOException saat flush; tangkap dengan aman.
                try { out.flush() } catch (_: IOException) { }
            }
            completed = true
            _events.send(UiEvent.ShowMessage(successMsg))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _events.send(UiEvent.ShowMessage(errorMsg))
        } finally {
            if (!completed) {
                // Gagal atau dibatalkan: jangan tinggalkan file setengah jadi di tujuan.
                withContext(NonCancellable) {
                    try {
                        DocumentsContract.deleteDocument(appContext.contentResolver, uri)
                    } catch (_: Exception) {
                        // Tidak semua provider mendukung hapus; abaikan.
                    }
                }
            }
        }
    }

    fun getAutoBackupDir(): File {
        return File(appContext.filesDir, "auto_backups").apply { mkdirs() }
    }

    fun enforceAutoBackupRetention(maxFiles: Int = MAX_AUTO_BACKUPS) {
        val dir = getAutoBackupDir()
        val files = dir.listFiles()?.sortedByDescending { it.lastModified() } ?: return
        if (files.size > maxFiles) {
            files.drop(maxFiles).forEach { it.delete() }
        }
    }

    fun listInternalAutoBackups(): List<File> {
        val dir = getAutoBackupDir()
        return dir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".csv") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    suspend fun writeInternalAutoBackupCsv() {
        val csv = generateFullCsv()
        val dir = getAutoBackupDir()
        val file = File(dir, "walletz_autobackup_${System.currentTimeMillis()}.csv")
        var completed = false
        try {
            file.writeText(csv, Charsets.UTF_8)
            completed = true
        } finally {
            // Disk penuh dll: buang file backup setengah jadi supaya tidak dikira backup valid.
            if (!completed) file.delete()
        }
        enforceAutoBackupRetention()
    }

    fun resetCurrentMonthWithBackup(msgTemplate: String, errorMsg: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                writeMutex.withLock {
                    val now = DateSyncUtils.nowMillis()
                    val (startM, endM) = DateSyncUtils.getPeriodBounds(now, DateSyncUtils.PeriodUnit.MONTH)
                    val label = DateSyncUtils.formatMonthLabel(now)
                    val allTx = repository.getAllTransactionsOnce()
                    val deletedItems = allTx.filter { it.timestamp >= startM && it.timestamp < endM }
                    // Bulan kosong: tidak ada yang perlu dihapus atau di-backup; beri tahu pengguna.
                    if (deletedItems.isEmpty()) {
                        _events.send(UiEvent.ShowMessage(String.format(msgTemplate, 0, label)))
                        return@withLock
                    }
                    // Menghapus transaksi bulan ini (mis. pemasukan) bisa membuat pocket negatif: tolak seperti hapus biasa.
                    if (emitOverdraftIfAny(allTx, deletedItems, emptyList(), label)) return@withLock
                    writeInternalAutoBackupCsv()
                    val count = repository.deleteTransactionsInRange(startM, endM)
                    _events.send(
                        UiEvent.ShowUndoTransactions(
                            message = String.format(msgTemplate, count, label),
                            deleted = deletedItems
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(UiEvent.ShowMessage(errorMsg))
            }
        }
    }

    suspend fun buildActiveMonthReportInput(): DocxReportGenerator.MonthlyReportInput =
        withContext(Dispatchers.IO) {
            val state = uiState.value
            // Anchor yang sama dengan label dialog export dan hitungan minimal item (activeMonthReportItemCount),
            // supaya label, gating, dan isi laporan selalu merujuk bulan yang sama.
            val anchorMillis = state.activeMonthAnchorMillis
            val (monthStart, monthEnd) = DateSyncUtils.getPeriodBounds(anchorMillis, DateSyncUtils.PeriodUnit.MONTH)
            // Satu snapshot @Transaction: transaksi, needs, dan pockets laporan berasal dari saat yang sama.
            val snapshot = repository.getSnapshot()
            val allTx = snapshot.transactions
            val allNeeds = snapshot.needs
            val monthTx = allTx.filter { it.timestamp >= monthStart && it.timestamp < monthEnd }
            val openingTx = allTx.filter { it.timestamp < monthStart }
            val configuredNames = snapshot.pockets.ifEmpty { state.pockets }.map { it.name }
            val periodBalances = BalanceCalculator.calculatePeriodBalances(monthTx, openingTx, configuredNames)
            val overallBalance = BalanceCalculator.calculateSummary(allTx).balance
            val monthNeeds = allNeeds.filter { (it.createdAt >= monthStart && it.createdAt < monthEnd) || !it.isFulfilled }

            val isId = DateSyncUtils.activeIsIndonesian
            DocxReportGenerator.MonthlyReportInput(
                monthLabel = DateSyncUtils.formatMonthLabel(anchorMillis, isId),
                isIndonesian = isId,
                pocketBalances = periodBalances.pockets,
                periodSummary = periodBalances.summary,
                overallBalance = overallBalance,
                openingBalance = BalanceCalculator.calculateSummary(openingTx).balance,
                monthTransactions = monthTx,
                monthNeeds = monthNeeds
            )
        }

    companion object {
        const val MAX_AUTO_BACKUPS = 10
    }
}
