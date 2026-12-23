package com.andreas.xenon.feature.future

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.xenon.R
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.money.formatRupiah
import com.andreas.xenon.core.money.percentOf
import com.andreas.xenon.core.time.DateFormat
import com.andreas.xenon.core.ui.components.input.ActionIcon
import com.andreas.xenon.core.ui.components.finance.AmountText
import com.andreas.xenon.core.ui.components.layout.AppCard
import com.andreas.xenon.core.ui.components.layout.BadgeRow
import com.andreas.xenon.core.ui.components.finance.BalanceHero
import com.andreas.xenon.core.ui.components.layout.DetailScaffold
import com.andreas.xenon.core.ui.components.feedback.EmptyHint
import com.andreas.xenon.core.ui.components.feedback.IconBadge
import com.andreas.xenon.core.ui.components.feedback.InfoNote
import com.andreas.xenon.core.ui.components.feedback.NoteKind
import com.andreas.xenon.core.ui.components.layout.KeyValueRow
import com.andreas.xenon.core.ui.components.layout.ListDivider
import com.andreas.xenon.core.ui.components.layout.ListRow
import com.andreas.xenon.core.ui.components.layout.LoadingBox
import com.andreas.xenon.core.ui.components.layout.SectionLabel
import com.andreas.xenon.core.ui.components.layout.StatusPill
import com.andreas.xenon.core.ui.components.feedback.Tone
import com.andreas.xenon.core.ui.labels.tone
import com.andreas.xenon.core.ui.preview.XenonScreenPreview
import com.andreas.xenon.core.ui.theme.LocalMoneyColors
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.theme.XenonTheme
import com.andreas.xenon.domain.model.Debt
import com.andreas.xenon.domain.model.DebtUrgency
import com.andreas.xenon.domain.model.ForecastItemKind
import com.andreas.xenon.domain.model.FutureResult
import com.andreas.xenon.domain.model.FutureStatus
import com.andreas.xenon.domain.model.MonthForecast
import com.andreas.xenon.domain.usecase.debt.DebtRules
import com.andreas.xenon.domain.usecase.future.FutureUi
import com.andreas.xenon.domain.usecase.future.MonthReductionRules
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
    FutureMonthContent(
        ui = ui,
        month = month,
        onBack = onBack,
        onOpenDebt = onOpenDebt,
        onSetDebtOff = { id, off -> vm.setDebtOff(id, month, off) },
        onSetPlanOff = { id, off -> vm.setPlanOff(id, month, off) },
        onSetReduction = { kind, itemId, amount -> vm.setReduction(kind, itemId, month, amount) },
    )
}

@Composable
internal fun FutureMonthContent(
    ui: FutureUi,
    month: YearMonth,
    onBack: () -> Unit,
    onOpenDebt: (Long) -> Unit,
    onSetDebtOff: (Long, Boolean) -> Unit,
    onSetPlanOff: (Long, Boolean) -> Unit,
    onSetReduction: (ForecastItemKind, Long, Money) -> Unit,
) {
    // Item yang sedang dibuka pengurangannya. Null berarti dialog tertutup.
    var reducing by remember { mutableStateOf<ReductionTarget?>(null) }
    DetailScaffold(title = DateFormat.monthYear(month), onBack = onBack) { padding ->
        val forecast = ui.result?.months?.firstOrNull { it.month == month }
        when {
            !ui.loaded -> LoadingBox(Modifier.padding(padding))
            forecast == null -> Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = Spacing.gutter, vertical = Spacing.sm),
            ) {
                EmptyHint(
                    title = stringResource(R.string.future_month_out_title),
                    message = stringResource(R.string.future_month_out_message),
                )
            }
            else -> LazyColumn(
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
                monthContent(
                    forecast = forecast,
                    today = ui.today,
                    isCurrent = ui.result?.currentMonth == month,
                    onOpenDebt = onOpenDebt,
                    onDebtActive = { id, active -> onSetDebtOff(id, !active) },
                    onPlanActive = { id, active -> onSetPlanOff(id, !active) },
                    onReduce = { reducing = it },
                )
            }
        }
    }

    reducing?.let { target ->
        MonthReductionDialog(
            target = target,
            onSave = {
                onSetReduction(target.kind, target.itemId, it)
                reducing = null
            },
            onDismiss = { reducing = null },
        )
    }
}

private fun LazyListScope.monthContent(
    forecast: MonthForecast,
    today: LocalDate,
    isCurrent: Boolean,
    onOpenDebt: (Long) -> Unit,
    onDebtActive: (Long, Boolean) -> Unit,
    onPlanActive: (Long, Boolean) -> Unit,
    onReduce: (ReductionTarget) -> Unit,
) {
    val total = forecast.spending + forecast.debt
    val planRows = forecast.plannedItems.map { it to true } + forecast.offPlannedItems.map { it to false }
    val debtRows = forecast.debts.map { it to true } + forecast.offDebts.map { it to false }
    fun reductionOf(kind: ForecastItemKind, itemId: Long): Money? =
        forecast.reductions[MonthReductionRules.key(kind, itemId, forecast.month)]

    if (isCurrent) {
        item(key = "currentNote") { InfoNote(stringResource(R.string.future_month_current_note)) }
    }
    item(key = "overview") {
        val scheme = MaterialTheme.colorScheme
        val money = LocalMoneyColors.current
        val debtRatio = forecast.debt.percentOf(forecast.income)
        val savingsRatio = forecast.net.percentOf(forecast.income)
        BalanceHero(
            title = stringResource(R.string.future_month_balance),
            amount = forecast.balance,
            icon = Icons.AutoMirrored.Rounded.TrendingUp,
            footer = {
                KeyValueRow(
                    label = stringResource(R.string.future_month_income),
                    value = forecast.income.formatRupiah(),
                    valueColor = money.income,
                )
                if (forecast.fixedOut.minor > 0L) {
                    KeyValueRow(stringResource(R.string.future_month_fixed), forecast.fixedOut.formatRupiah())
                }
                if (forecast.planned.minor > 0L) {
                    KeyValueRow(stringResource(R.string.future_month_planned), forecast.planned.formatRupiah())
                }
                if (forecast.debt.minor > 0L) {
                    KeyValueRow(stringResource(R.string.future_month_debt_total), forecast.debt.formatRupiah())
                }
                KeyValueRow(
                    label = stringResource(R.string.future_month_total_out),
                    value = total.formatRupiah(),
                    valueColor = money.expense,
                )
                ListDivider(inset = false)
                KeyValueRow(
                    label = stringResource(R.string.future_month_net),
                    value = forecast.net.formatRupiah(),
                    valueColor = when {
                        forecast.net.minor < 0L -> money.expense
                        forecast.net.minor > 0L -> money.income
                        else -> scheme.onSurface
                    },
                )
                Spacer(Modifier.height(Spacing.sm))
                BadgeRow {
                    StatusPill(
                        text = "${stringResource(R.string.future_month_debt_ratio)} ${stringResource(R.string.future_month_percent, debtRatio)}",
                        tone = if (debtRatio > 30) Tone.Peach else Tone.Neutral,
                    )
                    StatusPill(
                        text = "${stringResource(R.string.future_month_savings_ratio)} ${stringResource(R.string.future_month_percent, savingsRatio)}",
                        tone = if (forecast.net.minor < 0L) Tone.Rose else Tone.Mint,
                    )
                }
            },
        )
    }

    if (forecast.incomePlans.isNotEmpty()) {
        item(key = "incomeHeader") {
            SectionLabel(stringResource(R.string.future_month_income_title), Modifier.padding(horizontal = Spacing.xs))
        }
        item(key = "incomeCard") {
            AppCard(
                contentPadding = PaddingValues(horizontal = Spacing.sm, vertical = Spacing.xs),
                spacing = 0.dp,
            ) {
                forecast.incomePlans.forEachIndexed { index, item ->
                    if (index > 0) ListDivider(inset = true)
                    val reduction = if (item.recurring) null else reductionOf(ForecastItemKind.INCOME_PLAN, item.id)
                    val openReduce: (() -> Unit)? = if (!item.recurring) {
                        {
                            onReduce(ReductionTarget(ForecastItemKind.INCOME_PLAN, item.id, item.label, item.amount, reduction))
                        }
                    } else {
                        null
                    }
                    ListRow(
                        title = item.label,
                        subtitleContent = if (item.recurring || reduction != null) {
                            { ReductionBadges(off = false, reduction = reduction, recurring = item.recurring) }
                        } else {
                            null
                        },
                        leading = {
                            IconBadge(if (item.recurring) Icons.Rounded.Repeat else Icons.Rounded.Receipt, Tone.Mint)
                        },
                        trailing = {
                            AmountText(
                                MonthReductionRules.effective(item.amount, reduction),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            if (openReduce != null) {
                                ReduceAction(openReduce)
                            }
                        },
                        onClick = openReduce,
                    )
                }
            }
        }
    }
    if (forecast.fixedItems.isNotEmpty()) {
        item(key = "fixedHeader") {
            SectionLabel(stringResource(R.string.future_month_fixed_title), Modifier.padding(horizontal = Spacing.xs))
        }
        item(key = "fixedCard") {
            AppCard(
                contentPadding = PaddingValues(horizontal = Spacing.sm, vertical = Spacing.xs),
                spacing = 0.dp,
            ) {
                forecast.fixedItems.forEachIndexed { index, item ->
                    if (index > 0) ListDivider(inset = true)
                    ListRow(
                        title = item.title,
                        subtitle = stringResource(R.string.recurring_badge_monthly),
                        leading = { IconBadge(Icons.Rounded.Repeat, Tone.Sky) },
                        trailing = { AmountText(item.amount, style = MaterialTheme.typography.titleMedium) },
                    )
                }
            }
        }
    }
    if (planRows.isNotEmpty()) {
        item(key = "planHeader") {
            SectionLabel(stringResource(R.string.future_month_planned_title), Modifier.padding(horizontal = Spacing.xs))
        }
        item(key = "planCard") {
            val scheme = MaterialTheme.colorScheme
            AppCard(
                contentPadding = PaddingValues(horizontal = Spacing.sm, vertical = Spacing.xs),
                spacing = 0.dp,
            ) {
                planRows.forEachIndexed { index, (item, active) ->
                    if (index > 0) ListDivider(inset = true)
                    val reduction = reductionOf(ForecastItemKind.EXPENSE_PLAN, item.id)
                    val effective = MonthReductionRules.effective(item.amount, reduction)
                    ListRow(
                        title = item.label,
                        subtitleContent = {
                            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                                AmountText(
                                    effective,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (active) scheme.onSurface else scheme.onSurfaceVariant,
                                )
                                ReductionBadges(off = !active, reduction = reduction)
                            }
                        },
                        leading = { IconBadge(Icons.Rounded.Receipt, if (active) Tone.Peach else Tone.Neutral) },
                        trailing = {
                            if (active) {
                                ReduceAction {
                                    onReduce(ReductionTarget(ForecastItemKind.EXPENSE_PLAN, item.id, item.label, item.amount, reduction))
                                }
                            }
                            Switch(checked = active, onCheckedChange = { onPlanActive(item.id, it) })
                        },
                    )
                }
            }
        }
    }
    item(key = "debtsHeader") {
        SectionLabel(stringResource(R.string.future_month_debts_title), Modifier.padding(horizontal = Spacing.xs))
    }
    if (debtRows.isEmpty()) {
        item(key = "debtsEmpty") {
            EmptyHint(
                title = stringResource(R.string.future_month_debts_empty_title),
                message = stringResource(R.string.future_month_debts_empty_message),
                icon = Icons.Rounded.Receipt,
            )
        }
    } else {
        item(key = "debtsCard") {
            AppCard(
                contentPadding = PaddingValues(horizontal = Spacing.sm, vertical = Spacing.xs),
                spacing = 0.dp,
            ) {
                debtRows.forEachIndexed { index, (debt, active) ->
                    if (index > 0) ListDivider(inset = true)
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
        }
        if (forecast.debts.any { DebtRules.isOverdue(it, today) }) {
            item(key = "overdueNote") { InfoNote(stringResource(R.string.future_month_overdue_note), kind = NoteKind.Warning) }
        }
    }
    item(key = "detailNote") { InfoNote(stringResource(R.string.future_month_detail_note)) }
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
    val scheme = MaterialTheme.colorScheme
    val effective = MonthReductionRules.effective(debt.remaining, reduction)
    ListRow(
        title = debt.title,
        subtitleContent = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                Text(
                    text = stringResource(R.string.hutang_single_subtitle, debt.creditor, DateFormat.day(debt.dueDate)),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                AmountText(
                    effective,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (active) scheme.onSurface else scheme.onSurfaceVariant,
                )
                ReductionBadges(off = !active, reduction = reduction)
            }
        },
        leading = { IconBadge(Icons.Rounded.Receipt, if (active) debt.urgency.tone() else Tone.Neutral) },
        trailing = {
            if (active) ReduceAction(onReduce)
            Switch(checked = active, onCheckedChange = onActiveChange)
        },
        onClick = { onOpenDebt(debt.id) },
    )
}

@Composable
private fun ReductionBadges(off: Boolean, reduction: Money?, recurring: Boolean = false) {
    if (!off && reduction == null && !recurring) return
    BadgeRow {
        if (off) OffBadge()
        if (recurring) StatusPill(stringResource(R.string.future_month_recurring_badge))
        if (reduction != null) ReducedBadge(reduction)
    }
}

@Composable
private fun OffBadge() = StatusPill(stringResource(R.string.future_month_off_badge), tone = Tone.Peach)

@Composable
private fun ReducedBadge(reduction: Money) =
    StatusPill(stringResource(R.string.future_month_reduced_badge, reduction.formatRupiah()))

@Composable
private fun ReduceAction(onClick: () -> Unit) {
    ActionIcon(
        icon = Icons.Rounded.Tune,
        contentDescription = stringResource(R.string.future_month_reduce_action),
        onClick = onClick,
    )
}

@XenonScreenPreview
@Composable
private fun FutureMonthContentPreview() {
    val dec = YearMonth.of(2026, 12)
    XenonTheme {
        FutureMonthContent(
            ui = FutureUi(
                loaded = true,
                today = LocalDate.of(2026, 12, 15),
                netWorth = Money(5_000_000L),
                result = FutureResult(
                    status = FutureStatus.READY,
                    currentMonth = dec,
                    startBalance = Money(5_000_000L),
                    firstUncovered = null,
                    horizonEnd = dec.plusMonths(2),
                    months = listOf(
                        MonthForecast(
                            month = dec,
                            income = Money(8_000_000L),
                            debt = Money(1_500_000L),
                            balance = Money(11_500_000L),
                            debts = listOf(
                                Debt(
                                    id = 1L,
                                    planId = null,
                                    installmentNo = null,
                                    title = "Cicilan Laptop",
                                    description = "",
                                    creditor = "Tokopedia",
                                    urgency = DebtUrgency.PRIMER,
                                    amount = Money(1_500_000L),
                                    dueDate = LocalDate.of(2026, 12, 25),
                                    paidAt = null,
                                ),
                            ),
                        ),
                    ),
                    advice = emptyList(),
                ),
            ),
            month = dec,
            onBack = {},
            onOpenDebt = {},
            onSetDebtOff = { _, _ -> },
            onSetPlanOff = { _, _ -> },
            onSetReduction = { _, _, _ -> },
        )
    }
}
