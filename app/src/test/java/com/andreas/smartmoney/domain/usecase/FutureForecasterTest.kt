package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.domain.model.AdviceSeverity
import com.andreas.smartmoney.domain.model.Debt
import com.andreas.smartmoney.domain.model.DebtUrgency
import com.andreas.smartmoney.domain.model.ExpenseSample
import com.andreas.smartmoney.domain.model.ForecastInput
import com.andreas.smartmoney.domain.model.FutureStatus
import com.andreas.smartmoney.domain.model.IncomePlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class FutureForecasterTest {
    // Hari ini 15 Okt 2026: bulan ini Oktober, bulan depan November.
    private val today = LocalDate.of(2026, 10, 15)
    private val november = YearMonth.of(2026, 11)
    private val december = YearMonth.of(2026, 12)
    private val january = YearMonth.of(2026, 1)

    /** Sembilan bulan riwayat: Januari sampai September 2026. */
    private val history = (0 until 9).map { january.plusMonths(it.toLong()) }

    private fun plan(amount: Long, start: YearMonth, end: YearMonth) =
        IncomePlan(id = 1L, label = "Gaji", amount = Money(amount), startMonth = start, endMonth = end)

    private fun constantExpense(amount: Long, category: String? = "Makan") =
        history.map { ExpenseSample(it, Money(amount), 1L, category) }

    private fun debt(id: Long, due: LocalDate, amount: Long) = Debt(
        id = id,
        planId = null,
        installmentNo = null,
        title = "h$id",
        description = "",
        creditor = "Kreditur",
        urgency = DebtUrgency.SEKUNDER,
        amount = Money(amount),
        dueDate = due,
        paidAt = null,
        paymentTransactionId = null,
    )

    private fun input(
        startBalance: Long = 0L,
        plans: List<IncomePlan> = emptyList(),
        expenses: List<ExpenseSample> = emptyList(),
        first: YearMonth? = january,
        debts: List<Debt> = emptyList(),
    ) = ForecastInput(
        today = today,
        startBalance = Money(startBalance),
        incomePlans = plans,
        expenses = expenses,
        firstTransactionMonth = first,
        unpaidDebts = debts,
    )

    @Test
    fun `tanpa rencana gaji status perlu rencana dan bulan kosong pertama adalah bulan depan`() {
        val result = FutureForecaster.forecast(input())
        assertEquals(FutureStatus.NEEDS_PLAN, result.status)
        assertEquals(november, result.firstUncovered)
    }

    @Test
    fun `rencana yang berakhir bulan ini membuat future kedaluwarsa`() {
        val result = FutureForecaster.forecast(input(plans = listOf(plan(6_000_000L, january, YearMonth.of(2026, 10)))))
        assertEquals(FutureStatus.EXPIRED, result.status)
    }

    @Test
    fun `celah di tengah rencana menunjuk bulan pertama yang kosong`() {
        val plans = listOf(
            plan(6_000_000L, november, november),
            plan(6_000_000L, YearMonth.of(2027, 1), YearMonth.of(2027, 3)),
        )
        val result = FutureForecaster.forecast(input(plans = plans))
        assertEquals(FutureStatus.NEEDS_PLAN, result.status)
        assertEquals(december, result.firstUncovered)
        assertEquals(YearMonth.of(2027, 3), result.horizonEnd)
    }

    @Test
    fun `tanpa riwayat proyeksi hanya dari gaji dan saldo dan diberi peringatan`() {
        val result = FutureForecaster.forecast(
            input(startBalance = 500_000L, plans = listOf(plan(6_000_000L, november, december)), first = null),
        )
        assertEquals(FutureStatus.READY, result.status)
        assertEquals(listOf(6_500_000L, 12_500_000L), result.months.map { it.balance.minor })
        assertEquals(0, result.historyMonths)
        assertTrue(result.advice.any { it.msg.key == MsgKey.FUTURE_NO_HISTORY && it.severity == AdviceSeverity.WARNING })
    }

    @Test
    fun `pengeluaran dasar memakai median dan saldo akhir benar`() {
        val result = FutureForecaster.forecast(
            input(
                startBalance = 10_000_000L,
                plans = listOf(plan(6_000_000L, november, december)),
                expenses = history.flatMap { m ->
                    listOf(
                        ExpenseSample(m, Money(700_000L), 1L, "Makan"),
                        ExpenseSample(m, Money(300_000L), 2L, "Transport"),
                    )
                },
            ),
        )
        assertEquals(FutureStatus.READY, result.status)
        assertEquals(9, result.historyMonths)
        assertEquals(listOf(1_000_000L, 1_000_000L), result.months.map { it.baseline.minor })
        assertEquals(listOf(15_000_000L, 20_000_000L), result.months.map { it.balance.minor })
        assertEquals(november, result.lowestBalance?.month)
        assertEquals(20_000_000L, result.endBalance?.balance?.minor)
    }

    @Test
    fun `kategori dominan diberi saran dengan persentasenya`() {
        val result = FutureForecaster.forecast(
            input(
                startBalance = 10_000_000L,
                plans = listOf(plan(6_000_000L, november, december)),
                expenses = history.flatMap { m ->
                    listOf(
                        ExpenseSample(m, Money(700_000L), 1L, "Makan"),
                        ExpenseSample(m, Money(300_000L), 2L, "Transport"),
                    )
                },
            ),
        )
        val top = result.advice.single { it.msg.key == MsgKey.FUTURE_TOP_CATEGORY }
        assertEquals("Makan", top.msg.args[0])
        assertEquals(70L, top.msg.args[1])
    }

    @Test
    fun `tren theil sen dipakai bila riwayat cukup panjang`() {
        // Pengeluaran naik Rp 100.000 per bulan: Jan 1,0 juta, Feb 1,1 juta, ..., Sep 1,8 juta.
        val rising = history.mapIndexed { i, m -> ExpenseSample(m, Money(1_000_000L + 100_000L * i), 1L, "Makan") }
        val result = FutureForecaster.forecast(
            input(plans = listOf(plan(5_000_000L, november, december)), expenses = rising),
        )
        // Bulan ke-1 (Nov) berindeks n + 1 = 10: 1,0 juta + 100.000 × 10 = 2,0 juta.
        // Bulan ke-2 (Des) berindeks 11: 2,1 juta.
        assertEquals(listOf(2_000_000L, 2_100_000L), result.months.map { it.baseline.minor })
    }

    @Test
    fun `hutang lewat jatuh tempo masuk bulan depan dan memicu peringatan rasio`() {
        val result = FutureForecaster.forecast(
            input(
                startBalance = 10_000_000L,
                plans = listOf(plan(6_000_000L, november, december)),
                expenses = constantExpense(1_000_000L),
                debts = listOf(
                    debt(1, LocalDate.of(2026, 10, 10), 2_000_000L),
                    debt(2, LocalDate.of(2026, 12, 5), 1_000_000L),
                ),
            ),
        )
        assertEquals(listOf(2_000_000L, 1_000_000L), result.months.map { it.debt.minor })
        // Bulan pertama memuat tunggakan (id 1), bulan kedua memuat hutang Desember (id 2).
        assertEquals(listOf(1L), result.months[0].debts.map { it.id })
        assertEquals(listOf(2L), result.months[1].debts.map { it.id })
        assertEquals(listOf(13_000_000L, 17_000_000L), result.months.map { it.balance.minor })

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
                plans = listOf(plan(2_000_000L, november, november)),
                expenses = constantExpense(1_000_000L),
                debts = listOf(debt(1, LocalDate.of(2026, 11, 20), 5_000_000L)),
            ),
        )
        assertEquals(-3_000_000L, result.months.single().balance.minor)
        val negative = result.advice.first()
        assertEquals(MsgKey.FUTURE_NEGATIVE_BALANCE, negative.msg.key)
        assertEquals(AdviceSeverity.CRITICAL, negative.severity)
        assertTrue(result.advice.any { it.msg.key == MsgKey.FUTURE_DEBT_RATIO_CRITICAL })
        assertTrue(result.advice.any { it.msg.key == MsgKey.FUTURE_SAVINGS_NEGATIVE })
        assertTrue(result.advice.any { it.msg.key == MsgKey.FUTURE_EMERGENCY_LOW })
    }

    @Test
    fun `tabungan di bawah 20 persen diberi peringatan dengan persentase`() {
        // Pemasukan 6 juta, pengeluaran 1 juta, cicilan 4,5 juta: sisa 0,5 juta atau 8 persen.
        val result = FutureForecaster.forecast(
            input(
                plans = listOf(plan(6_000_000L, november, november)),
                expenses = constantExpense(1_000_000L),
                debts = listOf(debt(1, LocalDate.of(2026, 11, 20), 4_500_000L)),
            ),
        )
        val low = result.advice.single { it.msg.key == MsgKey.FUTURE_SAVINGS_LOW }
        assertEquals(8L, low.msg.args[0])
        assertEquals(20L, low.msg.args[1])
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
                paymentTransactionId = 9L,
            ),
        )
        val buckets = FutureForecaster.debtsByMonth(debts, YearMonth.of(2026, 10), december)
        assertEquals(mapOf(november to 100L), buckets)
        assertNull(buckets[YearMonth.of(2027, 6)])
        assertFalse(buckets.containsKey(YearMonth.of(2027, 6)))
    }
}
