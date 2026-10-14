@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.smartmoney.feature.settings

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import com.andreas.smartmoney.core.ui.components.ToneIcon
import com.andreas.smartmoney.core.ui.components.Tone
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import com.andreas.smartmoney.core.ui.components.FlatCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.core.money.formatRupiah
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.time.DateFormat
import com.andreas.smartmoney.core.ui.components.ConfirmDialog
import com.andreas.smartmoney.di.UnlockedScope
import com.andreas.smartmoney.domain.model.BackupPreview
import com.andreas.smartmoney.domain.model.BackupSecretKind
import com.andreas.smartmoney.domain.model.OpenedBackup
import com.andreas.smartmoney.domain.repository.AppLock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material.icons.automirrored.rounded.ArrowBack as Back

class DataViewModel(private val scope: UnlockedScope, private val lock: AppLock) : ViewModel() {
    data class Ui(
        val lastBackupAt: Long? = null,
        val preview: BackupPreview? = null,
        val needsSecret: Boolean = false,
        val recoveryCode: String? = null,
        val busy: Boolean = false,
    )

    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui

    private val _message = MutableSharedFlow<SettingsMessage>(extraBufferCapacity = 8)
    val message: SharedFlow<SettingsMessage> = _message.asSharedFlow()

    /** Bytes berkas yang sudah siap disimpan, diambil sekali oleh layar. */
    private var pendingBackup: ByteArray? = null
    private var pendingFile: ByteArray? = null
    private var pendingOpened: OpenedBackup? = null

    init {
        refreshLastBackup()
    }

    private fun refreshLastBackup() {
        viewModelScope.launch {
            _ui.update { it.copy(lastBackupAt = scope.backup.lastBackupAt()) }
        }
    }

    fun newRecoveryCode(): String {
        val code = scope.backup.newRecoveryCode()
        _ui.update { it.copy(recoveryCode = code) }
        return code
    }

    fun normalizeCode(input: String): String? = scope.backup.normalizeRecoveryCode(input)

    /** Membuat berkas di memori. Layar memanggil penyimpanan setelah onReady. */
    fun createBackup(
        encrypt: Boolean,
        kind: BackupSecretKind?,
        secret: CharArray?,
        includeCredentials: Boolean,
        onReady: () -> Unit,
    ) {
        _ui.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                pendingBackup = scope.backup.createBackup(encrypt, secret, kind, includeCredentials)
                secret?.fill('\u0000')
                _ui.update { it.copy(busy = false, recoveryCode = null) }
                refreshLastBackup()
                onReady()
            } catch (e: UserMessageException) {
                _ui.update { it.copy(busy = false) }
                _message.emit(SettingsMessage(e.message.orEmpty()))
            }
        }
    }

    fun takePendingBackup(): ByteArray? = pendingBackup.also { pendingBackup = null }

    fun savedBackup() {
        viewModelScope.launch { _message.emit(SettingsMessage("Cadangan tersimpan")) }
    }

    fun onFileChosen(bytes: ByteArray) {
        pendingFile = bytes
        pendingOpened = null
        val encrypted = scope.backup.isEncrypted(bytes)
        _ui.update { it.copy(needsSecret = encrypted, preview = null) }
        if (!encrypted) openFile(null)
    }

    fun openFile(secret: CharArray?) {
        val bytes = pendingFile ?: return
        _ui.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                val opened = scope.backup.openBackup(bytes, secret)
                pendingOpened = opened
                _ui.update { it.copy(busy = false, needsSecret = false, preview = opened.preview) }
            } catch (e: UserMessageException) {
                _ui.update { it.copy(busy = false) }
                _message.emit(SettingsMessage(e.message.orEmpty()))
            } finally {
                secret?.fill('\u0000')
            }
        }
    }

    fun confirmRestore(includeCredentials: Boolean) {
        val opened = pendingOpened ?: return
        _ui.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                scope.backup.restore(opened, includeCredentials)
                pendingFile = null
                pendingOpened = null
                _ui.update { it.copy(busy = false, preview = null) }
                _message.emit(SettingsMessage("Data berhasil dipulihkan"))
            } catch (e: UserMessageException) {
                _ui.update { it.copy(busy = false) }
                _message.emit(SettingsMessage(e.message.orEmpty()))
            }
        }
    }

    fun cancelRestore() {
        pendingFile = null
        pendingOpened = null
        _ui.update { it.copy(preview = null, needsSecret = false) }
    }

    fun resetApp() {
        viewModelScope.launch { lock.resetApp() }
    }
}

@Composable
fun DataScreen(vm: DataViewModel, onBack: () -> Unit) {
    val ui by vm.ui.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val uiScope = rememberCoroutineScope()
    var stage by remember { mutableStateOf(BackupStage.NONE) }
    var encryptChoice by remember { mutableStateOf(true) }
    var kindChoice by remember { mutableStateOf(BackupSecretKind.RECOVERY_CODE) }
    var includeKeys by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var secretDialog by remember { mutableStateOf(false) }
    var restoreKeys by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { vm.message.collect { snackbar.showSnackbar(it.text) } }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri: Uri? ->
        val bytes = vm.takePendingBackup()
        if (uri != null && bytes != null) {
            uiScope.launch {
                withContext(Dispatchers.IO) { writeBytes(context, uri, bytes) }
                vm.savedBackup()
            }
        }
    }
    val openLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            uiScope.launch {
                val bytes = withContext(Dispatchers.IO) { readBytes(context, uri) }
                if (bytes != null) vm.onFileChosen(bytes)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Data") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali") } },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier.fillMaxWidth().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            FlatCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        ToneIcon(Icons.Rounded.Backup, Tone.Mint)
                        Column {
                            Text("Cadangan", style = MaterialTheme.typography.titleMedium)
                            Text(
                                ui.lastBackupAt?.let { "Terakhir: ${DateFormat.dayTime(it)}" } ?: "Belum pernah backup",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Text(
                        "Dibuat dari data yang sudah didekripsi, lalu dapat dienkripsi dengan kata sandi atau Kode Pemulihan. " +
                            "API key tidak disertakan kecuali kamu memilihnya.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(onClick = { stage = BackupStage.ASK_ENCRYPT }, enabled = !ui.busy, modifier = Modifier.fillMaxWidth()) {
                        Text("Buat cadangan")
                    }
                    OutlinedButton(
                        onClick = { openLauncher.launch(arrayOf("*/*")) },
                        enabled = !ui.busy,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Pulihkan dari cadangan") }
                }
            }

            FlatCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        ToneIcon(Icons.Rounded.DeleteForever, Tone.Rose)
                        Text("Atur ulang aplikasi", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "Menghapus semua data dan PIN dari ponsel ini. Tidak bisa dibatalkan. Pastikan sudah punya cadangan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(onClick = { confirmReset = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Atur ulang", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    // Alur pembuatan cadangan: tanya enkripsi, pilih rahasia, konfirmasi, lalu pilih lokasi simpan.
    when (stage) {
        BackupStage.NONE -> Unit
        BackupStage.ASK_ENCRYPT -> AlertDialog(
            onDismissRequest = { stage = BackupStage.NONE },
            title = { Text("Enkripsi cadangan?") },
            text = { Text("Cadangan terenkripsi aman disimpan di luar ponsel. Cadangan polos bisa dibaca siapa pun yang memegangnya.") },
            confirmButton = {
                TextButton(onClick = {
                    encryptChoice = true
                    stage = BackupStage.CHOOSE_SECRET
                }) { Text("Ya, enkripsi (disarankan)") }
            },
            dismissButton = {
                TextButton(onClick = {
                    encryptChoice = false
                    stage = BackupStage.PLAIN_WARNING
                }) { Text("Tanpa enkripsi") }
            },
        )
        BackupStage.CHOOSE_SECRET -> AlertDialog(
            onDismissRequest = { stage = BackupStage.NONE },
            title = { Text("Pilih rahasia cadangan") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Rahasia ini tidak disimpan aplikasi. Tanpanya cadangan tidak bisa dibuka siapa pun, termasuk kami.")
                    Button(onClick = {
                        kindChoice = BackupSecretKind.RECOVERY_CODE
                        vm.newRecoveryCode()
                        stage = BackupStage.RECOVERY
                    }, modifier = Modifier.fillMaxWidth()) { Text("Kode Pemulihan (disarankan)") }
                    OutlinedButton(onClick = {
                        kindChoice = BackupSecretKind.PASSWORD
                        stage = BackupStage.PASSWORD
                    }, modifier = Modifier.fillMaxWidth()) { Text("Kata sandi sendiri") }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { stage = BackupStage.NONE }) { Text("Batal") } },
        )
        BackupStage.RECOVERY -> RecoveryDialog(
            code = ui.recoveryCode.orEmpty(),
            includeKeys = includeKeys,
            onIncludeKeys = { includeKeys = it },
            onConfirm = {
                val secret = (ui.recoveryCode.orEmpty()).toCharArray()
                stage = BackupStage.NONE
                vm.createBackup(true, BackupSecretKind.RECOVERY_CODE, secret, includeKeys) {
                    saveLauncher.launch(backupFileName(encrypted = true))
                }
            },
            onDismiss = { stage = BackupStage.NONE },
        )
        BackupStage.PASSWORD -> PasswordDialog(
            includeKeys = includeKeys,
            onIncludeKeys = { includeKeys = it },
            onConfirm = { password ->
                stage = BackupStage.NONE
                vm.createBackup(true, BackupSecretKind.PASSWORD, password, includeKeys) {
                    saveLauncher.launch(backupFileName(encrypted = true))
                }
            },
            onDismiss = { stage = BackupStage.NONE },
        )
        BackupStage.PLAIN_WARNING -> AlertDialog(
            onDismissRequest = { stage = BackupStage.NONE },
            title = { Text("Cadangan tanpa enkripsi") },
            text = { Text("Berkas ini berisi seluruh data keuangan dan dapat dibaca siapa pun. API key tidak disertakan.") },
            confirmButton = {
                TextButton(onClick = {
                    stage = BackupStage.NONE
                    vm.createBackup(false, null, null, false) {
                        saveLauncher.launch(backupFileName(encrypted = false))
                    }
                }) { Text("Tetap buat") }
            },
            dismissButton = { TextButton(onClick = { stage = BackupStage.NONE }) { Text("Batal") } },
        )
    }
    if (ui.needsSecret) {
        SecretDialog(
            onConfirm = { secret ->
                restoreKeys = false
                vm.openFile(secret)
            },
            onDismiss = vm::cancelRestore,
        )
    }

    ui.preview?.let { preview ->
        AlertDialog(
            onDismissRequest = vm::cancelRestore,
            title = { Text("Pratinjau cadangan") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Dibuat: ${DateFormat.dayTime(preview.createdAt)}")
                    Text("Wallet: ${preview.walletCount} · Kategori: ${preview.categoryCount}")
                    Text("Transaksi: ${preview.transactionCount}")
                    preview.earliestMillis?.let { first ->
                        preview.latestMillis?.let { last ->
                            Text("Rentang: ${DateFormat.day(first)} – ${DateFormat.day(last)}")
                        }
                    }
                    Text("Total kekayaan: ${preview.netWorth.formatRupiah()}")
                    if (preview.encrypted && preview.credentialCount > 0) {
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Checkbox(checked = restoreKeys, onCheckedChange = { restoreKeys = it })
                            Text("Pulihkan ${preview.credentialCount} API key (nonaktif sampai diuji)")
                        }
                    }
                    Text(
                        "Semua data saat ini akan diganti. Disarankan membuat cadangan dulu.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.confirmRestore(restoreKeys) }) {
                    Text("Ganti semua data", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = vm::cancelRestore) { Text("Batal") } },
        )
    }

    if (confirmReset) {
        ConfirmDialog(
            title = "Atur ulang aplikasi?",
            text = "Semua data, wallet, transaksi, dan PIN di ponsel ini akan dihapus.",
            confirmLabel = "Atur ulang",
            onConfirm = {
                confirmReset = false
                vm.resetApp()
            },
            onDismiss = { confirmReset = false },
            destructive = true,
        )
    }
}

private enum class BackupStage { NONE, ASK_ENCRYPT, CHOOSE_SECRET, RECOVERY, PASSWORD, PLAIN_WARNING }

private fun backupFileName(encrypted: Boolean): String {
    val stamp = java.time.LocalDate.now().toString()
    return "smartmoney-$stamp." + if (encrypted) "smbk" else "json"
}

@Composable
private fun RecoveryDialog(
    code: String,
    includeKeys: Boolean,
    onIncludeKeys: (Boolean) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    var typed by remember { mutableStateOf("") }
    // Dua kelompok pertama, tanpa tanda hubung. Input dinormalkan agar huruf kecil dan spasi tetap diterima.
    val expected = code.split('-').take(2).joinToString("")
    val ok = typed.uppercase().filter { it.isLetterOrDigit() } == expected
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kode Pemulihan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(code, style = MaterialTheme.typography.titleMedium)
                Text("Simpan kode ini di tempat aman (pengelola kata sandi atau kertas). Kode tidak akan ditampilkan lagi.")
                Text("Untuk memastikan, ketik dua kelompok pertama:", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it },
                    label = { Text(expected) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(checked = includeKeys, onCheckedChange = onIncludeKeys)
                    Text("Sertakan API key")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = ok) { Text("Lanjut") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}

@Composable
private fun PasswordDialog(
    includeKeys: Boolean,
    onIncludeKeys: (Boolean) -> Unit,
    onConfirm: (CharArray) -> Unit,
    onDismiss: () -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    val valid = password.length >= 10 && !password.all { it.isDigit() } && password == repeat
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kata sandi cadangan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Minimal 10 karakter. Kata sandi angka saja tidak diterima.", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Kata sandi") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = repeat,
                    onValueChange = { repeat = it },
                    label = { Text("Ulangi kata sandi") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Password),
                    isError = repeat.isNotEmpty() && repeat != password,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(checked = includeKeys, onCheckedChange = onIncludeKeys)
                    Text("Sertakan API key")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(password.toCharArray()) }, enabled = valid) { Text("Lanjut") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}

@Composable
private fun SecretDialog(onConfirm: (CharArray) -> Unit, onDismiss: () -> Unit) {
    var secret by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Buka cadangan") },
        text = {
            OutlinedTextField(
                value = secret,
                onValueChange = { secret = it },
                label = { Text("Kata sandi atau Kode Pemulihan") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { TextButton(onClick = { onConfirm(secret.toCharArray()) }, enabled = secret.isNotBlank()) { Text("Buka") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}

private fun readBytes(context: Context, uri: Uri): ByteArray? =
    runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()

private fun writeBytes(context: Context, uri: Uri, bytes: ByteArray) {
    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
}
