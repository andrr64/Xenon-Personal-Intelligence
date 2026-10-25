package com.andreas.smartmoney.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.smartmoney.core.ui.components.BalanceVisibility
import com.andreas.smartmoney.core.ui.components.LocalBalanceVisibility
import com.andreas.smartmoney.di.AppContainer

/**
 * Menyediakan status sembunyikan saldo untuk layar di dalam [content]. Dipakai hanya oleh Beranda dan Dompet, supaya
 * fitur ini tidak ikut menyembunyikan saldo di layar lain, misalnya Chat atau ringkasan transaksi.
 */
@Composable
internal fun WithBalanceVisibility(container: AppContainer, content: @Composable () -> Unit) {
    val hidden by container.balanceHidden.collectAsStateWithLifecycle()
    val visibility = remember(hidden) { BalanceVisibility(hidden, container::toggleBalanceHidden) }
    CompositionLocalProvider(LocalBalanceVisibility provides visibility, content = content)
}
