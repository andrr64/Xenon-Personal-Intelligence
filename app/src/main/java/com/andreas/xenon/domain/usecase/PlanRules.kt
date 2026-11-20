package com.andreas.xenon.domain.usecase

import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.UserMsg
import com.andreas.xenon.core.result.userMsg
import java.time.YearMonth

/** Aturan bersama untuk rencana pemasukan dan pengeluaran (validasi rentang, label, serta status aktif bulan). */
internal object PlanRules {
    const val MAX_LABEL = 40

    fun validate(
        label: String,
        amount: Money,
        startMonth: YearMonth,
        endMonth: YearMonth,
        invalidLabelKey: MsgKey,
    ): UserMsg? {
        val trimmed = label.trim()
        if (trimmed.isEmpty() || trimmed.length > MAX_LABEL) return userMsg(invalidLabelKey, MAX_LABEL)
        amount.validatePositive()?.let { return it }
        if (startMonth.isAfter(endMonth)) return userMsg(MsgKey.INCOME_RANGE_INVALID)
        return null
    }

    fun covers(startMonth: YearMonth, endMonth: YearMonth, month: YearMonth): Boolean =
        !month.isBefore(startMonth) && !month.isAfter(endMonth)

    fun isActive(startMonth: YearMonth, endMonth: YearMonth, inactiveMonths: Set<YearMonth>, month: YearMonth): Boolean =
        covers(startMonth, endMonth, month) && month !in inactiveMonths
}
