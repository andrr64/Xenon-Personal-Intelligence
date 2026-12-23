package com.andreas.xenon.domain.usecase.future

import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.time.Periods
import com.andreas.xenon.domain.model.Debt
import com.andreas.xenon.domain.model.ExpensePlan
import com.andreas.xenon.domain.model.ForecastInput
import com.andreas.xenon.domain.model.ForecastOverrides
import com.andreas.xenon.domain.model.FutureResult
import com.andreas.xenon.domain.model.IncomePlan
import com.andreas.xenon.domain.model.TxType
import com.andreas.xenon.domain.repository.DebtRepository
import com.andreas.xenon.domain.repository.ExpensePlanRepository
import com.andreas.xenon.domain.repository.IncomePlanRepository
import com.andreas.xenon.domain.repository.RecurringRepository
import com.andreas.xenon.domain.repository.TransactionRepository
import com.andreas.xenon.domain.repository.WalletRepository
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import com.andreas.xenon.domain.usecase.RecurringRules

data class FutureUi(
    val loaded: Boolean = false,
    val today: LocalDate = LocalDate.of(1970, 1, 1),
    val netWorth: Money = Money.ZERO,
    val plans: List<IncomePlan> = emptyList(),
    val expensePlans: List<ExpensePlan> = emptyList(),
    val result: FutureResult? = null,
)

/** Masukan yang diambil dari repository, sebelum digabung dengan pemasukan bulan ini. */
private data class FutureSources(
    val netWorth: Money,
    val debts: List<Debt>,
    val plans: List<IncomePlan>,
    val expensePlans: List<ExpensePlan>,
)

/**
 * Proyeksi Masa depan: saldo, hutang, rencana pemasukan dan pengeluaran, serta pengingat berulang
 * digabung menjadi satu hasil (dokumen 09 §2). Proyeksi dimulai dari bulan [today]. Perhitungannya ada di
 * [FutureForecaster]. Dipakai layar Masa depan dan kartu di Beranda, supaya angkanya selalu sama.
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
    val planFlows = combine(incomePlans.observe(), expensePlans.observe()) { income, expense ->
        income to expense
    }

    val sources = combine(
        wallets.observeNetWorth(),
        debts.observeDebts(),
        planFlows,
    ) { netWorth, rows, (income, expense) ->
        FutureSources(netWorth, rows, income, expense)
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
