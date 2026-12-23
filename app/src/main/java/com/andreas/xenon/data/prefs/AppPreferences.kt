package com.andreas.xenon.data.prefs

import android.content.Context
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.andreas.xenon.core.validation.enumValueOrNull
import com.andreas.xenon.domain.model.AiProviderId
import com.andreas.xenon.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(name = "smartmoney_prefs")

/**
 * Preferensi non-rahasia, plus kotak W (blob pembungkus DEK). Kotak W aman disimpan di sini
 * karena hanya bisa dibuka dengan PIN dan pepper Keystore (dokumen 02 §2.6).
 */
class AppPreferences(private val store: DataStore<Preferences>) {
    private object Keys {
        val onboardingDone = booleanPreferencesKey("onboarding_done")
        val wrappedKey = stringPreferencesKey("wrapped_dek")
        val pinEnabled = booleanPreferencesKey("pin_enabled")
        val pinFailures = intPreferencesKey("pin_failures")
        val lockUntil = longPreferencesKey("pin_lock_until")
        val lockElapsedUntil = longPreferencesKey("pin_lock_elapsed_until")
        val lockBootCount = intPreferencesKey("pin_lock_boot_count")
        val autoLockMinutes = intPreferencesKey("auto_lock_minutes")
        val activeProvider = stringPreferencesKey("active_provider")
        val lastBackupAt = longPreferencesKey("last_backup_at")
        val themeMode = stringPreferencesKey("theme_mode")
        val assistantRemoteAllowed = booleanPreferencesKey("assistant_remote_allowed")
        val balanceHidden = booleanPreferencesKey("balance_hidden")
    }

    val pinEnabledFlow: Flow<Boolean> = store.data.map { it[Keys.pinEnabled] ?: false }
    val autoLockMinutesFlow: Flow<Int> = store.data.map { it[Keys.autoLockMinutes] ?: DEFAULT_AUTO_LOCK_MINUTES }
    val themeModeFlow: Flow<ThemeMode> = store.data.map { prefs ->
        prefs[Keys.themeMode]?.let { enumValueOrNull<ThemeMode>(it) } ?: ThemeMode.SYSTEM
    }
    /** Izin eksplisit agar AI penyedia aktif ikut memahami perintah (ADR-014). Bawaan: mati. */
    val assistantRemoteAllowedFlow: Flow<Boolean> = store.data.map { it[Keys.assistantRemoteAllowed] ?: false }
    val lastBackupAtFlow: Flow<Long?> = store.data.map { it[Keys.lastBackupAt] }
    /** Saldo disembunyikan di layar utama. Bawaan: tampil. Tidak rahasia, jadi cukup disimpan di DataStore biasa. */
    val balanceHiddenFlow: Flow<Boolean> = store.data.map { it[Keys.balanceHidden] ?: false }
    val activeProviderFlow: Flow<AiProviderId> = store.data.map { prefs ->
        prefs[Keys.activeProvider]?.let { enumValueOrNull<AiProviderId>(it) } ?: AiProviderId.OPENAI
    }

    suspend fun isOnboardingDone(): Boolean = store.data.first()[Keys.onboardingDone] ?: false

    suspend fun setOnboardingDone(done: Boolean) {
        store.edit { it[Keys.onboardingDone] = done }
    }

    suspend fun wrappedKey(): ByteArray? =
        store.data.first()[Keys.wrappedKey]?.let { Base64.decode(it, Base64.NO_WRAP) }

    suspend fun isPinEnabled(): Boolean = store.data.first()[Keys.pinEnabled] ?: false

    suspend fun saveWrappedKey(blob: ByteArray, pinEnabled: Boolean) {
        store.edit {
            it[Keys.wrappedKey] = Base64.encodeToString(blob, Base64.NO_WRAP)
            it[Keys.pinEnabled] = pinEnabled
        }
    }

    suspend fun failures(): Int = store.data.first()[Keys.pinFailures] ?: 0

    suspend fun lockUntil(): Long = store.data.first()[Keys.lockUntil] ?: 0L

    suspend fun lockElapsedUntil(): Long = store.data.first()[Keys.lockElapsedUntil] ?: 0L

    suspend fun lockBootCount(): Int = store.data.first()[Keys.lockBootCount] ?: -1

    suspend fun saveFailures(
        count: Int,
        lockUntilMillis: Long,
        lockElapsedUntilMillis: Long = 0L,
        bootCount: Int = -1,
    ) {
        store.edit {
            it[Keys.pinFailures] = count
            it[Keys.lockUntil] = lockUntilMillis
            it[Keys.lockElapsedUntil] = lockElapsedUntilMillis
            it[Keys.lockBootCount] = bootCount
        }
    }

    suspend fun clearFailures() = saveFailures(0, 0L, 0L, -1)

    suspend fun setAutoLockMinutes(minutes: Int) {
        store.edit { it[Keys.autoLockMinutes] = minutes }
    }

    suspend fun setActiveProvider(provider: AiProviderId) {
        store.edit { it[Keys.activeProvider] = provider.name }
    }

    suspend fun setBalanceHidden(hidden: Boolean) {
        store.edit { it[Keys.balanceHidden] = hidden }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        store.edit { it[Keys.themeMode] = mode.name }
    }

    suspend fun setAssistantRemoteAllowed(allowed: Boolean) {
        store.edit { it[Keys.assistantRemoteAllowed] = allowed }
    }

    suspend fun setLastBackupAt(millis: Long) {
        store.edit { it[Keys.lastBackupAt] = millis }
    }

    suspend fun clearAll() {
        store.edit { it.clear() }
    }

    companion object {
        const val DEFAULT_AUTO_LOCK_MINUTES = 1
    }
}
