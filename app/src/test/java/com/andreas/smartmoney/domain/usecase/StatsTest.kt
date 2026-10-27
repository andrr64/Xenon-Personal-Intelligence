package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.domain.model.StatRow
import com.andreas.smartmoney.domain.model.TransactionItem
import com.andreas.smartmoney.domain.model.TxType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class StatsTest {
    private val zone = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 10, 14)

    private fun at(date: LocalDate): Long = date.atStartOfDay(zone).toInstant().toEpochMilli()

    private fun row(type: TxType, amount: Long, date: LocalDate) = StatRow(
        type = type,
        amount = Money(amount),
        occurredAt = at(date),
        categoryId = null,
        categoryName = null,
        iconKey = null,
        colorHex = null,
    )

    @Test
    fun periods_monthly_defaults_to_current_month_in_current_year() {
        val rows = listOf(
            row(TxType.INCOME, 100, LocalDate.of(2026, 1, 5)),
            row(TxType.EXPENSE, 50, LocalDate.of(2026, 10, 2)),
        )
        val series = Stats.periods(rows, 2026, quarterly = false, zone = zone, today = today)
        assertEquals(12, series.income.size)
        assertEquals(Money(100), series.income[0])
        assertEquals(Money(50), series.expense[9])
        assertEquals(9, series.defaultIndex)
    }

    @Test
    fun periods_quarterly_sums_three_months_and_defaults_to_current_quarter() {
        val rows = listOf(
            row(TxType.INCOME, 10, LocalDate.of(2026, 1, 1)),
            row(TxType.INCOME, 20, LocalDate.of(2026, 2, 1)),
            row(TxType.INCOME, 30, LocalDate.of(2026, 3, 1)),
        )
        val series = Stats.periods(rows, 2026, quarterly = true, zone = zone, today = today)
        assertEquals(4, series.income.size)
        assertEquals(Money(60), series.income[0])
        // 14 Oktober berada di kuartal 4 (indeks 3)
        assertEquals(3, series.defaultIndex)
    }

    @Test
    fun periods_past_year_defaults_to_last_period() {
        val monthly = Stats.periods(emptyList(), 2025, quarterly = false, zone = zone, today = today)
        val quarterly = Stats.periods(emptyList(), 2025, quarterly = true, zone = zone, today = today)
        assertEquals(11, monthly.defaultIndex)
        assertEquals(3, quarterly.defaultIndex)
    }

    @Test
    fun periods_ignore_transfers() {
        val rows = listOf(row(TxType.TRANSFER, 999, LocalDate.of(2026, 5, 1)))
        val series = Stats.periods(rows, 2026, quarterly = false, zone = zone, today = today)
        assertEquals(Money.ZERO, series.income[4])
        assertEquals(Money.ZERO, series.expense[4])
    }

    @Test
    fun elapsedDays_in_current_year_counts_to_today() {
        assertEquals(287, Stats.elapsedDays(2026, today))
    }

    @Test
    fun elapsedDays_in_past_year_is_full_length() {
        assertEquals(365, Stats.elapsedDays(2025, today))
        assertEquals(366, Stats.elapsedDays(2024, today))
    }

    @Test
    fun totals_skip_transfers() {
        val rows = listOf(
            row(TxType.INCOME, 100, LocalDate.of(2026, 1, 1)),
            row(TxType.EXPENSE, 30, LocalDate.of(2026, 1, 2)),
            row(TxType.TRANSFER, 999, LocalDate.of(2026, 1, 3)),
        )
        val totals = Stats.totals(rows)
        assertEquals(Money(100), totals.income)
        assertEquals(Money(30), totals.expense)
    }

    @Test
    fun walletTotals_count_only_the_given_wallet() {
        val items = listOf(
            item(1L, TxType.INCOME, 100),
            item(1L, TxType.EXPENSE, 40),
            item(2L, TxType.EXPENSE, 500),
            item(1L, TxType.TRANSFER, 70),
        )
        val totals = Stats.walletTotals(items, walletId = 1L)
        assertEquals(Money(100), totals.income)
        assertEquals(Money(40), totals.expense)
    }

    @Test
    fun recentMonths_returns_twelve_months_ending_this_month_oldest_first() {
        val months = Stats.recentMonths(emptyList(), today, zone)
        assertEquals(12, months.size)
        assertEquals(java.time.YearMonth.of(2025, 11), months.first().month)
        assertEquals(java.time.YearMonth.of(2026, 10), months.last().month)
        assertEquals(Money.ZERO, months.last().income)
    }

    @Test
    fun recentMonths_sums_income_and_expense_per_month_and_skips_transfers_and_old_rows() {
        val rows = listOf(
            row(TxType.INCOME, 100, LocalDate.of(2026, 10, 1)),
            row(TxType.INCOME, 50, LocalDate.of(2026, 10, 9)),
            row(TxType.EXPENSE, 30, LocalDate.of(2026, 9, 2)),
            row(TxType.TRANSFER, 999, LocalDate.of(2026, 9, 3)),
            row(TxType.EXPENSE, 500, LocalDate.of(2025, 10, 31)),
        )
        val months = Stats.recentMonths(rows, today, zone)
        val october = months.last()
        val september = months[months.size - 2]
        assertEquals(Money(150), october.income)
        assertEquals(Money.ZERO, october.expense)
        assertEquals(Money(30), september.expense)
        assertEquals(Money.ZERO, september.income)
        assertEquals(Money.ZERO, months.first().expense)
    }

    private fun item(walletId: Long, type: TxType, amount: Long) = TransactionItem(
        id = 0L,
        type = type,
        amount = Money(amount),
        occurredAt = at(today),
        note = "",
        walletId = walletId,
        walletName = "w$walletId",
        toWalletId = null,
        toWalletName = null,
        categoryId = null,
        categoryName = null,
        iconKey = null,
        colorHex = null,
    )
}
