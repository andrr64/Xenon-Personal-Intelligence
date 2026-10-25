package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.domain.model.AdviceSeverity
import com.andreas.smartmoney.domain.model.Debt
import com.andreas.smartmoney.domain.model.DebtUrgency
import com.andreas.smartmoney.domain.model.RecurringBill
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class FutureForecasterRulesTest {

    @Test
    fun `pemasukan bulan ini yang sudah tercatat tidak dihitung dua kali`() {
        val result = FutureForecaster.forecast(
            input(
                startBalance = 10_000_000L,
                plans = listOf(plan(6_000_000L, october, october)),
                expenses = constantExpense(1_000_000L),
                incomeReceivedThisMonth = 6_000_000L,
            ),
        )
        assertEquals(0L, result.months.single().income.minor)
        assertEquals(9_000_000L, result.months.single().balance.minor)
    }

    @Test
    fun `hutang lewat jatuh tempo dan jatuh tempo bulan ini masuk bulan ini, hutang bulan depan tetap di tempatnya`() {
        val result = FutureForecaster.forecast(
            input(
                startBalance = 10_000_000L,
                plans = listOf(plan(6_000_000L, october, december)),
                expenses = constantExpense(1_000_000L),
                debts = listOf(
                    debt(1, LocalDate.of(2026, 10, 10), 2_000_000L),
                    debt(2, LocalDate.of(2026, 12, 5), 1_000_000L),
                ),
            ),
        )
        assertEquals(listOf(2_000_000L, 0L, 1_000_000L), result.months.map { it.debt.minor })
        // Bulan pertama memuat tunggakan (id 1), bulan ketiga memuat hutang Desember (id 2).
        assertEquals(listOf(1L), result.months[0].debts.map { it.id })
        assertTrue(result.months[1].debts.isEmpty())
        assertEquals(listOf(2L), result.months[2].debts.map { it.id })
        assertEquals(listOf(13_000_000L, 18_000_000L, 22_000_000L), result.months.map { it.balance.minor })

        val overdue = result.advice.single { it.msg.key == MsgKey.FUTURE_DEBT_OVERDUE }
        assertEquals(AdviceSeverity.CRITICAL, overdue.severity)
        assertEquals(1, overdue.msg.args[0])

        // 2 juta dari 6 juta pemasukan = 33 persen, di atas batas waspada 30 persen.
        val ratio = result.advice.single { it.msg.key == MsgKey.FUTURE_DEBT_RATIO_WARNING }
        assertEquals(33L, ratio.msg.args[1])
        assertEquals(AdviceSeverity.CRITICAL, result.advice.first().severity)
    }

    @Test
    fun `saldo minus diberi peringatan kritis dan saran diurutkan dari yang paling berat`() {
        val result = FutureForecaster.forecast(
            input(
                startBalance = 1_000_000L,
                plans = listOf(plan(2_000_000L, october, november)),
                expenses = constantExpense(1_000_000L),
                debts = listOf(debt(1, LocalDate.of(2026, 11, 20), 5_000_000L)),
            ),
        )
        // Okt: 1 juta + 2 juta - 1 juta = 2 juta. Nov: 2 juta + 2 juta - 1 juta - 5 juta = -2 juta.
        assertEquals(-2_000_000L, result.months.last().balance.minor)
        val negative = result.advice.first()
        assertEquals(MsgKey.FUTURE_NEGATIVE_BALANCE, negative.msg.key)
        assertEquals(AdviceSeverity.CRITICAL, negative.severity)
        assertTrue(result.advice.any { it.msg.key == MsgKey.FUTURE_DEBT_RATIO_CRITICAL })
        assertTrue(result.advice.any { it.msg.key == MsgKey.FUTURE_SAVINGS_NEGATIVE })
        assertTrue(result.advice.any { it.msg.key == MsgKey.FUTURE_EMERGENCY_LOW })
    }

    @Test
    fun `tabungan di bawah 20 persen diberi peringatan dengan persentase`() {
        // Bulan ini saja: pemasukan 6 juta, pengeluaran 1 juta, cicilan 4,5 juta: sisa 0,5 juta atau 8 persen.
        val result = FutureForecaster.forecast(
            input(
                plans = listOf(plan(6_000_000L, october, october)),
                expenses = constantExpense(1_000_000L),
                debts = listOf(debt(1, LocalDate.of(2026, 10, 20), 4_500_000L)),
            ),
        )
        val low = result.advice.single { it.msg.key == MsgKey.FUTURE_SAVINGS_LOW }
        assertEquals(8L, low.msg.args[0])
        assertEquals(20L, low.msg.args[1])
    }

    @Test
    fun `pengeluaran rutin dijadwalkan tiap bulan dan kejadian yang sudah tercatat tidak dihitung lagi`() {
        val result = FutureForecaster.forecast(
            input(
                startBalance = 10_000_000L,
                plans = listOf(plan(6_000_000L, october, december)),
                expenses = constantExpense(1_000_000L),
                // Tagihan Oktober sudah dibayar dan sudah ada di saldo sekarang, jadi tidak dihitung lagi.
                recurringExpenses = listOf(rutin(500_000L, october, december)),
            ),
        )
        assertEquals(listOf(0L, 500_000L, 500_000L), result.months.map { it.fixedOut.minor })
        // Okt: 10 + 6 - 1. Nov: + 6 - 1 - 0,5. Des: + 6 - 1 - 0,5.
        assertEquals(listOf(15_000_000L, 19_500_000L, 24_000_000L), result.months.map { it.balance.minor })
        // Selisih November: 6 juta pemasukan dikurangi 1 juta dasar dan 0,5 juta rutin.
        assertEquals(4_500_000L, result.months[1].net.minor)
    }

    @Test
    fun `tagihan bulan ini yang belum dibayar masuk pengeluaran bulan ini`() {
        val listrik = rutin(500_000L, october, december)
        val base = input(
            startBalance = 10_000_000L,
            plans = listOf(plan(6_000_000L, october, december)),
            expenses = constantExpense(1_000_000L),
            recurringExpenses = listOf(listrik),
        )
        val result = FutureForecaster.forecast(
            base.copy(unpaidRecurring = listOf(RecurringBill(listrik, october))),
        )
        assertEquals(500_000L, result.months.first().fixedOut.minor)
        assertEquals(14_500_000L, result.months.first().balance.minor)
    }

    @Test
    fun `rincian rutin per bulan dan perkiraan pengeluaran dari bulan lalu`() {
        val result = FutureForecaster.forecast(
            input(
                startBalance = 10_000_000L,
                plans = listOf(plan(6_000_000L, october, december)),
                expenses = constantExpense(1_000_000L),
                recurringExpenses = listOf(rutin(500_000L, october, december)),
            ),
        )
        // Oktober: tidak ada tagihan tertunda di input ini, jadi tidak ada rincian rutin untuk bulan ini.
        assertTrue(result.months[0].fixedItems.isEmpty())
        assertEquals(listOf("Listrik"), result.months[1].fixedItems.map { it.title })
        assertEquals(500_000L, result.months[1].fixedItems.single().amount.minor)
        // Perkiraan pengeluaran bulan ini sama dengan pengeluaran September: 1 juta, tanpa rutin.
        assertEquals(Money(1_000_000L), result.lastMonthSpend)
    }

    @Test
    fun `hutang di luar bulan B tidak masuk proyeksi`() {
        val debts = listOf(
            debt(1, LocalDate.of(2026, 11, 1), 100L),
            debt(2, LocalDate.of(2027, 6, 1), 200L),
            Debt(
                id = 3,
                planId = null,
                installmentNo = null,
                title = "lunas",
                description = "",
                creditor = "x",
                urgency = DebtUrgency.PRIMER,
                amount = Money(300L),
                dueDate = LocalDate.of(2026, 11, 1),
                paidAt = 1L,
            ),
        )
        val buckets = FutureForecaster.debtsByMonth(debts, YearMonth.of(2026, 10), december)
        assertEquals(mapOf(november to 100L), buckets)
        assertNull(buckets[YearMonth.of(2027, 6)])
        assertFalse(buckets.containsKey(YearMonth.of(2027, 6)))
    }
}
