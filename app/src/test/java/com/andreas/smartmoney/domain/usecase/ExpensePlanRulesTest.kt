package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.domain.model.ExpensePlan
import com.andreas.smartmoney.domain.model.ExpensePlanDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

class ExpensePlanRulesTest {
    private val october = YearMonth.of(2026, 10)
    private val november = YearMonth.of(2026, 11)
    private val december = YearMonth.of(2026, 12)

    private fun draft(
        label: String = "Iuran",
        amount: Long = 100_000L,
        start: YearMonth = october,
        end: YearMonth = december,
    ) = ExpensePlanDraft(label = label, amount = Money(amount), startMonth = start, endMonth = end)

    @Test
    fun `validasi menolak nama kosong, jumlah nol, dan rentang terbalik`() {
        assertEquals(MsgKey.EXPENSE_LABEL_INVALID, ExpensePlanRules.validate(draft(label = "   "))?.key)
        assertEquals(MsgKey.AMOUNT_NOT_POSITIVE, ExpensePlanRules.validate(draft(amount = 0L))?.key)
        assertEquals(MsgKey.INCOME_RANGE_INVALID, ExpensePlanRules.validate(draft(start = december, end = october))?.key)
        assertNull(ExpensePlanRules.validate(draft()))
    }

    @Test
    fun `bulan nonaktif tidak berlaku, bulan lain dalam rentang tetap berlaku`() {
        val plan = ExpensePlan(
            id = 1L,
            label = "Iuran",
            amount = Money(100_000L),
            startMonth = october,
            endMonth = december,
            inactiveMonths = setOf(november),
        )
        assertTrue(ExpensePlanRules.isActive(plan, october))
        assertFalse(ExpensePlanRules.isActive(plan, november))
        assertTrue(ExpensePlanRules.isActive(plan, december))
        assertFalse(ExpensePlanRules.isActive(plan, YearMonth.of(2027, 1)))
        assertEquals(listOf(plan), ExpensePlanRules.activeIn(listOf(plan), october))
        assertTrue(ExpensePlanRules.activeIn(listOf(plan), november).isEmpty())
    }
}
