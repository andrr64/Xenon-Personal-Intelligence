package com.andreas.xenon.domain.usecase.future

import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.domain.model.AdviceSeverity
import com.andreas.xenon.domain.model.Debt
import com.andreas.xenon.domain.model.DebtUrgency
import com.andreas.xenon.domain.model.ExpensePlan
import com.andreas.xenon.domain.model.ForecastInput
import com.andreas.xenon.domain.model.ForecastItemKind
import com.andreas.xenon.domain.model.FutureStatus
import com.andreas.xenon.domain.model.IncomePlan
import com.andreas.xenon.domain.model.MonthItemKey
import com.andreas.xenon.domain.model.RecurringBill
import com.andreas.xenon.domain.model.RecurringRule
import com.andreas.xenon.domain.model.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class FutureForecasterTest {
    // Hari ini 15 Okt 2026: bulan ini Oktober, proyeksi dimulai dari Oktober.
    private val today = LocalDate.of(2026, 10, 15)
    private val october = YearMonth.of(2026, 10)
    private val november = YearMonth.of(2026, 11)
    private val december = YearMonth.of(2026, 12)
    private val january = YearMonth.of(2026, 1)
    private val september = YearMonth.of(2026, 9)

    private fun plan(amount: Long, start: YearMonth, end: YearMonth, inactive: Set<YearMonth> = emptySet()) =
        IncomePlan(
            id = 1L,
            label = "Gaji",
            amount = Money(amount),
            startMonth = start,
            endMonth = end,
            inactiveMonths = inactive,
        )

    private fun expensePlan(amount: Long, start: YearMonth, end: YearMonth, inactive: Set<YearMonth> = emptySet()) =
        ExpensePlan(
            id = 2L,
            label = "Iuran",
            amount = Money(amount),
            startMonth = start,
            endMonth = end,
            inactiveMonths = inactive,
        )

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
    )

    private fun input(
        startBalance: Long = 0L,
        plans: List<IncomePlan> = emptyList(),
        debts: List<Debt> = emptyList(),
        incomeReceivedThisMonth: Long = 0L,
        recurringExpenses: List<RecurringRule> = emptyList(),
        expensePlans: List<ExpensePlan> = emptyList(),
        reductions: Map<MonthItemKey, Money> = emptyMap(),
    ) = ForecastInput(
        today = today,
        startBalance = Money(startBalance),
        incomePlans = plans,
        unpaidDebts = debts,
        incomeReceivedThisMonth = Money(incomeReceivedThisMonth),
        recurringExpenses = recurringExpenses,
        expensePlans = expensePlans,
        reductions = reductions,
    )

    private fun rutin(amount: Long, start: YearMonth, end: YearMonth) = RecurringRule(
        id = 7L,
        type = TxType.EXPENSE,
        title = "Listrik",
        amount = Money(amount),
        walletId = 1L,
        categoryId = 2L,
        startMonth = start,
        endMonth = end,
    )

    @Test
    fun `tanpa rencana gaji status perlu rencana dan bulan kosong pertama adalah bulan ini`() {
        val result = FutureForecaster.forecast(input())
        assertEquals(FutureStatus.NEEDS_PLAN, result.status)
        assertEquals(october, result.firstUncovered)
    }

    @Test
    fun `rencana yang berakhir sebelum bulan ini membuat future kedaluwarsa`() {
        val result = FutureForecaster.forecast(input(plans = listOf(plan(6_000_000L, january, september))))
        assertEquals(FutureStatus.EXPIRED, result.status)
    }

    @Test
    fun `rencana yang berakhir bulan ini tetap berlaku dan proyeksinya hanya bulan ini`() {
        val result = FutureForecaster.forecast(
            input(startBalance = 0L, plans = listOf(plan(6_000_000L, october, october))),
        )
        assertEquals(FutureStatus.READY, result.status)
        assertEquals(listOf(october), result.months.map { it.month })
        assertEquals(listOf(6_000_000L), result.months.map { it.balance.minor })
    }

    @Test
    fun `celah di tengah rencana menunjuk bulan pertama yang kosong`() {
        val plans = listOf(
            plan(6_000_000L, october, october),
            plan(6_000_000L, YearMonth.of(2027, 1), YearMonth.of(2027, 3)),
        )
        val result = FutureForecaster.forecast(input(plans = plans))
        assertEquals(FutureStatus.NEEDS_PLAN, result.status)
        assertEquals(november, result.firstUncovered)
        assertEquals(YearMonth.of(2027, 3), result.horizonEnd)
    }

    @Test
    fun `proyeksi dimulai dari bulan ini dan tanpa prediksi pengeluaran hanya dari gaji dan saldo`() {
        val result = FutureForecaster.forecast(
            input(startBalance = 500_000L, plans = listOf(plan(6_000_000L, october, december))),
        )
        assertEquals(FutureStatus.READY, result.status)
        assertEquals(listOf(october, november, december), result.months.map { it.month })
        assertEquals(listOf(6_500_000L, 12_500_000L, 18_500_000L), result.months.map { it.balance.minor })
        assertEquals(listOf(0L, 0L, 0L), result.months.map { it.spending.minor })
        assertEquals(october, result.lowestBalance?.month)
        assertEquals(18_500_000L, result.endBalance?.balance?.minor)
    }

    @Test
    fun `tagihan berulang yang belum dibayar bulan ini menjadi pengeluaran bulan ini saja`() {
        val listrik = rutin(300_000L, start = october, end = december)
        val base = input(
            startBalance = 10_000_000L,
            plans = listOf(plan(6_000_000L, october, december)),
        )
        val without = FutureForecaster.forecast(base)
        val with = FutureForecaster.forecast(
            base.copy(unpaidRecurring = listOf(RecurringBill(listrik, october))),
        )
        assertEquals(300_000L, with.months.first().fixedOut.minor)
        assertEquals(without.months.first().balance.minor - 300_000L, with.months.first().balance.minor)
        // Saldo bersifat kumulatif, jadi selisihnya ikut ke bulan depan. Tapi tagihan itu tidak muncul lagi di sana.
        assertEquals(0L, with.months[1].fixedOut.minor)
        assertEquals(without.months[1].balance.minor - 300_000L, with.months[1].balance.minor)
    }

    @Test
    fun `rencana pengeluaran aktif mengurangi saldo dan masuk pengeluaran bulan itu`() {
        val result = FutureForecaster.forecast(
            input(
                startBalance = 10_000_000L,
                plans = listOf(plan(6_000_000L, october, december)),
                expensePlans = listOf(expensePlan(2_000_000L, october, november)),
            ),
        )
        assertEquals(listOf(2_000_000L, 2_000_000L, 0L), result.months.map { it.planned.minor })
        // Okt: 10 + 6 - 2 = 14. Nov: 14 + 6 - 2 = 18. Des: 18 + 6 = 24.
        assertEquals(listOf(14_000_000L, 18_000_000L, 24_000_000L), result.months.map { it.balance.minor })
        // Pengeluaran Oktober hanya rencana 2 juta.
        assertEquals(2_000_000L, result.months.first().spending.minor)
    }

    @Test
    fun `bulan nonaktif membuat pemasukan dan rencana pengeluaran nol di bulan itu saja`() {
        val result = FutureForecaster.forecast(
            input(
                startBalance = 10_000_000L,
                plans = listOf(plan(6_000_000L, october, december, inactive = setOf(november))),
                expensePlans = listOf(expensePlan(2_000_000L, october, december, inactive = setOf(november, december))),
            ),
        )
        // Bulan nonaktif tidak membuat gerbang rencana gagal: rentang rencananya tetap utuh.
        assertEquals(FutureStatus.READY, result.status)
        assertEquals(listOf(6_000_000L, 0L, 6_000_000L), result.months.map { it.income.minor })
        assertEquals(listOf(2_000_000L, 0L, 0L), result.months.map { it.planned.minor })
        // Okt: 10 + 6 - 2 = 14. Nov: 14 + 0 - 0 = 14. Des: 14 + 6 - 0 = 20.
        assertEquals(listOf(14_000_000L, 14_000_000L, 20_000_000L), result.months.map { it.balance.minor })
    }

    @Test
    fun `pemasukan bulan ini yang sudah tercatat tidak dihitung dua kali`() {
        val result = FutureForecaster.forecast(
            input(
                startBalance = 10_000_000L,
                plans = listOf(plan(6_000_000L, october, october)),
                incomeReceivedThisMonth = 6_000_000L,
            ),
        )
        assertEquals(0L, result.months.single().income.minor)
        assertEquals(10_000_000L, result.months.single().balance.minor)
    }

    @Test
    fun `hutang lewat jatuh tempo dan jatuh tempo bulan ini masuk bulan ini, hutang bulan depan tetap di tempatnya`() {
        val result = FutureForecaster.forecast(
            input(
                startBalance = 10_000_000L,
                plans = listOf(plan(6_000_000L, october, december)),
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
        assertEquals(listOf(14_000_000L, 20_000_000L, 25_000_000L), result.months.map { it.balance.minor })

        val overdue = result.advice.single { it.msg.key == MsgKey.FUTURE_DEBT_OVERDUE }
        assertEquals(AdviceSeverity.CRITICAL, overdue.severity)
        assertEquals(1, overdue.msg.args[0])

        // 2 juta dari 6 juta pemasukan = 33 persen, di atas batas waspada 30 persen.
        val ratio = result.advice.single { it.msg.key == MsgKey.FUTURE_DEBT_RATIO_WARNING }
        assertEquals(33L, ratio.msg.args[1])
        assertEquals(AdviceSeverity.CRITICAL, result.advice.first().severity)
    }

    @Test
    fun `hutang yang dinonaktifkan di satu bulan tidak masuk bulan itu saja dan tampil sebagai nonaktif`() {
        val base = input(
            startBalance = 10_000_000L,
            plans = listOf(plan(6_000_000L, october, december)),
            debts = listOf(
                debt(1, LocalDate.of(2026, 10, 10), 2_000_000L),
                debt(2, LocalDate.of(2026, 12, 5), 1_000_000L),
            ),
        )
        val without = FutureForecaster.forecast(base)
        val with = FutureForecaster.forecast(base.copy(offDebtMonths = setOf(2L to december)))
        // Desember: hutang id 2 nonaktif, jadi tidak lagi jadi pengeluaran dan saldonya naik 1 juta.
        assertEquals(0L, with.months[2].debt.minor)
        assertTrue(with.months[2].debts.isEmpty())
        assertEquals(listOf(2L), with.months[2].offDebts.map { it.id })
        assertEquals(without.months[2].balance.minor + 1_000_000L, with.months[2].balance.minor)
        // Bulan lain tidak berubah: tunggakan Oktober tetap aktif dan tidak ada yang nonaktif di sana.
        assertEquals(listOf(1L), with.months[0].debts.map { it.id })
        assertTrue(with.months[0].offDebts.isEmpty())
        assertEquals(without.months[0].balance.minor, with.months[0].balance.minor)
    }

    @Test
    fun `pengurangan hutang di satu bulan hanya mengurangi bulan itu dan tidak mengubah hutangnya`() {
        val base = input(
            startBalance = 10_000_000L,
            plans = listOf(plan(6_000_000L, october, december)),
            debts = listOf(debt(2, LocalDate.of(2026, 12, 5), 1_000_000L)),
        )
        val without = FutureForecaster.forecast(base)
        val with = FutureForecaster.forecast(
            base.copy(reductions = mapOf(MonthItemKey(ForecastItemKind.DEBT, 2L, december) to Money(400_000L))),
        )
        // Desember: sisa hutang 1 juta dikurangi 400 ribu, jadi 600 ribu. Hutangnya sendiri tetap 1 juta.
        assertEquals(600_000L, with.months[2].debt.minor)
        assertEquals(1_000_000L, with.months[2].debts.single().remaining.minor)
        assertEquals(without.months[2].balance.minor + 400_000L, with.months[2].balance.minor)
        // November tidak punya pengurangan, jadi saldonya sama dengan tanpa pengurangan.
        assertEquals(without.months[1].balance.minor, with.months[1].balance.minor)
    }

    @Test
    fun `pengurangan rencana pemasukan dan pengeluaran hanya berlaku di bulan itu`() {
        val base = input(
            startBalance = 10_000_000L,
            plans = listOf(plan(6_000_000L, october, december)),
            expensePlans = listOf(expensePlan(500_000L, october, december)),
        )
        val without = FutureForecaster.forecast(base)
        val with = FutureForecaster.forecast(
            base.copy(
                reductions = mapOf(
                    MonthItemKey(ForecastItemKind.INCOME_PLAN, 1L, november) to Money(1_000_000L),
                    MonthItemKey(ForecastItemKind.EXPENSE_PLAN, 2L, november) to Money(200_000L),
                ),
            ),
        )
        // November: pemasukan turun 1 juta, rencana turun 200 ribu. Selisih bersihnya saldo turun 800 ribu.
        assertEquals(5_000_000L, with.months[1].income.minor)
        assertEquals(300_000L, with.months[1].planned.minor)
        assertEquals(without.months[1].balance.minor - 800_000L, with.months[1].balance.minor)
        // Oktober tidak berubah. Desember tetap memakai rencana penuh 500 ribu.
        assertEquals(without.months[0].balance.minor, with.months[0].balance.minor)
        assertEquals(500_000L, with.months[2].planned.minor)
        assertEquals(6_000_000L, with.months[2].income.minor)
    }

    @Test
    fun `pengurangan lebih besar dari nominal membuat item nol di bulan itu dan tidak negatif`() {
        val base = input(
            startBalance = 10_000_000L,
            plans = listOf(plan(6_000_000L, october, december)),
            debts = listOf(debt(2, LocalDate.of(2026, 12, 5), 1_000_000L)),
        )
        val with = FutureForecaster.forecast(
            base.copy(reductions = mapOf(MonthItemKey(ForecastItemKind.DEBT, 2L, december) to Money(5_000_000L))),
        )
        assertEquals(0L, with.months[2].debt.minor)
    }

    @Test
    fun `pemasukan berulang tidak ikut dikurangi walau id-nya sama dengan rencana`() {
        // Pemasukan berulang memakai id aturan yang bisa sama dengan id rencana. Pengurangan rencana tidak boleh mengenainya.
        val base = input(
            startBalance = 10_000_000L,
            plans = listOf(plan(6_000_000L, october, december).copy(recurring = true)),
        )
        val with = FutureForecaster.forecast(
            base.copy(reductions = mapOf(MonthItemKey(ForecastItemKind.INCOME_PLAN, 1L, november) to Money(1_000_000L))),
        )
        assertEquals(6_000_000L, with.months[1].income.minor)
    }

    @Test
    fun `saldo minus diberi peringatan kritis dan saran diurutkan dari yang paling berat`() {
        val result = FutureForecaster.forecast(
            input(
                startBalance = 1_000_000L,
                plans = listOf(plan(2_000_000L, october, november)),
                debts = listOf(debt(1, LocalDate.of(2026, 11, 20), 7_000_000L)),
            ),
        )
        // Okt: 1 juta + 2 juta = 3 juta. Nov: 3 juta + 2 juta - 7 juta = -2 juta.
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
        // Bulan ini saja: pemasukan 6 juta, cicilan 5,5 juta: sisa 0,5 juta atau 8 persen.
        val result = FutureForecaster.forecast(
            input(
                plans = listOf(plan(6_000_000L, october, october)),
                debts = listOf(debt(1, LocalDate.of(2026, 10, 20), 5_500_000L)),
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
                // Tagihan Oktober sudah dibayar dan sudah ada di saldo sekarang, jadi tidak dihitung lagi.
                recurringExpenses = listOf(rutin(500_000L, october, december)),
            ),
        )
        assertEquals(listOf(0L, 500_000L, 500_000L), result.months.map { it.fixedOut.minor })
        // Okt: 10 + 6. Nov: + 6 - 0,5. Des: + 6 - 0,5.
        assertEquals(listOf(16_000_000L, 21_500_000L, 27_000_000L), result.months.map { it.balance.minor })
        // Selisih November: 6 juta pemasukan dikurangi 0,5 juta rutin.
        assertEquals(5_500_000L, result.months[1].net.minor)
    }

    @Test
    fun `tagihan bulan ini yang belum dibayar masuk pengeluaran bulan ini`() {
        val listrik = rutin(500_000L, october, december)
        val base = input(
            startBalance = 10_000_000L,
            plans = listOf(plan(6_000_000L, october, december)),
            recurringExpenses = listOf(listrik),
        )
        val result = FutureForecaster.forecast(
            base.copy(unpaidRecurring = listOf(RecurringBill(listrik, october))),
        )
        assertEquals(500_000L, result.months.first().fixedOut.minor)
        assertEquals(15_500_000L, result.months.first().balance.minor)
    }

    @Test
    fun `rincian rutin per bulan`() {
        val result = FutureForecaster.forecast(
            input(
                startBalance = 10_000_000L,
                plans = listOf(plan(6_000_000L, october, december)),
                recurringExpenses = listOf(rutin(500_000L, october, december)),
            ),
        )
        // Oktober: tidak ada tagihan tertunda di input ini, jadi tidak ada rincian rutin untuk bulan ini.
        assertTrue(result.months[0].fixedItems.isEmpty())
        assertEquals(listOf("Listrik"), result.months[1].fixedItems.map { it.title })
        assertEquals(500_000L, result.months[1].fixedItems.single().amount.minor)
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
