package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMsg
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.domain.model.PeriodWindow
import com.andreas.smartmoney.domain.model.SpendLimitDraft
import com.andreas.smartmoney.domain.model.SpendLimitLevel
import com.andreas.smartmoney.domain.model.SpendLimitPeriod
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** Aturan batas pengeluaran: periode, validasi isian, dan tingkat pemakaian. */
object SpendLimitRules {
    /** Pemakaian mulai dianggap mendekati batas pada persentase ini. */
    const val NEAR_PERCENT = 80L

    fun validate(draft: SpendLimitDraft): UserMsg? {
        if (draft.categoryId == null) return userMsg(MsgKey.SPEND_LIMIT_CATEGORY_REQUIRED)
        if (draft.amount.minor <= 0L) return userMsg(MsgKey.AMOUNT_NOT_POSITIVE)
        if (draft.amount > Money(Money.MAX_PER_TRANSACTION)) return userMsg(MsgKey.AMOUNT_TOO_LARGE)
        return null
    }

    /** Periode yang memuat [today] untuk [period]. Minggu dimulai hari Senin. */
    fun windowOf(period: SpendLimitPeriod, today: LocalDate): PeriodWindow = when (period) {
        SpendLimitPeriod.DAILY -> PeriodWindow(today, today)
        SpendLimitPeriod.WEEKLY -> {
            val start = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            PeriodWindow(start, start.plusDays(6))
        }
        SpendLimitPeriod.MONTHLY -> PeriodWindow(
            today.withDayOfMonth(1),
            today.with(TemporalAdjusters.lastDayOfMonth()),
        )
    }

    /** OVER bila pemakaian sudah sama atau melebihi batas. NEAR bila sudah [NEAR_PERCENT] persen. */
    fun levelOf(spent: Money, limit: Money): SpendLimitLevel = when {
        spent >= limit -> SpendLimitLevel.OVER
        // Dikali 100 supaya perbandingan persentase tetap bilangan bulat, tanpa Double.
        spent.minor * 100L >= limit.minor * NEAR_PERCENT -> SpendLimitLevel.NEAR
        else -> SpendLimitLevel.OK
    }
}
