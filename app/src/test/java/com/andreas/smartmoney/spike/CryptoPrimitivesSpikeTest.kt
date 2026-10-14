package com.andreas.smartmoney.spike

import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Spike M0: membuktikan algoritma kripto dengan vektor uji resmi.
 * Tidak ada kode ini yang masuk ke aplikasi; kode produksi dibuat di M1.
 */
class CryptoPrimitivesSpikeTest {

    private fun hex(s: String): ByteArray =
        s.replace(" ", "").chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    /** RFC 9106 bagian 5.3 (Argon2id, versi 0x13). */
    @Test
    fun argon2id_cocokDenganVektorRfc9106() {
        val params = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
            .withVersion(Argon2Parameters.ARGON2_VERSION_13)
            .withIterations(3)
            .withMemoryAsKB(32)
            .withParallelism(4)
            .withSalt(ByteArray(16) { 0x02 })
            .withSecret(ByteArray(8) { 0x03 })
            .withAdditional(ByteArray(12) { 0x04 })
            .build()
        val generator = Argon2BytesGenerator()
        generator.init(params)
        val tag = ByteArray(32)
        generator.generateBytes(ByteArray(32) { 0x01 }, tag)

        assertEquals(
            "0d640df58d78766c08c037a34a8b53c9d01ef0452d75b65eb52520e96b01e659",
            tag.toHex(),
        )
    }

    /** RFC 5869 Test Case 1 (HKDF-SHA256). */
    @Test
    fun hkdfSha256_cocokDenganRfc5869() {
        val okm = hkdfSha256(
            ikm = ByteArray(22) { 0x0b },
            salt = hex("000102030405060708090a0b0c"),
            info = hex("f0f1f2f3f4f5f6f7f8f9"),
            length = 42,
        )

        assertEquals(
            "3cb25f25faacd57a90434f64d0362f2a2d2d0a90cf1a5a4c5db02d56ecc4c5bf34007208d5b887185865",
            okm.toHex(),
        )
    }

    /** AES-256-GCM: pembungkus DEK harus pulih dan menolak data yang diubah. */
    @Test
    fun aesGcm_pulihSaatBenarDanMenolakSaatDiubah() {
        val key = SecretKeySpec(ByteArray(32) { 7 }, "AES")
        val iv = ByteArray(12) { 9 }
        val aad = "header-v1".toByteArray()
        val dek = ByteArray(32) { 0x5A }

        val wrapped = gcm(Cipher.ENCRYPT_MODE, key, iv, aad, dek)
        assertEquals(48, wrapped.size) // 32 byte DEK + 16 byte tag

        assertArrayEquals(dek, gcm(Cipher.DECRYPT_MODE, key, iv, aad, wrapped))

        val diubah = wrapped.copyOf().also { it[0] = (it[0].toInt() xor 1).toByte() }
        assertThrows(AEADBadTagException::class.java) {
            gcm(Cipher.DECRYPT_MODE, key, iv, aad, diubah)
        }
        assertThrows(AEADBadTagException::class.java) {
            gcm(Cipher.DECRYPT_MODE, key, iv, "header-lain".toByteArray(), wrapped)
        }
    }

    /**
     * Dua faktor wajib (ADR-003): KEK = HKDF(S || P).
     * Hanya PIN (S) atau hanya pepper (P) tidak boleh membuka DEK.
     */
    @Test
    fun duaFaktorWajib_pinSajaAtauPepperSajaGagal() {
        val salt = ByteArray(16) { 0x11 }
        val s = ByteArray(32) { 0x21 } // anggap hasil Argon2id
        val p = ByteArray(32) { 0x31 } // anggap hasil HMAC Keystore
        val dek = ByteArray(32) { 0x42 }
        val aad = "header".toByteArray()
        val iv = ByteArray(12) { 0x05 }

        val kek = kek(s, p, salt)
        val wrapped = gcm(Cipher.ENCRYPT_MODE, SecretKeySpec(kek, "AES"), iv, aad, dek)

        // benar
        assertArrayEquals(dek, gcm(Cipher.DECRYPT_MODE, SecretKeySpec(kek(s, p, salt), "AES"), iv, aad, wrapped))
        // PIN benar, pepper salah/hilang
        assertThrows(AEADBadTagException::class.java) {
            gcm(Cipher.DECRYPT_MODE, SecretKeySpec(kek(s, ByteArray(32), salt), "AES"), iv, aad, wrapped)
        }
        // PIN salah, pepper benar
        assertThrows(AEADBadTagException::class.java) {
            gcm(Cipher.DECRYPT_MODE, SecretKeySpec(kek(ByteArray(32) { 0x22 }, p, salt), "AES"), iv, aad, wrapped)
        }
    }

    private fun kek(s: ByteArray, p: ByteArray, salt: ByteArray): ByteArray =
        hkdfSha256(ikm = s + p, salt = salt, info = "smartmoney/kek/v1/1".toByteArray(), length = 32)

    /** HKDF-SHA256 (RFC 5869) dengan HMAC dari JCA: dipakai juga di aplikasi, tanpa Bouncy Castle. */
    private fun hkdfSha256(ikm: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray {
        val prk = hmac(if (salt.isEmpty()) ByteArray(32) else salt, ikm)
        val okm = ByteArray(length)
        var t = ByteArray(0)
        var posisi = 0
        var penghitung = 1
        while (posisi < length) {
            t = hmac(prk, t + info + byteArrayOf(penghitung.toByte()))
            val n = minOf(t.size, length - posisi)
            t.copyInto(okm, posisi, 0, n)
            posisi += n
            penghitung++
        }
        return okm
    }

    private fun hmac(kunci: ByteArray, data: ByteArray): ByteArray =
        Mac.getInstance("HmacSHA256").run {
            init(SecretKeySpec(kunci, "HmacSHA256"))
            doFinal(data)
        }

    private fun gcm(mode: Int, key: SecretKeySpec, iv: ByteArray, aad: ByteArray, input: ByteArray): ByteArray =
        Cipher.getInstance("AES/GCM/NoPadding").run {
            init(mode, key, GCMParameterSpec(128, iv))
            updateAAD(aad)
            doFinal(input)
        }
}
