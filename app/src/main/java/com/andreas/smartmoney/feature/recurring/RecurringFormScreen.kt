package com.andreas.smartmoney.feature.recurring

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.ui.components.ActionIcon
import com.andreas.smartmoney.core.ui.components.AppButton
import com.andreas.smartmoney.core.ui.components.AppCard
import com.andreas.smartmoney.core.ui.components.AppTextField
import com.andreas.smartmoney.core.ui.components.BottomActionBar
import com.andreas.smartmoney.core.ui.components.ConfirmDialog
import com.andreas.smartmoney.core.ui.components.DetailScaffold
import com.andreas.smartmoney.core.ui.components.Dropdown
import com.andreas.smartmoney.core.ui.components.ErrorBanner
import com.andreas.smartmoney.core.ui.components.InfoNote
import com.andreas.smartmoney.core.ui.components.MoneyField
import com.andreas.smartmoney.core.ui.components.NoteKind
import com.andreas.smartmoney.core.ui.components.SegmentedChoice
import com.andreas.smartmoney.core.ui.text.UiText
import com.andreas.smartmoney.core.ui.text.asString
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.domain.model.Category
import com.andreas.smartmoney.domain.model.TxType
import com.andreas.smartmoney.domain.model.Wallet
import com.andreas.smartmoney.domain.usecase.RecurringRules
import com.andreas.smartmoney.feature.future.label
import java.time.YearMonth

data class RecurringFormUi(
    val loaded: Boolean = false,
    val editId: Long? = null,
    val type: TxType = TxType.EXPENSE,
    val title: String = "",
    val amountDigits: String = "",
    val walletId: Long? = null,
    val categoryId: Long? = null,
    val start: YearMonth,
    val end: YearMonth,
    val day: Int,
    val wallets: List<Wallet> = emptyList(),
    val categories: List<Category> = emptyList(),
    val busy: Boolean = false,
    val error: UiText? = null,
    val saved: Boolean = false,
    val deleted: Boolean = false,
    val confirmDelete: Boolean = false,
) {
    val isEdit: Boolean get() = editId != null
}

/** Form transaksi berulang: jenis, nama, nominal, dompet, kategori, rentang bulan, dan tanggal tiap bulan. */
@Composable
fun RecurringFormScreen(
    vm: RecurringFormViewModel,
    onBack: () -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    LaunchedEffect(ui.saved, ui.deleted) { if (ui.saved || ui.deleted) onBack() }

    // Label dihitung di sini (konteks Composable), karena SegmentedChoice meminta lambda biasa.
    val incomeLabel = stringResource(R.string.common_income)
    val expenseLabel = stringResource(R.string.common_expense)

    DetailScaffold(
        title = stringResource(if (ui.isEdit) R.string.recurring_form_edit_title else R.string.recurring_form_new_title),
        onBack = onBack,
        actions = {
            if (ui.isEdit) {
                ActionIcon(
                    icon = Icons.Rounded.Delete,
                    contentDescription = stringResource(R.string.recurring_form_delete),
                    onClick = { vm.askDelete(true) },
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        },
        bottomBar = {
            BottomActionBar {
                ui.error?.let { ErrorBanner(it.asString()) }
                AppButton(
                    text = stringResource(R.string.common_save),
                    onClick = vm::save,
                    loading = ui.busy,
                    enabled = ui.loaded,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxWidth()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.gutter, vertical = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            AppCard {
                SegmentedChoice(
                    items = listOf(TxType.INCOME, TxType.EXPENSE),
                    selected = ui.type,
                    label = { if (it == TxType.INCOME) incomeLabel else expenseLabel },
                    onSelect = vm::onType,
                )
                AppTextField(
                    value = ui.title,
                    onValueChange = vm::onTitle,
                    label = stringResource(R.string.recurring_form_name),
                    placeholder = stringResource(R.string.recurring_form_name_placeholder),
                )
                MoneyField(
                    label = stringResource(R.string.recurring_form_amount),
                    digits = ui.amountDigits,
                    onDigitsChange = vm::onAmount,
                )
                Dropdown(
                    label = stringResource(R.string.recurring_form_wallet),
                    items = ui.wallets,
                    selected = ui.wallets.firstOrNull { it.id == ui.walletId },
                    itemLabel = { it.name },
                    onSelect = { vm.onWallet(it.id) },
                )
                Dropdown(
                    label = stringResource(R.string.recurring_form_category),
                    items = ui.categories,
                    selected = ui.categories.firstOrNull { it.id == ui.categoryId },
                    itemLabel = { it.name },
                    onSelect = { vm.onCategory(it.id) },
                )
                Dropdown(
                    label = stringResource(R.string.recurring_form_start),
                    items = vm.months,
                    selected = ui.start,
                    itemLabel = { it.label() },
                    onSelect = vm::onStart,
                )
                Dropdown(
                    label = stringResource(R.string.recurring_form_end),
                    items = vm.months,
                    selected = ui.end,
                    itemLabel = { it.label() },
                    onSelect = vm::onEnd,
                )
                Dropdown(
                    label = stringResource(R.string.recurring_form_day),
                    items = (RecurringRules.MIN_DAY..RecurringRules.MAX_DAY).toList(),
                    selected = ui.day,
                    itemLabel = { it.toString() },
                    onSelect = vm::onDay,
                )
            }
            InfoNote(stringResource(R.string.recurring_form_day_note))
            if (ui.end.isBefore(ui.start)) {
                InfoNote(stringResource(R.string.income_form_months_hint), kind = NoteKind.Warning)
            }
        }
    }

    if (ui.confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.recurring_form_delete_title),
            text = stringResource(R.string.recurring_form_delete_text),
            confirmLabel = stringResource(R.string.common_delete),
            onConfirm = vm::delete,
            onDismiss = { vm.askDelete(false) },
            destructive = true,
        )
    }
}
