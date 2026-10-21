package com.andreas.smartmoney.feature.onboarding

import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.money.MoneyInput
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.ui.text.toUiText
import com.andreas.smartmoney.core.ui.text.uiText
import com.andreas.smartmoney.domain.model.WalletDraft
import com.andreas.smartmoney.domain.model.WalletType
import com.andreas.smartmoney.domain.repository.AppLock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SetupViewModel(private val lock: AppLock, defaultName: String) : ViewModel() {
    private val _ui = MutableStateFlow(SetupUi(name = defaultName))
    val ui: StateFlow<SetupUi> = _ui.asStateFlow()

    fun onName(value: String) = _ui.update { it.copy(name = value, error = null) }
    fun onType(value: WalletType) = _ui.update { it.copy(type = value) }
    fun onBalance(digits: String) = _ui.update { it.copy(balanceDigits = digits, error = null) }

    fun save() {
        val state = _ui.value
        if (state.busy) return
        val name = state.name.trim()
        if (name.isEmpty()) {
            _ui.update { it.copy(error = uiText(R.string.onboarding_error_name_empty)) }
            return
        }
        val balance = Money(MoneyInput.digitsOnly(state.balanceDigits).toLongOrNull() ?: 0L)
        _ui.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                lock.initialize(WalletDraft(name, state.type, balance, colorHex = null))
            } catch (e: UserMessageException) {
                _ui.update { it.copy(busy = false, error = e.toUiText()) }
            }
        }
    }
}
