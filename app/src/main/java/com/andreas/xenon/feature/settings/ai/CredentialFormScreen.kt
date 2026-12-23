@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.xenon.feature.settings.ai

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.andreas.xenon.R
import com.andreas.xenon.core.ui.labels.labelRes
import com.andreas.xenon.core.ui.components.input.ActionIcon
import com.andreas.xenon.core.ui.components.input.AppButton
import com.andreas.xenon.core.ui.components.input.AppTextField
import com.andreas.xenon.core.ui.components.input.ButtonSize
import com.andreas.xenon.core.ui.components.input.ButtonVariant
import com.andreas.xenon.core.ui.components.feedback.ConfirmDialog
import com.andreas.xenon.core.ui.components.layout.FormScaffold
import com.andreas.xenon.core.ui.components.feedback.InfoNote
import com.andreas.xenon.core.ui.components.feedback.NoteKind
import com.andreas.xenon.core.ui.components.input.SecretField
import com.andreas.xenon.core.ui.components.layout.SectionCard
import com.andreas.xenon.core.ui.components.feedback.Tone
import com.andreas.xenon.core.ui.preview.XenonScreenPreview
import com.andreas.xenon.core.ui.text.asString
import com.andreas.xenon.core.ui.theme.XenonTheme
import com.andreas.xenon.domain.model.AiProviderId

@Composable
fun CredentialFormScreen(vm: CredentialFormViewModel, onBack: () -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    LaunchedEffect(ui.done) { if (ui.done) onBack() }
    CredentialFormContent(
        ui = ui,
        onBack = onBack,
        onSave = vm::save,
        onLabel = vm::onLabel,
        onKey = vm::onKey,
        onBaseUrl = vm::onBaseUrl,
        onEnabled = vm::onEnabled,
        onTest = if (ui.isEdit) vm::testSaved else vm::testUnsaved,
        onDelete = vm::delete,
    )
}

@Composable
internal fun CredentialFormContent(
    ui: CredentialFormViewModel.Ui,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onLabel: (String) -> Unit,
    onKey: (String) -> Unit,
    onBaseUrl: (String) -> Unit,
    onEnabled: (Boolean) -> Unit,
    onTest: () -> Unit,
    onDelete: () -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    val providerLabel = stringResource(ui.provider.labelRes())

    FormScaffold(
        title = stringResource(if (ui.isEdit) R.string.ai_form_title_edit else R.string.ai_form_title_add),
        onBack = onBack,
        saveLabel = stringResource(R.string.common_save),
        onSave = onSave,
        busy = false,
        error = ui.error,
        actions = {
            if (ui.isEdit) {
                ActionIcon(
                    Icons.Rounded.Delete,
                    stringResource(R.string.ai_delete_title),
                    { confirmDelete = true },
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        },
    ) {
            SectionCard(
                title = providerLabel,
                subtitle = stringResource(R.string.ai_form_provider_subtitle),
                icon = Icons.Rounded.SmartToy,
                tone = Tone.Rose,
            ) {
                AppTextField(
                    value = ui.label,
                    onValueChange = onLabel,
                    label = stringResource(R.string.ai_form_label),
                    placeholder = stringResource(R.string.ai_form_label_placeholder),
                )
                SecretField(value = ui.apiKey, onValueChange = onKey, label = stringResource(R.string.common_api_key))
                AppTextField(
                    value = ui.baseUrl,
                    onValueChange = onBaseUrl,
                    label = stringResource(R.string.ai_form_base_url),
                    placeholder = stringResource(R.string.ai_form_base_url_placeholder),
                    leadingIcon = Icons.Rounded.Link,
                    supportingText = if (ui.baseUrl.isBlank()) {
                        stringResource(R.string.ai_form_base_url_default)
                    } else {
                        stringResource(R.string.ai_form_base_url_host, hostOf(ui.baseUrl))
                    },
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.ai_form_enabled_title), style = MaterialTheme.typography.titleSmall)
                        Text(
                            stringResource(R.string.ai_form_enabled_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = ui.enabled, onCheckedChange = onEnabled)
                }
            }
            AppButton(
                stringResource(R.string.ai_test_connection),
                onTest,
                enabled = ui.apiKey.isNotBlank(),
                loading = ui.testing,
                variant = ButtonVariant.Outline,
                size = ButtonSize.Medium,
                icon = Icons.Rounded.NetworkCheck,
                modifier = Modifier.fillMaxWidth(),
            )
            ui.testMessage?.let { message ->
                InfoNote(message.asString(), kind = if (ui.testOk == true) NoteKind.Success else NoteKind.Error)
            }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.ai_delete_title),
            text = stringResource(R.string.ai_delete_message),
            confirmLabel = stringResource(R.string.common_delete),
            onConfirm = {
                confirmDelete = false
                onDelete()
            },
            onDismiss = { confirmDelete = false },
            destructive = true,
        )
    }
}

/** Host tujuan untuk ditampilkan sebelum menyimpan (dokumen 05 §5). */
private fun hostOf(url: String): String = url.trim().removePrefix("https://").substringBefore('/')

@XenonScreenPreview
@Composable
private fun CredentialFormContentPreview() {
    XenonTheme {
        CredentialFormContent(
            ui = CredentialFormViewModel.Ui(
                provider = AiProviderId.GEMINI,
                label = "Key Utama",
                apiKey = "AIzaSyExampleKey1234",
            ),
            onBack = {},
            onSave = {},
            onLabel = {},
            onKey = {},
            onBaseUrl = {},
            onEnabled = {},
            onTest = {},
            onDelete = {},
        )
    }
}
