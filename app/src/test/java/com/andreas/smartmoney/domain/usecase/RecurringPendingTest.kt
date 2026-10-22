package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.domain.model.RecurringRule
import com.andreas.smartmoney.domain.model.TxType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class RecurringPendingTest {
    private val listrik = RecurringRule(
        id = 1L,
        type = TxType.EXPENSE,
        title = "Listrik",
        amount = Money(250_000L),
        walletId = 1L,
        categoryId = 10L,
        startMonth = YearMonth.of(2026, 1),
        endMonth = YearMonth.of(2026, 12),
    )

    @Test
    fun `pengingat hanya berisi bulan yang sudah tiba dan belum dibayar`() {
        val paid = (1..9).map { YearMonth.of(2026, it) }.toSet()

        val pending = RecurringRules.pending(listrik, LocalDate.of(2026, 10, 15), paid)

        assertEquals(listOf(YearMonth.of(2026, 10)), pending)
    }

    @Test
    fun `bulan ini sudah tiba sejak tanggal 1 walaupun tanggal belum lanjut`() {
        val pending = RecurringRules.pending(listrik, LocalDate.of(2026, 10, 1), paid = (1..9).map { YearMonth.of(2026, it) }.toSet())

        assertEquals(listOf(YearMonth.of(2026, 10)), pending)
    }

    @Test
    fun `tagihan yang sudah dibayar tidak muncul lagi walaupun sudah lewat`() {
        val pending = RecurringRules.pending(listrik, LocalDate.of(2026, 3, 20), paid = setOf(YearMonth.of(2026, 2)))

        assertEquals(listOf(YearMonth.of(2026, 1), YearMonth.of(2026, 3)), pending)
    }
}
