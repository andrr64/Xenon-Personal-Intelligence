package com.andreas.xenon.data.crypto

import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.UserMsg
import com.andreas.xenon.core.result.userMsg

/** Kebijakan PIN aplikasi (dokumen 03 §7): 6–12 digit angka atau kata sandi ≥ 8 karakter. */
object PinPolicy {
    private val commonPins = setOf(
        "000000", "111111", "222222", "333333", "444444", "555555", "666666", "777777", "888888", "999999",
        "123456", "654321", "123123", "112233", "121212", "696969", "159753", "147258", "102030", "123321",
        "00000000", "11111111", "12345678", "87654321", "12341234", "11223344", "password",
    )

    /** Mengembalikan pesan untuk pengguna, atau null bila PIN boleh dipakai. */
    fun validate(pin: CharArray): UserMsg? {
        if (pin.isEmpty()) return userMsg(MsgKey.PIN_EMPTY)
        if (pin.all { it.isDigit() }) {
            if (pin.size !in 6..12) return userMsg(MsgKey.PIN_LENGTH)
            if (pin.toSet().size <= 2) return userMsg(MsgKey.PIN_REPEATED)
            if (isSequence(pin)) return userMsg(MsgKey.PIN_SEQUENCE)
        } else if (pin.size < 8) {
            return userMsg(MsgKey.PIN_PASSWORD_TOO_SHORT)
        }
        if (isCommon(pin)) return userMsg(MsgKey.PIN_COMMON)
        return null
    }

    private fun isSequence(pin: CharArray): Boolean {
        if (pin.size < 2) return false
        val firstDiff = pin[1] - pin[0]
        if (firstDiff != 1 && firstDiff != -1) return false
        for (i in 1 until pin.size - 1) {
            if (pin[i + 1] - pin[i] != firstDiff) return false
        }
        return true
    }

    private fun isCommon(pin: CharArray): Boolean {
        return commonPins.any { common ->
            if (common.length != pin.size) return@any false
            for (i in pin.indices) {
                if (common[i] != pin[i].lowercaseChar()) return@any false
            }
            true
        }
    }
}

/** Hukuman waktu tunggu setelah PIN salah (dokumen 03 §8). */
object PinThrottle {
    private const val FREE_ATTEMPTS = 5
    private const val BASE_WAIT_MS = 30_000L
    private const val MAX_WAIT_MS = 3_600_000L

    /** 0 untuk 1–4 kegagalan; 30 detik di kegagalan ke-5, berlipat dua, maksimum 1 jam. */
    fun waitMillisAfter(failures: Int): Long {
        if (failures < FREE_ATTEMPTS) return 0L
        val exponent = (failures - FREE_ATTEMPTS).coerceAtMost(20)
        return minOf(BASE_WAIT_MS * (1L shl exponent), MAX_WAIT_MS)
    }
}
