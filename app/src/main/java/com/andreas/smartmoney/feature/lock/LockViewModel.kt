package com.andreas.smartmoney.feature.lock

import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.compose.runtime.setValue
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.ui.text.toUiText
import com.andreas.smartmoney.domain.repository.AppLock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LockViewModel(private val lock: AppLock) : ViewModel() {
    private val _ui = MutableStateFlow(LockUi())
    val ui: StateFlow<LockUi> = _ui.asStateFlow()

    /** Pengguna mengetik ulang: pesan galat lama dihapus. Teks PIN tidak disimpan di sini. */
    fun onTyped() {
        _ui.update { if (it.error == null) it else it.copy(error = null) }
    }

    /** PIN diterima sebagai CharArray dan diisi nol setelah dipakai (dokumen 03 §6). */
    fun submit(pin: CharArray) {
        if (pin.isEmpty() || _ui.value.busy) {
            pin.fill('\u0000')
            return
        }
        _ui.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                lock.unlock(pin)
                _ui.update { LockUi() }
            } catch (e: UserMessageException) {
                _ui.update { it.copy(busy = false, error = e.toUiText(), attempt = it.attempt + 1) }
            } finally {
                pin.fill('\u0000')
            }
        }
    }
}
