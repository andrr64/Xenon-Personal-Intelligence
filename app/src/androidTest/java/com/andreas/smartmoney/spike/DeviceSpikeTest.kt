package com.andreas.smartmoney.spike

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyInfo
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.room.Room
import kotlinx.coroutines.runBlocking
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import com.lambdapioneer.argon2kt.Argon2Kt
import com.lambdapioneer.argon2kt.Argon2Mode
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.nio.ByteBuffer
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Spike M0 di perangkat/emulator:
 * 1. Keystore: pepper HMAC non-exportable
 * 2. SQLCipher + Room: terenkripsi di disk, raw key benar, kunci salah ditolak
 * 3. Jalur penuh: PIN -> Argon2id + pepper -> HKDF -> unwrap DEK -> buka database
 *
 * Angka waktu dicatat ke logcat dengan tag [TAG]. Baca dengan: adb logcat -d -s SmartMoneySpike
 */
@RunWith(AndroidJUnit4::class)
class DeviceSpikeTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val createdAliases = mutableListOf<String>()
    private val createdDatabases = mutableListOf<String>()

    @Before
    fun muatSqlCipher() {
        // Wajib dipanggil sebelum database dibuka (lihat dokumentasi sqlcipher-android)
        System.loadLibrary("sqlcipher")
    }

    @After
    fun bersihkan() {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        createdAliases.forEach { ks.deleteEntry(it) }
        createdDatabases.forEach { context.deleteDatabase(it) }
    }

    // ---------- 1. Keystore ----------

    @Test
    @Suppress("DEPRECATION")
    fun keystore_pepperDeterministikDanTidakBisaDiekspor() {
        val alias = buatKunciPepper()
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val kunci = ks.getKey(alias, null) as SecretKey

        assertNull("Kunci Keystore tidak boleh bisa diekspor", kunci.encoded)

        val a = hmac(kunci, "salt-a".toByteArray())
        assertArrayEquals("Input sama harus menghasilkan output sama", a, hmac(kunci, "salt-a".toByteArray()))
        assertFalse("Input beda harus menghasilkan output beda", a.contentEquals(hmac(kunci, "salt-b".toByteArray())))

        val info = SecretKeyFactory.getInstance(kunci.algorithm, "AndroidKeyStore")
            .getKeySpec(kunci, KeyInfo::class.java) as KeyInfo
        Log.i(TAG, "keystore: insideSecureHardware=${info.isInsideSecureHardware}")
    }

    @Test
    fun keystore_strongBoxTersediaAtauTidak() {
        val alias = "sm_spike_strongbox_${System.nanoTime()}"
        createdAliases += alias
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, "AndroidKeyStore")
        try {
            gen.init(
                KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN)
                    .setDigests(KeyProperties.DIGEST_SHA256)
                    .setKeySize(256)
                    .setIsStrongBoxBacked(true)
                    .build(),
            )
            gen.generateKey()
            Log.i(TAG, "strongbox: TERSEDIA")
        } catch (e: StrongBoxUnavailableException) {
            Log.i(TAG, "strongbox: TIDAK TERSEDIA (${e.javaClass.simpleName})")
        } catch (e: java.security.ProviderException) {
            Log.i(TAG, "strongbox: TIDAK TERSEDIA (${e.javaClass.simpleName})")
        }
    }

    // ---------- 2. SQLCipher + Room ----------

    @Test
    fun sqlCipher_terenkripsiDiDisk_kunciBenarBisaBaca_kunciSalahDitolak() {
        val nama = uniqueDbName()
        val kunci = rawKeyPassphrase(ByteArray(32) { 0x42 })

        val db1 = bukaDatabase(nama, kunci)
        runBlocking { db1.dao().insert(SpikeSecret(1, "WALLET-RAHASIA-BCA")) }
        db1.close()

        val berkas = context.getDatabasePath(nama)
        assertTrue("Berkas database harus ada", berkas.exists())
        val isi = String(berkas.readBytes(), Charsets.ISO_8859_1)
        assertFalse("Teks polos tidak boleh terbaca di berkas", isi.contains("WALLET-RAHASIA-BCA"))
        assertFalse(
            "Header SQLite polos tidak boleh ada",
            berkas.readBytes().copyOf(16).contentEquals("SQLite format 3\u0000".toByteArray()),
        )

        val db2 = bukaDatabase(nama, rawKeyPassphrase(ByteArray(32) { 0x42 }))
        assertEquals("WALLET-RAHASIA-BCA", runBlocking { db2.dao().labelOf(1) })
        db2.close()

        val db3 = bukaDatabase(nama, rawKeyPassphrase(ByteArray(32) { 0x43 }))
        try {
            runBlocking { db3.dao().labelOf(1) }
            fail("Kunci salah seharusnya ditolak")
        } catch (expected: Exception) {
            Log.i(TAG, "kunci salah ditolak: ${expected.javaClass.simpleName}")
        } finally {
            db3.close()
        }
    }

    @Test
    fun sqlCipher_rawKeyLebihCepatDariPassphraseBiasa() {
        val namaRaw = uniqueDbName()
        val namaPass = uniqueDbName()
        val dek = ByteArray(32) { 0x55 }

        val waktuRaw = ukurBukaDanBaca(namaRaw, rawKeyPassphrase(dek))
        val waktuPass = ukurBukaDanBaca(namaPass, dek.copyOf()) // bytes biasa -> PBKDF2 internal SQLCipher

        Log.i(TAG, "sqlcipher open+query: rawKey=${waktuRaw}ms, passphrase(PBKDF2)=${waktuPass}ms")
    }

    // ---------- 3. Jalur penuh ----------

    @Test
    fun jalurPenuh_pinPepperArgon2HkdfUnwrap_bukaDatabase() {
        val pin = "123456".toByteArray()
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val header = headerAad(salt)
        val alias = buatKunciPepper()

        // Pembuatan (InitializeApp): DEK acak, bungkus dengan PIN + pepper
        val dek = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val pepper = pepperDari(alias, salt)
        val s = argon2(pin.copyOf(), salt)
        val kek = kekDari(s, pepper, salt)
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val w = gcm(Cipher.ENCRYPT_MODE, kek, iv, header, dek)

        // Buka (Lock): PIN benar -> DEK kembali
        val pepperUlang = pepperDari(alias, salt)
        val sUlang = argon2(pin.copyOf(), salt)
        val dekPulih = gcm(Cipher.DECRYPT_MODE, kekDari(sUlang, pepperUlang, salt), iv, header, w)
        assertArrayEquals(dek, dekPulih)

        val nama = uniqueDbName()
        val db1 = bukaDatabase(nama, rawKeyPassphrase(dekPulih))
        runBlocking { db1.dao().insert(SpikeSecret(7, "TABUNGAN-RAHASIA")) }
        db1.close()

        val db2 = bukaDatabase(nama, rawKeyPassphrase(dekPulih.copyOf()))
        assertEquals("TABUNGAN-RAHASIA", runBlocking { db2.dao().labelOf(7) })
        db2.close()

        // PIN salah -> tag GCM gagal, DEK tidak pernah keluar
        val waktuSalah = System.nanoTime()
        val sSalah = argon2("654321".toByteArray(), salt)
        assertThrows(AEADBadTagException::class.java) {
            gcm(Cipher.DECRYPT_MODE, kekDari(sSalah, pepperUlang, salt), iv, header, w)
        }
        Log.i(TAG, "PIN salah sampai ditolak (termasuk Argon2id): ${(System.nanoTime() - waktuSalah) / 1_000_000}ms")
    }

    // ---------- helper ----------

    private fun buatKunciPepper(): String {
        val alias = "sm_spike_pepper_${System.nanoTime()}"
        createdAliases += alias
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN)
                .setDigests(KeyProperties.DIGEST_SHA256)
                .setKeySize(256)
                .build(),
        )
        gen.generateKey()
        return alias
    }

    /** pepper P = HMAC-SHA256(kunci Keystore, salt || label) */
    private fun pepperDari(alias: String, salt: ByteArray): ByteArray {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val kunci = ks.getKey(alias, null) as SecretKey
        return hmac(kunci, salt + "smartmoney/pepper/v1".toByteArray())
    }

    private fun hmac(kunci: SecretKey, input: ByteArray): ByteArray =
        Mac.getInstance("HmacSHA256").run {
            init(kunci)
            doFinal(input)
        }

    /** S = Argon2id(PIN, salt), parameter m=64 MiB, t=3, p=1 (rancangan 03 §4), dengan argon2kt. */
    private fun argon2(pin: ByteArray, salt: ByteArray): ByteArray {
        val mulai = System.nanoTime()
        val keluar = Argon2Kt()
            .hash(Argon2Mode.ARGON2_ID, pin, salt, 3, 65536, 1, 32)
            .rawHashAsByteArray()
        Log.i(TAG, "argon2kt m=64MiB t=3 p=1 (tes jalur penuh): ${(System.nanoTime() - mulai) / 1_000_000}ms")
        pin.fill(0)
        return keluar
    }

    /** KEK = HKDF-SHA256(S || P, salt, info = "smartmoney/kek/v1/1") */
    private fun kekDari(s: ByteArray, p: ByteArray, salt: ByteArray): SecretKeySpec =
        SecretKeySpec(
            hkdfSha256(ikm = s + p, salt = salt, info = "smartmoney/kek/v1/1".toByteArray(), length = 32),
            "AES",
        )

    /** HKDF-SHA256 (RFC 5869) dengan HMAC dari JCA. Sama dengan versi di tes JVM. */
    private fun hkdfSha256(ikm: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray {
        val prk = hmacRaw(if (salt.isEmpty()) ByteArray(32) else salt, ikm)
        val okm = ByteArray(length)
        var t = ByteArray(0)
        var posisi = 0
        var penghitung = 1
        while (posisi < length) {
            t = hmacRaw(prk, t + info + byteArrayOf(penghitung.toByte()))
            val n = minOf(t.size, length - posisi)
            t.copyInto(okm, posisi, 0, n)
            posisi += n
            penghitung++
        }
        return okm
    }

    private fun hmacRaw(kunci: ByteArray, data: ByteArray): ByteArray =
        Mac.getInstance("HmacSHA256").run {
            init(SecretKeySpec(kunci, "HmacSHA256"))
            doFinal(data)
        }

    private fun gcm(mode: Int, kunci: SecretKeySpec, iv: ByteArray, aad: ByteArray, input: ByteArray): ByteArray =
        Cipher.getInstance("AES/GCM/NoPadding").run {
            init(mode, kunci, GCMParameterSpec(128, iv))
            updateAAD(aad)
            doFinal(input)
        }

    /** AAD: versi(1) || kdfId(1) || m(4) || t(1) || p(1) || salt(16) */
    private fun headerAad(salt: ByteArray): ByteArray =
        byteArrayOf(1, 1) + ByteBuffer.allocate(4).putInt(65536).array() + byteArrayOf(3, 1) + salt

    /** SQLCipher raw key: teks "x'<64 hex>'" sehingga PBKDF2 internal dilewati. */
    private fun rawKeyPassphrase(dek: ByteArray): ByteArray =
        ("x'" + dek.joinToString("") { "%02x".format(it) } + "'").toByteArray(Charsets.US_ASCII)

    private fun bukaDatabase(nama: String, passphrase: ByteArray): SpikeDatabase =
        Room.databaseBuilder(context, SpikeDatabase::class.java, nama)
            .openHelperFactory(SupportOpenHelperFactory(passphrase))
            .build()

    private fun ukurBukaDanBaca(nama: String, passphrase: ByteArray): Long {
        val mulai = System.nanoTime()
        val db = bukaDatabase(nama, passphrase)
        runBlocking {
            db.dao().insert(SpikeSecret(1, "ukur"))
            db.dao().labelOf(1)
        }
        db.close()
        return (System.nanoTime() - mulai) / 1_000_000
    }

    private fun uniqueDbName(): String = "spike-${System.nanoTime()}.db".also { createdDatabases += it }

    private companion object {
        const val TAG = "SmartMoneySpike"
    }
}
