package com.andreas.smartmoney.data.repository

import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.domain.usecase.NameRules

/**
 * Repository hanya menerjemahkan antara Room dan domain. Aturan bisnis (validasi, saldo, kategori)
 * ada di domain/usecase; di sini hanya dipanggil dan galatnya dilempar sebagai pesan pengguna.
 */
/** Tipe untuk lampiran yang tidak memberi tipe. Berkas tetap bisa disimpan dan dibuka sebagai data biner. */
internal const val DEFAULT_MIME = "application/octet-stream"

internal fun validName(raw: String): String {
    val name = raw.trim()
    NameRules.error(name)?.let { throw UserMessageException(it) }
    return name
}
