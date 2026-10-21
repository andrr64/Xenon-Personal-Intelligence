package com.andreas.smartmoney.feature.wallets

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.domain.repository.WalletRepository
import com.andreas.smartmoney.core.money.MoneyInput
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.ui.text.UiText
import com.andreas.smartmoney.core.ui.text.toUiText
import com.andreas.smartmoney.domain.model.WalletDraft
import com.andreas.smartmoney.domain.model.WalletType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class WalletFormViewModel(
    private val wallets: WalletRepository,
    private val walletId: Long?,
) : ViewModel() {
    data class Ui(
        val name: String = "",
        val type: WalletType = WalletType.CASH,
        val balanceDigits: String = "",
        val colorHex: String? = null,
        val isEdit: Boolean = false,
        val error: UiText? = null,
        val saved: Boolean = false,
    )

    private val _ui = MutableStateFlow(Ui(isEdit = walletId != null))
    val ui: StateFlow<Ui> = _ui

    init {
        if (walletId != null) {
            viewModelScope.launch {
                val existing = wallets.observeWallet(walletId).first()?.wallet
                if (existing != null) {
                    _ui.update { it.copy(name = existing.name, type = existing.type, colorHex = existing.colorHex) }
                }
            }
        }
    }

    fun onName(value: String) = _ui.update { it.copy(name = value, error = null) }
    fun onType(value: WalletType) = _ui.update { it.copy(type = value) }
    fun onBalance(digits: String) = _ui.update { it.copy(balanceDigits = digits, error = null) }
    fun onColor(value: String?) = _ui.update { it.copy(colorHex = value) }

    fun save() {
        val state = _ui.value
        val balance = MoneyInput.parse(state.balanceDigits) ?: Money.ZERO
        viewModelScope.launch {
            try {
                val draft = WalletDraft(state.name, state.type, balance, state.colorHex)
                if (walletId == null) wallets.create(draft) else wallets.update(walletId, draft)
                _ui.update { it.copy(saved = true) }
            } catch (e: UserMessageException) {
                _ui.update { it.copy(error = e.toUiText()) }
            }
        }
    }
}
