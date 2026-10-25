package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.domain.model.Advice
import com.andreas.smartmoney.domain.model.AdviceSeverity
import com.andreas.smartmoney.domain.model.MonthForecast
import kotlin.math.max

internal object ForecastAdvice {
    internal fun debtRatioAdvice(months: List<MonthForecast>): Advice? {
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
                userMsg(MsgKey.FUTURE_DEBT_RATIO_CRITICAL, FutureForecaster.label(month.month), worstPercent),
            )
            worstPercent > DEBT_RATIO_WARNING -> Advice(
                AdviceSeverity.WARNING,
                userMsg(MsgKey.FUTURE_DEBT_RATIO_WARNING, FutureForecaster.label(month.month), worstPercent),
            )
            else -> null
        }
    }

    /**
     * Dana darurat dibandingkan dengan pengeluaran bulan depan penuh (bukan sisa bulan ini), yaitu prediksi pengeluaran,
     * rencana, dan rutin, ditambah hutang bulan depan (dokumen 09 §2.7).
     */
    internal fun emergencyAdvice(months: List<MonthForecast>, startBalance: Money, typicalOutflow: Long): Advice? {
        val essential = typicalOutflow + (months.getOrNull(1)?.debt?.minor ?: 0L)
        if (essential <= 0L) return null
        if (startBalance.minor >= EMERGENCY_MONTHS * essential) return null
        val covered = max(0L, startBalance.minor / essential)
        return Advice(AdviceSeverity.WARNING, userMsg(MsgKey.FUTURE_EMERGENCY_LOW, covered, EMERGENCY_MONTHS))
    }

    internal fun savingsAdvice(months: List<MonthForecast>): Advice? {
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

    internal fun topCategoryAdvice(history: FutureForecaster.History): Advice? {
        if (history.months.size < FutureForecaster.MIN_CONFIDENT_MONTHS) return null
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

    internal const val DEBT_RATIO_WARNING = 30L

    internal const val DEBT_RATIO_CRITICAL = 40L

    internal const val EMERGENCY_MONTHS = 3L

    internal const val SAVINGS_TARGET_PERCENT = 20L

    internal const val TOP_CATEGORY_PERCENT = 30L
}
