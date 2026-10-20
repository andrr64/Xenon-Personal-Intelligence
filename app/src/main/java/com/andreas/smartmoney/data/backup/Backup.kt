package com.andreas.smartmoney.data.backup

import android.util.Log
import com.andreas.smartmoney.BuildConfig
import androidx.room.withTransaction
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.data.ai.UrlRules
import com.andreas.smartmoney.data.db.AiCredentialEntity
import com.andreas.smartmoney.data.db.AppDatabase
import com.andreas.smartmoney.data.db.CategoryEntity
import com.andreas.smartmoney.data.db.DebtEntity
import com.andreas.smartmoney.data.db.DebtPlanEntity
import com.andreas.smartmoney.data.db.ExpensePlanEntity
import com.andreas.smartmoney.data.db.IncomePlanEntity
import com.andreas.smartmoney.data.db.PlanKind
import com.andreas.smartmoney.data.db.PlanOffMonthEntity
import com.andreas.smartmoney.data.db.RecurringPostingEntity
import com.andreas.smartmoney.data.db.RecurringRuleEntity
import com.andreas.smartmoney.data.db.TransactionAttachmentEntity
import com.andreas.smartmoney.data.db.TransactionEntity
import com.andreas.smartmoney.data.db.WalletEntity
import com.andreas.smartmoney.data.prefs.AppPreferences
import com.andreas.smartmoney.domain.model.AiProviderId
import com.andreas.smartmoney.domain.model.BackupPreview
import com.andreas.smartmoney.domain.model.BackupSecretKind
import com.andreas.smartmoney.domain.model.DebtUrgency
import com.andreas.smartmoney.domain.model.InstallmentCategory
import com.andreas.smartmoney.domain.model.OpenedBackup
import com.andreas.smartmoney.domain.model.RecurringDraft
import com.andreas.smartmoney.domain.model.TxType
import com.andreas.smartmoney.domain.repository.BackupRepository
import com.andreas.smartmoney.domain.usecase.DebtRules
import com.andreas.smartmoney.domain.usecase.ExpensePlanRules
import com.andreas.smartmoney.domain.usecase.IncomePlanRules
import com.andreas.smartmoney.domain.usecase.RecurringRules
import com.andreas.smartmoney.domain.usecase.TransactionRules
import com.lambdapioneer.argon2kt.Argon2Kt
import com.lambdapioneer.argon2kt.Argon2Mode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.security.SecureRandom
import java.time.LocalDate
import java.time.YearMonth
import java.util.Base64
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

private const val FORMAT = "smartmoney-backup"

/**
 * Tiga versi format cadangan, jangan tertukar (dokumen 04 §5.3). Versi skema database Room
 * (`DB_SCHEMA_VERSION`) adalah hal keempat dan tidak terkait dengan angka di sini.
 */

/**
 * Versi isi JSON. Naik saat ada tabel atau kolom baru di berkas. v2 menambah income_plans, debt_plans, debts;
 * v4 menambah expense_plans dan inactiveMonths pada rencana pemasukan; v5 menambah lampiran transaksi.
 */
private const val BACKUP_JSON_VERSION = 5

/** Versi JSON terendah yang masih bisa dibuka. Berkas yang lebih lama ditolak. */
private const val MIN_SUPPORTED_JSON_VERSION = 1

/** Versi JSON pertama yang memuat tabel Future dan Hutang. Berkas yang lebih lama tidak memuatnya. */
private const val JSON_VERSION_WITH_DEBT = 2
private const val JSON_VERSION_WITH_RECURRING = 3
private const val JSON_VERSION_WITH_EXPENSE_PLANS = 4
private const val JSON_VERSION_WITH_ATTACHMENTS = 5

/** Versi kontainer biner .smbk (dokumen 04 §5.2). Naik hanya bila cara bungkus atau enkripsinya berubah. */
private const val CONTAINER_VERSION = 1

private val APP_VERSION = BuildConfig.VERSION_NAME
private const val MAX_FILE_BYTES = 64 * 1024 * 1024
private const val MAX_PLAIN_BYTES = 256 * 1024 * 1024
private const val MAX_ROWS = 1_000_000
private const val MAX_MIME = 120
private const val MAX_NOTE = 200
private const val MAX_WALLET_NAME = 40
private const val MAX_CATEGORY_NAME = 30
private const val MIN_PASSWORD = 10

/** Format JSON berversi (dokumen 04 §5.1). Field tak dikenal diabaikan agar versi lama tahan terhadap field baru. */
@Serializable
data class BackupFile(
    val format: String,
    val version: Int,
    val createdAt: Long,
    val appVersion: String,
    val data: BackupData,
)

@Serializable
data class BackupData(
    val wallets: List<WalletDto>,
    val categories: List<CategoryDto>,
    val transactions: List<TransactionDto>,
    /** Null di berkas v1. Berkas v2 wajib memuatnya; lihat [BackupValidator]. */
    val incomePlans: List<IncomePlanDto>? = null,
    val debtPlans: List<DebtPlanDto>? = null,
    val debts: List<DebtDto>? = null,
    /** Null di berkas v1 dan v2. Berkas v3 wajib memuatnya. */
    val recurringRules: List<RecurringRuleDto>? = null,
    val recurringPostings: List<RecurringPostingDto>? = null,
    /** Null di berkas sebelum v4. Berkas v4 wajib memuatnya; lihat [BackupValidator]. */
    val expensePlans: List<ExpensePlanDto>? = null,
    /** Null di berkas sebelum v5. Berkas v5 wajib memuatnya; lihat [BackupValidator]. */
    val attachments: List<AttachmentDto>? = null,
    val credentials: List<CredentialDto>? = null,
)

/** Lampiran transaksi. Isi file disimpan sebagai base64 karena JSON tidak punya tipe biner. */
@Serializable
data class AttachmentDto(
    val id: Long,
    val transactionId: Long,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val dataBase64: String,
    val createdAt: Long,
)

@Serializable
data class WalletDto(
    val id: Long,
    val name: String,
    val type: String,
    val initialBalance: Long,
    val currency: String = "IDR",
    val colorHex: String? = null,
    val isArchived: Boolean = false,
    val createdAt: Long,
)

@Serializable
data class CategoryDto(
    val id: Long,
    val name: String,
    val kind: String,
    val iconKey: String,
    val colorHex: String? = null,
    val systemKey: String? = null,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long,
)

@Serializable
data class TransactionDto(
    val id: Long,
    val type: String,
    val amount: Long,
    val walletId: Long,
    val toWalletId: Long? = null,
    val categoryId: Long? = null,
    val note: String = "",
    val occurredAt: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val source: String = "USER",
)

@Serializable
data class IncomePlanDto(
    val id: Long,
    val label: String,
    val amount: Long,
    val startMonth: Int,
    val endMonth: Int,
    val createdAt: Long,
    /** Bulan nonaktif dalam bentuk yyyyMM. Kosong di berkas sebelum v4. */
    val inactiveMonths: List<Int> = emptyList(),
)

@Serializable
data class ExpensePlanDto(
    val id: Long,
    val label: String,
    val amount: Long,
    val startMonth: Int,
    val endMonth: Int,
    val createdAt: Long,
    val inactiveMonths: List<Int> = emptyList(),
)

@Serializable
data class RecurringRuleDto(
    val id: Long,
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

@Serializable
data class RecurringPostingDto(
    val id: Long,
    val ruleId: Long,
    val period: Int,
    val transactionId: Long?,
    val postedAt: Long,
)

@Serializable
data class DebtPlanDto(
    val id: Long,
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

@Serializable
data class DebtDto(
    val id: Long,
    val planId: Long? = null,
    val installmentNo: Int? = null,
    val title: String,
    val description: String,
    val creditor: String,
    val urgency: String,
    val amount: Long,
    val dueEpochDay: Long,
    val paidAt: Long? = null,
    val paymentTransactionId: Long? = null,
    val createdAt: Long,
)

@Serializable
data class CredentialDto(
    val provider: String,
    val label: String,
    val apiKey: String,
    val baseUrl: String? = null,
    val priority: Int,
)

/** Hasil pembukaan berkas yang sudah tervalidasi. Dipakai langsung oleh restore. */
class BackupPayload(
    val data: BackupData,
    override val preview: BackupPreview,
) : OpenedBackup

/** Tabel yang ikut cadangan (dokumen 04 §8, 09 §4). */
internal enum class BackupTable {
    WALLETS, CATEGORIES, TRANSACTIONS, TRANSACTION_ATTACHMENTS, INCOME_PLANS, EXPENSE_PLANS, DEBT_PLANS, DEBTS,
    RECURRING_RULES, RECURRING_POSTINGS,
}

/**
 * Urutan isi ulang: induk sebelum anak, karena kolom FK memakai RESTRICT. Hutang mengacu ke rencana
 * (planId) dan ke transaksi pelunasan (paymentTransactionId), sehingga keduanya harus sudah ada.
 * Penghapusan memakai kebalikannya: anak dihapus dulu.
 */
internal val RESTORE_INSERT_ORDER: List<BackupTable> = listOf(
    BackupTable.WALLETS,
    BackupTable.CATEGORIES,
    BackupTable.TRANSACTIONS,
    // Lampiran mengacu ke transaksi, jadi harus diisi sesudahnya.
    BackupTable.TRANSACTION_ATTACHMENTS,
    BackupTable.INCOME_PLANS,
    BackupTable.EXPENSE_PLANS,
    BackupTable.DEBT_PLANS,
    BackupTable.DEBTS,
    // Aturan sebelum kejadiannya, karena kejadian mengacu ke aturan.
    BackupTable.RECURRING_RULES,
    BackupTable.RECURRING_POSTINGS,
)

internal val RESTORE_DELETE_ORDER: List<BackupTable> = RESTORE_INSERT_ORDER.reversed()

/** Kode Pemulihan: 160 bit acak, Base32, 8 kelompok × 4 karakter (dokumen 04 §3). */
object RecoveryCode {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
    private val random = SecureRandom()

    fun generate(): String = group(base32(ByteArray(20).also { random.nextBytes(it) }))

    /** Menerima huruf kecil, spasi, dan tanda hubung. Null bila bentuknya salah. */
    fun normalize(input: String): String? {
        val clean = input.uppercase().filter { it.isLetterOrDigit() }
        if (clean.length != 32 || clean.any { it !in ALPHABET }) return null
        return group(clean)
    }

    private fun group(text: String): String = text.chunked(4).joinToString("-")

    private fun base32(bytes: ByteArray): String {
        val out = StringBuilder()
        var buffer = 0
        var bits = 0
        for (b in bytes) {
            buffer = (buffer shl 8) or (b.toInt() and 0xff)
            bits += 8
            while (bits >= 5) {
                bits -= 5
                out.append(ALPHABET[(buffer shr bits) and 31])
            }
        }
        if (bits > 0) out.append(ALPHABET[(buffer shl (5 - bits)) and 31])
        return out.toString()
    }
}

/** Ubah antara berkas JSON dan [BackupFile] (dokumen 04 §5.1). Tanpa dependensi Android, jadi bisa diuji langsung. */
object BackupCodec {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun encode(file: BackupFile): ByteArray =
        json.encodeToString(BackupFile.serializer(), file).toByteArray(Charsets.UTF_8)

    /** Field tak dikenal diabaikan. Field wajib yang hilang atau salah tipe membuat berkas ditolak sebagai rusak. */
    fun decode(plain: ByteArray): BackupFile = try {
        json.decodeFromString(BackupFile.serializer(), String(plain, Charsets.UTF_8))
    } catch (e: SerializationException) {
        throw UserMessageException(userMsg(MsgKey.BACKUP_FILE_CORRUPT))
    }
}

/**
 * Enkripsi berkas cadangan (dokumen 04 §5.2). Kunci = Argon2id(rahasia, salt).
 * Header 29 byte menjadi AAD, sehingga mengubahnya membuat dekripsi gagal.
 * Catatan: satu pesan AES-GCM, bukan AEAD streaming Tink. Berkas data pribadi berukuran kecil;
 * streaming dipertimbangkan bila berkas melewati puluhan MB.
 */
object BackupCrypto {
    const val HEADER_LEN = 29
    private val MAGIC = "SMBK".toByteArray(Charsets.US_ASCII)
    private const val KDF_ARGON2ID: Byte = 1
    private const val M_KIB = 65_536
    private const val T_COST = 4
    private const val P_COST = 1
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val KEY_LEN = 32
    private const val TAG_BITS = 128
    private val argon2 by lazy { Argon2Kt() }
    private val random = SecureRandom()

    class Decrypted(val plain: ByteArray, val kind: BackupSecretKind)

    fun isEncrypted(bytes: ByteArray): Boolean =
        bytes.size > HEADER_LEN && bytes.copyOfRange(0, 4).contentEquals(MAGIC)

    fun encrypt(plain: ByteArray, secret: CharArray, kind: BackupSecretKind): ByteArray {
        val salt = ByteArray(SALT_LEN).also { random.nextBytes(it) }
        val iv = ByteArray(IV_LEN).also { random.nextBytes(it) }
        val header = ByteArray(HEADER_LEN)
        MAGIC.copyInto(header, 0)
        header[4] = CONTAINER_VERSION.toByte()
        header[5] = KDF_ARGON2ID
        ByteBuffer.wrap(header, 6, 4).putInt(M_KIB)
        header[10] = T_COST.toByte()
        header[11] = P_COST.toByte()
        salt.copyInto(header, 12)
        header[28] = kind.code.toByte()

        val key = deriveKey(secret, salt, M_KIB, T_COST, P_COST)
        val compressed = gzip(plain)
        try {
            return header + iv + aesGcm(Cipher.ENCRYPT_MODE, key, iv, header, compressed)
        } finally {
            key.fill(0)
            compressed.fill(0)
        }
    }

    fun decrypt(file: ByteArray, secret: CharArray): Decrypted {
        if (file[4] != CONTAINER_VERSION.toByte() || file[5] != KDF_ARGON2ID) {
            throw UserMessageException(userMsg(MsgKey.BACKUP_VERSION_UNSUPPORTED))
        }
        val m = ByteBuffer.wrap(file, 6, 4).int
        val t = file[10].toInt() and 0xff
        val p = file[11].toInt() and 0xff
        if (m !in 8_192..262_144 || t !in 1..10 || p !in 1..4) {
            throw UserMessageException(userMsg(MsgKey.BACKUP_FILE_INVALID))
        }
        val kind = BackupSecretKind.entries.firstOrNull { it.code == file[28].toInt() }
            ?: throw UserMessageException(userMsg(MsgKey.BACKUP_FILE_INVALID))
        val header = file.copyOfRange(0, HEADER_LEN)
        val salt = file.copyOfRange(12, 12 + SALT_LEN)
        val iv = file.copyOfRange(HEADER_LEN, HEADER_LEN + IV_LEN)
        val ciphertext = file.copyOfRange(HEADER_LEN + IV_LEN, file.size)

        val key = deriveKey(secret, salt, m, t, p)
        val compressed = try {
            aesGcm(Cipher.DECRYPT_MODE, key, iv, header, ciphertext)
        } catch (e: AEADBadTagException) {
            throw UserMessageException(userMsg(MsgKey.BACKUP_DECRYPT_FAILED))
        } finally {
            key.fill(0)
        }
        return Decrypted(gunzipLimited(compressed), kind)
    }

    private fun deriveKey(secret: CharArray, salt: ByteArray, m: Int, t: Int, p: Int): ByteArray {
        val secretBytes = String(secret).toByteArray(Charsets.UTF_8)
        val passwordBuffer = ByteBuffer.allocateDirect(secretBytes.size).put(secretBytes)
        passwordBuffer.flip()
        val saltBuffer = ByteBuffer.allocateDirect(salt.size).put(salt)
        saltBuffer.flip()
        try {
            return argon2.hash(Argon2Mode.ARGON2_ID, passwordBuffer, saltBuffer, t, m, p, KEY_LEN)
                .rawHashAsByteArray()
        } finally {
            secretBytes.fill(0)
            passwordBuffer.clear()
            repeat(passwordBuffer.capacity()) { passwordBuffer.put(0) }
        }
    }

    private fun aesGcm(mode: Int, key: ByteArray, iv: ByteArray, aad: ByteArray, input: ByteArray): ByteArray =
        Cipher.getInstance("AES/GCM/NoPadding").run {
            init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv))
            updateAAD(aad)
            doFinal(input)
        }

    private fun gzip(plain: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(plain) }
        return out.toByteArray()
    }

    /** Dekompresi dengan batas ukuran agar berkas jahat tidak menghabiskan memori. */
    private fun gunzipLimited(compressed: ByteArray): ByteArray {
        GZIPInputStream(ByteArrayInputStream(compressed)).use { input ->
            val out = ByteArrayOutputStream()
            val chunk = ByteArray(8192)
            while (true) {
                val read = input.read(chunk)
                if (read < 0) break
                out.write(chunk, 0, read)
                if (out.size() > MAX_PLAIN_BYTES) throw UserMessageException(userMsg(MsgKey.BACKUP_FILE_TOO_LARGE))
            }
            return out.toByteArray()
        }
    }
}

class BackupRepositoryImpl(
    private val db: AppDatabase,
    private val prefs: AppPreferences,
    private val clock: () -> Long = System::currentTimeMillis,
) : BackupRepository {

    override suspend fun createBackup(
        encrypt: Boolean,
        secret: CharArray?,
        secretKind: BackupSecretKind?,
        includeCredentials: Boolean,
    ): ByteArray = withContext(Dispatchers.Default) {
        val now = clock()
        // Satu transaksi agar tautan pelunasan hutang selalu mengacu ke transaksi yang ikut tersimpan.
        val data = db.withTransaction {
            val offMonths = db.planOffMonthDao().all()
            BackupData(
                wallets = db.walletDao().all().map { it.toDto() },
                categories = db.categoryDao().all().map { it.toDto() },
                transactions = db.transactionDao().all().map { it.toDto() },
                attachments = db.transactionAttachmentDao().all().map { it.toDto() },
                incomePlans = db.incomePlanDao().all().map { plan ->
                    plan.toDto(offMonths.keysFor(PlanKind.INCOME, plan.id))
                },
                expensePlans = db.expensePlanDao().all().map { plan ->
                    plan.toDto(offMonths.keysFor(PlanKind.EXPENSE, plan.id))
                },
                debtPlans = db.debtPlanDao().all().map { it.toDto() },
                debts = db.debtDao().all().map { it.toDto() },
                recurringRules = db.recurringDao().all().map { it.toDto() },
                recurringPostings = db.recurringDao().allPostings().map { it.toDto() },
                credentials = if (encrypt && includeCredentials) {
                    db.aiDao().allCredentials().map { it.toDto() }
                } else {
                    null
                },
            )
        }
        val file = BackupFile(
            format = FORMAT,
            version = BACKUP_JSON_VERSION,
            createdAt = now,
            appVersion = APP_VERSION,
            data = data,
        )
        val plain = BackupCodec.encode(file)
        val bytes = if (encrypt) {
            val rahasia = secret ?: throw UserMessageException(userMsg(MsgKey.BACKUP_SECRET_REQUIRED))
            val kind = secretKind ?: throw UserMessageException(userMsg(MsgKey.BACKUP_SECRET_KIND_MISSING))
            if (kind == BackupSecretKind.PASSWORD) validatePassword(rahasia)
            BackupCrypto.encrypt(plain, rahasia, kind)
        } else {
            plain
        }
        // Hanya salinan terenkripsi yang boleh dinolkan; versi polos adalah array yang dikembalikan.
        if (encrypt) plain.fill(0)
        prefs.setLastBackupAt(now)
        bytes
    }

    override suspend fun openBackup(bytes: ByteArray, secret: CharArray?): OpenedBackup =
        withContext(Dispatchers.Default) {
            if (bytes.size > MAX_FILE_BYTES) throw UserMessageException(userMsg(MsgKey.BACKUP_FILE_TOO_LARGE))
            val encrypted = BackupCrypto.isEncrypted(bytes)
            val plain = if (encrypted) {
                val rahasia = secret ?: throw UserMessageException(userMsg(MsgKey.BACKUP_SECRET_REQUIRED))
                BackupCrypto.decrypt(bytes, rahasia).plain
            } else {
                val firstChar = bytes.firstOrNull { it > ' '.code.toByte() }
                if (firstChar != '{'.code.toByte()) throw UserMessageException(userMsg(MsgKey.BACKUP_NOT_BACKUP_FILE))
                bytes
            }
            BackupValidator.validate(BackupCodec.decode(plain), encrypted)
        }

    override suspend fun restore(opened: OpenedBackup, includeCredentials: Boolean) {
        val payload = opened as? BackupPayload ?: throw UserMessageException(userMsg(MsgKey.BACKUP_FILE_INVALID))
        withContext(Dispatchers.IO) {
            db.withTransaction {
                // Anak dihapus dulu (FK RESTRICT), lalu diisi dari induk ke anak. Lihat RESTORE_INSERT_ORDER.
                RESTORE_DELETE_ORDER.forEach { clearTable(it) }
                RESTORE_INSERT_ORDER.forEach { fillTable(it, payload.data) }

                // Verifikasi saldo sebelum commit; gagal berarti semua perubahan dibatalkan.
                val actual = Money.sum(
                    db.walletDao().balances().filter { !it.isArchived }.map { Money(it.balance) },
                )
                if (actual != payload.preview.netWorth) {
                    throw UserMessageException(userMsg(MsgKey.BACKUP_BALANCE_MISMATCH))
                }

                if (includeCredentials) {
                    payload.data.credentials.orEmpty().forEach { dto ->
                        // Key hasil restore selalu nonaktif sampai diuji manual (dokumen 04 §9).
                        db.aiDao().insert(dto.toEntity(clock()))
                    }
                }
            }
        }
        Log.i(TAG, "Pemulihan selesai: ${payload.preview.transactionCount} transaksi")
    }

    private suspend fun clearTable(table: BackupTable) {
        when (table) {
            BackupTable.WALLETS -> db.walletDao().deleteAll()
            BackupTable.CATEGORIES -> db.categoryDao().deleteAll()
            BackupTable.TRANSACTIONS -> db.transactionDao().deleteAll()
            BackupTable.TRANSACTION_ATTACHMENTS -> db.transactionAttachmentDao().deleteAll()
            BackupTable.INCOME_PLANS -> {
                db.incomePlanDao().deleteAll()
                db.planOffMonthDao().deleteKind(PlanKind.INCOME)
            }
            BackupTable.EXPENSE_PLANS -> {
                db.expensePlanDao().deleteAll()
                db.planOffMonthDao().deleteKind(PlanKind.EXPENSE)
            }
            BackupTable.DEBT_PLANS -> db.debtPlanDao().deleteAll()
            BackupTable.DEBTS -> db.debtDao().deleteAll()
            BackupTable.RECURRING_RULES -> db.recurringDao().deleteAllRules()
            BackupTable.RECURRING_POSTINGS -> db.recurringDao().deleteAllPostings()
        }
    }

    private suspend fun fillTable(table: BackupTable, data: BackupData) {
        when (table) {
            BackupTable.WALLETS -> data.wallets.forEach { db.walletDao().insert(it.toEntity()) }
            BackupTable.CATEGORIES -> data.categories.forEach { db.categoryDao().insert(it.toEntity()) }
            BackupTable.TRANSACTIONS -> data.transactions.forEach { db.transactionDao().insert(it.toEntity()) }
            BackupTable.TRANSACTION_ATTACHMENTS ->
                data.attachments.orEmpty().forEach { db.transactionAttachmentDao().insert(it.toEntity()) }
            BackupTable.INCOME_PLANS -> data.incomePlans.orEmpty().forEach { plan ->
                db.incomePlanDao().insert(plan.toEntity())
                db.planOffMonthDao().insertAll(plan.inactiveMonths.map { PlanOffMonthEntity(PlanKind.INCOME, plan.id, it) })
            }
            BackupTable.EXPENSE_PLANS -> data.expensePlans.orEmpty().forEach { plan ->
                db.expensePlanDao().insert(plan.toEntity())
                db.planOffMonthDao().insertAll(plan.inactiveMonths.map { PlanOffMonthEntity(PlanKind.EXPENSE, plan.id, it) })
            }
            BackupTable.DEBT_PLANS -> data.debtPlans.orEmpty().forEach { db.debtPlanDao().insert(it.toEntity()) }
            BackupTable.DEBTS -> data.debts.orEmpty().forEach { db.debtDao().insert(it.toEntity()) }
            BackupTable.RECURRING_RULES ->
                data.recurringRules.orEmpty().forEach { db.recurringDao().insertRule(it.toEntity()) }
            BackupTable.RECURRING_POSTINGS ->
                data.recurringPostings.orEmpty().forEach { db.recurringDao().insertPosting(it.toEntity()) }
        }
    }

    override suspend fun lastBackupAt(): Long? = prefs.lastBackupAtFlow.first()

    override fun newRecoveryCode(): String = RecoveryCode.generate()

    override fun normalizeRecoveryCode(input: String): String? = RecoveryCode.normalize(input)

    override fun isEncrypted(bytes: ByteArray): Boolean = BackupCrypto.isEncrypted(bytes)

    private fun validatePassword(password: CharArray) {
        if (password.size < MIN_PASSWORD) throw UserMessageException(userMsg(MsgKey.BACKUP_PASSWORD_TOO_SHORT, MIN_PASSWORD))
        if (password.all { it.isDigit() }) throw UserMessageException(userMsg(MsgKey.BACKUP_PASSWORD_DIGITS_ONLY))
    }

    private companion object {
        const val TAG = "SmartMoneyBackup"
    }
}

/** Validasi berkas sebagai input tak tepercaya (dokumen 04 §7). */
object BackupValidator {
    fun validate(file: BackupFile, encrypted: Boolean): BackupPayload {
        if (file.format != FORMAT) throw UserMessageException(userMsg(MsgKey.BACKUP_NOT_BACKUP_FILE))
        if (file.version < MIN_SUPPORTED_JSON_VERSION) throw UserMessageException(userMsg(MsgKey.BACKUP_FILE_INVALID))
        if (file.version > BACKUP_JSON_VERSION) {
            throw UserMessageException(userMsg(MsgKey.BACKUP_VERSION_NEWER))
        }
        val data = file.data
        // Berkas v1 memang belum punya ketiga tabel ini. Berkas v2 yang tidak memuatnya dianggap tidak lengkap.
        if (file.version >= JSON_VERSION_WITH_DEBT &&
            (data.incomePlans == null || data.debtPlans == null || data.debts == null)
        ) {
            throw UserMessageException(userMsg(MsgKey.BACKUP_FILE_INVALID))
        }
        // Berkas v3 yang tidak memuat transaksi berulang dianggap tidak lengkap, seperti tabel hutang di v2.
        if (file.version >= JSON_VERSION_WITH_RECURRING &&
            (data.recurringRules == null || data.recurringPostings == null)
        ) {
            throw UserMessageException(userMsg(MsgKey.BACKUP_FILE_INVALID))
        }
        // Berkas v4 yang tidak memuat rencana pengeluaran dianggap tidak lengkap, seperti tabel di versi sebelumnya.
        if (file.version >= JSON_VERSION_WITH_EXPENSE_PLANS && data.expensePlans == null) {
            throw UserMessageException(userMsg(MsgKey.BACKUP_FILE_INVALID))
        }
        // Berkas v5 yang tidak memuat lampiran dianggap tidak lengkap, seperti tabel di versi sebelumnya.
        if (file.version >= JSON_VERSION_WITH_ATTACHMENTS && data.attachments == null) {
            throw UserMessageException(userMsg(MsgKey.BACKUP_FILE_INVALID))
        }
        val incomePlans = data.incomePlans.orEmpty()
        val expensePlans = data.expensePlans.orEmpty()
        val debtPlans = data.debtPlans.orEmpty()
        val debts = data.debts.orEmpty()
        val recurringRules = data.recurringRules.orEmpty()
        val recurringPostings = data.recurringPostings.orEmpty()
        if (data.wallets.size > MAX_ROWS || data.categories.size > MAX_ROWS || data.transactions.size > MAX_ROWS ||
            incomePlans.size > MAX_ROWS || expensePlans.size > MAX_ROWS ||
            debtPlans.size > MAX_ROWS || debts.size > MAX_ROWS || data.attachments.orEmpty().size > MAX_ROWS
        ) {
            throw UserMessageException(userMsg(MsgKey.BACKUP_FILE_TOO_LARGE))
        }

        val walletIds = data.wallets.map { it.id }
        val categoryIds = data.categories.map { it.id }
        if (walletIds.size != walletIds.toSet().size || categoryIds.size != categoryIds.toSet().size) {
            throw UserMessageException(userMsg(MsgKey.BACKUP_ID_DUPLICATE))
        }
        data.wallets.forEach {
            if (it.name.isBlank() || it.name.length > MAX_WALLET_NAME) {
                throw UserMessageException(userMsg(MsgKey.BACKUP_WALLET_NAME_INVALID, MAX_WALLET_NAME))
            }
            if (runCatching { com.andreas.smartmoney.domain.model.WalletType.valueOf(it.type) }.isFailure) {
                throw UserMessageException(userMsg(MsgKey.BACKUP_WALLET_TYPE_INVALID))
            }
        }
        val categoryById = data.categories.associateBy { it.id }
        val seenNames = HashSet<String>()
        data.categories.forEach {
            if (it.kind != "INCOME" && it.kind != "EXPENSE") {
                throw UserMessageException(userMsg(MsgKey.BACKUP_CATEGORY_KIND_INVALID))
            }
            if (it.name.isBlank() || it.name.length > MAX_CATEGORY_NAME) {
                throw UserMessageException(userMsg(MsgKey.BACKUP_CATEGORY_NAME_INVALID, MAX_CATEGORY_NAME))
            }
            if (!seenNames.add(it.kind + "|" + it.name.lowercase())) {
                throw UserMessageException(userMsg(MsgKey.BACKUP_CATEGORY_NAME_DUPLICATE))
            }
        }

        var netWorth = Money.ZERO
        data.wallets.forEach { netWorth += Money(it.initialBalance) }
        data.transactions.forEach { tx ->
            if (tx.amount <= 0L || tx.amount > Money.MAX_PER_TRANSACTION) {
                throw UserMessageException(userMsg(MsgKey.BACKUP_TX_AMOUNT_INVALID))
            }
            if (tx.note.length > MAX_NOTE) throw UserMessageException(userMsg(MsgKey.BACKUP_NOTE_TOO_LONG, MAX_NOTE))
            if (tx.walletId !in walletIds) throw UserMessageException(userMsg(MsgKey.BACKUP_TX_WALLET_MISSING))
            when (tx.type) {
                "TRANSFER" -> {
                    val to = tx.toWalletId ?: throw UserMessageException(userMsg(MsgKey.BACKUP_TRANSFER_INCOMPLETE))
                    if (to == tx.walletId || to !in walletIds) throw UserMessageException(userMsg(MsgKey.BACKUP_TRANSFER_TARGET_INVALID))
                    if (tx.categoryId != null) throw UserMessageException(userMsg(MsgKey.BACKUP_TRANSFER_HAS_CATEGORY))
                    netWorth = netWorth
                }
                "INCOME", "EXPENSE" -> {
                    if (tx.toWalletId != null) throw UserMessageException(userMsg(MsgKey.BACKUP_TX_DATA_INVALID))
                    val category = categoryById[tx.categoryId ?: throw UserMessageException(userMsg(MsgKey.BACKUP_CATEGORY_REQUIRED))]
                        ?: throw UserMessageException(userMsg(MsgKey.BACKUP_CATEGORY_MISSING))
                    if (category.kind != tx.type) throw UserMessageException(userMsg(MsgKey.BACKUP_CATEGORY_KIND_MISMATCH))
                }
                else -> throw UserMessageException(userMsg(MsgKey.BACKUP_TX_TYPE_INVALID))
            }
            // Total kekayaan: transfer netral, hanya pemasukan dan pengeluaran yang mengubah total (dokumen 02 §4).
            netWorth = when (tx.type) {
                "INCOME" -> netWorth + Money(tx.amount)
                "EXPENSE" -> netWorth - Money(tx.amount)
                else -> netWorth
            }
        }
        // Pelunasan hutang sudah termasuk di transaksi di atas, jadi total kekayaan tidak berubah oleh tabel hutang.
        validateIncomePlans(incomePlans)
        validateExpensePlans(expensePlans)
        validateDebtTables(debtPlans, debts, data.transactions)
        validateRecurring(
            recurringRules,
            recurringPostings,
            walletIds = walletIds.toSet(),
            categories = categoryById,
            transactionIds = data.transactions.map { it.id }.toSet(),
        )
        validateAttachments(data.attachments.orEmpty(), data.transactions.map { it.id }.toSet())
        data.credentials.orEmpty().forEach { dto ->
            if (runCatching { AiProviderId.valueOf(dto.provider) }.isFailure) {
                throw UserMessageException(userMsg(MsgKey.BACKUP_PROVIDER_INVALID))
            }
            if (dto.apiKey.length < 8) throw UserMessageException(userMsg(MsgKey.BACKUP_API_KEY_INVALID))
            UrlRules.normalize(dto.baseUrl)
        }

        val times = data.transactions.map { it.occurredAt }
        val preview = BackupPreview(
            createdAt = file.createdAt,
            walletCount = data.wallets.size,
            categoryCount = data.categories.size,
            transactionCount = data.transactions.size,
            credentialCount = data.credentials?.size ?: 0,
            earliestMillis = times.minOrNull(),
            latestMillis = times.maxOrNull(),
            netWorth = netWorth,
            encrypted = encrypted,
        )
        return BackupPayload(data, preview)
    }

    /**
     * Transaksi berulang (dokumen 09 §4). Aturan diperiksa dengan [RecurringRules.validate] yang sama dengan saat
     * disimpan, kategori harus sejenis dengan jenisnya, dan kejadian yang tercatat harus mengacu ke aturan dan
     * transaksi yang ada di berkas.
     */
    /**
     * Lampiran harus mengacu ke transaksi yang ada di berkas, dan namanya, tipenya, serta ukurannya harus sesuai batas.
     * Isi base64 harus bisa didekode dan panjangnya harus sama dengan [AttachmentDto.sizeBytes].
     */
    private fun validateAttachments(attachments: List<AttachmentDto>, transactionIds: Set<Long>) {
        val ids = attachments.map { it.id }
        if (ids.size != ids.toSet().size) throw UserMessageException(userMsg(MsgKey.BACKUP_ID_DUPLICATE))
        attachments.forEach { dto ->
            val invalid = dto.transactionId !in transactionIds ||
                dto.fileName.isBlank() || dto.fileName.length > TransactionRules.MAX_ATTACHMENT_NAME ||
                dto.mimeType.isBlank() || dto.mimeType.length > MAX_MIME ||
                dto.sizeBytes <= 0L || dto.sizeBytes > TransactionRules.MAX_ATTACHMENT_BYTES
            if (invalid) throw UserMessageException(userMsg(MsgKey.BACKUP_ATTACHMENT_INVALID))
            val decoded = runCatching { Base64.getDecoder().decode(dto.dataBase64) }.getOrNull()
                ?: throw UserMessageException(userMsg(MsgKey.BACKUP_ATTACHMENT_INVALID))
            if (decoded.size.toLong() != dto.sizeBytes) throw UserMessageException(userMsg(MsgKey.BACKUP_ATTACHMENT_INVALID))
        }
    }

    private fun validateRecurring(
        rules: List<RecurringRuleDto>,
        postings: List<RecurringPostingDto>,
        walletIds: Set<Long>,
        categories: Map<Long, CategoryDto>,
        transactionIds: Set<Long>,
    ) {
        requireUnique(rules.map { it.id })
        requireUnique(postings.map { it.id })
        rules.forEach { r ->
            val type = runCatching { TxType.valueOf(r.type) }.getOrNull()
            val start = monthOrNull(r.startMonth)
            val end = monthOrNull(r.endMonth)
            val draft = if (type != null && start != null && end != null) {
                RecurringDraft(type, r.title, Money(r.amount), r.walletId, r.categoryId, start, end, r.dayOfMonth)
            } else {
                null
            }
            val expectedKind = if (type == TxType.INCOME) "INCOME" else "EXPENSE"
            val ok = draft != null && RecurringRules.validate(draft) == null &&
                r.walletId in walletIds &&
                r.categoryId?.let { categories[it] }?.kind == expectedKind
            if (!ok) throw UserMessageException(userMsg(MsgKey.BACKUP_RECURRING_INVALID))
        }
        val ruleIds = rules.map { it.id }.toSet()
        postings.forEach { p ->
            val ok = p.ruleId in ruleIds && monthOrNull(p.period) != null &&
                (p.transactionId == null || p.transactionId in transactionIds)
            if (!ok) throw UserMessageException(userMsg(MsgKey.BACKUP_RECURRING_INVALID))
        }
        if (postings.map { it.ruleId to it.period }.toSet().size != postings.size) {
            throw UserMessageException(userMsg(MsgKey.BACKUP_RECURRING_INVALID))
        }
    }

    /** Rencana pemasukan (dokumen 09 §2.3): label, jumlah, rentang, dan bulan nonaktif sama dengan aturan saat disimpan. */
    private fun validateIncomePlans(plans: List<IncomePlanDto>) {
        requireUnique(plans.map { it.id })
        plans.forEach { p ->
            if (!planOk(p.label, IncomePlanRules.MAX_LABEL, p.amount, p.startMonth, p.endMonth, p.inactiveMonths)) {
                throw UserMessageException(userMsg(MsgKey.BACKUP_INCOME_INVALID))
            }
        }
    }

    /** Rencana pengeluaran (dokumen 09 §2.3b): aturannya sama dengan rencana pemasukan. */
    private fun validateExpensePlans(plans: List<ExpensePlanDto>) {
        requireUnique(plans.map { it.id })
        plans.forEach { p ->
            if (!planOk(p.label, ExpensePlanRules.MAX_LABEL, p.amount, p.startMonth, p.endMonth, p.inactiveMonths)) {
                throw UserMessageException(userMsg(MsgKey.BACKUP_EXPENSE_INVALID))
            }
        }
    }

    /** Bentuk bersama rencana: label, jumlah, rentang, dan bulan nonaktif yang unik serta berada di dalam rentang. */
    private fun planOk(
        label: String,
        maxLabel: Int,
        amount: Long,
        startKey: Int,
        endKey: Int,
        inactiveKeys: List<Int>,
    ): Boolean {
        val start = monthOrNull(startKey) ?: return false
        val end = monthOrNull(endKey) ?: return false
        if (!textOk(label, maxLabel) || amount !in 1L..Money.MAX_PER_TRANSACTION || start.isAfter(end)) return false
        val inactive = inactiveKeys.map { monthOrNull(it) ?: return false }
        return inactive.toSet().size == inactive.size && inactive.all { !it.isBefore(start) && !it.isAfter(end) }
    }

    /**
     * Hutang dan rencananya (dokumen 09 §1, §4). Tautan harus utuh: planId dan paymentTransactionId harus
     * mengacu ke baris yang ada di berkas. Pelunasan harus berupa pengeluaran senilai hutang, dan setiap
     * transaksi hanya boleh melunasi satu hutang (indeks unik di tabel debts).
     */
    private fun validateDebtTables(plans: List<DebtPlanDto>, debts: List<DebtDto>, transactions: List<TransactionDto>) {
        requireUnique(plans.map { it.id })
        requireUnique(debts.map { it.id })
        plans.forEach { validateDebtPlan(it) }

        val planById = plans.associateBy { it.id }
        val txById = transactions.associateBy { it.id }
        val paymentIds = HashSet<Long>()
        debts.forEach { d ->
            validateDebt(d)
            val planId = d.planId
            if (planId == null) {
                if (d.installmentNo != null) throw UserMessageException(userMsg(MsgKey.BACKUP_DEBT_INVALID))
            } else {
                val plan = planById[planId] ?: throw UserMessageException(userMsg(MsgKey.BACKUP_DEBT_LINK_MISSING))
                val no = d.installmentNo ?: throw UserMessageException(userMsg(MsgKey.BACKUP_DEBT_INVALID))
                if (no !in 1..plan.tenor) throw UserMessageException(userMsg(MsgKey.BACKUP_DEBT_INVALID))
            }
            // Pelunasan lewat transaksi harus punya paidAt. Lunas tanpa transaksi (dicatat saat input) sah (dokumen 09 §1.4).
            if (d.paymentTransactionId != null && d.paidAt == null) {
                throw UserMessageException(userMsg(MsgKey.BACKUP_DEBT_PAYMENT_INVALID))
            }
            d.paymentTransactionId?.let { txId ->
                val tx = txById[txId] ?: throw UserMessageException(userMsg(MsgKey.BACKUP_DEBT_LINK_MISSING))
                if (tx.type != "EXPENSE" || tx.amount != d.amount) {
                    throw UserMessageException(userMsg(MsgKey.BACKUP_DEBT_PAYMENT_INVALID))
                }
                if (!paymentIds.add(txId)) throw UserMessageException(userMsg(MsgKey.BACKUP_DEBT_PAYMENT_INVALID))
            }
        }

        // Setiap rencana harus punya cicilan 1..tenor tepat sekali, dan jumlahnya sama dengan pokok + bunga.
        val installmentsByPlan = debts.filter { it.planId != null }.groupBy { it.planId!! }
        plans.forEach { plan ->
            val installments = installmentsByPlan[plan.id].orEmpty()
            val numbers = installments.mapNotNull { it.installmentNo }.toSet()
            val total = DebtRules.totalInterest(Money(plan.principal), plan.interestBps, plan.tenor).minor + plan.principal
            val complete = installments.size == plan.tenor && numbers == (1..plan.tenor).toSet()
            if (!complete || installments.sumOf { it.amount } != total) {
                throw UserMessageException(userMsg(MsgKey.BACKUP_DEBT_INVALID))
            }
        }
    }

    private fun validateDebtPlan(p: DebtPlanDto) {
        val ok = textOk(p.title, DebtRules.MAX_TITLE) &&
            textOk(p.description, DebtRules.MAX_DESCRIPTION, allowEmpty = true) &&
            textOk(p.creditor, DebtRules.MAX_CREDITOR) &&
            enumOk<InstallmentCategory>(p.category) &&
            enumOk<DebtUrgency>(p.urgency) &&
            p.principal in 1L..Money.MAX_PER_TRANSACTION &&
            p.principal >= p.tenor &&
            p.interestBps in 0..DebtRules.MAX_BPS &&
            p.tenor in 1..DebtRules.MAX_TENOR &&
            dateOrNull(p.firstDueEpochDay) != null
        if (!ok) throw UserMessageException(userMsg(MsgKey.BACKUP_DEBT_INVALID))
    }

    private fun validateDebt(d: DebtDto) {
        val ok = textOk(d.title, DebtRules.MAX_TITLE) &&
            textOk(d.description, DebtRules.MAX_DESCRIPTION, allowEmpty = true) &&
            textOk(d.creditor, DebtRules.MAX_CREDITOR) &&
            enumOk<DebtUrgency>(d.urgency) &&
            d.amount in 1L..Money.MAX_PER_TRANSACTION &&
            dateOrNull(d.dueEpochDay) != null
        if (!ok) throw UserMessageException(userMsg(MsgKey.BACKUP_DEBT_INVALID))
    }

    private fun requireUnique(ids: List<Long>) {
        if (ids.size != ids.toSet().size) throw UserMessageException(userMsg(MsgKey.BACKUP_ID_DUPLICATE))
    }

    private fun textOk(text: String, max: Int, allowEmpty: Boolean = false): Boolean {
        val trimmed = text.trim()
        return (allowEmpty || trimmed.isNotEmpty()) && trimmed.length <= max
    }

    private inline fun <reified E : Enum<E>> enumOk(name: String): Boolean =
        runCatching { enumValueOf<E>(name) }.isSuccess

    private fun monthOrNull(key: Int): YearMonth? = runCatching { YearMonth.of(key / 100, key % 100) }.getOrNull()

    private fun dateOrNull(epochDay: Long): LocalDate? = runCatching { LocalDate.ofEpochDay(epochDay) }.getOrNull()
}

private fun WalletEntity.toDto() = WalletDto(id, name, type, initialBalance, currency, colorHex, isArchived, createdAt)

private fun CategoryEntity.toDto() =
    CategoryDto(id, name, kind, iconKey, colorHex, systemKey, isArchived, sortOrder, createdAt)

private fun TransactionAttachmentEntity.toDto() = AttachmentDto(
    id, transactionId, fileName, mimeType, sizeBytes, Base64.getEncoder().encodeToString(data), createdAt,
)

private fun AttachmentDto.toEntity() = TransactionAttachmentEntity(
    id = id,
    transactionId = transactionId,
    fileName = fileName,
    mimeType = mimeType,
    sizeBytes = sizeBytes,
    data = Base64.getDecoder().decode(dataBase64),
    createdAt = createdAt,
)

private fun TransactionEntity.toDto() = TransactionDto(
    id, type, amount, walletId, toWalletId, categoryId, note, occurredAt, createdAt, updatedAt, source,
)

private fun IncomePlanEntity.toDto(inactiveMonths: List<Int>) =
    IncomePlanDto(id, label, amount, startMonth, endMonth, createdAt, inactiveMonths)

private fun ExpensePlanEntity.toDto(inactiveMonths: List<Int>) =
    ExpensePlanDto(id, label, amount, startMonth, endMonth, createdAt, inactiveMonths)

/** Bulan nonaktif sebuah rencana dalam bentuk yyyyMM, diurutkan agar berkas stabil. */
private fun List<PlanOffMonthEntity>.keysFor(kind: String, planId: Long): List<Int> =
    filter { it.kind == kind && it.planId == planId }.map { it.month }.sorted()

private fun DebtPlanEntity.toDto() = DebtPlanDto(
    id, title, description, creditor, category, urgency, principal, interestBps, tenor, firstDueEpochDay, createdAt,
)

private fun DebtEntity.toDto() = DebtDto(
    id, planId, installmentNo, title, description, creditor, urgency, amount, dueEpochDay, paidAt,
    paymentTransactionId, createdAt,
)

private fun AiCredentialEntity.toDto() = CredentialDto(provider, label, apiKey, baseUrl, priority)

private fun WalletDto.toEntity() = WalletEntity(id, name, type, initialBalance, currency, colorHex, isArchived, createdAt)

private fun CategoryDto.toEntity() =
    CategoryEntity(id, name, kind, iconKey, colorHex, systemKey, isArchived, sortOrder, createdAt)

private fun TransactionDto.toEntity() = TransactionEntity(
    id, type, amount, walletId, toWalletId, categoryId, note, occurredAt, createdAt, updatedAt, source,
)

private fun IncomePlanDto.toEntity() = IncomePlanEntity(id, label, amount, startMonth, endMonth, createdAt)

private fun ExpensePlanDto.toEntity() = ExpensePlanEntity(id, label, amount, startMonth, endMonth, createdAt)

private fun RecurringRuleEntity.toDto() = RecurringRuleDto(
    id, type, title, amount, walletId, categoryId, startMonth, endMonth, dayOfMonth, createdAt,
)

private fun RecurringRuleDto.toEntity() = RecurringRuleEntity(
    id, type, title, amount, walletId, categoryId, startMonth, endMonth, dayOfMonth, createdAt,
)

private fun RecurringPostingEntity.toDto() = RecurringPostingDto(id, ruleId, period, transactionId, postedAt)

private fun RecurringPostingDto.toEntity() = RecurringPostingEntity(id, ruleId, period, transactionId, postedAt)

private fun DebtPlanDto.toEntity() = DebtPlanEntity(
    id, title, description, creditor, category, urgency, principal, interestBps, tenor, firstDueEpochDay, createdAt,
)

private fun DebtDto.toEntity() = DebtEntity(
    id, planId, installmentNo, title, description, creditor, urgency, amount, dueEpochDay, paidAt,
    paymentTransactionId, createdAt,
)

private fun CredentialDto.toEntity(now: Long) = AiCredentialEntity(
    provider = provider,
    label = label,
    apiKey = apiKey,
    baseUrl = baseUrl,
    priority = priority,
    enabled = false,
    status = "ACTIVE",
    createdAt = now,
)
