package com.andreas.smartmoney.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

/**
 * Versi skema Room. Naik setiap tabel atau kolom berubah, dan wajib ada migrasi serta berkas skema JSON di folder `app/schemas/`.
 * Riwayat: 1 = tabel awal (dompet, kategori, transaksi, kredensial dan konfigurasi AI);
 * 2 = tambah income_plans, debt_plans, debts; 3 = tambah recurring_rules dan recurring_postings;
 * 4 = tambah expense_plans dan plan_off_months; 5 = tambah transaction_attachments (lampiran transaksi);
 * 6 = tambah debt_payment_batches dan debt_payments (pembayaran hutang sebagian);
 * 7 = tambah goals dan goal_photos (impian);
 * 8 = tambah spend_limits (batas pengeluaran per kategori).
 * Bukan versi format cadangan (dokumen 04 §5.3).
 */
const val DB_SCHEMA_VERSION = 8

@Database(
    entities = [
        WalletEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        AiCredentialEntity::class,
        AiProviderConfigEntity::class,
        IncomePlanEntity::class,
        DebtPlanEntity::class,
        DebtEntity::class,
        DebtPaymentBatchEntity::class,
        DebtPaymentEntity::class,
        RecurringRuleEntity::class,
        RecurringPostingEntity::class,
        ExpensePlanEntity::class,
        PlanOffMonthEntity::class,
        TransactionAttachmentEntity::class,
        GoalEntity::class,
        GoalPhotoEntity::class,
        SpendLimitEntity::class,
    ],
    version = DB_SCHEMA_VERSION,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun walletDao(): WalletDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun transactionAttachmentDao(): TransactionAttachmentDao
    abstract fun aiDao(): AiDao
    abstract fun incomePlanDao(): IncomePlanDao
    abstract fun expensePlanDao(): ExpensePlanDao
    abstract fun planOffMonthDao(): PlanOffMonthDao
    abstract fun debtPlanDao(): DebtPlanDao
    abstract fun debtDao(): DebtDao
    abstract fun debtPaymentDao(): DebtPaymentDao
    abstract fun debtPaymentBatchDao(): DebtPaymentBatchDao
    abstract fun recurringDao(): RecurringDao
    abstract fun goalDao(): GoalDao
    abstract fun goalPhotoDao(): GoalPhotoDao
    abstract fun spendLimitDao(): SpendLimitDao
}

/**
 * Membuka database terenkripsi SQLCipher dengan DEK sebagai raw key (ADR-002, ADR-003).
 * Raw key `x'<64 hex>'` melewati PBKDF2 bawaan SQLCipher (≈ 1,7 detik vs ≈ 0,1 detik).
 */
object DatabaseFactory {
    const val FILE_NAME = "smartmoney.db"

    @Volatile
    private var nativeLoaded = false

    private fun ensureNativeLoaded() {
        if (nativeLoaded) return
        synchronized(this) {
            if (!nativeLoaded) {
                System.loadLibrary("sqlcipher")
                nativeLoaded = true
            }
        }
    }

    /** Room membuka database secara lazy. Passphrase selalu salinan baru (lihat ADR-002). */
    fun open(context: Context, dek: ByteArray): AppDatabase {
        ensureNativeLoaded()
        return Room.databaseBuilder(context, AppDatabase::class.java, FILE_NAME)
            .openHelperFactory(SupportOpenHelperFactory(rawKeyPassphrase(dek)))
            .addMigrations(
                MIGRATION_1_2,
                MIGRATION_2_3,
                MIGRATION_3_4,
                MIGRATION_4_5,
                MIGRATION_5_6,
                MIGRATION_6_7,
                MIGRATION_7_8,
            )
            .build()
    }

    fun delete(context: Context) {
        context.deleteDatabase(FILE_NAME)
    }

    internal fun rawKeyPassphrase(dek: ByteArray): ByteArray {
        val hex = dek.joinToString("") { "%02x".format(it) }
        return "x'$hex'".toByteArray(Charsets.US_ASCII)
    }
}

/**
 * Kategori bawaan (dokumen 02 §6.1). systemKey tetap; kunci ikon hanya boleh ditambah.
 * Nama tidak disimpan di sini: nama diterjemahkan lewat resource di lapisan aplikasi (lihat di/SeedNames.kt).
 */
object CategorySeeds {
    data class Seed(val systemKey: String, val kind: String, val iconKey: String, val order: Int)

    val all: List<Seed> = listOf(
        Seed("expense_food", "EXPENSE", "food", 1),
        Seed("expense_transport", "EXPENSE", "transport", 2),
        Seed("expense_shopping", "EXPENSE", "shopping", 3),
        Seed("expense_bills", "EXPENSE", "bills", 4),
        Seed("expense_entertainment", "EXPENSE", "entertainment", 5),
        Seed("expense_health", "EXPENSE", "health", 6),
        Seed("expense_education", "EXPENSE", "education", 7),
        Seed("expense_other", "EXPENSE", "other", 8),
        Seed("income_salary", "INCOME", "salary", 1),
        Seed("income_bonus", "INCOME", "bonus", 2),
        Seed("income_gift", "INCOME", "gift", 3),
        Seed("income_other", "INCOME", "other", 4),
    )
}
