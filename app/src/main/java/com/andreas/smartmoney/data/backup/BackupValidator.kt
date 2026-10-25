package com.andreas.smartmoney.data.backup

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.data.ai.UrlRules
import com.andreas.smartmoney.domain.model.AiProviderId
import com.andreas.smartmoney.domain.model.BackupPreview
import com.andreas.smartmoney.domain.model.RecurringDraft
import com.andreas.smartmoney.domain.model.TxType
import com.andreas.smartmoney.domain.usecase.RecurringRules
import com.andreas.smartmoney.domain.usecase.TransactionRules
import java.util.Base64

/** Validasi berkas sebagai input tak tepercaya (dokumen 04 §7). */
object BackupValidator {
    fun validate(file: BackupFile, encrypted: Boolean): BackupPayload {
        if (file.format != FORMAT) throw UserMessageException(userMsg(MsgKey.BACKUP_NOT_BACKUP_FILE))
        if (file.version < MIN_SUPPORTED_JSON_VERSION) throw UserMessageException(userMsg(MsgKey.BACKUP_FILE_INVALID))
        if (file.version > BACKUP_JSON_VERSION) {
            throw UserMessageException(userMsg(MsgKey.BACKUP_VERSION_NEWER))
        }
        val data = if (file.version < JSON_VERSION_WITH_DEBT_PAYMENTS) BackupDebtChecks.withLegacyPayments(file.data) else file.data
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
        // Berkas v6 yang tidak memuat aksi bayar dan bagiannya dianggap tidak lengkap.
        if (file.version >= JSON_VERSION_WITH_DEBT_PAYMENTS &&
            (data.debtPaymentBatches == null || data.debtPayments == null)
        ) {
            throw UserMessageException(userMsg(MsgKey.BACKUP_FILE_INVALID))
        }
        val incomePlans = data.incomePlans.orEmpty()
        val expensePlans = data.expensePlans.orEmpty()
        val debtPlans = data.debtPlans.orEmpty()
        val debts = data.debts.orEmpty()
        val debtPaymentBatches = data.debtPaymentBatches.orEmpty()
        val debtPayments = data.debtPayments.orEmpty()
        val recurringRules = data.recurringRules.orEmpty()
        val recurringPostings = data.recurringPostings.orEmpty()
        if (data.wallets.size > MAX_ROWS || data.categories.size > MAX_ROWS || data.transactions.size > MAX_ROWS ||
            incomePlans.size > MAX_ROWS || expensePlans.size > MAX_ROWS ||
            debtPlans.size > MAX_ROWS || debts.size > MAX_ROWS || data.attachments.orEmpty().size > MAX_ROWS ||
            debtPaymentBatches.size > MAX_ROWS || debtPayments.size > MAX_ROWS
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
        BackupPlanChecks.validateIncomePlans(incomePlans)
        BackupPlanChecks.validateExpensePlans(expensePlans)
        BackupDebtChecks.validateDebtTables(debtPlans, debts, data.transactions, debtPaymentBatches, debtPayments)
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

    /**
     * Transaksi berulang (dokumen 09 §4). Aturan diperiksa dengan [RecurringRules.validate] yang sama dengan saat
     * disimpan, kategori harus sejenis dengan jenisnya, dan kejadian yang tercatat harus mengacu ke aturan dan
     * transaksi yang ada di berkas.
     */
    private fun validateRecurring(
        rules: List<RecurringRuleDto>,
        postings: List<RecurringPostingDto>,
        walletIds: Set<Long>,
        categories: Map<Long, CategoryDto>,
        transactionIds: Set<Long>,
    ) {
        BackupChecks.requireUnique(rules.map { it.id })
        BackupChecks.requireUnique(postings.map { it.id })
        rules.forEach { r ->
            val type = runCatching { TxType.valueOf(r.type) }.getOrNull()
            val start = BackupChecks.monthOrNull(r.startMonth)
            val end = BackupChecks.monthOrNull(r.endMonth)
            val draft = if (type != null && start != null && end != null) {
                RecurringDraft(type, r.title, Money(r.amount), r.walletId, r.categoryId, start, end)
            } else {
                null
            }
            val expectedKind = if (type == TxType.INCOME) "INCOME" else "EXPENSE"
            // Kolom hari tidak dipakai lagi, tetapi nilainya tetap diperiksa supaya berkas yang rusak tetap ditolak.
            val dayOk = r.dayOfMonth in RecurringRules.MIN_DAY..RecurringRules.MAX_DAY
            val ok = draft != null && dayOk && RecurringRules.validate(draft) == null &&
                r.walletId in walletIds &&
                r.categoryId?.let { categories[it] }?.kind == expectedKind
            if (!ok) throw UserMessageException(userMsg(MsgKey.BACKUP_RECURRING_INVALID))
        }
        val ruleIds = rules.map { it.id }.toSet()
        postings.forEach { p ->
            val ok = p.ruleId in ruleIds && BackupChecks.monthOrNull(p.period) != null &&
                (p.transactionId == null || p.transactionId in transactionIds)
            if (!ok) throw UserMessageException(userMsg(MsgKey.BACKUP_RECURRING_INVALID))
        }
        if (postings.map { it.ruleId to it.period }.toSet().size != postings.size) {
            throw UserMessageException(userMsg(MsgKey.BACKUP_RECURRING_INVALID))
        }
    }

    private inline fun <reified E : Enum<E>> enumOk(name: String): Boolean =
        runCatching { enumValueOf<E>(name) }.isSuccess

}
