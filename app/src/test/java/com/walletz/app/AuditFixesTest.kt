package com.walletz.app

import com.walletz.app.data.CategoryCatalog
import com.walletz.app.ui.compose.formatLiveRupiahInput
import com.walletz.app.ui.compose.reformatAmountInput
import com.walletz.app.util.CsvBackupUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream

class AuditFixesTest {

    // --- #5 batas ukuran impor ---
    @Test
    fun readTextLimited_readsWithinLimitAndRejectsOverLimit() {
        val ok = "a,b\n".toByteArray()
        assertEquals("a,b\n", CsvBackupUtils.readTextLimited(ByteArrayInputStream(ok), maxBytes = ok.size))
        try {
            CsvBackupUtils.readTextLimited(ByteArrayInputStream(ok), maxBytes = ok.size - 1)
            fail("harus menolak berkas melebihi batas")
        } catch (_: CsvBackupUtils.CsvTooLargeException) {
        }
    }

    // --- #14 field nominal ---
    @Test
    fun formatLiveRupiahInput_capsDigitsInsteadOfReturningRaw() {
        val twentyDigits = "9".repeat(20)
        val formatted = formatLiveRupiahInput(twentyDigits, allowNegative = false)
        assertEquals(16, formatted.count { it.isDigit() })
        assertFalse(formatted == twentyDigits)
    }

    @Test
    fun formatLiveRupiahInput_pasteDropsDecimalFractionExplicitly() {
        assertEquals("1.500", formatLiveRupiahInput("1.500,50", allowNegative = false, isPaste = true))
        assertEquals("1.500", formatLiveRupiahInput("1,500.50", allowNegative = false, isPaste = true))
        assertEquals("1.500", formatLiveRupiahInput("1500.5", allowNegative = false, isPaste = true))
        // Titik ribuan murni (3 digit di belakang) tetap angka utuh.
        assertEquals("1.500", formatLiveRupiahInput("1.500", allowNegative = false, isPaste = true))
        // Mengetik biasa tidak membuang digit.
        assertEquals("15", formatLiveRupiahInput("15", allowNegative = false))
    }

    @Test
    fun reformatAmountInput_keepsCursorAfterSameDigitWhenThousandSeparatorsChange() {
        // "1.500" + ketik "2" tepat setelah "1": raw "12.500" kursor 2 -> "12.500", kursor setelah "2".
        val r = reformatAmountInput("12.500", cursor = 2, previous = "1.500", allowNegative = false)
        assertEquals("12.500", r.text)
        assertEquals(2, r.cursor)

        // Sisip digit di depan: "1.500" -> "91.500", kursor di setelah "9".
        val front = reformatAmountInput("91.500", cursor = 1, previous = "1.500", allowNegative = false)
        assertEquals("91.500", front.text)
        assertEquals(1, front.cursor)

        // Menambah ribuan baru: "999" + "9" di tengah -> "9.999", kursor setelah digit ke-2.
        val grow = reformatAmountInput("9999", cursor = 2, previous = "999", allowNegative = false)
        assertEquals("9.999", grow.text)
        assertEquals(3, grow.cursor)
    }

    @Test
    fun reformatAmountInput_pasteMovesCursorToEnd() {
        val r = reformatAmountInput("1.500,50", cursor = 8, previous = "", allowNegative = false)
        assertEquals("1.500", r.text)
        assertEquals(r.text.length, r.cursor)
    }

    // --- #15 boilerplate dua bahasa ---
    @Test
    fun boilerplateNote_matchesBothLanguagesAndTitleFollowsDisplayLanguage() {
        assertTrue(CategoryCatalog.isBoilerplateNote("Manual balance adjustment"))
        assertTrue(CategoryCatalog.isBoilerplateNote(" penyesuaian saldo manual "))
        assertTrue(CategoryCatalog.isBoilerplateNote("Dari daftar kebutuhan"))
        assertFalse(CategoryCatalog.isBoilerplateNote("Catatan saya"))

        assertEquals("Penyesuaian Saldo", CategoryCatalog.displayAdjustmentTitle("Balance Adjustment", true))
        assertEquals("Balance Adjustment", CategoryCatalog.displayAdjustmentTitle("Penyesuaian Saldo", false))
        assertEquals("Koreksi", CategoryCatalog.displayAdjustmentTitle("Koreksi", true))
    }

    // --- #21 token pocket ---
    @Test
    fun inferPresetForName_matchesWholeWordsOnly() {
        assertEquals(CategoryCatalog.ICON_CASH, CategoryCatalog.inferPresetForName("Bridge").iconKey)
        assertEquals(CategoryCatalog.ICON_CASH, CategoryCatalog.inferPresetForName("Blue Fund").iconKey)
        assertEquals(CategoryCatalog.ICON_BANK, CategoryCatalog.inferPresetForName("BRI Utama").iconKey)
        assertEquals(CategoryCatalog.ICON_BANK, CategoryCatalog.inferPresetForName("Bank-Jago").iconKey)
        assertEquals(CategoryCatalog.ICON_SAVINGS, CategoryCatalog.inferPresetForName("Dana Darurat").iconKey)
    }

    // --- #22 helper suffix ---
    @Test
    fun renameAdjustmentTitleSuffix_replacesOnlyMatchingSuffix() {
        assertEquals("Adj (Cash)", CategoryCatalog.renameAdjustmentTitleSuffix("Adj (Dompet)", "Dompet", "Cash"))
        assertEquals("Adj (Cash)", CategoryCatalog.renameAdjustmentTitleSuffix("Adj (dompet)", "Dompet", "Cash"))
        assertNull(CategoryCatalog.renameAdjustmentTitleSuffix("Adj (Lain)", "Dompet", "Cash"))
    }

    // --- #23 surrogate pair ---
    @Test
    fun takeSafe_neverSplitsSurrogatePair() {
        val emoji = "\uD83D\uDE00" // satu code point, dua char
        val text = "a".repeat(23) + emoji + "b"
        val cut = CategoryCatalog.takeSafe(text, 24)
        assertEquals("a".repeat(23), cut)
        assertTrue(cut.none { Character.isSurrogate(it) })
        assertEquals("abc", CategoryCatalog.takeSafe("abc", 24))
        assertEquals(
            "a".repeat(22) + emoji,
            CategoryCatalog.takeSafe("a".repeat(22) + emoji + "zz", 24)
        )
        assertEquals("a".repeat(23), CategoryCatalog.canonicalPocketName(text).take(23))
    }
}
