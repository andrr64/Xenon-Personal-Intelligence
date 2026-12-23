package com.andreas.xenon.feature.hutang.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.xenon.R
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.money.MoneyInput
import com.andreas.xenon.core.time.AppClock
import com.andreas.xenon.core.ui.state.launchBusy
import com.andreas.xenon.core.ui.state.stateInUi
import com.andreas.xenon.core.ui.text.UiText
import com.andreas.xenon.core.ui.text.uiText
import com.andreas.xenon.domain.model.Debt
import com.andreas.xenon.domain.model.DebtPaymentRecord
import com.andreas.xenon.domain.model.DebtPlan
import com.andreas.xenon.domain.model.Wallet
import com.andreas.xenon.domain.repository.DebtRepository
import com.andreas.xenon.domain.repository.WalletRepository
import com.andreas.xenon.domain.usecase.debt.DebtRules
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class DebtDetailUi(
    val loaded: Boolean = false,
    val today: LocalDate = LocalDate.of(1970, 1, 1),
    /** Hutang sekali bayar atau satu cicilan. Null bila yang dibuka adalah ringkasan cicilan. */
    val debt: Debt? = null,
    val plan: DebtPlan? = null,
    val installments: List<Debt> = emptyList(),
    /** Riwayat pembayaran hutang ini, dari yang paling lama. Kosong untuk ringkasan cicilan dan hutang yang tidak dibayar. */
    val payments: List<DebtPaymentRecord> = emptyList(),
    val wallets: List<Wallet> = emptyList(),
    val pickingWallet: Boolean = false,
    /** Nominal yang menunggu pilihan dompet. Null berarti sisa penuh. */
    val pendingAmount: Money? = null,
    val partialOpen: Boolean = false,
    /** Digit nominal di dialog bayar sebagian. */
    val partialDigits: String = "",
    val busy: Boolean = false,
    val deleted: Boolean = false,
)

class DebtDetailViewModel(
    private val debts: DebtRepository,
    private val wallets: WalletRepository,
    private val clock: AppClock,
    private val debtId: Long,
    private val planId: Long,
) : ViewModel() {
    private val local = MutableStateFlow(DebtDetailUi())

    val messages = MutableSharedFlow<UiText>(extraBufferCapacity = 4)

    val ui: StateFlow<DebtDetailUi> = combine(
        debts.observeDebts(),
        debts.observePlans(),
        historyOf(debtId),
        local,
    ) { rows, plans, history, state ->
        val debt = if (debtId > 0) rows.find { it.id == debtId } else null
        val plan = if (planId > 0) plans.find { it.id == planId } else debt?.planId?.let { id -> plans.find { it.id == id } }
        val installments = if (plan != null) rows.filter { it.planId == plan.id }.sortedBy { it.installmentNo } else emptyList()
        state.copy(
            loaded = true,
            today = clock.today(),
            debt = debt,
            plan = plan,
            installments = installments,
            payments = history,
        )
    }.stateInUi(viewModelScope, DebtDetailUi())

    init {
        viewModelScope.launch {
            local.update { it.copy(wallets = activeWallets()) }
        }
    }

    /**
     * Tandai lunas, atau bayar [amount] bila diisi. Bila hanya ada satu dompet aktif, langsung dipakai. Bila lebih,
     * pengguna memilih dulu.
     */
    fun requestPay(amount: Money? = null) {
        val current = ui.value
        val debt = current.debt ?: return
        val choice = DebtRules.payerWallet(current.wallets.map { it.id }, chosen = null)
        if (choice != null) {
            pay(debt.id, choice, amount ?: debt.remaining)
        } else {
            local.update { it.copy(pickingWallet = true, pendingAmount = amount) }
        }
    }

    fun payWith(walletId: Long) {
        val current = ui.value
        val debt = current.debt ?: return
        pay(debt.id, walletId, current.pendingAmount ?: debt.remaining)
    }

    fun dismissPicker() {
        local.update { it.copy(pickingWallet = false, pendingAmount = null) }
    }

    fun openPartial() {
        local.update { it.copy(partialOpen = true, partialDigits = "") }
    }

    fun dismissPartial() {
        local.update { it.copy(partialOpen = false) }
    }

    fun onPartialDigits(digits: String) {
        local.update { it.copy(partialDigits = MoneyInput.normalize(digits)) }
    }

    /** Bayar sebagian dari dialog. Nominal kosong atau nol ditolak di sini; batas sisa dicek repository. */
    fun confirmPartial() {
        val amount = MoneyInput.parse(local.value.partialDigits)
        if (amount == null) {
            viewModelScope.launch { messages.emit(uiText(R.string.msg_debt_partial_not_positive)) }
            return
        }
        local.update { it.copy(partialOpen = false) }
        requestPay(amount)
    }

    private fun pay(debtId: Long, walletId: Long, amount: Money) = launchAction {
        debts.pay(debtId, walletId, amount)
        local.update { it.copy(pickingWallet = false, pendingAmount = null) }
        val settled = debts.debt(debtId)?.isPaid == true
        messages.emit(uiText(if (settled) R.string.hutang_paid_message else R.string.hutang_partial_message))
    }

    fun unpay() {
        val debt = ui.value.debt ?: return
        launchAction {
            debts.unpay(debt.id)
            messages.emit(uiText(R.string.hutang_unpaid_message))
        }
    }

    /** Menghapus hutang sekali bayar, atau seluruh cicilan bila yang dibuka adalah kredit cicilan. */
    fun delete() {
        val current = ui.value
        launchAction {
            val plan = current.plan
            if (plan != null && current.debt == null) debts.deletePlan(plan.id) else debts.deleteDebt(debtId)
            local.update { it.copy(deleted = true) }
            messages.emit(uiText(R.string.hutang_deleted_message))
        }
    }

    private fun launchAction(block: suspend () -> Unit) = launchBusy(
        state = local,
        setBusy = { s, busy -> s.copy(busy = busy) },
        onError = { messages.emit(it) },
        block = block,
    )

    private fun historyOf(id: Long): Flow<List<DebtPaymentRecord>> =
        if (id > 0) debts.observePayments(id) else flowOf(emptyList())

    private suspend fun activeWallets(): List<Wallet> = wallets.wallets().filter { !it.isArchived }
}
