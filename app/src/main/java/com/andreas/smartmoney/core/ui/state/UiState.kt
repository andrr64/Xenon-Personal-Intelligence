package com.andreas.smartmoney.core.ui.state

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

/** Jeda sebelum upstream dihentikan setelah layar tidak lagi mengamati state. Cukup untuk rotasi dan kembali dari latar. */
private const val UI_STOP_TIMEOUT_MS = 5_000L

/**
 * Tempat transformasi state dijalankan. Di aplikasi memakai thread latar, supaya filter, pengelompokan, dan proyeksi
 * tidak berjalan di thread UI. Tes ViewModel menggantinya dengan dispatcher uji.
 */
object StateCompute {
    @Volatile
    var dispatcher: CoroutineDispatcher = Dispatchers.Default
}

/**
 * StateFlow untuk ViewModel layar: aktif selama ada pengamat, dan berhenti [UI_STOP_TIMEOUT_MS] setelah tidak ada lagi.
 * Seluruh transformasi upstream dijalankan di [StateCompute.dispatcher], sehingga scroll dan animasi tidak tersendat.
 */
fun <T> Flow<T>.stateInUi(scope: CoroutineScope, initial: T): StateFlow<T> =
    flowOn(StateCompute.dispatcher).stateIn(scope, SharingStarted.WhileSubscribed(UI_STOP_TIMEOUT_MS), initial)
