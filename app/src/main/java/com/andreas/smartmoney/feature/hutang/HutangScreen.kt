package com.andreas.smartmoney.feature.hutang

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.icons.CategoryPalette
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.money.formatRupiah
import com.andreas.smartmoney.core.time.DateFormat
import com.andreas.smartmoney.core.ui.components.AddFab
import com.andreas.smartmoney.core.ui.components.AmountText
import com.andreas.smartmoney.core.ui.components.AppBottomSheet
import com.andreas.smartmoney.core.ui.components.AppButton
import com.andreas.smartmoney.core.ui.components.AppCard
import com.andreas.smartmoney.core.ui.components.BadgeRow
import com.andreas.smartmoney.core.ui.components.ButtonSize
import com.andreas.smartmoney.core.ui.components.ButtonVariant
import com.andreas.smartmoney.core.ui.components.Chevron
import com.andreas.smartmoney.core.ui.components.DetailScaffold
import com.andreas.smartmoney.core.ui.components.EmptyAction
import com.andreas.smartmoney.core.ui.components.EmptyHint
import com.andreas.smartmoney.core.ui.components.FormSection
import com.andreas.smartmoney.core.ui.components.IconBadge
import com.andreas.smartmoney.core.ui.components.InfoNote
import com.andreas.smartmoney.core.ui.components.KeyValueRow
import com.andreas.smartmoney.core.ui.components.ListCard
import com.andreas.smartmoney.core.ui.components.ListDivider
import com.andreas.smartmoney.core.ui.components.ListRow
import com.andreas.smartmoney.core.ui.components.LoadingBox
import com.andreas.smartmoney.core.ui.components.NoteKind
import com.andreas.smartmoney.core.ui.components.PillChip
import com.andreas.smartmoney.core.ui.components.SectionCard
import com.andreas.smartmoney.core.ui.components.SectionLabel
import com.andreas.smartmoney.core.ui.components.SegmentedChoice
import com.andreas.smartmoney.core.ui.components.StatusPill
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.components.toComposeColor
import com.andreas.smartmoney.core.ui.text.resolve
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.domain.model.Debt
import com.andreas.smartmoney.domain.model.DebtUrgency
import com.andreas.smartmoney.domain.model.Wallet
import com.andreas.smartmoney.domain.usecase.DebtRules
import java.time.LocalDate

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
                AppCard {
                    KeyValueRow(stringResource(R.string.hutang_summary_outstanding), ui.outstanding.formatRupiah())
                    KeyValueRow(
                        stringResource(R.string.hutang_summary_overdue),
                        if (ui.overdueCount > 0) stringResource(R.string.hutang_summary_overdue_value, ui.overdueCount) else stringResource(R.string.hutang_summary_none),
                    )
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
            onDismiss = vm::dismissPayMonth,
            onConfirm = vm::confirmPayMonth,
        )
    }
}

/** Tombol "lunasi bulan ini". Bila filter kreditur aktif, catatan di bawahnya menyebut kreditur itu. */
@Composable
private fun PayMonthButton(count: Int, creditor: String?, onClick: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        AppButton(
            text = if (count == 0) {
                stringResource(R.string.hutang_pay_month_none)
            } else {
                stringResource(R.string.hutang_pay_month_action, count)
            },
            onClick = onClick,
            enabled = count > 0,
            modifier = Modifier.fillMaxWidth(),
        )
        creditor?.let {
            Text(
                stringResource(R.string.hutang_pay_month_scope, it),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.xs),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterSection(
    ui: HutangUi,
    onStatus: (HutangStatusFilter) -> Unit,
    onKind: (HutangKindFilter) -> Unit,
    onCreditor: (String?) -> Unit,
    onUrgency: (DebtUrgency?) -> Unit,
    onClear: () -> Unit,
) {
    val all = stringResource(R.string.hutang_filter_all)
    val kindLabels = HutangKindFilter.entries.associateWith { it.label() }
    Column {
        SectionLabel(stringResource(R.string.hutang_filter_title), Modifier.padding(horizontal = Spacing.xs))
        AppCard {
            FormSection(stringResource(R.string.hutang_filter_status_label)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    HutangStatusFilter.entries.forEach { value ->
                        PillChip(label = value.label(), selected = ui.filter.status == value, onClick = { onStatus(value) })
                    }
                }
            }
            FormSection(stringResource(R.string.hutang_filter_kind_label)) {
                SegmentedChoice(
                    items = HutangKindFilter.entries,
                    selected = ui.filter.kind,
                    label = { kindLabels.getValue(it) },
                    onSelect = onKind,
                )
            }
            FormSection(stringResource(R.string.hutang_filter_creditor_label)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    PillChip(label = all, selected = ui.filter.creditor == null, onClick = { onCreditor(null) })
                    ui.creditors.forEach { name ->
                        PillChip(
                            label = name,
                            selected = name.equals(ui.filter.creditor, ignoreCase = true),
                            onClick = { onCreditor(name) },
                        )
                    }
                }
            }
            FormSection(stringResource(R.string.hutang_filter_urgency_label)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    PillChip(label = all, selected = ui.filter.urgency == null, onClick = { onUrgency(null) })
                    DebtUrgency.entries.forEach { urgency ->
                        PillChip(
                            label = urgency.label(),
                            selected = ui.filter.urgency == urgency,
                            onClick = { onUrgency(urgency) },
                        )
                    }
                }
            }
            if (ui.filter.isActive) {
                AppButton(
                    text = stringResource(R.string.hutang_filter_clear),
                    onClick = onClear,
                    variant = ButtonVariant.Outline,
                    size = ButtonSize.Medium,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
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

@Composable
private fun HutangStatusFilter.label(): String = stringResource(
    when (this) {
        HutangStatusFilter.SEMUA -> R.string.hutang_filter_all
        HutangStatusFilter.BELUM_LUNAS -> R.string.hutang_status_unpaid
        HutangStatusFilter.LEWAT_TEMPO -> R.string.hutang_status_overdue
        HutangStatusFilter.LUNAS -> R.string.hutang_status_paid
    },
)

@Composable
private fun HutangKindFilter.label(): String = stringResource(
    when (this) {
        HutangKindFilter.SEMUA -> R.string.hutang_filter_all
        HutangKindFilter.SEKALI -> R.string.hutang_filter_kind_single
        HutangKindFilter.CICILAN -> R.string.hutang_filter_kind_plan
    },
)

@Composable
private fun SingleRow(item: HutangItem.Single, today: LocalDate, onClick: () -> Unit) {
    val debt = item.debt
    val status = debtStatus(item.isPaid, DebtRules.isOverdue(debt, today))
    ListRow(
        title = debt.title,
        subtitleContent = {
            BadgeRow {
                StatusPill(debt.creditor, tone = Tone.Lavender)
                StatusPill(stringResource(R.string.hutang_badge_due, debt.dueDate.shortLabel()))
            }
        },
        leading = { IconBadge(Icons.Rounded.Receipt, if (item.isPaid) Tone.Mint else debt.urgency.tone()) },
        trailing = {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                AmountText(debt.amount)
                StatusPill(status.first, tone = status.second)
            }
            Chevron()
        },
        onClick = onClick,
    )
}

@Composable
private fun PlanRow(item: HutangItem.Plan, today: LocalDate, onClick: () -> Unit) {
    val overdue = item.installments.any { DebtRules.isOverdue(it, today) }
    val status = debtStatus(item.isPaid, overdue)
    ListRow(
        title = item.plan.title,
        subtitleContent = {
            BadgeRow {
                StatusPill(stringResource(R.string.hutang_badge_plan), tone = Tone.Lavender)
                StatusPill(stringResource(R.string.hutang_badge_remaining, item.installments.size - item.paidCount, item.installments.size))
                DebtRules.monthlyCost(item.installments)?.let { monthly ->
                    StatusPill(stringResource(R.string.hutang_badge_monthly, monthly.formatRupiah()))
                }
            }
        },
        leading = { IconBadge(Icons.Rounded.CreditCard, if (item.isPaid) Tone.Mint else item.urgency.tone()) },
        trailing = {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                AmountText(item.remaining)
                StatusPill(status.first, tone = status.second)
            }
            Chevron()
        },
        onClick = onClick,
    )
}

/** Teks dan nada status hutang. Lunas diutamakan, lalu lewat tempo, lalu belum lunas. */
@Composable
internal fun debtStatus(isPaid: Boolean, overdue: Boolean): Pair<String, Tone> = when {
    isPaid -> stringResource(R.string.hutang_status_paid) to Tone.Mint
    overdue -> stringResource(R.string.hutang_status_overdue) to Tone.Rose
    else -> stringResource(R.string.hutang_status_unpaid) to Tone.Neutral
}

/**
 * Sheet "lunasi bulan ini". Semua hutang yang jatuh tempo sampai bulan ini sudah tercentang. Sumber dana bisa dipilih
 * sekaligus untuk yang tercentang, lalu diubah per hutang (pembayaran campuran). Konfirmasi baru aktif bila setiap
 * hutang yang tercentang sudah punya sumber.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PayMonthSheet(
    sheet: PayMonthUi,
    candidates: List<Debt>,
    onToggle: (Long) -> Unit,
    onSourceAll: (Long) -> Unit,
    onSource: (Long, Long) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val checked = candidates.filter { it.id in sheet.checked }
    val missingSource = checked.any { sheet.sources[it.id] == null }
    val sharedSource = checked.map { sheet.sources[it.id] }.distinct().singleOrNull()

    AppBottomSheet(
        title = stringResource(R.string.hutang_pay_month_title),
        onDismissRequest = onDismiss,
        confirmLabel = if (checked.isEmpty()) {
            stringResource(R.string.hutang_pay_month_confirm_none)
        } else {
            stringResource(R.string.hutang_pay_month_confirm, checked.size)
        },
        onConfirm = onConfirm,
        confirmEnabled = checked.isNotEmpty() && !missingSource && !sheet.busy,
    ) {
        InfoNote(stringResource(R.string.hutang_pay_month_text))
        if (sheet.wallets.size > 1) {
            FormSection(stringResource(R.string.hutang_pay_month_source_all)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    sheet.wallets.forEach { wallet ->
                        PillChip(
                            label = wallet.name,
                            selected = sharedSource == wallet.id,
                            onClick = { onSourceAll(wallet.id) },
                        )
                    }
                }
            }
        }
        ListCard {
            candidates.forEachIndexed { index, debt ->
                if (index > 0) ListDivider()
                PayRow(
                    debt = debt,
                    checked = debt.id in sheet.checked,
                    source = sheet.sources[debt.id],
                    wallets = sheet.wallets,
                    onToggle = { onToggle(debt.id) },
                    onSource = { onSource(debt.id, it) },
                )
            }
        }
        if (checked.isNotEmpty()) {
            Text(
                stringResource(R.string.hutang_pay_month_summary, checked.size, DebtRules.outstanding(checked).formatRupiah()),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (missingSource) {
            InfoNote(stringResource(R.string.hutang_pay_month_source_missing), kind = NoteKind.Warning)
        }
    }
}

/**
 * Satu hutang di sheet. Baris bisa diketuk untuk mencentang. Pilihan dompet sumber muncul saat tercentang dan
 * dompet aktifnya lebih dari satu.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PayRow(
    debt: Debt,
    checked: Boolean,
    source: Long?,
    wallets: List<Wallet>,
    onToggle: () -> Unit,
    onSource: (Long) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.small)
                .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() }),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Checkbox(checked = checked, onCheckedChange = null)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                Text(debt.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                BadgeRow {
                    StatusPill(debt.creditor, tone = Tone.Lavender)
                    StatusPill(stringResource(R.string.hutang_badge_due, debt.dueDate.shortLabel()))
                    debt.installmentNo?.let { StatusPill(stringResource(R.string.hutang_pay_month_installment, it)) }
                }
            }
            AmountText(debt.amount)
        }
        if (checked && wallets.size > 1) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                wallets.forEach { wallet ->
                    PillChip(label = wallet.name, selected = source == wallet.id, onClick = { onSource(wallet.id) })
                }
            }
        }
    }
}
