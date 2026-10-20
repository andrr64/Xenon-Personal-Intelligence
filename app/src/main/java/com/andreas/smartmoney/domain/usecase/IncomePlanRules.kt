package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMsg
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.domain.model.IncomePlan
import com.andreas.smartmoney.domain.model.IncomePlanDraft
import java.time.YearMonth

/** Aturan rencana pemasukan: validasi, cakupan bulan, dan bulan aktif (dokumen 09 §2.3). */
object IncomePlanRules {
    const val MAX_LABEL = 40

    fun validate(draft: IncomePlanDraft): UserMsg? {
        val label = draft.label.trim()
        if (label.isEmpty() || label.length > MAX_LABEL) return userMsg(MsgKey.INCOME_LABEL_INVALID, MAX_LABEL)
        if (draft.amount.minor <= 0L) return userMsg(MsgKey.AMOUNT_NOT_POSITIVE)
        if (draft.amount > Money(Money.MAX_PER_TRANSACTION)) return userMsg(MsgKey.AMOUNT_TOO_LARGE)
        if (draft.startMonth.isAfter(draft.endMonth)) return userMsg(MsgKey.INCOME_RANGE_INVALID)
        return null
    }

    /** Bulan [month] tercakup rentang rencana, terlepas dari bulan nonaktif. Dipakai untuk gerbang Future. */
    fun covers(plan: IncomePlan, month: YearMonth): Boolean =
        !month.isBefore(plan.startMonth) && !month.isAfter(plan.endMonth)

    /** Rencana berlaku pada [month] bila bulan itu tercakup rentang dan tidak dinonaktifkan. */
    fun isActive(plan: IncomePlan, month: YearMonth): Boolean = covers(plan, month) && month !in plan.inactiveMonths

    /** Jumlah pemasukan pada [month]: semua rencana yang aktif pada bulan itu dijumlahkan. */
    fun incomeIn(plans: List<IncomePlan>, month: YearMonth): Money =
        Money.sum(plans.filter { isActive(it, month) }.map { it.amount })

    /** Bulan pertama dalam [from]..[to] (keduanya termasuk) yang tidak tercakup rencana, atau null. */
    fun firstUncovered(plans: List<IncomePlan>, from: YearMonth, to: YearMonth): YearMonth? {
        var month = from
        while (!month.isAfter(to)) {
            if (plans.none { covers(it, month) }) return month
            month = month.plusMonths(1)
        }
        return null
    }
}
