package com.andreas.smartmoney.feature.future

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.time.AppClock
import com.andreas.smartmoney.domain.model.ForecastInput
import com.andreas.smartmoney.domain.model.FutureResult
import com.andreas.smartmoney.domain.model.IncomePlan
import com.andreas.smartmoney.domain.repository.DebtRepository
import com.andreas.smartmoney.domain.repository.IncomePlanRepository
import com.andreas.smartmoney.domain.repository.TransactionRepository
import com.andreas.smartmoney.domain.repository.WalletRepository
import com.andreas.smartmoney.domain.usecase.FutureForecaster
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth

data class FutureUi(
    val loaded: Boolean = false,
    val today: LocalDate = LocalDate.of(1970, 1, 1),
    val netWorth: Money = Money.ZERO,
    val plans: List<IncomePlan> = emptyList(),
    val result: FutureResult? = null,
)

/**
 * Menggabungkan saldo, riwayat pengeluaran, hutang, dan rencana gaji menjadi satu proyeksi (dokumen 09 §2).
 * Perhitungannya ada di FutureForecaster; ViewModel hanya menyiapkan masukan dan menghitung ulang bila data berubah.
 */
class FutureViewModel(
    wallets: WalletRepository,
    transactions: TransactionRepository,
    debts: DebtRepository,
    incomePlans: IncomePlanRepository,
    clock: AppClock,
) : ViewModel() {
    private val today = clock.today()
    private val currentMonth = YearMonth.from(today)

    val ui: StateFlow<FutureUi> = combine(
        wallets.observeNetWorth(),
        transactions.observeExpenseSamples(
            since = currentMonth.minusMonths(FutureForecaster.HISTORY_MONTHS.toLong()),
            until = currentMonth,
        ),
        transactions.observeFirstTransactionMonth(),
        debts.observeDebts(),
        incomePlans.observe(),
    ) { netWorth, expenses, first, rows, plans ->
        val result = FutureForecaster.forecast(
            ForecastInput(
                today = today,
                startBalance = netWorth,
                incomePlans = plans,
                expenses = expenses,
                firstTransactionMonth = first,
                unpaidDebts = rows.filter { !it.isPaid },
            ),
        )
        FutureUi(loaded = true, today = today, netWorth = netWorth, plans = plans, result = result)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FutureUi())
}
