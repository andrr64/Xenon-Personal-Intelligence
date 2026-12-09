package com.andreas.xenon.data.crypto

import android.content.Context
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.UserMessageException
import com.andreas.xenon.core.result.userMsg
import com.andreas.xenon.core.time.AppClock
import com.andreas.xenon.data.db.DatabaseFactory
import com.andreas.xenon.data.prefs.AppPreferences
import com.andreas.xenon.domain.model.WalletDraft
import com.andreas.xenon.domain.repository.AppLock
import com.andreas.xenon.domain.repository.AppLockState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Sesi terbuka yang siklus hidupnya dikendalikan oleh [AppLockController]. */
interface UnlockedSession {
    val dek: ByteArray
    fun close()
}

/**
 * Mesin status kunci (dokumen 03 §9). Satu-satunya tempat yang membuka dan menutup database.
 * Semua operasi kripto berat berjalan di Dispatchers.Default.
 */
class AppLockController<S : UnlockedSession>(
    private val context: Context,
    private val prefs: AppPreferences,
    private val keyVault: KeyVault,
    private val openScope: (ByteArray) -> S,
    private val scopeHolder: MutableStateFlow<S?>,
    private val clock: AppClock,
    /** Isi awal onboarding (kategori dan wallet pertama). Berupa use case, bukan urusan kunci. */
    private val firstRun: suspend (S, WalletDraft) -> Unit,
    appScope: CoroutineScope,
) : AppLock {
    override val state = MutableStateFlow<AppLockState>(AppLockState.Booting)
    override val pinEnabled = MutableStateFlow(false)
    override val autoLockMinutes = MutableStateFlow(AppPreferences.DEFAULT_AUTO_LOCK_MINUTES)
    private val mutex = Mutex()

    init {
        appScope.launch { prefs.pinEnabledFlow.collect { pinEnabled.value = it } }
        appScope.launch { prefs.autoLockMinutesFlow.collect { autoLockMinutes.value = it } }
    }

    /** Dipanggil sekali saat aplikasi mulai: menentukan layar pertama yang tampil. */
    suspend fun start() = mutex.withLock {
        val blob = prefs.wrappedKey()
        when {
            !prefs.isOnboardingDone() || blob == null -> state.value = AppLockState.NeedsOnboarding
            !keyVault.hasPepperKey() -> state.value = AppLockState.Fatal(userMsg(MsgKey.KEY_LOST))
            prefs.isPinEnabled() -> state.value = lockedState()
            else -> openWithoutPin(blob)
        }
    }

    override suspend fun initialize(first: WalletDraft) = mutex.withLock {
        // Onboarding belum selesai, jadi database sisa percobaan sebelumnya aman dihapus.
        DatabaseFactory.delete(context)
        keyVault.ensurePepperKey()
        val dek = keyVault.newDek()
        val blob = withContext(Dispatchers.Default) { keyVault.wrap(dek, null) }
        prefs.saveWrappedKey(blob, pinEnabled = false)

        val scope = openScope(dek)
        withContext(Dispatchers.IO) { firstRun(scope, first) }
        scopeHolder.value = scope
        prefs.setOnboardingDone(true)
        state.value = AppLockState.Unlocked
    }

    override suspend fun unlock(pin: CharArray) = mutex.withLock {
        val now = clock.nowMillis()
        val until = prefs.lockUntil()
        if (now < until) {
            throw UserMessageException(userMsg(MsgKey.LOCK_WAIT, (until - now + 999) / 1000))
        }
        val blob = prefs.wrappedKey() ?: throw UserMessageException(userMsg(MsgKey.KEY_LOST))
        try {
            val dek = withContext(Dispatchers.Default) { keyVault.unwrap(blob, pin) }
            prefs.clearFailures()
            scopeHolder.value = openScope(dek)
            state.value = AppLockState.Unlocked
        } catch (e: WrongPinException) {
            val failures = prefs.failures() + 1
            val wait = PinThrottle.waitMillisAfter(failures)
            val newUntil = if (wait > 0) now + wait else 0L
            prefs.saveFailures(failures, newUntil)
            state.value = AppLockState.Locked(newUntil.takeIf { it > 0L }, failures)
            throw UserMessageException(userMsg(MsgKey.PIN_WRONG))
        } catch (e: DeviceKeyLostException) {
            state.value = AppLockState.Fatal(userMsg(MsgKey.KEY_LOST))
            throw UserMessageException(userMsg(MsgKey.KEY_LOST))
        }
    }

    override suspend fun enablePin(newPin: CharArray) = mutex.withLock {
        PinPolicy.validate(newPin)?.let { throw UserMessageException(it) }
        val scope = currentScope()
        val dekCopy = scope.dek.clone()
        try {
            val blob = withContext(Dispatchers.Default) { keyVault.wrap(dekCopy, newPin) }
            prefs.saveWrappedKey(blob, pinEnabled = true)
        } finally {
            dekCopy.fill(0)
        }
    }

    override suspend fun changePin(oldPin: CharArray, newPin: CharArray) = mutex.withLock {
        PinPolicy.validate(newPin)?.let { throw UserMessageException(it) }
        val scope = currentScope()
        verifyPin(oldPin)
        val dekCopy = scope.dek.clone()
        try {
            val blob = withContext(Dispatchers.Default) { keyVault.wrap(dekCopy, newPin) }
            prefs.saveWrappedKey(blob, pinEnabled = true)
        } finally {
            dekCopy.fill(0)
        }
    }

    override suspend fun disablePin(pin: CharArray) = mutex.withLock {
        val scope = currentScope()
        verifyPin(pin)
        val dekCopy = scope.dek.clone()
        try {
            val blob = withContext(Dispatchers.Default) { keyVault.wrap(dekCopy, null) }
            prefs.saveWrappedKey(blob, pinEnabled = false)
            prefs.clearFailures()
        } finally {
            dekCopy.fill(0)
        }
    }

    override suspend fun setAutoLockMinutes(minutes: Int) {
        prefs.setAutoLockMinutes(minutes)
    }

    /** Mengunci langsung: state berubah dulu agar UI berhenti, baru database ditutup dan kunci dinolkan. */
    override fun lockNow() {
        if (!pinEnabled.value) return
        if (state.value !is AppLockState.Unlocked) return
        val scope = scopeHolder.getAndUpdate { null } ?: return
        state.value = AppLockState.Locked(null, 0)
        scope.close()
        clearSensitiveCaches()
    }

    override suspend fun resetApp() = mutex.withLock {
        val scope = scopeHolder.getAndUpdate { null }
        scope?.close()
        clearSensitiveCaches()
        DatabaseFactory.delete(context)
        keyVault.deletePepperKey()
        prefs.clearAll()
        state.value = AppLockState.NeedsOnboarding
    }

    private suspend fun openWithoutPin(blob: ByteArray) {
        try {
            val dek = withContext(Dispatchers.Default) { keyVault.unwrap(blob, null) }
            scopeHolder.value = openScope(dek)
            state.value = AppLockState.Unlocked
        } catch (e: DeviceKeyLostException) {
            state.value = AppLockState.Fatal(userMsg(MsgKey.KEY_LOST))
        }
    }

    private suspend fun lockedState(): AppLockState.Locked {
        val until = prefs.lockUntil()
        val retry = until.takeIf { it > clock.nowMillis() }
        return AppLockState.Locked(retry, prefs.failures())
    }

    private suspend fun verifyPin(pin: CharArray) {
        val now = clock.nowMillis()
        val until = prefs.lockUntil()
        if (now < until) {
            throw UserMessageException(userMsg(MsgKey.LOCK_WAIT, (until - now + 999) / 1000))
        }
        val blob = prefs.wrappedKey() ?: throw UserMessageException(userMsg(MsgKey.KEY_LOST))
        try {
            withContext(Dispatchers.Default) { keyVault.unwrap(blob, pin).fill(0) }
            prefs.clearFailures()
        } catch (e: WrongPinException) {
            val failures = prefs.failures() + 1
            val wait = PinThrottle.waitMillisAfter(failures)
            val newUntil = if (wait > 0) now + wait else 0L
            prefs.saveFailures(failures, newUntil)
            if (wait > 0) {
                lockNow()
                state.value = AppLockState.Locked(newUntil.takeIf { it > 0L }, failures)
            }
            throw UserMessageException(userMsg(MsgKey.PIN_WRONG))
        }
    }

    /** Menghapus salinan lampiran/foto kamera di cache agar tidak tersisa polos di disk saat terkunci atau direset. */
    private fun clearSensitiveCaches() {
        runCatching { java.io.File(context.cacheDir, "attachments").deleteRecursively() }
        runCatching { java.io.File(context.cacheDir, "camera").deleteRecursively() }
    }

    private fun currentScope(): S =
        scopeHolder.value ?: throw UserMessageException(userMsg(MsgKey.LOCK_NOT_OPEN))
}
