package com.andreas.xenon.feature.future

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.xenon.R
import com.andreas.xenon.core.time.Periods
import com.andreas.xenon.core.ui.components.ActionIcon
import com.andreas.xenon.core.ui.components.AppCard
import com.andreas.xenon.core.ui.components.AppTextField
import com.andreas.xenon.core.ui.components.ConfirmDialog
import com.andreas.xenon.core.ui.components.FormScaffold
import com.andreas.xenon.core.ui.components.InfoNote
import com.andreas.xenon.core.ui.components.MoneyField
import com.andreas.xenon.core.ui.components.MonthRangeFields
import com.andreas.xenon.core.ui.components.NoteKind

private data class PlanFormLabels(
    @param:StringRes val newTitle: Int,
    @param:StringRes val editTitle: Int,
    @param:StringRes val deleteDesc: Int,
    @param:StringRes val labelField: Int,
    @param:StringRes val labelPlaceholder: Int,
    @param:StringRes val amountField: Int,
    @param:StringRes val startField: Int,
    @param:StringRes val endField: Int,
    @param:StringRes val formNote: Int,
    @param:StringRes val monthsHint: Int,
    @param:StringRes val deleteTitle: Int,
    @param:StringRes val deleteText: Int,
)

private val IncomeLabels = PlanFormLabels(
    newTitle = R.string.income_form_new_title,
    editTitle = R.string.income_form_edit_title,
    deleteDesc = R.string.income_form_delete,
    labelField = R.string.income_form_label,
    labelPlaceholder = R.string.income_form_label_placeholder,
    amountField = R.string.income_form_amount,
    startField = R.string.income_form_start,
    endField = R.string.income_form_end,
    formNote = R.string.income_form_note,
    monthsHint = R.string.income_form_months_hint,
    deleteTitle = R.string.income_form_delete_title,
    deleteText = R.string.income_form_delete_text,
)

private val ExpenseLabels = PlanFormLabels(
    newTitle = R.string.expense_form_new_title,
    editTitle = R.string.expense_form_edit_title,
    deleteDesc = R.string.expense_form_delete,
    labelField = R.string.expense_form_label,
    labelPlaceholder = R.string.expense_form_label_placeholder,
    amountField = R.string.expense_form_amount,
    startField = R.string.expense_form_start,
    endField = R.string.expense_form_end,
    formNote = R.string.expense_form_note,
    monthsHint = R.string.expense_form_months_hint,
    deleteTitle = R.string.expense_form_delete_title,
    deleteText = R.string.expense_form_delete_text,
)

/** Form bersama untuk rencana pemasukan dan pengeluaran (dokumen 09 §2.3, §2.3b). */
@Composable
fun PlanFormScreen(
    kind: PlanFormKind,
    vm: PlanFormViewModel,
    onBack: () -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    LaunchedEffect(ui.saved, ui.deleted) { if (ui.saved || ui.deleted) onBack() }
    val strings = if (kind == PlanFormKind.INCOME) IncomeLabels else ExpenseLabels

    FormScaffold(
        title = stringResource(if (ui.isEdit) strings.editTitle else strings.newTitle),
        onBack = onBack,
        saveLabel = stringResource(R.string.common_save),
        onSave = vm::save,
        busy = ui.busy,
        error = ui.error,
        saveEnabled = ui.loaded,
        actions = {
            if (ui.isEdit) {
                ActionIcon(
                    icon = Icons.Rounded.Delete,
                    contentDescription = stringResource(strings.deleteDesc),
                    onClick = { vm.askDelete(true) },
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        },
    ) {
        AppCard {
            AppTextField(
                value = ui.label,
                onValueChange = vm::onLabel,
                label = stringResource(strings.labelField),
                placeholder = stringResource(strings.labelPlaceholder),
            )
            MoneyField(
                label = stringResource(strings.amountField),
                digits = ui.amountDigits,
                onDigitsChange = vm::onAmount,
            )
            MonthRangeFields(
                startLabel = stringResource(strings.startField),
                endLabel = stringResource(strings.endField),
                start = ui.start,
                end = ui.end,
                first = vm.firstMonth,
                last = vm.lastMonth,
                onStart = vm::onStart,
                onEnd = vm::onEnd,
            )
        }
        PlanMonthToggles(
            months = Periods.monthRange(ui.start, ui.end),
            inactive = ui.inactive,
            onToggle = vm::onToggleMonth,
        )
        InfoNote(stringResource(strings.formNote))
        if (ui.end.isBefore(ui.start)) {
            InfoNote(stringResource(strings.monthsHint), kind = NoteKind.Warning)
        }
    }

    if (ui.confirmDelete) {
        ConfirmDialog(
            title = stringResource(strings.deleteTitle),
            text = stringResource(strings.deleteText),
            confirmLabel = stringResource(R.string.common_delete),
            onConfirm = vm::delete,
            onDismiss = { vm.askDelete(false) },
            destructive = true,
        )
    }
}
