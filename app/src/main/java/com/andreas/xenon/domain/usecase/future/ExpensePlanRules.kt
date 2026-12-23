package com.andreas.xenon.domain.usecase.future

import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.UserMsg
import com.andreas.xenon.domain.model.ExpensePlan
import com.andreas.xenon.domain.model.ExpensePlanDraft
import java.time.YearMonth

/** Aturan rencana pengeluaran: validasi dan bulan aktif (dokumen 09 §2.3b). Bentuknya sama dengan [IncomePlanRules]. */
object ExpensePlanRules {
    const val MAX_LABEL = PlanRules.MAX_LABEL

    fun validate(draft: ExpensePlanDraft): UserMsg? =
        PlanRules.validate(draft.label, draft.amount, draft.startMonth, draft.endMonth, MsgKey.EXPENSE_LABEL_INVALID)

    /** Rencana berlaku pada [month] bila bulan itu tercakup rentang dan tidak dinonaktifkan. */
    fun isActive(plan: ExpensePlan, month: YearMonth): Boolean =
        PlanRules.isActive(plan.startMonth, plan.endMonth, plan.inactiveMonths, month)

    /** Rencana pengeluaran yang aktif pada [month]. */
    fun activeIn(plans: List<ExpensePlan>, month: YearMonth): List<ExpensePlan> =
        plans.filter { isActive(it, month) }

    /** Rencana yang tercakup [month] tetapi dinonaktifkan di bulan itu. Tetap ditampilkan supaya bisa diaktifkan lagi. */
    fun offIn(plans: List<ExpensePlan>, month: YearMonth): List<ExpensePlan> =
        plans.filter { PlanRules.covers(it.startMonth, it.endMonth, month) && month in it.inactiveMonths }
}
