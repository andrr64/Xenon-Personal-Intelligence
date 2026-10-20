package com.andreas.smartmoney.feature.dashboard

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.domain.repository.WalletRepository
import com.andreas.smartmoney.domain.repository.TransactionRepository
import com.andreas.smartmoney.domain.repository.DebtRepository
import com.andreas.smartmoney.domain.repository.ExpensePlanRepository
import com.andreas.smartmoney.domain.repository.IncomePlanRepository
import com.andreas.smartmoney.domain.repository.RecurringRepository
import com.andreas.smartmoney.feature.future.FutureUi
import com.andreas.smartmoney.feature.future.observeFutureUi
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.time.AppClock
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.money.formatRupiah
import com.andreas.smartmoney.core.time.DateFormat
import com.andreas.smartmoney.core.time.Periods
import com.andreas.smartmoney.core.ui.components.ActionIcon
import com.andreas.smartmoney.core.ui.components.AppCard
import com.andreas.smartmoney.core.ui.components.BalanceHero
import com.andreas.smartmoney.core.ui.components.BarChart
import com.andreas.smartmoney.core.ui.components.CatatButton
import com.andreas.smartmoney.core.ui.components.EmptyAction
import com.andreas.smartmoney.core.ui.components.EmptyHint
import com.andreas.smartmoney.core.ui.components.FlowTiles
import com.andreas.smartmoney.core.ui.components.QuarterColumns
import com.andreas.smartmoney.core.ui.components.ScreenHeader
import com.andreas.smartmoney.core.ui.components.SectionLabel
import com.andreas.smartmoney.core.ui.components.ListCard
import com.andreas.smartmoney.core.ui.components.ListRow
import com.andreas.smartmoney.core.ui.components.ListDivider
import com.andreas.smartmoney.core.ui.components.IconBadge
import com.andreas.smartmoney.core.ui.components.Chevron
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Repeat
import com.andreas.smartmoney.core.ui.components.SegmentedChoice
import com.andreas.smartmoney.core.ui.components.StatusPill
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.components.YearPicker
import com.andreas.smartmoney.core.ui.components.groupByDay
import com.andreas.smartmoney.core.ui.components.transactionGroups
import com.andreas.smartmoney.core.ui.text.UiText
import com.andreas.smartmoney.core.ui.text.asString
import com.andreas.smartmoney.core.ui.text.uiText
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.domain.model.FutureStatus
import com.andreas.smartmoney.domain.model.TransactionItem
import com.andreas.smartmoney.domain.usecase.DebtRules
import com.andreas.smartmoney.domain.usecase.Stats
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.time.YearMonth

/** Cara melihat pemasukan dan pengeluaran di beranda: per bulan (12 periode) atau per kuartal (4 periode). */
enum class PeriodMode(@StringRes val labelRes: Int) { MONTH(R.string.common_month), QUARTER(R.string.common_quarter) }

data class DashboardUi(
    val netWorth: Money = Money.ZERO,
    val year: Int = Periods.currentYear(),
    val years: List<Int> = emptyList(),
    val mode: PeriodMode = PeriodMode.MONTH,
    /** Total per periode sepanjang tahun terpilih: 12 entri (bulan) atau 4 entri (kuartal). */
    val income: List<Money> = emptyList(),
    val expense: List<Money> = emptyList(),
    /** Indeks periode yang ditampilkan di ubin. */
    val selected: Int = 0,
    val recent: List<TransactionItem> = emptyList(),
    val loaded: Boolean = false,
) {
    val periodLabel: UiText
        get() = when (mode) {
            PeriodMode.MONTH -> uiText(R.string.period_month_label, DateFormat.monthName(selected), year)
            PeriodMode.QUARTER -> uiText(R.string.period_quarter_label, selected + 1, year)
        }

    /** Keterangan kecil di bawah label, mis. "Okt – Des" untuk kuartal. */
    val periodHint: UiText?
        get() = if (mode == PeriodMode.QUARTER) {
            uiText(R.string.period_quarter_range, DateFormat.monthShort(selected * 3), DateFormat.monthShort(selected * 3 + 2))
        } else {
            null
        }
}

/**
 * Angka kecil di kartu Beranda (Masa depan, Hutang, Transaksi berulang). Null berarti badge tidak ditampilkan.
 */
data class DashboardBadges(
    /** Saldo akhir bulan depan dari proyeksi Masa depan. Null bila rencana gaji belum lengkap. */
    val futureNextMonth: Money? = null,
    val debtOutstanding: Money = Money.ZERO,
    /** Hutang yang belum lunas. Nol berarti tidak ada hutang yang perlu ditampilkan. */
    val debtUnpaidCount: Int = 0,
    val debtDueThisMonth: Int = 0,
    val ruleCount: Int = 0,
    /** Pengingat berulang bulan ini yang belum dibayar. */
    val billsUnpaidThisMonth: Int = 0,
)

class DashboardViewModel(
    private val wallets: WalletRepository,
    private val transactions: TransactionRepository,
    private val debts: DebtRepository,
    private val incomePlans: IncomePlanRepository,
    private val expensePlans: ExpensePlanRepository,
    private val recurring: RecurringRepository,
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
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardUi(year = year.value))

    private val today = clock.today()
    private val thisMonth = YearMonth.from(today)

    val badges: StateFlow<DashboardBadges> = combine(
        observeFutureUi(wallets, transactions, debts, incomePlans, expensePlans, recurring, today)
            .map { future -> nextMonthBalance(future) },
        debts.observeDebts(),
        recurring.observe(),
        recurring.observePending(today),
    ) { futureNext, rows, rules, pending ->
        val unpaid = rows.filter { !it.isPaid }
        DashboardBadges(
            futureNextMonth = futureNext,
            debtOutstanding = DebtRules.outstanding(unpaid),
            debtUnpaidCount = unpaid.size,
            debtDueThisMonth = DebtRules.monthlyPayable(rows, thisMonth, creditor = null).size,
            ruleCount = rules.size,
            billsUnpaidThisMonth = pending.count { it.period == thisMonth },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardBadges())

    /** Saldo akhir bulan depan. Hanya ada bila proyeksi Masa depan sudah siap (rencana gaji lengkap). */
    private fun nextMonthBalance(future: FutureUi): Money? {
        val result = future.result?.takeIf { it.status == FutureStatus.READY } ?: return null
        return result.months.firstOrNull { it.month == thisMonth.plusMonths(1) }?.balance
    }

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

@Composable
fun DashboardScreen(
    vm: DashboardViewModel,
    onAddTransaction: () -> Unit,
    onOpenTransaction: (Long) -> Unit,
    onChat: () -> Unit,
    onFuture: () -> Unit,
    onDebts: () -> Unit,
    onRecurring: () -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val badges by vm.badges.collectAsStateWithLifecycle()
    val groups = remember(ui.recent) { groupByDay(ui.recent) }
    val monthLabels = remember { List(12) { DateFormat.monthShort(it) } }
    // Label mode dihitung di sini (konteks Composable), karena SegmentedChoice meminta lambda biasa.
    val modeLabels = PeriodMode.entries.associateWith { stringResource(it.labelRes) }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = { CatatButton(onAddTransaction) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            // Ruang di bawah agar tombol Catat tidak menutupi baris terakhir.
            contentPadding = PaddingValues(bottom = Spacing.fabClearance),
        ) {
            item {
                ScreenHeader(stringResource(R.string.app_name), subtitle = stringResource(R.string.dashboard_subtitle)) {
                    ActionIcon(Icons.Rounded.Mic, stringResource(R.string.chat_open_description), onChat, tonal = true)
                    YearPicker(ui.years, ui.year, vm::selectYear)
                }
            }
            item { BalanceHero(stringResource(R.string.dashboard_total_balance), ui.netWorth, Modifier.padding(horizontal = Spacing.gutter)) }
            item { SectionLabel(stringResource(R.string.dashboard_plan_title), Modifier.padding(horizontal = Spacing.textGutter)) }
            item {
                ListCard(Modifier.padding(horizontal = Spacing.gutter)) {
                    ListRow(
                        title = stringResource(R.string.dashboard_future_title),
                        subtitle = stringResource(R.string.dashboard_future_desc),
                        leading = { IconBadge(Icons.Rounded.Insights, Tone.Lavender) },
                        trailing = {
                            badges.futureNextMonth?.let { StatusPill(stringResource(R.string.dashboard_badge_future, it.formatRupiah())) }
                            Chevron()
                        },
                        onClick = onFuture,
                    )
                    ListDivider()
                    ListRow(
                        title = stringResource(R.string.dashboard_debt_title),
                        subtitle = stringResource(R.string.dashboard_debt_desc),
                        leading = { IconBadge(Icons.Rounded.Payments, Tone.Rose) },
                        trailing = {
                            if (badges.debtUnpaidCount > 0) {
                                StatusPill(stringResource(R.string.dashboard_badge_debt_left, badges.debtOutstanding.formatRupiah()))
                            }
                            if (badges.debtDueThisMonth > 0) {
                                StatusPill(stringResource(R.string.dashboard_badge_debt_due, badges.debtDueThisMonth), tone = Tone.Rose)
                            }
                            Chevron()
                        },
                        onClick = onDebts,
                    )
                    ListDivider()
                    ListRow(
                        title = stringResource(R.string.dashboard_recurring_title),
                        subtitle = stringResource(R.string.dashboard_recurring_desc),
                        leading = { IconBadge(Icons.Rounded.Repeat, Tone.Peach) },
                        trailing = {
                            if (badges.ruleCount > 0) {
                                if (badges.billsUnpaidThisMonth > 0) {
                                    StatusPill(stringResource(R.string.dashboard_badge_bills, badges.billsUnpaidThisMonth), tone = Tone.Peach)
                                } else {
                                    StatusPill(stringResource(R.string.dashboard_badge_bills_done), tone = Tone.Mint)
                                }
                            }
                            Chevron()
                        },
                        onClick = onRecurring,
                    )
                }
            }
            item {
                AppCard(Modifier.padding(horizontal = Spacing.gutter).padding(top = Spacing.lg)) {
                    SegmentedChoice(PeriodMode.entries, ui.mode, { modeLabels.getValue(it) }, vm::selectMode)
                    PeriodStepper(ui, onPrevious = { vm.step(-1) }, onNext = { vm.step(1) })
                    if (ui.income.isNotEmpty()) {
                        FlowTiles(
                            incomeLabel = stringResource(R.string.common_income),
                            income = ui.income[ui.selected],
                            expenseLabel = stringResource(R.string.common_expense),
                            expense = ui.expense[ui.selected],
                        )
                        if (ui.mode == PeriodMode.MONTH) {
                            BarChart(
                                labels = monthLabels,
                                first = ui.income,
                                second = ui.expense,
                                firstLabel = stringResource(R.string.common_income),
                                secondLabel = stringResource(R.string.common_expense),
                                height = 150.dp,
                                selected = ui.selected,
                            )
                        } else {
                            QuarterColumns(income = ui.income, expense = ui.expense, selected = ui.selected)
                        }
                    }
                }
            }
            item { SectionLabel(stringResource(R.string.dashboard_recent_title), Modifier.padding(horizontal = Spacing.textGutter)) }
            if (ui.recent.isEmpty() && ui.loaded) {
                item {
                    EmptyHint(
                        title = stringResource(R.string.dashboard_empty_title),
                        message = stringResource(R.string.dashboard_empty_message),
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        tone = Tone.Lavender,
                        action = EmptyAction(stringResource(R.string.dashboard_empty_action), onAddTransaction, Icons.Rounded.Add),
                        modifier = Modifier.padding(horizontal = Spacing.gutter),
                    )
                }
            }
            transactionGroups(groups, onOpen = onOpenTransaction)
        }
    }
}

/** Panah kiri/kanan dengan nama periode di tengah. Tahun diganti lewat pemilih tahun di header. */
@Composable
private fun PeriodStepper(ui: DashboardUi, onPrevious: () -> Unit, onNext: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        ActionIcon(Icons.Rounded.ChevronLeft, stringResource(R.string.period_previous), onPrevious, enabled = ui.selected > 0, tonal = true)
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(ui.periodLabel.asString(), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            ui.periodHint?.let { StatusPill(it.asString(), Modifier.padding(top = Spacing.xs)) }
        }
        ActionIcon(Icons.Rounded.ChevronRight, stringResource(R.string.period_next), onNext, enabled = ui.selected < ui.income.lastIndex, tonal = true)
    }
}
