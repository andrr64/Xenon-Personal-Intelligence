package com.andreas.xenon.data.repository

import com.andreas.xenon.core.result.throwIfPresent
import com.andreas.xenon.domain.usecase.NameRules

/**
 * Repository hanya menerjemahkan antara Room dan domain. Aturan bisnis (validasi, saldo, kategori)
 * ada di domain/usecase; di sini hanya dipanggil dan galatnya dilempar sebagai pesan pengguna.
 */
/** Tipe untuk lampiran yang tidak memberi tipe. Berkas tetap bisa disimpan dan dibuka sebagai data biner. */
internal const val DEFAULT_MIME = "application/octet-stream"

/** Batas parameter SQLite per query `IN (...)` agar tetap aman di bawah batas bind variable perangkat lama. */
internal const val SQLITE_BATCH_SIZE = 500

internal suspend inline fun <T> Collection<T>.forEachBatched(crossinline action: suspend (List<T>) -> Unit) {
    chunked(SQLITE_BATCH_SIZE).forEach { action(it) }
}

internal suspend inline fun <T, R> Collection<T>.flatMapBatched(
    crossinline action: suspend (List<T>) -> List<R>,
): List<R> = chunked(SQLITE_BATCH_SIZE).flatMap { action(it) }

internal fun validName(raw: String): String {
    val name = raw.trim()
    NameRules.error(name).throwIfPresent()
    return name
}
