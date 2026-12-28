package com.andreas.xenon.data.backup

import com.andreas.xenon.core.json.DepthLimitingInputStream
import com.andreas.xenon.core.json.JsonDepthLimitExceededException
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.failMsg
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream

/** Ubah antara berkas JSON dan [BackupFile] (dokumen 04 §5.1). Tanpa dependensi Android, jadi bisa diuji langsung. */
object BackupCodec {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun encode(file: BackupFile): ByteArray = ByteArrayOutputStream().also { encodeTo(file, it) }.toByteArray()

    /**
     * Menulis JSON langsung ke [out], tanpa String perantara yang menyalin seluruh isi berkas. Keluarannya sama dengan
     * [encode], jadi format berkas tidak berubah.
     */
    @OptIn(ExperimentalSerializationApi::class)
    fun encodeTo(file: BackupFile, out: OutputStream) {
        json.encodeToStream(BackupFile.serializer(), file, out)
        out.flush()
    }

    /** Menulis payload [BackupData] kanonik secara streaming untuk perhitungan checksum SHA-384 tanpa buffer besar. */
    @OptIn(ExperimentalSerializationApi::class)
    fun encodeDataTo(data: BackupData, out: OutputStream) {
        json.encodeToStream(BackupData.serializer(), data, out)
        out.flush()
    }

    /** Field tak dikenal diabaikan. Field wajib yang hilang atau salah tipe membuat berkas ditolak sebagai rusak. */
    fun decode(plain: ByteArray): BackupFile = decodeFrom(ByteArrayInputStream(plain))

    /**
     * Membaca JSON dari aliran tanpa memuat seluruh teksnya dulu. Galat bentuk JSON menjadi BACKUP_FILE_CORRUPT.
     * Galat I/O dari aliran dibiarkan lewat, dan pemanggil yang memetakannya.
     */
    @OptIn(ExperimentalSerializationApi::class)
    fun decodeFrom(input: InputStream): BackupFile = try {
        json.decodeFromStream(BackupFile.serializer(), DepthLimitingInputStream(input))
    } catch (_: JsonDepthLimitExceededException) {
        failMsg(MsgKey.BACKUP_FILE_CORRUPT)
    } catch (_: SerializationException) {
        failMsg(MsgKey.BACKUP_FILE_CORRUPT)
    }
}
