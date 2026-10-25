package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.domain.model.Debt
import com.andreas.smartmoney.domain.model.DebtUrgency
import com.andreas.smartmoney.domain.model.ExpensePlan
import com.andreas.smartmoney.domain.model.ExpenseSample
import com.andreas.smartmoney.domain.model.ForecastInput
import com.andreas.smartmoney.domain.model.IncomePlan
import com.andreas.smartmoney.domain.model.RecurringRule
import com.andreas.smartmoney.domain.model.TxType
import java.time.LocalDate
import java.time.YearMonth

// Hari ini 15 Okt 2026: bulan ini Oktober, proyeksi dimulai dari Oktober.
internal val today = LocalDate.of(2026, 10, 15)

internal val october = YearMonth.of(2026, 10)

internal val november = YearMonth.of(2026, 11)

internal val december = YearMonth.of(2026, 12)

internal val january = YearMonth.of(2026, 1)

internal val september = YearMonth.of(2026, 9)

/** Sembilan bulan riwayat: Januari sampai September 2026. */
internal val history = (0 until 9).map { january.plusMonths(it.toLong()) }

internal fun plan(amount: Long, start: YearMonth, end: YearMonth, inactive: Set<YearMonth> = emptySet()) =

internal fun expensePlan(amount: Long, start: YearMonth, end: YearMonth, inactive: Set<YearMonth> = emptySet()) =

internal fun constantExpense(amount: Long, category: String? = "Makan") =

internal fun debt(id: Long, due: LocalDate, amount: Long) = Debt(
    id = id,
    planId = null,
    installmentNo = null,
    title = "h$id",
    description = "",
    creditor = "Kreditur",
    urgency = DebtUrgency.SEKUNDER,
    amount = Money(amount),
    dueDate = due,
    paidAt = null,
)

internal fun input(
    startBalance: Long = 0L,
    plans: List<IncomePlan> = emptyList(),
    expenses: List<ExpenseSample> = emptyList(),
    first: YearMonth? = january,
    debts: List<Debt> = emptyList(),
    incomeReceivedThisMonth: Long = 0L,
    recurringExpenses: List<RecurringRule> = emptyList(),
    expensePlans: List<ExpensePlan> = emptyList(),
) = ForecastInput(
    today = today,
    startBalance = Money(startBalance),
    incomePlans = plans,
    expenses = expenses,
    firstTransactionMonth = first,
    unpaidDebts = debts,
    incomeReceivedThisMonth = Money(incomeReceivedThisMonth),
    recurringExpenses = recurringExpenses,
    expensePlans = expensePlans,
)

internal fun rutin(amount: Long, start: YearMonth, end: YearMonth) = RecurringRule(
    id = 7L,
    type = TxType.EXPENSE,
    title = "Listrik",
    amount = Money(amount),
    walletId = 1L,
    categoryId = 2L,
    startMonth = start,
    endMonth = end,
)
