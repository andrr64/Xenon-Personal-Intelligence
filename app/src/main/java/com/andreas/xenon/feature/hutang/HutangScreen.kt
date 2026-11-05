package com.andreas.xenon.feature.hutang

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.xenon.R
import com.andreas.xenon.core.icons.CategoryPalette
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.money.formatRupiah
import com.andreas.xenon.core.time.DateFormat
import com.andreas.xenon.core.ui.components.AddFab
import com.andreas.xenon.core.ui.components.AppCard
import com.andreas.xenon.core.ui.components.DetailScaffold
import com.andreas.xenon.core.ui.components.EmptyAction
import com.andreas.xenon.core.ui.components.EmptyHint
import com.andreas.xenon.core.ui.components.KeyValueRow
import com.andreas.xenon.core.ui.components.ListCard
import com.andreas.xenon.core.ui.components.ListDivider
import com.andreas.xenon.core.ui.components.LoadingBox
import com.andreas.xenon.core.ui.components.SectionCard
import com.andreas.xenon.core.ui.components.SectionLabel
import com.andreas.xenon.core.ui.components.Tone
import com.andreas.xenon.core.ui.components.toComposeColor
import com.andreas.xenon.core.ui.text.resolve
import com.andreas.xenon.core.ui.theme.Spacing

/**
 * Daftar semua hutang dan cicilan: ringkasan, statistik, filter, grafik, lalu daftar yang lolos filter. Dibuka dari
 * Beranda. Ringkasan dan statistik selalu untuk semua hutang; filter dan grafik mengikuti pilihan.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HutangScreen(
    vm: HutangViewModel,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onOpenDebt: (Long) -> Unit,
    onOpenPlan: (Long) -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val pay by vm.payMonth.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it.resolve(context)) } }

    DetailScaffold(
        title = stringResource(R.string.hutang_title),
        onBack = onBack,
        snackbar = snackbar,
        floatingActionButton = { AddFab(stringResource(R.string.hutang_add), onAdd) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxWidth()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.gutter, vertical = Spacing.sm)
                .padding(bottom = Spacing.fabClearance),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            if (!ui.loaded) {
                LoadingBox()
            } else {
                AppCard(spacing = Spacing.xs) {
                    KeyValueRow(stringResource(R.string.hutang_summary_outstanding), ui.outstanding.formatRupiah())
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    KeyValueRow(
                        stringResource(R.string.hutang_summary_overdue),
                        if (ui.overdueCount > 0) stringResource(R.string.hutang_summary_overdue_value, ui.overdueCount) else stringResource(R.string.hutang_summary_none),
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    KeyValueRow(
                        stringResource(R.string.hutang_summary_next),
                        ui.nextDue?.shortLabel() ?: stringResource(R.string.hutang_summary_none),
                    )
                }

                if (ui.items.isEmpty()) {
                    EmptyHint(
                        title = stringResource(R.string.hutang_empty_title),
                        message = stringResource(R.string.hutang_empty_message),
                        icon = Icons.Rounded.Payments,
                        action = EmptyAction(stringResource(R.string.hutang_empty_action), onAdd, Icons.Rounded.Add),
                    )
                } else {
                    PayMonthButton(count = ui.monthlyPayable.size, creditor = ui.filter.creditor, onClick = vm::openPayMonth)
                    ui.stats?.let { StatsSection(it) }
                    FilterSection(
                        ui = ui,
                        onStatus = vm::onStatus,
                        onKind = vm::onKind,
                        onCreditor = vm::onCreditor,
                        onUrgency = vm::onUrgency,
                        onClear = vm::clearFilter,
                    )
                    if (ui.visible.isEmpty()) {
                        EmptyHint(
                            title = stringResource(R.string.hutang_filter_empty_title),
                            message = stringResource(R.string.hutang_filter_empty_message),
                            icon = Icons.Rounded.Payments,
                            action = EmptyAction(stringResource(R.string.hutang_filter_clear), vm::clearFilter),
                        )
                    } else {
                        ChartSection(ui)
                        Column {
                            SectionLabel(stringResource(R.string.hutang_list_title), Modifier.padding(horizontal = Spacing.xs))
                            ListCard {
                                ui.visible.forEachIndexed { index, item ->
                                    if (index > 0) ListDivider()
                                    when (item) {
                                        is HutangItem.Single -> SingleRow(item, ui.today) { onOpenDebt(item.debt.id) }
                                        is HutangItem.Plan -> PlanRow(item, ui.today) { onOpenPlan(item.plan.id) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (pay.open) {
        PayMonthSheet(
            sheet = pay,
            candidates = ui.monthlyPayable,
            onToggle = vm::toggleChecked,
            onSourceAll = vm::setSourceForChecked,
            onSource = vm::setSource,
            onTotal = vm::setTotal,
            onDismiss = vm::dismissPayMonth,
            onConfirm = vm::confirmPayMonth,
        )
    }
}

/** Sisa per kreditur dan jatuh tempo per bulan. Keduanya mengikuti hasil filter. */
@Composable
private fun ChartSection(ui: HutangUi) {
    val palette = CategoryPalette.hexes.mapNotNull { it.toComposeColor() }
    val otherLabel = stringResource(R.string.hutang_chart_creditor_other)

    if (ui.creditorShares.isEmpty()) {
        EmptyHint(
            title = stringResource(R.string.hutang_chart_creditor_empty_title),
            message = stringResource(R.string.hutang_chart_creditor_empty_message),
            icon = Icons.Rounded.Payments,
        )
    } else {
        val total = Money.sum(ui.creditorShares.map { it.amount })
        SectionCard(title = stringResource(R.string.hutang_chart_creditor_title)) {
            CreditorBreakdown(
                shares = ui.creditorShares,
                colors = ui.creditorShares.indices.map { palette[it % palette.size] },
                total = total,
                otherLabel = otherLabel,
            )
        }
    }

    val hasDue = ui.monthlyDue.any { it.paid.minor > 0L || it.unpaid.minor > 0L }
    if (!hasDue) {
        EmptyHint(
            title = stringResource(R.string.hutang_chart_month_empty_title),
            message = stringResource(R.string.hutang_chart_month_empty_message),
            icon = Icons.Rounded.Payments,
        )
    } else {
        SectionCard(title = stringResource(R.string.hutang_chart_month_title)) {
            DueByMonthChart(
                months = ui.monthlyDue,
                labels = ui.monthlyDue.map { DateFormat.monthShort(it.month.monthValue - 1) },
                paidLabel = stringResource(R.string.hutang_chart_paid),
                unpaidLabel = stringResource(R.string.hutang_chart_unpaid),
                description = stringResource(R.string.hutang_chart_month_desc),
            )
        }
    }
}

