package com.andreas.xenon.core.ui.components.finance

import androidx.compose.runtime.compositionLocalOf

/**
 * Status tampilan saldo: disembunyikan atau tidak, dan aksi untuk membalikkannya. Hanya layar yang mendukung fitur ini
 * (Beranda dan Dompet) yang menyediakannya. Di layar lain nilainya null, sehingga saldo tetap tampil dan tombol mata
 * tidak muncul.
 */
data class BalanceVisibility(val hidden: Boolean, val onToggle: () -> Unit)

val LocalBalanceVisibility = compositionLocalOf<BalanceVisibility?> { null }

/** Teks pengganti nominal saat saldo disembunyikan. */
const val BALANCE_MASK = "******"
