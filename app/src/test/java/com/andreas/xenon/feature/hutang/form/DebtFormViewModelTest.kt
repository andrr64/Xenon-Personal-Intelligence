package com.andreas.xenon.feature.hutang.form

import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.UserMessageException
import com.andreas.xenon.core.result.userMsg
import com.andreas.xenon.core.time.AppClock
import com.andreas.xenon.domain.model.ClassicDebtDraft
import com.andreas.xenon.domain.model.CustomSchedulePlanDraft
import com.andreas.xenon.domain.model.Debt
import com.andreas.xenon.domain.model.DebtEditDraft
import com.andreas.xenon.domain.model.DebtPaymentRecord
import com.andreas.xenon.domain.model.DebtPlan
import com.andreas.xenon.domain.model.DebtUrgency
import com.andreas.xenon.domain.model.InstallmentCategory
import com.andreas.xenon.domain.model.InstallmentPlanDraft
import com.andreas.xenon.domain.repository.DebtRepository
import com.andreas.xenon.domain.usecase.debt.DebtJsonImport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class DebtFormViewModelTest {
    private val clock = object : AppClock {
        override fun nowMillis(): Long = 1_792_195_200_000L
    }

    private class FakeDebts(
        private val rows: List<Debt> = emptyList(),
        private val planRows: List<DebtPlan> = emptyList(),
    ) : DebtRepository {
        val imports = mutableListOf<Triple<List<ClassicDebtDraft>, List<InstallmentPlanDraft>, List<CustomSchedulePlanDraft>>>()
        val edits = mutableListOf<Pair<Long, DebtEditDraft>>()
        var importError: UserMessageException? = null

        override fun observeDebts(): Flow<List<Debt>> = flowOf(rows)
        override fun observePlans(): Flow<List<DebtPlan>> = flowOf(planRows)
        override suspend fun debt(id: Long): Debt? = rows.find { it.id == id }
        override suspend fun plan(id: Long): DebtPlan? = planRows.find { it.id == id }
        override suspend fun installments(planId: Long): List<Debt> = rows.filter { it.planId == planId }
        override suspend fun createClassic(draft: ClassicDebtDraft): Long = 1L
        override suspend fun updateDebt(id: Long, draft: DebtEditDraft) {
            edits += id to draft
        }
        override suspend fun createPlan(draft: InstallmentPlanDraft): Long = 1L
        override suspend fun importDebts(
            classic: List<ClassicDebtDraft>,
            plans: List<InstallmentPlanDraft>,
            customPlans: List<CustomSchedulePlanDraft>,
        ) {
            importError?.let { throw it }
            imports += Triple(classic, plans, customPlans)
        }
        override suspend fun deleteDebt(id: Long) = Unit
        override suspend fun deletePlan(planId: Long) = Unit
        override fun observePayments(debtId: Long): Flow<List<DebtPaymentRecord>> = flowOf(emptyList())
        override suspend fun pay(debtId: Long, walletId: Long, amount: Money) = Unit
        override suspend fun payAll(payments: List<com.andreas.xenon.domain.model.DebtPayment>) = Unit
        override suspend fun unpay(debtId: Long) = Unit
    }

    private val validJson =
        """[{"judul":"Pinjaman Budi","kreditur":"Budi","jumlah":500000,"jatuh_tempo":"2026-11-20"},""" +
            """{"jenis":"cicilan","judul":"Kredit motor","kreditur":"Adira","pokok":600000,"tenor":6,""" +
            """"cicilan_per_bulan":100000,"cicilan_pertama":"2026-11-05"}]"""

    private fun vm(debts: FakeDebts = FakeDebts(), debtId: Long? = null, installment: Boolean = false) =
        DebtFormViewModel(debts, clock, debtId, installment)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun jsonKosong_tidakMenampilkanPratinjauAtauGalat() {
        val vm = vm()
        vm.onInputMode(DebtInputMode.JSON)
        vm.onJsonText("   ")
        assertTrue(vm.ui.value.jsonItems.isEmpty())
        assertTrue(vm.ui.value.jsonProblems.isEmpty())
    }

    @Test
    fun jsonValid_menampilkanPratinjauDenganUrutanAsli() {
        val vm = vm()
        vm.onInputMode(DebtInputMode.JSON)
        vm.onJsonText(validJson)
        val items = vm.ui.value.jsonItems
        assertEquals(2, items.size)
        assertTrue(items[0] is DebtJsonImport.Item.Classic)
        assertTrue(items[1] is DebtJsonImport.Item.Plan)
        assertTrue(vm.ui.value.jsonProblems.isEmpty())
    }

    @Test
    fun jsonInvalid_menampilkanGalatDenganNomorHutang() {
        val vm = vm()
        vm.onInputMode(DebtInputMode.JSON)
        vm.onJsonText(
            """[{"judul":"A","kreditur":"B","jumlah":1000,"jatuh_tempo":"2026-11-20"},""" +
                """{"judul":"","kreditur":"B","jumlah":1000,"jatuh_tempo":"2026-11-20"}]""",
        )
        assertTrue(vm.ui.value.jsonItems.isEmpty())
        assertEquals(listOf(2), vm.ui.value.jsonProblems.map { it.index })
    }

    @Test
    fun jsonBukanJson_menampilkanGalatTanpaNomor() {
        val vm = vm()
        vm.onInputMode(DebtInputMode.JSON)
        vm.onJsonText("bukan json")
        assertNull(vm.ui.value.jsonProblems.single().index)
    }

    @Test
    fun simpanJson_mengirimSemuaHutangSekaligus() {
        val debts = FakeDebts()
        val vm = vm(debts)
        vm.onInputMode(DebtInputMode.JSON)
        vm.onJsonText(validJson)
        vm.save()
        assertTrue(vm.ui.value.saved)
        val (classic, plans, customPlans) = debts.imports.single()
        assertEquals(1, classic.size)
        assertEquals("Pinjaman Budi", classic.single().title)
        assertEquals(1, plans.size)
        assertEquals(6, plans.single().tenor)
        assertTrue(customPlans.isEmpty())
    }

    @Test
    fun simpanJson_tanpaPratinjau_tidakMemanggilRepository() {
        val debts = FakeDebts()
        val vm = vm(debts)
        vm.onInputMode(DebtInputMode.JSON)
        vm.save()
        assertTrue(debts.imports.isEmpty())
        assertFalse(vm.ui.value.saved)
    }

    @Test
    fun simpanJson_galatRepository_tidakMenandaiSelesaiDanMenampilkanGalat() {
        val debts = FakeDebts().apply {
            importError = UserMessageException(userMsg(MsgKey.DEBT_TITLE_INVALID, 60))
        }
        val vm = vm(debts)
        vm.onInputMode(DebtInputMode.JSON)
        vm.onJsonText(validJson)
        vm.save()
        assertFalse(vm.ui.value.saved)
        assertFalse(vm.ui.value.busy)
        assertNotNull(vm.ui.value.error)
    }

    @Test
    fun ubahCicilan_memuatJenisDariIndukDanMengirimJenisBaru() {
        val installment = Debt(
            id = 1L,
            planId = 10L,
            installmentNo = 1,
            title = "Kredit",
            description = "",
            creditor = "Adira",
            urgency = DebtUrgency.PRIMER,
            amount = Money(100_000),
            dueDate = LocalDate.of(2026, 11, 5),
            paidAt = null,
        )
        val plan = DebtPlan(
            id = 10L,
            title = "Kredit",
            description = "",
            creditor = "Adira",
            category = InstallmentCategory.KREDIT,
            urgency = DebtUrgency.PRIMER,
            principal = Money(600_000),
            interestBps = 0,
            tenor = 6,
            firstDueDate = LocalDate.of(2026, 11, 5),
        )
        val debts = FakeDebts(rows = listOf(installment), planRows = listOf(plan))
        val vm = vm(debts, debtId = 1L)
        assertEquals(InstallmentCategory.KREDIT, vm.ui.value.category)

        vm.onCategory(InstallmentCategory.BNPL)
        vm.onTitle("Kredit baru")
        vm.save()

        val (id, draft) = debts.edits.single()
        assertEquals(1L, id)
        assertEquals("Kredit baru", draft.title)
        assertEquals(InstallmentCategory.BNPL, draft.category)
    }

    @Test
    fun ubahHutangSekaliBayar_tidakMengirimJenisCicilan() {
        val classic = Debt(
            id = 2L,
            planId = null,
            installmentNo = null,
            title = "Pinjaman Budi",
            description = "",
            creditor = "Budi",
            urgency = DebtUrgency.PRIMER,
            amount = Money(500_000),
            dueDate = LocalDate.of(2026, 11, 20),
            paidAt = null,
        )
        val debts = FakeDebts(rows = listOf(classic))
        val vm = vm(debts, debtId = 2L)
        vm.onTitle("Pinjaman Budi baru")
        vm.save()
        assertNull(debts.edits.single().second.category)
    }

    @Test
    fun ubahHutangSekaliBayar_bisaMengubahTanggalJatuhTempo() {
        val classic = Debt(
            id = 2L,
            planId = null,
            installmentNo = null,
            title = "Pinjaman Budi",
            description = "",
            creditor = "Budi",
            urgency = DebtUrgency.PRIMER,
            amount = Money(500_000),
            dueDate = LocalDate.of(2026, 11, 20),
            paidAt = null,
        )
        val debts = FakeDebts(rows = listOf(classic))
        val vm = vm(debts, debtId = 2L)
        assertTrue(vm.ui.value.editable.dueDate)
        assertFalse(vm.ui.value.editable.principal)
        assertFalse(vm.ui.value.editable.urgency)

        val newDate = LocalDate.of(2026, 12, 1)
        vm.onDate(newDate)
        vm.save()

        val (id, draft) = debts.edits.single()
        assertEquals(2L, id)
        assertEquals(newDate, draft.dueDate)
    }

    @Test
    fun ubahHutangLunas_tidakBisaMengubahTanggalJatuhTempo() {
        val paid = Debt(
            id = 3L,
            planId = null,
            installmentNo = null,
            title = "Pinjaman Lunas",
            description = "",
            creditor = "Budi",
            urgency = DebtUrgency.PRIMER,
            amount = Money(500_000),
            dueDate = LocalDate.of(2026, 11, 20),
            paidAt = 1_700_000_000_000L,
        )
        val debts = FakeDebts(rows = listOf(paid))
        val vm = vm(debts, debtId = 3L)
        assertFalse(vm.ui.value.editable.dueDate)

        vm.onDate(LocalDate.of(2026, 12, 1))
        vm.save()

        val (id, draft) = debts.edits.single()
        assertNull(draft.dueDate)
    }

    @Test
    fun jsonMode_langsungTerbukaDiModeJsonDanMenyimpanJadwalVariabel() {
        val debts = FakeDebts()
        val vm = DebtFormViewModel(debts, clock, debtId = null, installment = false, jsonMode = true)
        assertEquals(DebtInputMode.JSON, vm.ui.value.inputMode)

        vm.onJsonText(
            """{"hutang":[{"jenis":"cicilan","judul":"Tagihan Akulaku","provider":"Akulaku","kategori":"BNPL",""" +
                """"jadwal":[{"jatuh_tempo":"2027-01-01","jumlah":1061075},{"jatuh_tempo":"2027-02-01","jumlah":820000}]}]}""",
        )
        vm.save()

        assertTrue(vm.ui.value.saved)
        val (classic, plans, customPlans) = debts.imports.single()
        assertTrue(classic.isEmpty())
        assertTrue(plans.isEmpty())
        assertEquals(1, customPlans.size)
        assertEquals("Akulaku", customPlans.single().creditor)
        assertEquals(2, customPlans.single().entries.size)
    }
}
