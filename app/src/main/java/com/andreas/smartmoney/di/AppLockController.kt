package com.andreas.smartmoney.di

import android.content.Context
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.core.time.AppClock
import com.andreas.smartmoney.data.db.DatabaseFactory
import com.andreas.smartmoney.data.prefs.AppPreferences
import com.andreas.smartmoney.data.crypto.DeviceKeyLostException
import com.andreas.smartmoney.data.crypto.KeyVault
import com.andreas.smartmoney.data.crypto.PinPolicy
import com.andreas.smartmoney.data.crypto.PinThrottle
import com.andreas.smartmoney.data.crypto.WrongPinException
import com.andreas.smartmoney.domain.model.WalletDraft
import com.andreas.smartmoney.domain.repository.AppLock
import com.andreas.smartmoney.domain.repository.AppLockState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Mesin status kunci (dokumen 03 §9). Satu-satunya tempat yang membuka dan menutup database.
 * Semua operasi kripto berat berjalan di Dispatchers.Default.
 */
class AppLockController(
    private val context: Context,
    private val prefs: AppPreferences,
    private val keyVault: KeyVault,
    private val openScope: (ByteArray) -> UnlockedScope,
    private val scopeHolder: MutableStateFlow<UnlockedScope?>,
    private val clock: AppClock,
    /** Isi awal onboarding (kategori dan wallet pertama). Berupa use case, bukan urusan kunci. */
    private val firstRun: suspend (UnlockedScope, WalletDraft) -> Unit,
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
        val blob = withContext(Dispatchers.Default) { keyVault.wrap(scope.dek, newPin) }
        prefs.saveWrappedKey(blob, pinEnabled = true)
    }

    override suspend fun changePin(oldPin: CharArray, newPin: CharArray) = mutex.withLock {
        PinPolicy.validate(newPin)?.let { throw UserMessageException(it) }
        val scope = currentScope()
        verifyPin(oldPin)
        val blob = withContext(Dispatchers.Default) { keyVault.wrap(scope.dek, newPin) }
        prefs.saveWrappedKey(blob, pinEnabled = true)
    }

    override suspend fun disablePin(pin: CharArray) = mutex.withLock {
        val scope = currentScope()
        verifyPin(pin)
        val blob = withContext(Dispatchers.Default) { keyVault.wrap(scope.dek, null) }
        prefs.saveWrappedKey(blob, pinEnabled = false)
        prefs.clearFailures()
    }

    override suspend fun setAutoLockMinutes(minutes: Int) {
        prefs.setAutoLockMinutes(minutes)
    }

    /** Mengunci langsung: state berubah dulu agar UI berhenti, baru database ditutup dan kunci dinolkan. */
    override fun lockNow() {
        if (!pinEnabled.value) return
        if (state.value !is AppLockState.Unlocked) return
        val scope = scopeHolder.value
        state.value = AppLockState.Locked(null, 0)
        scopeHolder.value = null
        scope?.close()
    }

    override suspend fun resetApp() = mutex.withLock {
        val scope = scopeHolder.value
        scopeHolder.value = null
        scope?.close()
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
        val blob = prefs.wrappedKey() ?: throw UserMessageException(userMsg(MsgKey.KEY_LOST))
        try {
            withContext(Dispatchers.Default) { keyVault.unwrap(blob, pin).fill(0) }
        } catch (e: WrongPinException) {
            throw UserMessageException(userMsg(MsgKey.PIN_WRONG))
        }
    }

    private fun currentScope(): UnlockedScope =
        scopeHolder.value ?: throw UserMessageException(userMsg(MsgKey.LOCK_NOT_OPEN))
}
