package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.domain.model.Currency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class FxRulesTest {
    private val usd = BigDecimal("16250.50")

    @Test
    fun rupiahTidakDikonversi() {
        assertEquals(Money(150_000), FxRules.toIdr(150_000, Currency.IDR, BigDecimal.ONE))
    }

    @Test
    fun dolarDenganDuaDesimalDikonversiKeRupiah() {
        // 100,00 USD (10000 sen) x 16.250,50 = 1.625.050 rupiah
        assertEquals(Money(1_625_050), FxRules.toIdr(10_000, Currency.USD, usd))
    }

    @Test
    fun yenTanpaDesimalDikonversi() {
        // 1.000 JPY x 105,25 = 105.250 rupiah
        assertEquals(Money(105_250), FxRules.toIdr(1_000, Currency.JPY, BigDecimal("105.25")))
    }

    @Test
    fun hasilDibulatkanKeRupiah() {
        // 0,01 USD x 16.250,50 = 162,5050 rupiah, dibulatkan menjadi 163
        assertEquals(Money(163), FxRules.toIdr(1, Currency.USD, usd))
    }

    @Test
    fun rupiahKeDolarBolakBalik() {
        // 1.625.050 rupiah ke USD dengan kurs yang sama kembali ke 10.000 sen
        assertEquals(10_000L, FxRules.fromIdr(Money(1_625_050), Currency.USD, usd))
    }

    @Test
    fun kursNolTidakMembuatNominalAneh() {
        assertEquals(0L, FxRules.fromIdr(Money(1_000), Currency.USD, BigDecimal.ZERO))
    }

    @Test
    fun kursHarusPositif() {
        assertTrue(FxRules.isValidRate(usd))
        assertFalse(FxRules.isValidRate(BigDecimal.ZERO))
        assertFalse(FxRules.isValidRate(BigDecimal("-1")))
    }

    @Test
    fun kodeTakDikenalDianggapRupiah() {
        assertEquals(Currency.IDR, Currency.of("XYZ"))
        assertEquals(Currency.USD, Currency.of("USD"))
    }
}
