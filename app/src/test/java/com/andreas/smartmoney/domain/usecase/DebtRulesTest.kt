package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.domain.model.DebtUrgency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DebtRulesTest {

    @Test
    fun `bunga flat dibulatkan setengah ke atas`() {
        assertEquals(25_000L, DebtRules.totalInterest(Money(1_000_000L), 250, 1).minor)
        assertEquals(25L, DebtRules.totalInterest(Money(1_001L), 250, 1).minor)
        assertEquals(1L, DebtRules.totalInterest(Money(1_000L), 5, 1).minor)
        assertEquals(26L, DebtRules.totalInterest(Money(1_020L), 250, 1).minor)
    }

    @Test
    fun `bunga dihitung per bulan dikali jangka waktu`() {
        // 2,5% per bulan selama 3 bulan dari pokok 1.000.000 = 75.000
        assertEquals(75_000L, DebtRules.totalInterest(Money(1_000_000L), 250, 3).minor)
    }

    @Test
    fun `persentase bunga diubah ke basis poin dengan koma atau titik`() {
        assertEquals(250, DebtRules.parseInterestBps("2,5"))
        assertEquals(255, DebtRules.parseInterestBps("2.55"))
        assertEquals(0, DebtRules.parseInterestBps("0"))
        assertEquals(10_000, DebtRules.parseInterestBps("100"))
        assertNull(DebtRules.parseInterestBps("2.555"))
        assertNull(DebtRules.parseInterestBps("101"))
        assertNull(DebtRules.parseInterestBps("-1"))
        assertNull(DebtRules.parseInterestBps("abc"))
        assertNull(DebtRules.parseInterestBps(""))
    }

    @Test
    fun `cicilan tanpa bunga dibagi rata`() {
        val schedule = DebtRules.schedule(Money(1_200_000L), 0, 12, LocalDate.of(2026, 1, 15))
        assertEquals(12, schedule.installments.size)
        assertTrue(schedule.installments.all { it.amount.minor == 100_000L })
        assertEquals(LocalDate.of(2026, 12, 15), schedule.installments.last().dueDate)
    }

    @Test
    fun `cicilan terakhir menyerap selisih pembulatan`() {
        val schedule = DebtRules.schedule(Money(100L), 0, 3, LocalDate.of(2026, 1, 1))
        assertEquals(listOf(33L, 33L, 34L), schedule.installments.map { it.amount.minor })
        assertEquals(100L, schedule.installments.sumOf { it.amount.minor })
    }

    @Test
    fun `total bayar sama dengan jumlah semua cicilan`() {
        // Bunga 10% per bulan selama 10 bulan dari pokok 1.000.000 = 1.000.000
        val schedule = DebtRules.schedule(Money(1_000_000L), 1000, 10, LocalDate.of(2026, 1, 1))
        assertEquals(1_000_000L, schedule.totalInterest.minor)
        assertEquals(2_000_000L, schedule.totalPayable.minor)
        assertEquals(2_000_000L, schedule.installments.sumOf { it.amount.minor })
        assertTrue(schedule.installments.all { it.amount.minor == 200_000L })
    }

    @Test
    fun `persen dari cicilan per bulan kembali ke cicilan yang dimasukkan`() {
        val bps = DebtRules.monthlyBpsFromInstallment(Money(1_000_000L), 3, Money(358_333L))
        assertEquals(250, bps)
        val schedule = DebtRules.schedule(Money(1_000_000L), bps!!, 3, LocalDate.of(2026, 1, 1))
        assertEquals(listOf(358_333L, 358_333L, 358_334L), schedule.installments.map { it.amount.minor })
    }

    @Test
    fun `cicilan di bawah pokok dibagi jangka waktu tidak punya persen`() {
        assertNull(DebtRules.monthlyBpsFromInstallment(Money(1_000_000L), 3, Money(333_333L)))
        assertNull(DebtRules.monthlyBpsFromInstallment(Money(1_000_000L), 0, Money(358_333L)))
        assertEquals(0, DebtRules.monthlyBpsFromInstallment(Money(1_200L), 12, Money(100L)))
    }

    @Test
    fun `jumlah cicilan lunas di awal tidak boleh lebih dari jangka waktu`() {
        assertEquals(MsgKey.DEBT_PAID_COUNT_INVALID, DebtRules.validateInstallment(installment(paidCount = 13))?.key)
        assertNull(DebtRules.validateInstallment(installment(paidCount = 12)))
    }

    @Test
    fun `lunas tanpa transaksi tetap dihitung lunas`() {
        val recorded = debtOf(1L, debtRulesToday).copy(paidAt = 1L)
        assertTrue(recorded.isPaid)
        assertEquals(Money.ZERO, DebtRules.outstanding(listOf(recorded)))
    }

    @Test
    fun `jatuh tempo dipotong ke akhir bulan`() {
        val schedule = DebtRules.schedule(Money(300L), 0, 3, LocalDate.of(2027, 1, 31))
        assertEquals(LocalDate.of(2027, 2, 28), schedule.installments[1].dueDate)
        assertEquals(LocalDate.of(2027, 3, 31), schedule.installments[2].dueDate)
    }

    @Test
    fun `jatuh tempo februari tahun kabisat`() {
        val schedule = DebtRules.schedule(Money(300L), 0, 2, LocalDate.of(2028, 1, 31))
        assertEquals(LocalDate.of(2028, 2, 29), schedule.installments[1].dueDate)
    }

    @Test
    fun `validasi hutang sekali bayar`() {
        assertNull(DebtRules.validateClassic(classic()))
        assertEquals(MsgKey.DEBT_TITLE_INVALID, DebtRules.validateClassic(classic(title = "  "))?.key)
        assertEquals(MsgKey.DEBT_CREDITOR_INVALID, DebtRules.validateClassic(classic(creditor = ""))?.key)
        assertEquals(MsgKey.AMOUNT_NOT_POSITIVE, DebtRules.validateClassic(classic(amount = 0L))?.key)
        assertEquals(
            MsgKey.AMOUNT_TOO_LARGE,
            DebtRules.validateClassic(classic(amount = Money.MAX_PER_TRANSACTION + 1))?.key,
        )
    }

    @Test
    fun `validasi cicilan`() {
        assertNull(DebtRules.validateInstallment(installment()))
        assertEquals(MsgKey.DEBT_INTEREST_INVALID, DebtRules.validateInstallment(installment(bps = 10_001))?.key)
        assertEquals(MsgKey.DEBT_TENOR_INVALID, DebtRules.validateInstallment(installment(tenor = 0))?.key)
        assertEquals(MsgKey.DEBT_TENOR_INVALID, DebtRules.validateInstallment(installment(tenor = 121))?.key)
        // Total kotor lebih kecil dari tenor berarti ada cicilan Rp 0.
        assertEquals(
            MsgKey.DEBT_TENOR_INVALID,
            DebtRules.validateInstallment(installment(principal = 5L, tenor = 10))?.key,
        )
    }

    @Test
    fun `urutan pelunasan belum lunas dulu, lalu urgensi, lalu jatuh tempo`() {
        val paid = debtOf(1, LocalDate.of(2026, 1, 1), urgency = DebtUrgency.PRIMER, paid = true)
        val sekunder = debtOf(2, LocalDate.of(2026, 10, 1), urgency = DebtUrgency.SEKUNDER)
        val primerLate = debtOf(3, LocalDate.of(2026, 12, 1), urgency = DebtUrgency.PRIMER)
        val primerEarly = debtOf(4, LocalDate.of(2026, 11, 1), urgency = DebtUrgency.PRIMER)

        val order = DebtRules.paymentOrder(listOf(paid, sekunder, primerLate, primerEarly)).map { it.id }
        assertEquals(listOf(4L, 3L, 2L, 1L), order)
    }

    @Test
    fun `hutang lewat jatuh tempo hanya yang belum lunas dan sudah lewat hari ini`() {
        assertTrue(DebtRules.isOverdue(debtOf(1, debtRulesToday.minusDays(1)), debtRulesToday))
        assertFalse(DebtRules.isOverdue(debtOf(2, debtRulesToday), debtRulesToday))
        assertFalse(DebtRules.isOverdue(debtOf(3, debtRulesToday.minusDays(5), paid = true), debtRulesToday))
    }
}
