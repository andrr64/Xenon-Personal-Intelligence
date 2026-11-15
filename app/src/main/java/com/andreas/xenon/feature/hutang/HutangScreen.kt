package com.andreas.xenon.feature.hutang

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.xenon.R
import com.andreas.xenon.core.money.formatRupiah
import com.andreas.xenon.core.ui.components.ActionIcon
import com.andreas.xenon.core.ui.components.AddFab
import com.andreas.xenon.core.ui.components.AppCard
import com.andreas.xenon.core.ui.components.BadgeRow
import com.andreas.xenon.core.ui.components.DetailScaffold
import com.andreas.xenon.core.ui.components.EmptyAction
import com.andreas.xenon.core.ui.components.EmptyHint
import com.andreas.xenon.core.ui.components.ListCard
import com.andreas.xenon.core.ui.components.ListDivider
import com.andreas.xenon.core.ui.components.LoadingBox
import com.andreas.xenon.core.ui.components.MonthPickerDialog
import com.andreas.xenon.core.ui.components.PillChip
import com.andreas.xenon.core.ui.components.SectionLabel
import com.andreas.xenon.core.ui.components.SegmentedChoice
import com.andreas.xenon.core.ui.components.StatusPill
import com.andreas.xenon.core.ui.components.Tone
import com.andreas.xenon.core.ui.text.resolve
import com.andreas.xenon.core.ui.theme.ControlShape
import com.andreas.xenon.core.ui.theme.Spacing
import java.time.YearMonth

/**
 * Daftar hutang dan cicilan yang dirancang agar daftar langsung terlihat tanpa perlu scroll panjang.
 * Statistik, grafik, dan filter lanjutan tersedia lewat sheet; tersedia mode Normal dan Bulanan.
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

    var showFilterSheet by rememberSaveable { mutableStateOf(false) }
    var showStatsSheet by rememberSaveable { mutableStateOf(false) }
    var showMonthPicker by rememberSaveable { mutableStateOf(false) }
    var detailCreditor by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it.resolve(context)) } }

    DetailScaffold(
        title = stringResource(R.string.hutang_title),
        onBack = onBack,
        actions = {
            if (ui.loaded && ui.items.isNotEmpty()) {
                ActionIcon(
                    icon = Icons.Rounded.Insights,
                    contentDescription = stringResource(R.string.hutang_stats_button),
                    onClick = { showStatsSheet = true },
                )
            }
        },
        snackbar = snackbar,
        floatingActionButton = { AddFab(stringResource(R.string.hutang_add), onAdd) },
    ) { padding ->
        if (!ui.loaded) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = Spacing.gutter, vertical = Spacing.sm),
            ) {
                LoadingBox()
            }
        } else {
            val modeLabels = mapOf(
                HutangViewMode.NORMAL to stringResource(R.string.hutang_mode_normal),
                HutangViewMode.MONTHLY to stringResource(R.string.hutang_mode_monthly),
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(
                    start = Spacing.gutter,
                    end = Spacing.gutter,
                    top = Spacing.sm,
                    bottom = Spacing.fabClearance,
                ),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                item(key = "hero") {
                    HutangHeroCard(
                        ui = ui,
                        onOpenStats = { showStatsSheet = true },
                        onPayMonth = vm::openPayMonth,
                    )
                }

                if (ui.items.isEmpty()) {
                    item(key = "empty") {
                        EmptyHint(
                            title = stringResource(R.string.hutang_empty_title),
                            message = stringResource(R.string.hutang_empty_message),
                            icon = Icons.Rounded.Payments,
                            action = EmptyAction(stringResource(R.string.hutang_empty_action), onAdd, Icons.Rounded.Add),
                        )
                    }
                } else {
                    item(key = "mode") {
                        SegmentedChoice(
                            items = HutangViewMode.entries,
                            selected = ui.viewMode,
                            label = { modeLabels.getValue(it) },
                            onSelect = vm::onViewMode,
                        )
                    }

                    item(key = "quickFilters") {
                        HutangQuickFilters(
                            filter = ui.filter,
                            onStatus = vm::onStatus,
                            onOpenFilters = { showFilterSheet = true },
                            onClear = vm::clearFilter,
                        )
                    }

                    when (ui.viewMode) {
                        HutangViewMode.NORMAL -> {
                            item(key = "normalHeader") {
                                SectionLabel(
                                    stringResource(R.string.hutang_list_title),
                                    Modifier.padding(horizontal = Spacing.xs),
                                )
                            }
                            if (ui.visible.isEmpty()) {
                                item(key = "normalEmpty") {
                                    EmptyHint(
                                        title = stringResource(R.string.hutang_filter_empty_title),
                                        message = stringResource(R.string.hutang_filter_empty_message),
                                        icon = Icons.Rounded.Payments,
                                        action = EmptyAction(stringResource(R.string.hutang_filter_clear), vm::clearFilter),
                                    )
                                }
                            } else {
                                item(key = "normalList") {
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

                        HutangViewMode.MONTHLY -> {
                            item(key = "monthSummary") {
                                MonthSummaryBar(
                                    selectedMonth = ui.selectedMonth,
                                    total = ui.monthlyTotal,
                                    paid = ui.monthlyPaid,
                                    remaining = ui.monthlyRemaining,
                                    onPrev = { vm.stepMonth(-1L) },
                                    onNext = { vm.stepMonth(1L) },
                                    onPickMonth = { showMonthPicker = true },
                                )
                            }
                            item(key = "monthlyHeader") {
                                SectionLabel(
                                    stringResource(R.string.hutang_monthly_title),
                                    Modifier.padding(horizontal = Spacing.xs),
                                )
                            }
                            if (ui.monthlyCreditors.isEmpty()) {
                                item(key = "monthlyEmpty") {
                                    EmptyHint(
                                        title = stringResource(R.string.hutang_monthly_empty_title),
                                        message = stringResource(R.string.hutang_monthly_empty_message),
                                        icon = Icons.Rounded.CalendarMonth,
                                        action = if (ui.filter.isActive) {
                                            EmptyAction(stringResource(R.string.hutang_filter_clear), vm::clearFilter)
                                        } else {
                                            null
                                        },
                                    )
                                }
                            } else {
                                item(key = "monthlyList") {
                                    ListCard {
                                        ui.monthlyCreditors.forEachIndexed { index, summary ->
                                            if (index > 0) ListDivider()
                                            CreditorMonthRow(summary) { detailCreditor = summary.creditor }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        HutangFilterSheet(
            ui = ui,
            onStatus = vm::onStatus,
            onKind = vm::onKind,
            onCreditor = vm::onCreditor,
            onUrgency = vm::onUrgency,
            onClear = vm::clearFilter,
            onDismiss = { showFilterSheet = false },
        )
    }

    if (showStatsSheet) {
        HutangStatsSheet(ui = ui, onDismiss = { showStatsSheet = false })
    }

    if (showMonthPicker) {
        val currentMonth = YearMonth.from(ui.today)
        MonthPickerDialog(
            title = stringResource(R.string.hutang_monthly_pick),
            selected = ui.selectedMonth,
            first = currentMonth.minusYears(3),
            last = currentMonth.plusYears(10),
            onSelect = {
                vm.onMonth(it)
                showMonthPicker = false
            },
            onDismiss = { showMonthPicker = false },
        )
    }

    detailCreditor?.let { creditorName ->
        val summary = ui.monthlyCreditors.firstOrNull { it.creditor.equals(creditorName, ignoreCase = true) }
        if (summary != null) {
            CreditorMonthDetailSheet(
                summary = summary,
                selectedMonth = ui.selectedMonth,
                today = ui.today,
                onDismiss = { detailCreditor = null },
                onOpenDebt = { debtId ->
                    detailCreditor = null
                    onOpenDebt(debtId)
                },
            )
        } else {
            detailCreditor = null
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HutangHeroCard(
    ui: HutangUi,
    onOpenStats: () -> Unit,
    onPayMonth: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    AppCard(spacing = Spacing.md) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
            ) {
                Text(
                    text = stringResource(R.string.hutang_summary_outstanding),
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurfaceVariant,
                )
                Text(
                    text = ui.outstanding.formatRupiah(),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (ui.items.isNotEmpty()) {
                Surface(
                    modifier = Modifier
                        .clip(ControlShape)
                        .clickable(onClick = onOpenStats),
                    shape = ControlShape,
                    color = scheme.secondaryContainer,
                    contentColor = scheme.onSecondaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Insights,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.hutang_stats_button),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
        BadgeRow {
            ui.stats?.let { stats ->
                StatusPill(
                    text = "${stringResource(R.string.hutang_stats_due_month)}: ${stats.dueThisMonth.formatRupiah()}",
                    tone = Tone.Sky,
                )
            }
            if (ui.overdueCount > 0) {
                StatusPill(
                    text = stringResource(R.string.hutang_summary_overdue_value, ui.overdueCount),
                    tone = Tone.Rose,
                )
            }
            ui.nextDue?.let { next ->
                StatusPill(
                    text = stringResource(R.string.hutang_badge_due, next.shortLabel()),
                    tone = Tone.Neutral,
                )
            }
        }
        if (ui.monthlyPayable.isNotEmpty()) {
            PayMonthButton(count = ui.monthlyPayable.size, creditor = ui.filter.creditor, onClick = onPayMonth)
        }
    }
}

@Composable
private fun HutangQuickFilters(
    filter: HutangFilter,
    onStatus: (HutangStatusFilter) -> Unit,
    onOpenFilters: () -> Unit,
    onClear: () -> Unit,
) {
    val activeCount = filter.activeCount()
    val filterLabel = if (activeCount > 0) {
        stringResource(R.string.hutang_filter_button_active, activeCount)
    } else {
        stringResource(R.string.hutang_filter_button)
    }
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        item(key = "openSheet") {
            PillChip(
                label = filterLabel,
                selected = filter.isActive,
                onClick = onOpenFilters,
                leading = {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
            )
        }
        items(HutangStatusFilter.entries, key = { it.name }) { status ->
            PillChip(
                label = status.label(),
                selected = filter.status == status,
                onClick = { onStatus(status) },
            )
        }
        if (filter.isActive) {
            item(key = "reset") {
                PillChip(
                    label = stringResource(R.string.hutang_filter_clear),
                    selected = false,
                    onClick = onClear,
                    leading = {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                )
            }
        }
    }
}
