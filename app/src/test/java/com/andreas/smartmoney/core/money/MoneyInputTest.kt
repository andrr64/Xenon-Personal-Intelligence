package com.andreas.smartmoney.core.money

import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyInputTest {
    @Test
    fun `digit dikelompokkan dengan titik ribuan`() {
        assertEquals("1.000.000", MoneyInput.grouped("1000000"))
        assertEquals("999", MoneyInput.grouped("999"))
        assertEquals("", MoneyInput.grouped("0"))
    }

    @Test
    fun `nol di depan tidak disimpan di state`() {
        assertEquals("5", MoneyInput.grouped("005"))
        assertEquals("5", MoneyInput.normalize("005"))
        assertEquals("", MoneyInput.normalize("0"))
    }

    @Test
    fun `kursor tetap di posisi ketik saat titik muncul`() {
        // Pengguna mengetik "5" setelah "1" di "1.000": digit mentah jadi "15000", kursor setelah digit ke-2.
        assertEquals(2, MoneyInput.displayOffset("15000", 2))
        // Mengetik di akhir "999": digit mentah "9999", kursor setelah digit ke-4, yaitu di akhir teks.
        assertEquals(5, MoneyInput.displayOffset("9999", 4))
        assertEquals(1, MoneyInput.displayOffset("1000", 1))
        assertEquals(5, MoneyInput.displayOffset("1000000", 4))
        assertEquals(9, MoneyInput.displayOffset("1000000", 7))
    }

    @Test
    fun `posisi di teks tampilan kembali ke posisi digit mentah`() {
        assertEquals(1, MoneyInput.digitOffset("1000", 1))
        // Setelah titik sama dengan setelah digit "1", karena titik tidak punya digit.
        assertEquals(1, MoneyInput.digitOffset("1000", 2))
        assertEquals(4, MoneyInput.digitOffset("1000", 5))
        assertEquals(7, MoneyInput.digitOffset("1000000", 9))
    }

    @Test
    fun `pemetaan kursor bolak-balik sama untuk setiap posisi digit`() {
        for (digits in listOf("1", "12", "123", "1234", "1000000", "999999999999999")) {
            for (offset in 0..digits.length) {
                val shown = MoneyInput.displayOffset(digits, offset)
                assertEquals("digit=$digits offset=$offset", offset, MoneyInput.digitOffset(digits, shown))
            }
        }
    }

    @Test
    fun `nol di depan dilewati saat memetakan kursor`() {
        // Digit "005" tampil "5". Posisi sebelum 5 dan sesudah nol tersembunyi sama-sama di awal tampilan.
        assertEquals(0, MoneyInput.displayOffset("005", 1))
        assertEquals(0, MoneyInput.displayOffset("005", 2))
        assertEquals(1, MoneyInput.displayOffset("005", 3))
        assertEquals(2, MoneyInput.digitOffset("005", 0))
        assertEquals(3, MoneyInput.digitOffset("005", 1))
    }
}
