package com.andreas.smartmoney.data.backup

import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.result.userMsg
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Ubah antara berkas JSON dan [BackupFile] (dokumen 04 §5.1). Tanpa dependensi Android, jadi bisa diuji langsung. */
object BackupCodec {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun encode(file: BackupFile): ByteArray =
        json.encodeToString(BackupFile.serializer(), file).toByteArray(Charsets.UTF_8)

    /** Field tak dikenal diabaikan. Field wajib yang hilang atau salah tipe membuat berkas ditolak sebagai rusak. */
    fun decode(plain: ByteArray): BackupFile = try {
        json.decodeFromString(BackupFile.serializer(), String(plain, Charsets.UTF_8))
    } catch (e: SerializationException) {
        throw UserMessageException(userMsg(MsgKey.BACKUP_FILE_CORRUPT))
    }
}
