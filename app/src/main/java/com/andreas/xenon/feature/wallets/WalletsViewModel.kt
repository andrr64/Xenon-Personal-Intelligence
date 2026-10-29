package com.andreas.xenon.feature.wallets

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.xenon.domain.repository.WalletRepository
import com.andreas.xenon.domain.repository.TransactionRepository
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.time.Periods
import com.andreas.xenon.core.time.TimeRange
import com.andreas.xenon.domain.model.WalletWithBalance
import com.andreas.xenon.domain.usecase.MonthFlow
import com.andreas.xenon.domain.usecase.Stats
import java.time.LocalDate
import com.andreas.xenon.core.ui.state.stateInUi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine

/** Snackbar dibaca di LaunchedEffect (bukan Composable), jadi teksnya diambil lewat Context. */
class WalletsViewModel(
    private val wallets: WalletRepository,
    private val transactions: TransactionRepository,
) : ViewModel() {
    data class Ui(
        val wallets: List<WalletWithBalance> = emptyList(),
        val netWorth: Money = Money.ZERO,
        val totalIncome: Money = Money.ZERO,
        val totalExpense: Money = Money.ZERO,
        /** Pemasukan dan pengeluaran semua dompet per bulan, 12 bulan terakhir. */
        val monthly: List<MonthFlow> = emptyList(),
        val loaded: Boolean = false,
    )

    val ui: StateFlow<Ui> = combine(
        wallets.observeWallets(),
        wallets.observeNetWorth(),
        transactions.observeStatRows(TimeRange.ALL),
    ) { list, netWorth, rows ->
        val totals = Stats.totals(rows)
        val zone = Periods.zone()
        Ui(
            wallets = list,
            netWorth = netWorth,
            totalIncome = totals.income,
            totalExpense = totals.expense,
            monthly = Stats.recentMonths(rows, LocalDate.now(zone), zone),
            loaded = true,
        )
    }.stateInUi(viewModelScope, Ui())
}
