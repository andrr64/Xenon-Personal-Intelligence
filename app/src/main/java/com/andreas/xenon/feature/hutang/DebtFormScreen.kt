package com.andreas.xenon.feature.hutang

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.xenon.R
import com.andreas.xenon.core.time.toUtcPickerMillis
import com.andreas.xenon.core.time.utcPickerMillisToLocalDate
import com.andreas.xenon.core.ui.components.AppDatePickerDialog
import com.andreas.xenon.core.ui.components.FormScaffold
import com.andreas.xenon.core.ui.components.FormSection
import com.andreas.xenon.core.ui.components.SegmentedChoice

/**
 * Form hutang sekali bayar, atau kredit cicilan baru. Hutang baru juga bisa dibuat dari JSON hasil AI.
 * Kredit cicilan hanya bisa dibuat, tidak diubah.
 */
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

    FormScaffold(
        title = stringResource(if (ui.isEdit) R.string.hutang_form_edit_title else R.string.hutang_form_new_title),
        onBack = onBack,
        saveLabel = if (json && ui.jsonItems.isNotEmpty()) {
            stringResource(R.string.hutang_json_save, ui.jsonItems.size)
        } else {
            stringResource(R.string.common_save)
        },
        onSave = vm::save,
        busy = ui.busy,
        error = ui.error,
        saveEnabled = ui.loaded && (!json || ui.jsonItems.isNotEmpty()),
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
                        clipboard.setPrimaryClip(ClipData.newPlainText("Xenon", prompt))
                        Toast.makeText(context, copiedText, Toast.LENGTH_SHORT).show()
                    },
                    onJsonText = vm::onJsonText,
                )
            } else {
                DebtFormFields(ui = ui, vm = vm, creditors = creditors)
            }
    }

    if (ui.pickingDate) {
        AppDatePickerDialog(
            initialMillis = ui.dueDate.toUtcPickerMillis(),
            confirmLabel = stringResource(R.string.hutang_pick_date),
            onConfirm = { vm.onDate(utcPickerMillisToLocalDate(it)) },
            onDismiss = vm::dismissDate,
        )
    }
}

