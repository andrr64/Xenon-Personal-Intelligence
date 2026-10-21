@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.smartmoney.feature.settings

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.ui.labels.labelRes
import com.andreas.smartmoney.core.ui.components.ActionIcon
import com.andreas.smartmoney.core.ui.components.AppButton
import com.andreas.smartmoney.core.ui.components.AppTextField
import com.andreas.smartmoney.core.ui.components.BottomActionBar
import com.andreas.smartmoney.core.ui.components.ButtonSize
import com.andreas.smartmoney.core.ui.components.ButtonVariant
import com.andreas.smartmoney.core.ui.components.ConfirmDialog
import com.andreas.smartmoney.core.ui.components.DetailScaffold
import com.andreas.smartmoney.core.ui.components.ErrorBanner
import com.andreas.smartmoney.core.ui.components.InfoNote
import com.andreas.smartmoney.core.ui.components.NoteKind
import com.andreas.smartmoney.core.ui.components.SecretField
import com.andreas.smartmoney.core.ui.components.SectionCard
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.text.asString
import com.andreas.smartmoney.core.ui.theme.Spacing

@Composable
fun CredentialFormScreen(vm: CredentialFormViewModel, onBack: () -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }
    LaunchedEffect(ui.done) { if (ui.done) onBack() }
    val providerLabel = stringResource(ui.provider.labelRes())

    DetailScaffold(
        title = stringResource(if (ui.isEdit) R.string.ai_form_title_edit else R.string.ai_form_title_add),
        onBack = onBack,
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
        bottomBar = {
            BottomActionBar {
                ui.error?.let { ErrorBanner(it.asString()) }
                AppButton(stringResource(R.string.common_save), vm::save, modifier = Modifier.fillMaxWidth())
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
            SectionCard(
                title = providerLabel,
                subtitle = stringResource(R.string.ai_form_provider_subtitle),
                icon = Icons.Rounded.SmartToy,
                tone = Tone.Rose,
            ) {
                AppTextField(
                    value = ui.label,
                    onValueChange = vm::onLabel,
                    label = stringResource(R.string.ai_form_label),
                    placeholder = stringResource(R.string.ai_form_label_placeholder),
                )
                SecretField(value = ui.apiKey, onValueChange = vm::onKey, label = stringResource(R.string.common_api_key))
                AppTextField(
                    value = ui.baseUrl,
                    onValueChange = vm::onBaseUrl,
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
                    Switch(checked = ui.enabled, onCheckedChange = vm::onEnabled)
                }
            }
            AppButton(
                stringResource(R.string.ai_test_connection),
                if (ui.isEdit) vm::testSaved else vm::testUnsaved,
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
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.ai_delete_title),
            text = stringResource(R.string.ai_delete_message),
            confirmLabel = stringResource(R.string.common_delete),
            onConfirm = {
                confirmDelete = false
                vm.delete()
            },
            onDismiss = { confirmDelete = false },
            destructive = true,
        )
    }
}

/** Host tujuan untuk ditampilkan sebelum menyimpan (dokumen 05 §5). */
private fun hostOf(url: String): String = url.trim().removePrefix("https://").substringBefore('/')
