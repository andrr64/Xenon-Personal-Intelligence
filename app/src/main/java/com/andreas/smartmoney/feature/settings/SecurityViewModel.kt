package com.andreas.smartmoney.feature.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.ui.text.UiText
import com.andreas.smartmoney.core.ui.text.toUiText
import com.andreas.smartmoney.core.ui.text.uiText
import com.andreas.smartmoney.domain.repository.AppLock
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

class SecurityViewModel(private val lock: AppLock) : ViewModel() {
    private val _message = MutableSharedFlow<SettingsMessage>(extraBufferCapacity = 4)
    val message: SharedFlow<SettingsMessage> = _message.asSharedFlow()

    val pinEnabled: StateFlow<Boolean> = lock.pinEnabled
    val autoLockMinutes: StateFlow<Int> = lock.autoLockMinutes

    /** PIN diterima sebagai CharArray dan diisi nol setelah dipakai (dokumen 03 §6). */
    fun enablePin(pin: CharArray, confirm: CharArray, onDone: () -> Unit) {
        val same = pin.contentEquals(confirm)
        confirm.fill('\u0000')
        if (!same) {
            pin.fill('\u0000')
            return reject(uiText(R.string.security_msg_pin_mismatch))
        }
        perform(onDone, pin) { lock.enablePin(pin); uiText(R.string.security_msg_pin_enabled) }
    }

    fun changePin(old: CharArray, pin: CharArray, confirm: CharArray, onDone: () -> Unit) {
        val same = pin.contentEquals(confirm)
        confirm.fill('\u0000')
        if (!same) {
            old.fill('\u0000')
            pin.fill('\u0000')
            return reject(uiText(R.string.security_msg_pin_mismatch))
        }
        perform(onDone, old, pin) { lock.changePin(old, pin); uiText(R.string.security_msg_pin_changed) }
    }

    fun disablePin(pin: CharArray, onDone: () -> Unit) {
        perform(onDone, pin) { lock.disablePin(pin); uiText(R.string.security_msg_pin_disabled) }
    }

    fun setAutoLock(minutes: Int) {
        viewModelScope.launch { lock.setAutoLockMinutes(minutes) }
    }

    private fun reject(text: UiText) {
        viewModelScope.launch { _message.emit(SettingsMessage(text)) }
    }

    /** Menjalankan aksi PIN; pesan galat tampil, dialog tetap terbuka bila gagal. PIN diisi nol di akhir. */
    private fun perform(onDone: () -> Unit, vararg pins: CharArray, block: suspend () -> UiText) {
        viewModelScope.launch {
            try {
                val text = block()
                _message.emit(SettingsMessage(text))
                onDone()
            } catch (e: UserMessageException) {
                _message.emit(SettingsMessage(e.toUiText()))
            } finally {
                pins.forEach { it.fill('\u0000') }
            }
        }
    }
}
