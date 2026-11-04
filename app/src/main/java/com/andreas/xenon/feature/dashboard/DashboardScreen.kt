package com.andreas.xenon.feature.dashboard

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.annotation.StringRes
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.andreas.xenon.R
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.time.DateFormat
import com.andreas.xenon.core.time.Periods
import com.andreas.xenon.core.ui.components.ActionIcon
import com.andreas.xenon.core.ui.components.AppCard
import com.andreas.xenon.core.ui.components.BalanceHero
import com.andreas.xenon.core.ui.components.BarChart
import com.andreas.xenon.core.ui.components.CatatButton
import com.andreas.xenon.core.ui.components.EmptyAction
import com.andreas.xenon.core.ui.components.EmptyHint
import com.andreas.xenon.core.ui.components.MetricTile
import com.andreas.xenon.core.ui.components.NavTile
import com.andreas.xenon.core.ui.components.QuarterColumns
import com.andreas.xenon.core.ui.components.ScreenHeader
import com.andreas.xenon.core.ui.components.SectionLabel
import com.andreas.xenon.core.ui.components.SegmentedChoice
import com.andreas.xenon.core.ui.components.StatusPill
import com.andreas.xenon.core.ui.components.Tone
import com.andreas.xenon.core.ui.components.YearPicker
import com.andreas.xenon.core.ui.components.groupByDay
import com.andreas.xenon.core.ui.components.transactionGroups
import com.andreas.xenon.core.ui.text.UiText
import com.andreas.xenon.core.ui.text.asString
import com.andreas.xenon.core.ui.text.uiText
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.theme.accentRingBrush
import com.andreas.xenon.domain.model.TransactionItem
import com.andreas.xenon.domain.model.TxType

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

@Composable
fun DashboardScreen(
    vm: DashboardViewModel,
    onAddTransaction: () -> Unit,
    onOpenTransaction: (Long) -> Unit,
    onChat: () -> Unit,
    onFuture: () -> Unit,
    onDebts: () -> Unit,
    onRecurring: () -> Unit,
    onGoals: () -> Unit,
    onSpendLimits: () -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val groups = remember(ui.recent) { groupByDay(ui.recent) }
    val monthLabels = remember { List(12) { DateFormat.monthShort(it) } }
    // Label mode dihitung di sini (konteks Composable), karena SegmentedChoice meminta lambda biasa.
    val monthLabel = stringResource(PeriodMode.MONTH.labelRes)
    val quarterLabel = stringResource(PeriodMode.QUARTER.labelRes)
    val modeLabels = remember(monthLabel, quarterLabel) {
        mapOf(PeriodMode.MONTH to monthLabel, PeriodMode.QUARTER to quarterLabel)
    }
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
                    ActionIcon(
                        icon = Icons.Rounded.Mic,
                        contentDescription = stringResource(R.string.chat_open_description),
                        onClick = onChat,
                        tonal = true,
                        modifier = Modifier.border(2.dp, MaterialTheme.colorScheme.accentRingBrush, CircleShape),
                    )
                    YearPicker(ui.years, ui.year, vm::selectYear)
                }
            }
            item { BalanceHero(stringResource(R.string.dashboard_total_balance), ui.netWorth, Modifier.padding(horizontal = Spacing.gutter)) }
            // Mosaik: dua ubin angka sejajar tepat di bawah kartu saldo.
            if (ui.income.isNotEmpty()) {
                item {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = Spacing.gutter).padding(top = Spacing.lg),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    ) {
                        MetricTile(stringResource(R.string.common_income), ui.income[ui.selected], TxType.INCOME, Modifier.weight(1f))
                        MetricTile(stringResource(R.string.common_expense), ui.expense[ui.selected], TxType.EXPENSE, Modifier.weight(1f))
                    }
                }
            }
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.gutter)
                        .padding(top = Spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    ) {
                        NavTile(
                            title = stringResource(R.string.dashboard_future_title),
                            icon = Icons.Rounded.Insights,
                            tone = Tone.Lavender,
                            onClick = onFuture,
                            modifier = Modifier.weight(1f),
                        )
                        NavTile(
                            title = stringResource(R.string.dashboard_debt_title),
                            icon = Icons.Rounded.Payments,
                            tone = Tone.Rose,
                            onClick = onDebts,
                            modifier = Modifier.weight(1f),
                        )
                        NavTile(
                            title = stringResource(R.string.dashboard_recurring_title),
                            icon = Icons.Rounded.Repeat,
                            tone = Tone.Butter,
                            onClick = onRecurring,
                            modifier = Modifier.weight(1f),
                        )
                        NavTile(
                            title = stringResource(R.string.dashboard_goals_title),
                            icon = Icons.Rounded.Star,
                            tone = Tone.Sky,
                            onClick = onGoals,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    ) {
                        NavTile(
                            title = stringResource(R.string.dashboard_limit_title),
                            icon = Icons.Rounded.Speed,
                            tone = Tone.Mint,
                            onClick = onSpendLimits,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.weight(1f))
                        Spacer(Modifier.weight(1f))
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
            item {
                AppCard(Modifier.padding(horizontal = Spacing.gutter).padding(top = Spacing.lg)) {
                    SegmentedChoice(PeriodMode.entries, ui.mode, { modeLabels.getValue(it) }, vm::selectMode)
                    PeriodStepper(ui, onPrevious = { vm.step(-1) }, onNext = { vm.step(1) })
                    if (ui.income.isNotEmpty()) {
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
