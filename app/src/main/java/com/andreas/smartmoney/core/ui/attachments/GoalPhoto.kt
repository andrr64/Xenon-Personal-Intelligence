package com.andreas.smartmoney.core.ui.attachments

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Sisi terpanjang foto impian setelah diperkecil. Foto disimpan kecil supaya tidak membebani database. */
private const val GOAL_PHOTO_MAX_SIDE = 1280
private const val GOAL_PHOTO_QUALITY = 85

/**
 * Membaca foto impian dari [uri], lalu mengubahnya menjadi JPEG yang diperkecil. ImageDecoder menerapkan rotasi EXIF,
 * jadi foto dari kamera tidak terbalik. Null bila berkas tidak bisa dibaca sebagai gambar.
 */
suspend fun readGoalPhoto(context: Context, uri: Uri): ByteArray? = withContext(Dispatchers.IO) {
    val source = readAttachments(context, listOf(uri)).firstOrNull()?.bytes ?: return@withContext null
    runCatching { compressGoalPhoto(source) }.getOrNull()
}

private fun compressGoalPhoto(source: ByteArray): ByteArray {
    val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(source))) { decoder, info, _ ->
        // Bitmap perangkat keras tidak bisa dikompres ke JPEG, jadi paksa alokasi di memori biasa.
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val longest = maxOf(info.size.width, info.size.height)
        if (longest > GOAL_PHOTO_MAX_SIDE) {
            val scale = GOAL_PHOTO_MAX_SIDE.toFloat() / longest
            decoder.setTargetSize((info.size.width * scale).roundToInt(), (info.size.height * scale).roundToInt())
        }
    }
    return ByteArrayOutputStream().use { out ->
        bitmap.compress(Bitmap.CompressFormat.JPEG, GOAL_PHOTO_QUALITY, out)
        bitmap.recycle()
        out.toByteArray()
    }
}

/** Mengubah JPEG tersimpan menjadi gambar untuk Compose. Null bila isinya rusak. Panggil dari thread latar. */
fun ByteArray.decodeGoalPhoto(): ImageBitmap? = BitmapFactory.decodeByteArray(this, 0, size)?.asImageBitmap()

/**
 * Foto impian siap tampil. Dekode dilakukan di thread latar supaya scroll dan animasi tidak tersendat. Null selama
 * dekode berjalan, atau bila [photo] kosong atau rusak.
 */
@Composable
fun rememberGoalPhoto(photo: ByteArray?): ImageBitmap? {
    val image by produceState<ImageBitmap?>(initialValue = null, photo) {
        value = photo?.let { withContext(Dispatchers.Default) { it.decodeGoalPhoto() } }
    }
    return image
}
