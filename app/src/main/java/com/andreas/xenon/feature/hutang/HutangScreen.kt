package com.andreas.xenon.feature.hutang

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DataObject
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.xenon.core.ui.preview.XenonScreenPreview
import com.andreas.xenon.R
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.ui.components.input.ActionIcon
import com.andreas.xenon.core.ui.components.input.AddFab
import com.andreas.xenon.core.ui.components.layout.AppCard
import com.andreas.xenon.core.ui.components.layout.DetailScaffold
import com.andreas.xenon.core.ui.components.feedback.EmptyAction
import com.andreas.xenon.core.ui.components.feedback.EmptyHint
import com.andreas.xenon.core.ui.components.layout.ListDivider
import com.andreas.xenon.core.ui.components.layout.LoadingBox
import com.andreas.xenon.core.ui.components.input.MonthPickerDialog
import com.andreas.xenon.core.ui.components.layout.SectionLabel
import com.andreas.xenon.core.ui.components.input.SegmentedChoice
import com.andreas.xenon.core.ui.text.resolve
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.theme.XenonTheme
import com.andreas.xenon.domain.model.Debt
import com.andreas.xenon.domain.model.DebtPlan
import com.andreas.xenon.domain.model.DebtUrgency
import com.andreas.xenon.domain.model.InstallmentCategory
import com.andreas.xenon.domain.usecase.debt.HutangItem
import com.andreas.xenon.domain.usecase.debt.HutangOverview
import com.andreas.xenon.domain.usecase.debt.HutangStatusFilter
import com.andreas.xenon.domain.usecase.debt.HutangViewMode
import java.time.LocalDate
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
    onImportJson: () -> Unit = {},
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
        onImportJson = onImportJson,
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
    onImportJson: () -> Unit = {},
) {
    DetailScaffold(
        title = stringResource(R.string.hutang_title),
        onBack = onBack,
        actions = {
            if (ui.loaded) {
                ActionIcon(
                    icon = Icons.Rounded.DataObject,
                    contentDescription = stringResource(R.string.hutang_import_json_action),
                    onClick = onImportJson,
                )
            }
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
                                item(key = "normalCard") {
                                    AppCard(
                                        contentPadding = PaddingValues(horizontal = Spacing.sm, vertical = Spacing.xs),
                                        spacing = 0.dp,
                                    ) {
                                        ui.visible.forEachIndexed { index, item ->
                                            if (index > 0) ListDivider(inset = true)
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
                                item(key = "monthlyCard") {
                                    AppCard(
                                        contentPadding = PaddingValues(horizontal = Spacing.sm, vertical = Spacing.xs),
                                        spacing = 0.dp,
                                    ) {
                                        ui.monthlyCreditors.forEachIndexed { index, summary ->
                                            if (index > 0) ListDivider(inset = true)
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
    }
}

@XenonScreenPreview
@Composable
private fun HutangContentPreview() {
    val today = LocalDate.of(2026, 12, 15)
    val singleDebt = Debt(
        id = 1L,
        planId = null,
        installmentNo = null,
        title = "Pinjaman teman",
        description = "",
        creditor = "Budi",
        urgency = DebtUrgency.PRIMER,
        amount = Money(750_000L),
        dueDate = LocalDate.of(2026, 12, 20),
        paidAt = null,
        paidAmount = Money(250_000L),
    )
    val overdueDebt = Debt(
        id = 2L,
        planId = null,
        installmentNo = null,
        title = "Tagihan internet",
        description = "",
        creditor = "IndiHome",
        urgency = DebtUrgency.PRIMER,
        amount = Money(400_000L),
        dueDate = LocalDate.of(2026, 12, 5),
        paidAt = null,
    )
    val plan = DebtPlan(
        id = 10L,
        title = "Cicilan laptop",
        description = "",
        creditor = "Tokopedia",
        category = InstallmentCategory.BNPL,
        urgency = DebtUrgency.SEKUNDER,
        principal = Money(6_000_000L),
        interestBps = 200,
        tenor = 6,
        firstDueDate = LocalDate.of(2026, 10, 25),
    )
    val planInstallments = listOf(
        Debt(11L, 10L, 1, "Cicilan laptop #1", "", "Tokopedia", DebtUrgency.SEKUNDER, Money(1_120_000L), LocalDate.of(2026, 10, 25), 1L),
        Debt(12L, 10L, 2, "Cicilan laptop #2", "", "Tokopedia", DebtUrgency.SEKUNDER, Money(1_120_000L), LocalDate.of(2026, 11, 25), 1L),
        Debt(13L, 10L, 3, "Cicilan laptop #3", "", "Tokopedia", DebtUrgency.SEKUNDER, Money(1_120_000L), LocalDate.of(2026, 12, 25), null),
        Debt(14L, 10L, 4, "Cicilan laptop #4", "", "Tokopedia", DebtUrgency.SEKUNDER, Money(1_120_000L), LocalDate.of(2027, 1, 25), null),
    )
    val sampleItems = listOf(
        HutangItem.Single(overdueDebt),
        HutangItem.Single(singleDebt),
        HutangItem.Plan(plan, planInstallments),
    )
    val allDebts = listOf(singleDebt, overdueDebt) + planInstallments
    XenonTheme {
        HutangContent(
            ui = HutangUi(
                loaded = true,
                today = today,
                items = sampleItems,
                visible = sampleItems,
                monthlyPayable = listOf(overdueDebt, singleDebt),
                outstanding = Money(3_140_000L),
                overdueCount = 1,
                nextDue = LocalDate.of(2026, 12, 20),
                stats = HutangOverview.stats(allDebts, listOf(plan), today),
                selectedMonth = YearMonth.from(today),
            ),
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
