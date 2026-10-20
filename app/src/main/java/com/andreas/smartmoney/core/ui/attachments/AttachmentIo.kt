package com.andreas.smartmoney.core.ui.attachments

import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.andreas.smartmoney.domain.model.AttachmentFile
import com.andreas.smartmoney.domain.usecase.TransactionRules
import java.io.File

/**
 * Membaca satu berkas yang dipilih lewat penyedia dokumen sistem. Hanya [TransactionRules.MAX_ATTACHMENT_BYTES] + 1
 * byte yang dibaca, jadi berkas besar tidak memenuhi memori; kelebihan satu byte itu cukup untuk menolaknya.
 * Null bila berkas tidak bisa dibuka. Harus dipanggil di luar thread utama.
 */
fun readAttachment(context: Context, uri: Uri): AttachmentFile? {
    val resolver = context.contentResolver
    val name = resolver.displayName(uri) ?: "lampiran"
    val mime = resolver.getType(uri) ?: "application/octet-stream"
    val bytes = runCatching {
        resolver.openInputStream(uri)?.use { it.readNBytes((TransactionRules.MAX_ATTACHMENT_BYTES + 1).toInt()) }
    }.getOrNull() ?: return null
    return AttachmentFile(name, mime, bytes)
}

private fun ContentResolver.displayName(uri: Uri): String? =
    query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }

/**
 * Menulis isi lampiran ke cache aplikasi, lalu membukanya dengan aplikasi lain. Folder itu dikosongkan dulu, supaya
 * salinan hasil buka sebelumnya tidak menumpuk. Mengembalikan false bila tidak ada aplikasi yang bisa membukanya.
 * Harus dipanggil di luar thread utama.
 */
fun openAttachment(context: Context, file: AttachmentFile): Boolean {
    val dir = File(context.cacheDir, "attachments").apply {
        deleteRecursively()
        mkdirs()
    }
    val target = File(dir, file.fileName.replace('/', '_').replace('\\', '_'))
    target.writeBytes(file.bytes)
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.attachments", target)
    val view = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, file.mimeType)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return try {
        context.startActivity(Intent.createChooser(view, file.fileName))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
