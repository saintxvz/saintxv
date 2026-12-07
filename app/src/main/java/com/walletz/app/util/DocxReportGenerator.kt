package com.walletz.app.util

import com.walletz.app.data.CategoryCatalog
import com.walletz.app.data.entity.NeedEntity
import com.walletz.app.data.entity.TransactionEntity
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object DocxReportGenerator {

    const val MIN_REQUIRED_ITEMS = 5

    data class MonthlyReportInput(
        val monthLabel: String,
        val isIndonesian: Boolean,
        val pocketBalances: List<PocketBalance>,
        val periodSummary: BalanceSummary,
        val overallBalance: Long,
        /** Saldo kumulatif semua transaksi sebelum awal bulan (sudah termasuk dalam [periodSummary].balance). */
        val openingBalance: Long,
        val monthTransactions: List<TransactionEntity>,
        val monthNeeds: List<NeedEntity>
    ) {
        val incomeItems: List<TransactionEntity>
            get() = monthTransactions
                .filter { it.type == CategoryCatalog.TYPE_INCOME && it.category != CategoryCatalog.CATEGORY_ADJUSTMENT }
                .sortedBy { it.timestamp }

        val expenseItems: List<TransactionEntity>
            get() = monthTransactions
                .filter { it.type == CategoryCatalog.TYPE_EXPENSE && it.category != CategoryCatalog.CATEGORY_ADJUSTMENT }
                .sortedBy { it.timestamp }

        /** Satu baris per transfer: pakai kaki keluar (isTransferOut) supaya pasangan tidak dobel. */
        val transferItems: List<TransactionEntity>
            get() = monthTransactions
                .filter {
                    it.type == CategoryCatalog.TYPE_TRANSFER &&
                        it.isTransferOut &&
                        !it.transferPeerWallet.isNullOrBlank()
                }
                .sortedBy { it.timestamp }

        val unfulfilledNeeds: List<NeedEntity>
            get() = monthNeeds.filter { !it.isFulfilled }.sortedBy { it.createdAt }

        val fulfilledNeeds: List<NeedEntity>
            get() = monthNeeds.filter { it.isFulfilled }.sortedBy { it.createdAt }

        val netAdjustmentAmount: Long
            get() = monthTransactions
                .filter { it.category == CategoryCatalog.CATEGORY_ADJUSTMENT }
                .sumOf { if (it.type == CategoryCatalog.TYPE_INCOME) it.amount else -it.amount }

        val totalEligibleItems: Int
            get() = incomeItems.size + expenseItems.size + monthNeeds.size
    }

    fun writeMonthlyReportDocx(outputStream: OutputStream, input: MonthlyReportInput) {
        val xml = buildDocumentXml(input)
        ZipOutputStream(outputStream).use { zip ->
            zip.putNextEntry(ZipEntry("[Content_Types].xml"))
            zip.write(CONTENT_TYPES_XML.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("_rels/.rels"))
            zip.write(ROOT_RELS_XML.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("word/document.xml"))
            zip.write(xml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
    }

    private fun buildDocumentXml(input: MonthlyReportInput): String {
        val id = input.isIndonesian
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>""")

        sb.append(paragraph(if (id) "LAPORAN KEUANGAN BULANAN — WALLETZ" else "MONTHLY FINANCIAL REPORT — WALLETZ", bold = true, sizeHalfPt = 30))
        sb.append(paragraph(if (id) "Periode Aktif: ${input.monthLabel}" else "Active Period: ${input.monthLabel}", bold = false, sizeHalfPt = 21))
        sb.append(paragraph("", bold = false, sizeHalfPt = 12))

        // 1. Ringkasan Pemasukan, Pengeluaran & Sisa Saldo
        sb.append(paragraph(if (id) "1. Ringkasan Pemasukan, Pengeluaran & Sisa Saldo" else "1. Income, Expense & Remaining Balance Summary", bold = true, sizeHalfPt = 23))
        val summaryRows = mutableListOf(
            TableRow(
                cells = listOf(if (id) "Keterangan" else "Description", if (id) "Nominal" else "Amount"),
                isHeader = true
            ),
            TableRow(
                cells = listOf(if (id) "Saldo Awal Bulan Ini" else "Opening Balance", CurrencyUtils.formatRupiah(input.openingBalance))
            ),
            TableRow(
                cells = listOf(if (id) "Total Pemasukan Bulan Ini" else "Total Monthly Income", CurrencyUtils.formatRupiah(input.periodSummary.income))
            ),
            TableRow(
                cells = listOf(if (id) "Total Pengeluaran Bulan Ini" else "Total Monthly Expense", CurrencyUtils.formatRupiah(input.periodSummary.expense))
            ),
            *if (input.netAdjustmentAmount != 0L) {
                arrayOf(
                    TableRow(
                        cells = listOf(
                            if (id) "Penyesuaian Saldo Bersih Bulan Ini" else "Net Monthly Balance Adjustment",
                            CurrencyUtils.formatRupiah(input.netAdjustmentAmount)
                        )
                    )
                )
            } else {
                emptyArray()
            },
            TableRow(
                cells = listOf(if (id) "Sisa Saldo Periode Ini" else "Remaining Period Balance", CurrencyUtils.formatRupiah(input.periodSummary.balance)),
                isBold = true
            ),
            TableRow(
                cells = listOf(if (id) "Total Sisa Saldo Keseluruhan" else "Total Overall Remaining Balance", CurrencyUtils.formatRupiah(input.overallBalance)),
                isBold = true
            )
        )
        input.pocketBalances.forEach { pb ->
            val pocketDisplay = CategoryCatalog.displayPocketName(pb.walletSource, id)
            val label = if (id) "Sisa Saldo Kantong — $pocketDisplay" else "Pocket Remaining Balance — $pocketDisplay"
            summaryRows.add(TableRow(cells = listOf(label, CurrencyUtils.formatRupiah(pb.balance))))
        }
        sb.append(table(summaryRows, listOf(6200, 3400), rightAlignCols = setOf(1)))
        sb.append(paragraph("", bold = false, sizeHalfPt = 14))

        // 2. Daftar Pemasukan
        sb.append(paragraph(if (id) "2. Daftar Pemasukan (${input.incomeItems.size})" else "2. Income List (${input.incomeItems.size})", bold = true, sizeHalfPt = 23))
        if (input.incomeItems.isEmpty()) {
            sb.append(paragraph(if (id) "Tidak ada catatan pemasukan pada bulan ini." else "No income entries recorded for this month.", bold = false, sizeHalfPt = 20))
        } else {
            val rows = mutableListOf(
                TableRow(
                    cells = listOf(
                        "No",
                        if (id) "Tanggal" else "Date",
                        if (id) "Judul" else "Title",
                        if (id) "Kategori" else "Category",
                        if (id) "Kantong" else "Pocket",
                        if (id) "Nominal" else "Amount"
                    ),
                    isHeader = true
                )
            )
            input.incomeItems.forEachIndexed { idx, tx ->
                rows.add(
                    TableRow(
                        cells = listOf(
                            "${idx + 1}",
                            DateSyncUtils.formatDateOnly(tx.timestamp, id),
                            tx.title,
                            CategoryCatalog.displayCategory(tx.category, id),
                            CategoryCatalog.displayPocketName(tx.walletSource, id),
                            CurrencyUtils.formatRupiah(tx.amount)
                        )
                    )
                )
            }
            rows.add(
                TableRow(
                    cells = listOf("", "", if (id) "Total Pemasukan" else "Total Income", "", "", CurrencyUtils.formatRupiah(input.periodSummary.income)),
                    isBold = true,
                    isSummary = true
                )
            )
            sb.append(table(rows, listOf(550, 1550, 2600, 1750, 1350, 1800), rightAlignCols = setOf(5)))
        }
        sb.append(paragraph("", bold = false, sizeHalfPt = 14))

        // 3. Daftar Pengeluaran
        sb.append(paragraph(if (id) "3. Daftar Pengeluaran (${input.expenseItems.size})" else "3. Expense List (${input.expenseItems.size})", bold = true, sizeHalfPt = 23))
        if (input.expenseItems.isEmpty()) {
            sb.append(paragraph(if (id) "Tidak ada catatan pengeluaran pada bulan ini." else "No expense entries recorded for this month.", bold = false, sizeHalfPt = 20))
        } else {
            val rows = mutableListOf(
                TableRow(
                    cells = listOf(
                        "No",
                        if (id) "Tanggal" else "Date",
                        if (id) "Judul" else "Title",
                        if (id) "Kategori" else "Category",
                        if (id) "Kantong" else "Pocket",
                        if (id) "Nominal" else "Amount"
                    ),
                    isHeader = true
                )
            )
            input.expenseItems.forEachIndexed { idx, tx ->
                rows.add(
                    TableRow(
                        cells = listOf(
                            "${idx + 1}",
                            DateSyncUtils.formatDateOnly(tx.timestamp, id),
                            tx.title,
                            CategoryCatalog.displayCategory(tx.category, id),
                            CategoryCatalog.displayPocketName(tx.walletSource, id),
                            CurrencyUtils.formatRupiah(tx.amount)
                        )
                    )
                )
            }
            rows.add(
                TableRow(
                    cells = listOf("", "", if (id) "Total Pengeluaran" else "Total Expense", "", "", CurrencyUtils.formatRupiah(input.periodSummary.expense)),
                    isBold = true,
                    isSummary = true
                )
            )
            sb.append(table(rows, listOf(550, 1550, 2600, 1750, 1350, 1800), rightAlignCols = setOf(5)))
        }
        sb.append(paragraph("", bold = false, sizeHalfPt = 14))

        // 4. Kebutuhan Belum Tercukupi
        sb.append(paragraph(if (id) "4. Kebutuhan Belum Tercukupi (${input.unfulfilledNeeds.size})" else "4. Unfulfilled Needs (${input.unfulfilledNeeds.size})", bold = true, sizeHalfPt = 23))
        if (input.unfulfilledNeeds.isEmpty()) {
            sb.append(paragraph(if (id) "Tidak ada kebutuhan yang belum tercukupi." else "No unfulfilled needs recorded.", bold = false, sizeHalfPt = 20))
        } else {
            val rows = mutableListOf(
                TableRow(
                    cells = listOf(
                        "No",
                        if (id) "Nama Kebutuhan" else "Need Item",
                        if (id) "Kategori" else "Category",
                        "Status",
                        if (id) "Estimasi Biaya" else "Estimated Cost"
                    ),
                    isHeader = true
                )
            )
            input.unfulfilledNeeds.forEachIndexed { idx, need ->
                rows.add(
                    TableRow(
                        cells = listOf(
                            "${idx + 1}",
                            need.name,
                            CategoryCatalog.displayCategory(need.category, id),
                            if (id) "Belum Tercukupi" else "Unfulfilled",
                            CurrencyUtils.formatRupiah(need.estimatedCost)
                        )
                    )
                )
            }
            val totalUnfulfilled = input.unfulfilledNeeds.sumOf { it.estimatedCost }
            rows.add(
                TableRow(
                    cells = listOf("", if (id) "Total Estimasi Belum Tercukupi" else "Total Unfulfilled Estimate", "", "", CurrencyUtils.formatRupiah(totalUnfulfilled)),
                    isBold = true,
                    isSummary = true
                )
            )
            sb.append(table(rows, listOf(550, 3250, 2100, 1800, 1900), rightAlignCols = setOf(4)))
        }
        sb.append(paragraph("", bold = false, sizeHalfPt = 14))

        // 5. Kebutuhan Sudah Tercukupi
        sb.append(paragraph(if (id) "5. Kebutuhan Sudah Tercukupi (${input.fulfilledNeeds.size})" else "5. Fulfilled Needs (${input.fulfilledNeeds.size})", bold = true, sizeHalfPt = 23))
        if (input.fulfilledNeeds.isEmpty()) {
            sb.append(paragraph(if (id) "Belum ada kebutuhan yang tercukupi pada bulan ini." else "No fulfilled needs recorded this month.", bold = false, sizeHalfPt = 20))
        } else {
            val rows = mutableListOf(
                TableRow(
                    cells = listOf(
                        "No",
                        if (id) "Nama Kebutuhan" else "Need Item",
                        if (id) "Kategori" else "Category",
                        "Status",
                        if (id) "Biaya" else "Cost"
                    ),
                    isHeader = true
                )
            )
            input.fulfilledNeeds.forEachIndexed { idx, need ->
                rows.add(
                    TableRow(
                        cells = listOf(
                            "${idx + 1}",
                            need.name,
                            CategoryCatalog.displayCategory(need.category, id),
                            if (id) "Sudah Tercukupi" else "Fulfilled",
                            CurrencyUtils.formatRupiah(need.estimatedCost)
                        )
                    )
                )
            }
            val totalFulfilled = input.fulfilledNeeds.sumOf { it.estimatedCost }
            rows.add(
                TableRow(
                    cells = listOf("", if (id) "Total Kebutuhan Tercukupi" else "Total Fulfilled Needs", "", "", CurrencyUtils.formatRupiah(totalFulfilled)),
                    isBold = true,
                    isSummary = true
                )
            )
            sb.append(table(rows, listOf(550, 3250, 2100, 1800, 1900), rightAlignCols = setOf(4)))
        }

        // 6. Mutasi Transfer Antar Kantong (hanya jika ada)
        if (input.transferItems.isNotEmpty()) {
            sb.append(paragraph("", bold = false, sizeHalfPt = 14))
            sb.append(paragraph(if (id) "6. Mutasi Transfer Antar Kantong (${input.transferItems.size})" else "6. Pocket Transfers (${input.transferItems.size})", bold = true, sizeHalfPt = 23))
            val rows = mutableListOf(
                TableRow(
                    cells = listOf(
                        "No",
                        if (id) "Tanggal" else "Date",
                        if (id) "Judul" else "Title",
                        if (id) "Dari" else "From",
                        if (id) "Ke" else "To",
                        if (id) "Nominal" else "Amount"
                    ),
                    isHeader = true
                )
            )
            input.transferItems.forEachIndexed { idx, tx ->
                rows.add(
                    TableRow(
                        cells = listOf(
                            "${idx + 1}",
                            DateSyncUtils.formatDateOnly(tx.timestamp, id),
                            tx.title,
                            CategoryCatalog.displayPocketName(tx.walletSource, id),
                            CategoryCatalog.displayPocketName(tx.transferPeerWallet, id),
                            CurrencyUtils.formatRupiah(tx.amount)
                        )
                    )
                )
            }
            rows.add(
                TableRow(
                    cells = listOf("", "", if (id) "Total Transfer" else "Total Transfers", "", "", CurrencyUtils.formatRupiah(input.transferItems.sumOf { it.amount })),
                    isBold = true,
                    isSummary = true
                )
            )
            sb.append(table(rows, listOf(550, 1550, 2500, 1700, 1700, 1600), rightAlignCols = setOf(5)))
        }

        sb.append("""<w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1134" w:right="1134" w:bottom="1134" w:left="1134" w:header="708" w:footer="708" w:gutter="0"/></w:sectPr>""")
        sb.append("</w:body></w:document>")
        return sb.toString()
    }

    private data class TableRow(
        val cells: List<String>,
        val isHeader: Boolean = false,
        val isBold: Boolean = false,
        val isSummary: Boolean = false
    )

    private fun paragraph(text: String, bold: Boolean, sizeHalfPt: Int): String {
        val boldTag = if (bold) "<w:b/>" else ""
        return """<w:p><w:pPr><w:spacing w:after="80"/></w:pPr><w:r><w:rPr>$boldTag<w:sz w:val="$sizeHalfPt"/><w:szCs w:val="$sizeHalfPt"/></w:rPr>${textRuns(text)}</w:r></w:p>"""
    }

    /** Baris baru (LF/CRLF/CR) jadi <w:br/> di antara potongan <w:t>; newline mentah di <w:t> dibaca Word sebagai spasi. */
    private fun textRuns(text: String): String {
        val parts = text.replace("\r\n", "\n").replace('\r', '\n').split('\n')
        return parts.joinToString("<w:br/>") { part ->
            """<w:t xml:space="preserve">${escapeXml(part)}</w:t>"""
        }
    }

    private fun table(rows: List<TableRow>, colWidths: List<Int>, rightAlignCols: Set<Int> = emptySet()): String {
        val totalWidth = colWidths.sum()
        val sb = StringBuilder()
        sb.append(
            """<w:tbl><w:tblPr>""" +
                """<w:tblW w:w="$totalWidth" w:type="dxa"/>""" +
                """<w:tblBorders>""" +
                """<w:top w:val="single" w:sz="6" w:space="0" w:color="333333"/>""" +
                """<w:left w:val="single" w:sz="6" w:space="0" w:color="333333"/>""" +
                """<w:bottom w:val="single" w:sz="6" w:space="0" w:color="333333"/>""" +
                """<w:right w:val="single" w:sz="6" w:space="0" w:color="333333"/>""" +
                """<w:insideH w:val="single" w:sz="4" w:space="0" w:color="999999"/>""" +
                """<w:insideV w:val="single" w:sz="4" w:space="0" w:color="999999"/>""" +
                """</w:tblBorders>""" +
                """<w:tblCellMar><w:top w:w="80" w:type="dxa"/><w:left w:w="100" w:type="dxa"/><w:bottom w:w="80" w:type="dxa"/><w:right w:w="100" w:type="dxa"/></w:tblCellMar>""" +
                """</w:tblPr><w:tblGrid>"""
        )
        colWidths.forEach { w -> sb.append("""<w:gridCol w:w="$w"/>""") }
        sb.append("</w:tblGrid>")

        rows.forEach { row ->
            sb.append("<w:tr>")
            if (row.isHeader) sb.append("<w:trPr><w:tblHeader/></w:trPr>")
            row.cells.forEachIndexed { colIndex, value ->
                val width = colWidths.getOrElse(colIndex) { 1800 }
                val fillHex = when {
                    row.isHeader -> "E5E7EB"
                    row.isSummary -> "F3F4F6"
                    else -> null
                }
                val shading = if (fillHex != null) """<w:shd w:val="clear" w:color="auto" w:fill="$fillHex"/>""" else ""
                val boldTag = if (row.isHeader || row.isBold) "<w:b/>" else ""
                val jcTag = if (colIndex in rightAlignCols) """<w:jc w:val="right"/>""" else ""
                sb.append(
                    """<w:tc><w:tcPr><w:tcW w:w="$width" w:type="dxa"/>$shading</w:tcPr>""" +
                        """<w:p><w:pPr><w:spacing w:before="20" w:after="20"/>$jcTag</w:pPr><w:r><w:rPr>$boldTag<w:sz w:val="19"/><w:szCs w:val="19"/></w:rPr>""" +
                        """${textRuns(value)}</w:r></w:p></w:tc>"""
                )
            }
            sb.append("</w:tr>")
        }
        sb.append("</w:tbl>")
        return sb.toString()
    }

    /**
     * Escape + buang karakter yang tidak valid di XML 1.0. Iterasi per code point (bukan per Char UTF-16)
     * supaya karakter di luar BMP seperti emoji tetap utuh; surrogate yatim tetap dibuang.
     */
    private fun escapeXml(raw: String): String {
        val sb = StringBuilder(raw.length + 16)
        var i = 0
        while (i < raw.length) {
            val cp = raw.codePointAt(i)
            i += Character.charCount(cp)
            val validXmlChar = cp == 0x9 || cp == 0xA || cp == 0xD ||
                (cp in 0x20..0xD7FF) || (cp in 0xE000..0xFFFD) || (cp in 0x10000..0x10FFFF)
            if (!validXmlChar) continue
            when (cp) {
                '&'.code -> sb.append("&amp;")
                '<'.code -> sb.append("&lt;")
                '>'.code -> sb.append("&gt;")
                '"'.code -> sb.append("&quot;")
                '\''.code -> sb.append("&apos;")
                else -> sb.appendCodePoint(cp)
            }
        }
        return sb.toString()
    }

    private const val CONTENT_TYPES_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""

    private const val ROOT_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""
}
