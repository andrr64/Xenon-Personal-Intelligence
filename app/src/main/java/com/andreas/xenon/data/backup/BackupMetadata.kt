package com.andreas.xenon.data.backup

import com.andreas.xenon.BuildConfig
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.orFailMsg
import com.andreas.xenon.core.result.requireMsg
import com.andreas.xenon.core.validation.isValidText
import com.andreas.xenon.data.db.DB_SCHEMA_VERSION
import com.andreas.xenon.domain.model.BackupCompatibility
import com.andreas.xenon.domain.model.BackupIntegrityStatus
import com.andreas.xenon.domain.model.BackupWarningKind
import com.andreas.xenon.domain.model.Currency
import java.io.OutputStream
import java.security.DigestOutputStream
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID
import kotlin.math.abs
import kotlinx.serialization.Serializable

/**
 * Metadata standar pada cadangan v7 untuk memverifikasi asal, skema, fitur, dan integritas (SHA-384).
 * Tidak menyimpan data pribadi atau pengenal perangkat (ADR-001).
 */
@Serializable
data class BackupMetadata(
    val backupId: String,
    val appId: String,
    val appVersion: String,
    val appVersionCode: Int,
    val dbSchemaVersion: Int,
    val minAppVersionCode: Int? = null,
    val minDbSchemaVersion: Int? = null,
    val buildType: String = "release",
    val platform: String = "android",
    val baseCurrency: String = "IDR",
    val createdAtIso: String,
    val encrypted: Boolean,
    val includesCredentials: Boolean,
    val requiredFeatures: List<String> = emptyList(),
    val optionalFeatures: List<String> = emptyList(),
    val tables: List<String> = emptyList(),
    val counts: Map<String, Int> = emptyMap(),
    val checksumAlgorithm: String = BackupIntegrity.CHECKSUM_ALGORITHM,
    val payloadChecksum: String,
)

/** Lingkungan aplikasi saat cadangan dibuat atau dibuka. Dapat disuntikkan di tes. */
data class BackupRuntimeEnv(
    val appId: String,
    val appVersion: String,
    val appVersionCode: Int,
    val dbSchemaVersion: Int,
    val buildType: String,
) {
    companion object {
        fun current(): BackupRuntimeEnv = BackupRuntimeEnv(
            appId = BuildConfig.APPLICATION_ID,
            appVersion = BuildConfig.VERSION_NAME,
            appVersionCode = BuildConfig.VERSION_CODE,
            dbSchemaVersion = DB_SCHEMA_VERSION,
            buildType = BuildConfig.BUILD_TYPE,
        )
    }
}

/** Registri fitur dan manifest tabel kanonik yang dikenali versi aplikasi ini. */
object BackupCapabilities {
    const val CORE_FINANCE = "core_finance"
    const val DEBT_PAYMENTS = "debt_payments"
    const val FUTURE_PLANS = "future_plans"
    const val RECURRING = "recurring"
    const val ATTACHMENTS = "attachments"
    const val GOALS = "goals"
    const val SPEND_LIMITS = "spend_limits"
    const val SPEND_LIMIT_CUSTOM_CYCLE = "spend_limit_custom_cycle"
    const val MULTI_CATEGORY_SPLITS = "multi_category_splits"
    const val FX_CURRENCY = "fx_currency"
    const val MONTH_REDUCTIONS = "month_reductions"
    const val DEBT_OFF_MONTHS = "debt_off_months"

    val SUPPORTED_FEATURES: Set<String> = setOf(
        CORE_FINANCE,
        DEBT_PAYMENTS,
        FUTURE_PLANS,
        RECURRING,
        ATTACHMENTS,
        GOALS,
        SPEND_LIMITS,
        SPEND_LIMIT_CUSTOM_CYCLE,
        MULTI_CATEGORY_SPLITS,
        FX_CURRENCY,
        MONTH_REDUCTIONS,
        DEBT_OFF_MONTHS,
    )

    internal val CANONICAL_TABLES: List<String> = RESTORE_INSERT_ORDER.map { it.key }

    fun detectRequiredFeatures(data: BackupData): List<String> {
        val features = mutableSetOf(CORE_FINANCE)
        if (!data.debts.isNullOrEmpty() || !data.debtPlans.isNullOrEmpty() ||
            !data.debtPaymentBatches.isNullOrEmpty() || !data.debtPayments.isNullOrEmpty()
        ) {
            features += DEBT_PAYMENTS
        }
        if (data.debts.orEmpty().any { it.offMonths.isNotEmpty() }) features += DEBT_OFF_MONTHS
        if (!data.incomePlans.isNullOrEmpty() || !data.expensePlans.isNullOrEmpty()) features += FUTURE_PLANS
        if (data.monthReductions.isNotEmpty()) features += MONTH_REDUCTIONS
        if (!data.recurringRules.isNullOrEmpty() || !data.recurringPostings.isNullOrEmpty()) features += RECURRING
        if (!data.attachments.isNullOrEmpty()) features += ATTACHMENTS
        if (!data.goals.isNullOrEmpty()) features += GOALS
        if (!data.spendLimits.isNullOrEmpty()) features += SPEND_LIMITS
        if (data.spendLimits.orEmpty().any { it.anchorDay != null || it.anchorEpochDay != null }) {
            features += SPEND_LIMIT_CUSTOM_CYCLE
        }
        val hasMultiSplit = data.transactionCategories.orEmpty()
            .groupBy { it.transactionId }
            .any { (_, group) -> group.size > 1 }
        if (hasMultiSplit) features += MULTI_CATEGORY_SPLITS
        val hasForeignCurrency = data.wallets.any { it.currency != Currency.IDR.name } ||
            data.transactions.any { it.currency != null && it.currency != Currency.IDR.name }
        if (hasForeignCurrency) features += FX_CURRENCY
        return features.sorted()
    }
}

/** Perhitungan checksum SHA-384 (NSA CNSA 2.0) secara streaming tanpa buffer besar di memori. */
object BackupIntegrity {
    const val CHECKSUM_ALGORITHM = "SHA-384"
    private const val SHA384_BYTE_LEN = 48
    private const val SHA384_HEX_LEN = SHA384_BYTE_LEN * 2
    private const val CREDENTIALS_COUNT_KEY = "credentials"

    private val HEX_CHARS = "0123456789abcdef".toCharArray()

    private object NullOutputStream : OutputStream() {
        override fun write(b: Int) = Unit
        override fun write(b: ByteArray, off: Int, len: Int) = Unit
    }

    fun sha384OfData(data: BackupData): String {
        val digest = MessageDigest.getInstance(CHECKSUM_ALGORITHM)
        DigestOutputStream(NullOutputStream, digest).use { out ->
            BackupCodec.encodeDataTo(data, out)
            out.flush()
        }
        return digest.digest().toHexLower()
    }

    fun matchesChecksum(expectedHex: String, actualHex: String): Boolean {
        val expectedBytes = decodeHexStrict(expectedHex) ?: return false
        val actualBytes = decodeHexStrict(actualHex) ?: return false
        return MessageDigest.isEqual(expectedBytes, actualBytes)
    }

    fun countsOf(data: BackupData): Map<String, Int> = linkedMapOf(
        BackupTable.WALLETS.key to data.wallets.size,
        BackupTable.CATEGORIES.key to data.categories.size,
        BackupTable.SPEND_LIMITS.key to data.spendLimits.orEmpty().size,
        BackupTable.TRANSACTIONS.key to data.transactions.size,
        BackupTable.TRANSACTION_ATTACHMENTS.key to data.attachments.orEmpty().size,
        BackupTable.TRANSACTION_CATEGORIES.key to data.transactionCategories.orEmpty().size,
        BackupTable.INCOME_PLANS.key to data.incomePlans.orEmpty().size,
        BackupTable.EXPENSE_PLANS.key to data.expensePlans.orEmpty().size,
        BackupTable.DEBT_PLANS.key to data.debtPlans.orEmpty().size,
        BackupTable.DEBTS.key to data.debts.orEmpty().size,
        BackupTable.DEBT_PAYMENT_BATCHES.key to data.debtPaymentBatches.orEmpty().size,
        BackupTable.DEBT_PAYMENTS.key to data.debtPayments.orEmpty().size,
        BackupTable.GOALS.key to data.goals.orEmpty().size,
        BackupTable.RECURRING_RULES.key to data.recurringRules.orEmpty().size,
        BackupTable.RECURRING_POSTINGS.key to data.recurringPostings.orEmpty().size,
        BackupTable.MONTH_REDUCTIONS.key to data.monthReductions.size,
        CREDENTIALS_COUNT_KEY to (data.credentials?.size ?: 0),
    )

    fun buildMetadata(
        data: BackupData,
        createdAt: Long,
        encrypted: Boolean,
        env: BackupRuntimeEnv = BackupRuntimeEnv.current(),
        backupId: String = UUID.randomUUID().toString(),
    ): BackupMetadata = BackupMetadata(
        backupId = backupId,
        appId = env.appId,
        appVersion = env.appVersion,
        appVersionCode = env.appVersionCode,
        dbSchemaVersion = env.dbSchemaVersion,
        buildType = env.buildType,
        platform = PLATFORM_ANDROID,
        baseCurrency = Currency.IDR.name,
        createdAtIso = Instant.ofEpochMilli(createdAt).toString(),
        encrypted = encrypted,
        includesCredentials = data.credentials != null,
        requiredFeatures = BackupCapabilities.detectRequiredFeatures(data),
        optionalFeatures = emptyList(),
        tables = BackupCapabilities.CANONICAL_TABLES,
        counts = countsOf(data),
        checksumAlgorithm = CHECKSUM_ALGORITHM,
        payloadChecksum = sha384OfData(data),
    )

    private fun ByteArray.toHexLower(): String {
        val out = CharArray(size * 2)
        for (i in indices) {
            val v = this[i].toInt() and 0xFF
            out[i * 2] = HEX_CHARS[v ushr 4]
            out[i * 2 + 1] = HEX_CHARS[v and 0x0F]
        }
        return String(out)
    }

    private fun decodeHexStrict(hex: String): ByteArray? {
        if (hex.length != SHA384_HEX_LEN) return null
        val out = ByteArray(SHA384_BYTE_LEN)
        for (i in out.indices) {
            val hi = hexDigit(hex[i * 2]) ?: return null
            val lo = hexDigit(hex[i * 2 + 1]) ?: return null
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }

    private fun hexDigit(c: Char): Int? = when (c) {
        in '0'..'9' -> c - '0'
        in 'a'..'f' -> c - 'a' + 10
        in 'A'..'F' -> c - 'A' + 10
        else -> null
    }
}

/** Hasil evaluasi metadata & kompatibilitas sebelum isi tabel dipulihkan. */
data class CompatibilityResult(
    val integrity: BackupIntegrityStatus,
    val compatibility: BackupCompatibility,
    val warnings: List<BackupWarningKind>,
)

/** Memvalidasi metadata, checksum SHA-384, dan mendeteksi kondisi spesial kompatibilitas. */
object BackupCompatibilityEvaluator {
    private const val MAX_APP_VERSION_LEN = 64
    private const val MAX_BACKUP_ID_LEN = 64
    private const val MAX_APP_ID_LEN = 128
    private const val ISO_TOLERANCE_MS = 1_000L
    private const val FUTURE_CLOCK_TOLERANCE_MS = 24L * 60L * 60L * 1_000L

    fun evaluate(
        file: BackupFile,
        encrypted: Boolean,
        env: BackupRuntimeEnv,
        nowMillis: Long,
    ): CompatibilityResult {
        requireMsg(file.createdAt > 0L, MsgKey.BACKUP_METADATA_INVALID)
        requireMsg(isValidText(file.appVersion, MAX_APP_VERSION_LEN), MsgKey.BACKUP_METADATA_INVALID)
        requireMsg(encrypted || file.data.credentials == null, MsgKey.BACKUP_PLAIN_HAS_CREDENTIALS)

        val warnings = mutableListOf<BackupWarningKind>()
        val meta = file.metadata
        if (file.version < JSON_VERSION_WITH_STANDARD_METADATA && meta == null) {
            warnings += BackupWarningKind.LEGACY_FORMAT
            if (file.createdAt > nowMillis + FUTURE_CLOCK_TOLERANCE_MS) {
                warnings += BackupWarningKind.FUTURE_TIMESTAMP
            }
            return CompatibilityResult(
                integrity = if (encrypted) BackupIntegrityStatus.VERIFIED_ENCRYPTED else BackupIntegrityStatus.UNVERIFIED_LEGACY,
                compatibility = BackupCompatibility.COMPATIBLE_WITH_WARNINGS,
                warnings = warnings,
            )
        }

        val verifiedMeta = meta.orFailMsg(MsgKey.BACKUP_METADATA_INVALID)
        verifyMetadataHardening(file, verifiedMeta, encrypted, env)

        if (verifiedMeta.appVersionCode > env.appVersionCode) warnings += BackupWarningKind.NEWER_APP_VERSION
        if (verifiedMeta.dbSchemaVersion > env.dbSchemaVersion) warnings += BackupWarningKind.NEWER_DB_SCHEMA
        if (verifiedMeta.dbSchemaVersion < env.dbSchemaVersion) warnings += BackupWarningKind.OLDER_DB_SCHEMA
        if (verifiedMeta.buildType != env.buildType) warnings += BackupWarningKind.DIFFERENT_BUILD_TYPE
        if (verifiedMeta.optionalFeatures.any { it !in BackupCapabilities.SUPPORTED_FEATURES }) {
            warnings += BackupWarningKind.UNKNOWN_OPTIONAL_FEATURES
        }
        if (file.createdAt > nowMillis + FUTURE_CLOCK_TOLERANCE_MS) warnings += BackupWarningKind.FUTURE_TIMESTAMP

        return CompatibilityResult(
            integrity = if (encrypted) BackupIntegrityStatus.VERIFIED_ENCRYPTED else BackupIntegrityStatus.VERIFIED_CHECKSUM,
            compatibility = if (warnings.isEmpty()) BackupCompatibility.COMPATIBLE else BackupCompatibility.COMPATIBLE_WITH_WARNINGS,
            warnings = warnings,
        )
    }

    private fun verifyMetadataHardening(
        file: BackupFile,
        meta: BackupMetadata,
        encrypted: Boolean,
        env: BackupRuntimeEnv,
    ) {
        requireMsg(isValidText(meta.backupId, MAX_BACKUP_ID_LEN), MsgKey.BACKUP_METADATA_INVALID)
        requireMsg(isValidText(meta.appId, MAX_APP_ID_LEN), MsgKey.BACKUP_METADATA_INVALID)
        requireMsg(meta.appId == env.appId, MsgKey.BACKUP_APP_MISMATCH)
        requireMsg(meta.appVersion == file.appVersion, MsgKey.BACKUP_METADATA_MISMATCH)
        requireMsg(meta.appVersionCode > 0 && meta.dbSchemaVersion > 0, MsgKey.BACKUP_METADATA_INVALID)
        requireMsg(meta.minAppVersionCode == null || meta.minAppVersionCode > 0, MsgKey.BACKUP_METADATA_INVALID)
        requireMsg(meta.minDbSchemaVersion == null || meta.minDbSchemaVersion > 0, MsgKey.BACKUP_METADATA_INVALID)
        requireMsg(meta.platform == PLATFORM_ANDROID && meta.baseCurrency == Currency.IDR.name, MsgKey.BACKUP_METADATA_INVALID)

        val isoMillis = runCatching { Instant.parse(meta.createdAtIso).toEpochMilli() }.getOrNull()
            .orFailMsg(MsgKey.BACKUP_METADATA_INVALID)
        requireMsg(abs(isoMillis - file.createdAt) <= ISO_TOLERANCE_MS, MsgKey.BACKUP_METADATA_MISMATCH)

        requireMsg(meta.encrypted == encrypted, MsgKey.BACKUP_METADATA_MISMATCH)
        requireMsg(meta.includesCredentials == (file.data.credentials != null), MsgKey.BACKUP_METADATA_MISMATCH)
        requireMsg(!meta.includesCredentials || encrypted, MsgKey.BACKUP_PLAIN_HAS_CREDENTIALS)

        requireMsg(meta.minAppVersionCode == null || meta.minAppVersionCode <= env.appVersionCode, MsgKey.BACKUP_VERSION_NEWER)
        requireMsg(meta.minDbSchemaVersion == null || meta.minDbSchemaVersion <= env.dbSchemaVersion, MsgKey.BACKUP_VERSION_NEWER)
        requireMsg(meta.requiredFeatures.all { it in BackupCapabilities.SUPPORTED_FEATURES }, MsgKey.BACKUP_FEATURE_UNSUPPORTED)

        requireMsg(
            meta.tables.isNotEmpty() && meta.tables.toSet() == BackupCapabilities.CANONICAL_TABLES.toSet(),
            MsgKey.BACKUP_METADATA_MISMATCH,
        )
        requireMsg(meta.counts == BackupIntegrity.countsOf(file.data), MsgKey.BACKUP_METADATA_MISMATCH)

        requireMsg(meta.checksumAlgorithm == BackupIntegrity.CHECKSUM_ALGORITHM, MsgKey.BACKUP_METADATA_INVALID)
        val actualChecksum = BackupIntegrity.sha384OfData(file.data)
        requireMsg(BackupIntegrity.matchesChecksum(meta.payloadChecksum, actualChecksum), MsgKey.BACKUP_CHECKSUM_MISMATCH)
    }
}

private const val PLATFORM_ANDROID = "android"
