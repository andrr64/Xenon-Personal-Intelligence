package com.andreas.smartmoney.feature.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import com.andreas.smartmoney.R
import com.andreas.smartmoney.domain.repository.BackupRepository
import com.andreas.smartmoney.domain.repository.BackupFileStore
import com.andreas.smartmoney.core.time.AppClock
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.ui.text.toUiText
import com.andreas.smartmoney.core.ui.text.uiText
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
                _message.emit(SettingsMessage(e.toUiText()))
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
                _message.emit(SettingsMessage(uiText(R.string.backup_saved)))
            } catch (e: IOException) {
                _message.emit(SettingsMessage(uiText(R.string.backup_save_failed)))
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
                _message.emit(SettingsMessage(e.toUiText()))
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
                _message.emit(SettingsMessage(uiText(R.string.backup_restored)))
            } catch (e: UserMessageException) {
                _ui.update { it.copy(busy = false) }
                _message.emit(SettingsMessage(e.toUiText()))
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
