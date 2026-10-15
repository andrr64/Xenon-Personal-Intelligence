package com.andreas.smartmoney.domain.repository

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.UserMsg
import com.andreas.smartmoney.core.time.TimeRange
import com.andreas.smartmoney.domain.model.AiConfig
import com.andreas.smartmoney.domain.model.AiCredential
import com.andreas.smartmoney.domain.model.AiProviderId
import com.andreas.smartmoney.domain.model.AiTestResult
import com.andreas.smartmoney.domain.model.BackupSecretKind
import com.andreas.smartmoney.domain.model.Category
import com.andreas.smartmoney.domain.model.CategoryKind
import com.andreas.smartmoney.domain.model.OpenedBackup
import com.andreas.smartmoney.domain.model.QuarterTotals
import com.andreas.smartmoney.domain.model.StatRow
import com.andreas.smartmoney.domain.model.TransactionDraft
import com.andreas.smartmoney.domain.model.TransactionItem
import com.andreas.smartmoney.domain.model.TransactionRecord
import com.andreas.smartmoney.domain.model.TxFilter
import com.andreas.smartmoney.domain.model.Wallet
import com.andreas.smartmoney.domain.model.WalletDraft
import com.andreas.smartmoney.domain.model.WalletWithBalance
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** Semua kegagalan bisnis dilempar sebagai UserMessageException (pesan aman untuk pengguna). */
interface WalletRepository {
    fun observeWallets(): Flow<List<WalletWithBalance>>
    fun observeWallet(id: Long): Flow<WalletWithBalance?>
    fun observeNetWorth(): Flow<Money>
    suspend fun wallets(): List<Wallet>
    suspend fun create(draft: WalletDraft): Long
    suspend fun update(id: Long, draft: WalletDraft)
    suspend fun archive(id: Long)
}

interface CategoryRepository {
    fun observe(kind: CategoryKind?): Flow<List<Category>>
    suspend fun all(): List<Category>
    suspend fun create(name: String, kind: CategoryKind, iconKey: String, colorHex: String?): Long
    suspend fun update(id: Long, name: String, iconKey: String, colorHex: String?)
    suspend fun setArchived(id: Long, archived: Boolean)
    suspend fun usageCount(id: Long): Int
    suspend fun delete(id: Long, moveTransactionsTo: Long?)
    /** Mengisi kategori bawaan. Nama tiap kategori diambil dari [nameOf] memakai kunci sistemnya. */
    suspend fun seedDefaults(nameOf: (systemKey: String) -> String)
}

interface TransactionRepository {
    fun observeRecent(limit: Int): Flow<List<TransactionItem>>
    fun observeList(filter: TxFilter): Flow<List<TransactionItem>>
    fun observeQuarterTotals(year: Int): Flow<QuarterTotals>
    fun observeYears(): Flow<List<Int>>
    fun observeStatRows(range: TimeRange): Flow<List<StatRow>>
    suspend fun get(id: Long): TransactionRecord?
    suspend fun save(id: Long?, draft: TransactionDraft): Long
    suspend fun delete(id: Long): TransactionRecord
    suspend fun restore(record: TransactionRecord)
}

interface AiRepository {
    fun observeConfig(): Flow<AiConfig>
    fun observeCredentials(provider: AiProviderId): Flow<List<AiCredential>>
    suspend fun setActiveProvider(provider: AiProviderId)
    suspend fun setModel(provider: AiProviderId, model: String?)
    suspend fun saveCredential(
        id: Long?,
        provider: AiProviderId,
        label: String,
        apiKey: String,
        baseUrl: String?,
        enabled: Boolean,
    ): Long
    suspend fun deleteCredential(id: Long)
    suspend fun setEnabled(id: Long, enabled: Boolean)
    suspend fun move(id: Long, up: Boolean)
    suspend fun listModels(provider: AiProviderId, apiKey: String, baseUrl: String?): List<String>
    suspend fun testCredential(id: Long): AiTestResult

    /** Uji pool: satu permintaan minimal lewat failover untuk penyedia aktif. */
    suspend fun poolCheck(): AiTestResult

    /**
     * Satu giliran tanya-jawab lewat failover untuk penyedia aktif. Isi [system] dan [user] dikirim ke
     * penyedia itu, jadi pemanggil bertanggung jawab atas izin pengguna dan minimisasi data (ADR-014).
     * Melempar UserMessageException bila gagal.
     */
    suspend fun completeText(system: String, user: String, maxTokens: Int): String
}

/** Baca dan tulis berkas cadangan. [location] adalah alamat berkas dari pemilih berkas sistem. */
interface BackupFileStore {
    fun read(location: String): ByteArray?
    fun write(location: String, bytes: ByteArray)
}

interface BackupRepository {
    fun newRecoveryCode(): String
    fun normalizeRecoveryCode(input: String): String?
    fun isEncrypted(bytes: ByteArray): Boolean

    suspend fun createBackup(
        encrypt: Boolean,
        secret: CharArray?,
        secretKind: BackupSecretKind?,
        includeCredentials: Boolean,
    ): ByteArray
    suspend fun openBackup(bytes: ByteArray, secret: CharArray?): OpenedBackup
    suspend fun restore(opened: OpenedBackup, includeCredentials: Boolean)
    suspend fun lastBackupAt(): Long?
}

sealed interface AppLockState {
    data object Booting : AppLockState
    data object NeedsOnboarding : AppLockState
    data class Locked(val retryAtMillis: Long?, val failedAttempts: Int) : AppLockState
    data object Unlocked : AppLockState
    data class Fatal(val msg: UserMsg) : AppLockState
}

/** Gerbang aplikasi: PIN, onboarding, kunci otomatis, dan reset (dokumen 03 §9). */
interface AppLock {
    val state: StateFlow<AppLockState>
    val pinEnabled: StateFlow<Boolean>
    val autoLockMinutes: StateFlow<Int>
    suspend fun initialize(first: WalletDraft)
    suspend fun unlock(pin: CharArray)
    suspend fun enablePin(newPin: CharArray)
    suspend fun changePin(oldPin: CharArray, newPin: CharArray)
    suspend fun disablePin(pin: CharArray)
    suspend fun setAutoLockMinutes(minutes: Int)
    fun lockNow()
    suspend fun resetApp()
}
