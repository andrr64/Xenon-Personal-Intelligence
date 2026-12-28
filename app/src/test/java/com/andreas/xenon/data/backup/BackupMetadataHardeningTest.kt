package com.andreas.xenon.data.backup

import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.UserMessageException
import com.andreas.xenon.domain.model.BackupCompatibility
import com.andreas.xenon.domain.model.BackupIntegrityStatus
import com.andreas.xenon.domain.model.BackupWarningKind
import java.time.LocalDate
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupMetadataHardeningTest {
    private val now = 1_760_000_000_000L
    private val env = BackupRuntimeEnv(
        appId = "com.andreas.xenon",
        appVersion = "3.4.1",
        appVersionCode = 50,
        dbSchemaVersion = 14,
        buildType = "release",
    )

    private fun baseData(): BackupData = BackupData(
        wallets = listOf(WalletDto(id = 1L, name = "Tunai", type = "CASH", initialBalance = 1_000_000L, createdAt = 1L)),
        categories = listOf(
            CategoryDto(id = 1L, name = "Makan", kind = "EXPENSE", iconKey = "food", createdAt = 1L),
            CategoryDto(id = 2L, name = "Gaji", kind = "INCOME", iconKey = "salary", createdAt = 1L),
        ),
        transactions = listOf(
            TransactionDto(id = 1L, type = "EXPENSE", amount = 50_000L, walletId = 1L, categoryId = 1L, occurredAt = now, createdAt = 1L, updatedAt = 1L),
        ),
        transactionCategories = listOf(
            TransactionCategoryDto(id = 1L, transactionId = 1L, categoryId = 1L, amount = 50_000L),
        ),
        incomePlans = listOf(IncomePlanDto(id = 10L, label = "Gaji", amount = 5_000_000L, startMonth = 202610, endMonth = 202612, createdAt = 1L)),
        expensePlans = listOf(ExpensePlanDto(id = 20L, label = "Kos", amount = 1_500_000L, startMonth = 202610, endMonth = 202612, createdAt = 1L)),
        debtPlans = emptyList(),
        debts = listOf(
            DebtDto(
                id = 30L,
                title = "Pinjaman",
                description = "",
                creditor = "Teman",
                urgency = "SEKUNDER",
                amount = 500_000L,
                dueEpochDay = LocalDate.of(2026, 11, 15).toEpochDay(),
                createdAt = 1L,
            ),
        ),
        debtPaymentBatches = emptyList(),
        debtPayments = emptyList(),
        recurringRules = emptyList(),
        recurringPostings = emptyList(),
        attachments = emptyList(),
        goals = emptyList(),
        spendLimits = emptyList(),
        monthReductions = emptyList(),
        credentials = null,
    )

    private fun buildV7(
        data: BackupData = baseData(),
        encrypted: Boolean = false,
        fileEnv: BackupRuntimeEnv = env,
        createdAt: Long = now,
        metadataEdit: BackupMetadata.() -> BackupMetadata = { this },
    ): BackupFile {
        val meta = BackupIntegrity.buildMetadata(
            data = data,
            createdAt = createdAt,
            encrypted = encrypted,
            env = fileEnv,
            backupId = "11111111-2222-4333-8444-555555555555",
        ).metadataEdit()
        return BackupFile(
            format = FORMAT,
            version = BACKUP_JSON_VERSION,
            createdAt = createdAt,
            appVersion = fileEnv.appVersion,
            data = data,
            metadata = meta,
        )
    }

    private fun validate(
        file: BackupFile,
        encrypted: Boolean = false,
        targetEnv: BackupRuntimeEnv = env,
        currentMillis: Long = now,
    ): BackupPayload = BackupValidator.validate(file, encrypted, targetEnv, currentMillis)

    private fun errorOf(block: () -> Unit): MsgKey {
        try {
            block()
        } catch (e: UserMessageException) {
            return e.msg.key
        }
        throw AssertionError("Seharusnya ditolak, tetapi lolos")
    }

    @Test
    fun `round trip v7 menghasilkan checksum SHA-384 96 hex dan status kompatibel`() {
        val file = buildV7()
        val decoded = BackupCodec.decode(BackupCodec.encode(file))

        assertEquals(BackupIntegrity.CHECKSUM_ALGORITHM, decoded.metadata!!.checksumAlgorithm)
        assertEquals(96, decoded.metadata!!.payloadChecksum.length)
        assertTrue(decoded.metadata!!.payloadChecksum.all { it in '0'..'9' || it in 'a'..'f' })

        val payload = validate(decoded, encrypted = false)
        assertEquals(BackupIntegrityStatus.VERIFIED_CHECKSUM, payload.preview.integrity)
        assertEquals(BackupCompatibility.COMPATIBLE, payload.preview.compatibility)
        assertTrue(payload.preview.warnings.isEmpty())
        assertEquals(7, payload.preview.formatVersion)
        assertEquals(14, payload.preview.dbSchemaVersion)
        assertEquals(50, payload.preview.appVersionCode)
    }

    @Test
    fun `berkas v7 terenkripsi berstatus VERIFIED_ENCRYPTED`() {
        val data = baseData().copy(credentials = listOf(CredentialDto("GEMINI", "Utama", "sk-test-12345678", priority = 1)))
        val file = buildV7(data = data, encrypted = true)

        val payload = validate(file, encrypted = true)
        assertEquals(BackupIntegrityStatus.VERIFIED_ENCRYPTED, payload.preview.integrity)
        assertEquals(1, payload.preview.credentialCount)
    }

    @Test
    fun `modifikasi satu angka pada payload v7 ditolak oleh SHA-384`() {
        val original = buildV7()
        val tampered = original.copy(
            data = original.data.copy(
                transactions = original.data.transactions.map { it.copy(amount = it.amount + 1L) },
            ),
        )

        assertEquals(MsgKey.BACKUP_CHECKSUM_MISMATCH, errorOf { validate(tampered) })
    }

    @Test
    fun `algoritma checksum lemah seperti SHA-256 atau MD5 ditolak`() {
        val downgraded = buildV7 { copy(checksumAlgorithm = "SHA-256") }
        val md5 = buildV7 { copy(checksumAlgorithm = "MD5") }

        assertEquals(MsgKey.BACKUP_METADATA_INVALID, errorOf { validate(downgraded) })
        assertEquals(MsgKey.BACKUP_METADATA_INVALID, errorOf { validate(md5) })
    }

    @Test
    fun `counts dan manifest tabel yang tidak cocok ditolak`() {
        val badCounts = buildV7 { copy(counts = counts + ("transactions" to 999)) }
        val badTables = buildV7 { copy(tables = tables.drop(1)) }

        assertEquals(MsgKey.BACKUP_METADATA_MISMATCH, errorOf { validate(badCounts) })
        assertEquals(MsgKey.BACKUP_METADATA_MISMATCH, errorOf { validate(badTables) })
    }

    @Test
    fun `appId berbeda ditolak sebagai aplikasi lain`() {
        val foreign = buildV7(fileEnv = env.copy(appId = "com.example.other"))

        assertEquals(MsgKey.BACKUP_APP_MISMATCH, errorOf { validate(foreign) })
    }

    @Test
    fun `status encrypted tidak sesuai ditolak`() {
        val file = buildV7(encrypted = true)

        assertEquals(MsgKey.BACKUP_METADATA_MISMATCH, errorOf { validate(file, encrypted = false) })
    }

    @Test
    fun `cadangan polos dengan API key ditolak pada v7 dan v6`() {
        val creds = listOf(CredentialDto("GEMINI", "Utama", "sk-test-12345678", priority = 1))
        val v7PlainWithCreds = buildV7(data = baseData().copy(credentials = creds), encrypted = false)
        val v6PlainWithCreds = BackupFile(
            format = FORMAT,
            version = 6,
            createdAt = now,
            appVersion = "3.4.0",
            data = baseData().copy(credentials = creds),
        )

        assertEquals(MsgKey.BACKUP_PLAIN_HAS_CREDENTIALS, errorOf { validate(v7PlainWithCreds, encrypted = false) })
        assertEquals(MsgKey.BACKUP_PLAIN_HAS_CREDENTIALS, errorOf { validate(v6PlainWithCreds, encrypted = false) })
    }

    @Test
    fun `fitur wajib tak dikenal ditolak dan fitur opsional tak dikenal menjadi peringatan`() {
        val unknownRequired = buildV7 { copy(requiredFeatures = requiredFeatures + "quantum_vault") }
        val unknownOptional = buildV7 { copy(optionalFeatures = listOf("calendar_sync_v2")) }

        assertEquals(MsgKey.BACKUP_FEATURE_UNSUPPORTED, errorOf { validate(unknownRequired) })

        val payload = validate(unknownOptional)
        assertEquals(BackupCompatibility.COMPATIBLE_WITH_WARNINGS, payload.preview.compatibility)
        assertTrue(BackupWarningKind.UNKNOWN_OPTIONAL_FEATURES in payload.preview.warnings)
    }

    @Test
    fun `minAppVersionCode atau minDbSchemaVersion lebih tinggi ditolak`() {
        val highMinApp = buildV7 { copy(minAppVersionCode = env.appVersionCode + 1) }
        val highMinSchema = buildV7 { copy(minDbSchemaVersion = env.dbSchemaVersion + 1) }

        assertEquals(MsgKey.BACKUP_VERSION_NEWER, errorOf { validate(highMinApp) })
        assertEquals(MsgKey.BACKUP_VERSION_NEWER, errorOf { validate(highMinSchema) })
    }

    @Test
    fun `versi aplikasi dan skema lebih baru tanpa requiredFeatures asing tetap bisa dipulihkan dengan peringatan`() {
        val newerFile = buildV7(
            fileEnv = env.copy(appVersion = "3.5.0", appVersionCode = 55, dbSchemaVersion = 15, buildType = "debug"),
            createdAt = now + 48L * 60L * 60L * 1_000L,
        )

        val payload = validate(newerFile, currentMillis = now)
        assertEquals(BackupCompatibility.COMPATIBLE_WITH_WARNINGS, payload.preview.compatibility)
        assertTrue(BackupWarningKind.NEWER_APP_VERSION in payload.preview.warnings)
        assertTrue(BackupWarningKind.NEWER_DB_SCHEMA in payload.preview.warnings)
        assertTrue(BackupWarningKind.DIFFERENT_BUILD_TYPE in payload.preview.warnings)
        assertTrue(BackupWarningKind.FUTURE_TIMESTAMP in payload.preview.warnings)
    }

    @Test
    fun `skema lebih lama menghasilkan peringatan OLDER_DB_SCHEMA`() {
        val olderSchema = buildV7(fileEnv = env.copy(dbSchemaVersion = 12))

        val payload = validate(olderSchema)
        assertTrue(BackupWarningKind.OLDER_DB_SCHEMA in payload.preview.warnings)
    }

    @Test
    fun `v7 tanpa metadata atau kehilangan tabel wajib ditolak`() {
        val noMeta = buildV7().copy(metadata = null)
        val missingGoals = buildV7(data = baseData().copy(goals = null))
        val missingLimits = buildV7(data = baseData().copy(spendLimits = null))
        val missingSplits = buildV7(data = baseData().copy(transactionCategories = null))

        assertEquals(MsgKey.BACKUP_METADATA_INVALID, errorOf { validate(noMeta) })
        assertEquals(MsgKey.BACKUP_FILE_INVALID, errorOf { validate(missingGoals) })
        assertEquals(MsgKey.BACKUP_FILE_INVALID, errorOf { validate(missingLimits) })
        assertEquals(MsgKey.BACKUP_FILE_INVALID, errorOf { validate(missingSplits) })
    }

    @Test
    fun `berkas lama v6 tanpa metadata tetap diterima dengan peringatan LEGACY_FORMAT`() {
        val legacy = BackupFile(
            format = FORMAT,
            version = 6,
            createdAt = now,
            appVersion = "3.4.0",
            data = baseData(),
        )

        val payload = validate(legacy, encrypted = false)
        assertEquals(BackupIntegrityStatus.UNVERIFIED_LEGACY, payload.preview.integrity)
        assertEquals(BackupCompatibility.COMPATIBLE_WITH_WARNINGS, payload.preview.compatibility)
        assertTrue(BackupWarningKind.LEGACY_FORMAT in payload.preview.warnings)
    }

    @Test
    fun `validasi goals menolak foto rusak, MIME non-gambar, prioritas asing, dan target ganda`() {
        val badBase64 = GoalDto(1L, "Laptop", "", 10_000_000L, "PRIMARY", createdAt = 1L, photoMimeType = "image/jpeg", photoBase64 = "%%%")
        val badMime = GoalDto(1L, "Laptop", "", 10_000_000L, "PRIMARY", createdAt = 1L, photoMimeType = "application/pdf", photoBase64 = Base64.getEncoder().encodeToString(byteArrayOf(1)))
        val badPriority = GoalDto(1L, "Laptop", "", 10_000_000L, "URGENT", createdAt = 1L)
        val dualTarget = GoalDto(1L, "Laptop", "", 10_000_000L, "PRIMARY", targetMonth = 202612, targetEpochDay = 20800L, createdAt = 1L)

        listOf(badBase64, badMime, badPriority, dualTarget).forEach { goal ->
            assertEquals(MsgKey.BACKUP_GOAL_INVALID, errorOf { validate(buildV7(data = baseData().copy(goals = listOf(goal)))) })
        }
    }

    @Test
    fun `validasi spendLimits menolak duplikat kategori, kategori pemasukan, anchorDay tidak valid, dan custom weekly tanpa tanggal`() {
        val dup = listOf(
            SpendLimitDto(1L, 1L, 500_000L, "MONTHLY", 1L),
            SpendLimitDto(2L, 1L, 600_000L, "WEEKLY", 1L),
        )
        val incomeCat = listOf(SpendLimitDto(1L, 2L, 500_000L, "MONTHLY", 1L))
        val badDay = listOf(SpendLimitDto(1L, 1L, 500_000L, "CUSTOM_DATE", 1L, anchorDay = 32))
        val customWeeklyNoDate = listOf(SpendLimitDto(1L, 1L, 500_000L, "CUSTOM_WEEKLY", 1L))

        listOf(dup, incomeCat, badDay, customWeeklyNoDate).forEach { limits ->
            assertEquals(MsgKey.BACKUP_SPEND_LIMIT_INVALID, errorOf { validate(buildV7(data = baseData().copy(spendLimits = limits))) })
        }
    }

    @Test
    fun `validasi mata uang FX dan referensi monthReductions yang yatim ditolak`() {
        val badWalletCurrency = baseData().copy(wallets = baseData().wallets.map { it.copy(currency = "XYZ") })
        val badFxTx = baseData().copy(
            transactions = baseData().transactions.map { it.copy(currency = "USD", originalAmount = 100L, idrPerUnit = "0") },
        )
        val danglingReduction = baseData().copy(
            monthReductions = listOf(MonthReductionDto("DEBT", 999L, 202611, 50_000L)),
        )

        assertEquals(MsgKey.BACKUP_FILE_INVALID, errorOf { validate(buildV7(data = badWalletCurrency)) })
        assertEquals(MsgKey.BACKUP_TX_DATA_INVALID, errorOf { validate(buildV7(data = badFxTx)) })
        assertEquals(MsgKey.BACKUP_FILE_INVALID, errorOf { validate(buildV7(data = danglingReduction)) })
    }
}
