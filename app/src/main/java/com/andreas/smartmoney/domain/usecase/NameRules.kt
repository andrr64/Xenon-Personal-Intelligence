package com.andreas.smartmoney.domain.usecase

/** Aturan nama wallet dan kategori (dokumen 02 §2). [name] harus sudah di-trim pemanggil. */
object NameRules {
    const val MAX_LENGTH = 40

    /** Pesan galat untuk pengguna, atau null bila nama sah. */
    fun error(name: String): String? = when {
        name.isEmpty() -> "Nama tidak boleh kosong"
        name.length > MAX_LENGTH -> "Nama maksimal $MAX_LENGTH karakter"
        else -> null
    }
}
