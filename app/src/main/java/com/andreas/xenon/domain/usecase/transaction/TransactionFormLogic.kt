package com.andreas.xenon.domain.usecase.transaction

import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.money.pow10
import com.andreas.xenon.core.money.splitEvenlyMinor
import com.andreas.xenon.domain.model.CategorySplit
import com.andreas.xenon.domain.model.Currency
import com.andreas.xenon.domain.model.ExchangeRate
import com.andreas.xenon.domain.model.RateSource
import com.andreas.xenon.domain.model.TxFx
import com.andreas.xenon.domain.model.TxType
import java.math.BigDecimal
import com.andreas.xenon.domain.usecase.FxRules

/** Aturan perhitungan form transaksi: mode delta saldo, alokasi split kategori, dan konversi valas. */
object TransactionFormLogic {
    private const val MAX_MANUAL_RATE_CHARS = 16

    enum class DeltaIssue { EXPENSE_TOO_HIGH, INCOME_TOO_LOW }

    sealed interface DeltaResult {
        data object Empty : DeltaResult
        data class Valid(val amount: Money) : DeltaResult
        data class Invalid(val issue: DeltaIssue, val currentBalance: Money) : DeltaResult
    }

    enum class SplitIssue { SUM_MISMATCH, AMOUNT_INVALID }

    sealed interface SplitsResult {
        data class Ok(val primaryCategoryId: Long?, val splits: List<CategorySplit>) : SplitsResult
        data class Invalid(val issue: SplitIssue) : SplitsResult
    }

    fun calculateDelta(type: TxType, currentBalance: Money, targetMinor: Long?): DeltaResult {
        if (type == TxType.TRANSFER || targetMinor == null) return DeltaResult.Empty
        return when (type) {
            TxType.EXPENSE -> if (targetMinor >= currentBalance.minor) {
                DeltaResult.Invalid(DeltaIssue.EXPENSE_TOO_HIGH, currentBalance)
            } else {
                DeltaResult.Valid(Money(currentBalance.minor - targetMinor))
            }
            TxType.INCOME -> if (targetMinor <= currentBalance.minor) {
                DeltaResult.Invalid(DeltaIssue.INCOME_TOO_LOW, currentBalance)
            } else {
                DeltaResult.Valid(Money(targetMinor - currentBalance.minor))
            }
            TxType.TRANSFER -> DeltaResult.Empty
        }
    }

    fun suggestedTargetMinor(type: TxType, currentBalance: Money, directAmountMinor: Long): Long =
        when (type) {
            TxType.EXPENSE -> (currentBalance.minor - directAmountMinor).coerceAtLeast(0L)
            TxType.INCOME -> currentBalance.minor + directAmountMinor
            TxType.TRANSFER -> currentBalance.minor
        }

    fun sanitizeManualRateInput(text: String): String =
        text.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(MAX_MANUAL_RATE_CHARS)

    fun parseManualRate(text: String): BigDecimal? =
        text.replace(',', '.').toBigDecimalOrNull()?.takeIf { FxRules.isValidRate(it) }

    fun originalDigitsFromMinor(originalMinor: Long?, currency: Currency): String =
        if (currency == Currency.IDR || originalMinor == null) {
            ""
        } else {
            (originalMinor / pow10(currency.digits)).toString()
        }

    fun previewIdr(wholeUnits: Long?, currency: Currency, rateValue: BigDecimal?): Money? {
        if (currency == Currency.IDR || wholeUnits == null || rateValue == null) return null
        return FxRules.toIdr(wholeUnits * pow10(currency.digits), currency, rateValue)
    }

    fun resolveFx(
        currency: Currency,
        wholeUnits: Long,
        autoRate: ExchangeRate?,
        manualRate: BigDecimal?,
    ): Pair<Money, TxFx>? {
        if (currency == Currency.IDR) return Money(wholeUnits) to TxFx.RUPIAH
        val rateValue = manualRate ?: autoRate?.idrPerUnit ?: return null
        val originalMinor = wholeUnits * pow10(currency.digits)
        val idr = FxRules.toIdr(originalMinor, currency, rateValue)
        val source = if (manualRate != null) RateSource.MANUAL else autoRate?.source ?: RateSource.AUTO
        return idr to TxFx(currency, originalMinor, rateValue, source)
    }

    fun initialCategorySelection(
        splits: List<CategorySplit>,
        primaryCategoryId: Long?,
    ): Pair<List<Long>, Map<Long, String>> = when {
        splits.isNotEmpty() -> {
            splits.map { it.categoryId } to splits.associate { it.categoryId to it.amount.minor.toString() }
        }
        primaryCategoryId != null -> {
            listOf(primaryCategoryId) to mapOf(primaryCategoryId to "")
        }
        else -> emptyList<Long>() to emptyMap()
    }

    fun allocationsForEqualSplit(selectedIds: List<Long>, totalMinor: Long): Map<Long, String> {
        if (selectedIds.isEmpty() || totalMinor <= 0L) return emptyMap()
        val parts = splitEvenlyMinor(totalMinor, selectedIds.size)
        return selectedIds.zip(parts.map { it.toString() }).toMap()
    }

    fun resolveSplits(
        type: TxType,
        totalAmount: Money,
        selectedIds: List<Long>,
        fallbackCategoryId: Long?,
        allocations: Map<Long, Long>,
    ): SplitsResult {
        if (type == TxType.TRANSFER) return SplitsResult.Ok(null, emptyList())
        return when {
            selectedIds.size > 1 -> {
                val sum = selectedIds.sumOf { allocations[it] ?: 0L }
                if (sum != totalAmount.minor) {
                    SplitsResult.Invalid(SplitIssue.SUM_MISMATCH)
                } else {
                    val parsed = selectedIds.map { id ->
                        val minor = allocations[id] ?: 0L
                        if (minor <= 0L) return SplitsResult.Invalid(SplitIssue.AMOUNT_INVALID)
                        CategorySplit(id, Money(minor))
                    }
                    SplitsResult.Ok(selectedIds.first(), parsed)
                }
            }
            selectedIds.size == 1 -> {
                val id = selectedIds.first()
                SplitsResult.Ok(id, listOf(CategorySplit(id, totalAmount)))
            }
            fallbackCategoryId != null -> {
                SplitsResult.Ok(fallbackCategoryId, listOf(CategorySplit(fallbackCategoryId, totalAmount)))
            }
            else -> SplitsResult.Ok(null, emptyList())
        }
    }
}
