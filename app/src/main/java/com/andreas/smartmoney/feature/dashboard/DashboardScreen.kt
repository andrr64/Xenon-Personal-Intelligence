package com.andreas.smartmoney.feature.dashboard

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.core.money.Money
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
import com.andreas.smartmoney.core.ui.components.SegmentedChoice
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.components.YearPicker
import com.andreas.smartmoney.core.ui.components.groupByDay
import com.andreas.smartmoney.core.ui.components.transactionGroups
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.di.UnlockedScope
import com.andreas.smartmoney.domain.model.TransactionItem
import com.andreas.smartmoney.domain.usecase.Stats
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.LocalDate

/** Cara melihat pemasukan dan pengeluaran di beranda: per bulan (12 periode) atau per kuartal (4 periode). */
enum class PeriodMode(val label: String) { MONTH("Bulan"), QUARTER("Kuartal") }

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
    val periodLabel: String
        get() = when (mode) {
            PeriodMode.MONTH -> "${DateFormat.monthName(selected)} $year"
            PeriodMode.QUARTER -> "Kuartal ${selected + 1} $year"
        }

    /** Keterangan kecil di bawah label, mis. "Okt – Des" untuk kuartal. */
    val periodHint: String?
        get() = if (mode == PeriodMode.QUARTER) "${DateFormat.monthShort(selected * 3)} – ${DateFormat.monthShort(selected * 3 + 2)}" else null
}

class DashboardViewModel(scope: UnlockedScope) : ViewModel() {
    private val zone = Periods.zone()
    private val year = MutableStateFlow(Periods.currentYear(zone))
    private val mode = MutableStateFlow(PeriodMode.MONTH)

    /** Periode pilihan pengguna; null = periode berjalan (tahun ini) atau periode terakhir (tahun lampau). */
    private val picked = MutableStateFlow<Int?>(null)

    private val statRows = year.flatMapLatest { scope.transactions.observeStatRows(Periods.yearRange(it, zone)) }
    private val selection = combine(year, mode, picked) { y, m, p -> Triple(y, m, p) }

    val ui: StateFlow<DashboardUi> = combine(
        scope.wallets.observeNetWorth(),
        scope.transactions.observeYears(),
        statRows,
        scope.transactions.observeRecent(RECENT_LIMIT),
        selection,
    ) { netWorth, years, rows, recent, (selectedYear, selectedMode, pick) ->
        val monthly = Stats.monthly(rows, selectedYear, zone)
        // Kuartal = jumlah tiga bulan berurutan, sehingga konsisten dengan tampilan bulan.
        val income = if (selectedMode == PeriodMode.MONTH) monthly.income else monthly.income.chunked(3).map { Money.sum(it) }
        val expense = if (selectedMode == PeriodMode.MONTH) monthly.expense else monthly.expense.chunked(3).map { Money.sum(it) }
        val today = LocalDate.now(zone)
        val default = when {
            selectedYear != today.year -> income.lastIndex
            selectedMode == PeriodMode.MONTH -> today.monthValue - 1
            else -> (today.monthValue - 1) / 3
        }
        DashboardUi(
            netWorth = netWorth,
            year = selectedYear,
            years = years,
            mode = selectedMode,
            income = income,
            expense = expense,
            selected = (pick ?: default).coerceIn(0, income.lastIndex),
            recent = recent,
            loaded = true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardUi(year = year.value))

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
) {
    val ui by vm.ui.collectAsState()
    val groups = remember(ui.recent) { groupByDay(ui.recent) }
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
                ScreenHeader("Smart Money", subtitle = "Ringkasan keuangan") {
                    YearPicker(ui.years, ui.year, vm::selectYear)
                }
            }
            item { BalanceHero("Total kekayaan", ui.netWorth, Modifier.padding(horizontal = Spacing.gutter)) }
            item {
                AppCard(Modifier.padding(horizontal = Spacing.gutter).padding(top = Spacing.lg)) {
                    SegmentedChoice(PeriodMode.entries, ui.mode, { it.label }, vm::selectMode)
                    PeriodStepper(ui, onPrevious = { vm.step(-1) }, onNext = { vm.step(1) })
                    if (ui.income.isNotEmpty()) {
                        FlowTiles(
                            incomeLabel = "Pemasukan",
                            income = ui.income[ui.selected],
                            expenseLabel = "Pengeluaran",
                            expense = ui.expense[ui.selected],
                        )
                        if (ui.mode == PeriodMode.MONTH) {
                            BarChart(
                                labels = (0 until 12).map { DateFormat.monthShort(it) },
                                first = ui.income,
                                second = ui.expense,
                                firstLabel = "Pemasukan",
                                secondLabel = "Pengeluaran",
                                height = 150.dp,
                                selected = ui.selected,
                            )
                        } else {
                            QuarterColumns(income = ui.income, expense = ui.expense, selected = ui.selected)
                        }
                    }
                }
            }
            item { SectionLabel("Transaksi terbaru", Modifier.padding(horizontal = Spacing.textGutter)) }
            if (ui.recent.isEmpty() && ui.loaded) {
                item {
                    EmptyHint(
                        title = "Belum ada transaksi",
                        message = "Catatan pemasukan, pengeluaran, dan transfer akan muncul di sini.",
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        tone = Tone.Lavender,
                        action = EmptyAction("Catat transaksi", onAddTransaction, Icons.Rounded.Add),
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
        ActionIcon(Icons.Rounded.ChevronLeft, "Periode sebelumnya", onPrevious, enabled = ui.selected > 0, tonal = true)
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(ui.periodLabel, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            ui.periodHint?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        ActionIcon(Icons.Rounded.ChevronRight, "Periode berikutnya", onNext, enabled = ui.selected < ui.income.lastIndex, tonal = true)
    }
}
