package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.domain.model.IncomePlan
import com.andreas.smartmoney.domain.model.IncomePlanDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.YearMonth

class IncomePlanRulesTest {
    private fun draft(
        label: String = "Gaji",
        amount: Long = 6_000_000L,
        start: YearMonth = YearMonth.of(2026, 11),
        end: YearMonth = YearMonth.of(2026, 12),
    ) = IncomePlanDraft(label, Money(amount), start, end)

    private fun plan(start: YearMonth, end: YearMonth, amount: Long = 1_000L) =
        IncomePlan(id = start.year.toLong(), label = "p", amount = Money(amount), startMonth = start, endMonth = end)

    @Test
    fun `validasi rencana pemasukan`() {
        assertNull(IncomePlanRules.validate(draft()))
        assertEquals(MsgKey.INCOME_LABEL_INVALID, IncomePlanRules.validate(draft(label = " "))?.key)
        assertEquals(MsgKey.AMOUNT_NOT_POSITIVE, IncomePlanRules.validate(draft(amount = 0L))?.key)
        assertEquals(
            MsgKey.INCOME_RANGE_INVALID,
            IncomePlanRules.validate(draft(start = YearMonth.of(2027, 1), end = YearMonth.of(2026, 12)))?.key,
        )
    }

    @Test
    fun `satu bulan mulai sama dengan bulan akhir tetap sah`() {
        val same = YearMonth.of(2026, 11)
        assertNull(IncomePlanRules.validate(draft(start = same, end = same)))
    }

    @Test
    fun `bulan kosong pertama ditemukan di tengah rentang`() {
        val plans = listOf(plan(YearMonth.of(2026, 10), YearMonth.of(2026, 10)), plan(YearMonth.of(2026, 12), YearMonth.of(2026, 12)))
        val gap = IncomePlanRules.firstUncovered(plans, YearMonth.of(2026, 10), YearMonth.of(2026, 12))
        assertEquals(YearMonth.of(2026, 11), gap)
    }

    @Test
    fun `rentang yang seluruhnya tercakup tidak punya celah`() {
        val plans = listOf(plan(YearMonth.of(2026, 1), YearMonth.of(2026, 6)), plan(YearMonth.of(2026, 7), YearMonth.of(2026, 12)))
        assertNull(IncomePlanRules.firstUncovered(plans, YearMonth.of(2026, 3), YearMonth.of(2026, 12)))
    }

    @Test
    fun `pemasukan sebulan menjumlahkan rencana yang tumpang tindih`() {
        val plans = listOf(
            plan(YearMonth.of(2026, 11), YearMonth.of(2026, 12), amount = 6_000_000L),
            plan(YearMonth.of(2026, 12), YearMonth.of(2027, 1), amount = 1_500_000L),
        )
        assertEquals(6_000_000L, IncomePlanRules.incomeIn(plans, YearMonth.of(2026, 11)).minor)
        assertEquals(7_500_000L, IncomePlanRules.incomeIn(plans, YearMonth.of(2026, 12)).minor)
        assertEquals(0L, IncomePlanRules.incomeIn(plans, YearMonth.of(2027, 2)).minor)
    }
}
