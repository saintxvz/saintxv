package com.walletz.app

import com.walletz.app.data.CategoryCatalog
import com.walletz.app.ui.compose.categoryIconRes
import com.walletz.app.ui.compose.hasDedicatedCategoryIcon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryIconsTest {

    @Test
    fun everyCatalogCategoryHasAnIcon() {
        val all = CategoryCatalog.EXPENSE_CATEGORIES +
            CategoryCatalog.INCOME_CATEGORIES +
            CategoryCatalog.ALL_FILTER_CATEGORIES
        all.distinct().forEach { category ->
            assertTrue("Kategori \"$category\" belum punya ikon", hasDedicatedCategoryIcon(category))
        }
    }

    @Test
    fun distinctCategoriesGetDistinctIcons() {
        val icons = CategoryCatalog.ALL_FILTER_CATEGORIES.map { categoryIconRes(it) }
        assertEquals("Ada dua kategori yang memakai ikon sama", icons.size, icons.toSet().size)
    }

    @Test
    fun transferFlagAlwaysUsesTransferIcon() {
        val transferIcon = categoryIconRes(CategoryCatalog.CATEGORY_TRANSFER)
        assertEquals(transferIcon, categoryIconRes("Food & Drinks", isTransfer = true))
    }

    @Test
    fun lookupIgnoresCaseAndEdgeWhitespace() {
        assertEquals(categoryIconRes("Health"), categoryIconRes("  health "))
    }

    @Test
    fun unknownCategoryFallsBackToOther() {
        assertEquals(categoryIconRes("Other"), categoryIconRes("Unknown Category"))
        assertNotEquals(categoryIconRes("Health"), categoryIconRes("Unknown Category"))
    }
}
