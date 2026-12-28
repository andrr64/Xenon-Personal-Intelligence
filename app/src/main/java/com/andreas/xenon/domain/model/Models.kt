package com.andreas.xenon.domain.model

import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.result.UserMsg
import com.andreas.xenon.core.time.TimeRange

enum class WalletType { CASH, BANK, EWALLET, SAVINGS, OTHER }

enum class TxType { INCOME, EXPENSE, TRANSFER }

enum class CategoryKind { INCOME, EXPENSE }

data class Wallet(
    val id: Long,
    val name: String,
    val type: WalletType,
    val colorHex: String?,
    val isArchived: Boolean,
    /** Mata uang bawaan dompet. Formulir transaksi memakainya sebagai pilihan awal. */
    val currency: Currency = Currency.IDR,
)

data class WalletWithBalance(val wallet: Wallet, val balance: Money)

data class WalletDraft(
    val name: String,
    val type: WalletType,
    val initialBalance: Money,
    val colorHex: String?,
)

data class Category(
    val id: Long,
    val name: String,
    val kind: CategoryKind,
    val iconKey: String,
    val colorHex: String?,
    val systemKey: String?,
    val isArchived: Boolean,
)

data class CategorySplit(
    val categoryId: Long,
    val amount: Money,
)

data class TransactionRecord(
    val id: Long,
    val type: TxType,
    val amount: Money,
    val walletId: Long,
    val toWalletId: Long?,
    val categoryId: Long?,
    val note: String,
    val occurredAt: Long,
    val createdAt: Long,
    val updatedAt: Long,
    /** Lampiran ikut disimpan saat transaksi dihapus, supaya bisa dipulihkan lewat Batalkan. */
    val attachments: List<AttachmentFile> = emptyList(),
    /** Mata uang asal dan kurs yang dipakai saat transaksi dicatat. [amount] tetap dalam rupiah. */
    val fx: TxFx = TxFx.RUPIAH,
    /** Rincian pembagian kategori untuk transaksi multi-kategori. */
    val splits: List<CategorySplit> = emptyList(),
)

data class TransactionDraft(
    val type: TxType,
    val amount: Money,
    val walletId: Long,
    val toWalletId: Long?,
    val categoryId: Long?,
    val note: String,
    val occurredAt: Long,
    /** Lampiran baru yang dipilih di form. Disimpan bersama transaksi dalam satu transaksi database. */
    val newAttachments: List<AttachmentFile> = emptyList(),
    /** Lampiran lama yang dihapus di form. Baru benar-benar hilang saat disimpan. */
    val removedAttachmentIds: Set<Long> = emptySet(),
    /** Mata uang asal dan kurs. [amount] dihitung dari sini di formulir, jadi selalu dalam rupiah. */
    val fx: TxFx = TxFx.RUPIAH,
    /** Rincian pembagian kategori untuk transaksi multi-kategori. */
    val splits: List<CategorySplit> = emptyList(),
)

/** Isi satu lampiran. Bisa berupa berkas yang baru dipilih, atau yang dibaca dari database. */
class AttachmentFile(val fileName: String, val mimeType: String, val bytes: ByteArray)

/** Metadata lampiran untuk daftar, tanpa isi file. */
data class TransactionAttachment(
    val id: Long,
    val transactionId: Long,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val createdAt: Long,
)

/** Baris daftar transaksi, sudah digabung dengan nama wallet dan kategori. */
data class TransactionItem(
    val id: Long,
    val type: TxType,
    val amount: Money,
    val occurredAt: Long,
    val note: String,
    val walletId: Long,
    val walletName: String,
    val toWalletId: Long?,
    val toWalletName: String?,
    val categoryId: Long?,
    val categoryName: String?,
    val iconKey: String?,
    val colorHex: String?,
    /** Mata uang asal dan nominalnya dalam satuan terkecil. Rupiah bila [currency] = IDR. */
    val currency: Currency = Currency.IDR,
    val originalAmount: Long? = null,
)

/** Baris ringkas untuk statistik. */
data class StatRow(
    val type: TxType,
    val amount: Money,
    val occurredAt: Long,
    val categoryId: Long?,
    val categoryName: String?,
    val iconKey: String?,
    val colorHex: String?,
)

data class QuarterTotals(val income: List<Money>, val expense: List<Money>) {
    companion object {
        val EMPTY = QuarterTotals(List(4) { Money.ZERO }, List(4) { Money.ZERO })
    }
}

data class TxFilter(
    val type: TxType? = null,
    val walletId: Long? = null,
    val range: TimeRange = TimeRange.ALL,
)

/** Penyedia AI. Alamat resmi tiap penyedia ada di lapisan data (ProviderEndpoints), bukan di domain. */
enum class AiProviderId { OPENAI, GEMINI, CLAUDE, OPENROUTER, CUSTOM_OPENAI }

enum class CredentialStatus { ACTIVE, COOLING_DOWN, EXHAUSTED, INVALID }

data class AiCredential(
    val id: Long,
    val provider: AiProviderId,
    val label: String,
    val apiKey: String,
    val baseUrl: String?,
    val priority: Int,
    val enabled: Boolean,
    val status: CredentialStatus,
    val cooldownUntil: Long?,
    val failCount: Int,
    val lastError: String?,
) {
    /** API key tidak boleh ikut tercetak lewat toString (dokumen 05 §3). */
    override fun toString(): String = "AiCredential(id=$id, provider=$provider, label=$label)"
}

data class AiConfig(val activeProvider: AiProviderId, val model: String?)

data class AiTestResult(
    val ok: Boolean,
    val message: UserMsg,
    val model: String?,
    val latencyMs: Long?,
)

/** Jenis rahasia cadangan. Disimpan di header berkas agar pemulihan tidak menebak. */
enum class BackupSecretKind(val code: Int) {
    RECOVERY_CODE(1),
    PASSWORD(2),
}

interface OpenedBackup {
    val preview: BackupPreview
}

/** Status kompatibilitas berkas cadangan terhadap versi aplikasi dan skema saat ini. */
enum class BackupCompatibility {
    COMPATIBLE,
    COMPATIBLE_WITH_WARNINGS,
}

/** Status verifikasi integritas berkas cadangan. */
enum class BackupIntegrityStatus {
    VERIFIED_ENCRYPTED,
    VERIFIED_CHECKSUM,
    UNVERIFIED_LEGACY,
}

/** Jenis peringatan kondisi spesial saat membuka berkas cadangan (tidak memblokir pemulihan). */
enum class BackupWarningKind {
    LEGACY_FORMAT,
    NEWER_APP_VERSION,
    NEWER_DB_SCHEMA,
    OLDER_DB_SCHEMA,
    DIFFERENT_BUILD_TYPE,
    UNKNOWN_OPTIONAL_FEATURES,
    FUTURE_TIMESTAMP,
}

data class BackupPreview(
    val createdAt: Long,
    val walletCount: Int,
    val categoryCount: Int,
    val transactionCount: Int,
    val credentialCount: Int,
    val earliestMillis: Long?,
    val latestMillis: Long?,
    val netWorth: Money,
    val encrypted: Boolean,
    val formatVersion: Int = 1,
    val appVersion: String = "",
    val appVersionCode: Int? = null,
    val dbSchemaVersion: Int? = null,
    val backupId: String? = null,
    val integrity: BackupIntegrityStatus = BackupIntegrityStatus.UNVERIFIED_LEGACY,
    val compatibility: BackupCompatibility = BackupCompatibility.COMPATIBLE,
    val warnings: List<BackupWarningKind> = emptyList(),
    val goalCount: Int = 0,
    val spendLimitCount: Int = 0,
    val debtCount: Int = 0,
    val attachmentCount: Int = 0,
)

/** Pilihan tema tampilan. SYSTEM mengikuti pengaturan terang/gelap ponsel. Teksnya ada di layar pengaturan. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }
