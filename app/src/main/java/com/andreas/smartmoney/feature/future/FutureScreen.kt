package com.andreas.smartmoney.feature.future

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.smartmoney.core.money.formatCompact
import com.andreas.smartmoney.core.ui.components.BadgeRow
import com.andreas.smartmoney.core.ui.components.StatusPill
import com.andreas.smartmoney.core.ui.text.asString
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.money.formatRupiah
import com.andreas.smartmoney.core.time.DateFormat
import com.andreas.smartmoney.core.ui.components.ActionIcon
import com.andreas.smartmoney.core.ui.components.AmountText
import com.andreas.smartmoney.core.ui.components.AppCard
import com.andreas.smartmoney.core.ui.components.BalanceChart
import com.andreas.smartmoney.core.ui.components.Chevron
import com.andreas.smartmoney.core.ui.components.DetailScaffold
import com.andreas.smartmoney.core.ui.components.EmptyAction
import com.andreas.smartmoney.core.ui.components.EmptyHint
import com.andreas.smartmoney.core.ui.components.InfoNote
import com.andreas.smartmoney.core.ui.components.KeyValueRow
import com.andreas.smartmoney.core.ui.components.ListCard
import com.andreas.smartmoney.core.ui.components.ListDivider
import com.andreas.smartmoney.core.ui.components.ListRow
import com.andreas.smartmoney.core.ui.components.LoadingBox
import com.andreas.smartmoney.core.ui.components.NoteKind
import com.andreas.smartmoney.core.ui.components.SectionCard
import com.andreas.smartmoney.core.ui.components.SectionLabel
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.ui.text.toUiText
import com.andreas.smartmoney.core.ui.theme.LocalMoneyColors
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.domain.model.AdviceSeverity
import com.andreas.smartmoney.domain.model.FutureResult
import com.andreas.smartmoney.domain.model.FutureStatus
import com.andreas.smartmoney.domain.model.IncomePlan
import com.andreas.smartmoney.domain.model.MonthForecast
import com.andreas.smartmoney.domain.model.TxType
import java.time.YearMonth

internal fun YearMonth.label(): String = "${DateFormat.monthName(monthValue - 1)} $year"

internal fun YearMonth.shortLabel(): String = DateFormat.monthShort(monthValue - 1)

/** Layar Future: ringkasan saldo, grafik, peringatan, rincian bulan, dan rencana pemasukan. */
@Composable
fun FutureScreen(
    vm: FutureViewModel,
    onBack: () -> Unit,
    onAddPlan: () -> Unit,
    onOpenPlan: (Long) -> Unit,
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
                            BalanceChart(
                                labels = result.months.map { it.month.shortLabel() },
                                values = result.months.map { it.balance },
                            )
                        },
                    )
                    if (result.advice.isNotEmpty()) {
                        Column {
                            SectionLabel(stringResource(R.string.future_advice_title), Modifier.padding(horizontal = Spacing.xs))
                            result.advice.forEach { advice ->
                                InfoNote(
                                    text = advice.msg.toUiText().asString(),
                                    kind = when (advice.severity) {
                                        AdviceSeverity.CRITICAL -> NoteKind.Error
                                        AdviceSeverity.WARNING -> NoteKind.Warning
                                        AdviceSeverity.INFO -> NoteKind.Info
                                    },
                                )
                            }
                        }
                    }
                    MonthList(result.months, result.currentMonth, onOpenMonth)
                }
                IncomeSection(ui.plans, onAddPlan, onOpenPlan)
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

@Composable
private fun SummaryCard(result: FutureResult, netWorth: Money) {
    val end = result.endBalance ?: return
    val lowest = result.lowestBalance ?: end
    AppCard {
        KeyValueRow(stringResource(R.string.future_summary_now), netWorth.formatRupiah())
        KeyValueRow(stringResource(R.string.future_summary_end_normal, end.month.label()), end.balance.formatRupiah())
        KeyValueRow(stringResource(R.string.future_summary_end_high, end.month.label()), end.balanceHigh.formatRupiah())
        KeyValueRow(stringResource(R.string.future_summary_lowest, lowest.month.label()), lowest.balance.formatRupiah())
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

@Composable
private fun MonthList(months: List<MonthForecast>, currentMonth: YearMonth, onOpenMonth: (YearMonth) -> Unit) {
    val money = LocalMoneyColors.current
    Column {
        SectionLabel(stringResource(R.string.future_month_title), Modifier.padding(horizontal = Spacing.xs))
        ListCard {
            months.forEachIndexed { index, item ->
                if (index > 0) ListDivider()
                ListRow(
                    title = item.month.label(),
                    subtitleContent = {
                        BadgeRow {
                            if (item.month == currentMonth) {
                                StatusPill(stringResource(R.string.future_badge_this_month))
                            }
                            StatusPill(stringResource(R.string.future_badge_in, item.income.formatCompact()), tone = Tone.Mint)
                            StatusPill(stringResource(R.string.future_badge_out, item.baseline.formatCompact()), tone = Tone.Rose)
                            if (item.fixedOut.minor > 0L) {
                                StatusPill(stringResource(R.string.future_badge_fixed, item.fixedOut.formatCompact()))
                            }
                            if (item.debt.minor > 0L) {
                                StatusPill(stringResource(R.string.future_badge_debt, item.debt.formatCompact()), tone = Tone.Peach)
                            }
                        }
                    },
                    trailing = {
                        AmountText(item.balance, color = if (item.balance.minor < 0L) money.expense else Color.Unspecified)
                        Chevron()
                    },
                    onClick = { onOpenMonth(item.month) },
                )
            }
        }
    }
}

@Composable
private fun IncomeSection(plans: List<IncomePlan>, onAddPlan: () -> Unit, onOpenPlan: (Long) -> Unit) {
    Column {
        SectionLabel(
            stringResource(R.string.future_income_title),
            Modifier.padding(horizontal = Spacing.xs),
            trailing = {
                ActionIcon(
                    icon = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.future_income_add),
                    onClick = onAddPlan,
                    tonal = true,
                )
            },
        )
        if (plans.isEmpty()) {
            EmptyHint(
                title = stringResource(R.string.future_income_empty_title),
                message = stringResource(R.string.future_income_empty_message),
                icon = Icons.Rounded.Savings,
                action = EmptyAction(stringResource(R.string.future_income_add), onAddPlan, Icons.Rounded.Add),
            )
        } else {
            ListCard {
                plans.forEachIndexed { index, plan ->
                    if (index > 0) ListDivider()
                    ListRow(
                        title = plan.label,
                        subtitleContent = {
                            BadgeRow {
                                StatusPill(plan.startMonth.label())
                                StatusPill(stringResource(R.string.future_badge_until, plan.endMonth.label()))
                            }
                        },
                        trailing = {
                            AmountText(plan.amount, type = TxType.INCOME)
                            Chevron()
                        },
                        onClick = { onOpenPlan(plan.id) },
                    )
                }
            }
        }
    }
}
