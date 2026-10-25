package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.domain.model.AdviceSeverity
import com.andreas.smartmoney.domain.model.Debt
import com.andreas.smartmoney.domain.model.DebtUrgency
import com.andreas.smartmoney.domain.model.ExpensePlan
import com.andreas.smartmoney.domain.model.ExpenseSample
import com.andreas.smartmoney.domain.model.ForecastInput
import com.andreas.smartmoney.domain.model.ForecastItemKind
import com.andreas.smartmoney.domain.model.FutureStatus
import com.andreas.smartmoney.domain.model.IncomePlan
import com.andreas.smartmoney.domain.model.MonthItemKey
import com.andreas.smartmoney.domain.model.RecurringBill
import com.andreas.smartmoney.domain.model.RecurringRule
import com.andreas.smartmoney.domain.model.TxType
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

    /** Sembilan bulan riwayat: Januari sampai September 2026. */
    private val history = (0 until 9).map { january.plusMonths(it.toLong()) }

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
    )

    private fun input(
        startBalance: Long = 0L,
        plans: List<IncomePlan> = emptyList(),
        expenses: List<ExpenseSample> = emptyList(),
        first: YearMonth? = january,
        debts: List<Debt> = emptyList(),
        incomeReceivedThisMonth: Long = 0L,
        recurringExpenses: List<RecurringRule> = emptyList(),
        expensePlans: List<ExpensePlan> = emptyList(),
        reductions: Map<MonthItemKey, Money> = emptyMap(),
    ) = ForecastInput(
        today = today,
        startBalance = Money(startBalance),
        incomePlans = plans,
        expenses = expenses,
        firstTransactionMonth = first,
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
            input(startBalance = 0L, plans = listOf(plan(6_000_000L, october, october)), expenses = constantExpense(1_000_000L)),
        )
        assertEquals(FutureStatus.READY, result.status)
        assertEquals(listOf(october), result.months.map { it.month })
        assertEquals(listOf(5_000_000L), result.months.map { it.balance.minor })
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
    fun `tanpa riwayat proyeksi hanya dari gaji dan saldo dan diberi peringatan`() {
        val result = FutureForecaster.forecast(
            input(startBalance = 500_000L, plans = listOf(plan(6_000_000L, october, december)), first = null),
        )
        assertEquals(FutureStatus.READY, result.status)
        assertEquals(listOf(6_500_000L, 12_500_000L, 18_500_000L), result.months.map { it.balance.minor })
        assertEquals(0, result.historyMonths)
        assertTrue(result.advice.any { it.msg.key == MsgKey.FUTURE_NO_HISTORY && it.severity == AdviceSeverity.WARNING })
    }

    @Test
    fun `proyeksi dimulai dari bulan ini dan pengeluaran dasar memakai rata-rata`() {
        val result = FutureForecaster.forecast(
            input(
                startBalance = 10_000_000L,
                plans = listOf(plan(6_000_000L, october, december)),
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
        assertEquals(listOf(october, november, december), result.months.map { it.month })
        assertEquals(listOf(1_000_000L, 1_000_000L, 1_000_000L), result.months.map { it.baseline.minor })
        assertEquals(listOf(15_000_000L, 20_000_000L, 25_000_000L), result.months.map { it.balance.minor })
        assertEquals(october, result.lowestBalance?.month)
        assertEquals(25_000_000L, result.endBalance?.balance?.minor)
    }

    @Test
    fun `kategori dominan diberi saran dengan persentasenya`() {
        val result = FutureForecaster.forecast(
            input(
                startBalance = 10_000_000L,
                plans = listOf(plan(6_000_000L, october, december)),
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
    fun `prediksi pengeluaran mengikuti tren riwayat dan sama untuk setiap bulan proyeksi`() {
        // Pengeluaran naik Rp 100.000 per bulan: Jan 1,0 juta, Feb 1,1 juta, ..., Sep 1,8 juta. Rata-ratanya 1,4 juta.
        // Algoritma memilih peramal yang paling tepat di riwayat ini, jadi prediksinya di atas rata-rata.
        val rising = history.mapIndexed { i, m -> ExpenseSample(m, Money(1_000_000L + 100_000L * i), 1L, "Makan") }
        val result = FutureForecaster.forecast(
            input(plans = listOf(plan(5_000_000L, october, december)), expenses = rising),
        )
        val baselines = result.months.map { it.baseline.minor }
        assertEquals(baselines.first(), baselines.last())
        assertTrue(baselines.first() in 1_401_000L..1_800_000L)
    }

    @Test
    fun `tagihan berulang yang belum dibayar bulan ini menjadi pengeluaran bulan ini saja`() {
        val listrik = rutin(300_000L, start = october, end = december)
        val base = input(
            startBalance = 10_000_000L,
            plans = listOf(plan(6_000_000L, october, december)),
            expenses = constantExpense(1_000_000L),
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
    fun `prediksi per kategori dijumlahkan dan bulan ini dikurangi yang sudah dibayar per kategori`() {
        val result = FutureForecaster.forecast(
            input(
                startBalance = 10_000_000L,
                plans = listOf(plan(6_000_000L, october, december)),
                expenses = constantExpense(1_000_000L) +
                    history.map { ExpenseSample(it, Money(400_000L), 2L, "Transport") } +
                    ExpenseSample(october, Money(200_000L), 1L, "Makan"),
            ),
        )
        val oct = result.months.first()
        // Makan: prediksi 1 juta, sudah 200 ribu, sisa 800 ribu. Transport: prediksi 400 ribu, belum ada, sisa 400 ribu.
        assertEquals(listOf("Makan", "Transport"), oct.baselineItems.map { it.name })
        assertEquals(listOf(800_000L, 400_000L), oct.baselineItems.map { it.amount.minor })
        assertEquals(Money(200_000L), oct.baselineItems.first().spent)
        assertEquals(1_200_000L, oct.baseline.minor)
        // Bulan lain memakai prediksi penuh per kategori.
        assertEquals(1_400_000L, result.months[1].baseline.minor)
    }

    @Test
    fun `rencana pengeluaran aktif mengurangi saldo dan masuk pengeluaran bulan itu`() {
        val result = FutureForecaster.forecast(
            input(
                startBalance = 10_000_000L,
                plans = listOf(plan(6_000_000L, october, december)),
                expenses = constantExpense(1_000_000L),
                expensePlans = listOf(expensePlan(2_000_000L, october, november)),
            ),
        )
        assertEquals(listOf(2_000_000L, 2_000_000L, 0L), result.months.map { it.planned.minor })
        // Okt: 10 + 6 - 1 - 2 = 13. Nov: 13 + 6 - 1 - 2 = 16. Des: 16 + 6 - 1 = 21.
        assertEquals(listOf(13_000_000L, 16_000_000L, 21_000_000L), result.months.map { it.balance.minor })
        // Pengeluaran Oktober: garis dasar 1 juta ditambah rencana 2 juta.
        assertEquals(3_000_000L, result.months.first().spending.minor)
    }

    @Test
    fun `bulan nonaktif membuat pemasukan dan rencana pengeluaran nol di bulan itu saja`() {
        val result = FutureForecaster.forecast(
            input(
                startBalance = 10_000_000L,
                plans = listOf(plan(6_000_000L, october, december, inactive = setOf(november))),
                expenses = constantExpense(1_000_000L),
                expensePlans = listOf(expensePlan(2_000_000L, october, december, inactive = setOf(november, december))),
            ),
        )
        // Bulan nonaktif tidak membuat gerbang rencana gagal: rentang rencananya tetap utuh.
        assertEquals(FutureStatus.READY, result.status)
        assertEquals(listOf(6_000_000L, 0L, 6_000_000L), result.months.map { it.income.minor })
        assertEquals(listOf(2_000_000L, 0L, 0L), result.months.map { it.planned.minor })
        // Okt: 10 + 6 - 1 - 2 = 13. Nov: 13 + 0 - 1 - 0 = 12. Des: 12 + 6 - 1 - 0 = 17.
        assertEquals(listOf(13_000_000L, 12_000_000L, 17_000_000L), result.months.map { it.balance.minor })
    }

    @Test
    fun `sisa pengeluaran bulan ini hanya selisih dari garis dasar dan yang sudah tercatat`() {
        val result = FutureForecaster.forecast(
            input(
                startBalance = 10_000_000L,
                plans = listOf(plan(6_000_000L, october, october)),
                expenses = constantExpense(1_000_000L) + ExpenseSample(october, Money(400_000L), 1L, "Makan"),
            ),
        )
        // Garis dasar 1 juta, sudah tercatat 400.000, sisanya 600.000.
        assertEquals(600_000L, result.months.single().baseline.minor)
        assertEquals(15_400_000L, result.months.single().balance.minor)
    }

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
    fun `hutang yang dinonaktifkan di satu bulan tidak masuk bulan itu saja dan tampil sebagai nonaktif`() {
        val base = input(
            startBalance = 10_000_000L,
            plans = listOf(plan(6_000_000L, october, december)),
            expenses = constantExpense(1_000_000L),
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
            expenses = constantExpense(1_000_000L),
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
            expenses = constantExpense(1_000_000L),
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
            expenses = constantExpense(1_000_000L),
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
            expenses = constantExpense(1_000_000L),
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
