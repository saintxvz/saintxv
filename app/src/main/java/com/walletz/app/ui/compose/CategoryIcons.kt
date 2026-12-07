package com.walletz.app.ui.compose

import com.walletz.app.R
import com.walletz.app.data.CategoryCatalog

private val CATEGORY_ICONS: Map<String, Int> = mapOf(
    // Expense
    "Food & Drinks" to R.drawable.ic_cat_food,
    "Transportation" to R.drawable.ic_cat_transport,
    "Study & Tasks" to R.drawable.ic_cat_study,
    "Bills & Installments" to R.drawable.ic_cat_bills,
    "E-Wallet Top-Up" to R.drawable.ic_cat_topup,
    "Rent & Bills" to R.drawable.ic_cat_home,
    "Leisure & Hobbies" to R.drawable.ic_cat_fun,
    "Shopping & Lifestyle" to R.drawable.ic_cat_shopping,
    "Subscriptions" to R.drawable.ic_cat_subscriptions,
    "Social & Dates" to R.drawable.ic_cat_social,
    "Health" to R.drawable.ic_cat_health,
    // Income
    "Allowance" to R.drawable.ic_cat_allowance,
    "Salary / Freelance" to R.drawable.ic_cat_salary,
    "Side Hustle" to R.drawable.ic_cat_sidehustle,
    "Investments" to R.drawable.ic_cat_invest,
    "Scholarship" to R.drawable.ic_cat_scholarship,
    "Gift / Bonus" to R.drawable.ic_cat_gift,
    // System
    CategoryCatalog.CATEGORY_ADJUSTMENT to R.drawable.ic_cat_adjust,
    CategoryCatalog.CATEGORY_TRANSFER to R.drawable.ic_cat_transfer,
    // Shared across expense and income
    "Other" to R.drawable.ic_cat_other
).mapKeys { it.key.lowercase() }

fun categoryIconRes(category: String, isTransfer: Boolean = false): Int {
    if (isTransfer) return R.drawable.ic_cat_transfer
    val normalized = CategoryCatalog.normalizeCategory(category).trim().lowercase()
    return CATEGORY_ICONS[normalized] ?: R.drawable.ic_cat_other
}

/** true if [category] has its own dedicated icon (not fallback). Used by tests. */
internal fun hasDedicatedCategoryIcon(category: String): Boolean =
    CATEGORY_ICONS.containsKey(category.trim().lowercase())
