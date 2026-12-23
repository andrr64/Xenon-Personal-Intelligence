package com.andreas.xenon.feature.future

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.time.AppClock
import com.andreas.xenon.core.ui.state.stateInUi
import com.andreas.xenon.domain.model.ForecastItemKind
import com.andreas.xenon.domain.repository.DebtRepository
import com.andreas.xenon.domain.repository.ExpensePlanRepository
import com.andreas.xenon.domain.repository.ForecastOverrideRepository
import com.andreas.xenon.domain.repository.IncomePlanRepository
import com.andreas.xenon.domain.repository.RecurringRepository
import com.andreas.xenon.domain.repository.TransactionRepository
import com.andreas.xenon.domain.repository.WalletRepository
import com.andreas.xenon.domain.usecase.future.FutureUi
import com.andreas.xenon.domain.usecase.future.observeFutureUi
import java.time.YearMonth
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Layar Masa depan. Logika proyeksinya ada di [observeFutureUi] dan FutureForecaster; ViewModel ini hanya membungkusnya. */
class FutureViewModel(
    wallets: WalletRepository,
    transactions: TransactionRepository,
    debts: DebtRepository,
    incomePlans: IncomePlanRepository,
    expensePlans: ExpensePlanRepository,
    recurring: RecurringRepository,
    clock: AppClock,
    private val overrides: ForecastOverrideRepository,
) : ViewModel() {
    val ui: StateFlow<FutureUi> = observeFutureUi(
        wallets, transactions, debts, incomePlans, expensePlans, recurring, clock.today(),
        overrides = overrides.observeOverrides(),
    ).stateInUi(viewModelScope, FutureUi())

    /** Mengaktifkan atau menonaktifkan hutang pada satu bulan di proyeksi. Tidak mengubah hutangnya. */
    fun setDebtOff(debtId: Long, month: YearMonth, off: Boolean) {
        viewModelScope.launch { overrides.setDebtOff(debtId, month, off) }
    }

    /** Mengaktifkan atau menonaktifkan rencana pengeluaran pada satu bulan. */
    fun setPlanOff(planId: Long, month: YearMonth, off: Boolean) {
        viewModelScope.launch { overrides.setPlanOff(planId, month, off) }
    }

    /** Mengurangi nominal satu item pada satu bulan sebesar [amount]. Nol mengembalikan nominal semula. Hanya proyeksi. */
    fun setReduction(kind: ForecastItemKind, itemId: Long, month: YearMonth, amount: Money) {
        viewModelScope.launch { overrides.setReduction(kind, itemId, month, amount) }
    }
}
