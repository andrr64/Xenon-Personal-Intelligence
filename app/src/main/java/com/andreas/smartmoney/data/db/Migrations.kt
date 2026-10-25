package com.andreas.smartmoney.data.db

import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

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
