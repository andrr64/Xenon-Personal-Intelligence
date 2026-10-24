package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMsg
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.domain.model.ExpensePlan
import com.andreas.smartmoney.domain.model.ExpensePlanDraft
import java.time.YearMonth

/** Aturan rencana pengeluaran: validasi dan bulan aktif (dokumen 09 §2.3b). Bentuknya sama dengan [IncomePlanRules]. */
object ExpensePlanRules {
    const val MAX_LABEL = 40

    fun validate(draft: ExpensePlanDraft): UserMsg? {
        val label = draft.label.trim()
        if (label.isEmpty() || label.length > MAX_LABEL) return userMsg(MsgKey.EXPENSE_LABEL_INVALID, MAX_LABEL)
        if (draft.amount.minor <= 0L) return userMsg(MsgKey.AMOUNT_NOT_POSITIVE)
        if (draft.amount > Money(Money.MAX_PER_TRANSACTION)) return userMsg(MsgKey.AMOUNT_TOO_LARGE)
        if (draft.startMonth.isAfter(draft.endMonth)) return userMsg(MsgKey.INCOME_RANGE_INVALID)
        return null
    }

    /** Rencana berlaku pada [month] bila bulan itu tercakup rentang dan tidak dinonaktifkan. */
    fun isActive(plan: ExpensePlan, month: YearMonth): Boolean =
        !month.isBefore(plan.startMonth) && !month.isAfter(plan.endMonth) && month !in plan.inactiveMonths

    /** Rencana pengeluaran yang aktif pada [month]. */
    fun activeIn(plans: List<ExpensePlan>, month: YearMonth): List<ExpensePlan> =
        plans.filter { isActive(it, month) }

    /** Rencana yang tercakup [month] tetapi dinonaktifkan di bulan itu. Tetap ditampilkan supaya bisa diaktifkan lagi. */
    fun offIn(plans: List<ExpensePlan>, month: YearMonth): List<ExpensePlan> =
        plans.filter { !month.isBefore(it.startMonth) && !month.isAfter(it.endMonth) && month in it.inactiveMonths }
}
