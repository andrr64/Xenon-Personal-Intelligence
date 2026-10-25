package com.andreas.smartmoney.spike

import android.util.Log
import com.lambdapioneer.argon2kt.Argon2Kt
import com.lambdapioneer.argon2kt.Argon2Mode
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

internal fun hmac(kunci: SecretKey, input: ByteArray): ByteArray =

/** S = Argon2id(PIN, salt), parameter m=64 MiB, t=3, p=1 (rancangan 03 §4), dengan argon2kt. */
internal fun argon2(pin: ByteArray, salt: ByteArray): ByteArray {
    val mulai = System.nanoTime()
    val keluar = Argon2Kt()
        .hash(Argon2Mode.ARGON2_ID, pin, salt, 3, 65536, 1, 32)
        .rawHashAsByteArray()
    Log.i(TAG, "argon2kt m=64MiB t=3 p=1 (tes jalur penuh): ${(System.nanoTime() - mulai) / 1_000_000}ms")
    pin.fill(0)
    return keluar
}

/** KEK = HKDF-SHA256(S || P, salt, info = "smartmoney/kek/v1/1") */
internal fun kekDari(s: ByteArray, p: ByteArray, salt: ByteArray): SecretKeySpec =

/** HKDF-SHA256 (RFC 5869) dengan HMAC dari JCA. Sama dengan versi di tes JVM. */
internal fun hkdfSha256(ikm: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray {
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

internal fun hmacRaw(kunci: ByteArray, data: ByteArray): ByteArray =

internal fun gcm(mode: Int, kunci: SecretKeySpec, iv: ByteArray, aad: ByteArray, input: ByteArray): ByteArray =

/** AAD: versi(1) || kdfId(1) || m(4) || t(1) || p(1) || salt(16) */
internal fun headerAad(salt: ByteArray): ByteArray =

/** SQLCipher raw key: teks "x'<64 hex>'" sehingga PBKDF2 internal dilewati. */
internal fun rawKeyPassphrase(dek: ByteArray): ByteArray =
