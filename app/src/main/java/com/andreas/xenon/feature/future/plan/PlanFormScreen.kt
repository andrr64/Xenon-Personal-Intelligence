package com.andreas.xenon.feature.future.plan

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
import com.andreas.xenon.core.ui.components.input.ActionIcon
import com.andreas.xenon.core.ui.components.layout.AppCard
import com.andreas.xenon.core.ui.components.input.AppTextField
import com.andreas.xenon.core.ui.components.feedback.ConfirmDialog
import com.andreas.xenon.core.ui.components.layout.FormScaffold
import com.andreas.xenon.core.ui.components.feedback.InfoNote
import com.andreas.xenon.core.ui.components.input.MoneyField
import com.andreas.xenon.core.ui.components.input.MonthRangeFields
import com.andreas.xenon.core.ui.components.feedback.NoteKind
import com.andreas.xenon.core.ui.preview.XenonScreenPreview
import com.andreas.xenon.core.ui.theme.XenonTheme
import java.time.YearMonth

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
    PlanFormContent(
        kind = kind,
        ui = ui,
        firstMonth = vm.firstMonth,
        lastMonth = vm.lastMonth,
        onBack = onBack,
        onLabel = vm::onLabel,
        onAmount = vm::onAmount,
        onStart = vm::onStart,
        onEnd = vm::onEnd,
        onToggleMonth = vm::onToggleMonth,
        onSave = vm::save,
        onAskDelete = vm::askDelete,
        onDelete = vm::delete,
    )
}

@Composable
internal fun PlanFormContent(
    kind: PlanFormKind,
    ui: PlanFormUi,
    firstMonth: YearMonth,
    lastMonth: YearMonth,
    onBack: () -> Unit,
    onLabel: (String) -> Unit,
    onAmount: (String) -> Unit,
    onStart: (YearMonth) -> Unit,
    onEnd: (YearMonth) -> Unit,
    onToggleMonth: (YearMonth) -> Unit,
    onSave: () -> Unit,
    onAskDelete: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    val strings = if (kind == PlanFormKind.INCOME) IncomeLabels else ExpenseLabels

    FormScaffold(
        title = stringResource(if (ui.isEdit) strings.editTitle else strings.newTitle),
        onBack = onBack,
        saveLabel = stringResource(R.string.common_save),
        onSave = onSave,
        busy = ui.busy,
        error = ui.error,
        saveEnabled = ui.loaded,
        actions = {
            if (ui.isEdit) {
                ActionIcon(
                    icon = Icons.Rounded.Delete,
                    contentDescription = stringResource(strings.deleteDesc),
                    onClick = { onAskDelete(true) },
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        },
    ) {
        AppCard {
            AppTextField(
                value = ui.label,
                onValueChange = onLabel,
                label = stringResource(strings.labelField),
                placeholder = stringResource(strings.labelPlaceholder),
            )
            MoneyField(
                label = stringResource(strings.amountField),
                digits = ui.amountDigits,
                onDigitsChange = onAmount,
            )
            MonthRangeFields(
                startLabel = stringResource(strings.startField),
                endLabel = stringResource(strings.endField),
                start = ui.start,
                end = ui.end,
                first = firstMonth,
                last = lastMonth,
                onStart = onStart,
                onEnd = onEnd,
            )
        }
        PlanMonthToggles(
            months = Periods.monthRange(ui.start, ui.end),
            inactive = ui.inactive,
            onToggle = onToggleMonth,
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
            onConfirm = onDelete,
            onDismiss = { onAskDelete(false) },
            destructive = true,
        )
    }
}

@XenonScreenPreview
@Composable
private fun PlanFormContentPreview() {
    val start = YearMonth.of(2026, 12)
    val end = YearMonth.of(2027, 5)
    XenonTheme {
        PlanFormContent(
            kind = PlanFormKind.INCOME,
            ui = PlanFormUi(
                loaded = true,
                label = "Gaji Bulanan",
                amountDigits = "8000000",
                start = start,
                end = end,
            ),
            firstMonth = start.minusYears(1),
            lastMonth = end.plusYears(1),
            onBack = {},
            onLabel = {},
            onAmount = {},
            onStart = {},
            onEnd = {},
            onToggleMonth = {},
            onSave = {},
            onAskDelete = {},
            onDelete = {},
        )
    }
}
