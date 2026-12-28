package com.andreas.xenon.domain.usecase

import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.UserMsg
import com.andreas.xenon.core.result.userMsg
import com.andreas.xenon.domain.model.PeriodWindow
import com.andreas.xenon.domain.model.SpendLimitDraft
import com.andreas.xenon.domain.model.SpendLimitLevel
import com.andreas.xenon.domain.model.SpendLimitPeriod
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** Aturan batas pengeluaran: periode, validasi isian, dan tingkat pemakaian. */
object SpendLimitRules {
    /** Pemakaian mulai dianggap mendekati batas pada persentase ini. */
    const val NEAR_PERCENT = 80L
    const val MIN_ANCHOR_DAY = 1
    const val MAX_ANCHOR_DAY = 31

    fun validate(draft: SpendLimitDraft): UserMsg? {
        if (draft.categoryId == null) return userMsg(MsgKey.SPEND_LIMIT_CATEGORY_REQUIRED)
        draft.amount.validatePositive()?.let { return it }
        when (draft.period) {
            SpendLimitPeriod.CUSTOM_WEEKLY -> {
                if (draft.anchorDate == null) return userMsg(MsgKey.SPEND_LIMIT_DATE_REQUIRED)
            }
            SpendLimitPeriod.CUSTOM_DATE -> {
                if (draft.anchorDate == null) {
                    val day = draft.anchorDay
                    if (day == null || day !in MIN_ANCHOR_DAY..MAX_ANCHOR_DAY) {
                        return userMsg(MsgKey.SPEND_LIMIT_DAY_INVALID)
                    }
                }
            }
            SpendLimitPeriod.DAILY, SpendLimitPeriod.WEEKLY, SpendLimitPeriod.MONTHLY -> Unit
        }
        return null
    }

    /**
     * Periode yang memuat [today] untuk [period], atau periode pertama jika [anchorDate] berada di masa depan.
     * Minggu dimulai hari Senin.
     * Untuk [SpendLimitPeriod.CUSTOM_WEEKLY], siklus berulang setiap 7 hari tepat sejak [anchorDate].
     * Untuk [SpendLimitPeriod.CUSTOM_DATE], siklus dimulai setiap tanggal [anchorDate.dayOfMonth] atau [anchorDay] (1–31);
     * pada bulan yang lebih pendek (mis. Februari 28/29 atau April 30), tanggal reset dijepit
     * ke hari terakhir bulan tersebut agar tidak ada tanggal yang hilang atau bertumpuk.
     */
    fun windowOf(
        period: SpendLimitPeriod,
        today: LocalDate,
        anchorDay: Int? = null,
        anchorDate: LocalDate? = null,
    ): PeriodWindow = when (period) {
        SpendLimitPeriod.DAILY -> PeriodWindow(today, today)
        SpendLimitPeriod.WEEKLY -> {
            val start = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            PeriodWindow(start, start.plusDays(6))
        }
        SpendLimitPeriod.MONTHLY -> PeriodWindow(
            today.withDayOfMonth(1),
            today.with(TemporalAdjusters.lastDayOfMonth()),
        )
        SpendLimitPeriod.CUSTOM_WEEKLY -> {
            val startAnchor = anchorDate ?: today
            if (today.isBefore(startAnchor)) {
                PeriodWindow(startAnchor, startAnchor.plusDays(6))
            } else {
                val days = ChronoUnit.DAYS.between(startAnchor, today)
                val cycleStart = startAnchor.plusDays((days / 7L) * 7L)
                PeriodWindow(cycleStart, cycleStart.plusDays(6))
            }
        }
        SpendLimitPeriod.CUSTOM_DATE -> {
            val day = (anchorDate?.dayOfMonth ?: anchorDay ?: MIN_ANCHOR_DAY).coerceIn(MIN_ANCHOR_DAY, MAX_ANCHOR_DAY)
            if (anchorDate != null && today.isBefore(anchorDate)) {
                val startMonth = YearMonth.from(anchorDate)
                val nextStart = anchorDate(startMonth.plusMonths(1), day)
                PeriodWindow(anchorDate, nextStart.minusDays(1))
            } else {
                val currentMonth = YearMonth.from(today)
                val thisAnchor = anchorDate(currentMonth, day)
                val (start, nextStart) = if (!today.isBefore(thisAnchor)) {
                    thisAnchor to anchorDate(currentMonth.plusMonths(1), day)
                } else {
                    anchorDate(currentMonth.minusMonths(1), day) to thisAnchor
                }
                PeriodWindow(start, nextStart.minusDays(1))
            }
        }
    }

    /** True bila periode dimulai setelah [today] (batas belum aktif). */
    fun isUpcoming(window: PeriodWindow, today: LocalDate): Boolean = today.isBefore(window.start)

    private fun anchorDate(month: YearMonth, anchorDay: Int): LocalDate =
        month.atDay(anchorDay.coerceIn(MIN_ANCHOR_DAY, month.lengthOfMonth()))

    /** OVER bila pemakaian sudah sama atau melebihi batas. NEAR bila sudah [NEAR_PERCENT] persen. */
    fun levelOf(spent: Money, limit: Money): SpendLimitLevel = when {
        spent >= limit -> SpendLimitLevel.OVER
        // Dikali 100 supaya perbandingan persentase tetap bilangan bulat, tanpa Double.
        spent.minor * 100L >= limit.minor * NEAR_PERCENT -> SpendLimitLevel.NEAR
        else -> SpendLimitLevel.OK
    }
}
