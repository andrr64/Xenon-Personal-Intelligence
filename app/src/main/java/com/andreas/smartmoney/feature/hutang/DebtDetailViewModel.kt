package com.andreas.smartmoney.feature.hutang

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.money.MoneyInput
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.time.AppClock
import com.andreas.smartmoney.core.ui.text.UiText
import com.andreas.smartmoney.core.ui.text.uiText
import com.andreas.smartmoney.core.ui.text.toUiText
import com.andreas.smartmoney.domain.model.Debt
import com.andreas.smartmoney.domain.model.DebtPaymentRecord
import com.andreas.smartmoney.domain.model.DebtPlan
import com.andreas.smartmoney.domain.model.Wallet
import com.andreas.smartmoney.domain.repository.DebtRepository
import com.andreas.smartmoney.domain.repository.WalletRepository
import com.andreas.smartmoney.domain.usecase.DebtRules
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import com.andreas.smartmoney.core.ui.state.stateInUi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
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
            local.value = local.value.copy(wallets = activeWallets())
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
            local.value = local.value.copy(pickingWallet = true, pendingAmount = amount)
        }
    }

    fun payWith(walletId: Long) {
        val current = ui.value
        val debt = current.debt ?: return
        pay(debt.id, walletId, current.pendingAmount ?: debt.remaining)
    }

    fun dismissPicker() {
        local.value = local.value.copy(pickingWallet = false, pendingAmount = null)
    }

    fun openPartial() {
        local.value = local.value.copy(partialOpen = true, partialDigits = "")
    }

    fun dismissPartial() {
        local.value = local.value.copy(partialOpen = false)
    }

    fun onPartialDigits(digits: String) {
        local.value = local.value.copy(partialDigits = MoneyInput.normalize(digits))
    }

    /** Bayar sebagian dari dialog. Nominal kosong atau nol ditolak di sini; batas sisa dicek repository. */
    fun confirmPartial() {
        val amount = MoneyInput.parse(local.value.partialDigits)
        if (amount == null) {
            viewModelScope.launch { messages.emit(uiText(R.string.msg_debt_partial_not_positive)) }
            return
        }
        local.value = local.value.copy(partialOpen = false)
        requestPay(amount)
    }

    private fun pay(debtId: Long, walletId: Long, amount: Money) {
        viewModelScope.launch {
            local.value = local.value.copy(busy = true)
            try {
                debts.pay(debtId, walletId, amount)
                local.value = local.value.copy(pickingWallet = false, pendingAmount = null)
                val settled = debts.debt(debtId)?.isPaid == true
                messages.emit(uiText(if (settled) R.string.hutang_paid_message else R.string.hutang_partial_message))
            } catch (e: UserMessageException) {
                messages.emit(e.toUiText())
            } finally {
                local.value = local.value.copy(busy = false)
            }
        }
    }

    fun unpay() {
        val debt = ui.value.debt ?: return
        viewModelScope.launch {
            local.value = local.value.copy(busy = true)
            try {
                debts.unpay(debt.id)
                messages.emit(uiText(R.string.hutang_unpaid_message))
            } catch (e: UserMessageException) {
                messages.emit(e.toUiText())
            } finally {
                local.value = local.value.copy(busy = false)
            }
        }
    }

    /** Menghapus hutang sekali bayar, atau seluruh cicilan bila yang dibuka adalah kredit cicilan. */
    fun delete() {
        val current = ui.value
        viewModelScope.launch {
            local.value = local.value.copy(busy = true)
            try {
                val plan = current.plan
                if (plan != null && current.debt == null) debts.deletePlan(plan.id) else debts.deleteDebt(debtId)
                local.value = local.value.copy(deleted = true)
                messages.emit(uiText(R.string.hutang_deleted_message))
            } catch (e: UserMessageException) {
                messages.emit(e.toUiText())
            } finally {
                local.value = local.value.copy(busy = false)
            }
        }
    }

    private fun historyOf(id: Long): Flow<List<DebtPaymentRecord>> =
        if (id > 0) debts.observePayments(id) else flowOf(emptyList())

    private suspend fun activeWallets(): List<Wallet> = wallets.wallets().filter { !it.isArchived }
}
