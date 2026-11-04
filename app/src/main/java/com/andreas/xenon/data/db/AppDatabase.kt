package com.andreas.xenon.data.db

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
 * 4 = tambah expense_plans dan plan_off_months; 5 = tambah transaction_attachments (lampiran transaksi);
 * 6 = tambah debt_payment_batches dan debt_payments (pembayaran hutang sebagian);
 * 7 = tambah goals dan goal_photos (impian);
 * 8 = tambah spend_limits (batas pengeluaran per kategori);
 * 9 = mata uang transaksi (kolom currency, originalAmount, idrPerUnit, rateSource) dan cache kurs exchange_rates;
 * 10 = hutang yang dinonaktifkan per bulan di proyeksi Masa depan (debt_off_months);
 * 11 = pengurangan nominal per item per bulan di proyeksi Masa depan (month_reductions);
 * 12 = alokasi nominal per kategori untuk transaksi multi-kategori (transaction_categories).
 * Bukan versi format cadangan (dokumen 04 §5.3).
 */
const val DB_SCHEMA_VERSION = 12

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
 * v5 -> v6: pembayaran hutang sebagian. Pelunasan lama (satu transaksi per hutang) dipindahkan menjadi satu aksi bayar
 * dengan satu anak, sehingga hasilnya sama seperti sebelumnya. Kolom debts.paymentTransactionId dibiarkan dan dikosongkan,
 * karena mengubah tabel debts (induk FK) berisiko di SQLite. SQL harus sama dengan yang dihasilkan Room (app/schemas/.../6.json).
 */
val MIGRATION_5_6: Migration = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `debt_payment_batches` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`label` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `debt_payments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`batchId` INTEGER NOT NULL, `debtId` INTEGER NOT NULL, `transactionId` INTEGER NOT NULL, " +
                "`amount` INTEGER NOT NULL, `paidAt` INTEGER NOT NULL, " +
                "FOREIGN KEY(`batchId`) REFERENCES `debt_payment_batches`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
                "FOREIGN KEY(`debtId`) REFERENCES `debts`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , " +
                "FOREIGN KEY(`transactionId`) REFERENCES `transactions`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_debt_payments_batchId` ON `debt_payments` (`batchId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_debt_payments_debtId` ON `debt_payments` (`debtId`)")
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_debt_payments_transactionId` ON `debt_payments` (`transactionId`)",
        )
        // Satu pelunasan lama menjadi satu aksi bayar. Id-nya memakai id hutang, karena tiap hutang hanya punya satu.
        db.execSQL(
            "INSERT INTO `debt_payment_batches` (`id`, `label`, `createdAt`) " +
                "SELECT `id`, `title`, `paidAt` FROM `debts` WHERE `paymentTransactionId` IS NOT NULL",
        )
        db.execSQL(
            "INSERT INTO `debt_payments` (`id`, `batchId`, `debtId`, `transactionId`, `amount`, `paidAt`) " +
                "SELECT `id`, `id`, `id`, `paymentTransactionId`, `amount`, `paidAt` FROM `debts` " +
                "WHERE `paymentTransactionId` IS NOT NULL",
        )
        db.execSQL("UPDATE `debts` SET `paymentTransactionId` = NULL WHERE `paymentTransactionId` IS NOT NULL")
    }
}

/**
 * v6 -> v7: menambah impian (goals) dan fotonya (goal_photos). Data lama tidak disentuh. SQL harus sama dengan yang
 * dihasilkan Room (app/schemas/.../7.json).
 */
val MIGRATION_6_7: Migration = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `goals` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`title` TEXT NOT NULL, `description` TEXT NOT NULL, `amount` INTEGER NOT NULL, " +
                "`priority` TEXT NOT NULL, `targetMonth` INTEGER, `targetEpochDay` INTEGER, " +
                "`createdAt` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `goal_photos` (`goalId` INTEGER PRIMARY KEY NOT NULL, " +
                "`mimeType` TEXT NOT NULL, `sizeBytes` INTEGER NOT NULL, `data` BLOB NOT NULL, " +
                "FOREIGN KEY(`goalId`) REFERENCES `goals`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
    }
}

/**
 * v7 -> v8: menambah batas pengeluaran per kategori (spend_limits). Data lama tidak disentuh. SQL harus sama dengan yang
 * dihasilkan Room (app/schemas/.../8.json).
 */
val MIGRATION_7_8: Migration = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `spend_limits` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`categoryId` INTEGER NOT NULL, `amount` INTEGER NOT NULL, `period` TEXT NOT NULL, " +
                "`createdAt` INTEGER NOT NULL, " +
                "FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_spend_limits_categoryId` ON `spend_limits` (`categoryId`)")
    }
}

/**
 * Mata uang transaksi dan cache kurs (versi 9). Transaksi lama dianggap rupiah tanpa kurs. Kolom baru bersifat nullable
 * selain [currency], jadi data lama tidak berubah. Skema ini tidak bisa dibuka versi aplikasi sebelumnya; pemulihan
 * ke versi lama lewat cadangan (lihat docs/versioning.md bagian 6).
 */
val MIGRATION_8_9: Migration = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `transactions` ADD COLUMN `currency` TEXT NOT NULL DEFAULT 'IDR'")
        db.execSQL("ALTER TABLE `transactions` ADD COLUMN `originalAmount` INTEGER")
        db.execSQL("ALTER TABLE `transactions` ADD COLUMN `idrPerUnit` TEXT")
        db.execSQL("ALTER TABLE `transactions` ADD COLUMN `rateSource` TEXT")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `exchange_rates` (`currency` TEXT NOT NULL, `date` TEXT NOT NULL, " +
                "`idrPerUnit` TEXT NOT NULL, `sourceDate` TEXT NOT NULL, `source` TEXT NOT NULL, " +
                "PRIMARY KEY(`currency`, `date`))",
        )
    }
}

/**
 * Hutang yang dinonaktifkan per bulan di proyeksi Masa depan (versi 10). Tabel baru saja; data lain tidak berubah.
 * Versi aplikasi sebelumnya tidak bisa membuka database ini; pemulihan mundur lewat cadangan.
 */
val MIGRATION_9_10: Migration = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `debt_off_months` (`debtId` INTEGER NOT NULL, `month` INTEGER NOT NULL, " +
                "PRIMARY KEY(`debtId`, `month`), " +
                "FOREIGN KEY(`debtId`) REFERENCES `debts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
    }
}

/**
 * Pengurangan nominal per item per bulan di proyeksi Masa depan (versi 11). Tabel baru saja; data lain tidak berubah.
 * Versi aplikasi sebelumnya tidak bisa membuka database ini; pemulihan mundur lewat cadangan.
 */
val MIGRATION_10_11: Migration = object : Migration(10, 11) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `month_reductions` (`kind` TEXT NOT NULL, `itemId` INTEGER NOT NULL, " +
                "`month` INTEGER NOT NULL, `amount` INTEGER NOT NULL, " +
                "PRIMARY KEY(`kind`, `itemId`, `month`))",
        )
    }
}

/**
 * Alokasi nominal per kategori untuk transaksi multi-kategori (versi 12).
 * Transaksi lama yang berkategori dibuatkan baris split 100% di transaction_categories.
 */
val MIGRATION_11_12: Migration = object : Migration(11, 12) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `transaction_categories` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`transactionId` INTEGER NOT NULL, `categoryId` INTEGER NOT NULL, `amount` INTEGER NOT NULL, " +
                "FOREIGN KEY(`transactionId`) REFERENCES `transactions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, " +
                "FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT)",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_transaction_categories_transactionId` ON `transaction_categories` (`transactionId`)",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_transaction_categories_categoryId` ON `transaction_categories` (`categoryId`)",
        )
        db.execSQL(
            "INSERT INTO `transaction_categories` (`transactionId`, `categoryId`, `amount`) " +
                "SELECT `id`, `categoryId`, `amount` FROM `transactions` WHERE `categoryId` IS NOT NULL",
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
