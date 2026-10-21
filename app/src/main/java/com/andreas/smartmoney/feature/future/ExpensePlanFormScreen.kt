package com.andreas.smartmoney.feature.future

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
import com.andreas.smartmoney.core.ui.text.UiText
import com.andreas.smartmoney.core.ui.text.asString
import com.andreas.smartmoney.core.ui.theme.Spacing
import java.time.YearMonth

data class ExpenseFormUi(
    val loaded: Boolean = false,
    val editId: Long? = null,
    val label: String = "",
    val amountDigits: String = "",
    val start: YearMonth,
    val end: YearMonth,
    val inactive: Set<YearMonth> = emptySet(),
    val busy: Boolean = false,
    val error: UiText? = null,
    val saved: Boolean = false,
    val deleted: Boolean = false,
    val confirmDelete: Boolean = false,
) {
    val isEdit: Boolean get() = editId != null
}

/** Form rencana pengeluaran: nama, perkiraan per bulan, rentang bulan, dan bulan yang dinonaktifkan (dokumen 09 §2.3b). */
@Composable
fun ExpensePlanFormScreen(
    vm: ExpensePlanFormViewModel,
    onBack: () -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    LaunchedEffect(ui.saved, ui.deleted) { if (ui.saved || ui.deleted) onBack() }

    DetailScaffold(
        title = stringResource(if (ui.isEdit) R.string.expense_form_edit_title else R.string.expense_form_new_title),
        onBack = onBack,
        actions = {
            if (ui.isEdit) {
                ActionIcon(
                    icon = Icons.Rounded.Delete,
                    contentDescription = stringResource(R.string.expense_form_delete),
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
                AppTextField(
                    value = ui.label,
                    onValueChange = vm::onLabel,
                    label = stringResource(R.string.expense_form_label),
                    placeholder = stringResource(R.string.expense_form_label_placeholder),
                )
                MoneyField(
                    label = stringResource(R.string.expense_form_amount),
                    digits = ui.amountDigits,
                    onDigitsChange = vm::onAmount,
                )
                Dropdown(
                    label = stringResource(R.string.expense_form_start),
                    items = vm.months,
                    selected = ui.start,
                    itemLabel = { it.label() },
                    onSelect = vm::onStart,
                )
                Dropdown(
                    label = stringResource(R.string.expense_form_end),
                    items = vm.months,
                    selected = ui.end,
                    itemLabel = { it.label() },
                    onSelect = vm::onEnd,
                )
            }
            PlanMonthToggles(
                months = monthRange(ui.start, ui.end),
                inactive = ui.inactive,
                onToggle = vm::onToggleMonth,
            )
            InfoNote(stringResource(R.string.expense_form_note))
            if (ui.end.isBefore(ui.start)) {
                InfoNote(stringResource(R.string.expense_form_months_hint), kind = NoteKind.Warning)
            }
        }
    }

    if (ui.confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.expense_form_delete_title),
            text = stringResource(R.string.expense_form_delete_text),
            confirmLabel = stringResource(R.string.common_delete),
            onConfirm = vm::delete,
            onDismiss = { vm.askDelete(false) },
            destructive = true,
        )
    }
}
