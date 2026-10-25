package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.core.time.DateFormat
import com.andreas.smartmoney.domain.model.Advice
import com.andreas.smartmoney.domain.model.AdviceSeverity
import com.andreas.smartmoney.domain.model.Debt
import com.andreas.smartmoney.domain.model.ExpensePlan
import com.andreas.smartmoney.domain.model.ExpenseSample
import com.andreas.smartmoney.domain.model.ForecastInput
import com.andreas.smartmoney.domain.model.ForecastItemKind
import com.andreas.smartmoney.domain.model.FixedOutItem
import com.andreas.smartmoney.domain.model.FutureResult
import com.andreas.smartmoney.domain.model.FutureStatus
import com.andreas.smartmoney.domain.model.IncomePlan
import com.andreas.smartmoney.domain.model.MonthForecast
import com.andreas.smartmoney.domain.model.PredictedCategory
import com.andreas.smartmoney.domain.model.RecurringRule
import com.andreas.smartmoney.domain.model.TxType
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.max

/**
 * Proyeksi saldo bulanan (dokumen 09 §2). Semua fungsi di sini murni: masukan dari repository,
 * keluaran hanya data. Uang tetap Long; Double hanya dipakai di dalam statistik dan dibulatkan lagi.
 */
object FutureForecaster {
    const val HISTORY_MONTHS = 12
    const val MIN_CONFIDENT_MONTHS = 3

    private const val DEBT_RATIO_WARNING = 30L
    private const val DEBT_RATIO_CRITICAL = 40L
    private const val EMERGENCY_MONTHS = 3L
    private const val SAVINGS_TARGET_PERCENT = 20L
    private const val TOP_CATEGORY_PERCENT = 30L

    fun forecast(input: ForecastInput): FutureResult {
        val current = YearMonth.from(input.today)
        val horizonEnd = input.incomePlans.maxOfOrNull { it.endMonth }
            ?: return blocked(FutureStatus.NEEDS_PLAN, input, current, firstUncovered = current, horizonEnd = null)
        if (horizonEnd.isBefore(current)) {
            return blocked(FutureStatus.EXPIRED, input, current, firstUncovered = null, horizonEnd = horizonEnd)
        }
        IncomePlanRules.firstUncovered(input.incomePlans, current, horizonEnd)?.let { gap ->
            return blocked(FutureStatus.NEEDS_PLAN, input, current, firstUncovered = gap, horizonEnd = horizonEnd)
        }

        val history = buildHistory(input, current)
        val categories = categoryForecasts(input, history, current)
        val expectedTotal = categories.sumOf { it.estimate.expected }
        val highTotal = categories.sumOf { it.estimate.high }
        val dueByMonth = dueDebtsByMonth(input.unpaidDebts, current, horizonEnd)

        var balance = input.startBalance
        var balanceHigh = input.startBalance
        // Proyeksi dimulai dari bulan ini. Saldo sekarang sudah memuat pemasukan dan pengeluaran yang tercatat
        // bulan ini, jadi bulan ini hanya memproyeksikan sisanya (tidak boleh dihitung dua kali).
        // Setiap bulan: saldo = saldo bulan lalu + pemasukan - (prediksi + rencana + rutin) - hutang.
        val months = (0..monthsBetween(current, horizonEnd)).map { k ->
            val month = current.plusMonths(k.toLong())
            val isCurrent = k == 0
            val received = if (isCurrent) input.incomeReceivedThisMonth.minor else 0L
            val incomePlans = input.incomePlans.filter { IncomePlanRules.isActive(it, month) }
            val incomeTotal = Money.sum(incomePlans.map { incomeOf(input, it, month) })
            val income = Money(max(0L, incomeTotal.minor - received))
            // Bulan ini: prediksi dikurangi yang sudah dibayar. Bulan lain: prediksi penuh.
            val baselineItems = categories.map { c ->
                if (isCurrent) {
                    PredictedCategory(
                        categoryId = c.categoryId,
                        name = c.name,
                        amount = Money(max(0L, c.estimate.expected - c.spent)),
                        spent = Money(c.spent),
                        confident = c.estimate.confident,
                    )
                } else {
                    PredictedCategory(c.categoryId, c.name, Money(c.estimate.expected), confident = c.estimate.confident)
                }
            }.sortedByDescending { it.amount.minor }
            val baseline = Money.sum(baselineItems.map { it.amount })
            val high = if (isCurrent) {
                Money.sum(categories.map { Money(max(0L, it.estimate.high - it.spent)) })
            } else {
                Money(highTotal)
            }
            val allDue = dueByMonth[month].orEmpty()
            val dueDebts = allDue.filter { (it.id to month) !in input.offDebtMonths }
            val offDebts = allDue - dueDebts.toSet()
            val debt = Money.sum(dueDebts.map { debtOf(input, it, month) })
            val fixedItems = (
                fixedItemsIn(input.recurringExpenses, month, current) +
                    unpaidRecurringIn(input, month, current)
                ).sortedBy { it.title }
            val fixed = Money.sum(fixedItems.map { it.amount })
            val plannedItems = ExpensePlanRules.activeIn(input.expensePlans, month)
            val planned = Money.sum(plannedItems.map { expensePlanOf(input, it, month) })
            balance = balance + income - baseline - planned - debt - fixed
            balanceHigh = balanceHigh + income - high - planned - debt - fixed
            MonthForecast(
                month = month,
                income = income,
                baseline = baseline,
                baselineHigh = high,
                debt = debt,
                balance = balance,
                balanceHigh = balanceHigh,
                debts = dueDebts,
                offDebts = offDebts,
                offPlannedItems = ExpensePlanRules.offIn(input.expensePlans, month),
                incomePlans = incomePlans,
                reductions = input.reductions.filterKeys { it.month == month },
                fixedOut = fixed,
                fixedItems = fixedItems,
                planned = planned,
                plannedItems = plannedItems,
                baselineItems = baselineItems,
            )
        }

        val advice = buildList {
            months.firstOrNull { it.balanceHigh.minor < 0L }?.let {
                add(Advice(AdviceSeverity.CRITICAL, userMsg(MsgKey.FUTURE_NEGATIVE_BALANCE, label(it.month))))
            }
            debtRatioAdvice(months)?.let { add(it) }
            val nextMonth = current.plusMonths(1)
            val typicalOutflow = expectedTotal +
                fixedFullIn(input.recurringExpenses, nextMonth).minor +
                ExpensePlanRules.activeIn(input.expensePlans, nextMonth).sumOf { expensePlanOf(input, it, nextMonth).minor }
            emergencyAdvice(months, input.startBalance, typicalOutflow)?.let { add(it) }
            savingsAdvice(months)?.let { add(it) }
            topCategoryAdvice(history)?.let { add(it) }
            if (input.unpaidDebts.any { DebtRules.isOverdue(it, input.today) }) {
                val count = input.unpaidDebts.count { DebtRules.isOverdue(it, input.today) }
                add(Advice(AdviceSeverity.CRITICAL, userMsg(MsgKey.FUTURE_DEBT_OVERDUE, count)))
            }
            if (input.unpaidDebts.isNotEmpty()) {
                add(Advice(AdviceSeverity.INFO, userMsg(MsgKey.FUTURE_DEBT_ORDER)))
            }
            when {
                history.months.isEmpty() -> add(Advice(AdviceSeverity.WARNING, userMsg(MsgKey.FUTURE_NO_HISTORY)))
                history.months.size < MIN_CONFIDENT_MONTHS ->
                    add(Advice(AdviceSeverity.INFO, userMsg(MsgKey.FUTURE_DATA_LIMITED, history.months.size)))
            }
        }.sortedByDescending { it.severity.ordinal }

        return FutureResult(
            status = FutureStatus.READY,
            currentMonth = current,
            startBalance = input.startBalance,
            firstUncovered = null,
            horizonEnd = horizonEnd,
            months = months,
            historyMonths = history.months.size,
            advice = advice,
            lastMonthSpend = Money(input.expenses.filter { it.month == current.minusMonths(1) }.sumOf { it.amount.minor }),
        )
    }

    /** Pengurangan item [kind] berid [itemId] pada [month], atau null bila tidak ada. */
    private fun reductionOf(input: ForecastInput, kind: ForecastItemKind, itemId: Long, month: YearMonth): Money? =
        input.reductions[MonthReductionRules.key(kind, itemId, month)]

    /** Nominal hutang di [month] setelah pengurangan. Sisa hutang (remaining) yang dipakai, bukan total. */
    private fun debtOf(input: ForecastInput, debt: Debt, month: YearMonth): Money =
        MonthReductionRules.effective(debt.remaining, reductionOf(input, ForecastItemKind.DEBT, debt.id, month))

    /** Nominal rencana pengeluaran di [month] setelah pengurangan. */
    private fun expensePlanOf(input: ForecastInput, plan: ExpensePlan, month: YearMonth): Money =
        MonthReductionRules.effective(plan.amount, reductionOf(input, ForecastItemKind.EXPENSE_PLAN, plan.id, month))

    /** Nominal pemasukan di [month] setelah pengurangan. Pemasukan berulang tidak punya pengurangan. */
    private fun incomeOf(input: ForecastInput, plan: IncomePlan, month: YearMonth): Money =
        if (plan.recurring) {
            plan.amount
        } else {
            MonthReductionRules.effective(plan.amount, reductionOf(input, ForecastItemKind.INCOME_PLAN, plan.id, month))
        }

    private fun blocked(
        status: FutureStatus,
        input: ForecastInput,
        current: YearMonth,
        firstUncovered: YearMonth?,
        horizonEnd: YearMonth?,
    ) = FutureResult(
        status = status,
        currentMonth = current,
        startBalance = input.startBalance,
        firstUncovered = firstUncovered,
        horizonEnd = horizonEnd,
        months = emptyList(),
        historyMonths = 0,
        advice = emptyList(),
    )

    /** Pengeluaran hutang per bulan. Yang jatuh tempo bulan ini atau sudah lewat masuk bulan ini (bulan pertama). */
    internal fun dueDebtsByMonth(
        unpaid: List<Debt>,
        current: YearMonth,
        horizonEnd: YearMonth,
    ): Map<YearMonth, List<Debt>> {
        return unpaid
            .filter { !it.isPaid }
            .groupBy { debt ->
                val due = YearMonth.from(debt.dueDate)
                if (due.isAfter(current)) due else current
            }
            .filterKeys { !it.isAfter(horizonEnd) }
            .mapValues { (_, items) -> items.sortedWith(compareBy({ it.dueDate }, { it.id })) }
    }

    /**
     * Pengeluaran rutin pada bulan yang akan datang. Bulan ini tidak dihitung di sini: setiap tagihannya sudah
     * dibayar (sudah ada di saldo sekarang) atau belum (dihitung di [unpaidRecurringIn]).
     */
    internal fun fixedItemsIn(rules: List<RecurringRule>, month: YearMonth, current: YearMonth): List<FixedOutItem> =
        if (month == current) {
            emptyList()
        } else {
            rules.filter { RecurringRules.covers(it, month) }.map { FixedOutItem(it.title, it.amount) }
        }

    /**
     * Tagihan berulang pengeluaran bulan ini yang belum dibayar. Belum ada di saldo sekarang, jadi dihitung di bulan
     * ini. Hanya untuk bulan [current].
     */
    internal fun unpaidRecurringIn(input: ForecastInput, month: YearMonth, current: YearMonth): List<FixedOutItem> =
        if (month != current) {
            emptyList()
        } else {
            input.unpaidRecurring
                .filter { it.rule.type == TxType.EXPENSE && it.period == current }
                .map { FixedOutItem(it.rule.title, it.rule.amount) }
        }

    /** Seluruh pengeluaran rutin yang rentangnya mencakup [month], termasuk yang sudah tercatat. */
    internal fun fixedFullIn(rules: List<RecurringRule>, month: YearMonth): Money =
        Money.sum(rules.filter { RecurringRules.covers(it, month) }.map { it.amount })

    internal fun debtsByMonth(unpaid: List<Debt>, current: YearMonth, horizonEnd: YearMonth): Map<YearMonth, Long> =
        dueDebtsByMonth(unpaid, current, horizonEnd).mapValues { (_, items) -> items.sumOf { it.remaining.minor } }

    private fun monthsBetween(from: YearMonth, to: YearMonth): Int =
        (to.year - from.year) * 12 + (to.monthValue - from.monthValue)

    private fun label(month: YearMonth): String = "${DateFormat.monthName(month.monthValue - 1)} ${month.year}"

    private fun debtRatioAdvice(months: List<MonthForecast>): Advice? {
        var worstMonth: MonthForecast? = null
        var worstPercent = -1L
        for (m in months) {
            if (m.income.minor <= 0L) continue
            val percent = m.debt.minor * 100L / m.income.minor
            if (percent > worstPercent) {
                worstPercent = percent
                worstMonth = m
            }
        }
        val month = worstMonth ?: return null
        return when {
            worstPercent > DEBT_RATIO_CRITICAL -> Advice(
                AdviceSeverity.CRITICAL,
                userMsg(MsgKey.FUTURE_DEBT_RATIO_CRITICAL, label(month.month), worstPercent),
            )
            worstPercent > DEBT_RATIO_WARNING -> Advice(
                AdviceSeverity.WARNING,
                userMsg(MsgKey.FUTURE_DEBT_RATIO_WARNING, label(month.month), worstPercent),
            )
            else -> null
        }
    }

    /**
     * Dana darurat dibandingkan dengan pengeluaran bulan depan penuh (bukan sisa bulan ini), yaitu prediksi pengeluaran,
     * rencana, dan rutin, ditambah hutang bulan depan (dokumen 09 §2.7).
     */
    private fun emergencyAdvice(months: List<MonthForecast>, startBalance: Money, typicalOutflow: Long): Advice? {
        val essential = typicalOutflow + (months.getOrNull(1)?.debt?.minor ?: 0L)
        if (essential <= 0L) return null
        if (startBalance.minor >= EMERGENCY_MONTHS * essential) return null
        val covered = max(0L, startBalance.minor / essential)
        return Advice(AdviceSeverity.WARNING, userMsg(MsgKey.FUTURE_EMERGENCY_LOW, covered, EMERGENCY_MONTHS))
    }

    private fun savingsAdvice(months: List<MonthForecast>): Advice? {
        val income = months.sumOf { it.income.minor }
        if (income <= 0L) return null
        val net = months.sumOf { it.net.minor }
        if (net < 0L) return Advice(AdviceSeverity.CRITICAL, userMsg(MsgKey.FUTURE_SAVINGS_NEGATIVE))
        val percent = net * 100L / income
        return if (percent < SAVINGS_TARGET_PERCENT) {
            Advice(AdviceSeverity.WARNING, userMsg(MsgKey.FUTURE_SAVINGS_LOW, percent, SAVINGS_TARGET_PERCENT))
        } else {
            null
        }
    }

    private fun topCategoryAdvice(history: History): Advice? {
        if (history.months.size < MIN_CONFIDENT_MONTHS) return null
        val total = history.samples.sumOf { it.amount.minor }
        if (total <= 0L) return null
        val byName = history.samples
            .filter { it.categoryName != null }
            .groupBy { it.categoryName!! }
            .mapValues { (_, items) -> items.sumOf { it.amount.minor } }
        val (name, top) = byName.maxByOrNull { it.value } ?: return null
        val percent = top * 100L / total
        return if (percent > TOP_CATEGORY_PERCENT) {
            Advice(AdviceSeverity.INFO, userMsg(MsgKey.FUTURE_TOP_CATEGORY, name, percent))
        } else {
            null
        }
    }

    /**
     * Prediksi per kategori. Riwayat tiap kategori diurutkan per bulan dan bulan tanpa pengeluaran dihitung nol,
     * supaya rata-rata tidak terlalu tinggi. Pengeluaran bulan ini (yang sudah terjadi) dipisah sebagai [CategoryForecast.spent].
     */
    private fun categoryForecasts(input: ForecastInput, history: History, current: YearMonth): List<CategoryForecast> {
        val byCategory = input.expenses.groupBy { it.categoryId }
        return byCategory.map { (categoryId, samples) ->
            val series = history.months.map { month ->
                samples.filter { it.month == month }.sumOf { it.amount.minor }
            }
            CategoryForecast(
                categoryId = categoryId,
                name = samples.firstNotNullOfOrNull { it.categoryName },
                estimate = ExpensePredictor.next(series),
                spent = samples.filter { it.month == current }.sumOf { it.amount.minor },
            )
        }
    }

    /** Riwayat bulan penuh sebelum bulan ini: maksimal [HISTORY_MONTHS] bulan, dimulai dari transaksi pertama. */
    private fun buildHistory(input: ForecastInput, current: YearMonth): History {
        val first = input.firstTransactionMonth ?: return History.EMPTY
        val start = maxOf(first, current.minusMonths(HISTORY_MONTHS.toLong()))
        if (!start.isBefore(current)) return History.EMPTY
        val months = generateSequence(start) { it.plusMonths(1) }.takeWhile { it.isBefore(current) }.toList()
        val samples = input.expenses.filter { !it.month.isBefore(start) && it.month.isBefore(current) }
        return History(months, samples)
    }

    private class History(val months: List<YearMonth>, val samples: List<ExpenseSample>) {
        companion object {
            val EMPTY = History(emptyList(), emptyList())
        }
    }

    private class CategoryForecast(
        val categoryId: Long?,
        val name: String?,
        val estimate: ExpensePredictor.Estimate,
        val spent: Long,
    )
}
