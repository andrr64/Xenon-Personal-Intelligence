package com.andreas.xenon.domain.usecase.transaction

import com.andreas.xenon.core.money.Money
import com.andreas.xenon.domain.model.CategorySplit
import com.andreas.xenon.domain.model.Currency
import com.andreas.xenon.domain.model.ExchangeRate
import com.andreas.xenon.domain.model.RateSource
import com.andreas.xenon.domain.model.TxFx
import com.andreas.xenon.domain.model.TxType
import java.math.BigDecimal
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TransactionFormLogicTest {
    @Test
    fun calculateDelta_validatesExpenseAndIncomeDirections() {
        val balance = Money(100_000L)
        assertEquals(
            TransactionFormLogic.DeltaResult.Valid(Money(25_000L)),
            TransactionFormLogic.calculateDelta(TxType.EXPENSE, balance, 75_000L),
        )
        assertEquals(
            TransactionFormLogic.DeltaResult.Invalid(TransactionFormLogic.DeltaIssue.EXPENSE_TOO_HIGH, balance),
            TransactionFormLogic.calculateDelta(TxType.EXPENSE, balance, 100_000L),
        )
        assertEquals(
            TransactionFormLogic.DeltaResult.Valid(Money(50_000L)),
            TransactionFormLogic.calculateDelta(TxType.INCOME, balance, 150_000L),
        )
        assertEquals(
            TransactionFormLogic.DeltaResult.Invalid(TransactionFormLogic.DeltaIssue.INCOME_TOO_LOW, balance),
            TransactionFormLogic.calculateDelta(TxType.INCOME, balance, 100_000L),
        )
        assertEquals(
            TransactionFormLogic.DeltaResult.Empty,
            TransactionFormLogic.calculateDelta(TxType.TRANSFER, balance, 50_000L),
        )
    }

    @Test
    fun allocationsForEqualSplit_givesRemainderToFirstCategory() {
        val allocations = TransactionFormLogic.allocationsForEqualSplit(listOf(10L, 11L, 12L), 100_000L)
        assertEquals(
            mapOf(10L to "33334", 11L to "33333", 12L to "33333"),
            allocations,
        )
    }

    @Test
    fun resolveSplits_enforcesSumAndPositiveAmounts() {
        assertEquals(
            TransactionFormLogic.SplitsResult.Invalid(TransactionFormLogic.SplitIssue.SUM_MISMATCH),
            TransactionFormLogic.resolveSplits(
                TxType.EXPENSE,
                Money(100_000L),
                listOf(1L, 2L),
                null,
                mapOf(1L to 60_000L, 2L to 30_000L),
            ),
        )
        assertEquals(
            TransactionFormLogic.SplitsResult.Invalid(TransactionFormLogic.SplitIssue.AMOUNT_INVALID),
            TransactionFormLogic.resolveSplits(
                TxType.EXPENSE,
                Money(100_000L),
                listOf(1L, 2L),
                null,
                mapOf(1L to 100_000L, 2L to 0L),
            ),
        )
        assertEquals(
            TransactionFormLogic.SplitsResult.Ok(
                primaryCategoryId = 1L,
                splits = listOf(CategorySplit(1L, Money(70_000L)), CategorySplit(2L, Money(30_000L))),
            ),
            TransactionFormLogic.resolveSplits(
                TxType.EXPENSE,
                Money(100_000L),
                listOf(1L, 2L),
                null,
                mapOf(1L to 70_000L, 2L to 30_000L),
            ),
        )
    }

    @Test
    fun resolveFx_prefersManualRateOverAutoRate() {
        val day = LocalDate.of(2026, 10, 15)
        val auto = ExchangeRate(Currency.USD, day, BigDecimal("15000"), day, RateSource.AUTO)
        assertNull(TransactionFormLogic.resolveFx(Currency.USD, 10L, autoRate = null, manualRate = null))
        val (idr, fx) = TransactionFormLogic.resolveFx(
            Currency.USD,
            10L,
            autoRate = auto,
            manualRate = BigDecimal("16000"),
        )!!
        assertEquals(Money(160_000L), idr)
        assertEquals(TxFx(Currency.USD, 1000L, BigDecimal("16000"), RateSource.MANUAL), fx)
    }
}
