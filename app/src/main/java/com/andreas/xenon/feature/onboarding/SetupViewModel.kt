package com.andreas.xenon.feature.onboarding

import androidx.lifecycle.ViewModel
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.money.MoneyInput
import com.andreas.xenon.R
import com.andreas.xenon.core.ui.state.launchMutation
import com.andreas.xenon.core.ui.text.uiText
import com.andreas.xenon.domain.model.WalletDraft
import com.andreas.xenon.domain.model.WalletType
import com.andreas.xenon.domain.repository.AppLock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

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
        launchMutation(
            state = _ui,
            onStart = { it.copy(busy = true, error = null) },
            onFailure = { s, err -> s.copy(busy = false, error = err) },
        ) {
            lock.initialize(WalletDraft(name, state.type, balance, colorHex = null))
        }
    }
}
