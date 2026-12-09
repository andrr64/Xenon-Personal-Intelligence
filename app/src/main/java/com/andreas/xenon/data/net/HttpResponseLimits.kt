package com.andreas.xenon.data.net

import okhttp3.ResponseBody
import okio.Buffer
import java.io.IOException
import java.nio.charset.StandardCharsets

/**
 * Membaca badan respons HTTP sebagai UTF-8 dengan batas ukuran ketat untuk mencegah OOM DoS dari respons besar.
 * Melempar [IOException] segera setelah ukuran melewati [maxBytes].
 */
internal fun ResponseBody.readUtf8Limited(maxBytes: Long): String {
    val source = source()
    val buffer = Buffer()
    var total = 0L
    while (true) {
        val toRead = minOf(8192L, maxBytes - total + 1L)
        val read = source.read(buffer, toRead)
        if (read == -1L) break
        total += read
        if (total > maxBytes) {
            throw IOException("Respons HTTP melebihi batas $maxBytes byte")
        }
    }
    val charset = contentType()?.charset(StandardCharsets.UTF_8) ?: StandardCharsets.UTF_8
    return buffer.readString(charset)
}
