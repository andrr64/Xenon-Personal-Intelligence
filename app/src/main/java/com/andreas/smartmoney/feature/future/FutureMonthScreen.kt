package com.andreas.smartmoney.feature.future

import com.andreas.smartmoney.core.time.shortLabel
import com.andreas.smartmoney.core.time.label
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.smartmoney.core.ui.components.BadgeRow
import com.andreas.smartmoney.core.ui.components.StatusPill
import com.andreas.smartmoney.core.ui.components.Tone
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.money.formatRupiah
import com.andreas.smartmoney.core.ui.components.AmountText
import com.andreas.smartmoney.core.ui.components.AppCard
import com.andreas.smartmoney.core.ui.components.Chevron
import com.andreas.smartmoney.core.ui.components.DetailScaffold
import com.andreas.smartmoney.core.ui.components.EmptyHint
import com.andreas.smartmoney.core.ui.components.IconBadge
import com.andreas.smartmoney.core.ui.components.InfoNote
import com.andreas.smartmoney.core.ui.components.KeyValueRow
import com.andreas.smartmoney.core.ui.components.ListCard
import com.andreas.smartmoney.core.ui.components.ListDivider
import com.andreas.smartmoney.core.ui.components.ListRow
import com.andreas.smartmoney.core.ui.components.LoadingBox
import com.andreas.smartmoney.core.ui.components.SectionLabel
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.domain.model.Debt
import com.andreas.smartmoney.domain.model.MonthForecast
import com.andreas.smartmoney.domain.usecase.DebtRules
import com.andreas.smartmoney.feature.hutang.shortLabel
import com.andreas.smartmoney.core.ui.labels.tone
import java.time.LocalDate
import java.time.YearMonth

/** Rincian satu bulan proyeksi: pemasukan, pengeluaran, hutang yang jatuh tempo, dan saldo. */
@Composable
fun FutureMonthScreen(
    vm: FutureViewModel,
    month: YearMonth,
    onBack: () -> Unit,
    onOpenDebt: (Long) -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    DetailScaffold(title = month.label(), onBack = onBack) { padding ->
        Column(
            Modifier
                .fillMaxWidth()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.gutter, vertical = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            val forecast = ui.result?.months?.firstOrNull { it.month == month }
            when {
                !ui.loaded -> LoadingBox()
                forecast == null -> EmptyHint(
                    title = stringResource(R.string.future_month_out_title),
                    message = stringResource(R.string.future_month_out_message),
                )
                else -> MonthContent(
                    forecast = forecast,
                    today = ui.today,
                    isCurrent = ui.result?.currentMonth == month,
                    lastMonthSpend = ui.result?.lastMonthSpend ?: Money.ZERO,
                    onOpenDebt = onOpenDebt,
                )
            }
        }
    }
}

@Composable
private fun MonthContent(
    forecast: MonthForecast,
    today: LocalDate,
    isCurrent: Boolean,
    lastMonthSpend: Money,
    onOpenDebt: (Long) -> Unit,
) {
    val total = forecast.spending + forecast.debt
    if (isCurrent) InfoNote(stringResource(R.string.future_month_current_note))
    AppCard {
        KeyValueRow(stringResource(R.string.future_month_income), forecast.income.formatRupiah())
        KeyValueRow(stringResource(R.string.future_month_baseline), forecast.baseline.formatRupiah())
        KeyValueRow(stringResource(R.string.future_month_planned), forecast.planned.formatRupiah())
        KeyValueRow(stringResource(R.string.future_month_debt_total), forecast.debt.formatRupiah())
        KeyValueRow(stringResource(R.string.future_month_fixed), forecast.fixedOut.formatRupiah())
        KeyValueRow(stringResource(R.string.future_month_total_out), total.formatRupiah())
        if (isCurrent) {
            KeyValueRow(stringResource(R.string.future_month_last_spend), lastMonthSpend.formatRupiah())
        }
        KeyValueRow(stringResource(R.string.future_month_net), forecast.net.formatRupiah())
    }
    AppCard {
        KeyValueRow(stringResource(R.string.future_month_balance), forecast.balance.formatRupiah())
        KeyValueRow(stringResource(R.string.future_month_balance_high), forecast.balanceHigh.formatRupiah())
    }
    AppCard {
        KeyValueRow(
            stringResource(R.string.future_month_debt_ratio),
            stringResource(R.string.future_month_percent, percentOf(forecast.debt, forecast.income)),
        )
        KeyValueRow(
            stringResource(R.string.future_month_savings_ratio),
            stringResource(R.string.future_month_percent, percentOf(forecast.net, forecast.income)),
        )
    }

    if (forecast.baselineItems.isNotEmpty()) {
        SectionLabel(stringResource(R.string.future_baseline_title), Modifier.padding(horizontal = Spacing.xs))
        ListCard {
            forecast.baselineItems.forEachIndexed { index, item ->
                if (index > 0) ListDivider()
                ListRow(
                    title = item.name ?: stringResource(R.string.tx_uncategorized),
                    subtitleContent = {
                        BadgeRow {
                            if (isCurrent) {
                                StatusPill(stringResource(R.string.future_baseline_spent, item.spent.formatRupiah()))
                            }
                            if (!item.confident) {
                                StatusPill(stringResource(R.string.future_baseline_unsure), tone = Tone.Peach)
                            }
                        }
                    },
                    leading = { IconBadge(Icons.Rounded.Receipt, Tone.Neutral) },
                    trailing = { AmountText(item.amount) },
                )
            }
        }
    }
    if (forecast.fixedItems.isNotEmpty()) {
        SectionLabel(stringResource(R.string.future_month_fixed_title), Modifier.padding(horizontal = Spacing.xs))
        ListCard {
            forecast.fixedItems.forEachIndexed { index, item ->
                if (index > 0) ListDivider()
                ListRow(
                    title = item.title,
                    subtitleContent = {
                        BadgeRow { StatusPill(stringResource(R.string.recurring_badge_monthly)) }
                    },
                    leading = { IconBadge(Icons.Rounded.Repeat, Tone.Neutral) },
                    trailing = { AmountText(item.amount) },
                )
            }
        }
    }
    if (forecast.plannedItems.isNotEmpty()) {
        SectionLabel(stringResource(R.string.future_month_planned_title), Modifier.padding(horizontal = Spacing.xs))
        ListCard {
            forecast.plannedItems.forEachIndexed { index, item ->
                if (index > 0) ListDivider()
                ListRow(
                    title = item.label,
                    leading = { IconBadge(Icons.Rounded.Receipt, Tone.Neutral) },
                    trailing = { AmountText(item.amount) },
                )
            }
        }
    }
    SectionLabel(stringResource(R.string.future_month_debts_title), Modifier.padding(horizontal = Spacing.xs))
    if (forecast.debts.isEmpty()) {
        EmptyHint(
            title = stringResource(R.string.future_month_debts_empty_title),
            message = stringResource(R.string.future_month_debts_empty_message),
            icon = Icons.Rounded.Receipt,
        )
    } else {
        ListCard {
            forecast.debts.forEachIndexed { index, debt ->
                if (index > 0) ListDivider()
                DebtRow(debt, onOpenDebt)
            }
        }
        if (forecast.debts.any { DebtRules.isOverdue(it, today) }) {
            InfoNote(stringResource(R.string.future_month_overdue_note))
        }
    }
    InfoNote(stringResource(R.string.future_month_detail_note))
}

@Composable
private fun DebtRow(debt: Debt, onOpenDebt: (Long) -> Unit) {
    ListRow(
        title = debt.title,
        subtitleContent = {
            BadgeRow {
                StatusPill(debt.creditor, tone = Tone.Neutral)
                StatusPill(stringResource(R.string.hutang_badge_due, debt.dueDate.shortLabel()))
            }
        },
        leading = { IconBadge(Icons.Rounded.Receipt, debt.urgency.tone()) },
        trailing = {
            AmountText(debt.amount)
            Chevron()
        },
        onClick = { onOpenDebt(debt.id) },
    )
}

/** Persentase bulat ke bawah. Nol bila pembagi tidak positif (tidak mungkin saat proyeksi siap). */
private fun percentOf(part: Money, whole: Money): Long =
    if (whole.minor <= 0L) 0L else part.minor * 100L / whole.minor
