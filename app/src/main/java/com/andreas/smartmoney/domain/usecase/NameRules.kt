package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMsg
import com.andreas.smartmoney.core.result.userMsg

/** Aturan nama wallet dan kategori (dokumen 02 §2). [name] harus sudah di-trim pemanggil. */
object NameRules {
    const val MAX_LENGTH = 40

    /** Pesan galat untuk pengguna, atau null bila nama sah. */
    fun error(name: String): UserMsg? = when {
        name.isEmpty() -> userMsg(MsgKey.NAME_EMPTY)
        name.length > MAX_LENGTH -> userMsg(MsgKey.NAME_TOO_LONG, MAX_LENGTH)
        else -> null
    }
}
