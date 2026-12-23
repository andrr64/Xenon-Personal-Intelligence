package com.andreas.xenon.domain.usecase.transaction

import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.time.Periods
import com.andreas.xenon.domain.model.StatRow
import com.andreas.xenon.domain.model.TransactionItem
import com.andreas.xenon.domain.model.TxType
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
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

/** Pemasukan dan pengeluaran saja. Transfer tidak ikut (dokumen 02 §5). */
data class FlowTotals(val income: Money, val expense: Money)

/** Pemasukan dan pengeluaran satu bulan. Bulan tanpa transaksi berisi nol. */
data class MonthFlow(val month: YearMonth, val income: Money, val expense: Money)

/**
 * Deret periode untuk beranda: 12 bulan atau 4 kuartal.
 * [defaultIndex] adalah periode yang disorot bila pengguna belum memilih.
 */
data class PeriodSeries(val income: List<Money>, val expense: List<Money>, val defaultIndex: Int)

/**
 * Satu irisan pengeluaran per kategori. [name] null berarti tanpa kategori. Irisan gabungan
 * (sisa kategori kecil) juga punya [name] null, dan dibedakan dengan [isOther] = true.
 */
data class CategorySlice(
    val name: String?,
    val iconKey: String?,
    val colorHex: String?,
    val amount: Money,
    val isOther: Boolean = false,
)

/** Perhitungan statistik murni dari baris ringkas (mudah diuji tanpa database). */
object Stats {
    fun summary(rows: List<StatRow>, days: Int): Summary {
        var largest = Money.ZERO
        var largestCategory: String? = null
        var count = 0
        val flow = accumulateFlow(
            items = rows,
            typeOf = { it.type },
            amountOf = { it.amount },
            include = { row -> (row.type != TxType.TRANSFER).also { if (it) count++ } },
            onExpense = { row ->
                if (row.amount > largest) {
                    largest = row.amount
                    largestCategory = row.categoryName
                }
            },
        )
        val average = Money(flow.expense.minor / maxOf(days, 1))
        return Summary(flow.income, flow.expense, count, average, largest, largestCategory)
    }

    /** Jumlah hari berjalan dalam [year] sampai [today]. Tahun lampau memakai seluruh hari. */
    fun elapsedDays(year: Int, today: LocalDate): Int =
        if (year == today.year) today.dayOfYear else LocalDate.of(year, 1, 1).lengthOfYear()

    /** Total pemasukan dan pengeluaran dari baris statistik. */
    fun totals(rows: List<StatRow>): FlowTotals =
        accumulateFlow(rows, typeOf = { it.type }, amountOf = { it.amount })

    /** Total pemasukan dan pengeluaran satu wallet, dari daftar transaksi yang menyentuh wallet itu. */
    fun walletTotals(items: List<TransactionItem>, walletId: Long): FlowTotals =
        accumulateFlow(items, typeOf = { it.type }, amountOf = { it.amount }, include = { it.walletId == walletId })

    private inline fun <T> accumulateFlow(
        items: List<T>,
        typeOf: (T) -> TxType,
        amountOf: (T) -> Money,
        include: (T) -> Boolean = { true },
        onExpense: (T) -> Unit = {},
    ): FlowTotals {
        var income = Money.ZERO
        var expense = Money.ZERO
        for (item in items) {
            if (!include(item)) continue
            when (typeOf(item)) {
                TxType.INCOME -> income += amountOf(item)
                TxType.EXPENSE -> {
                    expense += amountOf(item)
                    onExpense(item)
                }
                TxType.TRANSFER -> Unit
            }
        }
        return FlowTotals(income, expense)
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

    /**
     * Pemasukan dan pengeluaran untuk [count] bulan terakhir, berakhir di bulan [today], urut dari yang paling lama.
     * Transfer tidak ikut. Transaksi di luar rentang diabaikan.
     */
    fun recentMonths(rows: List<StatRow>, today: LocalDate, zone: ZoneId, count: Int = 12): List<MonthFlow> {
        val last = YearMonth.from(today)
        val months = (count - 1 downTo 0).map { last.minusMonths(it.toLong()) }
        val income = HashMap<YearMonth, Money>()
        val expense = HashMap<YearMonth, Money>()
        for (row in rows) {
            if (row.type == TxType.TRANSFER) continue
            val month = YearMonth.from(Instant.ofEpochMilli(row.occurredAt).atZone(zone))
            if (month !in months) continue
            val target = if (row.type == TxType.INCOME) income else expense
            target[month] = (target[month] ?: Money.ZERO) + row.amount
        }
        return months.map { MonthFlow(it, income[it] ?: Money.ZERO, expense[it] ?: Money.ZERO) }
    }

    /**
     * Deret periode untuk beranda. Kuartal dihitung dari jumlah tiga bulan berurutan,
     * sehingga konsisten dengan tampilan bulan. Tanpa pilihan pengguna, periode bawaan
     * adalah periode berjalan (tahun ini) atau periode terakhir (tahun lampau).
     */
    fun periods(rows: List<StatRow>, year: Int, quarterly: Boolean, zone: ZoneId, today: LocalDate): PeriodSeries {
        val monthly = monthly(rows, year, zone)
        val income = if (quarterly) monthly.income.chunked(3).map { Money.sum(it) } else monthly.income
        val expense = if (quarterly) monthly.expense.chunked(3).map { Money.sum(it) } else monthly.expense
        val defaultIndex = when {
            year != today.year -> income.lastIndex
            quarterly -> (today.monthValue - 1) / 3
            else -> today.monthValue - 1
        }
        return PeriodSeries(income, expense, defaultIndex)
    }

    /** Pengeluaran per kategori, terbesar dulu. Sisanya digabung menjadi "Lainnya". */
    fun expenseByCategory(rows: List<StatRow>, top: Int = 6): List<CategorySlice> {
        val totals = LinkedHashMap<String?, Triple<String?, String?, Money>>()
        for (row in rows) {
            if (row.type != TxType.EXPENSE) continue
            val name = row.categoryName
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
        return head + CategorySlice(name = null, iconKey = null, colorHex = null, amount = rest, isOther = true)
    }
}
