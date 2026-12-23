package com.andreas.xenon.data.crypto

import com.lambdapioneer.argon2kt.Argon2Kt
import com.lambdapioneer.argon2kt.Argon2Mode
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** PIN tidak cocok. Tidak membawa teks: pesan untuk pengguna dibuat di AppLockController. */
class WrongPinException : Exception()

/** Pepper di Keystore hilang atau berubah (mis. reset pabrik). Data hanya bisa dipulihkan dari cadangan. */
class DeviceKeyLostException : Exception()

data class KdfParams(val memoryKib: Int, val iterations: Int, val parallelism: Int) {
    companion object {
        /** Parameter awal dari dokumen 03 §4 (m = 64 MiB, t = 3, p = 1). */
        val DEFAULT = KdfParams(memoryKib = 65_536, iterations = 3, parallelism = 1)
    }
}

/**
 * Membungkus dan membuka DEK (dokumen 03 §4–§6). Format kotak W, 84 byte:
 * version(1) kdfId(1) m(4) t(1) p(1) salt(16) | iv(12) | ciphertext+tag(48)
 * AAD = 24 byte header. kdfId 0 = tanpa PIN, 1 = Argon2id.
 */
class KeyVault {
    private val keyStore: KeyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    private val argon2: Argon2Kt by lazy { Argon2Kt() }
    private val random = SecureRandom()

    fun hasPepperKey(): Boolean = keyStore.containsAlias(PEPPER_ALIAS)

    /** Membuat kunci HMAC non-exportable. StrongBox dicoba dulu, jika tidak ada pakai TEE. */
    fun ensurePepperKey() {
        if (hasPepperKey()) return
        try {
            generatePepper(strongBox = true)
        } catch (e: Exception) {
            generatePepper(strongBox = false)
        }
    }

    fun deletePepperKey() {
        keyStore.deleteEntry(PEPPER_ALIAS)
    }

    fun newDek(): ByteArray = randomBytes(DEK_LEN)

    fun wrap(dek: ByteArray, pin: CharArray?): ByteArray {
        val salt = randomBytes(SALT_LEN)
        val iv = randomBytes(IV_LEN)
        val kdf = if (pin == null) null else KdfParams.DEFAULT
        val kdfId = if (kdf == null) KDF_NONE else KDF_ARGON2ID

        val header = ByteArray(HEADER_LEN)
        header[0] = VERSION
        header[1] = kdfId.toByte()
        ByteBuffer.wrap(header, 2, 4).putInt(kdf?.memoryKib ?: 0)
        header[6] = (kdf?.iterations ?: 0).toByte()
        header[7] = (kdf?.parallelism ?: 0).toByte()
        salt.copyInto(header, 8)

        val kek = deriveKek(pin, kdf, salt, kdfId)
        val ciphertext = try {
            aesGcm(Cipher.ENCRYPT_MODE, kek, iv, header, dek)
        } finally {
            kek.fill(0)
        }
        return header + iv + ciphertext
    }

    /** Membuka DEK. Tag GCM gagal berarti PIN salah (kdfId 1) atau pepper berubah (kdfId 0). */
    fun unwrap(blob: ByteArray, pin: CharArray?): ByteArray {
        check(blob.size == BLOB_LEN && blob[0] == VERSION) { "Format kunci tidak dikenal" }
        val kdfId = blob[1].toInt()
        val header = blob.copyOfRange(0, HEADER_LEN)
        val salt = blob.copyOfRange(8, 8 + SALT_LEN)
        val iv = blob.copyOfRange(HEADER_LEN, HEADER_LEN + IV_LEN)
        val ciphertext = blob.copyOfRange(HEADER_LEN + IV_LEN, BLOB_LEN)

        val kdf = if (kdfId == KDF_ARGON2ID) {
            val memoryKib = ByteBuffer.wrap(blob, 2, 4).int
            val iterations = blob[6].toInt() and 0xFF
            val parallelism = blob[7].toInt() and 0xFF
            check(memoryKib in 8_192..262_144 && iterations in 1..10 && parallelism in 1..4) {
                "Parameter kunci tidak valid"
            }
            KdfParams(
                memoryKib = memoryKib,
                iterations = iterations,
                parallelism = parallelism,
            )
        } else {
            null
        }
        if (kdf != null && pin == null) throw IllegalStateException("PIN diperlukan")

        val kek = deriveKek(pin, kdf, salt, kdfId)
        try {
            return aesGcm(Cipher.DECRYPT_MODE, kek, iv, header, ciphertext)
        } catch (e: AEADBadTagException) {
            if (kdf == null) throw DeviceKeyLostException()
            throw WrongPinException()
        } finally {
            kek.fill(0)
        }
    }

    /** KEK = HKDF-SHA256(S || P). Tanpa PIN, ikm hanya P (dokumen 03 §4). */
    private fun deriveKek(pin: CharArray?, kdf: KdfParams?, salt: ByteArray, kdfId: Int): ByteArray {
        val pepper = pepper(salt)
        val secret = if (pin != null && kdf != null) argon2Hash(pin, salt, kdf) else null
        val ikm = (secret ?: ByteArray(0)) + pepper
        try {
            return hkdfSha256(ikm, salt, "smartmoney/kek/v1/$kdfId".toByteArray(Charsets.US_ASCII), KEK_LEN)
        } finally {
            ikm.fill(0)
            secret?.fill(0)
            pepper.fill(0)
        }
    }

    /** P = HMAC-SHA256(kunci Keystore, salt || label). Hanya bisa dihitung di perangkat ini. */
    private fun pepper(salt: ByteArray): ByteArray {
        val key = keyStore.getKey(PEPPER_ALIAS, null) as? SecretKey
            ?: throw DeviceKeyLostException()
        return Mac.getInstance("HmacSHA256").run {
            init(key)
            doFinal(salt + PEPPER_LABEL)
        }
    }

    private fun argon2Hash(pin: CharArray, salt: ByteArray, kdf: KdfParams): ByteArray {
        val charBuffer = CharBuffer.wrap(pin)
        val encodedBytes = Charsets.UTF_8.newEncoder().encode(charBuffer)
        val pinBuffer = ByteBuffer.allocateDirect(encodedBytes.remaining()).put(encodedBytes)
        pinBuffer.flip()
        val saltBuffer = ByteBuffer.allocateDirect(salt.size).put(salt)
        saltBuffer.flip()
        try {
            return argon2.hash(
                Argon2Mode.ARGON2_ID,
                pinBuffer,
                saltBuffer,
                kdf.iterations,
                kdf.memoryKib,
                kdf.parallelism,
                KEK_LEN,
            ).rawHashAsByteArray()
        } finally {
            encodedBytes.clear()
            repeat(encodedBytes.capacity()) { encodedBytes.put(0) }
            zero(pinBuffer)
            zero(saltBuffer)
        }
    }

    private fun generatePepper(strongBox: Boolean) {
        val generator = KeyGenerator.getInstance("HmacSHA256", "AndroidKeyStore")
        val spec = android.security.keystore.KeyGenParameterSpec.Builder(
            PEPPER_ALIAS,
            android.security.keystore.KeyProperties.PURPOSE_SIGN,
        )
            .setDigests(android.security.keystore.KeyProperties.DIGEST_SHA256)
            .setKeySize(256)
        if (strongBox) spec.setIsStrongBoxBacked(true)
        generator.init(spec.build())
        generator.generateKey()
    }

    private fun aesGcm(mode: Int, kek: ByteArray, iv: ByteArray, aad: ByteArray, input: ByteArray): ByteArray =
        Cipher.getInstance("AES/GCM/NoPadding").run {
            init(mode, SecretKeySpec(kek, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
            updateAAD(aad)
            doFinal(input)
        }

    private fun randomBytes(size: Int): ByteArray = ByteArray(size).also { random.nextBytes(it) }

    private fun zero(buffer: ByteBuffer) {
        buffer.clear()
        repeat(buffer.capacity()) { buffer.put(0) }
    }

    companion object {
        const val PEPPER_ALIAS = "sm_pepper_v1"
        private val PEPPER_LABEL = "smartmoney/pepper/v1".toByteArray(Charsets.US_ASCII)
        private const val VERSION: Byte = 1
        private const val KDF_NONE = 0
        private const val KDF_ARGON2ID = 1
        private const val DEK_LEN = 32
        private const val KEK_LEN = 32
        private const val SALT_LEN = 16
        private const val IV_LEN = 12
        private const val HEADER_LEN = 24
        private const val GCM_TAG_BITS = 128
        private const val BLOB_LEN = HEADER_LEN + IV_LEN + DEK_LEN + 16

        /** HKDF-SHA256 (RFC 5869) memakai HMAC dari JCA. Diuji dengan vektor uji resmi di tes JVM. */
        fun hkdfSha256(ikm: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray {
            val prk = hmac(if (salt.isEmpty()) ByteArray(32) else salt, ikm)
            val okm = ByteArray(length)
            var t = ByteArray(0)
            var position = 0
            var counter = 1
            try {
                while (position < length) {
                    val stepData = t + info + byteArrayOf(counter.toByte())
                    t.fill(0)
                    t = hmac(prk, stepData)
                    stepData.fill(0)
                    val n = minOf(t.size, length - position)
                    t.copyInto(okm, position, 0, n)
                    position += n
                    counter++
                }
                return okm
            } finally {
                prk.fill(0)
                t.fill(0)
            }
        }

        private fun hmac(key: ByteArray, data: ByteArray): ByteArray =
            Mac.getInstance("HmacSHA256").run {
                init(SecretKeySpec(key, "HmacSHA256"))
                doFinal(data)
            }
    }
}
