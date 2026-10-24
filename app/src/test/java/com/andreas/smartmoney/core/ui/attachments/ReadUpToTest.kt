package com.andreas.smartmoney.core.ui.attachments

import java.io.ByteArrayInputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class ReadUpToTest {
    @Test
    fun berkas_kecil_dibaca_utuh_tanpa_memesan_batas_penuh() {
        val data = ByteArray(1_000) { it.toByte() }

        assertArrayEquals(data, readUpTo(ByteArrayInputStream(data), limit = 10 * 1024 * 1024))
    }

    @Test
    fun berkas_lebih_besar_dari_batas_hanya_membaca_sampai_batas() {
        // Pemanggil menolak berkas yang melewati batas dengan membandingkan ukurannya, jadi cukup batas + 1 byte.
        val data = ByteArray(300_000) { 1 }

        assertEquals(100_001, readUpTo(ByteArrayInputStream(data), limit = 100_001).size)
    }

    @Test
    fun berkas_kosong_menghasilkan_array_kosong() {
        assertEquals(0, readUpTo(ByteArrayInputStream(ByteArray(0)), limit = 10).size)
    }

    @Test
    fun berkas_persis_sebesar_batas_dibaca_utuh() {
        val data = ByteArray(65_537) { (it % 251).toByte() }

        assertArrayEquals(data, readUpTo(ByteArrayInputStream(data), limit = data.size))
    }
}
