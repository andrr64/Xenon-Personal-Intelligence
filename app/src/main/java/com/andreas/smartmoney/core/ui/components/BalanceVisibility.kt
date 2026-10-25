package com.andreas.smartmoney.core.ui.components

import androidx.compose.runtime.compositionLocalOf

/**
 * Status tampilan saldo: disembunyikan atau tidak, dan aksi untuk membalikkannya. Disediakan sekali di MainScaffold,
 * lalu dibaca oleh [AmountText] dan kartu saldo tanpa perlu diteruskan lewat parameter.
 */
data class BalanceVisibility(val hidden: Boolean, val onToggle: () -> Unit)

val LocalBalanceVisibility = compositionLocalOf { BalanceVisibility(hidden = false, onToggle = {}) }

/** Teks pengganti nominal saat saldo disembunyikan. */
const val BALANCE_MASK = "••••••"
