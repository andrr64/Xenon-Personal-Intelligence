package com.andreas.xenon.domain.usecase

import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.domain.model.PeriodWindow
import com.andreas.xenon.domain.model.SpendLimitDraft
import com.andreas.xenon.domain.model.SpendLimitLevel
import com.andreas.xenon.domain.model.SpendLimitPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
    fun `periode per tanggal 31 dijepit ke akhir Februari non-kabisat dan April`() {
        // 2026 non-kabisat: Feb hanya 28 hari.
        assertEquals(
            PeriodWindow(LocalDate.of(2026, 1, 31), LocalDate.of(2026, 2, 27)),
            SpendLimitRules.windowOf(SpendLimitPeriod.CUSTOM_DATE, LocalDate.of(2026, 1, 31), 31),
        )
        assertEquals(
            PeriodWindow(LocalDate.of(2026, 1, 31), LocalDate.of(2026, 2, 27)),
            SpendLimitRules.windowOf(SpendLimitPeriod.CUSTOM_DATE, LocalDate.of(2026, 2, 15), 31),
        )
        assertEquals(
            PeriodWindow(LocalDate.of(2026, 1, 31), LocalDate.of(2026, 2, 27)),
            SpendLimitRules.windowOf(SpendLimitPeriod.CUSTOM_DATE, LocalDate.of(2026, 2, 27), 31),
        )
        assertEquals(
            PeriodWindow(LocalDate.of(2026, 2, 28), LocalDate.of(2026, 3, 30)),
            SpendLimitRules.windowOf(SpendLimitPeriod.CUSTOM_DATE, LocalDate.of(2026, 2, 28), 31),
        )
        assertEquals(
            PeriodWindow(LocalDate.of(2026, 2, 28), LocalDate.of(2026, 3, 30)),
            SpendLimitRules.windowOf(SpendLimitPeriod.CUSTOM_DATE, LocalDate.of(2026, 3, 30), 31),
        )
        assertEquals(
            PeriodWindow(LocalDate.of(2026, 3, 31), LocalDate.of(2026, 4, 29)),
            SpendLimitRules.windowOf(SpendLimitPeriod.CUSTOM_DATE, LocalDate.of(2026, 3, 31), 31),
        )
        assertEquals(
            PeriodWindow(LocalDate.of(2026, 4, 30), LocalDate.of(2026, 5, 30)),
            SpendLimitRules.windowOf(SpendLimitPeriod.CUSTOM_DATE, LocalDate.of(2026, 4, 30), 31),
        )
    }

    @Test
    fun `periode per tanggal 29, 30, dan 31 aman di Februari tahun kabisat 2028`() {
        // Sebelum 29 Feb 2028 masih di siklus Januari.
        assertEquals(
            PeriodWindow(LocalDate.of(2028, 1, 31), LocalDate.of(2028, 2, 28)),
            SpendLimitRules.windowOf(SpendLimitPeriod.CUSTOM_DATE, LocalDate.of(2028, 2, 28), 31),
        )
        assertEquals(
            PeriodWindow(LocalDate.of(2028, 2, 29), LocalDate.of(2028, 3, 30)),
            SpendLimitRules.windowOf(SpendLimitPeriod.CUSTOM_DATE, LocalDate.of(2028, 2, 29), 31),
        )
        assertEquals(
            PeriodWindow(LocalDate.of(2028, 1, 29), LocalDate.of(2028, 2, 28)),
            SpendLimitRules.windowOf(SpendLimitPeriod.CUSTOM_DATE, LocalDate.of(2028, 2, 28), 29),
        )
        assertEquals(
            PeriodWindow(LocalDate.of(2028, 2, 29), LocalDate.of(2028, 3, 28)),
            SpendLimitRules.windowOf(SpendLimitPeriod.CUSTOM_DATE, LocalDate.of(2028, 2, 29), 29),
        )
        assertEquals(
            PeriodWindow(LocalDate.of(2028, 2, 29), LocalDate.of(2028, 3, 29)),
            SpendLimitRules.windowOf(SpendLimitPeriod.CUSTOM_DATE, LocalDate.of(2028, 3, 15), 30),
        )
    }

    @Test
    fun `periode per tanggal 1 sama dengan bulanan dan tanggal 25 lintas tahun akurat`() {
        assertEquals(
            SpendLimitRules.windowOf(SpendLimitPeriod.MONTHLY, LocalDate.of(2026, 2, 14)),
            SpendLimitRules.windowOf(SpendLimitPeriod.CUSTOM_DATE, LocalDate.of(2026, 2, 14), 1),
        )
        assertEquals(
            PeriodWindow(LocalDate.of(2026, 12, 25), LocalDate.of(2027, 1, 24)),
            SpendLimitRules.windowOf(SpendLimitPeriod.CUSTOM_DATE, LocalDate.of(2026, 12, 26), 25),
        )
        assertEquals(
            PeriodWindow(LocalDate.of(2026, 12, 25), LocalDate.of(2027, 1, 24)),
            SpendLimitRules.windowOf(SpendLimitPeriod.CUSTOM_DATE, LocalDate.of(2027, 1, 24), 25),
        )
        assertEquals(
            PeriodWindow(LocalDate.of(2027, 1, 25), LocalDate.of(2027, 2, 24)),
            SpendLimitRules.windowOf(SpendLimitPeriod.CUSTOM_DATE, LocalDate.of(2027, 1, 25), 25),
        )
    }

    @Test
    fun `siklus per tanggal berurutan tanpa celah atau tumpang tindih sepanjang 2026 sampai 2028`() {
        val anchorDays = listOf(1, 15, 28, 29, 30, 31)
        val startDay = LocalDate.of(2026, 1, 1)
        val endDay = LocalDate.of(2028, 12, 31)
        for (anchor in anchorDays) {
            var day = startDay
            var previous: PeriodWindow? = null
            while (!day.isAfter(endDay)) {
                val window = SpendLimitRules.windowOf(SpendLimitPeriod.CUSTOM_DATE, day, anchor)
                assertTrue("start <= day for $day anchor=$anchor", !window.start.isAfter(day))
                assertTrue("day <= end for $day anchor=$anchor", !day.isAfter(window.end))
                if (previous != null && window != previous) {
                    assertEquals(
                        "window must be contiguous at $day anchor=$anchor",
                        previous.end.plusDays(1),
                        window.start,
                    )
                }
                previous = window
                day = day.plusDays(1)
            }
        }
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
    fun `periode custom mingguan berulang tiap 7 hari lintas bulan dan tahun`() {
        val anchor = LocalDate.of(2026, 2, 25)
        // Hari pertama siklus = anchor
        assertEquals(
            PeriodWindow(LocalDate.of(2026, 2, 25), LocalDate.of(2026, 3, 3)),
            SpendLimitRules.windowOf(SpendLimitPeriod.CUSTOM_WEEKLY, LocalDate.of(2026, 2, 25), anchorDate = anchor),
        )
        // Masih di siklus yang sama pada hari ke-6 (lintas Feb non-kabisat 28 hari -> 3 Mar)
        assertEquals(
            PeriodWindow(LocalDate.of(2026, 2, 25), LocalDate.of(2026, 3, 3)),
            SpendLimitRules.windowOf(SpendLimitPeriod.CUSTOM_WEEKLY, LocalDate.of(2026, 3, 3), anchorDate = anchor),
        )
        // Siklus kedua mulai tepat hari ke-7 (4 Mar)
        assertEquals(
            PeriodWindow(LocalDate.of(2026, 3, 4), LocalDate.of(2026, 3, 10)),
            SpendLimitRules.windowOf(SpendLimitPeriod.CUSTOM_WEEKLY, LocalDate.of(2026, 3, 4), anchorDate = anchor),
        )
        // Lintas tahun 2026 -> 2027
        val yearAnchor = LocalDate.of(2026, 12, 29)
        assertEquals(
            PeriodWindow(LocalDate.of(2026, 12, 29), LocalDate.of(2027, 1, 4)),
            SpendLimitRules.windowOf(SpendLimitPeriod.CUSTOM_WEEKLY, LocalDate.of(2027, 1, 2), anchorDate = yearAnchor),
        )
        // Lintas Feb kabisat 2028 (29 hari)
        val leapAnchor = LocalDate.of(2028, 2, 25)
        assertEquals(
            PeriodWindow(LocalDate.of(2028, 2, 25), LocalDate.of(2028, 3, 2)),
            SpendLimitRules.windowOf(SpendLimitPeriod.CUSTOM_WEEKLY, LocalDate.of(2028, 2, 29), anchorDate = leapAnchor),
        )
    }

    @Test
    fun `siklus custom mingguan berurutan tanpa celah atau tumpang tindih sepanjang 2026 sampai 2028`() {
        val anchor = LocalDate.of(2026, 1, 1)
        var day = anchor
        val endDay = LocalDate.of(2028, 12, 31)
        var previous: PeriodWindow? = null
        while (!day.isAfter(endDay)) {
            val window = SpendLimitRules.windowOf(SpendLimitPeriod.CUSTOM_WEEKLY, day, anchorDate = anchor)
            assertFalse(SpendLimitRules.isUpcoming(window, day))
            assertTrue("start <= day for $day", !window.start.isAfter(day))
            assertTrue("day <= end for $day", !day.isAfter(window.end))
            assertEquals("window length must be 7 days", window.start.plusDays(6), window.end)
            if (previous != null && window != previous) {
                assertEquals("window must be contiguous at $day", previous.end.plusDays(1), window.start)
            }
            previous = window
            day = day.plusDays(1)
        }
    }

    @Test
    fun `tanggal mulai di masa depan mengembalikan periode pertama dan berstatus upcoming`() {
        val today = LocalDate.of(2026, 12, 28)
        val futureWeekly = LocalDate.of(2027, 1, 5)
        val weeklyWindow = SpendLimitRules.windowOf(
            SpendLimitPeriod.CUSTOM_WEEKLY,
            today,
            anchorDate = futureWeekly,
        )
        assertEquals(PeriodWindow(LocalDate.of(2027, 1, 5), LocalDate.of(2027, 1, 11)), weeklyWindow)
        assertTrue(SpendLimitRules.isUpcoming(weeklyWindow, today))
        assertFalse(SpendLimitRules.isUpcoming(weeklyWindow, LocalDate.of(2027, 1, 5)))

        val futureMonthly = LocalDate.of(2027, 1, 31)
        val monthlyWindow = SpendLimitRules.windowOf(
            SpendLimitPeriod.CUSTOM_DATE,
            today,
            anchorDate = futureMonthly,
        )
        // Feb 2027 non-kabisat: nextStart dijepit ke 28 Feb, jadi periode pertama berakhir 27 Feb.
        assertEquals(PeriodWindow(LocalDate.of(2027, 1, 31), LocalDate.of(2027, 2, 27)), monthlyWindow)
        assertTrue(SpendLimitRules.isUpcoming(monthlyWindow, today))
        assertFalse(SpendLimitRules.isUpcoming(monthlyWindow, LocalDate.of(2027, 1, 31)))
    }

    @Test
    fun `periode per tanggal memakai anchorDate 30 dan 31 dengan clamping Februari 2026 dan 2028`() {
        val anchor30 = LocalDate.of(2026, 1, 30)
        // 2026 non-kabisat: Feb hanya 28 hari -> reset dijepit ke 28 Feb, lalu kembali ke 30 Mar.
        assertEquals(
            PeriodWindow(LocalDate.of(2026, 1, 30), LocalDate.of(2026, 2, 27)),
            SpendLimitRules.windowOf(SpendLimitPeriod.CUSTOM_DATE, LocalDate.of(2026, 2, 15), anchorDate = anchor30),
        )
        assertEquals(
            PeriodWindow(LocalDate.of(2026, 2, 28), LocalDate.of(2026, 3, 29)),
            SpendLimitRules.windowOf(SpendLimitPeriod.CUSTOM_DATE, LocalDate.of(2026, 3, 15), anchorDate = anchor30),
        )
        assertEquals(
            PeriodWindow(LocalDate.of(2026, 3, 30), LocalDate.of(2026, 4, 29)),
            SpendLimitRules.windowOf(SpendLimitPeriod.CUSTOM_DATE, LocalDate.of(2026, 4, 15), anchorDate = anchor30),
        )
        // 2028 kabisat: Feb 29 hari -> reset tanggal 30 dijepit ke 29 Feb, lalu kembali ke 30 Mar.
        assertEquals(
            PeriodWindow(LocalDate.of(2028, 2, 29), LocalDate.of(2028, 3, 29)),
            SpendLimitRules.windowOf(SpendLimitPeriod.CUSTOM_DATE, LocalDate.of(2028, 3, 10), anchorDate = anchor30),
        )
    }

    @Test
    fun `validasi menolak batas tanpa kategori, jumlah nol, tanggal mulai kosong, dan tanggal reset di luar 1 sampai 31`() {
        assertEquals(
            MsgKey.SPEND_LIMIT_CATEGORY_REQUIRED,
            SpendLimitRules.validate(SpendLimitDraft(null, Money(1L), SpendLimitPeriod.DAILY))?.key,
        )
        assertEquals(
            MsgKey.AMOUNT_NOT_POSITIVE,
            SpendLimitRules.validate(SpendLimitDraft(1L, Money(0L), SpendLimitPeriod.DAILY))?.key,
        )
        assertEquals(
            MsgKey.SPEND_LIMIT_DATE_REQUIRED,
            SpendLimitRules.validate(SpendLimitDraft(1L, Money(1L), SpendLimitPeriod.CUSTOM_WEEKLY, anchorDate = null))?.key,
        )
        assertNull(
            SpendLimitRules.validate(
                SpendLimitDraft(1L, Money(1L), SpendLimitPeriod.CUSTOM_WEEKLY, anchorDate = LocalDate.of(2026, 12, 28)),
            ),
        )
        assertEquals(
            MsgKey.SPEND_LIMIT_DAY_INVALID,
            SpendLimitRules.validate(SpendLimitDraft(1L, Money(1L), SpendLimitPeriod.CUSTOM_DATE, null))?.key,
        )
        assertEquals(
            MsgKey.SPEND_LIMIT_DAY_INVALID,
            SpendLimitRules.validate(SpendLimitDraft(1L, Money(1L), SpendLimitPeriod.CUSTOM_DATE, 0))?.key,
        )
        assertEquals(
            MsgKey.SPEND_LIMIT_DAY_INVALID,
            SpendLimitRules.validate(SpendLimitDraft(1L, Money(1L), SpendLimitPeriod.CUSTOM_DATE, 32))?.key,
        )
        assertNull(SpendLimitRules.validate(SpendLimitDraft(1L, Money(1L), SpendLimitPeriod.CUSTOM_DATE, 1)))
        assertNull(SpendLimitRules.validate(SpendLimitDraft(1L, Money(1L), SpendLimitPeriod.CUSTOM_DATE, 31)))
        assertNull(
            SpendLimitRules.validate(
                SpendLimitDraft(1L, Money(1L), SpendLimitPeriod.CUSTOM_DATE, anchorDate = LocalDate.of(2026, 1, 30)),
            ),
        )
        assertNull(SpendLimitRules.validate(SpendLimitDraft(1L, Money(1L), SpendLimitPeriod.DAILY)))
    }
}
