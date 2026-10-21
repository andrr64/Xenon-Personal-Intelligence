package com.andreas.smartmoney.feature.dashboard

import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.domain.repository.WalletRepository
import com.andreas.smartmoney.domain.repository.TransactionRepository
import com.andreas.smartmoney.core.time.AppClock
import com.andreas.smartmoney.core.time.Periods
import com.andreas.smartmoney.domain.usecase.Stats
import kotlinx.coroutines.flow.MutableStateFlow
import com.andreas.smartmoney.core.ui.state.stateInUi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update

class DashboardViewModel(
    private val wallets: WalletRepository,
    private val transactions: TransactionRepository,
    private val clock: AppClock,
) : ViewModel() {
    private val zone = Periods.zone()
    private val year = MutableStateFlow(clock.currentYear(zone))
    private val mode = MutableStateFlow(PeriodMode.MONTH)

    /** Periode pilihan pengguna; null = periode bawaan (lihat Stats.periods). */
    private val picked = MutableStateFlow<Int?>(null)

    private val statRows = year.flatMapLatest { transactions.observeStatRows(Periods.yearRange(it, zone)) }
    private val selection = combine(year, mode, picked) { y, m, p -> Triple(y, m, p) }

    val ui: StateFlow<DashboardUi> = combine(
        wallets.observeNetWorth(),
        transactions.observeYears(),
        statRows,
        transactions.observeRecent(RECENT_LIMIT),
        selection,
    ) { netWorth, years, rows, recent, (selectedYear, selectedMode, pick) ->
        val series = Stats.periods(
            rows = rows,
            year = selectedYear,
            quarterly = selectedMode == PeriodMode.QUARTER,
            zone = zone,
            today = clock.today(zone),
        )
        DashboardUi(
            netWorth = netWorth,
            year = selectedYear,
            years = years,
            mode = selectedMode,
            income = series.income,
            expense = series.expense,
            selected = (pick ?: series.defaultIndex).coerceIn(0, series.income.lastIndex),
            recent = recent,
            loaded = true,
        )
    }.stateInUi(viewModelScope, DashboardUi(year = year.value))

    fun selectYear(value: Int) {
        year.update { value }
        picked.update { null }
    }

    fun selectMode(value: PeriodMode) {
        mode.update { value }
        picked.update { null }
    }

    /** Geser periode terpilih; berhenti di Januari/Q1 dan Desember/Q4. */
    fun step(delta: Int) {
        val current = ui.value
        if (current.income.isEmpty()) return
        picked.update { (current.selected + delta).coerceIn(0, current.income.lastIndex) }
    }

    private companion object {
        const val RECENT_LIMIT = 20
    }
}
