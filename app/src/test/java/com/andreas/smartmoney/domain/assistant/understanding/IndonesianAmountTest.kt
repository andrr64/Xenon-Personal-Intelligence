package com.andreas.smartmoney.domain.assistant.understanding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IndonesianAmountTest {
    private fun parse(text: String): Long? = IndonesianAmount.find(IndonesianAmount.tokenize(text))?.money?.minor

    @Test
    fun digits_with_units() {
        assertEquals(50_000L, parse("beli kopi 50 ribu"))
        assertEquals(50_000L, parse("beli kopi 50rb"))
        assertEquals(50_000L, parse("beli kopi 50k"))
        assertEquals(2_000_000L, parse("gaji 2 juta"))
        assertEquals(2_500_000L, parse("gaji 2,5 juta"))
        assertEquals(1_500_000L, parse("gaji 1,5jt"))
    }

    @Test
    fun grouped_and_plain_digits() {
        assertEquals(50_000L, parse("bayar Rp50.000"))
        assertEquals(1_250_000L, parse("bayar Rp 1.250.000"))
        assertEquals(75_000L, parse("bayar 75000 rupiah"))
    }

    @Test
    fun spoken_words() {
        assertEquals(100_000L, parse("seratus ribu"))
        assertEquals(1_000L, parse("seribu"))
        assertEquals(500_000L, parse("lima ratus ribu"))
        assertEquals(25_000L, parse("dua puluh lima ribu"))
        assertEquals(150_000L, parse("seratus lima puluh ribu"))
        assertEquals(12_000L, parse("dua belas ribu"))
        assertEquals(11_000L, parse("sebelas ribu"))
        assertEquals(2_500_000L, parse("dua juta lima ratus ribu"))
        assertEquals(2_500_000L, parse("dua setengah juta"))
        assertEquals(500_000L, parse("setengah juta"))
        assertEquals(1_000_000L, parse("sejuta"))
    }

    @Test
    fun small_plain_numbers_are_not_money() {
        assertNull(parse("beli kopi dua gelas"))
        assertNull(parse("beli 2 buku"))
        assertNull(parse("catat pengeluaran"))
    }

    @Test
    fun skips_small_number_and_picks_the_money_run() {
        assertEquals(30_000L, parse("beli 2 buku 30 ribu"))
    }

    @Test
    fun result_never_loses_precision() {
        assertEquals(1_234_000L, parse("1,234 juta"))
        assertNull(parse("setengah"))
    }
}
