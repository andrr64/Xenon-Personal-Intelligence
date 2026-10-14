@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.smartmoney.feature.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import com.andreas.smartmoney.domain.repository.BackupRepository
import com.andreas.smartmoney.domain.repository.BackupFileStore
import com.andreas.smartmoney.core.time.AppClock
import com.andreas.smartmoney.core.money.formatRupiah
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.time.DateFormat
import com.andreas.smartmoney.core.ui.components.AppButton
import com.andreas.smartmoney.core.ui.components.AppTextField
import com.andreas.smartmoney.core.ui.components.ButtonSize
import com.andreas.smartmoney.core.ui.components.ButtonVariant
import com.andreas.smartmoney.core.ui.components.CheckRow
import com.andreas.smartmoney.core.ui.components.ConfirmDialog
import com.andreas.smartmoney.core.ui.components.DetailScaffold
import com.andreas.smartmoney.core.ui.components.DialogText
import com.andreas.smartmoney.core.ui.components.InfoNote
import com.andreas.smartmoney.core.ui.components.KeyValueRow
import com.andreas.smartmoney.core.ui.components.NoteKind
import com.andreas.smartmoney.core.ui.components.SecretField
import com.andreas.smartmoney.core.ui.components.SectionCard
import com.andreas.smartmoney.core.ui.components.SoftDialog
import com.andreas.smartmoney.core.ui.components.StatusPill
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.theme.Spacing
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

class DataViewModel(
    private val backup: BackupRepository,
    private val lock: AppLock,
    private val files: BackupFileStore,
    private val clock: AppClock,
) : ViewModel() {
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

    /** Bytes berkas yang sudah siap disimpan atau dibuka. Hanya hidup di VM. */
    private var pendingBackup: ByteArray? = null
    private var pendingFile: ByteArray? = null
    private var pendingOpened: OpenedBackup? = null

    init {
        refreshLastBackup()
    }

    /** Nama berkas yang disarankan, mis. smartmoney-2026-10-14.smbk. */
    fun suggestedFileName(encrypted: Boolean): String =
        "smartmoney-${clock.today()}." + if (encrypted) "smbk" else "json"

    private fun refreshLastBackup() {
        viewModelScope.launch {
            _ui.update { it.copy(lastBackupAt = backup.lastBackupAt()) }
        }
    }

    fun newRecoveryCode(): String {
        val code = backup.newRecoveryCode()
        _ui.update { it.copy(recoveryCode = code) }
        return code
    }

    fun normalizeCode(input: String): String? = backup.normalizeRecoveryCode(input)

    /** Membuat berkas di memori. Layar memanggil penyimpanan setelah onReady. Rahasia dinolkan dalam semua kasus. */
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
                pendingBackup = backup.createBackup(encrypt, secret, kind, includeCredentials)
                _ui.update { it.copy(busy = false, recoveryCode = null) }
                refreshLastBackup()
                onReady()
            } catch (e: UserMessageException) {
                _ui.update { it.copy(busy = false) }
                _message.emit(SettingsMessage(e.message.orEmpty()))
            } finally {
                secret?.fill('\u0000')
            }
        }
    }

    /** Menulis cadangan yang sudah siap ke lokasi yang dipilih pengguna. */
    fun saveBackupTo(location: String) {
        val bytes = pendingBackup ?: return
        pendingBackup = null
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { files.write(location, bytes) }
                _message.emit(SettingsMessage("Cadangan tersimpan"))
            } catch (e: IOException) {
                _message.emit(SettingsMessage("Cadangan gagal disimpan"))
            }
        }
    }

    /** Pengguna membatalkan pemilihan lokasi: cadangan di memori dibuang. */
    fun discardPendingBackup() {
        pendingBackup = null
    }

    fun onFileChosen(bytes: ByteArray) {
        pendingFile = bytes
        pendingOpened = null
        val encrypted = backup.isEncrypted(bytes)
        _ui.update { it.copy(needsSecret = encrypted, preview = null) }
        if (!encrypted) openFile(null)
    }

    /** Membaca berkas yang dipilih pengguna, lalu memprosesnya seperti berkas yang baru dipilih. */
    fun loadFileFrom(location: String) {
        viewModelScope.launch {
            val bytes = withContext(Dispatchers.IO) { files.read(location) }
            if (bytes != null) onFileChosen(bytes)
        }
    }

    fun openFile(secret: CharArray?) {
        val bytes = pendingFile ?: return
        _ui.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                val opened = backup.openBackup(bytes, secret)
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
                backup.restore(opened, includeCredentials)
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
    var stage by remember { mutableStateOf(BackupStage.NONE) }
    var encryptChoice by remember { mutableStateOf(true) }
    var kindChoice by remember { mutableStateOf(BackupSecretKind.RECOVERY_CODE) }
    var includeKeys by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var secretDialog by remember { mutableStateOf(false) }
    var restoreKeys by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { vm.message.collect { snackbar.showSnackbar(it.text) } }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri: Uri? ->
        if (uri != null) vm.saveBackupTo(uri.toString()) else vm.discardPendingBackup()
    }
    val openLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) vm.loadFileFrom(uri.toString())
    }

    DetailScaffold(title = "Data", onBack = onBack, snackbar = snackbar) { padding ->
        Column(
            Modifier
                .fillMaxWidth()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.gutter, vertical = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            SectionCard(
                title = "Cadangan",
                subtitle = ui.lastBackupAt?.let { "Terakhir: ${DateFormat.dayTime(it)}" } ?: "Belum pernah membuat cadangan",
                icon = Icons.Rounded.Backup,
                tone = Tone.Mint,
                trailing = if (ui.lastBackupAt == null) {
                    { StatusPill("Disarankan", tone = Tone.Peach) }
                } else {
                    null
                },
            ) {
                DialogText(
                    "Dibuat dari data yang sudah didekripsi, lalu dapat dienkripsi dengan kata sandi atau Kode Pemulihan. " +
                        "API key tidak disertakan kecuali kamu memilihnya.",
                )
                AppButton(
                    "Buat cadangan",
                    { stage = BackupStage.ASK_ENCRYPT },
                    enabled = !ui.busy,
                    loading = ui.busy,
                    size = ButtonSize.Medium,
                    icon = Icons.Rounded.Backup,
                    modifier = Modifier.fillMaxWidth(),
                )
                AppButton(
                    "Pulihkan dari cadangan",
                    { openLauncher.launch(arrayOf("*/*")) },
                    enabled = !ui.busy,
                    variant = ButtonVariant.Outline,
                    size = ButtonSize.Medium,
                    icon = Icons.Rounded.Restore,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            SectionCard(
                title = "Atur ulang aplikasi",
                subtitle = "Menghapus semua data dan PIN dari ponsel ini",
                icon = Icons.Rounded.DeleteForever,
                tone = Tone.Rose,
            ) {
                InfoNote("Tidak bisa dibatalkan. Pastikan sudah punya cadangan sebelum mengatur ulang.", kind = NoteKind.Warning)
                AppButton(
                    "Atur ulang",
                    { confirmReset = true },
                    variant = ButtonVariant.DangerSoft,
                    size = ButtonSize.Medium,
                    icon = Icons.Rounded.RestartAlt,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    // Alur pembuatan cadangan: tanya enkripsi, pilih rahasia, konfirmasi, lalu pilih lokasi simpan.
    when (stage) {
        BackupStage.NONE -> Unit
        BackupStage.ASK_ENCRYPT -> SoftDialog(
            title = "Enkripsi cadangan?",
            onDismissRequest = { stage = BackupStage.NONE },
            icon = Icons.Rounded.Lock,
            tone = Tone.Mint,
            confirmLabel = "Enkripsi (disarankan)",
            onConfirm = {
                encryptChoice = true
                stage = BackupStage.CHOOSE_SECRET
            },
            secondaryLabel = "Tanpa enkripsi",
            onSecondary = {
                encryptChoice = false
                stage = BackupStage.PLAIN_WARNING
            },
        ) {
            DialogText("Cadangan terenkripsi aman disimpan di luar ponsel. Cadangan polos bisa dibaca siapa pun yang memegangnya.")
        }
        BackupStage.CHOOSE_SECRET -> SoftDialog(
            title = "Pilih rahasia cadangan",
            onDismissRequest = { stage = BackupStage.NONE },
            icon = Icons.Rounded.Key,
            tone = Tone.Lavender,
        ) {
            DialogText("Rahasia ini tidak disimpan aplikasi. Tanpanya cadangan tidak bisa dibuka siapa pun, termasuk kami.")
            AppButton(
                "Kode Pemulihan (disarankan)",
                {
                    kindChoice = BackupSecretKind.RECOVERY_CODE
                    vm.newRecoveryCode()
                    stage = BackupStage.RECOVERY
                },
                size = ButtonSize.Medium,
                icon = Icons.Rounded.Key,
                modifier = Modifier.fillMaxWidth(),
            )
            AppButton(
                "Kata sandi sendiri",
                {
                    kindChoice = BackupSecretKind.PASSWORD
                    stage = BackupStage.PASSWORD
                },
                variant = ButtonVariant.Outline,
                size = ButtonSize.Medium,
                icon = Icons.Rounded.Password,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        BackupStage.RECOVERY -> RecoveryDialog(
            code = ui.recoveryCode.orEmpty(),
            includeKeys = includeKeys,
            onIncludeKeys = { includeKeys = it },
            onConfirm = {
                val secret = (ui.recoveryCode.orEmpty()).toCharArray()
                stage = BackupStage.NONE
                vm.createBackup(true, BackupSecretKind.RECOVERY_CODE, secret, includeKeys) {
                    saveLauncher.launch(vm.suggestedFileName(encrypted = true))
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
                    saveLauncher.launch(vm.suggestedFileName(encrypted = true))
                }
            },
            onDismiss = { stage = BackupStage.NONE },
        )
        BackupStage.PLAIN_WARNING -> SoftDialog(
            title = "Cadangan tanpa enkripsi",
            onDismissRequest = { stage = BackupStage.NONE },
            icon = Icons.Rounded.Warning,
            tone = Tone.Peach,
            confirmLabel = "Tetap buat",
            onConfirm = {
                stage = BackupStage.NONE
                vm.createBackup(false, null, null, false) {
                    saveLauncher.launch(vm.suggestedFileName(encrypted = false))
                }
            },
        ) {
            DialogText("Berkas ini berisi seluruh data keuangan dan dapat dibaca siapa pun. API key tidak disertakan.")
        }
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
        SoftDialog(
            title = "Pratinjau cadangan",
            onDismissRequest = vm::cancelRestore,
            icon = Icons.Rounded.Restore,
            tone = Tone.Lavender,
            confirmLabel = "Ganti semua data",
            onConfirm = { vm.confirmRestore(restoreKeys) },
            destructive = true,
            secondaryLabel = "Batal",
            onSecondary = vm::cancelRestore,
        ) {
            Column {
                KeyValueRow("Dibuat", DateFormat.dayTime(preview.createdAt))
                KeyValueRow("Wallet", preview.walletCount.toString())
                KeyValueRow("Kategori", preview.categoryCount.toString())
                KeyValueRow("Transaksi", preview.transactionCount.toString())
                preview.earliestMillis?.let { first ->
                    preview.latestMillis?.let { last ->
                        KeyValueRow("Rentang", "${DateFormat.day(first)} – ${DateFormat.day(last)}")
                    }
                }
                KeyValueRow("Total kekayaan", preview.netWorth.formatRupiah())
            }
            if (preview.encrypted && preview.credentialCount > 0) {
                CheckRow(
                    checked = restoreKeys,
                    onCheckedChange = { restoreKeys = it },
                    label = "Pulihkan ${preview.credentialCount} API key (nonaktif sampai diuji)",
                )
            }
            InfoNote("Semua data saat ini akan diganti. Disarankan membuat cadangan dulu.", kind = NoteKind.Warning)
        }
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
    SoftDialog(
        title = "Kode Pemulihan",
        onDismissRequest = onDismiss,
        icon = Icons.Rounded.Key,
        tone = Tone.Lavender,
        confirmLabel = "Lanjut",
        onConfirm = onConfirm,
        confirmEnabled = ok,
    ) {
        Text(
            code,
            style = MaterialTheme.typography.titleMedium,
            fontFamily = FontFamily.Monospace,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.medium)
                .padding(Spacing.lg),
        )
        InfoNote("Simpan kode ini di tempat aman (pengelola kata sandi atau kertas). Kode tidak akan ditampilkan lagi.", kind = NoteKind.Warning)
        AppTextField(
            value = typed,
            onValueChange = { typed = it },
            label = "Ketik dua kelompok pertama",
            placeholder = expected,
        )
        CheckRow(includeKeys, onIncludeKeys, "Sertakan API key")
    }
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
    SoftDialog(
        title = "Kata sandi cadangan",
        onDismissRequest = onDismiss,
        icon = Icons.Rounded.Password,
        tone = Tone.Lavender,
        confirmLabel = "Lanjut",
        onConfirm = { onConfirm(password.toCharArray()) },
        confirmEnabled = valid,
    ) {
        DialogText("Minimal 10 karakter. Kata sandi angka saja tidak diterima.", centered = true)
        SecretField(value = password, onValueChange = { password = it }, label = "Kata sandi")
        SecretField(
            value = repeat,
            onValueChange = { repeat = it },
            label = "Ulangi kata sandi",
            error = if (repeat.isNotEmpty() && repeat != password) "Kata sandi tidak sama" else null,
        )
        CheckRow(includeKeys, onIncludeKeys, "Sertakan API key")
    }
}

@Composable
private fun SecretDialog(onConfirm: (CharArray) -> Unit, onDismiss: () -> Unit) {
    var secret by remember { mutableStateOf("") }
    SoftDialog(
        title = "Buka cadangan",
        onDismissRequest = onDismiss,
        icon = Icons.Rounded.Lock,
        tone = Tone.Lavender,
        confirmLabel = "Buka",
        onConfirm = { onConfirm(secret.toCharArray()) },
        confirmEnabled = secret.isNotBlank(),
    ) {
        DialogText("Cadangan ini terenkripsi. Masukkan kata sandi atau Kode Pemulihan yang dipakai saat membuatnya.", centered = true)
        SecretField(value = secret, onValueChange = { secret = it }, label = "Kata sandi atau Kode Pemulihan")
    }
}
