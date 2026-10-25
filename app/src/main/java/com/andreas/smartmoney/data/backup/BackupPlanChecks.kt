package com.andreas.smartmoney.data.backup

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.domain.usecase.ExpensePlanRules
import com.andreas.smartmoney.domain.usecase.IncomePlanRules

internal object BackupPlanChecks {
    /** Rencana pemasukan (dokumen 09 §2.3): label, jumlah, rentang, dan bulan nonaktif sama dengan aturan saat disimpan. */
    internal fun validateIncomePlans(plans: List<IncomePlanDto>) {
        BackupChecks.requireUnique(plans.map { it.id })
        plans.forEach { p ->
            if (!planOk(p.label, IncomePlanRules.MAX_LABEL, p.amount, p.startMonth, p.endMonth, p.inactiveMonths)) {
                throw UserMessageException(userMsg(MsgKey.BACKUP_INCOME_INVALID))
            }
        }
    }

    /** Rencana pengeluaran (dokumen 09 §2.3b): aturannya sama dengan rencana pemasukan. */
    internal fun validateExpensePlans(plans: List<ExpensePlanDto>) {
        BackupChecks.requireUnique(plans.map { it.id })
        plans.forEach { p ->
            if (!planOk(p.label, ExpensePlanRules.MAX_LABEL, p.amount, p.startMonth, p.endMonth, p.inactiveMonths)) {
                throw UserMessageException(userMsg(MsgKey.BACKUP_EXPENSE_INVALID))
            }
        }
    }

    /** Bentuk bersama rencana: label, jumlah, rentang, dan bulan nonaktif yang unik serta berada di dalam rentang. */
    internal fun planOk(
        label: String,
        maxLabel: Int,
        amount: Long,
        startKey: Int,
        endKey: Int,
        inactiveKeys: List<Int>,
    ): Boolean {
        val start = BackupChecks.monthOrNull(startKey) ?: return false
        val end = BackupChecks.monthOrNull(endKey) ?: return false
        if (!BackupChecks.textOk(label, maxLabel) || amount !in 1L..Money.MAX_PER_TRANSACTION || start.isAfter(end)) return false
        val inactive = inactiveKeys.map { BackupChecks.monthOrNull(it) ?: return false }
        return inactive.toSet().size == inactive.size && inactive.all { !it.isBefore(start) && !it.isAfter(end) }
    }
}
