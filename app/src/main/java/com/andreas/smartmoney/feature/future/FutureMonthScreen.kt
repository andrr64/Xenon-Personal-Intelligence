package com.andreas.smartmoney.feature.future

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.smartmoney.core.ui.components.BadgeRow
import com.andreas.smartmoney.core.ui.components.StatusPill
import com.andreas.smartmoney.core.ui.components.Tone
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.money.formatRupiah
import com.andreas.smartmoney.core.ui.components.ActionIcon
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
import com.andreas.smartmoney.domain.model.ForecastItemKind
import com.andreas.smartmoney.domain.model.MonthForecast
import com.andreas.smartmoney.domain.usecase.DebtRules
import com.andreas.smartmoney.domain.usecase.MonthReductionRules
import com.andreas.smartmoney.feature.hutang.shortLabel
import com.andreas.smartmoney.feature.hutang.tone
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
    // Item yang sedang dibuka pengurangannya. Null berarti dialog tertutup.
    var reducing by remember { mutableStateOf<ReductionTarget?>(null) }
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
                    // Saklar menyatakan aktif; nilai nonaktif yang disimpan adalah kebalikannya.
                    onDebtActive = { id, active -> vm.setDebtOff(id, month, off = !active) },
                    onPlanActive = { id, active -> vm.setPlanOff(id, month, off = !active) },
                    onReduce = { reducing = it },
                )
            }
        }
    }

    reducing?.let { target ->
        MonthReductionDialog(
            target = target,
            onSave = {
                vm.setReduction(target.kind, target.itemId, month, it)
                reducing = null
            },
            onDismiss = { reducing = null },
        )
    }
}

@Composable
private fun MonthContent(
    forecast: MonthForecast,
    today: LocalDate,
    isCurrent: Boolean,
    lastMonthSpend: Money,
    onOpenDebt: (Long) -> Unit,
    onDebtActive: (Long, Boolean) -> Unit,
    onPlanActive: (Long, Boolean) -> Unit,
    onReduce: (ReductionTarget) -> Unit,
) {
    val total = forecast.spending + forecast.debt
    // Yang aktif dulu, lalu yang dinonaktifkan untuk bulan ini (saklarnya mati).
    val planRows = forecast.plannedItems.map { it to true } + forecast.offPlannedItems.map { it to false }
    val debtRows = forecast.debts.map { it to true } + forecast.offDebts.map { it to false }
    fun reductionOf(kind: ForecastItemKind, itemId: Long): Money? =
        forecast.reductions[MonthReductionRules.key(kind, itemId, forecast.month)]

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

    if (forecast.incomePlans.isNotEmpty()) {
        SectionLabel(stringResource(R.string.future_month_income_title), Modifier.padding(horizontal = Spacing.xs))
        ListCard {
            forecast.incomePlans.forEachIndexed { index, item ->
                if (index > 0) ListDivider()
                // Pemasukan berulang tidak punya pengurangan. Idnya bisa sama dengan rencana, jadi tidak dicari.
                val reduction = if (item.recurring) null else reductionOf(ForecastItemKind.INCOME_PLAN, item.id)
                ListRow(
                    title = item.label,
                    subtitleContent = {
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            ReductionBadges(off = false, reduction = reduction, recurring = item.recurring)
                            if (!item.recurring) {
                                ReduceAction {
                                    onReduce(ReductionTarget(ForecastItemKind.INCOME_PLAN, item.id, item.label, item.amount, reduction))
                                }
                            }
                        }
                    },
                    leading = {
                        IconBadge(if (item.recurring) Icons.Rounded.Repeat else Icons.Rounded.Receipt, Tone.Neutral)
                    },
                    trailing = { AmountText(MonthReductionRules.effective(item.amount, reduction)) },
                )
            }
        }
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
    if (planRows.isNotEmpty()) {
        SectionLabel(stringResource(R.string.future_month_planned_title), Modifier.padding(horizontal = Spacing.xs))
        ListCard {
            planRows.forEachIndexed { index, (item, active) ->
                if (index > 0) ListDivider()
                val reduction = reductionOf(ForecastItemKind.EXPENSE_PLAN, item.id)
                ListRow(
                    title = item.label,
                    subtitleContent = {
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            ReductionBadges(off = !active, reduction = reduction)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                Switch(checked = active, onCheckedChange = { onPlanActive(item.id, it) })
                                if (active) {
                                    ReduceAction {
                                        onReduce(ReductionTarget(ForecastItemKind.EXPENSE_PLAN, item.id, item.label, item.amount, reduction))
                                    }
                                }
                            }
                        }
                    },
                    leading = { IconBadge(Icons.Rounded.Receipt, Tone.Neutral) },
                    trailing = { AmountText(MonthReductionRules.effective(item.amount, reduction)) },
                )
            }
        }
    }
    SectionLabel(stringResource(R.string.future_month_debts_title), Modifier.padding(horizontal = Spacing.xs))
    if (debtRows.isEmpty()) {
        EmptyHint(
            title = stringResource(R.string.future_month_debts_empty_title),
            message = stringResource(R.string.future_month_debts_empty_message),
            icon = Icons.Rounded.Receipt,
        )
    } else {
        ListCard {
            debtRows.forEachIndexed { index, (debt, active) ->
                if (index > 0) ListDivider()
                val reduction = reductionOf(ForecastItemKind.DEBT, debt.id)
                DebtRow(
                    debt = debt,
                    active = active,
                    reduction = reduction,
                    onOpenDebt = onOpenDebt,
                    onActiveChange = { onDebtActive(debt.id, it) },
                    onReduce = {
                        onReduce(ReductionTarget(ForecastItemKind.DEBT, debt.id, debt.title, debt.remaining, reduction))
                    },
                )
            }
        }
        if (forecast.debts.any { DebtRules.isOverdue(it, today) }) {
            InfoNote(stringResource(R.string.future_month_overdue_note))
        }
    }
    if (debtRows.isNotEmpty() || planRows.isNotEmpty()) {
        InfoNote(stringResource(R.string.future_month_toggle_note))
    }
    InfoNote(stringResource(R.string.future_month_detail_note))
}

@Composable
private fun DebtRow(
    debt: Debt,
    active: Boolean,
    reduction: Money?,
    onOpenDebt: (Long) -> Unit,
    onActiveChange: (Boolean) -> Unit,
    onReduce: () -> Unit,
) {
    ListRow(
        title = debt.title,
        subtitleContent = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                BadgeRow {
                    StatusPill(debt.creditor, tone = Tone.Neutral)
                    StatusPill(stringResource(R.string.hutang_badge_due, debt.dueDate.shortLabel()))
                    if (!active) OffBadge()
                    if (reduction != null) ReducedBadge(reduction)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Switch(checked = active, onCheckedChange = onActiveChange)
                    if (active) ReduceAction(onReduce)
                }
            }
        },
        leading = { IconBadge(Icons.Rounded.Receipt, debt.urgency.tone()) },
        trailing = {
            // Yang diproyeksikan adalah sisa hutang, jadi nominal yang tampil juga sisanya setelah pengurangan.
            AmountText(MonthReductionRules.effective(debt.remaining, reduction))
            Chevron()
        },
        onClick = { onOpenDebt(debt.id) },
    )
}

/** Lencana keadaan item: nonaktif, berulang, atau dikurangi. Tidak tampil bila tidak ada yang perlu ditandai. */
@Composable
private fun ReductionBadges(off: Boolean, reduction: Money?, recurring: Boolean = false) {
    if (!off && reduction == null && !recurring) return
    BadgeRow {
        if (off) OffBadge()
        if (recurring) StatusPill(stringResource(R.string.future_month_recurring_badge))
        if (reduction != null) ReducedBadge(reduction)
    }
}

/** Tanda bahwa item ini dinonaktifkan hanya untuk bulan yang sedang dibuka. */
@Composable
private fun OffBadge() = StatusPill(stringResource(R.string.future_month_off_badge), tone = Tone.Peach)

/** Tanda bahwa nominal item dikurangi sebesar [reduction] hanya untuk bulan yang sedang dibuka. */
@Composable
private fun ReducedBadge(reduction: Money) =
    StatusPill(stringResource(R.string.future_month_reduced_badge, reduction.formatRupiah()))

/** Tombol kecil untuk membuka dialog pengurangan nominal pada baris. */
@Composable
private fun ReduceAction(onClick: () -> Unit) {
    ActionIcon(
        icon = Icons.Rounded.Remove,
        contentDescription = stringResource(R.string.future_month_reduce_action),
        onClick = onClick,
    )
}

/** Persentase bulat ke bawah. Nol bila pembagi tidak positif (tidak mungkin saat proyeksi siap). */
private fun percentOf(part: Money, whole: Money): Long =
    if (whole.minor <= 0L) 0L else part.minor * 100L / whole.minor
