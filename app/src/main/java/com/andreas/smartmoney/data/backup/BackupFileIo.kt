package com.andreas.smartmoney.data.backup

import android.content.Context
import android.net.Uri
import com.andreas.smartmoney.domain.repository.BackupFileStore
import java.io.File

/**
 * Baca dan tulis berkas cadangan lewat ContentResolver. Satu-satunya tempat aplikasi menyentuh
 * berkas yang dipilih pengguna. Layar hanya meneruskan alamat berkas sebagai String.
 *
 * Cadangan yang baru dibuat ditulis dulu ke berkas sementara di cache aplikasi, lalu disalin ke lokasi pilihan
 * pengguna dengan aliran. Dengan begitu berkas utuh tidak perlu ada di memori saat menunggu pengguna memilih lokasi.
 */
class BackupFileIo(private val context: Context) : BackupFileStore {
    override fun read(location: String): ByteArray? =
        runCatching { context.contentResolver.openInputStream(Uri.parse(location))?.use { it.readBytes() } }.getOrNull()

    override fun newPending(): File = File(context.cacheDir, PENDING_NAME).apply { delete() }

    override fun copyTo(source: File, location: String) {
        context.contentResolver.openOutputStream(Uri.parse(location))?.use { out ->
            source.inputStream().use { it.copyTo(out) }
        }
    }

    private companion object {
        /** Berkas sementara cadangan. Dihapus setelah disimpan, dibatalkan, atau saat layar Data ditutup. */
        const val PENDING_NAME = "pending-backup.smbk"
    }
}
