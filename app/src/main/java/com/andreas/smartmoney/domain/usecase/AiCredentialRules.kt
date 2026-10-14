package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.domain.model.AiProviderId

/** Aturan data API key (dokumen 05 §3 dan §7). [label] dan [apiKey] harus sudah di-trim pemanggil. */
object AiCredentialRules {
    const val MAX_LABEL_LENGTH = 40
    const val MIN_KEY_LENGTH = 8

    /** Pesan galat pertama untuk pengguna, atau null bila sah. [baseUrl] sudah dinormalkan (null = kosong). */
    fun firstError(provider: AiProviderId, label: String, apiKey: String, baseUrl: String?): String? = when {
        label.isEmpty() -> "Label tidak boleh kosong"
        label.length > MAX_LABEL_LENGTH -> "Label maksimal $MAX_LABEL_LENGTH karakter"
        apiKey.length < MIN_KEY_LENGTH -> "API key terlalu pendek"
        provider == AiProviderId.CUSTOM_OPENAI && baseUrl == null -> "Base URL wajib diisi untuk penyedia kustom"
        else -> null
    }
}
