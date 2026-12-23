package com.andreas.xenon.data.backup

import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.requireMsg
import com.andreas.xenon.core.time.toYearMonthOrNull
import com.andreas.xenon.core.validation.allUnique
import com.andreas.xenon.core.validation.enumValueOrNull
import com.andreas.xenon.domain.model.ForecastItemKind

/**
 * Pengurangan proyeksi Masa depan dalam berkas: jenis dikenal, bulan valid, nominal positif, dan tidak ganda untuk
 * item dan bulan yang sama. Dipisah dari [BackupValidator] supaya file itu tidak makin panjang.
 */
internal fun validateMonthReductions(rows: List<MonthReductionDto>) {
    requireMsg(rows.size <= MAX_ROWS, MsgKey.BACKUP_FILE_INVALID)
    val valid = rows.all { r ->
        enumValueOrNull<ForecastItemKind>(r.kind) != null && r.month.toYearMonthOrNull() != null && r.amount > 0L
    }
    requireMsg(valid && rows.map { Triple(it.kind, it.itemId, it.month) }.allUnique(), MsgKey.BACKUP_FILE_INVALID)
}
