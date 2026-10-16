package com.andreas.smartmoney.feature.hutang

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.domain.model.Debt
import com.andreas.smartmoney.domain.model.DebtPlan
import com.andreas.smartmoney.domain.model.DebtUrgency
import com.andreas.smartmoney.domain.model.InstallmentCategory
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class HutangStatsTest {
    private val today = LocalDate.of(2026, 10, 17)

    private fun row(
        id: Long,
        amount: Long,
        due: LocalDate,
        planId: Long? = null,
        installmentNo: Int? = null,
        paid: Boolean = false,
    ) = Debt(
        id = id,
        planId = planId,
        installmentNo = installmentNo,
        title = "Hutang $id",
        description = "",
        creditor = "Adira",
        urgency = DebtUrgency.PRIMER,
        amount = Money(amount),
        dueDate = due,
        paidAt = if (paid) 1L else null,
        paymentTransactionId = null,
    )

    /** Kredit 600.000 selama 6 bulan dengan bunga 2% per bulan: bunga 72.000, total 672.000, angsuran 112.000. */
    private val plan = DebtPlan(
        id = 10L,
        title = "Kredit motor",
        description = "",
        creditor = "Adira",
        category = InstallmentCategory.KREDIT,
        urgency = DebtUrgency.PRIMER,
        principal = Money(600_000),
        interestBps = 200,
        tenor = 6,
        firstDueDate = LocalDate.of(2026, 6, 5),
    )

    private val installments = listOf(
        row(1, 112_000, LocalDate.of(2026, 6, 5), planId = 10, installmentNo = 1, paid = true),
        row(2, 112_000, LocalDate.of(2026, 7, 5), planId = 10, installmentNo = 2, paid = true),
        row(3, 112_000, LocalDate.of(2026, 8, 5), planId = 10, installmentNo = 3),
        row(4, 112_000, LocalDate.of(2026, 9, 5), planId = 10, installmentNo = 4),
        row(5, 112_000, LocalDate.of(2026, 10, 5), planId = 10, installmentNo = 5),
        row(6, 112_000, LocalDate.of(2026, 11, 5), planId = 10, installmentNo = 6),
    )

    @Test
    fun statistik_kreditCicilanDanHutangSekaliBayar() {
        val classic = row(7, 500_000, LocalDate.of(2026, 10, 20))
        val stats = HutangOverview.stats(installments + classic, listOf(plan), today)

        assertEquals(Money(1_100_000), stats.principal)
        assertEquals(Money(72_000), stats.interest)
        assertEquals(Money(1_172_000), stats.totalPayable)
        assertEquals(Money(224_000), stats.paid)
        assertEquals(Money(48_000), stats.remainingInterest)
        assertEquals(Money(336_000), stats.overdue)
        assertEquals(Money(836_000), stats.dueThisMonth)
        assertEquals(2, stats.activeCount)
        assertEquals(19, stats.percentPaid)
        // Bunga 72.000 dibandingkan pokok kredit cicilan saja (600.000), bukan total pokok yang ikut hutang sekali bayar.
        assertEquals(12, stats.interestPercent)
    }

    @Test
    fun statistik_tanpaData_semuaNol() {
        val stats = HutangOverview.stats(emptyList(), emptyList(), today)

        assertEquals(Money.ZERO, stats.principal)
        assertEquals(Money.ZERO, stats.interest)
        assertEquals(Money.ZERO, stats.overdue)
        assertEquals(0, stats.activeCount)
        assertEquals(0, stats.percentPaid)
        assertEquals(0, stats.interestPercent)
    }

    @Test
    fun statistik_kreditLunasSemua_sisaBungaNol() {
        val paidAll = installments.map { it.copy(paidAt = 1L) }
        val stats = HutangOverview.stats(paidAll, listOf(plan), today)

        assertEquals(Money.ZERO, stats.remainingInterest)
        assertEquals(Money.ZERO, stats.overdue)
        assertEquals(0, stats.activeCount)
        assertEquals(100, stats.percentPaid)
    }
}
