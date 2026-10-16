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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.core.ui.text.resolve
import com.andreas.smartmoney.R
import com.andreas.smartmoney.domain.repository.AiRepository
import com.andreas.smartmoney.core.ui.labels.labelRes
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.ui.components.ActionIcon
import com.andreas.smartmoney.core.ui.components.AddFab
import com.andreas.smartmoney.core.ui.components.AppButton
import com.andreas.smartmoney.core.ui.components.AppCard
import com.andreas.smartmoney.core.ui.components.AppTextField
import com.andreas.smartmoney.core.ui.components.BottomActionBar
import com.andreas.smartmoney.core.ui.components.ButtonSize
import com.andreas.smartmoney.core.ui.components.ButtonVariant
import com.andreas.smartmoney.core.ui.components.ConfirmDialog
import com.andreas.smartmoney.core.ui.components.DetailScaffold
import com.andreas.smartmoney.core.ui.components.Dropdown
import com.andreas.smartmoney.core.ui.components.EmptyAction
import com.andreas.smartmoney.core.ui.components.EmptyHint
import com.andreas.smartmoney.core.ui.components.ErrorBanner
import com.andreas.smartmoney.core.ui.components.IconBadge
import com.andreas.smartmoney.core.ui.components.InfoNote
import com.andreas.smartmoney.core.ui.components.ListRow
import com.andreas.smartmoney.core.ui.components.NoteKind
import com.andreas.smartmoney.core.ui.components.SecretField
import com.andreas.smartmoney.core.ui.components.SectionCard
import com.andreas.smartmoney.core.ui.components.SectionLabel
import com.andreas.smartmoney.core.ui.components.StatusPill
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.text.UiText
import com.andreas.smartmoney.core.ui.text.asString
import com.andreas.smartmoney.core.ui.text.toUiText
import com.andreas.smartmoney.core.ui.text.uiText
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.domain.model.AiConfig
import com.andreas.smartmoney.domain.model.AiCredential
import com.andreas.smartmoney.domain.model.AiProviderId
import com.andreas.smartmoney.domain.model.CredentialStatus
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AiViewModel(private val ai: AiRepository) : ViewModel() {
    data class Ui(
        val provider: AiProviderId = AiProviderId.OPENAI,
        val model: String = "",
        val modelOptions: List<String> = emptyList(),
        val credentials: List<AiCredential> = emptyList(),
        val busyIds: Set<Long> = emptySet(),
        val poolBusy: Boolean = false,
        val loadingModels: Boolean = false,
        val pendingProvider: AiProviderId? = null,
    )

    private val _ui = MutableStateFlow(Ui())
    val ui: kotlinx.coroutines.flow.StateFlow<Ui> = _ui

    private val _message = MutableSharedFlow<SettingsMessage>(extraBufferCapacity = 8)
    val message: SharedFlow<SettingsMessage> = _message.asSharedFlow()

    init {
        viewModelScope.launch {
            ai.observeConfig().collect { config: AiConfig ->
                _ui.update { it.copy(provider = config.activeProvider, model = config.model.orEmpty()) }
            }
        }
        viewModelScope.launch {
            ai.observeConfig()
                .map { it.activeProvider }
                .distinctUntilChanged()
                .flatMapLatest { ai.observeCredentials(it) }
                .collect { list -> _ui.update { it.copy(credentials = list) } }
        }
    }

    fun requestProvider(provider: AiProviderId) {
        if (provider == _ui.value.provider) return
        _ui.update { it.copy(pendingProvider = provider) }
    }

    fun confirmProvider() {
        val target = _ui.value.pendingProvider ?: return
        _ui.update { it.copy(pendingProvider = null, modelOptions = emptyList()) }
        viewModelScope.launch { ai.setActiveProvider(target) }
    }

    fun cancelProvider() = _ui.update { it.copy(pendingProvider = null) }

    fun saveModel(model: String) {
        viewModelScope.launch {
            ai.setModel(_ui.value.provider, model)
            _message.emit(SettingsMessage(uiText(R.string.ai_msg_model_saved)))
        }
    }

    fun loadModels() {
        val first = _ui.value.credentials.firstOrNull { it.enabled }
        if (first == null) {
            emit(uiText(R.string.ai_msg_add_key_first))
            return
        }
        _ui.update { it.copy(loadingModels = true) }
        viewModelScope.launch {
            try {
                val models = ai.listModels(_ui.value.provider, first.apiKey, first.baseUrl)
                _ui.update { it.copy(modelOptions = models, loadingModels = false) }
            } catch (e: UserMessageException) {
                _ui.update { it.copy(loadingModels = false) }
                _message.emit(SettingsMessage(e.toUiText()))
            }
        }
    }

    fun delete(id: Long) {
        viewModelScope.launch { ai.deleteCredential(id) }
    }

    fun setEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch { ai.setEnabled(id, enabled) }
    }

    fun move(id: Long, up: Boolean) {
        viewModelScope.launch { ai.move(id, up) }
    }

    fun test(id: Long) {
        _ui.update { it.copy(busyIds = it.busyIds + id) }
        viewModelScope.launch {
            try {
                val result = ai.testCredential(id)
                _message.emit(SettingsMessage(result.message.toUiText()))
            } catch (e: UserMessageException) {
                _message.emit(SettingsMessage(e.toUiText()))
            } finally {
                _ui.update { it.copy(busyIds = it.busyIds - id) }
            }
        }
    }

    fun testAll() {
        val ids = _ui.value.credentials.map { it.id }
        viewModelScope.launch {
            for (id in ids) {
                _ui.update { it.copy(busyIds = it.busyIds + id) }
                val text: UiText = try {
                    ai.testCredential(id).message.toUiText()
                } catch (e: UserMessageException) {
                    e.toUiText()
                }
                _ui.update { it.copy(busyIds = it.busyIds - id) }
                _message.emit(SettingsMessage(text))
            }
        }
    }

    /** Uji pool: failover berjalan, dan hasilnya menunjukkan key mana yang dipakai. */
    fun poolCheck() {
        _ui.update { it.copy(poolBusy = true) }
        viewModelScope.launch {
            try {
                _message.emit(SettingsMessage(ai.poolCheck().message.toUiText()))
            } finally {
                _ui.update { it.copy(poolBusy = false) }
            }
        }
    }

    private fun emit(text: UiText) {
        viewModelScope.launch { _message.emit(SettingsMessage(text)) }
    }
}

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
                    credential.baseUrl?.let { StatusPill(it, Modifier.weight(1f, fill = false), tone = Tone.Lavender) }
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

class CredentialFormViewModel(
    private val ai: AiRepository,
    private val credentialId: Long?,
    providerName: String,
) : ViewModel() {
    data class Ui(
        val provider: AiProviderId,
        val label: String = "",
        val apiKey: String = "",
        val baseUrl: String = "",
        val enabled: Boolean = true,
        val isEdit: Boolean = false,
        val showKey: Boolean = false,
        val error: UiText? = null,
        val testMessage: UiText? = null,
        /** Hasil tes terakhir: true berhasil, false gagal, null belum dites. */
        val testOk: Boolean? = null,
        val testing: Boolean = false,
        val done: Boolean = false,
    )

    private val _ui = MutableStateFlow(
        Ui(provider = AiProviderId.valueOf(providerName), isEdit = credentialId != null),
    )
    val ui: kotlinx.coroutines.flow.StateFlow<Ui> = _ui

    init {
        if (credentialId != null) {
            viewModelScope.launch {
                val existing = ai.observeCredentials(_ui.value.provider).first().firstOrNull { it.id == credentialId }
                if (existing != null) {
                    _ui.update {
                        it.copy(
                            label = existing.label,
                            apiKey = existing.apiKey,
                            baseUrl = existing.baseUrl.orEmpty(),
                            enabled = existing.enabled,
                        )
                    }
                }
            }
        }
    }

    fun onLabel(v: String) = _ui.update { it.copy(label = v, error = null) }
    fun onKey(v: String) = _ui.update { it.copy(apiKey = v, error = null, testMessage = null, testOk = null) }
    fun onBaseUrl(v: String) = _ui.update { it.copy(baseUrl = v, error = null, testMessage = null, testOk = null) }
    fun onEnabled(v: Boolean) = _ui.update { it.copy(enabled = v) }
    fun toggleShowKey() = _ui.update { it.copy(showKey = !it.showKey) }

    /** Tes sebelum disimpan: cukup memeriksa daftar model dengan key yang sedang diisi. */
    fun testUnsaved() {
        val state = _ui.value
        _ui.update { it.copy(testing = true, testMessage = null, testOk = null) }
        viewModelScope.launch {
            val (ok, message) = try {
                val models = ai.listModels(state.provider, state.apiKey, state.baseUrl.ifBlank { null })
                true to uiText(R.string.ai_test_models_ok, models.size)
            } catch (e: UserMessageException) {
                false to e.toUiText()
            }
            _ui.update { it.copy(testing = false, testMessage = message, testOk = ok) }
        }
    }

    fun testSaved() {
        val id = credentialId ?: return
        _ui.update { it.copy(testing = true, testMessage = null, testOk = null) }
        viewModelScope.launch {
            val (ok, message) = try {
                val result = ai.testCredential(id)
                result.ok to result.message.toUiText()
            } catch (e: UserMessageException) {
                false to e.toUiText()
            }
            _ui.update { it.copy(testing = false, testMessage = message, testOk = ok) }
        }
    }

    fun save() {
        val state = _ui.value
        viewModelScope.launch {
            try {
                ai.saveCredential(
                    id = credentialId,
                    provider = state.provider,
                    label = state.label,
                    apiKey = state.apiKey,
                    baseUrl = state.baseUrl.ifBlank { null },
                    enabled = state.enabled,
                )
                _ui.update { it.copy(done = true) }
            } catch (e: UserMessageException) {
                _ui.update { it.copy(error = e.toUiText()) }
            }
        }
    }

    fun delete() {
        val id = credentialId ?: return
        viewModelScope.launch {
            ai.deleteCredential(id)
            _ui.update { it.copy(done = true) }
        }
    }
}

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
