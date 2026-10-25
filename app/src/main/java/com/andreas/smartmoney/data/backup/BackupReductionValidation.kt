package com.andreas.smartmoney.data.backup

import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.domain.model.ForecastItemKind
import java.time.YearMonth

/**
 * Pengurangan proyeksi Masa depan dalam berkas: jenis dikenal, bulan valid, nominal positif, dan tidak ganda untuk
 * item dan bulan yang sama. Dipisah dari [BackupValidator] supaya file itu tidak makin panjang.
 */
internal fun validateMonthReductions(rows: List<MonthReductionDto>) {
    if (rows.size > MAX_ROWS) throw UserMessageException(userMsg(MsgKey.BACKUP_FILE_INVALID))
    val valid = rows.all { r ->
        ForecastItemKind.entries.any { it.name == r.kind } && monthOrNull(r.month) != null && r.amount > 0L
    }
    val unique = rows.mapTo(HashSet()) { Triple(it.kind, it.itemId, it.month) }.size == rows.size
    if (!valid || !unique) throw UserMessageException(userMsg(MsgKey.BACKUP_FILE_INVALID))
}

private fun monthOrNull(key: Int): YearMonth? = runCatching { YearMonth.of(key / 100, key % 100) }.getOrNull()
