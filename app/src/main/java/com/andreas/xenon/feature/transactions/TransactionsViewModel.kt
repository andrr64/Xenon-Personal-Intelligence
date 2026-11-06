@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.andreas.xenon.feature.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.xenon.R
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.result.UserMessageException
import com.andreas.xenon.core.time.AppClock
import com.andreas.xenon.core.time.DateFormat
import com.andreas.xenon.core.time.Periods
import com.andreas.xenon.core.time.TimeRange
import com.andreas.xenon.core.ui.state.stateInUi
import com.andreas.xenon.core.ui.text.toUiText
import com.andreas.xenon.core.ui.text.uiText
import com.andreas.xenon.domain.model.StatRow
import com.andreas.xenon.domain.model.TransactionItem
import com.andreas.xenon.domain.model.TransactionRecord
import com.andreas.xenon.domain.model.TxFilter
import com.andreas.xenon.domain.model.TxType
import com.andreas.xenon.domain.repository.TransactionRepository
import com.andreas.xenon.domain.usecase.CategorySlice
import com.andreas.xenon.domain.usecase.Stats
import com.andreas.xenon.domain.usecase.Summary
import com.andreas.xenon.feature.wallets.UiEvent
import java.time.Instant
import java.time.YearMonth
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
    data class RollingMonth(
        val month: YearMonth,
        val label: String,
        val income: Money,
        val expense: Money,
    )

    data class RollingChart(
        val focusMonth: YearMonth,
        val focusLabel: String,
        val rangeLabel: String,
        val months: List<RollingMonth>,
        val canStepBack: Boolean,
        val canStepForward: Boolean,
    )

    data class Ui(
        val years: List<Int> = emptyList(),
        val year: Int = Periods.currentYear(),
        val filterType: TxType? = null,
        val summary: Summary? = null,
        val slices: List<CategorySlice> = emptyList(),
        val rollingChart: RollingChart? = null,
        val items: List<TransactionItem> = emptyList(),
        val loaded: Boolean = false,
    )

    private val zone = Periods.zone()
    private val year = MutableStateFlow(clock.currentYear(zone))
    private val filterType = MutableStateFlow<TxType?>(null)
    private val range = year.map { Periods.yearRange(it, zone) }

    private val focusMonth = MutableStateFlow(YearMonth.from(clock.today(zone)))

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private val statRows = range.flatMapLatest { transactions.observeStatRows(it) }
    private val listItems = combine(range, filterType) { r, t -> TxFilter(type = t, range = r) }
        .flatMapLatest { transactions.observeList(it) }

    private val chartRange = focusMonth.map { focus ->
        val m0 = focus.minusMonths(2)
        val start = m0.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val end = focus.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        TimeRange(start, end)
    }
    private val chartRows = chartRange.flatMapLatest { transactions.observeStatRows(it) }

    val ui: StateFlow<Ui> = combine(
        combine(transactions.observeYears(), year, filterType, ::Triple),
        combine(statRows, listItems, ::Pair),
        combine(focusMonth, chartRows, ::Pair),
    ) { (years, selectedYear, type), (rows, items), (focus, cRows) ->
        val days = Stats.elapsedDays(selectedYear, clock.today(zone))
        val todayMonth = YearMonth.from(clock.today(zone))
        val minYear = years.minOrNull() ?: (clock.currentYear(zone) - 5)
        val canStepBack = focus > YearMonth.of(minYear, 1)
        val canStepForward = focus < todayMonth

        val m0 = focus.minusMonths(2)
        val m1 = focus.minusMonths(1)
        val m2 = focus

        val incMap = HashMap<YearMonth, Money>()
        val expMap = HashMap<YearMonth, Money>()
        for (row in cRows) {
            if (row.type == TxType.TRANSFER) continue
            val ym = YearMonth.from(Instant.ofEpochMilli(row.occurredAt).atZone(zone))
            if (row.type == TxType.INCOME) {
                incMap[ym] = (incMap[ym] ?: Money.ZERO) + row.amount
            } else if (row.type == TxType.EXPENSE) {
                expMap[ym] = (expMap[ym] ?: Money.ZERO) + row.amount
            }
        }

        val monthsList = listOf(m0, m1, m2).map { ym ->
            val label = if (m0.year == m2.year) {
                DateFormat.monthShort(ym.monthValue - 1)
            } else {
                "${DateFormat.monthShort(ym.monthValue - 1)} '${ym.year % 100}"
            }
            RollingMonth(
                month = ym,
                label = label,
                income = incMap[ym] ?: Money.ZERO,
                expense = expMap[ym] ?: Money.ZERO,
            )
        }

        val focusLabel = "${DateFormat.monthName(focus.monthValue - 1)} ${focus.year}"
        val rangeLabel = if (m0.year == m2.year) {
            "${DateFormat.monthShort(m0.monthValue - 1)} – ${DateFormat.monthShort(m2.monthValue - 1)} ${m2.year}"
        } else {
            "${DateFormat.monthShort(m0.monthValue - 1)} ${m0.year} – ${DateFormat.monthShort(m2.monthValue - 1)} ${m2.year}"
        }

        Ui(
            years = years,
            year = selectedYear,
            filterType = type,
            summary = Stats.summary(rows, days),
            slices = Stats.expenseByCategory(rows),
            rollingChart = RollingChart(
                focusMonth = focus,
                focusLabel = focusLabel,
                rangeLabel = rangeLabel,
                months = monthsList,
                canStepBack = canStepBack,
                canStepForward = canStepForward,
            ),
            items = items,
            loaded = true,
        )
    }.stateInUi(viewModelScope, Ui())

    fun selectYear(value: Int) {
        year.update { value }
        val today = clock.today(zone)
        focusMonth.update {
            if (value == today.year) {
                YearMonth.from(today)
            } else {
                YearMonth.of(value, 12)
            }
        }
    }

    fun stepMonth(delta: Int) {
        val maxMonth = YearMonth.from(clock.today(zone))
        val next = focusMonth.value.plusMonths(delta.toLong())
        if (delta > 0 && next > maxMonth) return
        focusMonth.value = next
        if (next.year != year.value) {
            year.value = next.year
        }
    }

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
