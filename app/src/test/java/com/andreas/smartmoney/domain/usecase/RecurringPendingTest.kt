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
        dayOfMonth = 10,
    )

    @Test
    fun `pengingat hanya berisi bulan yang sudah jatuh tempo dan belum dibayar`() {
        val paid = (1..9).map { YearMonth.of(2026, it) }.toSet()

        val pending = RecurringRules.pending(listrik, LocalDate.of(2026, 10, 15), paid)

        assertEquals(listOf(YearMonth.of(2026, 10)), pending.map { it.period })
    }

    @Test
    fun `bulan ini belum jatuh tempo bila tanggalnya belum tiba`() {
        val pending = RecurringRules.pending(listrik, LocalDate.of(2026, 10, 5), paid = emptySet())

        assertEquals((1..9).map { YearMonth.of(2026, it) }, pending.map { it.period })
    }

    @Test
    fun `tagihan yang sudah dibayar tidak muncul lagi walaupun lewat jatuh tempo`() {
        val pending = RecurringRules.pending(listrik, LocalDate.of(2026, 3, 20), paid = setOf(YearMonth.of(2026, 2)))

        assertEquals(listOf(YearMonth.of(2026, 1), YearMonth.of(2026, 3)), pending.map { it.period })
    }
}
