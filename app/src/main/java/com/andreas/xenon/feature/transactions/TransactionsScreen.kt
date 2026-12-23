@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.xenon.feature.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.xenon.R
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.money.formatRupiah
import com.andreas.xenon.core.ui.components.input.ActionIcon
import com.andreas.xenon.core.ui.components.finance.AmountText
import com.andreas.xenon.core.ui.components.layout.AppCard
import com.andreas.xenon.core.ui.components.input.CatatButton
import com.andreas.xenon.core.ui.components.chart.DonutChart
import com.andreas.xenon.core.ui.components.feedback.EmptyAction
import com.andreas.xenon.core.ui.components.feedback.EmptyHint
import com.andreas.xenon.core.ui.components.finance.HeroCard
import com.andreas.xenon.core.ui.components.layout.KeyValueRow
import com.andreas.xenon.core.ui.components.chart.MonthColumns
import com.andreas.xenon.core.ui.components.input.PillChip
import com.andreas.xenon.core.ui.components.layout.ScreenHeader
import com.andreas.xenon.core.ui.components.layout.SectionCard
import com.andreas.xenon.core.ui.components.layout.SectionLabel
import com.andreas.xenon.core.ui.components.layout.StatusPill
import com.andreas.xenon.core.ui.components.feedback.Tone
import com.andreas.xenon.core.ui.components.input.YearPicker
import com.andreas.xenon.core.ui.components.finance.groupByDay
import com.andreas.xenon.core.ui.components.finance.toComposeColor
import com.andreas.xenon.core.ui.components.finance.transactionGroups
import com.andreas.xenon.core.ui.labels.labelRes
import com.andreas.xenon.core.ui.preview.XenonScreenPreview
import com.andreas.xenon.core.ui.text.resolve
import com.andreas.xenon.core.ui.theme.BalanceAmountStyle
import com.andreas.xenon.core.ui.theme.LocalMoneyColors
import com.andreas.xenon.core.ui.theme.PillShape
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.theme.XenonTheme
import com.andreas.xenon.domain.model.TxType
import com.andreas.xenon.domain.usecase.transaction.Summary

@Composable
fun TransactionsScreen(
    vm: TransactionsViewModel,
    onAddTransaction: () -> Unit,
    onOpenTransaction: (Long) -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val undoLabel = stringResource(R.string.common_undo)
    LaunchedEffect(Unit) {
        vm.events.collect { event ->
            val result = snackbar.showSnackbar(event.message.resolve(context), actionLabel = if (event.undo != null) undoLabel else null)
            if (result == SnackbarResult.ActionPerformed) event.undo?.let { vm.undo(it) }
        }
    }

    TransactionsContent(
        ui = ui,
        snackbar = snackbar,
        onSelectYear = vm::selectYear,
        onStepMonth = vm::stepMonth,
        onSelectType = vm::selectType,
        onDelete = vm::delete,
        onAddTransaction = onAddTransaction,
        onOpenTransaction = onOpenTransaction,
    )
}

@Composable
internal fun TransactionsContent(
    ui: TransactionsViewModel.Ui,
    snackbar: SnackbarHostState,
    onSelectYear: (Int) -> Unit,
    onStepMonth: (Int) -> Unit,
    onSelectType: (TxType?) -> Unit,
    onDelete: (Long) -> Unit,
    onAddTransaction: () -> Unit,
    onOpenTransaction: (Long) -> Unit,
) {
    val fallback = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.error,
        MaterialTheme.colorScheme.outline,
        MaterialTheme.colorScheme.primaryContainer,
    )
    val groups = remember(ui.items) { groupByDay(ui.items) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = { if (ui.items.isNotEmpty()) CatatButton(onAddTransaction) },
    ) { padding ->
        val summary = ui.summary
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = Spacing.fabClearance),
        ) {
            item(key = "header") {
                ScreenHeader(stringResource(R.string.common_transactions), subtitle = stringResource(R.string.tx_subtitle)) {
                    YearPicker(ui.years, ui.year, onSelectYear)
                }
            }
            if (summary != null && ui.loaded) {
                item(key = "summary") { SummaryPanel(summary) }
                item(key = "monthlyChart") {
                    MonthlyChartCard(
                        chart = ui.rollingChart,
                        onPrevious = { onStepMonth(-1) },
                        onNext = { onStepMonth(1) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Spacing.gutter)
                            .padding(top = Spacing.sm),
                    )
                }
                item(key = "donutChart") {
                    SectionCard(
                        title = stringResource(R.string.tx_chart_title),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Spacing.gutter)
                            .padding(top = Spacing.sm),
                    ) {
                        if (ui.slices.isEmpty()) {
                            EmptyHint(
                                title = stringResource(R.string.tx_chart_empty_title),
                                message = stringResource(R.string.tx_chart_empty_message, ui.year),
                                icon = Icons.Rounded.DonutLarge,
                            )
                        } else {
                            val sliceNames = ui.slices.map { slice ->
                                if (slice.isOther) stringResource(R.string.common_other) else slice.name ?: stringResource(R.string.tx_uncategorized)
                            }
                            DonutChart(
                                slices = ui.slices.mapIndexed { i, slice -> sliceNames[i] to slice.amount },
                                colors = ui.slices.mapIndexed { i, slice ->
                                    slice.colorHex?.toComposeColor() ?: fallback[i % fallback.size]
                                },
                                centerLabel = stringResource(R.string.common_total),
                            )
                        }
                    }
                }
            }
            item(key = "listHeader") {
                SectionLabel(stringResource(R.string.tx_all_title), Modifier.padding(horizontal = Spacing.textGutter))
            }
            item(key = "filters") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = Spacing.gutter),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    item(key = "all") {
                        PillChip(stringResource(R.string.tx_filter_all), selected = ui.filterType == null, onClick = { onSelectType(null) })
                    }
                    items(TxType.entries, key = { it.name }) { type ->
                        PillChip(stringResource(type.labelRes()), selected = ui.filterType == type, onClick = { onSelectType(type) })
                    }
                }
            }
            if (ui.loaded && ui.items.isEmpty()) {
                item(key = "empty") {
                    val filter = ui.filterType
                    EmptyHint(
                        title = if (filter == null) {
                            stringResource(R.string.tx_empty_title)
                        } else {
                            stringResource(R.string.tx_empty_filtered_title, stringResource(filter.labelRes()).lowercase())
                        },
                        message = if (filter == null) {
                            stringResource(R.string.tx_empty_message, ui.year)
                        } else {
                            stringResource(R.string.tx_empty_filtered_message, ui.year)
                        },
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        tone = Tone.Lavender,
                        action = if (filter == null) EmptyAction(stringResource(R.string.tx_empty_action), onAddTransaction, Icons.Rounded.Add) else null,
                        modifier = Modifier.padding(horizontal = Spacing.gutter).padding(top = Spacing.lg),
                    )
                }
            }
            transactionGroups(groups, onOpen = onOpenTransaction, onDelete = onDelete)
        }
    }
}

@Composable
private fun SummaryPanel(summary: Summary) {
    Column(
        Modifier.padding(horizontal = Spacing.gutter).padding(top = Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        // Kartu hero: arus kas bersih, bar pemasukan dan pengeluaran, lalu dua nominal di bawahnya.
        HeroCard {
            Column(Modifier.padding(Spacing.cardPadding), verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                AmountText(summary.net, style = BalanceAmountStyle)
                IncomeExpenseBar(summary.income, summary.expense)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    AmountText(summary.income, type = TxType.INCOME, style = MaterialTheme.typography.titleSmall)
                    AmountText(summary.expense, type = TxType.EXPENSE, style = MaterialTheme.typography.titleSmall)
                }
            }
        }
        AppCard {
            Column {
                KeyValueRow(stringResource(R.string.tx_summary_count), summary.count.toString())
                KeyValueRow(stringResource(R.string.tx_summary_average_expense), summary.averageDailyExpense.formatRupiah())
                val largest = summary.largestExpense.formatRupiah()
                val largestCategory = summary.largestExpenseCategory
                KeyValueRow(
                    stringResource(R.string.tx_summary_largest_expense),
                    if (largestCategory == null) largest else stringResource(R.string.tx_summary_largest_category, largest, largestCategory),
                )
            }
        }
    }
}

/** Grafik batang pemasukan dan pengeluaran 3 bulan (2 bulan sebelum dan bulan ini) dengan panah periode. */
@Composable
private fun MonthlyChartCard(
    chart: TransactionsViewModel.RollingChart?,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SectionCard(title = stringResource(R.string.tx_chart_monthly_title), modifier = modifier) {
        if (chart == null) return@SectionCard

        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ActionIcon(
                icon = Icons.Rounded.ChevronLeft,
                contentDescription = stringResource(R.string.period_previous),
                onClick = onPrevious,
                enabled = chart.canStepBack,
                tonal = true,
            )
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = chart.focusLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
                StatusPill(
                    text = chart.rangeLabel,
                    modifier = Modifier.padding(top = Spacing.xs),
                )
            }
            ActionIcon(
                icon = Icons.Rounded.ChevronRight,
                contentDescription = stringResource(R.string.period_next),
                onClick = onNext,
                enabled = chart.canStepForward,
                tonal = true,
            )
        }

        val hasData = chart.months.any { it.income.minor > 0L || it.expense.minor > 0L }
        if (!hasData) {
            EmptyHint(
                title = stringResource(R.string.tx_chart_empty_title),
                message = stringResource(R.string.tx_chart_empty_message, chart.focusMonth.year),
                icon = Icons.Rounded.DonutLarge,
            )
        } else {
            MonthColumns(
                labels = chart.months.map { it.label },
                income = chart.months.map { it.income },
                expense = chart.months.map { it.expense },
                selected = 2,
            )
        }
    }
}

/** Bar tipis: porsi pemasukan hijau, sisanya pengeluaran merah. Kosong bila belum ada uang di periode ini. */
@Composable
private fun IncomeExpenseBar(income: Money, expense: Money) {
    val money = LocalMoneyColors.current
    val total = income.minor + expense.minor
    Row(
        Modifier
            .fillMaxWidth()
            .height(Spacing.sm)
            .clip(PillShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        if (total > 0L) {
            val share = income.minor.toFloat() / total
            if (share > 0f) Box(Modifier.weight(share).fillMaxHeight().background(money.income))
            if (share < 1f) Box(Modifier.weight(1f - share).fillMaxHeight().background(money.expense))
        }
    }
}

@XenonScreenPreview
@Composable
private fun TransactionsContentPreview() {
    XenonTheme {
        TransactionsContent(
            ui = TransactionsViewModel.Ui(
                years = listOf(2026),
                year = 2026,
                summary = Summary(Money(4_500_000L), Money(1_800_000L), count = 12, Money(90_000L), Money(500_000L), "Makan"),
                loaded = true,
            ),
            snackbar = remember { SnackbarHostState() },
            onSelectYear = {},
            onStepMonth = {},
            onSelectType = {},
            onDelete = {},
            onAddTransaction = {},
            onOpenTransaction = {},
        )
    }
}
