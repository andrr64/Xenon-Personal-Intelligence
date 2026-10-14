package com.andreas.smartmoney.spike

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lambdapioneer.argon2kt.Argon2Kt
import com.lambdapioneer.argon2kt.Argon2Mode
import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters
import org.junit.Assert.assertArrayEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Spike M0: membandingkan argon2kt (native) dengan Bouncy Castle (pure Java) di perangkat.
 * 1. Keluaran harus sama untuk parameter kecil (pembuktian kebenaran implementasi native).
 * 2. Waktu diukur pada parameter target rancangan: m = 64 MiB, t = 3, p = 1.
 */
@RunWith(AndroidJUnit4::class)
class Argon2ComparisonSpikeTest {

    @Test
    fun argon2kt_samaDenganBouncyCastle_untukParameterKecil() {
        val password = "123456".toByteArray()
        val salt = ByteArray(16) { 7 }

        val referensi = argon2BouncyCastle(password.copyOf(), salt, memoriKib = 8192, iterasi = 2)
        val native = Argon2Kt()
            .hash(Argon2Mode.ARGON2_ID, password, salt, 2, 8192, 1, 32)
            .rawHashAsByteArray()

        assertArrayEquals(referensi, native)
    }

    @Test
    fun argon2kt_waktuPadaParameterTarget() {
        val password = "123456".toByteArray()
        val salt = ByteArray(16) { 9 }
        val argon2 = Argon2Kt()

        repeat(3) { ronde ->
            val mulai = System.nanoTime()
            argon2.hash(Argon2Mode.ARGON2_ID, password.copyOf(), salt, 3, 65536, 1, 32)
            Log.i(TAG, "argon2kt ronde ${ronde + 1} m=64MiB t=3 p=1: ${(System.nanoTime() - mulai) / 1_000_000}ms")
        }
    }

    @Test
    fun bouncyCastle_waktuPadaParameterTargetSebagaiPembanding() {
        val password = "123456".toByteArray()
        val salt = ByteArray(16) { 9 }

        repeat(2) { ronde ->
            val mulai = System.nanoTime()
            argon2BouncyCastle(password.copyOf(), salt, memoriKib = 65536, iterasi = 3)
            Log.i(TAG, "bouncycastle ronde ${ronde + 1} m=64MiB t=3 p=1: ${(System.nanoTime() - mulai) / 1_000_000}ms")
        }
    }

    private fun argon2BouncyCastle(password: ByteArray, salt: ByteArray, memoriKib: Int, iterasi: Int): ByteArray {
        val params = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
            .withVersion(Argon2Parameters.ARGON2_VERSION_13)
            .withIterations(iterasi)
            .withMemoryAsKB(memoriKib)
            .withParallelism(1)
            .withSalt(salt)
            .build()
        val generator = Argon2BytesGenerator()
        generator.init(params)
        return ByteArray(32).also { generator.generateBytes(password, it) }
    }

    private companion object {
        const val TAG = "SmartMoneySpike"
    }
}
