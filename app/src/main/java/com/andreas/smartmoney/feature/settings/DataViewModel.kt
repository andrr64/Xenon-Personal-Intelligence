package com.andreas.smartmoney.feature.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.File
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

    /** Berkas sementara cadangan yang sudah dibuat dan menunggu lokasi dari pengguna. Dihapus setelah dipakai. */
    private var pendingBackup: File? = null
    /** Bytes berkas yang sudah siap dibuka. Hanya hidup di VM. */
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

    /**
     * Membuat cadangan ke berkas sementara, bukan ke memori. Layar memanggil penyimpanan setelah onReady.
     * Rahasia dinolkan dalam semua kasus.
     */
    fun createBackup(
        encrypt: Boolean,
        kind: BackupSecretKind?,
        secret: CharArray?,
        includeCredentials: Boolean,
        onReady: () -> Unit,
    ) {
        _ui.update { it.copy(busy = true) }
        viewModelScope.launch {
            discardPendingBackup()
            val target = files.newPending()
            try {
                withContext(Dispatchers.IO) {
                    target.outputStream().use { backup.writeBackup(it, encrypt, secret, kind, includeCredentials) }
                }
                pendingBackup = target
                _ui.update { it.copy(busy = false, recoveryCode = null) }
                refreshLastBackup()
                onReady()
            } catch (e: UserMessageException) {
                target.delete()
                _ui.update { it.copy(busy = false) }
                _message.emit(SettingsMessage(e.toUiText()))
            } catch (e: IOException) {
                target.delete()
                _ui.update { it.copy(busy = false) }
                _message.emit(SettingsMessage(uiText(R.string.backup_save_failed)))
            } finally {
                secret?.fill('\u0000')
            }
        }
    }

    /** Menyalin cadangan yang sudah siap ke lokasi yang dipilih pengguna, lalu menghapus berkas sementaranya. */
    fun saveBackupTo(location: String) {
        val pending = pendingBackup ?: return
        pendingBackup = null
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { files.copyTo(pending, location) }
                _message.emit(SettingsMessage(uiText(R.string.backup_saved)))
            } catch (e: IOException) {
                _message.emit(SettingsMessage(uiText(R.string.backup_save_failed)))
            } finally {
                pending.delete()
            }
        }
    }

    /** Pengguna membatalkan pemilihan lokasi: berkas sementara cadangan dihapus. */
    fun discardPendingBackup() {
        pendingBackup?.delete()
        pendingBackup = null
    }

    override fun onCleared() = discardPendingBackup()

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
