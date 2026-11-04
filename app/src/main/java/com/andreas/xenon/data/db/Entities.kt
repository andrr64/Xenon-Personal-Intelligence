package com.andreas.xenon.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Tabel sesuai dokumen 02 §2. Uang disimpan sebagai Long (minor unit). */

@Entity(tableName = "wallets")
data class WalletEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String,
    val initialBalance: Long,
    val currency: String = "IDR",
    val colorHex: String?,
    val isArchived: Boolean = false,
    val createdAt: Long,
)

@Entity(
    tableName = "categories",
    indices = [
        Index(value = ["systemKey"], unique = true),
        Index(value = ["kind", "name"], unique = true),
    ],
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: String,
    val iconKey: String,
    val colorHex: String?,
    val systemKey: String?,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long,
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = WalletEntity::class,
            parentColumns = ["id"],
            childColumns = ["walletId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = WalletEntity::class,
            parentColumns = ["id"],
            childColumns = ["toWalletId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["occurredAt"]),
        Index(value = ["walletId", "occurredAt"]),
        Index(value = ["toWalletId"]),
        Index(value = ["categoryId", "occurredAt"]),
    ],
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val amount: Long,
    val walletId: Long,
    val toWalletId: Long?,
    val categoryId: Long?,
    val note: String = "",
    val occurredAt: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val source: String = "USER",
    /** Mata uang nominal yang dimasukkan pengguna. Rupiah bila transaksi tidak memakai kurs. */
    @ColumnInfo(defaultValue = "'IDR'") val currency: String = "IDR",
    /** Nominal dalam [currency] dengan satuan terkecil. Null untuk transaksi rupiah. */
    val originalAmount: Long? = null,
    /** Kurs rupiah per satuan [currency], disimpan sebagai teks supaya presisinya tidak hilang. */
    val idrPerUnit: String? = null,
    /** AUTO, CACHE, atau MANUAL (lihat RateSource). */
    val rateSource: String? = null,
)

/**
 * Lampiran satu transaksi: file apa pun, disimpan di dalam database terenkripsi. Ikut terhapus bersama transaksinya.
 * Batas ukuran dan jumlah ada di TransactionRules.
 */
@Entity(
    tableName = "transaction_attachments",
    foreignKeys = [
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["transactionId"])],
)
data class TransactionAttachmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val transactionId: Long,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val data: ByteArray,
    val createdAt: Long,
)

/**
 * Alokasi nominal per kategori untuk transaksi multi-kategori (versi 12).
 * Jika transaksi memiliki lebih dari satu kategori, rincian nominal tiap kategori disimpan di sini.
 */
@Entity(
    tableName = "transaction_categories",
    foreignKeys = [
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["transactionId"]),
        Index(value = ["categoryId"]),
    ],
)
data class TransactionCategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val transactionId: Long,
    val categoryId: Long,
    val amount: Long,
)

@Entity(tableName = "ai_credentials", indices = [Index(value = ["provider", "priority"])])
data class AiCredentialEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val provider: String,
    val label: String,
    val apiKey: String,
    val baseUrl: String?,
    val priority: Int,
    val enabled: Boolean = true,
    val status: String = "ACTIVE",
    val cooldownUntil: Long? = null,
    val failCount: Int = 0,
    val lastError: String? = null,
    val lastUsedAt: Long? = null,
    val createdAt: Long,
)

@Entity(tableName = "ai_provider_configs")
data class AiProviderConfigEntity(
    @PrimaryKey val provider: String,
    val model: String?,
)

/** Rencana pemasukan (dokumen 09 §2.3). Bulan disimpan sebagai yyyyMM, misalnya 202610. */
@Entity(tableName = "income_plans")
data class IncomePlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val amount: Long,
    val startMonth: Int,
    val endMonth: Int,
    val createdAt: Long,
)

/** Rencana pengeluaran (dokumen 09 §2.3b). Bentuknya sama dengan [IncomePlanEntity]. */
@Entity(tableName = "expense_plans")
data class ExpensePlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val amount: Long,
    val startMonth: Int,
    val endMonth: Int,
    val createdAt: Long,
)

/** Jenis rencana untuk [PlanOffMonthEntity.kind]. */
object PlanKind {
    const val INCOME = "INCOME"
    const val EXPENSE = "EXPENSE"
}

/**
 * Bulan nonaktif sebuah rencana pemasukan atau pengeluaran (dokumen 09 §2.3a). Tanpa baris, bulan itu berlaku.
 * Tidak ada kunci asing karena induknya dua tabel berbeda; penghapusan rencana membersihkannya di repositori.
 */
@Entity(tableName = "plan_off_months", primaryKeys = ["kind", "planId", "month"])
data class PlanOffMonthEntity(
    val kind: String,
    val planId: Long,
    /** Bulan disimpan sebagai yyyyMM, sama seperti kolom bulan lainnya. */
    val month: Int,
)

/** Induk cicilan (dokumen 09 §1.1). Setiap cicilan adalah baris [DebtEntity]. */
@Entity(tableName = "debt_plans")
data class DebtPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String,
    val creditor: String,
    val category: String,
    val urgency: String,
    val principal: Long,
    val interestBps: Int,
    val tenor: Int,
    val firstDueEpochDay: Long,
    val createdAt: Long,
)

/**
 * Hutang sekali bayar ([planId] null) atau satu cicilan ([planId] terisi). Jatuh tempo disimpan sebagai
 * epochDay agar tidak bergantung zona waktu. Lunas ditandai [paidAt]; jumlah yang sudah dibayar sebagian ada di
 * [DebtPaymentEntity]. [paymentTransactionId] adalah kolom lama (v5) dan tidak lagi diisi; baris baru selalu null.
 */
@Entity(
    tableName = "debts",
    foreignKeys = [
        ForeignKey(
            entity = DebtPlanEntity::class,
            parentColumns = ["id"],
            childColumns = ["planId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["paymentTransactionId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["planId"]),
        Index(value = ["dueEpochDay"]),
        Index(value = ["paymentTransactionId"], unique = true),
    ],
)
data class DebtEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val planId: Long?,
    val installmentNo: Int?,
    val title: String,
    val description: String,
    val creditor: String,
    val urgency: String,
    val amount: Long,
    val dueEpochDay: Long,
    val paidAt: Long?,
    val paymentTransactionId: Long?,
    val createdAt: Long,
)

/**
 * Satu aksi bayar: parsial ke satu hutang, atau merata ke beberapa hutang. Membatalkan aksi ini membatalkan semua
 * anaknya ([DebtPaymentEntity]) beserta transaksinya.
 */
@Entity(tableName = "debt_payment_batches")
data class DebtPaymentBatchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val createdAt: Long,
)

/**
 * Bagian pembayaran untuk satu hutang: satu transaksi pengeluaran dan jumlahnya. Jumlah yang sudah dibayar sebuah
 * hutang adalah total [amount] barisnya. Hutang lunas ketika totalnya sama dengan jumlah hutang.
 */
@Entity(
    tableName = "debt_payments",
    foreignKeys = [
        ForeignKey(
            entity = DebtPaymentBatchEntity::class,
            parentColumns = ["id"],
            childColumns = ["batchId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = DebtEntity::class,
            parentColumns = ["id"],
            childColumns = ["debtId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["batchId"]),
        Index(value = ["debtId"]),
        Index(value = ["transactionId"], unique = true),
    ],
)
data class DebtPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val batchId: Long,
    val debtId: Long,
    val transactionId: Long,
    val amount: Long,
    val paidAt: Long,
)

/** Aturan transaksi berulang (dokumen 09 §4). Periode disimpan sebagai tahun*100+bulan, seperti rencana pemasukan. */
@Entity(tableName = "recurring_rules")
data class RecurringRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val title: String,
    val amount: Long,
    val walletId: Long,
    val categoryId: Long?,
    val startMonth: Int,
    val endMonth: Int,
    val dayOfMonth: Int,
    val createdAt: Long,
)

/**
 * Satu kejadian yang sudah dicatat. Unik per (aturan, periode) agar tidak tercatat dua kali. Transaksi yang dibuat
 * tidak dikaitkan dengan kunci asing supaya menghapus transaksi tidak mengubah catatan kejadian.
 */
@Entity(
    tableName = "recurring_postings",
    foreignKeys = [
        ForeignKey(
            entity = RecurringRuleEntity::class,
            parentColumns = ["id"],
            childColumns = ["ruleId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["ruleId", "period"], unique = true)],
)
data class RecurringPostingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ruleId: Long,
    val period: Int,
    val transactionId: Long?,
    val postedAt: Long,
)

/**
 * Impian. Target waktu disimpan di dua kolom opsional: [targetMonth] (format YYYYMM, lihat `toKey`) untuk target bulan,
 * atau [targetEpochDay] untuk target tanggal. Keduanya null bila impian tidak punya target.
 */
@Entity(tableName = "goals")
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String,
    val amount: Long,
    val priority: String,
    val targetMonth: Int?,
    val targetEpochDay: Long?,
    val createdAt: Long,
)

/**
 * Foto impian dalam JPEG yang sudah diperkecil. Satu impian paling banyak satu foto. Menghapus impian ikut
 * menghapus fotonya.
 */
@Entity(
    tableName = "goal_photos",
    foreignKeys = [
        ForeignKey(
            entity = GoalEntity::class,
            parentColumns = ["id"],
            childColumns = ["goalId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class GoalPhotoEntity(
    @PrimaryKey val goalId: Long,
    val mimeType: String,
    val sizeBytes: Long,
    val data: ByteArray,
)

/**
 * Batas pengeluaran untuk satu kategori. [period] berisi nama `SpendLimitPeriod`. Satu kategori hanya boleh punya satu
 * batas, dijaga oleh indeks unik. Menghapus kategori ikut menghapus batasnya.
 */
@Entity(
    tableName = "spend_limits",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["categoryId"], unique = true)],
)
data class SpendLimitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long,
    val amount: Long,
    val period: String,
    val createdAt: Long,
)
