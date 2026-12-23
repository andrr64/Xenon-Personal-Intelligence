package com.andreas.xenon.domain.usecase.future

import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.UserMsg
import com.andreas.xenon.domain.model.IncomePlan
import com.andreas.xenon.domain.model.IncomePlanDraft
import java.time.YearMonth

/** Aturan rencana pemasukan: validasi, cakupan bulan, dan bulan aktif (dokumen 09 §2.3). */
object IncomePlanRules {
    const val MAX_LABEL = PlanRules.MAX_LABEL

    fun validate(draft: IncomePlanDraft): UserMsg? =
        PlanRules.validate(draft.label, draft.amount, draft.startMonth, draft.endMonth, MsgKey.INCOME_LABEL_INVALID)

    /** Bulan [month] tercakup rentang rencana, terlepas dari bulan nonaktif. Dipakai untuk gerbang Future. */
    fun covers(plan: IncomePlan, month: YearMonth): Boolean =
        PlanRules.covers(plan.startMonth, plan.endMonth, month)

    /** Rencana berlaku pada [month] bila bulan itu tercakup rentang dan tidak dinonaktifkan. */
    fun isActive(plan: IncomePlan, month: YearMonth): Boolean =
        PlanRules.isActive(plan.startMonth, plan.endMonth, plan.inactiveMonths, month)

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
