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
import com.andreas.smartmoney.data.db.TransactionEntity
import com.andreas.smartmoney.data.db.WalletEntity
import com.andreas.smartmoney.data.prefs.AppPreferences
import com.andreas.smartmoney.domain.model.AiProviderId
import com.andreas.smartmoney.domain.model.BackupPreview
import com.andreas.smartmoney.domain.model.BackupSecretKind
import com.andreas.smartmoney.domain.model.OpenedBackup
import com.andreas.smartmoney.domain.repository.BackupRepository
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
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

private const val FORMAT = "smartmoney-backup"
private const val FORMAT_VERSION = 1
private val APP_VERSION = BuildConfig.VERSION_NAME
private const val MAX_FILE_BYTES = 64 * 1024 * 1024
private const val MAX_PLAIN_BYTES = 256 * 1024 * 1024
private const val MAX_ROWS = 1_000_000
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
    val credentials: List<CredentialDto>? = null,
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
        header[4] = FORMAT_VERSION.toByte()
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
        if (file[4] != FORMAT_VERSION.toByte() || file[5] != KDF_ARGON2ID) {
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
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    override suspend fun createBackup(
        encrypt: Boolean,
        secret: CharArray?,
        secretKind: BackupSecretKind?,
        includeCredentials: Boolean,
    ): ByteArray = withContext(Dispatchers.Default) {
        val now = clock()
        val credentials = if (encrypt && includeCredentials) {
            db.aiDao().allCredentials().map { it.toDto() }
        } else {
            null
        }
        val file = BackupFile(
            format = FORMAT,
            version = FORMAT_VERSION,
            createdAt = now,
            appVersion = APP_VERSION,
            data = BackupData(
                wallets = db.walletDao().all().map { it.toDto() },
                categories = db.categoryDao().all().map { it.toDto() },
                transactions = db.transactionDao().all().map { it.toDto() },
                credentials = credentials,
            ),
        )
        val plain = json.encodeToString(BackupFile.serializer(), file).toByteArray(Charsets.UTF_8)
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
            val file = try {
                json.decodeFromString(BackupFile.serializer(), String(plain, Charsets.UTF_8))
            } catch (e: SerializationException) {
                throw UserMessageException(userMsg(MsgKey.BACKUP_FILE_CORRUPT))
            }
            BackupValidator.validate(file, encrypted)
        }

    override suspend fun restore(opened: OpenedBackup, includeCredentials: Boolean) {
        val payload = opened as? BackupPayload ?: throw UserMessageException(userMsg(MsgKey.BACKUP_FILE_INVALID))
        withContext(Dispatchers.IO) {
            db.withTransaction {
                db.transactionDao().deleteAll()
                db.categoryDao().deleteAll()
                db.walletDao().deleteAll()
                payload.data.wallets.forEach { db.walletDao().insert(it.toEntity()) }
                payload.data.categories.forEach { db.categoryDao().insert(it.toEntity()) }
                payload.data.transactions.forEach { db.transactionDao().insert(it.toEntity()) }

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
        if (file.version < 1) throw UserMessageException(userMsg(MsgKey.BACKUP_FILE_INVALID))
        if (file.version > FORMAT_VERSION) {
            throw UserMessageException(userMsg(MsgKey.BACKUP_VERSION_NEWER))
        }
        val data = file.data
        if (data.wallets.size > MAX_ROWS || data.categories.size > MAX_ROWS || data.transactions.size > MAX_ROWS) {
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
}

private fun WalletEntity.toDto() = WalletDto(id, name, type, initialBalance, currency, colorHex, isArchived, createdAt)

private fun CategoryEntity.toDto() =
    CategoryDto(id, name, kind, iconKey, colorHex, systemKey, isArchived, sortOrder, createdAt)

private fun TransactionEntity.toDto() = TransactionDto(
    id, type, amount, walletId, toWalletId, categoryId, note, occurredAt, createdAt, updatedAt, source,
)

private fun AiCredentialEntity.toDto() = CredentialDto(provider, label, apiKey, baseUrl, priority)

private fun WalletDto.toEntity() = WalletEntity(id, name, type, initialBalance, currency, colorHex, isArchived, createdAt)

private fun CategoryDto.toEntity() =
    CategoryEntity(id, name, kind, iconKey, colorHex, systemKey, isArchived, sortOrder, createdAt)

private fun TransactionDto.toEntity() = TransactionEntity(
    id, type, amount, walletId, toWalletId, categoryId, note, occurredAt, createdAt, updatedAt, source,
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
