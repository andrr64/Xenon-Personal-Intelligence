package com.andreas.xenon.data.db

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
 * 8 = tambah spend_limits (batas pengeluaran per kategori);
 * 9 = mata uang transaksi (kolom currency, originalAmount, idrPerUnit, rateSource) dan cache kurs exchange_rates;
 * 10 = hutang yang dinonaktifkan per bulan di proyeksi Masa depan (debt_off_months);
 * 11 = pengurangan nominal per item per bulan di proyeksi Masa depan (month_reductions);
 * 12 = alokasi nominal per kategori untuk transaksi multi-kategori (transaction_categories);
 * 13 = tambah kolom opsional anchorDay pada spend_limits untuk siklus batas per tanggal (1–31);
 * 14 = tambah kolom opsional anchorEpochDay pada spend_limits untuk tanggal mulai siklus custom mingguan/bulanan.
 * Bukan versi format cadangan (dokumen 04 §5.3).
 */
const val DB_SCHEMA_VERSION = 14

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
        ExchangeRateEntity::class,
        DebtOffMonthEntity::class,
        MonthReductionEntity::class,
        TransactionCategoryEntity::class,
    ],
    version = DB_SCHEMA_VERSION,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun walletDao(): WalletDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun exchangeRateDao(): ExchangeRateDao
    abstract fun debtOffMonthDao(): DebtOffMonthDao
    abstract fun monthReductionDao(): MonthReductionDao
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
                MIGRATION_8_9,
                MIGRATION_9_10,
                MIGRATION_10_11,
                MIGRATION_11_12,
                MIGRATION_12_13,
                MIGRATION_13_14,
            )
            .build()
    }

    fun delete(context: Context) {
        context.deleteDatabase(FILE_NAME)
    }

    private val HEX_CHARS_LOWER = byteArrayOf(
        '0'.code.toByte(), '1'.code.toByte(), '2'.code.toByte(), '3'.code.toByte(),
        '4'.code.toByte(), '5'.code.toByte(), '6'.code.toByte(), '7'.code.toByte(),
        '8'.code.toByte(), '9'.code.toByte(), 'a'.code.toByte(), 'b'.code.toByte(),
        'c'.code.toByte(), 'd'.code.toByte(), 'e'.code.toByte(), 'f'.code.toByte(),
    )

    internal fun rawKeyPassphrase(dek: ByteArray): ByteArray {
        val out = ByteArray(dek.size * 2 + 3)
        out[0] = 'x'.code.toByte()
        out[1] = '\''.code.toByte()
        var outIdx = 2
        for (b in dek) {
            val v = b.toInt() and 0xFF
            out[outIdx++] = HEX_CHARS_LOWER[v ushr 4]
            out[outIdx++] = HEX_CHARS_LOWER[v and 0x0F]
        }
        out[outIdx] = '\''.code.toByte()
        return out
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
