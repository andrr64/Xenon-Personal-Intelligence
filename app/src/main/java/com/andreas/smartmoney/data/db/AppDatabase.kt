package com.andreas.smartmoney.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

/**
 * Versi skema Room. Naik setiap tabel atau kolom berubah, dan wajib ada migrasi serta berkas skema JSON di folder `app/schemas/`.
 * Riwayat: 1 = tabel awal (dompet, kategori, transaksi, kredensial dan konfigurasi AI);
 * 2 = tambah income_plans, debt_plans, debts; 3 = tambah recurring_rules dan recurring_postings;
 * 4 = tambah expense_plans dan plan_off_months; 5 = tambah transaction_attachments (lampiran transaksi).
 * Bukan versi format cadangan (dokumen 04 §5.3).
 */
const val DB_SCHEMA_VERSION = 5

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
        RecurringRuleEntity::class,
        RecurringPostingEntity::class,
        ExpensePlanEntity::class,
        PlanOffMonthEntity::class,
        TransactionAttachmentEntity::class,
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
    abstract fun recurringDao(): RecurringDao
}

/**
 * v1 -> v2: menambah rencana pemasukan (Future) dan hutang (dokumen 09 §3). Data lama tidak disentuh.
 * Skema harus sama persis dengan yang dihasilkan Room (app/schemas/.../2.json).
 */
val MIGRATION_1_2: Migration = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `income_plans` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`label` TEXT NOT NULL, `amount` INTEGER NOT NULL, `startMonth` INTEGER NOT NULL, " +
                "`endMonth` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `debt_plans` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`title` TEXT NOT NULL, `description` TEXT NOT NULL, `creditor` TEXT NOT NULL, " +
                "`category` TEXT NOT NULL, `urgency` TEXT NOT NULL, `principal` INTEGER NOT NULL, " +
                "`interestBps` INTEGER NOT NULL, `tenor` INTEGER NOT NULL, " +
                "`firstDueEpochDay` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `debts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`planId` INTEGER, `installmentNo` INTEGER, `title` TEXT NOT NULL, " +
                "`description` TEXT NOT NULL, `creditor` TEXT NOT NULL, `urgency` TEXT NOT NULL, " +
                "`amount` INTEGER NOT NULL, `dueEpochDay` INTEGER NOT NULL, `paidAt` INTEGER, " +
                "`paymentTransactionId` INTEGER, `createdAt` INTEGER NOT NULL, " +
                "FOREIGN KEY(`planId`) REFERENCES `debt_plans`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT, " +
                "FOREIGN KEY(`paymentTransactionId`) REFERENCES `transactions`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE RESTRICT)",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_debts_planId` ON `debts` (`planId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_debts_dueEpochDay` ON `debts` (`dueEpochDay`)")
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_debts_paymentTransactionId` " +
                "ON `debts` (`paymentTransactionId`)",
        )
    }
}

/**
 * v2 -> v3: menambah transaksi berulang (aturan dan kejadian yang sudah dicatat). Data lama tidak disentuh.
 */
val MIGRATION_2_3: Migration = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // SQL di sini harus sama dengan yang dihasilkan Room (app/schemas/.../3.json).
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `recurring_rules` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`type` TEXT NOT NULL, `title` TEXT NOT NULL, `amount` INTEGER NOT NULL, " +
                "`walletId` INTEGER NOT NULL, `categoryId` INTEGER, `startMonth` INTEGER NOT NULL, " +
                "`endMonth` INTEGER NOT NULL, `dayOfMonth` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `recurring_postings` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`ruleId` INTEGER NOT NULL, `period` INTEGER NOT NULL, `transactionId` INTEGER, " +
                "`postedAt` INTEGER NOT NULL, " +
                "FOREIGN KEY(`ruleId`) REFERENCES `recurring_rules`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)",
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_recurring_postings_ruleId_period` " +
                "ON `recurring_postings` (`ruleId`, `period`)",
        )
    }
}

/**
 * v3 -> v4: menambah rencana pengeluaran dan bulan nonaktif rencana (dokumen 09 §3). Data lama tidak disentuh.
 */
val MIGRATION_3_4: Migration = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // SQL di sini harus sama dengan yang dihasilkan Room (app/schemas/.../4.json).
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `expense_plans` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`label` TEXT NOT NULL, `amount` INTEGER NOT NULL, `startMonth` INTEGER NOT NULL, " +
                "`endMonth` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `plan_off_months` (`kind` TEXT NOT NULL, `planId` INTEGER NOT NULL, " +
                "`month` INTEGER NOT NULL, PRIMARY KEY(`kind`, `planId`, `month`))",
        )
    }
}

/**
 * v4 -> v5: menambah lampiran transaksi. Data lama tidak disentuh. SQL harus sama dengan yang dihasilkan Room
 * (app/schemas/.../5.json).
 */
val MIGRATION_4_5: Migration = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `transaction_attachments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`transactionId` INTEGER NOT NULL, `fileName` TEXT NOT NULL, `mimeType` TEXT NOT NULL, " +
                "`sizeBytes` INTEGER NOT NULL, `data` BLOB NOT NULL, `createdAt` INTEGER NOT NULL, " +
                "FOREIGN KEY(`transactionId`) REFERENCES `transactions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_transaction_attachments_transactionId` " +
                "ON `transaction_attachments` (`transactionId`)",
        )
    }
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
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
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
