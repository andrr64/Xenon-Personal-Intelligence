package com.andreas.smartmoney.data.backup

import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.result.userMsg
import java.time.LocalDate
import java.time.YearMonth

internal object BackupChecks {
    internal fun requireUnique(ids: List<Long>) {
        if (ids.size != ids.toSet().size) throw UserMessageException(userMsg(MsgKey.BACKUP_ID_DUPLICATE))
    }

    internal fun textOk(text: String, max: Int, allowEmpty: Boolean = false): Boolean {
        val trimmed = text.trim()
        return (allowEmpty || trimmed.isNotEmpty()) && trimmed.length <= max
    }

    internal fun monthOrNull(key: Int): YearMonth? = runCatching { YearMonth.of(key / 100, key % 100) }.getOrNull()

    internal fun dateOrNull(epochDay: Long): LocalDate? = runCatching { LocalDate.ofEpochDay(epochDay) }.getOrNull()
}
