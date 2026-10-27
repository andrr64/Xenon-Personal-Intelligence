@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.smartmoney.feature.transactions

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.andreas.smartmoney.core.ui.text.resolve
import com.andreas.smartmoney.core.ui.labels.labelRes
import com.andreas.smartmoney.core.money.formatRupiah
import com.andreas.smartmoney.core.ui.components.AmountText
import com.andreas.smartmoney.core.ui.components.AppCard
import com.andreas.smartmoney.core.ui.components.CatatButton
import com.andreas.smartmoney.core.ui.components.BarChart
import com.andreas.smartmoney.core.ui.components.DonutChart
import com.andreas.smartmoney.core.time.DateFormat
import com.andreas.smartmoney.domain.usecase.MonthlyTotals
import com.andreas.smartmoney.core.ui.components.EmptyAction
import com.andreas.smartmoney.core.ui.components.EmptyHint
import com.andreas.smartmoney.core.ui.components.HeroCard
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.ui.theme.BalanceAmountStyle
import com.andreas.smartmoney.core.ui.theme.LocalMoneyColors
import com.andreas.smartmoney.core.ui.theme.PillShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.andreas.smartmoney.core.ui.components.KeyValueRow
import com.andreas.smartmoney.core.ui.components.PillChip
import com.andreas.smartmoney.core.ui.components.ScreenHeader
import com.andreas.smartmoney.core.ui.components.SectionCard
import com.andreas.smartmoney.core.ui.components.SectionLabel
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.components.YearPicker
import com.andreas.smartmoney.core.ui.components.groupByDay
import com.andreas.smartmoney.core.ui.components.toComposeColor
import com.andreas.smartmoney.core.ui.components.transactionGroups
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.domain.model.TxType
import com.andreas.smartmoney.domain.usecase.Summary
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.ui.text.UiText
import com.andreas.smartmoney.core.ui.text.asString
import kotlinx.coroutines.flow.map

/** Terjemahan UiText di luar Composable (di dalam coroutine); padanan asString(). */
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
            item {
                ScreenHeader(stringResource(R.string.common_transactions), subtitle = stringResource(R.string.tx_subtitle)) {
                    YearPicker(ui.years, ui.year, vm::selectYear)
                }
            }
            if (summary != null && ui.loaded) {
                item { SummaryPanel(summary) }
                // Dua grafik dalam satu baris yang bisa digeser: per bulan, lalu per kategori.
                item {
                    LazyRow(
                        modifier = Modifier.padding(top = Spacing.md),
                        contentPadding = PaddingValues(horizontal = Spacing.gutter),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    ) {
                        item { MonthlyChartCard(ui.monthly, ui.year, Modifier.fillParentMaxWidth(0.86f)) }
                        item {
                            SectionCard(
                                title = stringResource(R.string.tx_chart_title),
                                modifier = Modifier.fillParentMaxWidth(0.86f),
                            ) {
                                if (ui.slices.isEmpty()) {
                                    EmptyHint(
                                        title = stringResource(R.string.tx_chart_empty_title),
                                        message = stringResource(R.string.tx_chart_empty_message, ui.year),
                                        icon = Icons.Rounded.DonutLarge,
                                    )
                                } else {
                                    // Nama slice: null = tanpa kategori, isOther = gabungan "Lainnya" (kontrak B8a).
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
                }
            }
            item { SectionLabel(stringResource(R.string.tx_all_title), Modifier.padding(horizontal = Spacing.textGutter)) }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = Spacing.gutter),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    item {
                        PillChip(stringResource(R.string.tx_filter_all), selected = ui.filterType == null, onClick = { vm.selectType(null) })
                    }
                    items(TxType.entries, key = { it.name }) { type ->
                        PillChip(stringResource(type.labelRes()), selected = ui.filterType == type, onClick = { vm.selectType(type) })
                    }
                }
            }
            if (ui.loaded && ui.items.isEmpty()) {
                item {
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
            transactionGroups(groups, onOpen = onOpenTransaction, onDelete = vm::delete)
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

/** Grafik batang pemasukan dan pengeluaran per bulan. Kosong bila belum ada data di tahun ini. */
@Composable
private fun MonthlyChartCard(monthly: MonthlyTotals?, year: Int, modifier: Modifier = Modifier) {
    SectionCard(title = stringResource(R.string.tx_chart_monthly_title), modifier = modifier) {
        val hasData = monthly != null && (monthly.income + monthly.expense).any { it.minor != 0L }
        if (monthly == null || !hasData) {
            EmptyHint(
                title = stringResource(R.string.tx_chart_empty_title),
                message = stringResource(R.string.tx_chart_empty_message, year),
                icon = Icons.Rounded.DonutLarge,
            )
        } else {
            BarChart(
                labels = List(12) { DateFormat.monthShort(it) },
                first = monthly.income,
                second = monthly.expense,
                firstLabel = stringResource(R.string.common_income),
                secondLabel = stringResource(R.string.common_expense),
                height = 150.dp,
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
            .height(8.dp)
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
