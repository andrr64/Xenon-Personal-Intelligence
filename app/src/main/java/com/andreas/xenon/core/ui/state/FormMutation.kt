package com.andreas.xenon.core.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.xenon.core.result.UserMessageException
import com.andreas.xenon.core.ui.text.UiText
import com.andreas.xenon.core.ui.text.toUiText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Menjalankan aksi mutasi form (simpan atau hapus) secara seragam: menyalakan status sibuk, membersihkan galat,
 * lalu menangkap [UserMessageException] menjadi pesan pengguna yang rapi.
 */
internal inline fun <T> ViewModel.launchMutation(
    state: MutableStateFlow<T>,
    crossinline onStart: (T) -> T,
    crossinline onFailure: (T, UiText) -> T,
    crossinline block: suspend () -> Unit,
) {
    viewModelScope.launch {
        state.update { onStart(it) }
        try {
            block()
        } catch (e: UserMessageException) {
            state.update { onFailure(it, e.toUiText()) }
        }
    }
}

/** Menjalankan aksi satu-kali dengan indikator sibuk dan pengiriman galat bisnis lewat callback terpisah. */
internal inline fun <T> ViewModel.launchBusy(
    state: MutableStateFlow<T>,
    crossinline setBusy: (T, Boolean) -> T,
    crossinline onError: suspend (UiText) -> Unit,
    crossinline block: suspend () -> Unit,
) {
    viewModelScope.launch {
        state.update { setBusy(it, true) }
        try {
            block()
        } catch (e: UserMessageException) {
            onError(e.toUiText())
        } finally {
            state.update { setBusy(it, false) }
        }
    }
}
