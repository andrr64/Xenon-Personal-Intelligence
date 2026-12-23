package com.andreas.xenon.domain.usecase.future

import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.userMsg
import com.andreas.xenon.core.time.DateFormat
import com.andreas.xenon.domain.model.Advice
import com.andreas.xenon.domain.model.AdviceSeverity
import com.andreas.xenon.domain.model.Debt
import com.andreas.xenon.domain.model.ExpensePlan
import com.andreas.xenon.domain.model.ForecastInput
import com.andreas.xenon.domain.model.ForecastItemKind
import com.andreas.xenon.domain.model.FixedOutItem
import com.andreas.xenon.domain.model.FutureResult
import com.andreas.xenon.domain.model.FutureStatus
import com.andreas.xenon.domain.model.IncomePlan
import com.andreas.xenon.domain.model.MonthForecast
import com.andreas.xenon.domain.model.RecurringRule
import com.andreas.xenon.domain.model.TxType
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.max
import com.andreas.xenon.domain.usecase.RecurringRules
import com.andreas.xenon.domain.usecase.debt.DebtRules

/**
 * Proyeksi saldo bulanan (dokumen 09 §2). Semua fungsi di sini murni: masukan dari repository,
 * keluaran hanya data. Uang tetap Long. Tidak ada prediksi pengeluaran dari riwayat: yang dihitung hanya pemasukan,
 * rencana pengeluaran, pengeluaran rutin, dan hutang.
 */
object FutureForecaster {
    private const val DEBT_RATIO_WARNING = 30L
    private const val DEBT_RATIO_CRITICAL = 40L
    private const val EMERGENCY_MONTHS = 3L
    private const val SAVINGS_TARGET_PERCENT = 20L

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

        val dueByMonth = dueDebtsByMonth(input.unpaidDebts, current, horizonEnd)

        var balance = input.startBalance
        // Proyeksi dimulai dari bulan ini. Saldo sekarang sudah memuat pemasukan dan pengeluaran yang tercatat
        // bulan ini, jadi bulan ini hanya memproyeksikan sisanya (tidak boleh dihitung dua kali).
        // Setiap bulan: saldo = saldo bulan lalu + pemasukan - (rencana + rutin) - hutang.
        val months = (0..monthsBetween(current, horizonEnd)).map { k ->
            val month = current.plusMonths(k.toLong())
            val isCurrent = k == 0
            val received = if (isCurrent) input.incomeReceivedThisMonth.minor else 0L
            val incomePlans = input.incomePlans.filter { IncomePlanRules.isActive(it, month) }
            val incomeTotal = Money.sum(incomePlans.map { incomeOf(input, it, month) })
            val income = Money(max(0L, incomeTotal.minor - received))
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
            balance = balance + income - planned - debt - fixed
            MonthForecast(
                month = month,
                income = income,
                debt = debt,
                balance = balance,
                debts = dueDebts,
                offDebts = offDebts,
                offPlannedItems = ExpensePlanRules.offIn(input.expensePlans, month),
                incomePlans = incomePlans,
                reductions = input.reductions.filterKeys { it.month == month },
                fixedOut = fixed,
                fixedItems = fixedItems,
                planned = planned,
                plannedItems = plannedItems,
            )
        }

        val advice = buildList {
            months.firstOrNull { it.balance.minor < 0L }?.let {
                add(Advice(AdviceSeverity.CRITICAL, userMsg(MsgKey.FUTURE_NEGATIVE_BALANCE, label(it.month))))
            }
            debtRatioAdvice(months)?.let { add(it) }
            val nextMonth = current.plusMonths(1)
            val typicalOutflow = fixedFullIn(input.recurringExpenses, nextMonth).minor +
                ExpensePlanRules.activeIn(input.expensePlans, nextMonth).sumOf { expensePlanOf(input, it, nextMonth).minor }
            emergencyAdvice(months, input.startBalance, typicalOutflow)?.let { add(it) }
            savingsAdvice(months)?.let { add(it) }
            if (input.unpaidDebts.any { DebtRules.isOverdue(it, input.today) }) {
                val count = input.unpaidDebts.count { DebtRules.isOverdue(it, input.today) }
                add(Advice(AdviceSeverity.CRITICAL, userMsg(MsgKey.FUTURE_DEBT_OVERDUE, count)))
            }
            if (input.unpaidDebts.isNotEmpty()) {
                add(Advice(AdviceSeverity.INFO, userMsg(MsgKey.FUTURE_DEBT_ORDER)))
            }
        }.sortedByDescending { it.severity.ordinal }

        return FutureResult(
            status = FutureStatus.READY,
            currentMonth = current,
            startBalance = input.startBalance,
            firstUncovered = null,
            horizonEnd = horizonEnd,
            months = months,
            advice = advice,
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
     * Dana darurat dibandingkan dengan pengeluaran bulan depan penuh (bukan sisa bulan ini), yaitu rencana dan rutin,
     * ditambah hutang bulan depan (dokumen 09 §2.7).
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
}
