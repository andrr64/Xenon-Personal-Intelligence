@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.smartmoney.feature.settings

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.smartmoney.core.ui.components.BadgeRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.andreas.smartmoney.core.ui.text.resolve
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.ui.labels.labelRes
import com.andreas.smartmoney.core.ui.components.ActionIcon
import com.andreas.smartmoney.core.ui.components.AddFab
import com.andreas.smartmoney.core.ui.components.AppButton
import com.andreas.smartmoney.core.ui.components.AppCard
import com.andreas.smartmoney.core.ui.components.AppTextField
import com.andreas.smartmoney.core.ui.components.ButtonSize
import com.andreas.smartmoney.core.ui.components.ButtonVariant
import com.andreas.smartmoney.core.ui.components.ConfirmDialog
import com.andreas.smartmoney.core.ui.components.DetailScaffold
import com.andreas.smartmoney.core.ui.components.Dropdown
import com.andreas.smartmoney.core.ui.components.EmptyAction
import com.andreas.smartmoney.core.ui.components.EmptyHint
import com.andreas.smartmoney.core.ui.components.IconBadge
import com.andreas.smartmoney.core.ui.components.InfoNote
import com.andreas.smartmoney.core.ui.components.ListRow
import com.andreas.smartmoney.core.ui.components.NoteKind
import com.andreas.smartmoney.core.ui.components.SectionCard
import com.andreas.smartmoney.core.ui.components.SectionLabel
import com.andreas.smartmoney.core.ui.components.StatusPill
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.text.asString
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.domain.model.AiCredential
import com.andreas.smartmoney.domain.model.AiProviderId
import com.andreas.smartmoney.domain.model.CredentialStatus

/** Versi non-Composable dari asString(), dipakai untuk snackbar yang dikirim dari coroutine. */
@Composable
fun AiScreen(
    vm: AiViewModel,
    onBack: () -> Unit,
    onAddCredential: (AiProviderId) -> Unit,
    onEditCredential: (Long, AiProviderId) -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    LaunchedEffect(Unit) { vm.message.collect { snackbar.showSnackbar(it.text.resolve(context)) } }
    val providerLabels = AiProviderId.entries.associateWith { stringResource(it.labelRes()) }
    val providerLabel = providerLabels.getValue(ui.provider)

    DetailScaffold(
        title = stringResource(R.string.ai_title),
        onBack = onBack,
        snackbar = snackbar,
        floatingActionButton = { AddFab(stringResource(R.string.common_api_key), { onAddCredential(ui.provider) }) },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxWidth().padding(padding),
            contentPadding = PaddingValues(start = Spacing.gutter, end = Spacing.gutter, top = Spacing.sm, bottom = Spacing.fabClearance),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            item {
                SectionCard(
                    title = stringResource(R.string.ai_provider_section_title),
                    subtitle = stringResource(R.string.ai_provider_section_subtitle),
                    icon = Icons.Rounded.SmartToy,
                    tone = Tone.Rose,
                ) {
                    Dropdown(
                        label = stringResource(R.string.ai_provider_label),
                        items = AiProviderId.entries,
                        selected = ui.provider,
                        itemLabel = { providerLabels.getValue(it) },
                        onSelect = vm::requestProvider,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ModelSection(ui, vm)
                }
            }
            item {
                InfoNote(stringResource(R.string.ai_info_key_order))
            }
            item {
                SectionLabel(stringResource(R.string.ai_credentials_section, providerLabel), Modifier.padding(horizontal = Spacing.xs)) {
                    if (ui.credentials.isNotEmpty()) {
                        StatusPill(stringResource(R.string.ai_status_active_count, ui.credentials.count { it.enabled }), tone = Tone.Mint)
                    }
                }
            }
            if (ui.credentials.isEmpty()) {
                item {
                    EmptyHint(
                        title = stringResource(R.string.ai_empty_title),
                        message = stringResource(R.string.ai_empty_message, providerLabel),
                        icon = Icons.Rounded.Key,
                        tone = Tone.Rose,
                        action = EmptyAction(stringResource(R.string.ai_empty_action), { onAddCredential(ui.provider) }, Icons.Rounded.Add),
                    )
                }
            } else {
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        AppButton(
                            stringResource(R.string.ai_test_all),
                            vm::testAll,
                            variant = ButtonVariant.Outline,
                            size = ButtonSize.Medium,
                            icon = Icons.Rounded.NetworkCheck,
                            modifier = Modifier.weight(1f),
                        )
                        AppButton(
                            stringResource(R.string.ai_pool_check),
                            vm::poolCheck,
                            loading = ui.poolBusy,
                            variant = ButtonVariant.Tonal,
                            size = ButtonSize.Medium,
                            icon = Icons.Rounded.PlayArrow,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            items(ui.credentials, key = { it.id }) { credential ->
                CredentialCard(
                    credential = credential,
                    busy = credential.id in ui.busyIds,
                    onTest = { vm.test(credential.id) },
                    onEdit = { onEditCredential(credential.id, credential.provider) },
                    onDelete = { vm.delete(credential.id) },
                    onToggle = { vm.setEnabled(credential.id, it) },
                    onUp = { vm.move(credential.id, up = true) },
                    onDown = { vm.move(credential.id, up = false) },
                )
            }
        }
    }

    ui.pendingProvider?.let { next ->
        ConfirmDialog(
            title = stringResource(R.string.ai_provider_change_title),
            text = stringResource(R.string.ai_provider_change_message, stringResource(next.labelRes())),
            confirmLabel = stringResource(R.string.ai_provider_change_confirm),
            icon = Icons.Rounded.SwapHoriz,
            onConfirm = vm::confirmProvider,
            onDismiss = vm::cancelProvider,
        )
    }
}

@Composable
private fun ModelSection(ui: AiViewModel.Ui, vm: AiViewModel) {
    var text by remember(ui.model) { mutableStateOf(ui.model) }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        if (ui.modelOptions.isNotEmpty()) {
            Dropdown(
                label = stringResource(R.string.ai_model_pick),
                items = ui.modelOptions,
                selected = ui.modelOptions.firstOrNull { it == ui.model },
                itemLabel = { it },
                onSelect = { vm.saveModel(it) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        AppTextField(
            value = text,
            onValueChange = { text = it },
            label = stringResource(R.string.ai_model_label),
            supportingText = stringResource(R.string.ai_model_supporting),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            AppButton(
                stringResource(R.string.ai_model_save),
                { vm.saveModel(text) },
                enabled = text.isNotBlank() && text != ui.model,
                variant = ButtonVariant.Tonal,
                size = ButtonSize.Medium,
                icon = Icons.Rounded.Save,
                modifier = Modifier.weight(1f),
            )
            AppButton(
                stringResource(R.string.ai_model_fetch),
                vm::loadModels,
                loading = ui.loadingModels,
                variant = ButtonVariant.Outline,
                size = ButtonSize.Medium,
                icon = Icons.Rounded.CloudDownload,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun CredentialCard(
    credential: AiCredential,
    busy: Boolean,
    onTest: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onUp: () -> Unit,
    onDown: () -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    val (statusRes, statusTone) = status(credential)
    AppCard(contentPadding = PaddingValues(top = Spacing.sm, bottom = Spacing.md), spacing = Spacing.xs) {
        ListRow(
            title = credential.label,
            subtitleContent = {
                BadgeRow {
                    StatusPill(maskKey(credential.apiKey))
                    credential.baseUrl?.let { StatusPill(it, tone = Tone.Lavender) }
                }
            },
            leading = { IconBadge(Icons.Rounded.Key, statusTone) },
            trailing = { Switch(checked = credential.enabled, onCheckedChange = onToggle) },
        )
        Column(Modifier.padding(horizontal = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                StatusPill(stringResource(statusRes), tone = statusTone, dot = true)
            }
            credential.lastError?.let { InfoNote(stringResource(R.string.ai_last_error, it.lowercase()), kind = NoteKind.Error) }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                AppButton(
                    stringResource(R.string.ai_test),
                    onTest,
                    loading = busy,
                    variant = ButtonVariant.Tonal,
                    size = ButtonSize.Medium,
                    icon = Icons.Rounded.NetworkCheck,
                )
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End) {
                    ActionIcon(Icons.Rounded.KeyboardArrowUp, stringResource(R.string.ai_priority_up), onUp)
                    ActionIcon(Icons.Rounded.KeyboardArrowDown, stringResource(R.string.ai_priority_down), onDown)
                    ActionIcon(Icons.Rounded.Edit, stringResource(R.string.common_edit), onEdit)
                    ActionIcon(
                        Icons.Rounded.Delete,
                        stringResource(R.string.common_delete),
                        { confirmDelete = true },
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.ai_delete_title),
            text = stringResource(R.string.ai_delete_named_message, credential.label),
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

/** Label dan warna status key; nonaktif selalu netral. */
private fun status(credential: AiCredential): Pair<Int, Tone> = when {
    !credential.enabled -> R.string.ai_status_disabled to Tone.Neutral
    credential.status == CredentialStatus.COOLING_DOWN && credential.cooldownUntil != null -> R.string.ai_status_cooldown to Tone.Peach
    credential.status == CredentialStatus.ACTIVE -> credential.status.labelRes() to Tone.Mint
    credential.status == CredentialStatus.COOLING_DOWN -> credential.status.labelRes() to Tone.Peach
    else -> credential.status.labelRes() to Tone.Rose
}

/** Tampilan key tersamar: beberapa karakter awal dan empat karakter akhir (dokumen 05 §10). */
internal fun maskKey(key: String): String =
    if (key.length <= 8) "••••" else key.take(3) + "…" + key.takeLast(4)

