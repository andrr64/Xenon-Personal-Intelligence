package com.andreas.smartmoney.feature.hutang

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.money.formatRupiah
import com.andreas.smartmoney.core.ui.components.AmountText
import com.andreas.smartmoney.core.ui.components.AppBottomSheet
import com.andreas.smartmoney.core.ui.components.AppButton
import com.andreas.smartmoney.core.ui.components.ButtonVariant
import com.andreas.smartmoney.core.ui.components.BadgeRow
import com.andreas.smartmoney.core.ui.components.FormSection
import com.andreas.smartmoney.core.ui.components.InfoNote
import com.andreas.smartmoney.core.ui.components.ListCard
import com.andreas.smartmoney.core.ui.components.ListDivider
import com.andreas.smartmoney.core.ui.components.MoneyField
import com.andreas.smartmoney.core.ui.components.NoteKind
import com.andreas.smartmoney.core.ui.components.PillChip
import com.andreas.smartmoney.core.ui.components.StatusPill
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.domain.model.Debt
import com.andreas.smartmoney.domain.model.Wallet
import com.andreas.smartmoney.domain.usecase.DebtRules

/** Tombol "lunasi bulan ini". Bila filter kreditur aktif, catatan di bawahnya menyebut kreditur itu. */
@Composable
internal fun PayMonthButton(count: Int, creditor: String?, onClick: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        AppButton(
            text = if (count == 0) {
                stringResource(R.string.hutang_pay_month_none)
            } else {
                stringResource(R.string.hutang_pay_month_action, count)
            },
            onClick = onClick,
            enabled = count > 0,
            // Satu tombol utama per layar: FAB Tambah yang utama, jadi tombol ini tonal.
            variant = ButtonVariant.Tonal,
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

/**
 * Sheet "lunasi bulan ini". Semua hutang yang jatuh tempo sampai bulan ini sudah tercentang. Sumber dana bisa dipilih
 * sekaligus untuk yang tercentang, lalu diubah per hutang (pembayaran campuran). Konfirmasi baru aktif bila setiap
 * hutang yang tercentang sudah punya sumber.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PayMonthSheet(
    sheet: PayMonthUi,
    candidates: List<Debt>,
    onToggle: (Long) -> Unit,
    onSourceAll: (Long) -> Unit,
    onSource: (Long, Long) -> Unit,
    onTotal: (String) -> Unit,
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
        MoneyField(
            label = stringResource(R.string.hutang_pay_month_total_label),
            digits = sheet.totalDigits,
            onDigitsChange = onTotal,
        )
        InfoNote(stringResource(R.string.hutang_pay_month_total_hint))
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
internal fun PayRow(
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
                Text(debt.title, style = MaterialTheme.typography.titleSmall)
                BadgeRow {
                    StatusPill(debt.creditor, tone = Tone.Neutral)
                    StatusPill(stringResource(R.string.hutang_badge_due, debt.dueDate.shortLabel()))
                    debt.installmentNo?.let { StatusPill(stringResource(R.string.hutang_pay_month_installment, it)) }
                }
            }
            AmountText(debt.remaining)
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
