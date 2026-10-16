package com.andreas.smartmoney.feature.hutang

import com.andreas.smartmoney.core.ui.text.asString
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.ui.components.AppButton
import com.andreas.smartmoney.core.ui.components.AppCard
import com.andreas.smartmoney.core.ui.components.AppTextField
import com.andreas.smartmoney.core.ui.components.BottomActionBar
import com.andreas.smartmoney.core.ui.components.ButtonVariant
import com.andreas.smartmoney.core.ui.components.DetailScaffold
import com.andreas.smartmoney.core.ui.components.Dropdown
import com.andreas.smartmoney.core.ui.components.ErrorBanner
import com.andreas.smartmoney.core.ui.components.FormSection
import com.andreas.smartmoney.core.ui.components.InfoNote
import com.andreas.smartmoney.core.ui.components.MoneyField
import com.andreas.smartmoney.core.ui.components.SegmentedChoice
import com.andreas.smartmoney.core.ui.components.SelectField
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
    val ui by vm.ui.collectAsState()
    LaunchedEffect(ui.saved) { if (ui.saved) onBack() }
    val urgencyText = DebtUrgency.entries.associateWith { it.label() }
    val categoryText = InstallmentCategory.entries.associateWith { it.label() }
    val classicText = stringResource(R.string.hutang_type_classic)
    val installmentText = stringResource(R.string.hutang_type_installment)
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
                AppTextField(
                    value = ui.creditor,
                    onValueChange = vm::onCreditor,
                    label = stringResource(R.string.hutang_form_creditor_label),
                    placeholder = stringResource(R.string.hutang_form_creditor_placeholder),
                )
                AppTextField(
                    value = ui.description,
                    onValueChange = vm::onDescription,
                    label = stringResource(R.string.hutang_form_description_label),
                    singleLine = false,
                )
            }

            AppCard {
                MoneyField(
                    label = stringResource(
                        if (ui.installment && !ui.isEdit) R.string.hutang_form_principal_label else R.string.hutang_form_amount_label,
                    ),
                    digits = ui.amountDigits,
                    onDigitsChange = vm::onAmount,
                )
                FormSection(stringResource(R.string.hutang_form_urgency)) {
                    SegmentedChoice(
                        items = DebtUrgency.entries,
                        selected = ui.urgency,
                        label = { urgencyText.getValue(it) },
                        onSelect = vm::onUrgency,
                    )
                }
                SelectField(
                    label = stringResource(
                        if (ui.installment && !ui.isEdit) R.string.hutang_form_first_due else R.string.hutang_form_due,
                    ),
                    value = ui.dueDate.shortLabel(),
                    icon = Icons.Rounded.Event,
                    onClick = vm::openDate,
                )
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
                    AppTextField(
                        value = ui.interestText,
                        onValueChange = vm::onInterest,
                        label = stringResource(R.string.hutang_form_interest_label),
                        placeholder = stringResource(R.string.hutang_form_interest_placeholder),
                        supportingText = stringResource(R.string.hutang_form_interest_hint),
                        isError = !ui.interestValid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                    AppTextField(
                        value = ui.tenorText,
                        onValueChange = vm::onTenor,
                        label = stringResource(R.string.hutang_form_tenor_label),
                        placeholder = stringResource(R.string.hutang_form_tenor_placeholder),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
                preview?.let { schedule ->
                    val last = schedule.installments.last().amount
                    val each = schedule.installments.first().amount
                    InfoNote(
                        text = stringResource(
                            R.string.hutang_form_preview,
                            schedule.totalInterest.formatRupiah(),
                            schedule.totalPayable.formatRupiah(),
                            schedule.installments.size,
                            each.formatRupiah(),
                            last.formatRupiah(),
                        ),
                        title = stringResource(R.string.hutang_form_preview_title),
                    )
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
