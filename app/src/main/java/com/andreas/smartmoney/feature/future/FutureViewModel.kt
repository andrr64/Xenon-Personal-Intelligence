package com.andreas.smartmoney.feature.future

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.time.AppClock
import com.andreas.smartmoney.core.time.Periods
import com.andreas.smartmoney.domain.model.Debt
import com.andreas.smartmoney.domain.model.ExpensePlan
import com.andreas.smartmoney.domain.model.ExpenseSample
import com.andreas.smartmoney.domain.model.ForecastInput
import com.andreas.smartmoney.domain.model.FutureResult
import com.andreas.smartmoney.domain.model.IncomePlan
import com.andreas.smartmoney.domain.model.TxType
import com.andreas.smartmoney.domain.repository.DebtRepository
import com.andreas.smartmoney.domain.repository.ExpensePlanRepository
import com.andreas.smartmoney.domain.repository.IncomePlanRepository
import com.andreas.smartmoney.domain.repository.RecurringRepository
import com.andreas.smartmoney.domain.repository.TransactionRepository
import com.andreas.smartmoney.domain.repository.WalletRepository
import com.andreas.smartmoney.domain.usecase.FutureForecaster
import com.andreas.smartmoney.domain.usecase.RecurringRules
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth

data class FutureUi(
    val loaded: Boolean = false,
    val today: LocalDate = LocalDate.of(1970, 1, 1),
    val netWorth: Money = Money.ZERO,
    val plans: List<IncomePlan> = emptyList(),
    val expensePlans: List<ExpensePlan> = emptyList(),
    val result: FutureResult? = null,
)

/** Masukan yang diambil dari repository, sebelum digabung dengan pemasukan bulan ini. */
private data class Sources(
    val netWorth: Money,
    val expenses: List<ExpenseSample>,
    val firstMonth: YearMonth?,
    val debts: List<Debt>,
    val plans: List<IncomePlan>,
    val expensePlans: List<ExpensePlan>,
)

/**
 * Menggabungkan saldo, riwayat pengeluaran, hutang, dan rencana pemasukan serta pengeluaran menjadi satu proyeksi
 * (dokumen 09 §2). Proyeksi dimulai dari bulan ini. Perhitungannya ada di FutureForecaster; ViewModel hanya menyiapkan
 * masukan dan menghitung ulang bila data berubah.
 */
class FutureViewModel(
    wallets: WalletRepository,
    transactions: TransactionRepository,
    debts: DebtRepository,
    incomePlans: IncomePlanRepository,
    expensePlans: ExpensePlanRepository,
    recurring: RecurringRepository,
    clock: AppClock,
) : ViewModel() {
    private val today = clock.today()
    private val currentMonth = YearMonth.from(today)

    private val planFlows = combine(incomePlans.observe(), expensePlans.observe()) { income, expense ->
        income to expense
    }

    private val sources = combine(
        wallets.observeNetWorth(),
        // Sampai bulan ini ikut dimuat: pengeluaran bulan ini dipakai untuk menghitung sisanya.
        transactions.observeExpenseSamples(
            since = currentMonth.minusMonths(FutureForecaster.HISTORY_MONTHS.toLong()),
            until = currentMonth.plusMonths(1),
        ),
        transactions.observeFirstTransactionMonth(),
        debts.observeDebts(),
        planFlows,
    ) { netWorth, expenses, first, rows, (income, expense) ->
        Sources(netWorth, expenses, first, rows, income, expense)
    }

    private val receivedThisMonth = transactions
        .observeStatRows(Periods.monthRange(today.year, today.monthValue, Periods.zone()))
        .map { rows -> Money.sum(rows.filter { it.type == TxType.INCOME }.map { it.amount }) }

    val ui: StateFlow<FutureUi> = combine(sources, receivedThisMonth, recurring.observe()) { src, received, rules ->
        val result = FutureForecaster.forecast(
            ForecastInput(
                today = today,
                startBalance = src.netWorth,
                // Pemasukan berulang ikut sebagai rencana pemasukan, supaya juga dihitung untuk gerbang dan horizon.
                incomePlans = src.plans + RecurringRules.incomePlans(rules),
                expenses = src.expenses,
                firstTransactionMonth = src.firstMonth,
                unpaidDebts = src.debts.filter { !it.isPaid },
                incomeReceivedThisMonth = received,
                recurringExpenses = rules.filter { it.type == TxType.EXPENSE },
                expensePlans = src.expensePlans,
            ),
        )
        FutureUi(
            loaded = true,
            today = today,
            netWorth = src.netWorth,
            plans = src.plans,
            expensePlans = src.expensePlans,
            result = result,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FutureUi())
}
