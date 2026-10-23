package com.andreas.smartmoney.feature.transactions

import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.domain.repository.TransactionRepository
import com.andreas.smartmoney.core.time.AppClock
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.time.Periods
import com.andreas.smartmoney.core.ui.state.stateInUi
import com.andreas.smartmoney.domain.model.TransactionItem
import com.andreas.smartmoney.domain.model.TransactionRecord
import com.andreas.smartmoney.domain.model.TxFilter
import com.andreas.smartmoney.domain.model.TxType
import com.andreas.smartmoney.domain.usecase.CategorySlice
import com.andreas.smartmoney.domain.usecase.MonthlyTotals
import com.andreas.smartmoney.domain.usecase.Stats
import com.andreas.smartmoney.domain.usecase.Summary
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.ui.text.toUiText
import com.andreas.smartmoney.core.ui.text.uiText
import com.andreas.smartmoney.feature.wallets.UiEvent
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class TransactionsViewModel(
    private val transactions: TransactionRepository,
    private val clock: AppClock,
) : ViewModel() {
    data class Ui(
        val years: List<Int> = emptyList(),
        val year: Int = Periods.currentYear(),
        val filterType: TxType? = null,
        val summary: Summary? = null,
        val slices: List<CategorySlice> = emptyList(),
        /** Pemasukan dan pengeluaran per bulan di tahun terpilih, untuk grafik batang. */
        val monthly: MonthlyTotals? = null,
        val items: List<TransactionItem> = emptyList(),
        val loaded: Boolean = false,
    )

    private val zone = Periods.zone()
    private val year = MutableStateFlow(clock.currentYear(zone))
    private val filterType = MutableStateFlow<TxType?>(null)
    private val range = year.map { Periods.yearRange(it, zone) }

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private val statRows = range.flatMapLatest { transactions.observeStatRows(it) }
    private val listItems = combine(range, filterType) { r, t -> TxFilter(type = t, range = r) }
        .flatMapLatest { transactions.observeList(it) }

    val ui: StateFlow<Ui> = combine(
        transactions.observeYears(),
        year,
        filterType,
        statRows,
        listItems,
    ) { years, selectedYear, type, rows, items ->
        val days = Stats.elapsedDays(selectedYear, clock.today(zone))
        Ui(
            years = years,
            year = selectedYear,
            filterType = type,
            summary = Stats.summary(rows, days),
            slices = Stats.expenseByCategory(rows),
            monthly = Stats.monthly(rows, selectedYear, zone),
            items = items,
            loaded = true,
        )
    }.stateInUi(viewModelScope, Ui())

    fun selectYear(value: Int) = year.update { value }

    fun selectType(value: TxType?) = filterType.update { value }

    fun delete(id: Long) {
        viewModelScope.launch {
            try {
                val record = transactions.delete(id)
                _events.emit(UiEvent(uiText(R.string.tx_deleted), undo = record))
            } catch (e: UserMessageException) {
                _events.emit(UiEvent(e.toUiText()))
            }
        }
    }

    fun undo(record: TransactionRecord) {
        viewModelScope.launch { transactions.restore(record) }
    }
}
