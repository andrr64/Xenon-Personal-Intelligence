package com.andreas.xenon.domain.usecase.debt

import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.domain.model.ClassicDebtDraft
import com.andreas.xenon.domain.model.CustomInstallmentEntry
import com.andreas.xenon.domain.model.CustomSchedulePlanDraft
import com.andreas.xenon.domain.model.Debt
import com.andreas.xenon.domain.model.DebtEditDraft
import com.andreas.xenon.domain.model.DebtUrgency
import com.andreas.xenon.domain.model.InstallmentCategory
import com.andreas.xenon.domain.model.InstallmentPlanDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class DebtRulesTest {
    private val today = LocalDate.of(2026, 10, 15)

    private fun debt(
        id: Long,
        due: LocalDate,
        amount: Long = 100_000L,
        urgency: DebtUrgency = DebtUrgency.TERSIER,
        paid: Boolean = false,
        paidAmount: Long = 0L,
    ) = Debt(
        id = id,
        planId = null,
        installmentNo = null,
        title = "h$id",
        description = "",
        creditor = "Bank",
        urgency = urgency,
        amount = Money(amount),
        dueDate = due,
        paidAt = if (paid) 1L else null,
        paidAmount = Money(paidAmount),
    )

    private fun angsuran(no: Int, amount: Long) = debt(no.toLong(), today, amount).copy(planId = 9L, installmentNo = no)

    private fun classic(title: String = "Pinjaman", creditor: String = "Teman", amount: Long = 500_000L) =
        ClassicDebtDraft(
            title = title,
            description = "",
            creditor = creditor,
            urgency = DebtUrgency.PRIMER,
            amount = Money(amount),
            dueDate = today,
        )

    private fun installment(
        principal: Long = 1_200_000L,
        bps: Int = 0,
        tenor: Int = 12,
        first: LocalDate = LocalDate.of(2026, 1, 15),
        paidCount: Int = 0,
    ) = InstallmentPlanDraft(
        title = "Motor",
        description = "",
        creditor = "Kredit",
        category = InstallmentCategory.KREDIT,
        urgency = DebtUrgency.PRIMER,
        principal = Money(principal),
        interestBps = bps,
        tenor = tenor,
        firstDueDate = first,
        paidCount = paidCount,
    )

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
        val recorded = debt(1L, today).copy(paidAt = 1L)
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
        val paid = debt(1, LocalDate.of(2026, 1, 1), urgency = DebtUrgency.PRIMER, paid = true)
        val sekunder = debt(2, LocalDate.of(2026, 10, 1), urgency = DebtUrgency.SEKUNDER)
        val primerLate = debt(3, LocalDate.of(2026, 12, 1), urgency = DebtUrgency.PRIMER)
        val primerEarly = debt(4, LocalDate.of(2026, 11, 1), urgency = DebtUrgency.PRIMER)

        val order = DebtRules.paymentOrder(listOf(paid, sekunder, primerLate, primerEarly)).map { it.id }
        assertEquals(listOf(4L, 3L, 2L, 1L), order)
    }

    @Test
    fun `hutang lewat jatuh tempo hanya yang belum lunas dan sudah lewat hari ini`() {
        assertTrue(DebtRules.isOverdue(debt(1, today.minusDays(1)), today))
        assertFalse(DebtRules.isOverdue(debt(2, today), today))
        assertFalse(DebtRules.isOverdue(debt(3, today.minusDays(5), paid = true), today))
    }

    @Test
    fun `sisa hutang tidak menghitung yang sudah lunas`() {
        val debts = listOf(
            debt(1, today, amount = 200_000L),
            debt(2, today, amount = 300_000L, paid = true),
        )
        assertEquals(200_000L, DebtRules.outstanding(debts).minor)
    }

    @Test
    fun `wallet pelunasan otomatis hanya bila ada satu wallet aktif`() {
        assertEquals(5L, DebtRules.payerWallet(listOf(5L), null))
        assertNull(DebtRules.payerWallet(listOf(5L, 6L), null))
        assertEquals(6L, DebtRules.payerWallet(listOf(5L, 6L), 6L))
        assertNull(DebtRules.payerWallet(emptyList(), null))
    }

    @Test
    fun `hutang satuan tanpa pembayaran boleh ubah tanggal jatuh tempo`() {
        assertEquals(
            DebtRules.EditableFields(urgency = false, principal = false, dueDate = true, locked = false),
            DebtRules.editableFields(hasPayment = false, isInstallment = false),
        )
    }

    @Test
    fun `cicilan tanpa pembayaran mengunci tanggal jatuh tempo`() {
        assertEquals(
            DebtRules.EditableFields(urgency = false, principal = false, dueDate = false, locked = false),
            DebtRules.editableFields(hasPayment = false, isInstallment = true),
        )
    }

    @Test
    fun `sesudah ada pembayaran jatuh tempo dikunci dan ditandai terkunci`() {
        assertEquals(
            DebtRules.EditableFields(urgency = false, principal = false, dueDate = false, locked = true),
            DebtRules.editableFields(hasPayment = true, isInstallment = false),
        )
        assertEquals(
            DebtRules.EditableFields(urgency = false, principal = false, dueDate = false, locked = true),
            DebtRules.editableFields(hasPayment = true, isInstallment = true),
        )
    }

    @Test
    fun `validasi ubah memeriksa judul, deskripsi, dan kreditur`() {
        assertEquals(MsgKey.DEBT_TITLE_INVALID, DebtRules.validateEdit(editDraft(title = " "))?.key)
        assertEquals(MsgKey.DEBT_CREDITOR_INVALID, DebtRules.validateEdit(editDraft(creditor = ""))?.key)
        assertEquals(
            MsgKey.DEBT_DESCRIPTION_TOO_LONG,
            DebtRules.validateEdit(editDraft(description = "x".repeat(201)))?.key,
        )
        assertNull(DebtRules.validateEdit(editDraft()))
    }

    @Test
    fun `saran kreditur digabung tanpa membedakan huruf dan diurutkan dari yang paling sering dipakai`() {
        val names = listOf("BCA", " Budi ", "bca", "", "Shopee", "budi", "budi")
        assertEquals(listOf("Budi", "BCA", "Shopee"), DebtRules.creditorSuggestions(names))
    }

    @Test
    fun `biaya per bulan adalah angsuran ke-1, bukan angsuran terakhir yang menyerap pembulatan`() {
        val rows = listOf(angsuran(3, 112_004L), angsuran(1, 112_000L), angsuran(2, 112_000L))
        assertEquals(Money(112_000L), DebtRules.monthlyCost(rows))
    }

    @Test
    fun `biaya per bulan kosong bila belum ada angsuran`() {
        assertNull(DebtRules.monthlyCost(emptyList()))
    }

    @Test
    fun `lunasi bulan ini mengambil yang belum lunas dan jatuh tempo sampai bulan ini, termasuk yang sudah lewat`() {
        val october = YearMonth.of(2026, 10)
        val lewat = debt(1, LocalDate.of(2026, 9, 5))
        val bulanIni = debt(2, LocalDate.of(2026, 10, 28))
        val lunas = debt(3, LocalDate.of(2026, 10, 2), paid = true)
        val bulanDepan = debt(4, LocalDate.of(2026, 11, 1))
        val result = DebtRules.monthlyPayable(listOf(bulanDepan, lunas, bulanIni, lewat), october, creditor = null)
        assertEquals(listOf(1L, 2L), result.map { it.id })
    }

    @Test
    fun `lunasi bulan ini mengikuti kreditur tanpa membedakan huruf besar-kecil`() {
        val october = YearMonth.of(2026, 10)
        val kredivo = debt(1, LocalDate.of(2026, 10, 10)).copy(creditor = "Kredivo")
        val lainnya = debt(2, LocalDate.of(2026, 10, 10)).copy(creditor = "BCA")
        val result = DebtRules.monthlyPayable(listOf(lainnya, kredivo), october, creditor = "KREDIVO")
        assertEquals(listOf(1L), result.map { it.id })
    }

    @Test
    fun `pembagian rata membagi sama dan sisa rupiah masuk ke hutang pertama`() {
        val parts = DebtRules.splitEvenly(Money(100L), listOf(debt(1, today), debt(2, today), debt(3, today)))
        assertEquals(mapOf(1L to Money(34L), 2L to Money(33L), 3L to Money(33L)), parts)
    }

    @Test
    fun `pembagian rata melunasi hutang kecil dan melimpahkan kelebihannya ke yang lain`() {
        val small = debt(1, today, amount = 10_000L)
        val big = debt(2, today, amount = 500_000L)
        val parts = DebtRules.splitEvenly(Money(150_000L), listOf(small, big))
        assertEquals(mapOf(1L to Money(10_000L), 2L to Money(140_000L)), parts)
    }

    @Test
    fun `pembagian rata melewati hutang yang sudah lunas`() {
        val paid = debt(1, today, paid = true)
        val open = debt(2, today)
        val parts = DebtRules.splitEvenly(Money(40_000L), listOf(paid, open))
        assertEquals(mapOf(2L to Money(40_000L)), parts)
    }

    @Test
    fun `sisa hutang berkurang oleh pembayaran sebagian`() {
        val partial = debt(1, today, amount = 1_000_000L, paidAmount = 150_000L)
        assertEquals(Money(850_000L), partial.remaining)
        assertEquals(Money(850_000L), DebtRules.outstanding(listOf(partial)))
        assertFalse(partial.isPaid)
    }

    @Test
    fun `pengisian berurutan mengisi cicilan dari yang pertama lalu melanjutkan ke berikutnya`() {
        val first = angsuran(1, 100_000L)
        val second = angsuran(2, 100_000L)
        val parts = DebtRules.fillInOrder(Money(150_000L), listOf(first, second))
        assertEquals(mapOf(1L to Money(100_000L), 2L to Money(50_000L)), parts)
        assertNull(DebtRules.fillInOrder(Money(300_000L), listOf(first, second)))
    }

    @Test
    fun `nominal pembayaran sebagian harus lebih dari nol dan tidak melebihi sisa`() {
        assertEquals(MsgKey.DEBT_PARTIAL_NOT_POSITIVE, DebtRules.partialIssue(Money.ZERO, Money(100L))?.key)
        assertEquals(MsgKey.DEBT_PARTIAL_EXCEEDS_REMAINING, DebtRules.partialIssue(Money(101L), Money(100L))?.key)
        assertNull(DebtRules.partialIssue(Money(100L), Money(100L)))
    }

    private fun editDraft(
        title: String = "Pinjaman",
        description: String = "",
        creditor: String = "Teman",
    ) = DebtEditDraft(title = title, description = description, creditor = creditor)

    @Test
    fun `validasi jadwal variabel memeriksa batas jumlah entri dan total transaksi`() {
        val valid = CustomSchedulePlanDraft(
            title = "Akulaku",
            description = "",
            creditor = "Akulaku",
            category = InstallmentCategory.BNPL,
            urgency = DebtUrgency.PRIMER,
            entries = listOf(
                CustomInstallmentEntry(Money(1_061_075L), LocalDate.of(2027, 1, 1)),
                CustomInstallmentEntry(Money(820_000L), LocalDate.of(2027, 2, 1)),
            ),
        )
        assertNull(DebtRules.validateCustomSchedule(valid))
        assertEquals(
            MsgKey.DEBT_TENOR_INVALID,
            DebtRules.validateCustomSchedule(valid.copy(entries = emptyList()))?.key,
        )
        assertEquals(
            MsgKey.AMOUNT_NOT_POSITIVE,
            DebtRules.validateCustomSchedule(
                valid.copy(entries = listOf(CustomInstallmentEntry(Money.ZERO, today))),
            )?.key,
        )
        assertEquals(
            MsgKey.AMOUNT_TOO_LARGE,
            DebtRules.validateCustomSchedule(
                valid.copy(
                    entries = listOf(
                        CustomInstallmentEntry(Money(Money.MAX_PER_TRANSACTION), today),
                        CustomInstallmentEntry(Money(1L), today.plusMonths(1)),
                    ),
                ),
            )?.key,
        )
    }

    @Test
    fun `hasUniformInstallments membedakan cicilan tetap dan cicilan bervariasi`() {
        val roundedFlat = listOf(angsuran(1, 333_333L), angsuran(2, 333_333L), angsuran(3, 333_334L))
        assertTrue(DebtRules.hasUniformInstallments(roundedFlat))
        assertTrue(DebtRules.hasUniformInstallments(listOf(angsuran(1, 500_000L))))

        val variable = listOf(angsuran(1, 1_061_075L), angsuran(2, 820_000L), angsuran(3, 820_000L))
        assertFalse(DebtRules.hasUniformInstallments(variable))
    }
}
