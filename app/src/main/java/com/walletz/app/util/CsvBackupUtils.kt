package com.walletz.app.util

import com.walletz.app.data.CategoryCatalog
import com.walletz.app.data.entity.NeedEntity
import com.walletz.app.data.entity.PocketEntity
import com.walletz.app.data.entity.TransactionEntity
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

object CsvBackupUtils {

    /** Batas ukuran berkas impor. Backup Walletz wajar jauh di bawah ini; berkas lebih besar bukan backup. */
    const val MAX_IMPORT_BYTES = 10 * 1024 * 1024

    /** Berkas impor melebihi [MAX_IMPORT_BYTES]. */
    class CsvTooLargeException : IOException("CSV file exceeds $MAX_IMPORT_BYTES bytes")

    /**
     * Baca [input] sebagai teks UTF-8 dengan batas [maxBytes]. Pembacaan berhenti begitu batas terlampaui
     * (tanpa memuat seluruh berkas), supaya berkas besar/biner tidak memicu OutOfMemoryError.
     */
    fun readTextLimited(input: InputStream, maxBytes: Int = MAX_IMPORT_BYTES): String {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            total += n
            if (total > maxBytes) throw CsvTooLargeException()
            out.write(buffer, 0, n)
        }
        return String(out.toByteArray(), Charsets.UTF_8)
    }

    private const val UTF8_BOM = "\uFEFF"
    private val DANGEROUS_PREFIXES = charArrayOf('=', '+', '-', '@', '\t', '\r')

    data class CsvImportResult(
        val transactions: List<TransactionEntity>,
        val needs: List<NeedEntity>,
        val pockets: List<PocketEntity> = emptyList(),
        val hasPocketsSection: Boolean = false,
        val skippedRows: Int = 0,
        val invalidDateRows: Int = 0,
        /** True bila file punya tanda kutip yang tidak ditutup (sebagian baris rusak dibuang). */
        val malformed: Boolean = false
    ) {
        val totalValidCount: Int
            get() = transactions.size + needs.size + pockets.size
    }

    /**
     * "Perlu dilindungi" = string diawali nol atau lebih apostrof lalu satu karakter berbahaya.
     * Definisi yang sama dipakai saat ekspor dan impor supaya sanitasi selalu bisa dibalik:
     * `-5` -> `'-5` -> `-5`, dan `'-5` -> `''-5` -> `'-5`.
     */
    private fun needsProtection(s: String): Boolean {
        val i = s.indexOfFirst { it != '\'' }
        return i >= 0 && s[i] in DANGEROUS_PREFIXES
    }

    fun sanitizeFormulaCell(raw: String): String =
        if (raw.isNotEmpty() && needsProtection(raw)) "'$raw" else raw

    fun unsanitizeFormulaCell(cell: String): String =
        if (cell.length >= 2 && cell[0] == '\'' && needsProtection(cell.substring(1))) {
            cell.substring(1)
        } else {
            cell
        }

    fun escapeCsvField(value: String): String {
        val safe = sanitizeFormulaCell(value)
        val escaped = safe.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    fun buildFullCsv(
        transactions: List<TransactionEntity>,
        needs: List<NeedEntity>,
        pockets: List<PocketEntity> = emptyList()
    ): String {
        val sb = StringBuilder()
        sb.append(UTF8_BOM)
        sb.append("[TRANSACTIONS]\n")
        sb.append("ID,Date,Type,Title,Category,Amount,Note,NeedID,WalletSource,TransferGroupID,TransferPeerWallet,IsTransferOut\n")
        for (tx in transactions) {
            val dateStr = DateSyncUtils.formatCsvTimestamp(tx.timestamp)
            val typeStr = when (tx.type) {
                CategoryCatalog.TYPE_INCOME -> "Income"
                CategoryCatalog.TYPE_TRANSFER -> "Transfer"
                else -> "Expense"
            }
            val walletStr = CategoryCatalog.normalizeWalletSource(tx.walletSource)
            val groupStr = tx.transferGroupId?.let { escapeCsvField(it) } ?: ""
            val peerStr = tx.transferPeerWallet?.let { escapeCsvField(CategoryCatalog.normalizeWalletSource(it)) } ?: ""
            val outFlag = if (tx.isTransferOut) 1 else 0
            sb.append(
                "${tx.id},$dateStr,$typeStr,${escapeCsvField(tx.title)},${escapeCsvField(tx.category)},${tx.amount},${escapeCsvField(tx.note)},${tx.needId ?: ""},${escapeCsvField(walletStr)},$groupStr,$peerStr,$outFlag\n"
            )
        }

        sb.append("\n[NEEDS]\n")
        sb.append("ID,Name,EstimatedCost,Category,Fulfilled,CreatedAt,LinkedTxID\n")
        for (need in needs) {
            sb.append(
                "${need.id},${escapeCsvField(need.name)},${need.estimatedCost},${escapeCsvField(need.category)},${if (need.isFulfilled) 1 else 0},${DateSyncUtils.formatCsvTimestamp(need.createdAt)},${need.linkedTxId ?: ""}\n"
            )
        }

        if (pockets.isNotEmpty()) {
            sb.append("\n[POCKETS]\n")
            sb.append("ID,Name,SortOrder,Icon,ColorHex\n")
            for (pocket in pockets.sortedBy { it.sortOrder }) {
                sb.append(
                    "${pocket.id},${escapeCsvField(pocket.name)},${pocket.sortOrder},${escapeCsvField(pocket.iconKey)},${escapeCsvField(pocket.colorHex)}\n"
                )
            }
        }

        return sb.toString()
    }

    fun parseFullCsv(rawCsv: String): CsvImportResult {
        val clean = rawCsv.removePrefix(UTF8_BOM)
        if (clean.isBlank()) {
            return CsvImportResult(emptyList(), emptyList())
        }

        val split = splitCsvRecords(clean)
        var skippedRows = 0
        val lines: List<String> = if (split.unterminatedQuote && split.records.isNotEmpty()) {
            // Tanda kutip yatim membuat record TERAKHIR menelan seluruh sisa file. Pecah kembali jadi
            // baris biasa agar kerusakan terbatas. Baris pertamanya adalah baris yang rusak: dibuang
            // dan dihitung 1 skipped. Sisanya diproses normal; baris yang gagal dihitung sendiri.
            skippedRows++
            split.records.dropLast(1) + split.records.last().lines().drop(1)
        } else {
            split.records
        }
        val malformed = split.unterminatedQuote
        val txList = mutableListOf<TransactionEntity>()
        val needList = mutableListOf<NeedEntity>()
        val pocketList = mutableListOf<PocketEntity>()

        var section = ""
        var hasPocketsSection = false
        var invalidDateRows = 0

        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            when (trimmed) {
                "[TRANSACTIONS]" -> {
                    section = "TRANSACTIONS"
                    continue
                }
                "[NEEDS]" -> {
                    section = "NEEDS"
                    continue
                }
                "[RECURRING]" -> {
                    // Legacy section from old backups: recognised only so its rows are ignored.
                    section = "RECURRING_LEGACY"
                    continue
                }
                "[POCKETS]" -> {
                    section = "POCKETS"
                    hasPocketsSection = true
                    continue
                }
            }
            if (trimmed.startsWith("ID,")) continue

            if (section.isEmpty()) {
                skippedRows++
                continue
            }

            val cols = parseCsvLine(line)
            when (section) {
                "TRANSACTIONS" -> {
                    if (cols.size < 6) {
                        skippedRows++
                        continue
                    }
                    val origId = cols[0].trim().toLongOrNull() ?: 0L
                    val timestamp = DateSyncUtils.parseCsvTimestampStrict(cols[1])
                    if (timestamp == null) {
                        skippedRows++
                        invalidDateRows++
                        continue
                    }
                    val rawType = cols[2].trim()
                    val type = when {
                        rawType.equals("Income", ignoreCase = true) ||
                            rawType.equals("Pemasukan", ignoreCase = true) ||
                            rawType.equals(CategoryCatalog.TYPE_INCOME, ignoreCase = true) -> CategoryCatalog.TYPE_INCOME
                        rawType.equals("Transfer", ignoreCase = true) ||
                            rawType.equals(CategoryCatalog.TYPE_TRANSFER, ignoreCase = true) -> CategoryCatalog.TYPE_TRANSFER
                        rawType.equals("Expense", ignoreCase = true) ||
                            rawType.equals("Pengeluaran", ignoreCase = true) ||
                            rawType.equals(CategoryCatalog.TYPE_EXPENSE, ignoreCase = true) -> CategoryCatalog.TYPE_EXPENSE
                        else -> {
                            skippedRows++
                            continue
                        }
                    }
                    val rawTitle = unsanitizeFormulaCell(cols[3]).trim()
                    val rawCategory = unsanitizeFormulaCell(cols[4]).trim()
                    val category = if (rawCategory.isBlank()) {
                        if (type == CategoryCatalog.TYPE_TRANSFER) CategoryCatalog.CATEGORY_TRANSFER else "Other"
                    } else {
                        CategoryCatalog.normalizeCategory(rawCategory)
                    }
                    val title = CategoryCatalog.normalizeLegacyAdjustmentTitle(rawTitle, category)
                    val amount = cols[5].trim().toLongOrNull() ?: 0L
                    val rawNote = if (cols.size >= 7) unsanitizeFormulaCell(cols[6]) else ""
                    val note = CategoryCatalog.normalizeLegacyBoilerplateNote(rawNote)
                    val needId = if (cols.size >= 8) cols[7].trim().toLongOrNull() else null
                    val rawWallet = if (cols.size >= 9) unsanitizeFormulaCell(cols[8]) else ""
                    val walletSource = CategoryCatalog.normalizeWalletSource(rawWallet)
                    val transferGroupId = if (cols.size >= 10) {
                        unsanitizeFormulaCell(cols[9]).trim().ifBlank { null }
                    } else null
                    val transferPeerWallet = if (cols.size >= 11) {
                        val rawPeer = unsanitizeFormulaCell(cols[10]).trim()
                        if (rawPeer.isBlank()) null else CategoryCatalog.normalizeWalletSource(rawPeer)
                    } else null
                    val isTransferOut = if (cols.size >= 12) {
                        cols[11].trim() == "1" || cols[11].trim().equals("true", ignoreCase = true)
                    } else false

                    if (title.isBlank() || amount <= 0L) {
                        skippedRows++
                        continue
                    }

                    txList.add(
                        TransactionEntity(
                            id = origId,
                            title = title,
                            amount = amount,
                            type = type,
                            category = category,
                            note = note,
                            timestamp = timestamp,
                            needId = needId,
                            walletSource = walletSource,
                            transferGroupId = transferGroupId,
                            transferPeerWallet = transferPeerWallet,
                            isTransferOut = isTransferOut
                        )
                    )
                }

                "NEEDS" -> {
                    if (cols.size < 5) {
                        skippedRows++
                        continue
                    }
                    val origId = cols[0].trim().toLongOrNull() ?: 0L
                    val name = unsanitizeFormulaCell(cols[1]).trim()
                    val cost = cols[2].trim().toLongOrNull() ?: 0L
                    val rawCategory = unsanitizeFormulaCell(cols[3]).trim()
                    val category = if (rawCategory.isBlank()) "Other" else CategoryCatalog.normalizeCategory(rawCategory)
                    val fulfilled = cols[4].trim() == "1" || cols[4].trim().equals("true", ignoreCase = true)
                    val createdAt = if (cols.size >= 6 && cols[5].trim().isNotEmpty()) {
                        val parsedCreated = DateSyncUtils.parseCsvTimestampStrict(cols[5])
                        if (parsedCreated == null) {
                            skippedRows++
                            invalidDateRows++
                            continue
                        }
                        parsedCreated
                    } else {
                        DateSyncUtils.nowMillis()
                    }
                    val linkedTx = if (cols.size >= 7) cols[6].trim().toLongOrNull() else null

                    if (name.isBlank() || cost <= 0L) {
                        skippedRows++
                        continue
                    }

                    needList.add(
                        NeedEntity(
                            id = origId,
                            name = name,
                            estimatedCost = cost,
                            category = category,
                            isFulfilled = fulfilled,
                            createdAt = createdAt,
                            linkedTxId = linkedTx
                        )
                    )
                }

                "RECURRING_LEGACY" -> Unit

                "POCKETS" -> {
                    if (cols.size < 2) {
                        skippedRows++
                        continue
                    }
                    val origId = cols[0].trim().toLongOrNull() ?: 0L
                    val rawName = unsanitizeFormulaCell(cols[1]).trim()
                    if (rawName.isBlank()) {
                        skippedRows++
                        continue
                    }
                    val normalizedName = CategoryCatalog.canonicalPocketName(
                        CategoryCatalog.normalizeWalletSource(rawName)
                    )
                    val preset = CategoryCatalog.inferPresetForName(normalizedName)
                    val order = if (cols.size >= 3) cols[2].trim().toIntOrNull() ?: pocketList.size else pocketList.size
                    val iconKey = if (cols.size >= 4) {
                        unsanitizeFormulaCell(cols[3]).trim().ifBlank { preset.iconKey }
                    } else preset.iconKey
                    val colorHex = if (cols.size >= 5) {
                        unsanitizeFormulaCell(cols[4]).trim().ifBlank { preset.colorHex }
                    } else preset.colorHex

                    if (pocketList.none { it.name.equals(normalizedName, ignoreCase = true) }) {
                        pocketList.add(
                            PocketEntity(
                                id = origId,
                                name = normalizedName,
                                sortOrder = order,
                                iconKey = iconKey,
                                colorHex = colorHex
                            )
                        )
                    }
                }
            }
        }

        val (validTransactions, droppedTransferRows) = validateTransfers(txList)

        return CsvImportResult(
            transactions = validTransactions,
            needs = needList,
            pockets = pocketList,
            hasPocketsSection = hasPocketsSection,
            skippedRows = skippedRows + droppedTransferRows,
            invalidDateRows = invalidDateRows,
            malformed = malformed
        )
    }

    /**
     * Buang baris Transfer yang tidak membentuk pasangan sah, supaya saldo total tetap seimbang.
     * Satu grup sah bila: tepat 2 kaki (satu keluar, satu masuk), nominal sama, pocket berbeda,
     * dan masing-masing menunjuk pocket lawannya. Kaki tanpa `transferGroupId` selalu dibuang.
     * Mengembalikan daftar yang dipertahankan (urutan asli) dan jumlah baris yang dibuang.
     */
    private fun validateTransfers(txs: List<TransactionEntity>): Pair<List<TransactionEntity>, Int> {
        val transfers = txs.filter { it.type == CategoryCatalog.TYPE_TRANSFER }
        val validGroupIds = transfers
            .filter { !it.transferGroupId.isNullOrBlank() }
            .groupBy { it.transferGroupId!! }
            .filter { (_, legs) ->
                if (legs.size != 2) return@filter false
                val out = legs.firstOrNull { it.isTransferOut } ?: return@filter false
                val inn = legs.firstOrNull { !it.isTransferOut } ?: return@filter false
                out.amount == inn.amount &&
                    !out.walletSource.equals(inn.walletSource, ignoreCase = true) &&
                    out.transferPeerWallet.equals(inn.walletSource, ignoreCase = true) &&
                    inn.transferPeerWallet.equals(out.walletSource, ignoreCase = true)
            }
            .keys
        val kept = txs.filter {
            it.type != CategoryCatalog.TYPE_TRANSFER || it.transferGroupId in validGroupIds
        }
        return kept to (txs.size - kept.size)
    }

    /**
     * Hasil [splitCsvRecords]. [unterminatedQuote] true bila teks berakhir saat masih di dalam
     * tanda kutip; dalam kasus itu record terakhir memuat seluruh sisa file sejak kutip yatim.
     */
    data class SplitResult(val records: List<String>, val unterminatedQuote: Boolean)

    /**
     * Pecah teks CSV jadi record. Newline di dalam tanda kutip ganda tidak mengakhiri record.
     * Akhir record: \n, \r\n, atau \r saat tidak di dalam tanda kutip.
     */
    fun splitCsvRecords(text: String): SplitResult {
        val records = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                c == '"' -> {
                    // "" di dalam kutip = tanda kutip ter-escape; toggle dua kali = tetap sama.
                    inQuotes = !inQuotes
                    current.append(c)
                }
                !inQuotes && (c == '\n' || c == '\r') -> {
                    if (c == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                    records.add(current.toString())
                    current.setLength(0)
                }
                else -> current.append(c)
            }
            i++
        }
        if (current.isNotEmpty()) records.add(current.toString())
        return SplitResult(records = records, unterminatedQuote = inQuotes)
    }

    fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    current.append(c)
                }
            } else {
                when (c) {
                    '"' -> inQuotes = true
                    ',' -> {
                        result.add(current.toString())
                        current.setLength(0)
                    }
                    else -> current.append(c)
                }
            }
            i++
        }
        result.add(current.toString())
        return result
    }
}
