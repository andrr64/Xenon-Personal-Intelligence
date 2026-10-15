package com.andreas.smartmoney.di

import com.andreas.smartmoney.R

/**
 * Resource nama untuk kategori bawaan, dicari dari systemKey (lihat CategorySeeds).
 * Kategori Lainnya (expense_other dan income_other) memakai kunci umum common_other.
 */
fun categorySeedNameRes(systemKey: String): Int = when (systemKey) {
    "expense_food" -> R.string.seed_category_expense_food
    "expense_transport" -> R.string.seed_category_expense_transport
    "expense_shopping" -> R.string.seed_category_expense_shopping
    "expense_bills" -> R.string.seed_category_expense_bills
    "expense_entertainment" -> R.string.seed_category_expense_entertainment
    "expense_health" -> R.string.seed_category_expense_health
    "expense_education" -> R.string.seed_category_expense_education
    "income_salary" -> R.string.seed_category_income_salary
    "income_bonus" -> R.string.seed_category_income_bonus
    "income_gift" -> R.string.seed_category_income_gift
    else -> R.string.common_other
}
