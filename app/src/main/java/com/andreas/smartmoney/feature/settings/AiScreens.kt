@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.smartmoney.feature.settings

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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import com.andreas.smartmoney.core.ui.components.FlatCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.material3.AlertDialog
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.ui.components.ConfirmDialog
import com.andreas.smartmoney.core.ui.components.Dropdown
import com.andreas.smartmoney.core.ui.components.SectionLabel
import com.andreas.smartmoney.di.UnlockedScope
import com.andreas.smartmoney.domain.model.AiConfig
import com.andreas.smartmoney.domain.model.AiCredential
import com.andreas.smartmoney.domain.model.AiProviderId
import com.andreas.smartmoney.domain.model.CredentialStatus
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import androidx.compose.material.icons.automirrored.rounded.ArrowBack as Back

class AiViewModel(private val scope: UnlockedScope) : ViewModel() {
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
            scope.ai.observeConfig().collect { config: AiConfig ->
                _ui.update { it.copy(provider = config.activeProvider, model = config.model.orEmpty()) }
            }
        }
        viewModelScope.launch {
            scope.ai.observeConfig()
                .map { it.activeProvider }
                .distinctUntilChanged()
                .flatMapLatest { scope.ai.observeCredentials(it) }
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
        viewModelScope.launch { scope.ai.setActiveProvider(target) }
    }

    fun cancelProvider() = _ui.update { it.copy(pendingProvider = null) }

    fun saveModel(model: String) {
        viewModelScope.launch {
            scope.ai.setModel(_ui.value.provider, model)
            _message.emit(SettingsMessage("Model disimpan"))
        }
    }

    fun loadModels() {
        val first = _ui.value.credentials.firstOrNull { it.enabled }
        if (first == null) {
            emit("Tambahkan API key dulu untuk mengambil daftar model")
            return
        }
        _ui.update { it.copy(loadingModels = true) }
        viewModelScope.launch {
            try {
                val models = scope.ai.listModels(_ui.value.provider, first.apiKey, first.baseUrl)
                _ui.update { it.copy(modelOptions = models, loadingModels = false) }
            } catch (e: UserMessageException) {
                _ui.update { it.copy(loadingModels = false) }
                _message.emit(SettingsMessage(e.message.orEmpty()))
            }
        }
    }

    fun delete(id: Long) {
        viewModelScope.launch { scope.ai.deleteCredential(id) }
    }

    fun setEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch { scope.ai.setEnabled(id, enabled) }
    }

    fun move(id: Long, up: Boolean) {
        viewModelScope.launch { scope.ai.move(id, up) }
    }

    fun test(id: Long) {
        _ui.update { it.copy(busyIds = it.busyIds + id) }
        viewModelScope.launch {
            try {
                val result = scope.ai.testCredential(id)
                _message.emit(SettingsMessage(result.message))
            } catch (e: UserMessageException) {
                _message.emit(SettingsMessage(e.message.orEmpty()))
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
                val text = try {
                    scope.ai.testCredential(id).message
                } catch (e: UserMessageException) {
                    e.message.orEmpty()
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
                _message.emit(SettingsMessage(scope.ai.poolCheck().message))
            } finally {
                _ui.update { it.copy(poolBusy = false) }
            }
        }
    }

    private fun emit(text: String) {
        viewModelScope.launch { _message.emit(SettingsMessage(text)) }
    }
}

@Composable
fun AiScreen(
    vm: AiViewModel,
    onBack: () -> Unit,
    onAddCredential: (AiProviderId) -> Unit,
    onEditCredential: (Long, AiProviderId) -> Unit,
) {
    val ui by vm.ui.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.message.collect { snackbar.showSnackbar(it.text) } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("AI") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali") } },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            FloatingActionButton(onClick = { onAddCredential(ui.provider) }) {
                Icon(Icons.Rounded.Add, contentDescription = "Tambah API key")
            }
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxWidth().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                FlatCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Dropdown(
                            label = "Penyedia aktif",
                            items = AiProviderId.entries,
                            selected = ui.provider,
                            itemLabel = { it.label },
                            onSelect = vm::requestProvider,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        ModelSection(ui, vm)
                    }
                }
            }
            item {
                Text(
                    "Key dicoba berurutan sesuai prioritas. Jika satu key kena limit, aplikasi memakai key berikutnya " +
                        "dari penyedia yang sama. Data tidak pernah dikirim ke penyedia lain.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = vm::testAll, enabled = ui.credentials.isNotEmpty(), modifier = Modifier.weight(1f)) {
                        Text("Tes semua")
                    }
                    Button(onClick = vm::poolCheck, enabled = !ui.poolBusy && ui.credentials.isNotEmpty(), modifier = Modifier.weight(1f)) {
                        Text(if (ui.poolBusy) "Menguji..." else "Uji pool")
                    }
                }
            }
            item { SectionLabel("API key ${ui.provider.label}", Modifier.padding(horizontal = 4.dp)) }
            if (ui.credentials.isEmpty()) {
                item {
                    Text("Belum ada API key untuk penyedia ini. Tekan + untuk menambah.", color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            title = "Ganti penyedia AI?",
            text = "Mulai sekarang data AI dikirim ke ${next.label}. Key milik penyedia lain tidak dihapus.",
            confirmLabel = "Ganti",
            onConfirm = vm::confirmProvider,
            onDismiss = vm::cancelProvider,
        )
    }
}

@Composable
private fun ModelSection(ui: AiViewModel.Ui, vm: AiViewModel) {
    var text by remember(ui.model) { mutableStateOf(ui.model) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (ui.modelOptions.isNotEmpty()) {
            Dropdown(
                label = "Pilih model",
                items = ui.modelOptions,
                selected = ui.modelOptions.firstOrNull { it == ui.model },
                itemLabel = { it },
                onSelect = { vm.saveModel(it) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("Model") },
            singleLine = true,
            supportingText = { Text("Model yang dipakai untuk uji koneksi dan permintaan.") },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { vm.saveModel(text) }, enabled = text.isNotBlank() && text != ui.model) { Text("Simpan model") }
            TextButton(onClick = vm::loadModels, enabled = !ui.loadingModels) {
                Text(if (ui.loadingModels) "Mengambil..." else "Ambil daftar model")
            }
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
    FlatCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(credential.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(maskKey(credential.apiKey), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    credential.baseUrl?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                Switch(checked = credential.enabled, onCheckedChange = onToggle)
            }
            Text(
                statusLabel(credential) + (credential.lastError?.let { " · terakhir: ${it.lowercase()}" } ?: ""),
                style = MaterialTheme.typography.bodySmall,
                color = if (credential.lastError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onTest, enabled = !busy) { Text(if (busy) "Menguji..." else "Tes") }
                IconButton(onClick = onEdit) { Icon(Icons.Rounded.Edit, contentDescription = "Ubah") }
                IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Rounded.Delete, contentDescription = "Hapus") }
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End) {
                    IconButton(onClick = onUp) { Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Naikkan prioritas") }
                    IconButton(onClick = onDown) { Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Turunkan prioritas") }
                }
            }
        }
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = "Hapus API key?",
            text = "Key \"${credential.label}\" akan dihapus dari aplikasi.",
            confirmLabel = "Hapus",
            onConfirm = {
                confirmDelete = false
                onDelete()
            },
            onDismiss = { confirmDelete = false },
            destructive = true,
        )
    }
}

private fun statusLabel(credential: AiCredential): String = when {
    !credential.enabled -> "Nonaktif"
    credential.status == CredentialStatus.COOLING_DOWN && credential.cooldownUntil != null -> "Cooldown"
    else -> credential.status.label
}

/** Tampilan key tersamar: beberapa karakter awal dan empat karakter akhir (dokumen 05 §10). */
internal fun maskKey(key: String): String =
    if (key.length <= 8) "••••" else key.take(3) + "…" + key.takeLast(4)

class CredentialFormViewModel(
    private val scope: UnlockedScope,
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
        val error: String? = null,
        val testMessage: String? = null,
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
                val existing = scope.ai.observeCredentials(_ui.value.provider).first().firstOrNull { it.id == credentialId }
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
    fun onKey(v: String) = _ui.update { it.copy(apiKey = v, error = null, testMessage = null) }
    fun onBaseUrl(v: String) = _ui.update { it.copy(baseUrl = v, error = null, testMessage = null) }
    fun onEnabled(v: Boolean) = _ui.update { it.copy(enabled = v) }
    fun toggleShowKey() = _ui.update { it.copy(showKey = !it.showKey) }

    /** Tes sebelum disimpan: cukup memeriksa daftar model dengan key yang sedang diisi. */
    fun testUnsaved() {
        val state = _ui.value
        _ui.update { it.copy(testing = true, testMessage = null) }
        viewModelScope.launch {
            val message = try {
                val models = scope.ai.listModels(state.provider, state.apiKey, state.baseUrl.ifBlank { null })
                "Terhubung · ${models.size} model tersedia"
            } catch (e: UserMessageException) {
                e.message.orEmpty()
            }
            _ui.update { it.copy(testing = false, testMessage = message) }
        }
    }

    fun testSaved() {
        val id = credentialId ?: return
        _ui.update { it.copy(testing = true, testMessage = null) }
        viewModelScope.launch {
            val message = try {
                scope.ai.testCredential(id).message
            } catch (e: UserMessageException) {
                e.message.orEmpty()
            }
            _ui.update { it.copy(testing = false, testMessage = message) }
        }
    }

    fun save() {
        val state = _ui.value
        viewModelScope.launch {
            try {
                scope.ai.saveCredential(
                    id = credentialId,
                    provider = state.provider,
                    label = state.label,
                    apiKey = state.apiKey,
                    baseUrl = state.baseUrl.ifBlank { null },
                    enabled = state.enabled,
                )
                _ui.update { it.copy(done = true) }
            } catch (e: UserMessageException) {
                _ui.update { it.copy(error = e.message) }
            }
        }
    }

    fun delete() {
        val id = credentialId ?: return
        viewModelScope.launch {
            scope.ai.deleteCredential(id)
            _ui.update { it.copy(done = true) }
        }
    }
}

@Composable
fun CredentialFormScreen(vm: CredentialFormViewModel, onBack: () -> Unit) {
    val ui by vm.ui.collectAsState()
    var confirmDelete by remember { mutableStateOf(false) }
    LaunchedEffect(ui.done) { if (ui.done) onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (ui.isEdit) "Ubah API key" else "API key baru") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali") } },
                actions = {
                    if (ui.isEdit) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Rounded.Delete, contentDescription = "Hapus") }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxWidth().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            FlatCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Penyedia: ${ui.provider.label}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(
                        value = ui.label,
                        onValueChange = vm::onLabel,
                        label = { Text("Label") },
                        placeholder = { Text("Misalnya: Akun pribadi") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = ui.apiKey,
                        onValueChange = vm::onKey,
                        label = { Text("API key") },
                        singleLine = true,
                        visualTransformation = if (ui.showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(onClick = vm::toggleShowKey) {
                                Icon(
                                    if (ui.showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (ui.showKey) "Sembunyikan" else "Tampilkan",
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = ui.baseUrl,
                        onValueChange = vm::onBaseUrl,
                        label = { Text("Base URL (opsional)") },
                        placeholder = { Text("https://…") },
                        supportingText = {
                            Text(
                                if (ui.baseUrl.isBlank()) "Kosong = alamat resmi penyedia." else "Key ini akan dikirim ke ${hostOf(ui.baseUrl)}",
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Aktif", modifier = Modifier.weight(1f))
                        Switch(checked = ui.enabled, onCheckedChange = vm::onEnabled)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = if (ui.isEdit) vm::testSaved else vm::testUnsaved,
                    enabled = !ui.testing && ui.apiKey.isNotBlank(),
                    modifier = Modifier.weight(1f),
                ) { Text(if (ui.testing) "Menguji..." else "Tes koneksi") }
            }
            ui.testMessage?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            ui.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Button(onClick = vm::save, modifier = Modifier.fillMaxWidth()) { Text("Simpan") }
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "Hapus API key?",
            text = "Key ini akan dihapus dari aplikasi.",
            confirmLabel = "Hapus",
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
