package com.andreas.smartmoney.data.crypto

/** Kebijakan PIN aplikasi (dokumen 03 §7): 6–12 digit angka atau kata sandi ≥ 8 karakter. */
object PinPolicy {
    private val commonPins = setOf(
        "000000", "111111", "222222", "333333", "444444", "555555", "666666", "777777", "888888", "999999",
        "123456", "654321", "123123", "112233", "121212", "696969", "159753", "147258", "102030", "123321",
        "00000000", "11111111", "12345678", "87654321", "12341234", "11223344", "password",
    )

    /** Mengembalikan pesan untuk pengguna, atau null bila PIN boleh dipakai. */
    fun validate(pin: CharArray): String? {
        val text = String(pin)
        if (text.isEmpty()) return "PIN belum diisi"
        if (text.all { it.isDigit() }) {
            if (text.length !in 6..12) return "PIN harus 6–12 digit"
            if (text.toSet().size <= 2) return "PIN terlalu mudah ditebak (pola berulang)"
            if (isSequence(text)) return "PIN tidak boleh berupa urutan angka"
        } else if (text.length < 8) {
            return "Kata sandi minimal 8 karakter"
        }
        if (text.lowercase() in commonPins) return "PIN terlalu umum, pilih yang lain"
        return null
    }

    private fun isSequence(text: String): Boolean {
        val steps = text.zipWithNext { a, b -> b - a }
        return steps.all { it == 1 } || steps.all { it == -1 }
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
