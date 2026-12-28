package com.andreas.xenon.data.backup

import com.andreas.xenon.BuildConfig
import androidx.room.withTransaction
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.failMsg
import com.andreas.xenon.core.result.orFailMsg
import com.andreas.xenon.core.result.requireMsg
import com.andreas.xenon.core.result.userMsg
import com.andreas.xenon.core.time.AppClock
import com.andreas.xenon.core.time.SystemAppClock
import com.andreas.xenon.data.db.AppDatabase
import com.andreas.xenon.data.db.DebtOffMonthEntity
import com.andreas.xenon.data.db.PlanKind
import com.andreas.xenon.data.db.PlanOffMonthEntity
import com.andreas.xenon.data.db.TransactionAttachmentDao
import com.andreas.xenon.data.db.TransactionCategoryEntity
import com.andreas.xenon.data.db.readBytes
import com.andreas.xenon.data.prefs.AppPreferences
import com.andreas.xenon.domain.model.BackupSecretKind
import com.andreas.xenon.domain.model.OpenedBackup
import com.andreas.xenon.domain.repository.BackupRepository
import com.andreas.xenon.domain.usecase.NameRules
import com.andreas.xenon.domain.usecase.transaction.TransactionRules
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

// Nilai "smartmoney-backup" dipertahankan demi kompatibilitas cadangan lama (ADR-016).
internal const val FORMAT = "smartmoney-backup"

private const val MB = 1024 * 1024

/**
 * Tiga versi format cadangan, jangan tertukar (dokumen 04 §5.3). Versi skema database Room
 * (`DB_SCHEMA_VERSION`) adalah hal keempat dan tidak terkait dengan angka di sini.
 */

/**
 * Versi isi JSON. Naik saat ada tabel atau kolom baru di berkas. v2 menambah income_plans, debt_plans, debts;
 * v4 menambah expense_plans dan inactiveMonths pada rencana pemasukan; v5 menambah lampiran transaksi;
 * v6 menambah aksi bayar dan bagian pembayaran hutang (pembayaran sebagian);
 * v7 menstandarisasi seluruh tabel wajib dan menambah metadata lengkap + checksum SHA-384 (CNSA 2.0).
 */
internal const val BACKUP_JSON_VERSION = 7

/** Versi JSON terendah yang masih bisa dibuka. Berkas yang lebih lama ditolak. */
internal const val MIN_SUPPORTED_JSON_VERSION = 1

/** Versi JSON pertama yang memuat tabel Future dan Hutang. Berkas yang lebih lama tidak memuatnya. */
internal const val JSON_VERSION_WITH_DEBT = 2
internal const val JSON_VERSION_WITH_RECURRING = 3
internal const val JSON_VERSION_WITH_EXPENSE_PLANS = 4
internal const val JSON_VERSION_WITH_ATTACHMENTS = 5
internal const val JSON_VERSION_WITH_DEBT_PAYMENTS = 6
internal const val JSON_VERSION_WITH_STANDARD_METADATA = 7

/** Versi kontainer biner .smbk (dokumen 04 §5.2). Naik hanya bila cara bungkus atau enkripsinya berubah. */
internal const val CONTAINER_VERSION = 1

internal val APP_VERSION = BuildConfig.VERSION_NAME
internal const val MAX_FILE_BYTES = 64 * 1024 * 1024
internal const val MAX_PLAIN_BYTES = 256 * 1024 * 1024
internal const val MAX_ROWS = 1_000_000
internal const val MAX_MIME = 120
internal const val MAX_NOTE = TransactionRules.MAX_NOTE_LENGTH
internal const val MAX_WALLET_NAME = NameRules.MAX_LENGTH
internal const val MAX_CATEGORY_NAME = 30
internal const val MIN_PASSWORD = 10

class BackupRepositoryImpl(
    private val db: AppDatabase,
    private val prefs: AppPreferences,
    private val clock: AppClock = SystemAppClock,
    private val env: BackupRuntimeEnv = BackupRuntimeEnv.current(),
) : BackupRepository {

    override suspend fun writeBackup(
        sink: OutputStream,
        encrypt: Boolean,
        secret: CharArray?,
        secretKind: BackupSecretKind?,
        includeCredentials: Boolean,
    ) = withContext(Dispatchers.Default) {
        val now = clock.nowMillis()
        // Rahasia diperiksa sebelum data dibaca, supaya kesalahan kecil tidak membuang kerja besar.
        val seal = if (encrypt) sealFor(secret, secretKind) else null
        // Pra-cek kasar: lampiran mentah yang sudah melewati batas hampir selalu membuat berkas melewatinya, karena foto
        // dan PDF hampir tidak mengecil oleh gzip. Ditolak sebelum BLOB dimuat. Batas pasti dijaga saat menulis.
        requireMsg(attachmentBytesTotal() <= MAX_FILE_BYTES, MsgKey.BACKUP_EXPORT_TOO_LARGE, MAX_FILE_BYTES / MB)
        // Satu transaksi agar tautan pelunasan hutang selalu mengacu ke transaksi yang ikut tersimpan.
        val data = db.withTransaction {
            val offMonths = db.planOffMonthDao().all()
            val debtOffMonths = db.debtOffMonthDao().all()
            val goalPhotos = db.goalPhotoDao().all().associateBy { it.goalId }
            BackupData(
                wallets = db.walletDao().all().map { it.toDto() },
                categories = db.categoryDao().all().map { it.toDto() },
                transactions = db.transactionDao().all().map { it.toDto() },
                transactionCategories = db.transactionDao().allCategorySplits().map { it.toDto() },
                attachments = attachmentDtos(db.transactionAttachmentDao()),
                incomePlans = db.incomePlanDao().all().map { plan ->
                    plan.toDto(offMonths.keysFor(PlanKind.INCOME, plan.id))
                },
                expensePlans = db.expensePlanDao().all().map { plan ->
                    plan.toDto(offMonths.keysFor(PlanKind.EXPENSE, plan.id))
                },
                debtPlans = db.debtPlanDao().all().map { it.toDto() },
                debts = db.debtDao().all().map { debt -> debt.toDto(debtOffMonths.monthsFor(debt.id)) },
                debtPaymentBatches = db.debtPaymentBatchDao().all().map { it.toDto() },
                debtPayments = db.debtPaymentDao().all().map { it.toDto() },
                recurringRules = db.recurringDao().all().map { it.toDto() },
                recurringPostings = db.recurringDao().allPostings().map { it.toDto() },
                goals = db.goalDao().all().map { it.toDto(goalPhotos[it.id]) },
                spendLimits = db.spendLimitDao().all().map { it.toDto() },
                monthReductions = db.monthReductionDao().all().map { it.toDto() },
                credentials = if (encrypt && includeCredentials) {
                    db.aiDao().allCredentials().map { it.toDto() }
                } else {
                    null
                },
            )
        }
        val metadata = BackupIntegrity.buildMetadata(
            data = data,
            createdAt = now,
            encrypted = encrypt,
            env = env,
        )
        val file = BackupFile(
            format = FORMAT,
            version = BACKUP_JSON_VERSION,
            createdAt = now,
            appVersion = env.appVersion,
            data = data,
            metadata = metadata,
        )
        // Berkas ditulis ke buffer lewat pembatas ukuran. Begitu melewati batas, penulisan berhenti.
        // Langsung ke tujuan, tanpa buffer penuh di memori. Batasnya tetap dijaga saat menulis.
        val out = LimitedOutputStream(sink, MAX_FILE_BYTES.toLong(), exportTooLargeMsg())
        if (seal != null) {
            BackupCrypto.encryptTo(out, seal.first, seal.second) { BackupCodec.encodeTo(file, it) }
        } else {
            BackupCodec.encodeTo(file, out)
        }
        out.flush()
        prefs.setLastBackupAt(now)
    }

    /**
     * Cadangan dalam satu ByteArray. Hanya untuk tes dan data kecil; layar memakai [writeBackup] supaya berkas tidak
     * disalin utuh di memori.
     */
    suspend fun createBackup(
        encrypt: Boolean,
        secret: CharArray?,
        secretKind: BackupSecretKind?,
        includeCredentials: Boolean,
    ): ByteArray = ByteArrayOutputStream().use { buffer ->
        writeBackup(buffer, encrypt, secret, secretKind, includeCredentials)
        buffer.toByteArray()
    }

    /** Rahasia dan jenisnya untuk enkripsi. Kata sandi harus lolos aturan panjang dan tidak boleh hanya angka. */
    private fun sealFor(secret: CharArray?, kind: BackupSecretKind?): Pair<CharArray, BackupSecretKind> {
        val rahasia = secret.orFailMsg(MsgKey.BACKUP_SECRET_REQUIRED)
        val jenis = kind.orFailMsg(MsgKey.BACKUP_SECRET_KIND_MISSING)
        if (jenis == BackupSecretKind.PASSWORD) validatePassword(rahasia)
        return rahasia to jenis
    }

    private suspend fun attachmentBytesTotal(): Long = db.transactionAttachmentDao().totalBytes()

    /** Lampiran dibaca per potongan (lihat TransactionAttachmentDao.readBytes). Tiap berkas langsung diubah ke DTO. */
    private suspend fun attachmentDtos(dao: TransactionAttachmentDao): List<AttachmentDto> =
        dao.allMeta().map { meta -> meta.toDto(dao.readBytes(meta.id, meta.sizeBytes)) }

    private fun exportTooLargeMsg() = userMsg(MsgKey.BACKUP_EXPORT_TOO_LARGE, MAX_FILE_BYTES / MB)

    override suspend fun openBackup(bytes: ByteArray, secret: CharArray?): OpenedBackup =
        withContext(Dispatchers.Default) {
            requireMsg(bytes.size <= MAX_FILE_BYTES, MsgKey.BACKUP_FILE_TOO_LARGE)
            val encrypted = BackupCrypto.isEncrypted(bytes)
            // JSON dibaca langsung dari aliran, tanpa salinan teks penuh. Galat I/O dari aliran menjadi berkas rusak.
            val file = try {
                if (encrypted) {
                    val rahasia = secret.orFailMsg(MsgKey.BACKUP_SECRET_REQUIRED)
                    BackupCodec.decodeFrom(BackupCrypto.decrypt(bytes, rahasia).openJson())
                } else {
                    val firstChar = bytes.firstOrNull { it > ' '.code.toByte() }
                    requireMsg(firstChar == '{'.code.toByte(), MsgKey.BACKUP_NOT_BACKUP_FILE)
                    BackupCodec.decode(bytes)
                }
            } catch (e: IOException) {
                failMsg(MsgKey.BACKUP_FILE_CORRUPT)
            }
            BackupValidator.validate(file, encrypted, env = env, nowMillis = clock.nowMillis())
        }

    override suspend fun restore(opened: OpenedBackup, includeCredentials: Boolean) {
        val payload = (opened as? BackupPayload).orFailMsg(MsgKey.BACKUP_FILE_INVALID)
        withContext(Dispatchers.IO) {
            db.withTransaction {
                // Anak dihapus dulu (FK RESTRICT), lalu diisi dari induk ke anak. Lihat RESTORE_INSERT_ORDER.
                // Tabel yang tidak ada di berkas (misalnya impian di berkas lama) dibiarkan apa adanya.
                RESTORE_DELETE_ORDER.filter { payload.carries(it) }.forEach { clearTable(it) }
                RESTORE_INSERT_ORDER.filter { payload.carries(it) }.forEach { fillTable(it, payload.data) }

                // Verifikasi saldo sebelum commit; gagal berarti semua perubahan dibatalkan.
                val actual = Money.sum(
                    db.walletDao().balances().filter { !it.isArchived }.map { Money(it.balance) },
                )
                requireMsg(actual == payload.preview.netWorth, MsgKey.BACKUP_BALANCE_MISMATCH)

                if (includeCredentials) {
                    payload.data.credentials.orEmpty().forEach { dto ->
                        // Key hasil restore selalu nonaktif sampai diuji manual (dokumen 04 §9).
                        db.aiDao().insert(dto.toEntity(clock.nowMillis()))
                    }
                }
            }
        }
    }

    private suspend fun clearTable(table: BackupTable) {
        when (table) {
            BackupTable.WALLETS -> db.walletDao().deleteAll()
            BackupTable.CATEGORIES -> db.categoryDao().deleteAll()
            BackupTable.TRANSACTIONS -> db.transactionDao().deleteAll()
            BackupTable.TRANSACTION_ATTACHMENTS -> db.transactionAttachmentDao().deleteAll()
            BackupTable.TRANSACTION_CATEGORIES -> db.transactionDao().deleteAllCategorySplits()
            BackupTable.INCOME_PLANS -> {
                db.incomePlanDao().deleteAll()
                db.planOffMonthDao().deleteKind(PlanKind.INCOME)
            }
            BackupTable.EXPENSE_PLANS -> {
                db.expensePlanDao().deleteAll()
                db.planOffMonthDao().deleteKind(PlanKind.EXPENSE)
            }
            BackupTable.DEBT_PLANS -> db.debtPlanDao().deleteAll()
            BackupTable.DEBTS -> {
                db.debtOffMonthDao().deleteAll()
                db.debtDao().deleteAll()
            }
            BackupTable.DEBT_PAYMENT_BATCHES -> db.debtPaymentBatchDao().deleteAll()
            BackupTable.DEBT_PAYMENTS -> db.debtPaymentDao().deleteAll()
            BackupTable.GOALS -> db.goalDao().deleteAll()
            BackupTable.SPEND_LIMITS -> db.spendLimitDao().deleteAll()
            BackupTable.RECURRING_RULES -> db.recurringDao().deleteAllRules()
            BackupTable.RECURRING_POSTINGS -> db.recurringDao().deleteAllPostings()
            BackupTable.MONTH_REDUCTIONS -> db.monthReductionDao().deleteAll()
        }
    }

    private suspend fun fillTable(table: BackupTable, data: BackupData) {
        when (table) {
            BackupTable.WALLETS -> data.wallets.insertEntities({ it.toEntity() }, db.walletDao()::insert)
            BackupTable.CATEGORIES -> data.categories.insertEntities({ it.toEntity() }, db.categoryDao()::insert)
            BackupTable.TRANSACTIONS -> data.transactions.insertEntities({ it.toEntity() }, db.transactionDao()::insert)
            BackupTable.TRANSACTION_ATTACHMENTS ->
                data.attachments.orEmpty().insertEntities({ it.toEntity() }, db.transactionAttachmentDao()::insert)
            BackupTable.TRANSACTION_CATEGORIES -> {
                val splits = data.transactionCategories?.map { it.toEntity() } ?: data.transactions.mapNotNull { tx ->
                    val categoryId = tx.categoryId ?: return@mapNotNull null
                    if (tx.type == "TRANSFER") return@mapNotNull null
                    TransactionCategoryEntity(transactionId = tx.id, categoryId = categoryId, amount = tx.amount)
                }
                if (splits.isNotEmpty()) db.transactionDao().insertCategorySplits(splits)
            }
            BackupTable.INCOME_PLANS -> data.incomePlans.orEmpty().forEach { plan ->
                db.incomePlanDao().insert(plan.toEntity())
                db.planOffMonthDao().insertAll(plan.inactiveMonths.map { PlanOffMonthEntity(PlanKind.INCOME, plan.id, it) })
            }
            BackupTable.EXPENSE_PLANS -> data.expensePlans.orEmpty().forEach { plan ->
                db.expensePlanDao().insert(plan.toEntity())
                db.planOffMonthDao().insertAll(plan.inactiveMonths.map { PlanOffMonthEntity(PlanKind.EXPENSE, plan.id, it) })
            }
            BackupTable.DEBT_PLANS -> data.debtPlans.orEmpty().insertEntities({ it.toEntity() }, db.debtPlanDao()::insert)
            BackupTable.DEBTS -> data.debts.orEmpty().forEach { debt ->
                db.debtDao().insert(debt.toEntity())
                debt.offMonths.forEach { db.debtOffMonthDao().insert(DebtOffMonthEntity(debt.id, it)) }
            }
            BackupTable.DEBT_PAYMENT_BATCHES ->
                data.debtPaymentBatches.orEmpty().insertEntities({ it.toEntity() }, db.debtPaymentBatchDao()::insert)
            BackupTable.DEBT_PAYMENTS -> data.debtPayments.orEmpty().insertEntities({ it.toEntity() }, db.debtPaymentDao()::insert)
            BackupTable.GOALS -> data.goals.orEmpty().forEach { goal ->
                db.goalDao().insert(goal.toEntity())
                goal.toPhotoEntity()?.let { db.goalPhotoDao().upsert(it) }
            }
            BackupTable.SPEND_LIMITS -> data.spendLimits.orEmpty().insertEntities({ it.toEntity() }, db.spendLimitDao()::insert)
            BackupTable.RECURRING_RULES ->
                data.recurringRules.orEmpty().insertEntities({ it.toEntity() }, db.recurringDao()::insertRule)
            BackupTable.RECURRING_POSTINGS ->
                data.recurringPostings.orEmpty().insertEntities({ it.toEntity() }, db.recurringDao()::insertPosting)
            BackupTable.MONTH_REDUCTIONS -> data.monthReductions.insertEntities({ it.toEntity() }, db.monthReductionDao()::insert)
        }
    }

    private suspend inline fun <T, E> List<T>.insertEntities(map: (T) -> E, insert: suspend (E) -> Unit) {
        for (item in this) insert(map(item))
    }

    override suspend fun lastBackupAt(): Long? = prefs.lastBackupAtFlow.first()

    override fun newRecoveryCode(): String = RecoveryCode.generate()

    override fun normalizeRecoveryCode(input: String): String? = RecoveryCode.normalize(input)

    override fun isEncrypted(bytes: ByteArray): Boolean = BackupCrypto.isEncrypted(bytes)

    private fun validatePassword(password: CharArray) {
        requireMsg(password.size >= MIN_PASSWORD, MsgKey.BACKUP_PASSWORD_TOO_SHORT, MIN_PASSWORD)
        requireMsg(password.any { !it.isDigit() }, MsgKey.BACKUP_PASSWORD_DIGITS_ONLY)
    }
}

