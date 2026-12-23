package com.andreas.xenon.feature.dashboard

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.xenon.R
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.time.DateFormat
import com.andreas.xenon.core.time.Periods
import com.andreas.xenon.core.ui.components.input.ActionIcon
import com.andreas.xenon.core.ui.components.layout.AppCard
import com.andreas.xenon.core.ui.components.finance.BalanceHero
import com.andreas.xenon.core.ui.components.finance.BalanceVisibility
import com.andreas.xenon.core.ui.components.chart.BarChart
import com.andreas.xenon.core.ui.components.input.CatatButton
import com.andreas.xenon.core.ui.components.feedback.EmptyAction
import com.andreas.xenon.core.ui.components.feedback.EmptyHint
import com.andreas.xenon.core.ui.components.finance.LocalBalanceVisibility
import com.andreas.xenon.core.ui.components.layout.MetricTile
import com.andreas.xenon.core.ui.components.chart.QuarterColumns
import com.andreas.xenon.core.ui.components.layout.ScreenHeader
import com.andreas.xenon.core.ui.components.layout.SectionLabel
import com.andreas.xenon.core.ui.components.input.SegmentedChoice
import com.andreas.xenon.core.ui.components.feedback.Tone
import com.andreas.xenon.core.ui.components.input.YearPicker
import com.andreas.xenon.core.ui.components.finance.groupByDay
import com.andreas.xenon.core.ui.components.finance.transactionGroups
import com.andreas.xenon.core.ui.preview.XenonScreenPreview
import com.andreas.xenon.core.ui.text.UiText
import com.andreas.xenon.core.ui.text.uiText
import com.andreas.xenon.core.ui.theme.Sizes
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.theme.XenonTheme
import com.andreas.xenon.domain.model.SpendLimitStatus
import com.andreas.xenon.domain.model.TransactionItem
import com.andreas.xenon.domain.model.TxType

/** Cara melihat pemasukan dan pengeluaran di beranda: per bulan (12 periode) atau per kuartal (4 periode). */
enum class PeriodMode(@param:StringRes val labelRes: Int) { MONTH(R.string.common_month), QUARTER(R.string.common_quarter) }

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
    val limits: List<SpendLimitStatus> = emptyList(),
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
    onSpendLimits: () -> Unit,
    onOpenLimit: (Long) -> Unit = {},
    onTransactions: () -> Unit = {},
    onOpenDrawer: () -> Unit = {},
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    DashboardContent(
        ui = ui,
        onSelectYear = vm::selectYear,
        onSelectMode = vm::selectMode,
        onStep = vm::step,
        onAddTransaction = onAddTransaction,
        onOpenTransaction = onOpenTransaction,
        onChat = onChat,
        onFuture = onFuture,
        onDebts = onDebts,
        onSpendLimits = onSpendLimits,
        onOpenLimit = onOpenLimit,
        onTransactions = onTransactions,
        onOpenDrawer = onOpenDrawer,
    )
}

@Composable
internal fun DashboardContent(
    ui: DashboardUi,
    onSelectYear: (Int) -> Unit,
    onSelectMode: (PeriodMode) -> Unit,
    onStep: (Int) -> Unit,
    onAddTransaction: () -> Unit,
    onOpenTransaction: (Long) -> Unit,
    onChat: () -> Unit,
    onFuture: () -> Unit,
    onDebts: () -> Unit,
    onSpendLimits: () -> Unit,
    onOpenLimit: (Long) -> Unit,
    onTransactions: () -> Unit = {},
    onOpenDrawer: () -> Unit,
) {
    val groups = remember(ui.recent) { groupByDay(ui.recent) }
    val monthLabels = remember { List(12) { DateFormat.monthShort(it) } }
    val sortedLimits = remember(ui.limits) {
        ui.limits.sortedByDescending { it.usageFraction() }
    }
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
            contentPadding = PaddingValues(bottom = Spacing.fabClearance),
        ) {
            item(key = "header") {
                ScreenHeader(
                    title = stringResource(R.string.app_name),
                    navigationIcon = {
                        ActionIcon(
                            icon = Icons.Rounded.Menu,
                            contentDescription = stringResource(R.string.menu_open_description),
                            onClick = onOpenDrawer,
                            tonal = true,
                        )
                    },
                ) {
//                    ActionIcon(
//                        icon = Icons.Rounded.AutoAwesome,
//                        contentDescription = stringResource(R.string.chat_open_description),
//                        onClick = onChat,
//                        tonal = true,
//                        tint = MaterialTheme.colorScheme.primary,
//                    )
                    YearPicker(ui.years, ui.year, onSelectYear)
                }
            }
            item(key = "hero") {
                BalanceHero(
                    stringResource(R.string.dashboard_total_balance),
                    ui.netWorth,
                    Modifier.padding(horizontal = Spacing.gutter).padding(top = Spacing.sm),
                )
            }
            item(key = "metrics") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.gutter)
                        .padding(top = Spacing.lg),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    if (ui.income.isNotEmpty()) {
                        MetricTile(stringResource(R.string.common_income), ui.income[ui.selected], TxType.INCOME, Modifier.weight(1f), isWithPositiveNegatif = false)
                        MetricTile(stringResource(R.string.common_expense), ui.expense[ui.selected], TxType.EXPENSE, Modifier.weight(1f), isWithPositiveNegatif = false)
                    }
                }
            }
            item(key = "shortcuts") {
                DashboardShortcutsRow(onChat, onDebts, onFuture, onTransactions)
            }
//            item(key = "limitHeader") {
//                SectionLabel(
//                    text = stringResource(R.string.dashboard_limit_title),
//                    modifier = Modifier
//                        .fillMaxWidth()
//                        .padding(horizontal = Spacing.textGutter)
//                        .padding(top = Spacing.lg),
//                )
//            }
            item(key = "limits") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = Spacing.lg)
                ) {
                    DashboardLimitsCard(
                        limits = sortedLimits,
                        onOpenLimit = onOpenLimit,
                        onSpendLimits = onSpendLimits,
                    )
                }
            }
            item(key = "chart") {
                AppCard(Modifier.padding(horizontal = Spacing.gutter)
                    // .padding(top = Spacing.lg)
                ) {
                    SegmentedChoice(PeriodMode.entries, ui.mode, { modeLabels.getValue(it) }, onSelectMode)
                    PeriodStepper(ui, onPrevious = { onStep(-1) }, onNext = { onStep(1) })
                    if (ui.income.isNotEmpty()) {
                        if (ui.mode == PeriodMode.MONTH) {
                            BarChart(
                                labels = monthLabels,
                                first = ui.income,
                                second = ui.expense,
                                firstLabel = stringResource(R.string.common_income),
                                secondLabel = stringResource(R.string.common_expense),
                                height = Sizes.chartDashboard,
                                selected = ui.selected,
                            )
                        } else {
                            QuarterColumns(income = ui.income, expense = ui.expense, selected = ui.selected)
                        }
                    }
                }
            }
            item(key = "recentHeader") {
                SectionLabel(stringResource(R.string.dashboard_recent_title), Modifier.padding(horizontal = Spacing.textGutter))
            }
            if (ui.recent.isEmpty() && ui.loaded) {
                item(key = "empty") {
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

@XenonScreenPreview
@Composable
private fun DashboardContentPreview() {
    XenonTheme {
        CompositionLocalProvider(LocalBalanceVisibility provides BalanceVisibility(false) {}) {
            DashboardContent(
                ui = DashboardUi(
                    netWorth = Money(12_500_000L),
                    year = 2026,
                    years = listOf(2026, 2025),
                    income = List(12) { Money(3_000_000L) },
                    expense = List(12) { Money(1_800_000L) },
                    selected = 9,
                    loaded = true,
                ),
                onSelectYear = {},
                onSelectMode = {},
                onStep = {},
                onAddTransaction = {},
                onOpenTransaction = {},
                onChat = {},
                onFuture = {},
                onDebts = {},
                onSpendLimits = {},
                onOpenLimit = {},
                onOpenDrawer = {},
            )
        }
    }
}
