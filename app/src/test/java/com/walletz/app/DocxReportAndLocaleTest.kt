package com.walletz.app

import com.walletz.app.data.CategoryCatalog
import com.walletz.app.data.entity.NeedEntity
import com.walletz.app.data.entity.TransactionEntity
import com.walletz.app.util.BalanceSummary
import com.walletz.app.util.DateSyncUtils
import com.walletz.app.util.DocxReportGenerator
import com.walletz.app.util.PocketBalance
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

class DocxReportAndLocaleTest {

    @After
    fun resetLocaleFlag() {
        DateSyncUtils.activeIsIndonesian = false
    }

    @Test
    fun categoryAndPocketDisplayHelpers_localizeKnownValuesAndPreserveCustomNames() {
        assertEquals("Food & Drinks", CategoryCatalog.displayCategory("Food & Drinks", isIndonesian = false))
        assertEquals("Makan & Minum", CategoryCatalog.displayCategory("Food & Drinks", isIndonesian = true))
        assertEquals("Makan & Minum", CategoryCatalog.displayCategory("makan & minum", isIndonesian = true))
        assertEquals("Penyesuaian", CategoryCatalog.displayCategory(CategoryCatalog.CATEGORY_ADJUSTMENT, isIndonesian = true))

        assertEquals("Cash", CategoryCatalog.displayPocketName("Tunai", isIndonesian = false))
        assertEquals("Tunai", CategoryCatalog.displayPocketName("Cash", isIndonesian = true))
        assertEquals("Tabungan", CategoryCatalog.displayPocketName("Savings", isIndonesian = true))
        assertEquals("BCA", CategoryCatalog.displayPocketName("bca", isIndonesian = true))
        assertEquals("Dompet Kuliah", CategoryCatalog.displayPocketName("Dompet Kuliah", isIndonesian = true))
        assertEquals("Tunai", CategoryCatalog.displayPocketName("Cash", isIndonesian = true))
        assertEquals("Cash", CategoryCatalog.displayPocketName("Tunai", isIndonesian = false))
    }

    @Test
    fun dateSyncUtils_switchesMonthFormatWithActiveLanguageFlag() {
        val decBounds = DateSyncUtils.getMonthBounds(2026, 11) // December 2026
        DateSyncUtils.activeIsIndonesian = false
        assertEquals("December 2026", DateSyncUtils.formatMonthLabel(decBounds.first))

        DateSyncUtils.activeIsIndonesian = true
        assertEquals("Desember 2026", DateSyncUtils.formatMonthLabel(decBounds.first))
    }

    @Test
    fun docxReportGenerator_producesValidOoxmlZipWithSanitizedXmlAndLocalizedTables() {
        DateSyncUtils.activeIsIndonesian = true
        val input = DocxReportGenerator.MonthlyReportInput(
            monthLabel = "Desember 2026",
            isIndonesian = true,
            pocketBalances = listOf(
                PocketBalance("Cash", 450_000L, 1_000_000L, 550_000L),
                PocketBalance("OVO", 150_000L, 0L, 0L)
            ),
            periodSummary = BalanceSummary(balance = 600_000L, income = 1_000_000L, expense = 550_000L),
            overallBalance = 600_000L,
            openingBalance = 150_000L,
            monthTransactions = listOf(
                TransactionEntity(1, "Gaji & Bonus <Proyek>", 1_000_000L, CategoryCatalog.TYPE_INCOME, "Salary / Freelance", "", 1_700_000_000_000L, walletSource = "Cash"),
                TransactionEntity(2, "Makan \"Siang\"\u0000\u0007", 50_000L, CategoryCatalog.TYPE_EXPENSE, "Food & Drinks", "", 1_700_000_010_000L, walletSource = "Cash"),
                TransactionEntity(3, "Kos Bulanan", 500_000L, CategoryCatalog.TYPE_EXPENSE, "Rent & Bills", "", 1_700_000_020_000L, walletSource = "Cash")
            ),
            monthNeeds = listOf(
                NeedEntity(1, "Kabel LAN", 35_000L, "Study & Tasks", isFulfilled = false, createdAt = 1_700_000_000_000L),
                NeedEntity(2, "Mousepad", 40_000L, "Study & Tasks", isFulfilled = true, createdAt = 1_700_000_005_000L)
            )
        )

        assertEquals(5, input.totalEligibleItems)

        val baos = ByteArrayOutputStream()
        DocxReportGenerator.writeMonthlyReportDocx(baos, input)
        val bytes = baos.toByteArray()
        assertTrue(bytes.isNotEmpty())

        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entries[entry.name] = zis.readBytes()
                entry = zis.nextEntry
            }
        }

        assertTrue(entries.containsKey("[Content_Types].xml"))
        assertTrue(entries.containsKey("_rels/.rels"))
        assertTrue(entries.containsKey("word/document.xml"))

        // Parse every XML entry with strict DOM parser to guarantee zero malformed XML / illegal control chars
        val dbf = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        entries.forEach { (name, xmlBytes) ->
            val doc = dbf.newDocumentBuilder().parse(ByteArrayInputStream(xmlBytes))
            assertTrue("Empty XML root for $name", doc.documentElement != null)
        }

        val docXml = entries.getValue("word/document.xml").toString(Charsets.UTF_8)
        assertTrue(docXml.contains("LAPORAN KEUANGAN BULANAN"))
        assertTrue(docXml.contains("Gaji &amp; Bonus &lt;Proyek&gt;"))
        assertTrue(docXml.contains("Makan &quot;Siang&quot;"))
        assertFalse(docXml.contains("\u0000"))
        assertFalse(docXml.contains("\u0007"))
        assertTrue(docXml.contains("Sisa Saldo Kantong — Tunai"))
        assertTrue(docXml.contains("Makan &amp; Minum"))
        assertTrue(docXml.contains("Kos &amp; Tagihan"))
        assertTrue(docXml.contains("Kebutuhan Belum Tercukupi (1)"))
        assertTrue(docXml.contains("Kebutuhan Sudah Tercukupi (1)"))
        // Saldo awal ditampilkan supaya ringkasan tersambung: 150.000 + 1.000.000 - 550.000 = 600.000
        assertTrue(docXml.contains("Saldo Awal Bulan Ini"))
        assertTrue(docXml.contains("Rp 150.000"))
    }

    private fun sampleInput(
        isIndonesian: Boolean,
        title: String,
        timestamp: Long
    ) = DocxReportGenerator.MonthlyReportInput(
        monthLabel = "Test",
        isIndonesian = isIndonesian,
        pocketBalances = listOf(PocketBalance("Cash", 50_000L, 100_000L, 50_000L)),
        periodSummary = BalanceSummary(balance = 50_000L, income = 100_000L, expense = 50_000L),
        overallBalance = 50_000L,
        openingBalance = 0L,
        monthTransactions = listOf(
            TransactionEntity(1, "Gaji", 100_000L, CategoryCatalog.TYPE_INCOME, "Salary / Freelance", "", timestamp, walletSource = "Cash"),
            TransactionEntity(2, title, 50_000L, CategoryCatalog.TYPE_EXPENSE, "Food & Drinks", "", timestamp + 1_000L, walletSource = "Cash")
        ),
        monthNeeds = emptyList()
    )

    private fun renderDocumentXml(input: DocxReportGenerator.MonthlyReportInput): String {
        val baos = ByteArrayOutputStream()
        DocxReportGenerator.writeMonthlyReportDocx(baos, input)
        ZipInputStream(ByteArrayInputStream(baos.toByteArray())).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name == "word/document.xml") return zis.readBytes().toString(Charsets.UTF_8)
                entry = zis.nextEntry
            }
        }
        error("word/document.xml not found")
    }

    @Test
    fun docxReportGenerator_keepsEmojiAndDropsOnlyInvalidXmlChars() {
        // U+1F35C (ramen) berada di luar BMP; lone surrogate \uD800 harus tetap dibuang.
        val docXml = renderDocumentXml(sampleInput(false, "Makan \uD83C\uDF5C siang\uD800", 1_692_000_000_000L))
        assertTrue(docXml.contains("Makan \uD83C\uDF5C siang"))
        assertFalse(docXml.contains("\uD800"))
    }

    @Test
    fun docxReportGenerator_emitsElementsInSchemaOrder() {
        val docXml = renderDocumentXml(sampleInput(false, "Makan", 1_692_000_000_000L))
        // CT_PPr: spacing harus mendahului jc (sel kolom Nominal right-aligned).
        assertTrue(docXml.contains("<w:jc w:val=\"right\"/>"))
        assertFalse(Regex("<w:jc [^>]*/><w:spacing").containsMatchIn(docXml))
        assertTrue(Regex("<w:spacing [^>]*/><w:jc w:val=\"right\"/>").containsMatchIn(docXml))
        // CT_PageMar: header, footer, gutter wajib ada.
        assertTrue(docXml.contains("w:header=\"708\" w:footer=\"708\" w:gutter=\"0\""))
    }

    @Test
    fun docxReportGenerator_datesFollowInputLanguageNotGlobalFlag() {
        DateSyncUtils.activeIsIndonesian = true
        val docXml = renderDocumentXml(sampleInput(false, "Makan", 1_692_000_000_000L)) // 14 Aug 2023
        assertTrue(docXml.contains(" Aug 2023"))
    }
}
