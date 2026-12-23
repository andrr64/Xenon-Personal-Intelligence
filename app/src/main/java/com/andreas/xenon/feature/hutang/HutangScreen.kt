package com.andreas.xenon.feature.hutang

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.xenon.core.ui.preview.XenonScreenPreview
import com.andreas.xenon.R
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.ui.components.input.ActionIcon
import com.andreas.xenon.core.ui.components.input.AddFab
import com.andreas.xenon.core.ui.components.layout.DetailScaffold
import com.andreas.xenon.core.ui.components.feedback.EmptyAction
import com.andreas.xenon.core.ui.components.feedback.EmptyHint
import com.andreas.xenon.core.ui.components.layout.LoadingBox
import com.andreas.xenon.core.ui.components.input.MonthPickerDialog
import com.andreas.xenon.core.ui.components.layout.SectionLabel
import com.andreas.xenon.core.ui.components.input.SegmentedChoice
import com.andreas.xenon.core.ui.text.resolve
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.theme.XenonTheme
import com.andreas.xenon.domain.usecase.debt.HutangItem
import com.andreas.xenon.domain.usecase.debt.HutangStatusFilter
import com.andreas.xenon.domain.usecase.debt.HutangViewMode
import java.time.YearMonth

/**
 * Daftar hutang dan cicilan yang dirancang agar daftar langsung terlihat tanpa perlu scroll panjang.
 * Statistik, grafik, dan filter lanjutan tersedia lewat sheet; tersedia mode Normal dan Bulanan.
 */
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

    HutangContent(
        ui = ui,
        snackbar = snackbar,
        onBack = onBack,
        onAdd = onAdd,
        onOpenDebt = onOpenDebt,
        onOpenPlan = onOpenPlan,
        onViewMode = vm::onViewMode,
        onStatus = vm::onStatus,
        onClearFilter = vm::clearFilter,
        onStepMonth = vm::stepMonth,
        onOpenFilterSheet = { showFilterSheet = true },
        onOpenStatsSheet = { showStatsSheet = true },
        onOpenMonthPicker = { showMonthPicker = true },
        onOpenCreditorDetail = { detailCreditor = it },
        onOpenPayMonth = vm::openPayMonth,
    )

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

@Composable
internal fun HutangContent(
    ui: HutangUi,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onOpenDebt: (Long) -> Unit,
    onOpenPlan: (Long) -> Unit,
    onViewMode: (HutangViewMode) -> Unit,
    onStatus: (HutangStatusFilter) -> Unit,
    onClearFilter: () -> Unit,
    onStepMonth: (Long) -> Unit,
    onOpenFilterSheet: () -> Unit,
    onOpenStatsSheet: () -> Unit,
    onOpenMonthPicker: () -> Unit,
    onOpenCreditorDetail: (String) -> Unit,
    onOpenPayMonth: () -> Unit,
) {
    DetailScaffold(
        title = stringResource(R.string.hutang_title),
        onBack = onBack,
        actions = {
            if (ui.loaded && ui.items.isNotEmpty()) {
                ActionIcon(
                    icon = Icons.Rounded.Insights,
                    contentDescription = stringResource(R.string.hutang_stats_button),
                    onClick = onOpenStatsSheet,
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
                        onOpenStats = onOpenStatsSheet,
                        onPayMonth = onOpenPayMonth,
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
                            onSelect = onViewMode,
                        )
                    }
                    item(key = "quickFilters") {
                        HutangQuickFilters(
                            filter = ui.filter,
                            onStatus = onStatus,
                            onOpenFilters = onOpenFilterSheet,
                            onClear = onClearFilter,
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
                                        action = EmptyAction(stringResource(R.string.hutang_filter_clear), onClearFilter),
                                    )
                                }
                            } else {
                                items(
                                    items = ui.visible,
                                    key = { item ->
                                        when (item) {
                                            is HutangItem.Single -> "single-${item.debt.id}"
                                            is HutangItem.Plan -> "plan-${item.plan.id}"
                                        }
                                    },
                                ) { item ->
                                    when (item) {
                                        is HutangItem.Single -> SingleRow(item, ui.today) { onOpenDebt(item.debt.id) }
                                        is HutangItem.Plan -> PlanRow(item, ui.today) { onOpenPlan(item.plan.id) }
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
                                    onPrev = { onStepMonth(-1L) },
                                    onNext = { onStepMonth(1L) },
                                    onPickMonth = onOpenMonthPicker,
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
                                            EmptyAction(stringResource(R.string.hutang_filter_clear), onClearFilter)
                                        } else {
                                            null
                                        },
                                    )
                                }
                            } else {
                                items(
                                    items = ui.monthlyCreditors,
                                    key = { "creditor-${it.creditor}" },
                                ) { summary ->
                                    CreditorMonthRow(summary) { onOpenCreditorDetail(summary.creditor) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@XenonScreenPreview
@Composable
private fun HutangContentPreview() {
    XenonTheme {
        HutangContent(
            ui = HutangUi(loaded = true, outstanding = Money(2_500_000L)),
            snackbar = remember { SnackbarHostState() },
            onBack = {},
            onAdd = {},
            onOpenDebt = {},
            onOpenPlan = {},
            onViewMode = {},
            onStatus = {},
            onClearFilter = {},
            onStepMonth = {},
            onOpenFilterSheet = {},
            onOpenStatsSheet = {},
            onOpenMonthPicker = {},
            onOpenCreditorDetail = {},
            onOpenPayMonth = {},
        )
    }
}
