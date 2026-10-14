package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.time.Periods
import com.andreas.smartmoney.domain.model.StatRow
import com.andreas.smartmoney.domain.model.TxType
import java.time.ZoneId

data class Summary(
    val income: Money,
    val expense: Money,
    val count: Int,
    val averageDailyExpense: Money,
    val largestExpense: Money,
    val largestExpenseCategory: String?,
) {
    /** Arus kas bersih. Transfer tidak ikut dihitung (dokumen 02 §5). */
    val net: Money get() = income - expense
}

data class MonthlyTotals(val income: List<Money>, val expense: List<Money>)

data class CategorySlice(
    val name: String,
    val iconKey: String?,
    val colorHex: String?,
    val amount: Money,
)

/** Perhitungan statistik murni dari baris ringkas (mudah diuji tanpa database). */
object Stats {
    fun summary(rows: List<StatRow>, days: Int): Summary {
        var income = Money.ZERO
        var expense = Money.ZERO
        var largest = Money.ZERO
        var largestCategory: String? = null
        var count = 0
        for (row in rows) {
            if (row.type == TxType.TRANSFER) continue
            count++
            when (row.type) {
                TxType.INCOME -> income += row.amount
                TxType.EXPENSE -> {
                    expense += row.amount
                    if (row.amount > largest) {
                        largest = row.amount
                        largestCategory = row.categoryName
                    }
                }
                TxType.TRANSFER -> Unit
            }
        }
        val average = Money(expense.minor / maxOf(days, 1))
        return Summary(income, expense, count, average, largest, largestCategory)
    }

    /** 12 bulan dalam satu tahun, indeks 0 = Januari. */
    fun monthly(rows: List<StatRow>, year: Int, zone: ZoneId): MonthlyTotals {
        val income = MutableList(12) { Money.ZERO }
        val expense = MutableList(12) { Money.ZERO }
        for (row in rows) {
            if (row.type == TxType.TRANSFER) continue
            if (Periods.yearOf(row.occurredAt, zone) != year) continue
            val month = Periods.monthIndexOf(row.occurredAt, zone)
            if (row.type == TxType.INCOME) income[month] += row.amount else expense[month] += row.amount
        }
        return MonthlyTotals(income, expense)
    }

    /** Pengeluaran per kategori, terbesar dulu. Sisanya digabung menjadi "Lainnya". */
    fun expenseByCategory(rows: List<StatRow>, top: Int = 6): List<CategorySlice> {
        val totals = LinkedHashMap<String, Triple<String?, String?, Money>>()
        for (row in rows) {
            if (row.type != TxType.EXPENSE) continue
            val name = row.categoryName ?: "Tanpa kategori"
            val current = totals[name]
            totals[name] = Triple(
                row.iconKey ?: current?.first,
                row.colorHex ?: current?.second,
                (current?.third ?: Money.ZERO) + row.amount,
            )
        }
        val sorted = totals.entries
            .sortedByDescending { it.value.third }
            .map { CategorySlice(it.key, it.value.first, it.value.second, it.value.third) }
        if (sorted.size <= top) return sorted
        val head = sorted.take(top)
        val rest = Money.sum(sorted.drop(top).map { it.amount })
        return head + CategorySlice("Lainnya", null, null, rest)
    }
}
