package com.andreas.xenon.feature.hutang.form

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Event
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.andreas.xenon.R
import com.andreas.xenon.core.money.formatRupiah
import com.andreas.xenon.core.time.DateFormat
import com.andreas.xenon.core.ui.components.layout.AppCard
import com.andreas.xenon.core.ui.components.input.AppTextField
import com.andreas.xenon.core.ui.components.layout.CheckRow
import com.andreas.xenon.core.ui.components.input.Dropdown
import com.andreas.xenon.core.ui.components.layout.FormSection
import com.andreas.xenon.core.ui.components.feedback.InfoNote
import com.andreas.xenon.core.ui.components.layout.KeyValueRow
import com.andreas.xenon.core.ui.components.input.MoneyField
import com.andreas.xenon.core.ui.components.layout.SectionCard
import com.andreas.xenon.core.ui.components.input.SegmentedChoice
import com.andreas.xenon.core.ui.components.input.SelectField
import com.andreas.xenon.core.ui.components.layout.StatusPill
import com.andreas.xenon.core.ui.components.input.SuggestField
import com.andreas.xenon.core.ui.components.feedback.Tone
import com.andreas.xenon.domain.model.DebtUrgency
import com.andreas.xenon.domain.model.InstallmentCategory
import com.andreas.xenon.feature.hutang.label

/** Isian form biasa. Bagian ini mengisi kolom induk dari [DebtFormScreen] langsung, tanpa kontainer sendiri. */
@Composable
internal fun DebtFormFields(
    ui: DebtFormUi,
    creditors: List<String>,
    onInstallment: (Boolean) -> Unit,
    onTitle: (String) -> Unit,
    onCreditor: (String) -> Unit,
    onDescription: (String) -> Unit,
    onAmount: (String) -> Unit,
    onUrgency: (DebtUrgency) -> Unit,
    onOpenDate: () -> Unit,
    onCategory: (InstallmentCategory) -> Unit,
    onAlreadyPaid: (Boolean) -> Unit,
    onInterestMode: (InterestMode) -> Unit,
    onInterest: (String) -> Unit,
    onInstallmentDigits: (String) -> Unit,
    onTenor: (String) -> Unit,
    onPaidCount: (String) -> Unit,
) {
    val urgencyText = DebtUrgency.entries.associateWith { it.label() }
    val categoryText = InstallmentCategory.entries.associateWith { it.label() }
    val classicText = stringResource(R.string.hutang_type_classic)
    val installmentText = stringResource(R.string.hutang_type_installment)
    val interestPercentText = stringResource(R.string.hutang_interest_mode_percent)
    val interestInstallmentText = stringResource(R.string.hutang_interest_mode_installment)
    val preview = ui.schedule()

    if (!ui.isEdit) {
        FormSection(stringResource(R.string.hutang_form_type)) {
            SegmentedChoice(
                items = listOf(false, true),
                selected = ui.installment,
                label = { if (it) installmentText else classicText },
                onSelect = onInstallment,
            )
        }
    }

    AppCard {
        AppTextField(
            value = ui.title,
            onValueChange = onTitle,
            label = stringResource(R.string.hutang_form_title_label),
            placeholder = stringResource(R.string.hutang_form_title_placeholder),
        )
        SuggestField(
            value = ui.creditor,
            onValueChange = onCreditor,
            label = stringResource(R.string.hutang_form_creditor_label),
            suggestions = creditors,
            placeholder = stringResource(R.string.hutang_form_creditor_placeholder),
            supportingText = stringResource(R.string.hutang_form_creditor_hint),
        )
        AppTextField(
            value = ui.description,
            onValueChange = onDescription,
            label = stringResource(R.string.hutang_form_description_label),
            singleLine = false,
        )
    }

    AppCard {
        // Cicilan yang diubah tidak punya jumlah dan jatuh tempo sendiri; keduanya mengikuti jadwal kredit.
        if (!ui.editingInstallment) {
            MoneyField(
                label = stringResource(
                    if (ui.installment && !ui.isEdit) R.string.hutang_form_principal_label else R.string.hutang_form_amount_label,
                ),
                digits = ui.amountDigits,
                onDigitsChange = onAmount,
                enabled = ui.editable.principal,
            )
        }
        if (ui.editable.urgency) {
            FormSection(stringResource(R.string.hutang_form_urgency)) {
                SegmentedChoice(
                    items = DebtUrgency.entries,
                    selected = ui.urgency,
                    label = { urgencyText.getValue(it) },
                    onSelect = onUrgency,
                )
            }
        } else {
            KeyValueRow(stringResource(R.string.hutang_kv_urgency), ui.urgency.label())
        }
        if (!ui.editingInstallment) {
            SelectField(
                label = stringResource(
                    if (ui.installment && !ui.isEdit) R.string.hutang_form_first_due else R.string.hutang_form_due,
                ),
                value = DateFormat.day(ui.dueDate),
                icon = Icons.Rounded.Event,
                onClick = onOpenDate,
                enabled = ui.editable.dueDate,
            )
        }
    }

    if (ui.isEdit && ui.editingInstallment) {
        AppCard {
            Dropdown(
                label = stringResource(R.string.hutang_form_kind),
                items = InstallmentCategory.entries,
                selected = ui.category,
                itemLabel = { categoryText.getValue(it) },
                onSelect = onCategory,
            )
        }
    }

    if (ui.isEdit) {
        val note = when {
            ui.editingInstallment -> R.string.hutang_form_locked_schedule
            ui.editable.locked -> R.string.hutang_form_locked_paid
            ui.editable.dueDate -> R.string.hutang_form_locked_classic
            else -> R.string.hutang_form_locked_debt
        }
        InfoNote(stringResource(note))
    }

    if (!ui.installment && !ui.isEdit) {
        AppCard {
            CheckRow(
                checked = ui.alreadyPaid,
                onCheckedChange = onAlreadyPaid,
                label = stringResource(R.string.hutang_form_paid_label),
            )
        }
    }

    if (ui.installment && !ui.isEdit) {
        AppCard {
            Dropdown(
                label = stringResource(R.string.hutang_form_kind),
                items = InstallmentCategory.entries,
                selected = ui.category,
                itemLabel = { categoryText.getValue(it) },
                onSelect = onCategory,
            )
            FormSection(stringResource(R.string.hutang_form_interest_mode)) {
                SegmentedChoice(
                    items = InterestMode.entries,
                    selected = ui.interestMode,
                    label = { if (it == InterestMode.PERCENT) interestPercentText else interestInstallmentText },
                    onSelect = onInterestMode,
                )
            }
            if (ui.interestMode == InterestMode.PERCENT) {
                AppTextField(
                    value = ui.interestText,
                    onValueChange = onInterest,
                    label = stringResource(R.string.hutang_form_interest_label),
                    placeholder = stringResource(R.string.hutang_form_interest_placeholder),
                    supportingText = stringResource(R.string.hutang_form_interest_hint),
                    isError = !ui.interestValid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            } else {
                MoneyField(
                    label = stringResource(R.string.hutang_form_monthly_label),
                    digits = ui.installmentDigits,
                    onDigitsChange = onInstallmentDigits,
                )
            }
            AppTextField(
                value = ui.tenorText,
                onValueChange = onTenor,
                label = stringResource(R.string.hutang_form_tenor_label),
                placeholder = stringResource(R.string.hutang_form_tenor_placeholder),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            AppTextField(
                value = ui.paidCountText,
                onValueChange = onPaidCount,
                label = stringResource(R.string.hutang_form_paid_count_label),
                supportingText = stringResource(R.string.hutang_form_paid_count_hint),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        }
        if (ui.interestMode == InterestMode.INSTALLMENT) {
            ui.effectiveBps()?.let { bps ->
                InfoNote(stringResource(R.string.hutang_form_derived_percent, DateFormat.formatBasisPointsPercent(bps)))
            }
        }
        preview?.let { schedule ->
            val last = schedule.installments.last().amount
            val each = schedule.installments.first().amount
            SectionCard(
                title = stringResource(R.string.hutang_form_preview_title),
                icon = Icons.Rounded.Calculate,
                trailing = { StatusPill(stringResource(R.string.hutang_months_value, schedule.installments.size), tone = Tone.Lavender) },
            ) {
                Column {
                    KeyValueRow(stringResource(R.string.hutang_kv_total_interest), schedule.totalInterest.formatRupiah())
                    KeyValueRow(stringResource(R.string.hutang_kv_total_payable), schedule.totalPayable.formatRupiah())
                    KeyValueRow(stringResource(R.string.hutang_kv_each_installment), each.formatRupiah())
                    if (last != each) KeyValueRow(stringResource(R.string.hutang_kv_last_installment), last.formatRupiah())
                }
            }
        }
    }
}
