package com.andreas.smartmoney.core.ui.state

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/** Jeda sebelum upstream dihentikan setelah layar tidak lagi mengamati state. Cukup untuk rotasi dan kembali dari latar. */
private const val UI_STOP_TIMEOUT_MS = 5_000L

/** StateFlow untuk ViewModel layar: aktif selama ada pengamat, dan berhenti [UI_STOP_TIMEOUT_MS] setelah tidak ada lagi. */
fun <T> Flow<T>.stateInUi(scope: CoroutineScope, initial: T): StateFlow<T> =
    stateIn(scope, SharingStarted.WhileSubscribed(UI_STOP_TIMEOUT_MS), initial)
