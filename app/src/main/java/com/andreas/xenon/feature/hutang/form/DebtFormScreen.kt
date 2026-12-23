package com.andreas.xenon.feature.hutang.form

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
import com.andreas.xenon.core.ui.components.input.AppDatePickerDialog
import com.andreas.xenon.core.ui.components.layout.FormScaffold
import com.andreas.xenon.core.ui.components.layout.FormSection
import com.andreas.xenon.core.ui.components.input.SegmentedChoice
import com.andreas.xenon.core.ui.preview.XenonScreenPreview
import com.andreas.xenon.core.ui.theme.XenonTheme
import com.andreas.xenon.domain.model.DebtUrgency
import com.andreas.xenon.domain.model.InstallmentCategory
import java.time.LocalDate
import com.andreas.xenon.feature.hutang.label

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
    val context = LocalContext.current
    val prompt = stringResource(R.string.hutang_json_prompt, ui.today.toString())
    val copiedText = stringResource(R.string.hutang_json_copied)
    DebtFormContent(
        ui = ui,
        creditors = creditors,
        rulesText = prompt,
        onBack = onBack,
        onSave = vm::save,
        onInputMode = vm::onInputMode,
        onCopyPrompt = {
            val clipboard = context.getSystemService(ClipboardManager::class.java)
            clipboard.setPrimaryClip(ClipData.newPlainText("Xenon", prompt))
            Toast.makeText(context, copiedText, Toast.LENGTH_SHORT).show()
        },
        onPasteJson = {
            val clipboard = context.getSystemService(ClipboardManager::class.java)
            val clip = clipboard?.primaryClip
            val text = if (clip != null && clip.itemCount > 0) {
                clip.getItemAt(0)?.coerceToText(context)?.toString()
            } else {
                null
            }
            if (!text.isNullOrBlank()) {
                vm.onJsonText(text)
            }
        },
        onJsonText = vm::onJsonText,
        onInstallment = vm::setInstallment,
        onTitle = vm::onTitle,
        onCreditor = vm::onCreditor,
        onDescription = vm::onDescription,
        onAmount = vm::onAmount,
        onUrgency = vm::onUrgency,
        onOpenDate = vm::openDate,
        onDate = vm::onDate,
        onDismissDate = vm::dismissDate,
        onCategory = vm::onCategory,
        onAlreadyPaid = vm::onAlreadyPaid,
        onInterestMode = vm::onInterestMode,
        onInterest = vm::onInterest,
        onInstallmentDigits = vm::onInstallmentDigits,
        onTenor = vm::onTenor,
        onPaidCount = vm::onPaidCount,
    )
}

@Composable
internal fun DebtFormContent(
    ui: DebtFormUi,
    creditors: List<String>,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onInputMode: (DebtInputMode) -> Unit,
    onCopyPrompt: () -> Unit,
    onJsonText: (String) -> Unit,
    onInstallment: (Boolean) -> Unit,
    onTitle: (String) -> Unit,
    onCreditor: (String) -> Unit,
    onDescription: (String) -> Unit,
    onAmount: (String) -> Unit,
    onUrgency: (DebtUrgency) -> Unit,
    onOpenDate: () -> Unit,
    onDate: (LocalDate) -> Unit,
    onDismissDate: () -> Unit,
    onCategory: (InstallmentCategory) -> Unit,
    onAlreadyPaid: (Boolean) -> Unit,
    onInterestMode: (InterestMode) -> Unit,
    onInterest: (String) -> Unit,
    onInstallmentDigits: (String) -> Unit,
    onTenor: (String) -> Unit,
    onPaidCount: (String) -> Unit,
    rulesText: String = "",
    onPasteJson: () -> Unit = {},
) {
    val json = ui.inputMode == DebtInputMode.JSON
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
        onSave = onSave,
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
                        onSelect = onInputMode,
                    )
                }
            }

            if (json) {
                DebtJsonSection(
                    ui = ui,
                    rulesText = rulesText,
                    onCopyPrompt = onCopyPrompt,
                    onPasteJson = onPasteJson,
                    onJsonText = onJsonText,
                )
            } else {
                DebtFormFields(
                    ui = ui,
                    creditors = creditors,
                    onInstallment = onInstallment,
                    onTitle = onTitle,
                    onCreditor = onCreditor,
                    onDescription = onDescription,
                    onAmount = onAmount,
                    onUrgency = onUrgency,
                    onOpenDate = onOpenDate,
                    onCategory = onCategory,
                    onAlreadyPaid = onAlreadyPaid,
                    onInterestMode = onInterestMode,
                    onInterest = onInterest,
                    onInstallmentDigits = onInstallmentDigits,
                    onTenor = onTenor,
                    onPaidCount = onPaidCount,
                )
            }
    }

    if (ui.pickingDate) {
        AppDatePickerDialog(
            initialMillis = ui.dueDate.toUtcPickerMillis(),
            confirmLabel = stringResource(R.string.hutang_pick_date),
            onConfirm = { onDate(utcPickerMillisToLocalDate(it)) },
            onDismiss = onDismissDate,
        )
    }
}

@XenonScreenPreview
@Composable
private fun DebtFormContentPreview() {
    XenonTheme {
        DebtFormContent(
            ui = DebtFormUi(
                loaded = true,
                title = "Cicilan Laptop",
                creditor = "Tokopedia",
                amountDigits = "1500000",
                dueDate = LocalDate.of(2026, 12, 28),
            ),
            creditors = listOf("Tokopedia", "Budi"),
            onBack = {},
            onSave = {},
            onInputMode = {},
            onCopyPrompt = {},
            onJsonText = {},
            onInstallment = {},
            onTitle = {},
            onCreditor = {},
            onDescription = {},
            onAmount = {},
            onUrgency = {},
            onOpenDate = {},
            onDate = {},
            onDismissDate = {},
            onCategory = {},
            onAlreadyPaid = {},
            onInterestMode = {},
            onInterest = {},
            onInstallmentDigits = {},
            onTenor = {},
            onPaidCount = {},
        )
    }
}

@XenonScreenPreview
@Composable
private fun DebtFormJsonPreview() {
    val sampleJson = """{"hutang":[{"jenis":"cicilan","judul":"Tagihan Akulaku","kreditur":"Akulaku","kategori":"BNPL","jadwal":[{"jatuh_tempo":"2027-01-01","jumlah":1061075},{"jatuh_tempo":"2027-02-01","jumlah":820000}]}]}"""
    val parsed = (com.andreas.xenon.domain.usecase.debt.DebtJsonImport.parse(sampleJson) as? com.andreas.xenon.domain.usecase.debt.DebtJsonImport.ParseResult.Ok)?.items.orEmpty()
    XenonTheme {
        DebtFormContent(
            ui = DebtFormUi(
                loaded = true,
                inputMode = DebtInputMode.JSON,
                today = LocalDate.of(2026, 12, 23),
                jsonText = sampleJson,
                jsonItems = parsed,
            ),
            creditors = emptyList(),
            rulesText = stringResource(R.string.hutang_json_prompt, "2026-12-23"),
            onBack = {},
            onSave = {},
            onInputMode = {},
            onCopyPrompt = {},
            onPasteJson = {},
            onJsonText = {},
            onInstallment = {},
            onTitle = {},
            onCreditor = {},
            onDescription = {},
            onAmount = {},
            onUrgency = {},
            onOpenDate = {},
            onDate = {},
            onDismissDate = {},
            onCategory = {},
            onAlreadyPaid = {},
            onInterestMode = {},
            onInterest = {},
            onInstallmentDigits = {},
            onTenor = {},
            onPaidCount = {},
        )
    }
}

