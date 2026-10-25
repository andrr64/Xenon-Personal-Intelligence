package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.domain.model.AdviceSeverity
import com.andreas.smartmoney.domain.model.ExpenseSample
import com.andreas.smartmoney.domain.model.FutureStatus
import com.andreas.smartmoney.domain.model.RecurringBill
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

class FutureForecasterTest {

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
}
