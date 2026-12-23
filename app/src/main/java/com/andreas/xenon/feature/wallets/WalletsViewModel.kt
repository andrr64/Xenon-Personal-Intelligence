package com.andreas.xenon.feature.wallets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.time.AppClock
import com.andreas.xenon.core.time.Periods
import com.andreas.xenon.core.time.TimeRange
import com.andreas.xenon.core.ui.state.stateInUi
import com.andreas.xenon.domain.model.WalletWithBalance
import com.andreas.xenon.domain.repository.TransactionRepository
import com.andreas.xenon.domain.repository.WalletRepository
import com.andreas.xenon.domain.usecase.transaction.MonthFlow
import com.andreas.xenon.domain.usecase.transaction.Stats
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine

/** Daftar dompet, total kekayaan bersih, serta arus kas bulanan semua dompet. */
class WalletsViewModel(
    wallets: WalletRepository,
    transactions: TransactionRepository,
    private val clock: AppClock,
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
        transactions.observeStatRows(TimeRange.ALL),
    ) { list, rows ->
        val netWorth = Money.sum(list.filter { !it.wallet.isArchived }.map { it.balance })
        val totals = Stats.totals(rows)
        val zone = Periods.zone()
        Ui(
            wallets = list,
            netWorth = netWorth,
            totalIncome = totals.income,
            totalExpense = totals.expense,
            monthly = Stats.recentMonths(rows, clock.today(zone), zone),
            loaded = true,
        )
    }.stateInUi(viewModelScope, Ui())
}
