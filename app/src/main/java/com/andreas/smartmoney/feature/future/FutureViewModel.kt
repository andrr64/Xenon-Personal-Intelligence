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
import com.andreas.smartmoney.domain.model.ForecastItemKind
import com.andreas.smartmoney.domain.model.ForecastOverrides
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
import kotlinx.coroutines.flow.Flow
import com.andreas.smartmoney.core.ui.state.stateInUi
import com.andreas.smartmoney.domain.repository.ForecastOverrideRepository
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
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
 * Proyeksi Masa depan: saldo, riwayat pengeluaran, hutang, rencana pemasukan dan pengeluaran, serta pengingat berulang
 * digabung menjadi satu hasil (dokumen 09 §2). Proyeksi dimulai dari bulan [today]. Perhitungannya ada di
 * FutureForecaster. Dipakai layar Masa depan dan kartu di Beranda, supaya angkanya selalu sama.
 */
fun observeFutureUi(
    wallets: WalletRepository,
    transactions: TransactionRepository,
    debts: DebtRepository,
    incomePlans: IncomePlanRepository,
    expensePlans: ExpensePlanRepository,
    recurring: RecurringRepository,
    today: LocalDate,
    /** Nonaktif dan pengurangan per bulan khusus Masa depan. Kosong bila tidak dipakai. */
    overrides: Flow<ForecastOverrides> = flowOf(ForecastOverrides.NONE),
): Flow<FutureUi> {
    val currentMonth = YearMonth.from(today)

    val planFlows = combine(incomePlans.observe(), expensePlans.observe()) { income, expense ->
        income to expense
    }

    val sources = combine(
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

    val receivedThisMonth = transactions
        .observeStatRows(Periods.monthRange(today.year, today.monthValue, Periods.zone()))
        .map { rows -> Money.sum(rows.filter { it.type == TxType.INCOME }.map { it.amount }) }

    return combine(
        sources,
        receivedThisMonth,
        recurring.observe(),
        recurring.observePending(today),
        overrides,
    ) { src, received, rules, pending, off ->
        val result = FutureForecaster.forecast(
            ForecastInput(
                offDebtMonths = off.offDebtMonths,
                reductions = off.reductions,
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
                unpaidRecurring = pending,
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
    }
}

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
