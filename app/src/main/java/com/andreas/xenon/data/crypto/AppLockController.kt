package com.andreas.xenon.data.crypto

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.failMsg
import com.andreas.xenon.core.result.orFailMsg
import com.andreas.xenon.core.result.requireMsg
import com.andreas.xenon.core.result.throwIfPresent
import com.andreas.xenon.core.result.userMsg
import com.andreas.xenon.core.time.AppClock
import com.andreas.xenon.data.backup.BackupFileIo
import com.andreas.xenon.data.db.DatabaseFactory
import java.io.File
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
    private val elapsedMillis: () -> Long = { SystemClock.elapsedRealtime() },
    private val bootCount: () -> Int = {
        runCatching { Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1) }.getOrDefault(-1)
    },
) : AppLock {
    override val state = MutableStateFlow<AppLockState>(AppLockState.Booting)
    override val pinEnabled = MutableStateFlow(false)
    override val autoLockMinutes = MutableStateFlow(AppPreferences.DEFAULT_AUTO_LOCK_MINUTES)
    private val mutex = Mutex()

    @Volatile
    private var lockRequested = false

    init {
        appScope.launch { prefs.pinEnabledFlow.collect { pinEnabled.value = it } }
        appScope.launch { prefs.autoLockMinutesFlow.collect { autoLockMinutes.value = it } }
    }

    /** Dipanggil sekali saat aplikasi mulai: menentukan layar pertama yang tampil. */
    suspend fun start() = mutex.withLock {
        clearSensitiveCaches()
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
        lockRequested = false
        val now = clock.nowMillis()
        val blob = requireUnlockedBlob(now)
        try {
            val dek = withContext(Dispatchers.Default) { keyVault.unwrap(blob, pin) }
            prefs.clearFailures()
            val scope = openScope(dek)
            if (lockRequested && pinEnabled.value) {
                lockRequested = false
                scope.close()
                clearSensitiveCaches()
                state.value = AppLockState.Locked(null, 0)
            } else {
                scopeHolder.value = scope
                state.value = AppLockState.Unlocked
            }
        } catch (_: WrongPinException) {
            recordWrongPin(now, lockOnThrottle = false)
        } catch (_: DeviceKeyLostException) {
            state.value = AppLockState.Fatal(userMsg(MsgKey.KEY_LOST))
            failMsg(MsgKey.KEY_LOST)
        }
    }

    override suspend fun enablePin(newPin: CharArray) = mutex.withLock {
        PinPolicy.validate(newPin).throwIfPresent()
        rewrapDek(newPin)
    }

    override suspend fun changePin(oldPin: CharArray, newPin: CharArray) = mutex.withLock {
        PinPolicy.validate(newPin).throwIfPresent()
        currentScope()
        verifyPin(oldPin)
        rewrapDek(newPin)
    }

    override suspend fun disablePin(pin: CharArray) = mutex.withLock {
        currentScope()
        verifyPin(pin)
        rewrapDek(null, clearFailures = true)
    }

    override suspend fun setAutoLockMinutes(minutes: Int) {
        prefs.setAutoLockMinutes(minutes)
    }

    /** Mengunci langsung: state berubah dulu agar UI berhenti, baru database ditutup dan kunci dinolkan. */
    override fun lockNow() {
        if (!pinEnabled.value) return
        lockRequested = true
        if (state.value !is AppLockState.Unlocked) return
        val scope = scopeHolder.getAndUpdate { null } ?: return
        lockRequested = false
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
        val remaining = remainingLockMillis(clock.nowMillis())
        val retry = if (remaining > 0L) clock.nowMillis() + remaining else null
        return AppLockState.Locked(retry, prefs.failures())
    }

    private suspend fun remainingLockMillis(now: Long): Long {
        val savedBoot = prefs.lockBootCount()
        val currentBoot = bootCount()
        val elapsedUntil = prefs.lockElapsedUntil()
        if (savedBoot >= 0 && savedBoot == currentBoot && elapsedUntil > 0L) {
            return (elapsedUntil - elapsedMillis()).coerceAtLeast(0L)
        }
        val until = prefs.lockUntil()
        return (until - now).coerceAtLeast(0L)
    }

    private suspend fun verifyPin(pin: CharArray) {
        val now = clock.nowMillis()
        val blob = requireUnlockedBlob(now)
        try {
            withContext(Dispatchers.Default) { keyVault.unwrap(blob, pin).fill(0) }
            prefs.clearFailures()
        } catch (_: WrongPinException) {
            recordWrongPin(now, lockOnThrottle = true)
        }
    }

    private suspend fun requireUnlockedBlob(now: Long): ByteArray {
        val remaining = remainingLockMillis(now)
        requireMsg(remaining == 0L, MsgKey.LOCK_WAIT, (remaining + 999) / 1000)
        return prefs.wrappedKey().orFailMsg(MsgKey.KEY_LOST)
    }

    private suspend fun recordWrongPin(now: Long, lockOnThrottle: Boolean): Nothing {
        val failures = prefs.failures() + 1
        val wait = PinThrottle.waitMillisAfter(failures)
        val newUntil = if (wait > 0) now + wait else 0L
        val newElapsedUntil = if (wait > 0) elapsedMillis() + wait else 0L
        val currentBoot = if (wait > 0) bootCount() else -1
        prefs.saveFailures(failures, newUntil, newElapsedUntil, currentBoot)
        if (lockOnThrottle && wait > 0) {
            lockNow()
            state.value = AppLockState.Locked(newUntil.takeIf { it > 0L }, failures)
        } else if (!lockOnThrottle) {
            state.value = AppLockState.Locked(newUntil.takeIf { it > 0L }, failures)
        }
        failMsg(MsgKey.PIN_WRONG)
    }

    private suspend fun rewrapDek(pin: CharArray?, clearFailures: Boolean = false) {
        val dekCopy = currentScope().dek.clone()
        try {
            val blob = withContext(Dispatchers.Default) { keyVault.wrap(dekCopy, pin) }
            prefs.saveWrappedKey(blob, pinEnabled = pin != null)
            if (clearFailures) prefs.clearFailures()
        } finally {
            dekCopy.fill(0)
        }
    }

    /** Menghapus salinan lampiran, foto kamera, dan berkas cadangan sementara agar tidak tersisa di disk saat terkunci atau direset. */
    private fun clearSensitiveCaches() {
        runCatching { File(context.cacheDir, "attachments").deleteRecursively() }
        runCatching { File(context.cacheDir, "camera").deleteRecursively() }
        runCatching { File(context.cacheDir, BackupFileIo.PENDING_NAME).delete() }
    }

    private fun currentScope(): S = scopeHolder.value.orFailMsg(MsgKey.LOCK_NOT_OPEN)
}
