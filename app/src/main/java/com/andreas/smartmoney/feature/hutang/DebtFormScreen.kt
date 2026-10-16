package com.andreas.smartmoney.feature.hutang

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.smartmoney.core.ui.text.asString
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.ui.components.AppButton
import com.andreas.smartmoney.core.ui.components.AppCard
import com.andreas.smartmoney.core.ui.components.AppTextField
import com.andreas.smartmoney.core.ui.components.BottomActionBar
import com.andreas.smartmoney.core.ui.components.ButtonVariant
import com.andreas.smartmoney.core.ui.components.CheckRow
import com.andreas.smartmoney.core.ui.components.DetailScaffold
import com.andreas.smartmoney.core.ui.components.Dropdown
import com.andreas.smartmoney.core.ui.components.ErrorBanner
import com.andreas.smartmoney.core.ui.components.FormSection
import com.andreas.smartmoney.core.ui.components.InfoNote
import com.andreas.smartmoney.core.ui.components.KeyValueRow
import com.andreas.smartmoney.core.ui.components.MoneyField
import com.andreas.smartmoney.core.ui.components.SectionCard
import com.andreas.smartmoney.core.ui.components.SegmentedChoice
import com.andreas.smartmoney.core.ui.components.SelectField
import com.andreas.smartmoney.core.ui.components.StatusPill
import com.andreas.smartmoney.core.ui.components.SuggestField
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.core.money.formatRupiah
import com.andreas.smartmoney.domain.model.DebtUrgency
import com.andreas.smartmoney.domain.model.InstallmentCategory
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
/** Form hutang sekali bayar, atau kredit cicilan baru. Kredit cicilan hanya bisa dibuat, tidak diubah. */
@Composable
fun DebtFormScreen(
    vm: DebtFormViewModel,
    onBack: () -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val creditors by vm.creditors.collectAsStateWithLifecycle()
    LaunchedEffect(ui.saved) { if (ui.saved) onBack() }
    val urgencyText = DebtUrgency.entries.associateWith { it.label() }
    val categoryText = InstallmentCategory.entries.associateWith { it.label() }
    val classicText = stringResource(R.string.hutang_type_classic)
    val installmentText = stringResource(R.string.hutang_type_installment)
    val interestPercentText = stringResource(R.string.hutang_interest_mode_percent)
    val interestInstallmentText = stringResource(R.string.hutang_interest_mode_installment)
    val preview = ui.schedule()

    DetailScaffold(
        title = stringResource(if (ui.isEdit) R.string.hutang_form_edit_title else R.string.hutang_form_new_title),
        onBack = onBack,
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
            if (!ui.isEdit) {
                FormSection(stringResource(R.string.hutang_form_type)) {
                    SegmentedChoice(
                        items = listOf(false, true),
                        selected = ui.installment,
                        label = { if (it) installmentText else classicText },
                        onSelect = vm::setInstallment,
                    )
                }
            }

            AppCard {
                AppTextField(
                    value = ui.title,
                    onValueChange = vm::onTitle,
                    label = stringResource(R.string.hutang_form_title_label),
                    placeholder = stringResource(R.string.hutang_form_title_placeholder),
                )
                SuggestField(
                    value = ui.creditor,
                    onValueChange = vm::onCreditor,
                    label = stringResource(R.string.hutang_form_creditor_label),
                    suggestions = creditors,
                    placeholder = stringResource(R.string.hutang_form_creditor_placeholder),
                    supportingText = stringResource(R.string.hutang_form_creditor_hint),
                )
                AppTextField(
                    value = ui.description,
                    onValueChange = vm::onDescription,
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
                        onDigitsChange = vm::onAmount,
                        enabled = ui.editable.principalAndDue,
                    )
                }
                if (ui.editable.urgency) {
                    FormSection(stringResource(R.string.hutang_form_urgency)) {
                        SegmentedChoice(
                            items = DebtUrgency.entries,
                            selected = ui.urgency,
                            label = { urgencyText.getValue(it) },
                            onSelect = vm::onUrgency,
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
                        value = ui.dueDate.shortLabel(),
                        icon = Icons.Rounded.Event,
                        onClick = vm::openDate,
                        enabled = ui.editable.principalAndDue,
                    )
                }
            }

            if (ui.isEdit) {
                val note = when {
                    ui.editingInstallment -> R.string.hutang_form_locked_schedule
                    ui.editable.locked -> R.string.hutang_form_locked_paid
                    else -> R.string.hutang_form_locked_debt
                }
                InfoNote(stringResource(note))
            }

            if (!ui.installment && !ui.isEdit) {
                AppCard {
                    CheckRow(
                        checked = ui.alreadyPaid,
                        onCheckedChange = vm::onAlreadyPaid,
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
                        onSelect = vm::onCategory,
                    )
                    FormSection(stringResource(R.string.hutang_form_interest_mode)) {
                        SegmentedChoice(
                            items = InterestMode.entries,
                            selected = ui.interestMode,
                            label = { if (it == InterestMode.PERCENT) interestPercentText else interestInstallmentText },
                            onSelect = vm::onInterestMode,
                        )
                    }
                    if (ui.interestMode == InterestMode.PERCENT) {
                        AppTextField(
                            value = ui.interestText,
                            onValueChange = vm::onInterest,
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
                            onDigitsChange = vm::onInstallmentDigits,
                        )
                    }
                    AppTextField(
                        value = ui.tenorText,
                        onValueChange = vm::onTenor,
                        label = stringResource(R.string.hutang_form_tenor_label),
                        placeholder = stringResource(R.string.hutang_form_tenor_placeholder),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    AppTextField(
                        value = ui.paidCountText,
                        onValueChange = vm::onPaidCount,
                        label = stringResource(R.string.hutang_form_paid_count_label),
                        supportingText = stringResource(R.string.hutang_form_paid_count_hint),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
                if (ui.interestMode == InterestMode.INSTALLMENT) {
                    ui.effectiveBps()?.let { bps ->
                        InfoNote(stringResource(R.string.hutang_form_derived_percent, bps.percentLabel()))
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
    }

    if (ui.pickingDate) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = ui.dueDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = vm::dismissDate,
            confirmButton = {
                AppButton(
                    text = stringResource(R.string.hutang_pick_date),
                    onClick = {
                        pickerState.selectedDateMillis?.let {
                            vm.onDate(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                        } ?: vm.dismissDate()
                    },
                    variant = ButtonVariant.Text,
                )
            },
            dismissButton = {
                AppButton(
                    text = stringResource(R.string.common_cancel),
                    onClick = vm::dismissDate,
                    variant = ButtonVariant.Text,
                )
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}
