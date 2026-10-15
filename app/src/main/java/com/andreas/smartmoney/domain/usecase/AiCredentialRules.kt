package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMsg
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.domain.model.AiProviderId

/** Aturan data API key (dokumen 05 §3 dan §7). [label] dan [apiKey] harus sudah di-trim pemanggil. */
object AiCredentialRules {
    const val MAX_LABEL_LENGTH = 40
    const val MIN_KEY_LENGTH = 8

    /** Pesan galat pertama untuk pengguna, atau null bila sah. [baseUrl] sudah dinormalkan (null = kosong). */
    fun firstError(provider: AiProviderId, label: String, apiKey: String, baseUrl: String?): UserMsg? = when {
        label.isEmpty() -> userMsg(MsgKey.CRED_LABEL_EMPTY)
        label.length > MAX_LABEL_LENGTH -> userMsg(MsgKey.CRED_LABEL_TOO_LONG, MAX_LABEL_LENGTH)
        apiKey.length < MIN_KEY_LENGTH -> userMsg(MsgKey.CRED_KEY_TOO_SHORT)
        provider == AiProviderId.CUSTOM_OPENAI && baseUrl == null -> userMsg(MsgKey.CRED_BASE_URL_REQUIRED)
        else -> null
    }
}
