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
import com.andreas.smartmoney.domain.model.ClassicDebtDraft
import com.andreas.smartmoney.domain.model.Debt
import com.andreas.smartmoney.domain.model.DebtEditDraft
import com.andreas.smartmoney.domain.model.DebtPayment
import com.andreas.smartmoney.domain.model.DebtPaymentRecord
import com.andreas.smartmoney.domain.model.DebtPlan
import com.andreas.smartmoney.domain.model.ExpenseSample
import com.andreas.smartmoney.domain.model.IncomePlan
import com.andreas.smartmoney.domain.model.IncomePlanDraft
import com.andreas.smartmoney.domain.model.ExpensePlan
import com.andreas.smartmoney.domain.model.ExpensePlanDraft
import com.andreas.smartmoney.domain.model.Goal
import com.andreas.smartmoney.domain.model.GoalDraft
import com.andreas.smartmoney.domain.model.InstallmentPlanDraft
import com.andreas.smartmoney.domain.model.OpenedBackup
import com.andreas.smartmoney.domain.model.QuarterTotals
import com.andreas.smartmoney.domain.model.RecurringBill
import com.andreas.smartmoney.domain.model.RecurringDraft
import com.andreas.smartmoney.domain.model.RecurringRule
import com.andreas.smartmoney.domain.model.SpendLimit
import com.andreas.smartmoney.domain.model.SpendLimitDraft
import com.andreas.smartmoney.domain.model.SpendLimitStatus
import com.andreas.smartmoney.domain.model.StatRow
import com.andreas.smartmoney.domain.model.TransactionDraft
import com.andreas.smartmoney.domain.model.TransactionItem
import com.andreas.smartmoney.domain.model.TransactionAttachment
import com.andreas.smartmoney.domain.model.TransactionRecord
import com.andreas.smartmoney.domain.model.AttachmentFile
import com.andreas.smartmoney.domain.model.TxFilter
import com.andreas.smartmoney.domain.model.Wallet
import com.andreas.smartmoney.domain.model.WalletDraft
import com.andreas.smartmoney.domain.model.WalletWithBalance
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate
import java.time.YearMonth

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
    /**
     * Pengeluaran dalam rentang bulan [since, until), tanpa transaksi pelunasan hutang dan tanpa transaksi hasil
     * transaksi berulang. Yang berulang dimodelkan sendiri di Future (dokumen 09 §2.5 dan §4).
     */
    fun observeExpenseSamples(since: YearMonth, until: YearMonth): Flow<List<ExpenseSample>>
    /** Bulan transaksi pertama dari semua jenis, atau null bila belum ada transaksi. */
    fun observeFirstTransactionMonth(): Flow<YearMonth?>
    suspend fun get(id: Long): TransactionRecord?
    /**
     * Menyimpan transaksi beserta lampirannya dalam satu transaksi database: lampiran baru ditambahkan dan lampiran
     * yang ditandai dihapus dibuang. Bila salah satu gagal, tidak ada perubahan yang tersimpan.
     */
    suspend fun save(id: Long?, draft: TransactionDraft): Long
    /** Metadata lampiran satu transaksi, tanpa isi file. */
    fun observeAttachments(transactionId: Long): Flow<List<TransactionAttachment>>
    /** Isi satu lampiran untuk dibuka atau dibagikan, atau null bila sudah tidak ada. */
    suspend fun attachmentFile(id: Long): AttachmentFile?
    /** Menghapus transaksi beserta lampirannya. Lampiran ikut dikembalikan lewat [TransactionRecord.attachments]. */
    suspend fun delete(id: Long): TransactionRecord
    suspend fun restore(record: TransactionRecord)
}

interface DebtRepository {
    /** Semua hutang: sekali bayar dan setiap cicilan. */
    fun observeDebts(): Flow<List<Debt>>
    fun observePlans(): Flow<List<DebtPlan>>
    suspend fun debt(id: Long): Debt?
    suspend fun plan(id: Long): DebtPlan?
    suspend fun installments(planId: Long): List<Debt>
    /** Membuat hutang sekali bayar. Bila [ClassicDebtDraft.alreadyPaid], langsung ditandai lunas tanpa transaksi. */
    suspend fun createClassic(draft: ClassicDebtDraft): Long
    /**
     * Mengubah hutang sekali bayar, atau satu cicilan. Hanya judul, deskripsi, dan kreditur yang berubah, dengan atau
     * tanpa pembayaran. Untuk cicilan, ketiganya berlaku pada induk dan semua cicilan.
     */
    suspend fun updateDebt(id: Long, draft: DebtEditDraft)
    /** Membuat induk dan seluruh cicilan dalam satu transaksi. */
    suspend fun createPlan(draft: InstallmentPlanDraft): Long
    /** Membuat semua hutang dari impor JSON dalam satu transaksi. Bila satu gagal, tidak ada yang tersimpan. */
    suspend fun importDebts(classic: List<ClassicDebtDraft>, plans: List<InstallmentPlanDraft>)
    /** Hanya untuk hutang sekali bayar yang belum lunas. */
    suspend fun deleteDebt(id: Long)
    /**
     * Menghapus kredit dan seluruh cicilannya. Pelunasan yang dibayar dari dompet dibatalkan, jadi saldo dompet kembali.
     */
    suspend fun deletePlan(planId: Long)
    /** Riwayat pembayaran satu hutang, dari yang paling lama. */
    fun observePayments(debtId: Long): Flow<List<DebtPaymentRecord>>
    /**
     * Membayar [amount] dari [walletId] untuk [debtId]. Untuk cicilan, kelebihan dari sisa cicilan itu turun ke cicilan
     * berikutnya dari rencana yang sama, berurutan. Nominal yang melewati cicilan terakhir ditolak.
     */
    suspend fun pay(debtId: Long, walletId: Long, amount: Money)
    /**
     * Membayar beberapa hutang dalam satu aksi bayar. Tiap bagian memakai dompetnya sendiri, jadi boleh campuran.
     * Bila satu gagal, tidak ada yang tersimpan.
     */
    suspend fun payAll(payments: List<DebtPayment>)
    /**
     * Membatalkan pelunasan hutang. Bila lewat pembayaran, seluruh aksi bayar yang memuat hutang ini dibatalkan beserta
     * semua bagiannya dan transaksinya. Bila dicatat lunas saat input, tanda lunasnya saja yang dilepas.
     */
    suspend fun unpay(debtId: Long)
}

interface IncomePlanRepository {
    fun observe(): Flow<List<IncomePlan>>
    suspend fun get(id: Long): IncomePlan?
    suspend fun save(id: Long?, draft: IncomePlanDraft): Long
    suspend fun delete(id: Long)
}

/** Rencana pengeluaran Future (dokumen 09 §2.3b). Bentuknya sama dengan [IncomePlanRepository]. */
interface ExpensePlanRepository {
    fun observe(): Flow<List<ExpensePlan>>
    suspend fun get(id: Long): ExpensePlan?
    suspend fun save(id: Long?, draft: ExpensePlanDraft): Long
    suspend fun delete(id: Long)
}

/**
 * Transaksi berulang (lihat [RecurringRule]). Aturannya hanya pengingat tagihan: kejadian yang sudah jatuh tempo muncul
 * sebagai [RecurringBill] sampai dibayar, dan baru menjadi transaksi lewat [pay].
 */
/** Impian: barang atau tujuan dengan harga, target waktu, prioritas, dan foto opsional. */
interface GoalRepository {
    /** Diurutkan menurut prioritas (primer dulu), lalu menurut urutan dibuat. */
    fun observe(): Flow<List<Goal>>
    suspend fun get(id: Long): Goal?

    /** Isi foto dalam bentuk JPEG, atau null bila impian tidak punya foto. */
    suspend fun photo(goalId: Long): ByteArray?
    suspend fun save(id: Long?, draft: GoalDraft): Long
    suspend fun delete(id: Long)
}

/** Batas pengeluaran per kategori, dengan periode harian, mingguan, atau bulanan. */
interface SpendLimitRepository {
    /** Status setiap batas untuk periode yang memuat [today]. Ikut berubah saat transaksi atau batas diubah. */
    fun observeStatuses(today: LocalDate): Flow<List<SpendLimitStatus>>
    suspend fun get(id: Long): SpendLimit?
    suspend fun save(id: Long?, draft: SpendLimitDraft): Long
    suspend fun delete(id: Long)
}

interface RecurringRepository {
    fun observe(): Flow<List<RecurringRule>>
    suspend fun get(id: Long): RecurringRule?
    suspend fun save(id: Long?, draft: RecurringDraft): Long
    /** Hapus aturannya saja. Transaksi yang sudah dicatat tetap ada. */
    suspend fun delete(id: Long)
    /** Tagihan bulan-bulan yang sudah tiba pada [today] dan belum dibayar, diurutkan dari periode terlama. */
    fun observePending(today: LocalDate): Flow<List<RecurringBill>>
    /**
     * Membayar satu periode: membuat transaksi pemasukan atau pengeluaran sesuai aturan, dengan waktu [occurredAt]
     * (epoch milidetik) yang dipilih pengguna. Gagal bila periodenya belum tiba atau sudah pernah dibayar.
     */
    suspend fun pay(ruleId: Long, period: YearMonth, occurredAt: Long)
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

    /** Berkas sementara untuk cadangan yang baru dibuat, sebelum pengguna memilih lokasi. Berkas lama yang tersisa dihapus. */
    fun newPending(): java.io.File

    /** Menyalin berkas sementara [source] ke [location] yang dipilih pengguna. Berkas sementara tidak dihapus di sini. */
    fun copyTo(source: java.io.File, location: String)
}

interface BackupRepository {
    fun newRecoveryCode(): String
    fun normalizeRecoveryCode(input: String): String?
    fun isEncrypted(bytes: ByteArray): Boolean

    /**
     * Menulis berkas cadangan ke [sink] sedikit demi sedikit, tanpa menyimpan seluruh berkas di memori. Kesalahan
     * (termasuk batas ukuran) dilempar sebagai UserMessageException; isi [sink] yang sudah tertulis harus dibuang pemanggil.
     */
    suspend fun writeBackup(
        sink: java.io.OutputStream,
        encrypt: Boolean,
        secret: CharArray?,
        secretKind: BackupSecretKind?,
        includeCredentials: Boolean,
    )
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
