package com.andreas.smartmoney.feature.hutang

import com.andreas.smartmoney.core.ui.state.StateCompute
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.time.AppClock
import com.andreas.smartmoney.domain.model.ClassicDebtDraft
import com.andreas.smartmoney.domain.model.Debt
import com.andreas.smartmoney.domain.model.DebtEditDraft
import com.andreas.smartmoney.domain.model.DebtPayment
import com.andreas.smartmoney.domain.model.DebtPaymentRecord
import com.andreas.smartmoney.domain.model.DebtPlan
import com.andreas.smartmoney.domain.model.DebtUrgency
import com.andreas.smartmoney.domain.model.InstallmentPlanDraft
import com.andreas.smartmoney.domain.model.Wallet
import com.andreas.smartmoney.domain.model.WalletDraft
import com.andreas.smartmoney.domain.model.WalletType
import com.andreas.smartmoney.domain.model.WalletWithBalance
import com.andreas.smartmoney.domain.repository.DebtRepository
import com.andreas.smartmoney.domain.repository.WalletRepository
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/** Alur sheet "lunasi bulan ini": centang, sumber dana, dan konfirmasi. Tanggal uji: 17 Oktober 2026. */
@OptIn(ExperimentalCoroutinesApi::class)
class HutangPayMonthTest {
    private val clock = object : AppClock {
        override fun nowMillis(): Long = 1_792_195_200_000L
    }
    private val tunai = Wallet(id = 1L, name = "Tunai", type = WalletType.CASH, colorHex = null, isArchived = false)
    private val bca = Wallet(id = 2L, name = "BCA", type = WalletType.BANK, colorHex = null, isArchived = false)

    private class FakeDebts(private val rows: List<Debt>) : DebtRepository {
        val payments = mutableListOf<DebtPayment>()

        override fun observeDebts(): Flow<List<Debt>> = flowOf(rows)
        override fun observePlans(): Flow<List<DebtPlan>> = flowOf(emptyList())
        override suspend fun debt(id: Long): Debt? = rows.find { it.id == id }
        override suspend fun plan(id: Long): DebtPlan? = null
        override suspend fun installments(planId: Long): List<Debt> = emptyList()
        override suspend fun createClassic(draft: ClassicDebtDraft): Long = 1L
        override suspend fun updateDebt(id: Long, draft: DebtEditDraft) = Unit
        override suspend fun createPlan(draft: InstallmentPlanDraft): Long = 1L
        override suspend fun importDebts(classic: List<ClassicDebtDraft>, plans: List<InstallmentPlanDraft>) = Unit
        override suspend fun deleteDebt(id: Long) = Unit
        override suspend fun deletePlan(planId: Long) = Unit
        override fun observePayments(debtId: Long): Flow<List<DebtPaymentRecord>> = flowOf(emptyList())
        override suspend fun pay(debtId: Long, walletId: Long, amount: Money) = Unit
        override suspend fun payAll(payments: List<DebtPayment>) {
            this.payments.addAll(payments)
        }
        override suspend fun unpay(debtId: Long) = Unit
    }

    private class FakeWallets(private val all: List<Wallet>) : WalletRepository {
        override fun observeWallets(): Flow<List<WalletWithBalance>> = flowOf(emptyList())
        override fun observeWallet(id: Long): Flow<WalletWithBalance?> = flowOf(null)
        override fun observeNetWorth(): Flow<Money> = flowOf(Money.ZERO)
        override suspend fun wallets(): List<Wallet> = all
        override suspend fun create(draft: WalletDraft): Long = 1L
        override suspend fun update(id: Long, draft: WalletDraft) = Unit
        override suspend fun archive(id: Long) = Unit
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        StateCompute.dispatcher = UnconfinedTestDispatcher()
    }

    @After
    fun tearDown() {
        StateCompute.dispatcher = Dispatchers.Default
        Dispatchers.resetMain()
    }

    @Test
    fun bukaSheetMencentangSemuaYangJatuhTempoBulanIniDanMemakaiDompetTunggal() = runTest {
        val vm = HutangViewModel(FakeDebts(listOf(debt(1, oct(10)), debt(2, oct(20)))), FakeWallets(listOf(tunai)), clock)
        subscribe(vm)

        vm.openPayMonth()

        val sheet = vm.payMonth.value
        assertTrue(sheet.open)
        assertEquals(setOf(1L, 2L), sheet.checked)
        assertEquals(mapOf(1L to tunai.id, 2L to tunai.id), sheet.sources)
    }

    @Test
    fun konfirmasiMelunasiHanyaYangTercentangDenganSumberMasing() = runTest {
        val debts = FakeDebts(listOf(debt(1, oct(10)), debt(2, oct(20)), debt(3, oct(25))))
        val vm = HutangViewModel(debts, FakeWallets(listOf(tunai, bca)), clock)
        subscribe(vm)

        vm.openPayMonth()
        vm.toggleChecked(2L)
        vm.setSource(1L, tunai.id)
        vm.setSource(3L, bca.id)
        vm.confirmPayMonth()

        assertEquals(
            listOf(DebtPayment(1L, tunai.id, Money(100_000L)), DebtPayment(3L, bca.id, Money(100_000L))),
            debts.payments,
        )
        assertFalse(vm.payMonth.value.open)
    }

    @Test
    fun konfirmasiDitolakSelamaAdaHutangTercentangYangBelumPunyaSumber() = runTest {
        val debts = FakeDebts(listOf(debt(1, oct(10)), debt(2, oct(20))))
        val vm = HutangViewModel(debts, FakeWallets(listOf(tunai, bca)), clock)
        subscribe(vm)

        vm.openPayMonth()
        vm.setSource(1L, tunai.id)
        vm.confirmPayMonth()

        assertTrue(debts.payments.isEmpty())
        assertTrue(vm.payMonth.value.open)
    }

    @Test
    fun nominalTotalDibagiRataKeHutangYangTercentang() = runTest {
        val debts = FakeDebts(listOf(debt(1, oct(10)), debt(2, oct(20))))
        val vm = HutangViewModel(debts, FakeWallets(listOf(tunai, bca)), clock)
        subscribe(vm)

        vm.openPayMonth()
        vm.setSourceForChecked(tunai.id)
        vm.setTotal("150000")
        vm.confirmPayMonth()

        assertEquals(
            listOf(DebtPayment(1L, tunai.id, Money(75_000L)), DebtPayment(2L, tunai.id, Money(75_000L))),
            debts.payments,
        )
    }

    @Test
    fun sumberUntukSemuaMengisiSemuaYangTercentang() = runTest {
        val vm = HutangViewModel(FakeDebts(listOf(debt(1, oct(10)), debt(2, oct(20)))), FakeWallets(listOf(tunai, bca)), clock)
        subscribe(vm)

        vm.openPayMonth()
        vm.toggleChecked(1L)
        vm.setSourceForChecked(bca.id)

        assertEquals(mapOf(2L to bca.id), vm.payMonth.value.sources)
    }

    @Test
    fun filterKrediturMembatasiYangDicentangDanTidakAdaTagihanTidakMembukaSheet() = runTest {
        val debts = FakeDebts(listOf(debt(1, oct(10), creditor = "Kredivo"), debt(2, oct(12), creditor = "BCA")))
        val vm = HutangViewModel(debts, FakeWallets(listOf(tunai)), clock)
        subscribe(vm)

        vm.onCreditor("Kredivo")
        vm.openPayMonth()
        assertEquals(setOf(1L), vm.payMonth.value.checked)

        vm.onCreditor("Shopee")
        vm.dismissPayMonth()
        vm.openPayMonth()
        assertFalse(vm.payMonth.value.open)
    }

    private fun TestScope.subscribe(vm: HutangViewModel) {
        // ui memakai WhileSubscribed, jadi harus ada pelanggan agar ui.value terisi. Pelanggan dijalankan
        // langsung dan scheduler dijalankan sampai selesai, supaya ui.value sudah berisi sebelum tes lanjut.
        backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) { vm.ui.collect {} }
        runCurrent()
    }

    private fun oct(day: Int): LocalDate = LocalDate.of(2026, 10, day)

    private fun debt(id: Long, due: LocalDate, creditor: String = "Kredivo") = Debt(
        id = id,
        planId = null,
        installmentNo = null,
        title = "h$id",
        description = "",
        creditor = creditor,
        urgency = DebtUrgency.TERSIER,
        amount = Money(100_000L),
        dueDate = due,
        paidAt = null,
    )
}
