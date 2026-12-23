package com.andreas.xenon.feature.hutang

import com.andreas.xenon.core.money.Money
import com.andreas.xenon.domain.model.Debt
import com.andreas.xenon.domain.model.DebtPlan
import com.andreas.xenon.domain.model.DebtUrgency
import com.andreas.xenon.domain.model.InstallmentCategory
import com.andreas.xenon.domain.usecase.debt.HutangFilter
import com.andreas.xenon.domain.usecase.debt.HutangItem
import com.andreas.xenon.domain.usecase.debt.HutangKindFilter
import com.andreas.xenon.domain.usecase.debt.HutangOverview
import com.andreas.xenon.domain.usecase.debt.HutangStatusFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class HutangOverviewTest {
    private val today = LocalDate.of(2026, 10, 17)

    private fun debt(
        id: Long,
        creditor: String,
        amount: Long,
        due: LocalDate,
        paid: Boolean = false,
        urgency: DebtUrgency = DebtUrgency.PRIMER,
        planId: Long? = null,
        installmentNo: Int? = null,
    ) = Debt(
        id = id,
        planId = planId,
        installmentNo = installmentNo,
        title = "Hutang $id",
        description = "",
        creditor = creditor,
        urgency = urgency,
        amount = Money(amount),
        dueDate = due,
        paidAt = if (paid) 1L else null,
    )

    private fun single(
        id: Long,
        creditor: String,
        amount: Long,
        due: LocalDate,
        paid: Boolean = false,
        urgency: DebtUrgency = DebtUrgency.PRIMER,
    ) = HutangItem.Single(debt(id, creditor, amount, due, paid, urgency))

    private fun plan(
        planId: Long,
        creditor: String,
        installments: List<Debt>,
        urgency: DebtUrgency = DebtUrgency.PRIMER,
    ) = HutangItem.Plan(
        DebtPlan(
            id = planId,
            title = "Kredit $planId",
            description = "",
            creditor = creditor,
            category = InstallmentCategory.KREDIT,
            urgency = urgency,
            principal = Money(600_000),
            interestBps = 0,
            tenor = installments.size,
            firstDueDate = installments.first().dueDate,
        ),
        installments,
    )

    @Test
    fun filterBawaan_tidakMenyaringApaPun() {
        val items = listOf(single(1, "Budi", 100, today), single(2, "Adira", 200, today))
        assertEquals(items, HutangOverview.filter(items, HutangFilter(), today))
        assertFalse(HutangFilter().isActive)
        assertTrue(HutangFilter(creditor = "Budi").isActive)
    }

    @Test
    fun filterKreditur_tanpaMembedakanHurufBesarKecil() {
        val items = listOf(
            single(1, "Budi", 100, today),
            single(2, "BUDI", 100, today),
            single(3, "Adira", 100, today),
        )
        val result = HutangOverview.filter(items, HutangFilter(creditor = "budi"), today)
        assertEquals(listOf(1L, 2L), result.map { (it as HutangItem.Single).debt.id })
    }

    @Test
    fun filterStatus_belumLunasDanLunas() {
        val items = listOf(
            single(1, "Budi", 100, today.plusDays(5)),
            single(2, "Budi", 100, today.plusDays(5), paid = true),
        )
        val unpaid = HutangOverview.filter(items, HutangFilter(status = HutangStatusFilter.BELUM_LUNAS), today)
        val paid = HutangOverview.filter(items, HutangFilter(status = HutangStatusFilter.LUNAS), today)
        assertEquals(listOf(1L), unpaid.map { (it as HutangItem.Single).debt.id })
        assertEquals(listOf(2L), paid.map { (it as HutangItem.Single).debt.id })
    }

    @Test
    fun filterStatus_lewatTempoHanyaYangBelumLunasDanSudahJatuhTempo() {
        val items = listOf(
            single(1, "Budi", 100, today.minusDays(3)),
            single(2, "Budi", 100, today.plusDays(3)),
            single(3, "Budi", 100, today.minusDays(3), paid = true),
        )
        val overdue = HutangOverview.filter(items, HutangFilter(status = HutangStatusFilter.LEWAT_TEMPO), today)
        assertEquals(listOf(1L), overdue.map { (it as HutangItem.Single).debt.id })
    }

    @Test
    fun filterJenis_sekaliDanCicilan() {
        val items = listOf(
            single(1, "Budi", 100, today),
            plan(10, "Adira", listOf(debt(11, "Adira", 100, today, planId = 10, installmentNo = 1))),
        )
        val sekali = HutangOverview.filter(items, HutangFilter(kind = HutangKindFilter.SEKALI), today)
        val cicilan = HutangOverview.filter(items, HutangFilter(kind = HutangKindFilter.CICILAN), today)
        assertTrue(sekali.single() is HutangItem.Single)
        assertTrue(cicilan.single() is HutangItem.Plan)
    }

    @Test
    fun filterUrgensi_sesuaiBarisAtauInduk() {
        val items = listOf(
            single(1, "Budi", 100, today, urgency = DebtUrgency.PRIMER),
            single(2, "Budi", 100, today, urgency = DebtUrgency.SEKUNDER),
            plan(10, "Adira", listOf(debt(11, "Adira", 100, today, planId = 10, installmentNo = 1)), DebtUrgency.TERSIER),
        )
        val tersier = HutangOverview.filter(items, HutangFilter(urgency = DebtUrgency.TERSIER), today)
        assertEquals(1, tersier.size)
        assertTrue(tersier.single() is HutangItem.Plan)
    }

    @Test
    fun cicilan_mengikutiKrediturInduk() {
        val items = listOf(
            plan(10, "Adira", listOf(debt(11, "Adira", 100, today, planId = 10, installmentNo = 1))),
            single(2, "Budi", 100, today),
        )
        val result = HutangOverview.filter(items, HutangFilter(creditor = "Adira"), today)
        assertEquals(1, result.size)
        assertEquals("Adira", HutangOverview.creditorOf(result.single()))
    }

    @Test
    fun cicilanLewatTempo_cukupSatuAngsuranLewat() {
        val items = listOf(
            plan(
                10,
                "Adira",
                listOf(
                    debt(11, "Adira", 100, today.minusDays(40), paid = true, planId = 10, installmentNo = 1),
                    debt(12, "Adira", 100, today.minusDays(10), planId = 10, installmentNo = 2),
                ),
            ),
        )
        val result = HutangOverview.filter(items, HutangFilter(status = HutangStatusFilter.LEWAT_TEMPO), today)
        assertEquals(1, result.size)
    }

    @Test
    fun filterGabungan_mengikutiSemuaPilihan() {
        val items = listOf(
            single(1, "Budi", 100, today.minusDays(2), urgency = DebtUrgency.PRIMER),
            single(2, "Budi", 100, today.plusDays(2), urgency = DebtUrgency.PRIMER),
            single(3, "Adira", 100, today.minusDays(2), urgency = DebtUrgency.PRIMER),
        )
        val result = HutangOverview.filter(
            items,
            HutangFilter(
                status = HutangStatusFilter.LEWAT_TEMPO,
                kind = HutangKindFilter.SEKALI,
                creditor = "Budi",
                urgency = DebtUrgency.PRIMER,
            ),
            today,
        )
        assertEquals(listOf(1L), result.map { (it as HutangItem.Single).debt.id })
    }

    @Test
    fun creditors_unikTanpaHurufBesarKecilDanDiurutkan() {
        val items = listOf(
            single(1, "budi", 100, today),
            single(2, "Adira", 100, today),
            single(3, "BUDI", 100, today),
            single(4, "Shopee", 100, today),
        )
        assertEquals(listOf("Adira", "budi", "Shopee"), HutangOverview.creditors(items))
    }

    @Test
    fun sisaPerKreditur_terbesarDulu_danTanpaSisaDilewati() {
        val items = listOf(
            single(1, "Budi", 100_000, today),
            single(2, "Budi", 50_000, today),
            plan(
                10,
                "Adira",
                listOf(
                    debt(11, "Adira", 100_000, today.plusMonths(1), planId = 10, installmentNo = 1),
                    debt(12, "Adira", 100_000, today.plusMonths(2), planId = 10, installmentNo = 2),
                    debt(13, "Adira", 100_000, today.plusMonths(3), paid = true, planId = 10, installmentNo = 3),
                ),
            ),
            single(3, "Shopee", 70_000, today, paid = true),
        )
        val shares = HutangOverview.outstandingByCreditor(items)
        assertEquals(listOf("Adira", "Budi"), shares.map { it.name })
        assertEquals(listOf(Money(200_000), Money(150_000)), shares.map { it.amount })
        assertFalse(shares.any { it.isOther })
    }

    @Test
    fun sisaPerKreditur_krediturSisaDigabungKeLainnya() {
        val items = listOf(
            single(1, "A", 400, today),
            single(2, "B", 300, today),
            single(3, "C", 200, today),
            single(4, "D", 100, today),
        )
        val shares = HutangOverview.outstandingByCreditor(items, maxNamed = 2)
        assertEquals(3, shares.size)
        assertEquals(listOf("A", "B"), shares.take(2).map { it.name })
        assertTrue(shares.last().isOther)
        assertEquals(Money(300), shares.last().amount)
    }

    @Test
    fun jatuhTempoPerBulan_memisahkanLunasDanBelumLunas() {
        val items = listOf(
            single(1, "Budi", 100, LocalDate.of(2026, 10, 20)),
            single(2, "Budi", 50, LocalDate.of(2026, 10, 25), paid = true),
            single(3, "Budi", 30, LocalDate.of(2026, 12, 1)),
        )
        val months = HutangOverview.dueByMonth(items, today)
        assertEquals(12, months.size)
        assertEquals(YearMonth.of(2026, 10), months.first().month)
        assertEquals(Money(50), months.first().paid)
        assertEquals(Money(100), months.first().unpaid)
        val dec = months.single { it.month == YearMonth.of(2026, 12) }
        assertEquals(Money(30), dec.unpaid)
    }

    @Test
    fun jatuhTempoPerBulan_tunggakanMasukBulanIni() {
        val items = listOf(single(1, "Budi", 70, LocalDate.of(2026, 8, 1)))
        val oct = HutangOverview.dueByMonth(items, today).first()
        assertEquals(Money(70), oct.unpaid)
    }

    @Test
    fun jatuhTempoPerBulan_pelunasanBulanLampauDiabaikan() {
        val items = listOf(single(1, "Budi", 70, LocalDate.of(2026, 8, 1), paid = true))
        val oct = HutangOverview.dueByMonth(items, today).first()
        assertEquals(Money.ZERO, oct.paid)
        assertEquals(Money.ZERO, oct.unpaid)
    }

    @Test
    fun jatuhTempoPerBulan_diluarJendelaTidakDihitung() {
        val items = listOf(single(1, "Budi", 70, LocalDate.of(2027, 12, 1)))
        val months = HutangOverview.dueByMonth(items, today)
        assertTrue(months.all { it.unpaid == Money.ZERO && it.paid == Money.ZERO })
    }

    @Test
    fun jatuhTempoPerBulan_cicilanDihitungPerAngsuran() {
        val items = listOf(
            plan(
                10,
                "Adira",
                listOf(
                    debt(11, "Adira", 100, LocalDate.of(2026, 10, 5), paid = true, planId = 10, installmentNo = 1),
                    debt(12, "Adira", 100, LocalDate.of(2026, 11, 5), planId = 10, installmentNo = 2),
                    debt(13, "Adira", 100, LocalDate.of(2026, 12, 5), planId = 10, installmentNo = 3),
                ),
            ),
        )
        val months = HutangOverview.dueByMonth(items, today)
        assertEquals(Money(100), months[0].paid)
        assertEquals(Money.ZERO, months[0].unpaid)
        assertEquals(Money(100), months[1].unpaid)
        assertEquals(Money(100), months[2].unpaid)
    }

    @Test
    fun ringkasanBulananPerKreditur_menjumlahkanSemuaTagihanTanpaPeduliHurufBesar() {
        val spayPlan = DebtPlan(
            id = 20L,
            title = "HP Baru",
            description = "",
            creditor = "SPayLater",
            category = InstallmentCategory.BNPL,
            urgency = DebtUrgency.SEKUNDER,
            principal = Money(600),
            interestBps = 0,
            tenor = 2,
            firstDueDate = LocalDate.of(2026, 10, 5),
        )
        val rows = listOf(
            debt(1, "spaylater", 200, LocalDate.of(2026, 10, 10)),
            debt(2, "SPAYLATER", 300, LocalDate.of(2026, 10, 20), planId = 20L, installmentNo = 1),
            debt(3, "Kredivo", 400, LocalDate.of(2026, 10, 22)),
            debt(4, "Kredivo", 150, LocalDate.of(2026, 10, 25), paid = true),
            debt(5, "SPayLater", 300, LocalDate.of(2026, 11, 20), planId = 20L, installmentNo = 2),
        )

        val oct = HutangOverview.creditorMonthSummaries(rows, listOf(spayPlan), YearMonth.of(2026, 10), today)
        assertEquals(2, oct.size)

        val spay = oct.first { it.creditor.equals("SPayLater", ignoreCase = true) }
        assertEquals(Money(500), spay.total)
        assertEquals(Money.ZERO, spay.paid)
        assertEquals(Money(500), spay.remaining)
        assertEquals(2, spay.debtCount)
        assertEquals(2, spay.unpaidCount)

        val kredivo = oct.first { it.creditor == "Kredivo" }
        assertEquals(Money(550), kredivo.total)
        assertEquals(Money(400), kredivo.remaining)
        assertEquals(Money(150), kredivo.paid)
        assertEquals(2, kredivo.debtCount)
        assertEquals(1, kredivo.unpaidCount)

        // Sorted by remaining descending: SPayLater (500) before Kredivo (400)
        assertEquals("spaylater", oct[0].creditor.lowercase())
        assertEquals("kredivo", oct[1].creditor.lowercase())

        val nov = HutangOverview.creditorMonthSummaries(rows, listOf(spayPlan), YearMonth.of(2026, 11), today)
        assertEquals(1, nov.size)
        assertEquals(Money(300), nov.single().remaining)
    }

    @Test
    fun ringkasanBulananPerKreditur_tunggakanBulanLaluMasukBulanBerjalan() {
        val rows = listOf(
            debt(1, "Kredivo", 250, LocalDate.of(2026, 9, 10)),
            debt(2, "Kredivo", 100, LocalDate.of(2026, 9, 15), paid = true),
            debt(3, "Kredivo", 150, LocalDate.of(2026, 10, 20)),
        )

        val oct = HutangOverview.creditorMonthSummaries(rows, emptyList(), YearMonth.of(2026, 10), today)
        assertEquals(1, oct.size)
        val kredivo = oct.single()
        assertEquals(Money(400), kredivo.total)
        assertEquals(Money(400), kredivo.remaining)
        assertEquals(2, kredivo.debtCount)
        assertEquals(1, kredivo.overdueCount)

        // Bulan depan hanya melihat tagihan bulan depan, tidak menyeret tunggakan masa lalu
        val nov = HutangOverview.creditorMonthSummaries(rows, emptyList(), YearMonth.of(2026, 11), today)
        assertTrue(nov.isEmpty())
    }

    @Test
    fun ringkasanBulananPerKreditur_pembayaranSebagianDanFilterBerjalanBenar() {
        val partialDebt = debt(1, "Budi", 500, LocalDate.of(2026, 10, 20)).copy(paidAmount = Money(200))
        val rows = listOf(
            partialDebt,
            debt(2, "Adira", 300, LocalDate.of(2026, 10, 22), planId = 10L, installmentNo = 1),
        )
        val filter = HutangFilter(kind = HutangKindFilter.SEKALI, status = HutangStatusFilter.BELUM_LUNAS)
        assertEquals(2, filter.activeCount())

        val filtered = HutangOverview.creditorMonthSummaries(rows, emptyList(), YearMonth.of(2026, 10), today, filter)
        assertEquals(1, filtered.size)
        assertEquals("Budi", filtered.single().creditor)
        assertEquals(Money(500), filtered.single().total)
        assertEquals(Money(200), filtered.single().paid)
        assertEquals(Money(300), filtered.single().remaining)
    }
}
