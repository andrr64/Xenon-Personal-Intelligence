package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class DebtRulesLanjutanTest {

    @Test
    fun `sisa hutang tidak menghitung yang sudah lunas`() {
        val debts = listOf(
            debtOf(1, debtRulesToday, amount = 200_000L),
            debtOf(2, debtRulesToday, amount = 300_000L, paid = true),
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
    fun `tanpa pembayaran hanya judul, deskripsi, dan kreditur yang bisa diubah`() {
        assertEquals(
            DebtRules.EditableFields(urgency = false, principalAndDue = false, locked = false),
            DebtRules.editableFields(hasPayment = false),
        )
    }

    @Test
    fun `sesudah ada pembayaran hanya judul, deskripsi, dan kreditur yang bisa diubah, dan ditandai terkunci`() {
        assertEquals(
            DebtRules.EditableFields(urgency = false, principalAndDue = false, locked = true),
            DebtRules.editableFields(hasPayment = true),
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
        val lewat = debtOf(1, LocalDate.of(2026, 9, 5))
        val bulanIni = debtOf(2, LocalDate.of(2026, 10, 28))
        val lunas = debtOf(3, LocalDate.of(2026, 10, 2), paid = true)
        val bulanDepan = debtOf(4, LocalDate.of(2026, 11, 1))
        val result = DebtRules.monthlyPayable(listOf(bulanDepan, lunas, bulanIni, lewat), october, creditor = null)
        assertEquals(listOf(1L, 2L), result.map { it.id })
    }

    @Test
    fun `lunasi bulan ini mengikuti kreditur tanpa membedakan huruf besar-kecil`() {
        val october = YearMonth.of(2026, 10)
        val kredivo = debtOf(1, LocalDate.of(2026, 10, 10)).copy(creditor = "Kredivo")
        val lainnya = debtOf(2, LocalDate.of(2026, 10, 10)).copy(creditor = "BCA")
        val result = DebtRules.monthlyPayable(listOf(lainnya, kredivo), october, creditor = "KREDIVO")
        assertEquals(listOf(1L), result.map { it.id })
    }

    @Test
    fun `pembagian rata membagi sama dan sisa rupiah masuk ke hutang pertama`() {
        val parts = DebtRules.splitEvenly(Money(100L), listOf(debtOf(1, debtRulesToday), debtOf(2, debtRulesToday), debtOf(3, debtRulesToday)))
        assertEquals(mapOf(1L to Money(34L), 2L to Money(33L), 3L to Money(33L)), parts)
    }

    @Test
    fun `pembagian rata melunasi hutang kecil dan melimpahkan kelebihannya ke yang lain`() {
        val small = debtOf(1, debtRulesToday, amount = 10_000L)
        val big = debtOf(2, debtRulesToday, amount = 500_000L)
        val parts = DebtRules.splitEvenly(Money(150_000L), listOf(small, big))
        assertEquals(mapOf(1L to Money(10_000L), 2L to Money(140_000L)), parts)
    }

    @Test
    fun `pembagian rata melewati hutang yang sudah lunas`() {
        val paid = debtOf(1, debtRulesToday, paid = true)
        val open = debtOf(2, debtRulesToday)
        val parts = DebtRules.splitEvenly(Money(40_000L), listOf(paid, open))
        assertEquals(mapOf(2L to Money(40_000L)), parts)
    }

    @Test
    fun `sisa hutang berkurang oleh pembayaran sebagian`() {
        val partial = debtOf(1, debtRulesToday, amount = 1_000_000L, paidAmount = 150_000L)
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
}
