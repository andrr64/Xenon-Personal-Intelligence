package com.andreas.smartmoney.feature.hutang

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.time.AppClock
import com.andreas.smartmoney.core.ui.text.UiText
import com.andreas.smartmoney.core.ui.text.uiText
import com.andreas.smartmoney.core.ui.text.toUiText
import com.andreas.smartmoney.domain.model.Debt
import com.andreas.smartmoney.domain.model.DebtPlan
import com.andreas.smartmoney.domain.model.Wallet
import com.andreas.smartmoney.domain.repository.DebtRepository
import com.andreas.smartmoney.domain.repository.WalletRepository
import com.andreas.smartmoney.domain.usecase.DebtRules
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class DebtDetailUi(
    val loaded: Boolean = false,
    val today: LocalDate = LocalDate.of(1970, 1, 1),
    /** Hutang sekali bayar atau satu cicilan. Null bila yang dibuka adalah ringkasan cicilan. */
    val debt: Debt? = null,
    val plan: DebtPlan? = null,
    val installments: List<Debt> = emptyList(),
    val wallets: List<Wallet> = emptyList(),
    val pickingWallet: Boolean = false,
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

    val ui: StateFlow<DebtDetailUi> = combine(debts.observeDebts(), debts.observePlans(), local) { rows, plans, state ->
        val debt = if (debtId > 0) rows.find { it.id == debtId } else null
        val plan = if (planId > 0) plans.find { it.id == planId } else debt?.planId?.let { id -> plans.find { it.id == id } }
        val installments = if (plan != null) rows.filter { it.planId == plan.id }.sortedBy { it.installmentNo } else emptyList()
        state.copy(
            loaded = true,
            today = clock.today(),
            debt = debt,
            plan = plan,
            installments = installments,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DebtDetailUi())

    init {
        viewModelScope.launch {
            local.value = local.value.copy(wallets = activeWallets())
        }
    }

    /** Tandai lunas. Bila hanya ada satu dompet aktif, langsung dipakai. Bila lebih, pengguna memilih dulu. */
    fun requestPay() {
        val current = ui.value
        val debt = current.debt ?: return
        val choice = DebtRules.payerWallet(current.wallets.map { it.id }, chosen = null)
        if (choice != null) {
            pay(debt.id, choice)
        } else {
            local.value = local.value.copy(pickingWallet = true)
        }
    }

    fun payWith(walletId: Long) {
        val debt = ui.value.debt ?: return
        pay(debt.id, walletId)
    }

    fun dismissPicker() {
        local.value = local.value.copy(pickingWallet = false)
    }

    private fun pay(debtId: Long, walletId: Long) {
        viewModelScope.launch {
            local.value = local.value.copy(busy = true)
            try {
                debts.pay(debtId, walletId)
                local.value = local.value.copy(pickingWallet = false)
                messages.emit(uiText(R.string.hutang_paid_message))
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

    private suspend fun activeWallets(): List<Wallet> = wallets.wallets().filter { !it.isArchived }
}
