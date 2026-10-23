package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.domain.model.PeriodWindow
import com.andreas.smartmoney.domain.model.SpendLimitDraft
import com.andreas.smartmoney.domain.model.SpendLimitLevel
import com.andreas.smartmoney.domain.model.SpendLimitPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class SpendLimitRulesTest {
    // 21 Oktober 2026 adalah hari Rabu.
    private val wednesday = LocalDate.of(2026, 10, 21)

    @Test
    fun `periode harian hanya memuat hari ini`() {
        assertEquals(PeriodWindow(wednesday, wednesday), SpendLimitRules.windowOf(SpendLimitPeriod.DAILY, wednesday))
    }

    @Test
    fun `periode mingguan dimulai hari Senin dan berakhir hari Minggu`() {
        val week = PeriodWindow(LocalDate.of(2026, 10, 19), LocalDate.of(2026, 10, 25))
        assertEquals(week, SpendLimitRules.windowOf(SpendLimitPeriod.WEEKLY, wednesday))
        // Hari Senin itu sendiri adalah awal minggu, bukan minggu sebelumnya.
        assertEquals(week, SpendLimitRules.windowOf(SpendLimitPeriod.WEEKLY, LocalDate.of(2026, 10, 19)))
    }

    @Test
    fun `periode bulanan mencakup tanggal 1 sampai akhir bulan, termasuk tahun kabisat`() {
        assertEquals(
            PeriodWindow(LocalDate.of(2028, 2, 1), LocalDate.of(2028, 2, 29)),
            SpendLimitRules.windowOf(SpendLimitPeriod.MONTHLY, LocalDate.of(2028, 2, 10)),
        )
    }

    @Test
    fun `tingkat pemakaian aman di bawah 80 persen, mendekati di 80 sampai di bawah batas, dan tercapai di batas`() {
        val limit = Money(100_000L)
        assertEquals(SpendLimitLevel.OK, SpendLimitRules.levelOf(Money(0L), limit))
        assertEquals(SpendLimitLevel.OK, SpendLimitRules.levelOf(Money(79_999L), limit))
        assertEquals(SpendLimitLevel.NEAR, SpendLimitRules.levelOf(Money(80_000L), limit))
        assertEquals(SpendLimitLevel.NEAR, SpendLimitRules.levelOf(Money(99_999L), limit))
        assertEquals(SpendLimitLevel.OVER, SpendLimitRules.levelOf(Money(100_000L), limit))
        assertEquals(SpendLimitLevel.OVER, SpendLimitRules.levelOf(Money(130_000L), limit))
    }

    @Test
    fun `validasi menolak batas tanpa kategori dan jumlah nol`() {
        assertEquals(
            MsgKey.SPEND_LIMIT_CATEGORY_REQUIRED,
            SpendLimitRules.validate(SpendLimitDraft(null, Money(1L), SpendLimitPeriod.DAILY))?.key,
        )
        assertEquals(
            MsgKey.AMOUNT_NOT_POSITIVE,
            SpendLimitRules.validate(SpendLimitDraft(1L, Money(0L), SpendLimitPeriod.DAILY))?.key,
        )
        assertNull(SpendLimitRules.validate(SpendLimitDraft(1L, Money(1L), SpendLimitPeriod.DAILY)))
    }
}
