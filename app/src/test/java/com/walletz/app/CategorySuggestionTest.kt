package com.walletz.app

import androidx.compose.ui.graphics.toArgb
import com.walletz.app.data.CategoryCatalog
import com.walletz.app.ui.theme.WalletzColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CategorySuggestionTest {

    @Test
    fun suggestCategoryForTitle_expenseIndonesianKeywords() {
        assertEquals("E-Wallet Top-Up", CategoryCatalog.suggestCategoryForTitle("Top up ShopeePay", CategoryCatalog.TYPE_EXPENSE))
        assertEquals("E-Wallet Top-Up", CategoryCatalog.suggestCategoryForTitle("Isi saldo GoPay", CategoryCatalog.TYPE_EXPENSE))
        assertEquals("Bills & Installments", CategoryCatalog.suggestCategoryForTitle("Bayar Paylater", CategoryCatalog.TYPE_EXPENSE))
        assertEquals("Bills & Installments", CategoryCatalog.suggestCategoryForTitle("Beli kuota internet", CategoryCatalog.TYPE_EXPENSE))
        assertEquals("Transportation", CategoryCatalog.suggestCategoryForTitle("Isi bensin pertalite", CategoryCatalog.TYPE_EXPENSE))
        assertEquals("Food & Drinks", CategoryCatalog.suggestCategoryForTitle("Kopi susu", CategoryCatalog.TYPE_EXPENSE))
        assertEquals("Health", CategoryCatalog.suggestCategoryForTitle("Beli obat apotek", CategoryCatalog.TYPE_EXPENSE))
    }

    @Test
    fun suggestCategoryForTitle_expenseEnglishKeywords() {
        assertEquals("Bills & Installments", CategoryCatalog.suggestCategoryForTitle("Mobile data plan", CategoryCatalog.TYPE_EXPENSE))
        assertEquals("Bills & Installments", CategoryCatalog.suggestCategoryForTitle("Electricity bill", CategoryCatalog.TYPE_EXPENSE))
        assertEquals("Transportation", CategoryCatalog.suggestCategoryForTitle("Grab ride to campus", CategoryCatalog.TYPE_EXPENSE))
        assertEquals("Food & Drinks", CategoryCatalog.suggestCategoryForTitle("Lunch with team", CategoryCatalog.TYPE_EXPENSE))
        assertEquals("Study & Tasks", CategoryCatalog.suggestCategoryForTitle("Buy textbook", CategoryCatalog.TYPE_EXPENSE))
        assertEquals("Leisure & Hobbies", CategoryCatalog.suggestCategoryForTitle("Cinema ticket", CategoryCatalog.TYPE_EXPENSE))
    }

    @Test
    fun suggestCategoryForTitle_incomeKeywords() {
        assertEquals("Salary / Freelance", CategoryCatalog.suggestCategoryForTitle("Gaji bulanan", CategoryCatalog.TYPE_INCOME))
        assertEquals("Salary / Freelance", CategoryCatalog.suggestCategoryForTitle("Freelance project fee", CategoryCatalog.TYPE_INCOME))
        assertEquals("Allowance", CategoryCatalog.suggestCategoryForTitle("Monthly allowance", CategoryCatalog.TYPE_INCOME))
        assertEquals("Scholarship", CategoryCatalog.suggestCategoryForTitle("Beasiswa LPDP", CategoryCatalog.TYPE_INCOME))
        assertEquals("Gift / Bonus", CategoryCatalog.suggestCategoryForTitle("Cashback promo", CategoryCatalog.TYPE_INCOME))
    }

    @Test
    fun suggestCategoryForTitle_shortOrUnknown_returnsNull() {
        assertNull(CategoryCatalog.suggestCategoryForTitle("", CategoryCatalog.TYPE_EXPENSE))
        assertNull(CategoryCatalog.suggestCategoryForTitle("A", CategoryCatalog.TYPE_EXPENSE))
        assertNull(CategoryCatalog.suggestCategoryForTitle("Barang random xyz", CategoryCatalog.TYPE_EXPENSE))
    }

    @Test
    fun displayCategoryShort_shortensLongNamesInBothLanguages() {
        assertEquals("Transport", CategoryCatalog.displayCategoryShort("Transportation", isIndonesian = false))
        assertEquals("Transport", CategoryCatalog.displayCategoryShort("Transportation", isIndonesian = true))
        assertEquals("Bills", CategoryCatalog.displayCategoryShort("Bills & Installments", isIndonesian = false))
        assertEquals("Tagihan", CategoryCatalog.displayCategoryShort("Bills & Installments", isIndonesian = true))
        assertEquals("Top-Up", CategoryCatalog.displayCategoryShort("E-Wallet Top-Up", isIndonesian = false))
        assertEquals("Top-Up", CategoryCatalog.displayCategoryShort("E-Wallet Top-Up", isIndonesian = true))
    }

    @Test
    fun categoryColor_isDeterministicAndKeepsSystemCategoriesNeutral() {
        assertEquals(
            WalletzColors.categoryColor("Transportation").toArgb(),
            WalletzColors.categoryColor("transportasi").toArgb()
        )
        assertNotEquals(
            WalletzColors.categoryColor("Food & Drinks").toArgb(),
            WalletzColors.categoryColor("Transportation").toArgb()
        )
        assertTrue(WalletzColors.isNeutralCategory(CategoryCatalog.CATEGORY_ADJUSTMENT))
        assertTrue(WalletzColors.isNeutralCategory(CategoryCatalog.CATEGORY_TRANSFER))
        assertTrue(WalletzColors.isNeutralCategory("Other"))
        assertFalse(WalletzColors.isNeutralCategory("Food & Drinks"))
    }
}
