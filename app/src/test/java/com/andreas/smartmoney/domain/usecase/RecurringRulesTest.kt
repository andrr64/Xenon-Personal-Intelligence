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
        day: Int,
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
        dayOfMonth = day,
    )

    private fun draft(
        type: TxType = TxType.EXPENSE,
        title: String = "Listrik",
        amount: Long = 350_000L,
        start: YearMonth = oct2026,
        end: YearMonth = YearMonth.of(2027, 3),
        day: Int = 5,
    ) = RecurringDraft(
        type = type,
        title = title,
        amount = Money(amount),
        walletId = 1L,
        categoryId = 1L,
        startMonth = start,
        endMonth = end,
        dayOfMonth = day,
    )

    @Test
    fun `tanggal 31 di bulan yang lebih pendek jatuh ke tanggal terakhir bulan itu`() {
        assertEquals(LocalDate.of(2027, 2, 28), RecurringRules.effectiveDate(YearMonth.of(2027, 2), 31))
        assertEquals(LocalDate.of(2028, 2, 29), RecurringRules.effectiveDate(YearMonth.of(2028, 2), 31))
        assertEquals(LocalDate.of(2026, 4, 30), RecurringRules.effectiveDate(YearMonth.of(2026, 4), 31))
        assertEquals(LocalDate.of(2027, 2, 28), RecurringRules.effectiveDate(YearMonth.of(2027, 2), 30))
    }

    @Test
    fun `tanggal yang ada di bulan itu dipakai apa adanya`() {
        assertEquals(LocalDate.of(2026, 1, 31), RecurringRules.effectiveDate(YearMonth.of(2026, 1), 31))
        assertEquals(LocalDate.of(2026, 10, 1), RecurringRules.effectiveDate(YearMonth.of(2026, 10), 1))
    }

    @Test
    fun `kejadian tanggal 31 di rentang mencakup fallback februari`() {
        val occurrences = RecurringRules.dueOccurrences(
            rule(start = YearMonth.of(2027, 1), end = YearMonth.of(2027, 3), day = 31),
            today = LocalDate.of(2027, 3, 31),
        )
        assertEquals(
            listOf(LocalDate.of(2027, 1, 31), LocalDate.of(2027, 2, 28), LocalDate.of(2027, 3, 31)),
            occurrences.map { it.date },
        )
    }

    @Test
    fun `kejadian bulan depan belum dihitung dan tanggal yang belum tiba ditunda`() {
        val occurrences = RecurringRules.dueOccurrences(
            rule(start = YearMonth.of(2026, 1), end = YearMonth.of(2026, 12), day = 31),
            today = LocalDate.of(2026, 3, 15),
        )
        assertEquals(listOf(LocalDate.of(2026, 1, 31), LocalDate.of(2026, 2, 28)), occurrences.map { it.date })
    }

    @Test
    fun `rentang yang sudah lewat tidak membuat kejadian setelah akhir rentang`() {
        val occurrences = RecurringRules.dueOccurrences(
            rule(start = YearMonth.of(2026, 1), end = YearMonth.of(2026, 2), day = 10),
            today = LocalDate.of(2026, 10, 17),
        )
        assertEquals(listOf(YearMonth.of(2026, 1), YearMonth.of(2026, 2)), occurrences.map { it.period })
    }

    @Test
    fun `rentang yang belum dimulai tidak membuat kejadian`() {
        val occurrences = RecurringRules.dueOccurrences(
            rule(start = YearMonth.of(2027, 1), end = YearMonth.of(2027, 6), day = 5),
            today = LocalDate.of(2026, 10, 17),
        )
        assertTrue(occurrences.isEmpty())
    }

    @Test
    fun `bulan ini dicatat bila tanggalnya sudah lewat dan ditunda bila belum`() {
        val passed = RecurringRules.dueOccurrences(rule(oct2026, YearMonth.of(2027, 1), day = 5), LocalDate.of(2026, 10, 17))
        assertEquals(listOf(LocalDate.of(2026, 10, 5)), passed.map { it.date })

        val notYet = RecurringRules.dueOccurrences(rule(oct2026, YearMonth.of(2027, 1), day = 25), LocalDate.of(2026, 10, 17))
        assertTrue(notYet.isEmpty())
    }

    @Test
    fun `aturan pemasukan dipakai sebagai rencana pemasukan dan aturan pengeluaran tidak`() {
        val income = rule(start = oct2026, end = YearMonth.of(2026, 12), day = 5, type = TxType.INCOME)
            .copy(title = "Gaji", amount = Money(5_000_000L))
        val expense = rule(start = oct2026, end = YearMonth.of(2026, 12), day = 5)

        assertEquals(
            listOf(
                IncomePlan(
                    id = 1L,
                    label = "Gaji",
                    amount = Money(5_000_000L),
                    startMonth = oct2026,
                    endMonth = YearMonth.of(2026, 12),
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
    fun `validasi menolak rentang terbalik dan tanggal di luar 1 sampai 31`() {
        assertEquals(
            MsgKey.INCOME_RANGE_INVALID,
            RecurringRules.validate(draft(start = YearMonth.of(2027, 5), end = YearMonth.of(2027, 1)))?.key,
        )
        assertEquals(MsgKey.RECURRING_DAY_INVALID, RecurringRules.validate(draft(day = 0))?.key)
        assertEquals(MsgKey.RECURRING_DAY_INVALID, RecurringRules.validate(draft(day = 32))?.key)
    }
}
