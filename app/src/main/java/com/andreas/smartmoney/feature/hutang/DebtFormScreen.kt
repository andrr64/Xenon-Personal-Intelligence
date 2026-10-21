package com.andreas.smartmoney.feature.hutang

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.ui.components.AppButton
import com.andreas.smartmoney.core.ui.components.BottomActionBar
import com.andreas.smartmoney.core.ui.components.ButtonVariant
import com.andreas.smartmoney.core.ui.components.DetailScaffold
import com.andreas.smartmoney.core.ui.components.ErrorBanner
import com.andreas.smartmoney.core.ui.components.FormSection
import com.andreas.smartmoney.core.ui.components.SegmentedChoice
import com.andreas.smartmoney.core.ui.text.asString
import com.andreas.smartmoney.core.ui.theme.Spacing
import java.time.Instant
import java.time.ZoneOffset

/**
 * Form hutang sekali bayar, atau kredit cicilan baru. Hutang baru juga bisa dibuat dari JSON hasil AI.
 * Kredit cicilan hanya bisa dibuat, tidak diubah.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtFormScreen(
    vm: DebtFormViewModel,
    onBack: () -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val creditors by vm.creditors.collectAsStateWithLifecycle()
    LaunchedEffect(ui.saved) { if (ui.saved) onBack() }
    val json = ui.inputMode == DebtInputMode.JSON
    val context = LocalContext.current
    val prompt = stringResource(R.string.hutang_json_prompt, ui.today.toString())
    val copiedText = stringResource(R.string.hutang_json_copied)
    val formInputText = stringResource(R.string.hutang_input_form)
    val jsonInputText = stringResource(R.string.hutang_input_json)

    DetailScaffold(
        title = stringResource(if (ui.isEdit) R.string.hutang_form_edit_title else R.string.hutang_form_new_title),
        onBack = onBack,
        bottomBar = {
            BottomActionBar {
                ui.error?.let { ErrorBanner(it.asString()) }
                AppButton(
                    text = if (json && ui.jsonItems.isNotEmpty()) {
                        stringResource(R.string.hutang_json_save, ui.jsonItems.size)
                    } else {
                        stringResource(R.string.common_save)
                    },
                    onClick = vm::save,
                    loading = ui.busy,
                    enabled = ui.loaded && (!json || ui.jsonItems.isNotEmpty()),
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
                FormSection(stringResource(R.string.hutang_form_input_mode)) {
                    SegmentedChoice(
                        items = DebtInputMode.entries,
                        selected = ui.inputMode,
                        label = { if (it == DebtInputMode.FORM) formInputText else jsonInputText },
                        onSelect = vm::onInputMode,
                    )
                }
            }

            if (json) {
                DebtJsonSection(
                    ui = ui,
                    onCopyPrompt = {
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                        clipboard.setPrimaryClip(ClipData.newPlainText("Smart Money", prompt))
                        Toast.makeText(context, copiedText, Toast.LENGTH_SHORT).show()
                    },
                    onJsonText = vm::onJsonText,
                )
            } else {
                DebtFormFields(ui = ui, vm = vm, creditors = creditors)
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

