package com.andreas.smartmoney.feature.hutang

import com.andreas.smartmoney.core.time.shortLabel
import com.andreas.smartmoney.core.time.label
import com.andreas.smartmoney.core.ui.labels.tone
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.smartmoney.core.ui.components.BadgeRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.money.formatRupiah
import com.andreas.smartmoney.core.time.DateFormat
import com.andreas.smartmoney.core.ui.components.ActionIcon
import com.andreas.smartmoney.core.ui.components.AmountText
import com.andreas.smartmoney.core.ui.components.AppButton
import com.andreas.smartmoney.core.ui.components.BottomActionBar
import com.andreas.smartmoney.core.ui.components.ButtonVariant
import com.andreas.smartmoney.core.ui.components.Chevron
import com.andreas.smartmoney.core.ui.components.ConfirmDialog
import com.andreas.smartmoney.core.ui.components.DetailScaffold
import com.andreas.smartmoney.core.ui.components.DialogText
import com.andreas.smartmoney.core.ui.components.IconBadge
import com.andreas.smartmoney.core.ui.components.InfoNote
import com.andreas.smartmoney.core.ui.components.KeyValueRow
import com.andreas.smartmoney.core.ui.components.ListCard
import com.andreas.smartmoney.core.ui.components.ListDivider
import com.andreas.smartmoney.core.ui.components.ListRow
import com.andreas.smartmoney.core.ui.components.LoadingBox
import com.andreas.smartmoney.core.ui.components.MoneyField
import com.andreas.smartmoney.core.ui.components.SectionCard
import com.andreas.smartmoney.core.ui.components.SectionLabel
import com.andreas.smartmoney.core.ui.components.SoftDialog
import com.andreas.smartmoney.core.ui.components.StatusPill
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.components.WalletAvatar
import com.andreas.smartmoney.core.ui.text.resolve
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.domain.model.Debt
import com.andreas.smartmoney.domain.model.DebtPlan
import com.andreas.smartmoney.domain.usecase.DebtRules
import java.time.LocalDate

/**
 * Detail satu hutang atau satu cicilan, atau ringkasan kredit cicilan beserta daftar cicilannya.
 * [onEdit] membuka form ubah untuk hutang ini, atau untuk cicilan pertama bila yang dibuka adalah ringkasan kredit.
 */
@Composable
fun DebtDetailScreen(
    vm: DebtDetailViewModel,
    onBack: () -> Unit,
    onOpenInstallment: (Long) -> Unit,
    onEdit: (Long) -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmUnpay by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it.resolve(context)) } }
    LaunchedEffect(ui.deleted) { if (ui.deleted) onBack() }

    val debt = ui.debt
    val plan = ui.plan
    val summaryOnly = debt == null && plan != null
    val deletable = if (summaryOnly) true else debt != null && debt.planId == null && !debt.isPaid && debt.paidAmount == Money.ZERO
    // Ubah selalu bisa dibuka; form sendiri yang mengunci isian yang tidak boleh diubah.
    val editTarget = debt?.id ?: ui.installments.firstOrNull()?.id
    val title = when {
        debt != null -> debt.title
        plan != null -> plan.title
        else -> stringResource(R.string.hutang_detail_title)
    }

    DetailScaffold(
        title = title,
        onBack = onBack,
        snackbar = snackbar,
        actions = {
            if (editTarget != null) {
                ActionIcon(
                    icon = Icons.Rounded.Edit,
                    contentDescription = stringResource(R.string.hutang_edit_description),
                    onClick = { onEdit(editTarget) },
                )
            }
            if (deletable) {
                ActionIcon(
                    icon = Icons.Rounded.Delete,
                    contentDescription = stringResource(R.string.hutang_delete_description),
                    onClick = { confirmDelete = true },
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        },
        bottomBar = {
            if (debt != null) {
                BottomActionBar {
                    if (!debt.isPaid) {
                        AppButton(
                            text = stringResource(R.string.hutang_pay_action),
                            onClick = { vm.requestPay() },
                            loading = ui.busy,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        AppButton(
                            text = stringResource(R.string.hutang_partial_action),
                            onClick = vm::openPartial,
                            variant = ButtonVariant.Outline,
                            enabled = !ui.busy,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    // Pembayaran sebagian juga bisa dibatalkan, walaupun hutangnya belum lunas.
                    if (debt.isPaid || debt.paidAmount > Money.ZERO) {
                        AppButton(
                            text = stringResource(R.string.hutang_unpay_action),
                            onClick = { confirmUnpay = true },
                            variant = ButtonVariant.Outline,
                            loading = ui.busy,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        },
    ) { padding ->
        if (!ui.loaded) {
            LoadingBox(Modifier.padding(padding))
            return@DetailScaffold
        }
        Column(
            Modifier
                .fillMaxWidth()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.gutter, vertical = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            if (debt != null) {
                if (debt.isInstallment && plan != null) {
                    SectionLabel(stringResource(R.string.hutang_installment_title, debt.installmentNo ?: 0, plan.tenor))
                }
                DebtCard(debt, ui.today)
                if (ui.payments.isNotEmpty()) {
                    SectionCard(title = stringResource(R.string.hutang_history_title), icon = Icons.Rounded.Receipt) {
                        ui.payments.forEach { KeyValueRow(DateFormat.day(it.paidAt), it.amount.formatRupiah()) }
                    }
                }
                if (debt.isInstallment && plan != null) {
                    InfoNote(stringResource(R.string.hutang_installment_hint, plan.title))
                }
            } else if (plan != null) {
                PlanCard(plan, ui.installments, ui.today)
                SectionLabel(stringResource(R.string.hutang_plan_title))
                ListCard {
                    ui.installments.forEachIndexed { index, item ->
                        if (index > 0) ListDivider()
                        InstallmentRow(item, plan, ui.today) { onOpenInstallment(item.id) }
                    }
                }
                InfoNote(stringResource(R.string.hutang_plan_hint))
            }
        }
    }

    if (ui.pickingWallet) {
        SoftDialog(
            title = stringResource(R.string.hutang_pay_wallet_title),
            onDismissRequest = vm::dismissPicker,
            icon = Icons.Rounded.AccountBalanceWallet,
            tone = Tone.Lavender,
        ) {
            DialogText(stringResource(R.string.hutang_pay_wallet_text))
            ListCard {
                ui.wallets.forEachIndexed { index, wallet ->
                    if (index > 0) ListDivider()
                    ListRow(
                        title = wallet.name,
                        leading = { WalletAvatar(wallet.type, wallet.colorHex) },
                        trailing = { Chevron() },
                        onClick = { vm.payWith(wallet.id) },
                        enabled = !ui.busy,
                    )
                }
            }
        }
    }

    if (confirmDelete) {
        val isPlan = summaryOnly
        ConfirmDialog(
            title = stringResource(if (isPlan) R.string.hutang_plan_delete_title else R.string.hutang_delete_title),
            text = stringResource(if (isPlan) R.string.hutang_plan_delete_text else R.string.hutang_delete_text),
            confirmLabel = stringResource(R.string.common_delete),
            onConfirm = {
                confirmDelete = false
                vm.delete()
            },
            onDismiss = { confirmDelete = false },
            destructive = true,
        )
    }

    if (ui.partialOpen) {
        SoftDialog(
            title = stringResource(R.string.hutang_partial_title),
            onDismissRequest = vm::dismissPartial,
            icon = Icons.Rounded.AccountBalanceWallet,
            tone = Tone.Lavender,
            confirmLabel = stringResource(R.string.hutang_partial_confirm),
            onConfirm = vm::confirmPartial,
        ) {
            DialogText(stringResource(R.string.hutang_partial_text))
            MoneyField(
                label = stringResource(R.string.hutang_partial_amount_label),
                digits = ui.partialDigits,
                onDigitsChange = vm::onPartialDigits,
            )
        }
    }

    if (confirmUnpay) {
        ConfirmDialog(
            title = stringResource(R.string.hutang_unpay_title),
            text = stringResource(
                if (ui.payments.isNotEmpty()) R.string.hutang_unpay_text else R.string.hutang_unpay_text_recorded,
            ),
            confirmLabel = stringResource(R.string.hutang_unpay_action),
            onConfirm = {
                confirmUnpay = false
                vm.unpay()
            },
            onDismiss = { confirmUnpay = false },
        )
    }
}

@Composable
private fun DebtCard(debt: Debt, today: LocalDate) {
    val status = debtStatus(debt.isPaid, DebtRules.isOverdue(debt, today))
    SectionCard(
        title = debt.title,
        subtitle = debt.creditor,
        icon = if (debt.isInstallment) Icons.Rounded.CreditCard else Icons.Rounded.Receipt,
        tone = if (debt.isPaid) Tone.Mint else debt.urgency.tone(),
        trailing = { StatusPill(status.first, tone = status.second) },
    ) {
        KeyValueRow(stringResource(R.string.hutang_kv_amount), debt.amount.formatRupiah())
        if (!debt.isPaid && debt.paidAmount > Money.ZERO) {
            KeyValueRow(stringResource(R.string.hutang_kv_settled), debt.paidAmount.formatRupiah())
            KeyValueRow(stringResource(R.string.hutang_kv_remaining), debt.remaining.formatRupiah())
        }
        KeyValueRow(stringResource(R.string.hutang_kv_due), debt.dueDate.shortLabel())
        KeyValueRow(stringResource(R.string.hutang_kv_urgency), debt.urgency.label())
        debt.paidAt?.let {
            KeyValueRow(stringResource(R.string.hutang_kv_paid_on), DateFormat.day(it))
        }
        if (debt.description.isNotBlank()) Text(debt.description, style = MaterialTheme.typography.bodyMedium)
    }
    if (debt.isPaid) {
        InfoNote(
            stringResource(
                if (debt.paidAmount > Money.ZERO) R.string.hutang_paid_note else R.string.hutang_paid_note_recorded,
            ),
        )
    }
}

@Composable
private fun PlanCard(plan: DebtPlan, installments: List<Debt>, today: LocalDate) {
    val interest = DebtRules.totalInterest(plan.principal, plan.interestBps, plan.tenor)
    val payable = plan.principal + interest
    val remaining = DebtRules.outstanding(installments)
    val unpaidCount = installments.count { !it.isPaid }
    val overdue = installments.any { DebtRules.isOverdue(it, today) }
    val allPaid = installments.isNotEmpty() && unpaidCount == 0
    val status = debtStatus(allPaid, overdue)
    SectionCard(
        title = plan.title,
        subtitle = plan.creditor,
        icon = Icons.Rounded.CreditCard,
        tone = if (allPaid) Tone.Mint else plan.urgency.tone(),
        trailing = { StatusPill(status.first, tone = status.second) },
    ) {
        KeyValueRow(stringResource(R.string.hutang_kv_kind), plan.category.label())
        KeyValueRow(stringResource(R.string.hutang_kv_principal), plan.principal.formatRupiah())
        KeyValueRow(stringResource(R.string.hutang_kv_interest), plan.interestBps.percentLabel())
        KeyValueRow(stringResource(R.string.hutang_kv_total_interest), interest.formatRupiah())
        KeyValueRow(stringResource(R.string.hutang_kv_total_payable), payable.formatRupiah())
        DebtRules.monthlyCost(installments)?.let { monthly ->
            KeyValueRow(stringResource(R.string.hutang_kv_monthly_cost), monthly.formatRupiah())
        }
        KeyValueRow(stringResource(R.string.hutang_kv_remaining), remaining.formatRupiah())
        KeyValueRow(stringResource(R.string.hutang_kv_tenor), stringResource(R.string.hutang_months_value, plan.tenor))
        KeyValueRow(stringResource(R.string.hutang_kv_remaining_tenor), stringResource(R.string.hutang_times_value, unpaidCount))
    }
}

@Composable
private fun InstallmentRow(item: Debt, plan: DebtPlan, today: LocalDate, onClick: () -> Unit) {
    val status = debtStatus(item.isPaid, DebtRules.isOverdue(item, today))
    ListRow(
        title = stringResource(R.string.hutang_installment_title, item.installmentNo ?: 0, plan.tenor),
        subtitleContent = {
            BadgeRow { StatusPill(stringResource(R.string.hutang_badge_due, item.dueDate.shortLabel())) }
        },
        leading = { IconBadge(Icons.Rounded.Receipt, if (item.isPaid) Tone.Mint else item.urgency.tone()) },
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                    AmountText(item.amount)
                    StatusPill(status.first, tone = status.second)
                }
                Chevron()
            }
        },
        onClick = onClick,
    )
}
