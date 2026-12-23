package com.andreas.xenon.core.ui.attachments

import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.andreas.xenon.domain.model.AttachmentFile
import com.andreas.xenon.domain.usecase.transaction.TransactionRules
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Nama folder cache untuk salinan lampiran yang dibuka. Harus cocok dengan `res/xml/attachment_paths.xml`. */
private const val OPEN_CACHE = "attachments"

/** Nama folder cache untuk foto dari kamera. Harus cocok dengan `res/xml/attachment_paths.xml`. */
private const val CAMERA_CACHE = "camera"

/**
 * Membaca beberapa berkas yang dipilih lewat penyedia dokumen atau photo picker. Berkas yang tidak bisa dibaca
 * dilewati; pemanggil menghitung selisihnya. Membaca dilakukan di thread IO.
 */
suspend fun readAttachments(context: Context, uris: List<Uri>): List<AttachmentFile> =
    withContext(Dispatchers.IO) { uris.mapNotNull { readAttachment(context, it) } }

/**
 * Membaca satu berkas. Hanya [TransactionRules.MAX_ATTACHMENT_BYTES] + 1 byte yang dibaca, jadi berkas besar tidak
 * memenuhi memori; kelebihan satu byte itu cukup untuk menolaknya. Null bila berkas tidak bisa dibuka.
 */
private fun readAttachment(context: Context, uri: Uri): AttachmentFile? {
    val resolver = context.contentResolver
    val name = resolver.displayName(uri) ?: "lampiran"
    val mime = resolver.getType(uri) ?: "application/octet-stream"
    val bytes = runCatching {
        resolver.openInputStream(uri)?.use { readUpTo(it, TransactionRules.MAX_ATTACHMENT_BYTES.toInt() + 1) }
    }.getOrNull() ?: return null
    return AttachmentFile(name, mime, bytes)
}

/**
 * Membaca paling banyak [limit] byte dari [stream]. Buffer tumbuh sesuai isi, jadi berkas kecil tidak memesan
 * batas penuh di memori. Dibuat internal supaya bisa diuji tanpa perangkat.
 */
internal fun readUpTo(stream: InputStream, limit: Int): ByteArray {
    val out = ByteArrayOutputStream()
    val chunk = ByteArray(READ_CHUNK_BYTES)
    while (out.size() < limit) {
        val read = stream.read(chunk, 0, minOf(chunk.size, limit - out.size()))
        if (read == -1) break
        out.write(chunk, 0, read)
    }
    return out.toByteArray()
}

private const val READ_CHUNK_BYTES = 64 * 1024

private fun ContentResolver.displayName(uri: Uri): String? =
    query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }

/** URI yang boleh dibagikan ke aplikasi lain (kamera, pembuka berkas) untuk berkas di dalam cache aplikasi. */
fun attachmentUri(context: Context, file: File): Uri =
    FileProvider.getUriForFile(context, "${context.packageName}.attachments", file)

/**
 * Tujuan foto baru dari kamera. Folder dikosongkan dulu: foto sebelumnya sudah dibaca ke memori saat disimpan,
 * jadi aman dihapus.
 */
fun newCameraTarget(context: Context): Uri =
    attachmentUri(context, File(freshCacheDir(context, CAMERA_CACHE), "foto-${System.currentTimeMillis()}.jpg"))

/**
 * Menulis isi lampiran ke cache aplikasi, lalu membukanya dengan aplikasi lain. Folder itu dikosongkan dulu, supaya
 * salinan hasil buka sebelumnya tidak menumpuk. Mengembalikan false bila tidak ada aplikasi yang bisa membukanya.
 */
suspend fun openAttachment(context: Context, file: AttachmentFile): Boolean = withContext(Dispatchers.IO) {
    val parentDir = freshCacheDir(context, OPEN_CACHE)
    val safeName = File(file.fileName).name
        .replace('/', '_')
        .replace('\\', '_')
        .trim()
        .let { if (it.isEmpty() || it == "." || it == "..") "attachment" else it }
    val target = File(parentDir, safeName)
    val parentPrefix = parentDir.canonicalPath.let { if (it.endsWith(File.separator)) it else it + File.separator }
    if (!target.canonicalPath.startsWith(parentPrefix)) return@withContext false
    target.writeBytes(file.bytes)
    val safeMime = safeOpenMimeType(file.mimeType)
    val view = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(attachmentUri(context, target), safeMime)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(Intent.createChooser(view, file.fileName))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}

/** Allowlist MIME untuk Intent ACTION_VIEW; tipe aktif/berisiko (APK, HTML, SVG) diturunkan ke octet-stream. */
internal fun safeOpenMimeType(raw: String): String {
    val clean = raw.substringBefore(';').trim().lowercase()
    return when {
        clean in SAFE_EXACT_MIMES -> clean
        clean.startsWith("image/") && clean != "image/svg+xml" -> clean
        else -> "application/octet-stream"
    }
}

private val SAFE_EXACT_MIMES = setOf(
    "application/pdf",
    "text/plain",
    "text/csv",
    "application/msword",
    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    "application/vnd.ms-excel",
    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
    "application/vnd.ms-powerpoint",
    "application/vnd.openxmlformats-officedocument.presentationml.presentation",
    "application/vnd.oasis.opendocument.text",
    "application/vnd.oasis.opendocument.spreadsheet",
)

/** Folder di cache aplikasi yang sudah dikosongkan dan siap dipakai. */
private fun freshCacheDir(context: Context, name: String): File =
    File(context.cacheDir, name).apply {
        deleteRecursively()
        mkdirs()
    }
