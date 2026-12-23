package com.andreas.xenon.feature.future

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.xenon.core.ui.preview.XenonScreenPreview
import com.andreas.xenon.R
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.money.formatCompact
import com.andreas.xenon.core.money.formatRupiah
import com.andreas.xenon.core.time.DateFormat
import com.andreas.xenon.core.ui.components.input.ActionIcon
import com.andreas.xenon.core.ui.components.finance.AmountText
import com.andreas.xenon.core.ui.components.layout.AppCard
import com.andreas.xenon.core.ui.components.finance.BalanceHero
import com.andreas.xenon.core.ui.components.chart.ChartSeries
import com.andreas.xenon.core.ui.components.layout.Chevron
import com.andreas.xenon.core.ui.components.layout.DetailScaffold
import com.andreas.xenon.core.ui.components.feedback.EmptyAction
import com.andreas.xenon.core.ui.components.feedback.EmptyHint
import com.andreas.xenon.core.ui.components.feedback.IconBadge
import com.andreas.xenon.core.ui.components.chart.GroupedBarChart
import com.andreas.xenon.core.ui.components.feedback.InfoNote
import com.andreas.xenon.core.ui.components.layout.KeyValueRow
import com.andreas.xenon.core.ui.components.layout.ListDivider
import com.andreas.xenon.core.ui.components.layout.ListRow
import com.andreas.xenon.core.ui.components.layout.LoadingBox
import com.andreas.xenon.core.ui.components.layout.SectionCard
import com.andreas.xenon.core.ui.components.layout.SectionLabel
import com.andreas.xenon.core.ui.components.layout.StatusPill
import com.andreas.xenon.core.ui.components.feedback.Tone
import com.andreas.xenon.core.ui.theme.LocalMoneyColors
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.theme.XenonTheme
import com.andreas.xenon.domain.model.FutureResult
import com.andreas.xenon.domain.model.FutureStatus
import com.andreas.xenon.domain.model.MonthForecast
import com.andreas.xenon.domain.model.TxType
import com.andreas.xenon.domain.usecase.future.FutureUi
import java.time.LocalDate
import java.time.YearMonth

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
    FutureContent(
        ui = ui,
        onBack = onBack,
        onAddPlan = onAddPlan,
        onOpenPlan = onOpenPlan,
        onAddExpensePlan = onAddExpensePlan,
        onOpenExpensePlan = onOpenExpensePlan,
        onOpenMonth = onOpenMonth,
    )
}

@Composable
internal fun FutureContent(
    ui: FutureUi,
    onBack: () -> Unit,
    onAddPlan: () -> Unit,
    onOpenPlan: (Long) -> Unit,
    onAddExpensePlan: () -> Unit,
    onOpenExpensePlan: (Long) -> Unit,
    onOpenMonth: (YearMonth) -> Unit,
) {
    DetailScaffold(title = stringResource(R.string.future_title), onBack = onBack) { padding ->
        val result = ui.result
        if (!ui.loaded || result == null) {
            LoadingBox(Modifier.padding(padding))
        } else {
            val incomeRows = ui.plans.map { PlanRowUi(it.id, it.label, it.amount, it.startMonth, it.endMonth, it.inactiveMonths.size) }
            val expenseRows = ui.expensePlans.map { PlanRowUi(it.id, it.label, it.amount, it.startMonth, it.endMonth, it.inactiveMonths.size) }
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(
                    start = Spacing.gutter,
                    end = Spacing.gutter,
                    top = Spacing.sm,
                    bottom = Spacing.xxl,
                ),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                if (ui.plans.isNotEmpty() && result.status != FutureStatus.READY) {
                    item(key = "status") { StatusBlock(result, onAddPlan) }
                }
                if (result.status == FutureStatus.READY) {
                    item(key = "summary") { SummaryCard(result, ui.netWorth) }
                    item(key = "chart") {
                        SectionCard(
                            title = stringResource(R.string.future_chart_title),
                            content = {
                                GroupedBarChart(
                                    visibleCount = 4,
                                    focusIndex = result.months.indexOfFirst { it.month == result.currentMonth }.coerceAtLeast(0),
                                    labels = result.months.map { DateFormat.monthShort(it.month) },
                                    series = listOf(
                                        ChartSeries(
                                            label = stringResource(R.string.future_chart_legend_balance),
                                            color = MaterialTheme.colorScheme.tertiary,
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
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            values = result.months.map { it.debt },
                                        ),
                                    ),
                                )
                            },
                        )
                    }
                    if (result.advice.isNotEmpty()) {
                        item(key = "advice") { AdviceRow(result.advice) }
                    }
                    monthList(result.months, result.currentMonth, onOpenMonth)
                }
                planSection(
                    sectionKey = "inc",
                    titleRes = R.string.future_income_title,
                    addLabelRes = R.string.future_income_add,
                    emptyTitleRes = R.string.future_income_empty_title,
                    emptyMessageRes = R.string.future_income_empty_message,
                    emptyIcon = Icons.Rounded.Savings,
                    rows = incomeRows,
                    type = TxType.INCOME,
                    onAdd = onAddPlan,
                    onOpen = onOpenPlan,
                )
                planSection(
                    sectionKey = "exp",
                    titleRes = R.string.future_expense_title,
                    addLabelRes = R.string.future_expense_add,
                    emptyTitleRes = R.string.future_expense_empty_title,
                    emptyMessageRes = R.string.future_expense_empty_message,
                    emptyIcon = Icons.Rounded.Receipt,
                    rows = expenseRows,
                    type = TxType.EXPENSE,
                    onAdd = onAddExpensePlan,
                    onOpen = onOpenExpensePlan,
                )
                item(key = "note") { InfoNote(stringResource(R.string.future_note)) }
            }
        }
    }
}

@Composable
private fun StatusBlock(result: FutureResult, onAddPlan: () -> Unit) {
    when (result.status) {
        FutureStatus.NEEDS_PLAN -> EmptyHint(
            title = stringResource(R.string.future_status_needs_plan_title),
            message = stringResource(
                R.string.future_status_needs_plan_message,
                DateFormat.monthYear(result.firstUncovered ?: result.currentMonth),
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

/** Ringkasan saldo akhir, saldo sekarang, serta titik terendah proyeksi Future. */
@Composable
private fun SummaryCard(result: FutureResult, netWorth: Money) {
    val end = result.endBalance ?: return
    val lowest = result.lowestBalance ?: end
    BalanceHero(
        title = stringResource(R.string.future_summary_end_normal, DateFormat.monthYear(end.month)),
        amount = end.balance,
        icon = Icons.AutoMirrored.Rounded.TrendingUp,
        footer = {
            KeyValueRow(stringResource(R.string.future_summary_now), netWorth.formatRupiah())
            ListDivider(inset = false)
            KeyValueRow(
                label = stringResource(R.string.future_summary_lowest_short, DateFormat.monthYearShort(lowest.month)),
                value = lowest.balance.formatRupiah(),
                valueColor = if (lowest.balance.minor < 0L) {
                    LocalMoneyColors.current.expense
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
        },
    )
}

private fun Money.signedCompact(): String =
    if (minor < 0L) "− " + Money(-minor).formatCompact() else "+ " + formatCompact()

private fun LazyListScope.monthList(
    months: List<MonthForecast>,
    currentMonth: YearMonth,
    onOpenMonth: (YearMonth) -> Unit,
) {
    item(key = "monthsHeader") {
        SectionLabel(stringResource(R.string.future_month_title), Modifier.padding(horizontal = Spacing.xs))
    }
    item(key = "monthsCard") {
        val money = LocalMoneyColors.current
        val scheme = MaterialTheme.colorScheme
        AppCard(
            contentPadding = PaddingValues(horizontal = Spacing.sm, vertical = Spacing.xs),
            spacing = 0.dp,
        ) {
            months.forEachIndexed { index, item ->
                if (index > 0) ListDivider(inset = false)
                val delta = if (index > 0) item.balance - months[index - 1].balance else null
                val negative = item.balance.minor < 0L
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { onOpenMonth(item.month) }
                        .padding(horizontal = Spacing.sm, vertical = Spacing.sm + Spacing.xxs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                        ) {
                            Text(
                                text = DateFormat.monthYear(item.month),
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (item.month == currentMonth) {
                                StatusPill(stringResource(R.string.future_badge_this_month), tone = Tone.Lavender)
                            }
                        }
                        Text(
                            text = stringResource(
                                R.string.future_month_flow_sub,
                                item.income.formatCompact(),
                                (item.spending + item.debt).formatCompact(),
                            ),
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
                        ) {
                            AmountText(
                                money = item.balance,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (negative) money.expense else scheme.onSurface,
                            )
                            delta?.let { d ->
                                Text(
                                    text = d.signedCompact(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = when {
                                        d.minor < 0L -> money.expense
                                        d.minor > 0L -> money.income
                                        else -> scheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                )
                            }
                        }
                        Chevron()
                    }
                }
            }
        }
    }
}

private data class PlanRowUi(
    val id: Long,
    val label: String,
    val amount: Money,
    val startMonth: YearMonth,
    val endMonth: YearMonth,
    val inactiveCount: Int,
)

private fun LazyListScope.planSection(
    sectionKey: String,
    @StringRes titleRes: Int,
    @StringRes addLabelRes: Int,
    @StringRes emptyTitleRes: Int,
    @StringRes emptyMessageRes: Int,
    emptyIcon: ImageVector,
    rows: List<PlanRowUi>,
    type: TxType,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
) {
    item(key = "$sectionKey-header") {
        SectionLabel(
            stringResource(titleRes),
            Modifier.padding(horizontal = Spacing.xs),
            trailing = {
                ActionIcon(
                    icon = Icons.Rounded.Add,
                    contentDescription = stringResource(addLabelRes),
                    onClick = onAdd,
                    tonal = true,
                )
            },
        )
    }
    if (rows.isEmpty()) {
        item(key = "$sectionKey-empty") {
            EmptyHint(
                title = stringResource(emptyTitleRes),
                message = stringResource(emptyMessageRes),
                icon = emptyIcon,
                action = EmptyAction(stringResource(addLabelRes), onAdd, Icons.Rounded.Add),
            )
        }
    } else {
        item(key = "$sectionKey-card") {
            val badgeTone = if (type == TxType.INCOME) Tone.Mint else Tone.Rose
            AppCard(
                contentPadding = PaddingValues(horizontal = Spacing.sm, vertical = Spacing.xs),
                spacing = 0.dp,
            ) {
                rows.forEachIndexed { index, row ->
                    if (index > 0) ListDivider(inset = true)
                    val startLabel = DateFormat.monthYearShort(row.startMonth)
                    val endLabel = DateFormat.monthYearShort(row.endMonth)
                    ListRow(
                        title = row.label,
                        subtitle = if (row.inactiveCount > 0) {
                            stringResource(R.string.future_plan_range_off, startLabel, endLabel, row.inactiveCount)
                        } else {
                            stringResource(R.string.future_plan_range, startLabel, endLabel)
                        },
                        leading = { IconBadge(emptyIcon, badgeTone) },
                        trailing = {
                            Column(horizontalAlignment = Alignment.End) {
                                AmountText(row.amount, type = type, style = MaterialTheme.typography.titleMedium)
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

@XenonScreenPreview
@Composable
private fun FutureContentPreview() {
    XenonTheme {
        val oct = YearMonth.of(2026, 10)
        FutureContent(
            ui = FutureUi(
                loaded = true,
                today = LocalDate.of(2026, 10, 15),
                netWorth = Money(5_000_000L),
                result = FutureResult(
                    status = FutureStatus.READY,
                    currentMonth = oct,
                    startBalance = Money(5_000_000L),
                    firstUncovered = null,
                    horizonEnd = oct.plusMonths(2),
                    months = listOf(
                        MonthForecast(oct, Money(8_000_000L), Money(1_000_000L), Money(12_000_000L)),
                        MonthForecast(oct.plusMonths(1), Money(8_000_000L), Money(1_000_000L), Money(19_000_000L)),
                    ),
                    advice = emptyList(),
                ),
            ),
            onBack = {},
            onAddPlan = {},
            onOpenPlan = {},
            onAddExpensePlan = {},
            onOpenExpensePlan = {},
            onOpenMonth = {},
        )
    }
}
