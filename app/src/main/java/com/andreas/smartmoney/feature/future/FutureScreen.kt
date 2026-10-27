package com.andreas.smartmoney.feature.future

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.money.formatCompact
import com.andreas.smartmoney.core.money.formatRupiah
import com.andreas.smartmoney.core.time.DateFormat
import com.andreas.smartmoney.core.ui.components.ActionIcon
import com.andreas.smartmoney.core.ui.components.AmountText
import com.andreas.smartmoney.core.ui.components.AppCard
import com.andreas.smartmoney.core.ui.components.BadgeScrollRow
import com.andreas.smartmoney.core.ui.components.BalanceHero
import com.andreas.smartmoney.core.ui.components.ChartSeries
import com.andreas.smartmoney.core.ui.components.Chevron
import com.andreas.smartmoney.core.ui.components.DetailScaffold
import com.andreas.smartmoney.core.ui.components.EmptyAction
import com.andreas.smartmoney.core.ui.components.EmptyHint
import com.andreas.smartmoney.core.ui.components.GroupedBarChart
import com.andreas.smartmoney.core.ui.components.InfoNote
import com.andreas.smartmoney.core.ui.components.KeyValueRow
import com.andreas.smartmoney.core.ui.components.ListCard
import com.andreas.smartmoney.core.ui.components.ListDivider
import com.andreas.smartmoney.core.ui.components.ListRow
import com.andreas.smartmoney.core.ui.components.LoadingBox
import com.andreas.smartmoney.core.ui.components.SectionCard
import com.andreas.smartmoney.core.ui.components.SectionLabel
import com.andreas.smartmoney.core.ui.components.StatusPill
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.theme.LocalMoneyColors
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.domain.model.FutureResult
import com.andreas.smartmoney.domain.model.FutureStatus
import com.andreas.smartmoney.domain.model.MonthForecast
import com.andreas.smartmoney.domain.model.TxType
import java.time.YearMonth

internal fun YearMonth.label(): String = "${DateFormat.monthName(monthValue - 1)} $year"

internal fun YearMonth.shortLabel(): String = DateFormat.monthShort(monthValue - 1)

/** Layar Future: ringkasan saldo, grafik, peringatan, rincian bulan, dan rencana pemasukan serta pengeluaran. */
@Composable
fun FutureScreen(
    vm: FutureViewModel,
    onBack: () -> Unit,
    onAddPlan: () -> Unit,
    onOpenPlan: (Long) -> Unit,
    onAddExpensePlan: () -> Unit,
    onOpenExpensePlan: (Long) -> Unit,
    onOpenMonth: (YearMonth) -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    DetailScaffold(title = stringResource(R.string.future_title), onBack = onBack) { padding ->
        Column(
            Modifier
                .fillMaxWidth()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.gutter, vertical = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            val result = ui.result
            if (!ui.loaded || result == null) {
                LoadingBox()
            } else {
                StatusBlock(result, ui.plans.isEmpty(), onAddPlan)
                if (result.status == FutureStatus.READY) {
                    SummaryCard(result, ui.netWorth)
                    SectionCard(
                        title = stringResource(R.string.future_chart_title),
                        content = {
                            GroupedBarChart(
                                visibleCount = 4,
                                focusIndex = result.months.indexOfFirst { it.month == result.currentMonth }.coerceAtLeast(0),
                                labels = result.months.map { it.month.shortLabel() },
                                series = listOf(
                                    ChartSeries(
                                        label = stringResource(R.string.future_chart_legend_balance),
                                        color = MaterialTheme.colorScheme.primary,
                                        values = result.months.map { it.balance },
                                    ),
                                    ChartSeries(
                                        label = stringResource(R.string.common_income),
                                        color = LocalMoneyColors.current.income,
                                        values = result.months.map { it.income },
                                    ),
                                    ChartSeries(
                                        label = stringResource(R.string.common_expense),
                                        color = LocalMoneyColors.current.expense,
                                        values = result.months.map { it.spending },
                                    ),
                                    ChartSeries(
                                        label = stringResource(R.string.future_chart_legend_debt),
                                        color = MaterialTheme.colorScheme.tertiary,
                                        values = result.months.map { it.debt },
                                    ),
                                ),
                            )
                        },
                    )
                    if (result.advice.isNotEmpty()) AdviceRow(result.advice)
                    MonthList(result.months, result.currentMonth, onOpenMonth)
                }
                PlanSection(
                    title = stringResource(R.string.future_income_title),
                    addLabel = stringResource(R.string.future_income_add),
                    emptyTitle = stringResource(R.string.future_income_empty_title),
                    emptyMessage = stringResource(R.string.future_income_empty_message),
                    emptyIcon = Icons.Rounded.Savings,
                    rows = ui.plans.map { PlanRowUi(it.id, it.label, it.amount, it.startMonth, it.endMonth, it.inactiveMonths.size) },
                    type = TxType.INCOME,
                    onAdd = onAddPlan,
                    onOpen = onOpenPlan,
                )
                PlanSection(
                    title = stringResource(R.string.future_expense_title),
                    addLabel = stringResource(R.string.future_expense_add),
                    emptyTitle = stringResource(R.string.future_expense_empty_title),
                    emptyMessage = stringResource(R.string.future_expense_empty_message),
                    emptyIcon = Icons.Rounded.Receipt,
                    rows = ui.expensePlans.map {
                        PlanRowUi(it.id, it.label, it.amount, it.startMonth, it.endMonth, it.inactiveMonths.size)
                    },
                    type = TxType.EXPENSE,
                    onAdd = onAddExpensePlan,
                    onOpen = onOpenExpensePlan,
                )
                InfoNote(stringResource(R.string.future_note))
            }
        }
    }
}

@Composable
private fun StatusBlock(result: FutureResult, noPlans: Boolean, onAddPlan: () -> Unit) {
    // Bila belum ada rencana sama sekali, bagian rencana pemasukan sudah menjelaskan dan memberi aksi.
    if (noPlans) return
    when (result.status) {
        FutureStatus.NEEDS_PLAN -> EmptyHint(
            title = stringResource(R.string.future_status_needs_plan_title),
            message = stringResource(
                R.string.future_status_needs_plan_message,
                result.firstUncovered?.label() ?: result.currentMonth.label(),
            ),
            icon = Icons.Rounded.Warning,
            tone = Tone.Peach,
            action = EmptyAction(stringResource(R.string.future_status_action), onAddPlan, Icons.Rounded.Add),
        )
        FutureStatus.EXPIRED -> EmptyHint(
            title = stringResource(R.string.future_status_expired_title),
            message = stringResource(R.string.future_status_expired_message),
            icon = Icons.Rounded.Warning,
            tone = Tone.Peach,
            action = EmptyAction(stringResource(R.string.future_status_action), onAddPlan, Icons.Rounded.Add),
        )
        FutureStatus.READY -> Unit
    }
}

/**
 * Ringkasan di atas Future: satu kartu hero berisi saldo akhir, lalu badge untuk saldo sekarang, titik terendah, dan
 * skenario pengeluaran tinggi. Rinciannya tetap ada di kartu lain, jadi di sini hanya angka kunci.
 */
@Composable
private fun SummaryCard(result: FutureResult, netWorth: Money) {
    val end = result.endBalance ?: return
    val lowest = result.lowestBalance ?: end
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        BalanceHero(
            title = stringResource(R.string.future_summary_end_normal, end.month.label()),
            amount = end.balance,
            icon = Icons.AutoMirrored.Rounded.TrendingUp,
        )
        AppCard { KeyValueRow(stringResource(R.string.future_summary_now), netWorth.formatRupiah()) }
        AppCard { KeyValueRow(stringResource(R.string.future_summary_lowest, lowest.month.label()), lowest.balance.formatRupiah()) }
        AppCard { KeyValueRow(stringResource(R.string.future_summary_end_high, end.month.label()), end.balanceHigh.formatRupiah()) }
        Column(Modifier.padding(horizontal = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(
                stringResource(R.string.future_summary_horizon, result.horizonEnd?.label().orEmpty()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                stringResource(R.string.future_summary_history, result.historyMonths),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Selisih saldo dibanding bulan sebelumnya, ditulis dengan tanda + atau − (minus Unicode). Saldo bersifat kumulatif,
 * jadi selisih ini sama dengan arus bersih bulan itu.
 */
private fun Money.signedCompact(): String =
    if (minor < 0L) "− " + Money(-minor).formatCompact() else "+ " + formatCompact()

@Composable
private fun MonthList(months: List<MonthForecast>, currentMonth: YearMonth, onOpenMonth: (YearMonth) -> Unit) {
    val money = LocalMoneyColors.current
    Column {
        SectionLabel(stringResource(R.string.future_month_title), Modifier.padding(horizontal = Spacing.xs))
        ListCard {
            months.forEachIndexed { index, item ->
                if (index > 0) ListDivider()
                // Selisih hanya untuk bulan ke-2 dan seterusnya. Bulan pertama tidak punya bulan sebelumnya di proyeksi.
                val delta = if (index > 0) item.balance - months[index - 1].balance else null
                // Judul dan saldo di baris atas, badge di bawahnya memakai lebar penuh supaya tetap satu baris.
                // Panah berada di tengah vertikal seluruh kartu, bukan hanya di baris judul.
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { onOpenMonth(item.month) }
                        .padding(horizontal = Spacing.sm, vertical = Spacing.sm + Spacing.xxs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        // Nama bulan itu teks sekunder, nominal yang jadi fokus kartu.
                        Text(
                            item.month.label(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        AmountText(
                            item.balance,
                            style = MaterialTheme.typography.titleLarge,
                            color = if (item.balance.minor < 0L) money.expense else Color.Unspecified,
                        )
                        // Keluar sama dengan garis dasar + rencana + rutin, jadi saldo = masuk - keluar - hutang.
                        BadgeScrollRow {
                            if (item.month == currentMonth) {
                                StatusPill(stringResource(R.string.future_badge_this_month))
                            }
                            if (delta != null) {
                                StatusPill(
                                    stringResource(R.string.future_badge_delta, delta.signedCompact()),
                                    tone = if (delta.minor < 0L) Tone.Rose else Tone.Neutral,
                                )
                            }
                            StatusPill(stringResource(R.string.future_badge_in, item.income.formatCompact()), tone = Tone.Mint)
                            StatusPill(stringResource(R.string.future_badge_out, item.spending.formatCompact()), tone = Tone.Rose)
                            if (item.debt.minor > 0L) {
                                StatusPill(stringResource(R.string.future_badge_debt, item.debt.formatCompact()), tone = Tone.Peach)
                            }
                        }
                    }
                    Chevron()
                }
            }
        }
    }
}

/** Baris rencana di daftar Future. Dipakai bersama oleh rencana pemasukan dan rencana pengeluaran. */
private data class PlanRowUi(
    val id: Long,
    val label: String,
    val amount: Money,
    val startMonth: YearMonth,
    val endMonth: YearMonth,
    val inactiveCount: Int,
)

@Composable
private fun PlanSection(
    title: String,
    addLabel: String,
    emptyTitle: String,
    emptyMessage: String,
    emptyIcon: ImageVector,
    rows: List<PlanRowUi>,
    type: TxType,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
) {
    Column {
        SectionLabel(
            title,
            Modifier.padding(horizontal = Spacing.xs),
            trailing = {
                ActionIcon(
                    icon = Icons.Rounded.Add,
                    contentDescription = addLabel,
                    onClick = onAdd,
                    tonal = true,
                )
            },
        )
        if (rows.isEmpty()) {
            EmptyHint(
                title = emptyTitle,
                message = emptyMessage,
                icon = emptyIcon,
                action = EmptyAction(addLabel, onAdd, Icons.Rounded.Add),
            )
        } else {
            ListCard {
                rows.forEachIndexed { index, row ->
                    if (index > 0) ListDivider()
                    ListRow(
                        title = row.label,
                        subtitle = if (row.inactiveCount > 0) {
                            stringResource(R.string.future_plan_range_off, row.startMonth.label(), row.endMonth.label(), row.inactiveCount)
                        } else {
                            stringResource(R.string.future_plan_range, row.startMonth.label(), row.endMonth.label())
                        },
                        trailing = {
                            Column(horizontalAlignment = Alignment.End) {
                                AmountText(row.amount, type = type)
                                Text(
                                    stringResource(R.string.future_plan_per_month),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Chevron()
                        },
                        onClick = { onOpen(row.id) },
                    )
                }
            }
        }
    }
}
