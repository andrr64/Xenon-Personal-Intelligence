package com.andreas.smartmoney.data.backup

import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.domain.model.BackupSecretKind
import com.lambdapioneer.argon2kt.Argon2Kt
import com.lambdapioneer.argon2kt.Argon2Mode
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.security.SecureRandom
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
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
 * Catatan: satu pesan AES-GCM, bukan AEAD streaming Tink. Berkas data pribadi berukuran kecil;
 * streaming dipertimbangkan bila berkas melewati puluhan MB.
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
    private val argon2 by lazy { Argon2Kt() }
    private val random = SecureRandom()

    class Decrypted(val plain: ByteArray, val kind: BackupSecretKind)

    fun isEncrypted(bytes: ByteArray): Boolean =
        bytes.size > HEADER_LEN && bytes.copyOfRange(0, 4).contentEquals(MAGIC)

    fun encrypt(plain: ByteArray, secret: CharArray, kind: BackupSecretKind): ByteArray {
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

        val key = deriveKey(secret, salt, M_KIB, T_COST, P_COST)
        val compressed = gzip(plain)
        try {
            return header + iv + aesGcm(Cipher.ENCRYPT_MODE, key, iv, header, compressed)
        } finally {
            key.fill(0)
            compressed.fill(0)
        }
    }

    fun decrypt(file: ByteArray, secret: CharArray): Decrypted {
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
        val header = file.copyOfRange(0, HEADER_LEN)
        val salt = file.copyOfRange(12, 12 + SALT_LEN)
        val iv = file.copyOfRange(HEADER_LEN, HEADER_LEN + IV_LEN)
        val ciphertext = file.copyOfRange(HEADER_LEN + IV_LEN, file.size)

        val key = deriveKey(secret, salt, m, t, p)
        val compressed = try {
            aesGcm(Cipher.DECRYPT_MODE, key, iv, header, ciphertext)
        } catch (e: AEADBadTagException) {
            throw UserMessageException(userMsg(MsgKey.BACKUP_DECRYPT_FAILED))
        } finally {
            key.fill(0)
        }
        return Decrypted(gunzipLimited(compressed), kind)
    }

    private fun deriveKey(secret: CharArray, salt: ByteArray, m: Int, t: Int, p: Int): ByteArray {
        val secretBytes = String(secret).toByteArray(Charsets.UTF_8)
        val passwordBuffer = ByteBuffer.allocateDirect(secretBytes.size).put(secretBytes)
        passwordBuffer.flip()
        val saltBuffer = ByteBuffer.allocateDirect(salt.size).put(salt)
        saltBuffer.flip()
        try {
            return argon2.hash(Argon2Mode.ARGON2_ID, passwordBuffer, saltBuffer, t, m, p, KEY_LEN)
                .rawHashAsByteArray()
        } finally {
            secretBytes.fill(0)
            passwordBuffer.clear()
            repeat(passwordBuffer.capacity()) { passwordBuffer.put(0) }
        }
    }

    private fun aesGcm(mode: Int, key: ByteArray, iv: ByteArray, aad: ByteArray, input: ByteArray): ByteArray =
        Cipher.getInstance("AES/GCM/NoPadding").run {
            init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv))
            updateAAD(aad)
            doFinal(input)
        }

    private fun gzip(plain: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(plain) }
        return out.toByteArray()
    }

    /** Dekompresi dengan batas ukuran agar berkas jahat tidak menghabiskan memori. */
    private fun gunzipLimited(compressed: ByteArray): ByteArray {
        GZIPInputStream(ByteArrayInputStream(compressed)).use { input ->
            val out = ByteArrayOutputStream()
            val chunk = ByteArray(8192)
            while (true) {
                val read = input.read(chunk)
                if (read < 0) break
                out.write(chunk, 0, read)
                if (out.size() > MAX_PLAIN_BYTES) throw UserMessageException(userMsg(MsgKey.BACKUP_FILE_TOO_LARGE))
            }
            return out.toByteArray()
        }
    }
}
