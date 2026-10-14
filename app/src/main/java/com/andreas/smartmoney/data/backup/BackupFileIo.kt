package com.andreas.smartmoney.data.backup

import android.content.Context
import android.net.Uri
import com.andreas.smartmoney.domain.repository.BackupFileStore

/**
 * Baca dan tulis berkas cadangan lewat ContentResolver. Satu-satunya tempat aplikasi menyentuh
 * berkas yang dipilih pengguna. Layar hanya meneruskan alamat berkas sebagai String.
 */
class BackupFileIo(private val context: Context) : BackupFileStore {
    override fun read(location: String): ByteArray? =
        runCatching { context.contentResolver.openInputStream(Uri.parse(location))?.use { it.readBytes() } }.getOrNull()

    override fun write(location: String, bytes: ByteArray) {
        context.contentResolver.openOutputStream(Uri.parse(location))?.use { it.write(bytes) }
    }
}
