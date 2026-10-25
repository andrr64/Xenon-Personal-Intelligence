package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.domain.model.IncomePlan
import com.andreas.smartmoney.domain.model.RecurringDraft
import com.andreas.smartmoney.domain.model.RecurringRule
import com.andreas.smartmoney.domain.model.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class RecurringRulesTest {
    private val oct2026 = YearMonth.of(2026, 10)

    private fun rule(
        start: YearMonth,
        end: YearMonth,
        type: TxType = TxType.EXPENSE,
    ) = RecurringRule(
        id = 1L,
        type = type,
        title = "Listrik",
        amount = Money(350_000L),
        walletId = 1L,
        categoryId = null,
        startMonth = start,
        endMonth = end,
    )

    private fun draft(
        type: TxType = TxType.EXPENSE,
        title: String = "Listrik",
        amount: Long = 350_000L,
        start: YearMonth = oct2026,
        end: YearMonth = YearMonth.of(2027, 3),
    ) = RecurringDraft(
        type = type,
        title = title,
        amount = Money(amount),
        walletId = 1L,
        categoryId = 1L,
        startMonth = start,
        endMonth = end,
    )

    @Test
    fun `setiap bulan dalam rentang sudah tiba sejak tanggal 1 bulan itu`() {
        // Aturannya per bulan: bulan ini sudah tiba walaupun hari ini baru tanggal 1.
        val months = RecurringRules.dueMonths(
            rule(start = YearMonth.of(2027, 1), end = YearMonth.of(2027, 3)),
            today = LocalDate.of(2027, 3, 1),
        )
        assertEquals(listOf(YearMonth.of(2027, 1), YearMonth.of(2027, 2), YearMonth.of(2027, 3)), months)
    }

    @Test
    fun `bulan setelah bulan ini belum tiba`() {
        val months = RecurringRules.dueMonths(
            rule(start = YearMonth.of(2026, 1), end = YearMonth.of(2026, 12)),
            today = LocalDate.of(2026, 3, 15),
        )
        assertEquals(listOf(YearMonth.of(2026, 1), YearMonth.of(2026, 2), YearMonth.of(2026, 3)), months)
    }

    @Test
    fun `rentang yang sudah lewat berhenti di akhir rentang`() {
        val months = RecurringRules.dueMonths(
            rule(start = YearMonth.of(2026, 1), end = YearMonth.of(2026, 2)),
            today = LocalDate.of(2026, 10, 17),
        )
        assertEquals(listOf(YearMonth.of(2026, 1), YearMonth.of(2026, 2)), months)
    }

    @Test
    fun `rentang yang belum dimulai tidak membuat tagihan`() {
        val months = RecurringRules.dueMonths(
            rule(start = YearMonth.of(2027, 1), end = YearMonth.of(2027, 6)),
            today = LocalDate.of(2026, 10, 17),
        )
        assertTrue(months.isEmpty())
    }

    @Test
    fun `periode yang sudah dibayar tidak lagi tertunda`() {
        val pending = RecurringRules.pending(
            rule(start = YearMonth.of(2026, 1), end = YearMonth.of(2026, 3)),
            today = LocalDate.of(2026, 3, 10),
            paid = setOf(YearMonth.of(2026, 2)),
        )
        assertEquals(listOf(YearMonth.of(2026, 1), YearMonth.of(2026, 3)), pending)
    }

    @Test
    fun `aturan pemasukan dipakai sebagai rencana pemasukan dan aturan pengeluaran tidak`() {
        val income = rule(start = oct2026, end = YearMonth.of(2026, 12), type = TxType.INCOME)
            .copy(title = "Gaji", amount = Money(5_000_000L))
        val expense = rule(start = oct2026, end = YearMonth.of(2026, 12))

        assertEquals(
            listOf(
                IncomePlan(
                    id = 1L,
                    label = "Gaji",
                    amount = Money(5_000_000L),
                    startMonth = oct2026,
                    endMonth = YearMonth.of(2026, 12),
                    recurring = true,
                ),
            ),
            RecurringRules.incomePlans(listOf(income, expense)),
        )
    }

    @Test
    fun `validasi menerima draft yang benar`() {
        assertNull(RecurringRules.validate(draft()))
    }

    @Test
    fun `validasi menolak jenis selain pemasukan dan pengeluaran`() {
        assertEquals(MsgKey.RECURRING_TYPE_INVALID, RecurringRules.validate(draft(type = TxType.TRANSFER))?.key)
    }

    @Test
    fun `validasi menolak nama kosong atau terlalu panjang`() {
        assertEquals(MsgKey.RECURRING_TITLE_INVALID, RecurringRules.validate(draft(title = "   "))?.key)
        assertEquals(
            MsgKey.RECURRING_TITLE_INVALID,
            RecurringRules.validate(draft(title = "x".repeat(RecurringRules.MAX_TITLE + 1)))?.key,
        )
    }

    @Test
    fun `validasi menolak transaksi tanpa kategori`() {
        assertEquals(MsgKey.CATEGORY_REQUIRED, RecurringRules.validate(draft().copy(categoryId = null))?.key)
    }

    @Test
    fun `validasi menolak nominal nol dan terlalu besar`() {
        assertEquals(MsgKey.AMOUNT_NOT_POSITIVE, RecurringRules.validate(draft(amount = 0L))?.key)
        assertEquals(
            MsgKey.AMOUNT_TOO_LARGE,
            RecurringRules.validate(draft(amount = Money.MAX_PER_TRANSACTION + 1))?.key,
        )
    }

    @Test
    fun `validasi menolak rentang terbalik`() {
        assertEquals(
            MsgKey.INCOME_RANGE_INVALID,
            RecurringRules.validate(draft(start = YearMonth.of(2027, 5), end = YearMonth.of(2027, 1)))?.key,
        )
    }
}
