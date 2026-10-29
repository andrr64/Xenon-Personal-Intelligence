package com.andreas.xenon.data.backup

import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.UserMessageException
import com.andreas.xenon.core.result.userMsg
import com.andreas.xenon.domain.model.BackupSecretKind
import com.lambdapioneer.argon2kt.Argon2Kt
import com.lambdapioneer.argon2kt.Argon2Mode
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.security.SecureRandom
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.CipherOutputStream
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Kode Pemulihan: 160 bit acak, Base32, 8 kelompok × 4 karakter (dokumen 04 §3). */
object RecoveryCode {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
    private val random = SecureRandom()

    fun generate(): String = group(base32(ByteArray(20).also { random.nextBytes(it) }))

    /** Menerima huruf kecil, spasi, dan tanda hubung. Null bila bentuknya salah. */
    fun normalize(input: String): String? {
        val clean = input.uppercase().filter { it.isLetterOrDigit() }
        if (clean.length != 32 || clean.any { it !in ALPHABET }) return null
        return group(clean)
    }

    private fun group(text: String): String = text.chunked(4).joinToString("-")

    private fun base32(bytes: ByteArray): String {
        val out = StringBuilder()
        var buffer = 0
        var bits = 0
        for (b in bytes) {
            buffer = (buffer shl 8) or (b.toInt() and 0xff)
            bits += 8
            while (bits >= 5) {
                bits -= 5
                out.append(ALPHABET[(buffer shr bits) and 31])
            }
        }
        if (bits > 0) out.append(ALPHABET[(buffer shl (5 - bits)) and 31])
        return out.toString()
    }
}

/**
 * Enkripsi berkas cadangan (dokumen 04 §5.2). Kunci = Argon2id(rahasia, salt).
 * Header 29 byte menjadi AAD, sehingga mengubahnya membuat dekripsi gagal.
 * Satu pesan AES-GCM, tetapi ditulis dan dibaca bertahap lewat aliran (lihat [encryptTo] dan [decrypt]), supaya
 * JSON tidak perlu disalin utuh di antara tahap. Hasilnya tetap format yang sama dengan versi sebelumnya.
 */
object BackupCrypto {
    const val HEADER_LEN = 29
    private val MAGIC = "SMBK".toByteArray(Charsets.US_ASCII)
    private const val KDF_ARGON2ID: Byte = 1
    private const val M_KIB = 65_536
    private const val T_COST = 4
    private const val P_COST = 1
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val KEY_LEN = 32
    private const val TAG_BITS = 128
    private const val TAG_BYTES = TAG_BITS / 8
    private val argon2 by lazy { Argon2Kt() }
    private val random = SecureRandom()

    /**
     * Hasil dekripsi yang belum didekompresi. Isinya sudah diotentikasi (tag GCM benar), tetapi JSON-nya baru dibaca
     * lewat [openJson], supaya tidak ada salinan JSON penuh di memori.
     */
    class Decrypted internal constructor(private val compressed: ByteArray, val kind: BackupSecretKind) {
        /** Aliran JSON hasil dekompresi. Batas [MAX_PLAIN_BYTES] dijaga saat dibaca. */
        fun openJson(): InputStream =
            LimitedInputStream(GZIPInputStream(ByteArrayInputStream(compressed)), MAX_PLAIN_BYTES.toLong())
    }

    fun isEncrypted(bytes: ByteArray): Boolean =
        bytes.size > HEADER_LEN && bytes.copyOfRange(0, 4).contentEquals(MAGIC)

    /**
     * Menulis berkas terenkripsi ke [out]: header dan IV dulu, lalu gzip dari JSON yang ditulis [writePlain] dan
     * langsung dienkripsi AES-GCM. Tidak ada salinan JSON penuh. Tag GCM ditulis di akhir.
     */
    fun encryptTo(out: OutputStream, secret: CharArray, kind: BackupSecretKind, writePlain: (OutputStream) -> Unit) {
        val salt = ByteArray(SALT_LEN).also { random.nextBytes(it) }
        val iv = ByteArray(IV_LEN).also { random.nextBytes(it) }
        val header = ByteArray(HEADER_LEN)
        MAGIC.copyInto(header, 0)
        header[4] = CONTAINER_VERSION.toByte()
        header[5] = KDF_ARGON2ID
        ByteBuffer.wrap(header, 6, 4).putInt(M_KIB)
        header[10] = T_COST.toByte()
        header[11] = P_COST.toByte()
        salt.copyInto(header, 12)
        header[28] = kind.code.toByte()

        out.write(header)
        out.write(iv)
        val key = deriveKey(secret, salt, M_KIB, T_COST, P_COST)
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv))
            cipher.updateAAD(header)
            CipherOutputStream(out, cipher).use { encrypted ->
                val gzip = GZIPOutputStream(encrypted)
                writePlain(gzip)
                gzip.finish()
            }
        } finally {
            key.fill(0)
        }
    }

    fun decrypt(file: ByteArray, secret: CharArray): Decrypted {
        if (!isEncrypted(file)) {
            throw UserMessageException(userMsg(MsgKey.BACKUP_NOT_BACKUP_FILE))
        }
        if (file[4] != CONTAINER_VERSION.toByte() || file[5] != KDF_ARGON2ID) {
            throw UserMessageException(userMsg(MsgKey.BACKUP_VERSION_UNSUPPORTED))
        }
        val m = ByteBuffer.wrap(file, 6, 4).int
        val t = file[10].toInt() and 0xff
        val p = file[11].toInt() and 0xff
        if (m !in 8_192..262_144 || t !in 1..10 || p !in 1..4) {
            throw UserMessageException(userMsg(MsgKey.BACKUP_FILE_INVALID))
        }
        val kind = BackupSecretKind.entries.firstOrNull { it.code == file[28].toInt() }
            ?: throw UserMessageException(userMsg(MsgKey.BACKUP_FILE_INVALID))
        if (file.size < HEADER_LEN + IV_LEN + TAG_BYTES) {
            throw UserMessageException(userMsg(MsgKey.BACKUP_FILE_INVALID))
        }
        val salt = file.copyOfRange(12, 12 + SALT_LEN)
        val iv = file.copyOfRange(HEADER_LEN, HEADER_LEN + IV_LEN)

        val key = deriveKey(secret, salt, m, t, p)
        val compressed = try {
            Cipher.getInstance("AES/GCM/NoPadding").run {
                init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv))
                // Header diambil langsung dari berkas sebagai AAD, dan ciphertext dibaca tanpa disalin dulu.
                updateAAD(file, 0, HEADER_LEN)
                doFinal(file, HEADER_LEN + IV_LEN, file.size - HEADER_LEN - IV_LEN)
            }
        } catch (e: AEADBadTagException) {
            throw UserMessageException(userMsg(MsgKey.BACKUP_DECRYPT_FAILED))
        } finally {
            key.fill(0)
        }
        return Decrypted(compressed, kind)
    }

    private fun deriveKey(secret: CharArray, salt: ByteArray, m: Int, t: Int, p: Int): ByteArray {
        val charBuffer = CharBuffer.wrap(secret)
        val encodedBytes = Charsets.UTF_8.newEncoder().encode(charBuffer)
        val passwordBuffer = ByteBuffer.allocateDirect(encodedBytes.remaining()).put(encodedBytes)
        passwordBuffer.flip()
        val saltBuffer = ByteBuffer.allocateDirect(salt.size).put(salt)
        saltBuffer.flip()
        try {
            return argon2.hash(Argon2Mode.ARGON2_ID, passwordBuffer, saltBuffer, t, m, p, KEY_LEN)
                .rawHashAsByteArray()
        } finally {
            encodedBytes.clear()
            repeat(encodedBytes.capacity()) { encodedBytes.put(0) }
            passwordBuffer.clear()
            repeat(passwordBuffer.capacity()) { passwordBuffer.put(0) }
            saltBuffer.clear()
            repeat(saltBuffer.capacity()) { saltBuffer.put(0) }
        }
    }
}
