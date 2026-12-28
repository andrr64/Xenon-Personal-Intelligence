package com.andreas.xenon.data.backup

import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.requireMsg
import com.andreas.xenon.core.time.toYearMonthOrNull
import com.andreas.xenon.core.validation.allUnique
import com.andreas.xenon.core.validation.enumValueOrNull
import com.andreas.xenon.domain.model.ForecastItemKind

/**
 * Pengurangan proyeksi Masa depan dalam berkas: jenis dikenal, referensi item ada di berkas, bulan valid,
 * nominal positif, dan tidak ganda untuk item dan bulan yang sama.
 */
internal fun validateMonthReductions(
    rows: List<MonthReductionDto>,
    debtIds: Set<Long>,
    incomePlanIds: Set<Long>,
    expensePlanIds: Set<Long>,
) {
    requireMsg(rows.size <= MAX_ROWS, MsgKey.BACKUP_FILE_INVALID)
    val valid = rows.all { r ->
        val kind = enumValueOrNull<ForecastItemKind>(r.kind) ?: return@all false
        val targetExists = when (kind) {
            ForecastItemKind.DEBT -> r.itemId in debtIds
            ForecastItemKind.INCOME_PLAN -> r.itemId in incomePlanIds
            ForecastItemKind.EXPENSE_PLAN -> r.itemId in expensePlanIds
        }
        targetExists && r.month.toYearMonthOrNull() != null && r.amount > 0L
    }
    requireMsg(valid && rows.map { Triple(it.kind, it.itemId, it.month) }.allUnique(), MsgKey.BACKUP_FILE_INVALID)
}
