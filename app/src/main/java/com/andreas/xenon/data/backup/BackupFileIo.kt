package com.andreas.xenon.data.backup

import android.content.Context
import androidx.core.net.toUri
import com.andreas.xenon.domain.repository.BackupFileStore
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream

/**
 * Baca dan tulis berkas cadangan lewat ContentResolver. Satu-satunya tempat aplikasi menyentuh
 * berkas yang dipilih pengguna. Layar hanya meneruskan alamat berkas sebagai String.
 *
 * Cadangan yang baru dibuat ditulis dulu ke berkas sementara di cache aplikasi, lalu disalin ke lokasi pilihan
 * pengguna dengan aliran. Dengan begitu berkas utuh tidak perlu ada di memori saat menunggu pengguna memilih lokasi.
 */
class BackupFileIo(private val context: Context) : BackupFileStore {
    override fun read(location: String): ByteArray? = runCatching {
        context.contentResolver.openInputStream(location.toUri())?.use { input ->
            readBounded(input, MAX_FILE_BYTES + 1)
        }?.takeIf { it.size <= MAX_FILE_BYTES }
    }.getOrNull()

    private fun readBounded(stream: InputStream, limit: Int): ByteArray {
        val buffer = ByteArray(64 * 1024)
        val out = ByteArrayOutputStream()
        var total = 0
        while (true) {
            val count = stream.read(buffer)
            if (count == -1) break
            total += count
            if (total > limit) return ByteArray(limit + 1)
            out.write(buffer, 0, count)
        }
        return out.toByteArray()
    }

    override fun newPending(): File = File(context.cacheDir, PENDING_NAME).apply { delete() }

    override fun copyTo(source: File, location: String) {
        context.contentResolver.openOutputStream(location.toUri())?.use { out ->
            source.inputStream().use { it.copyTo(out) }
        }
    }

    private companion object {
        /** Batas ukuran berkas cadangan maksimum yang diizinkan untuk dibaca ke memori (64 MiB). */
        const val MAX_FILE_BYTES = 64 * 1024 * 1024

        /** Berkas sementara cadangan. Dihapus setelah disimpan, dibatalkan, atau saat layar Data ditutup. */
        const val PENDING_NAME = "pending-backup.smbk"
    }
}
