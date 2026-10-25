package com.andreas.smartmoney.data.backup

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.data.ai.UrlRules
import com.andreas.smartmoney.domain.model.AiProviderId
import com.andreas.smartmoney.domain.model.BackupPreview
import com.andreas.smartmoney.domain.model.DebtUrgency
import com.andreas.smartmoney.domain.model.ForecastItemKind
import com.andreas.smartmoney.domain.model.InstallmentCategory
import com.andreas.smartmoney.domain.model.RecurringDraft
import com.andreas.smartmoney.domain.model.TxType
import com.andreas.smartmoney.domain.usecase.DebtRules
import com.andreas.smartmoney.domain.usecase.ExpensePlanRules
import com.andreas.smartmoney.domain.usecase.IncomePlanRules
import com.andreas.smartmoney.domain.usecase.RecurringRules
import com.andreas.smartmoney.domain.usecase.TransactionRules
import java.time.LocalDate
import java.time.YearMonth
import java.util.Base64

/** Validasi berkas sebagai input tak tepercaya (dokumen 04 §7). */
object BackupValidator {
    fun validate(file: BackupFile, encrypted: Boolean): BackupPayload {
        if (file.format != FORMAT) throw UserMessageException(userMsg(MsgKey.BACKUP_NOT_BACKUP_FILE))
        if (file.version < MIN_SUPPORTED_JSON_VERSION) throw UserMessageException(userMsg(MsgKey.BACKUP_FILE_INVALID))
        if (file.version > BACKUP_JSON_VERSION) {
            throw UserMessageException(userMsg(MsgKey.BACKUP_VERSION_NEWER))
        }
        val data = if (file.version < JSON_VERSION_WITH_DEBT_PAYMENTS) withLegacyPayments(file.data) else file.data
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

        validateMonthReductions(data.monthReductions)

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
        validateDebtTables(debtPlans, debts, data.transactions, debtPaymentBatches, debtPayments)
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
     * Berkas v5 dan sebelumnya mencatat pelunasan sebagai satu tautan [DebtDto.paymentTransactionId]. Tautan itu diubah
     * menjadi satu aksi bayar dengan satu bagian senilai hutangnya, lalu tautannya dikosongkan. Lunas tanpa transaksi
     * tidak diubah. Tautan yang tidak punya paidAt ditolak di sini, seperti pada versi sebelumnya.
     */
    private fun withLegacyPayments(data: BackupData): BackupData {
        val debts = data.debts ?: return data
        if (debts.none { it.paymentTransactionId != null }) return data
        val batches = mutableListOf<DebtPaymentBatchDto>()
        val payments = mutableListOf<DebtPaymentDto>()
        val converted = debts.map { d ->
            val txId = d.paymentTransactionId ?: return@map d
            val paidAt = d.paidAt ?: throw UserMessageException(userMsg(MsgKey.BACKUP_DEBT_PAYMENT_INVALID))
            batches += DebtPaymentBatchDto(id = d.id, label = d.title, createdAt = paidAt)
            payments += DebtPaymentDto(
                id = d.id,
                batchId = d.id,
                debtId = d.id,
                transactionId = txId,
                amount = d.amount,
                paidAt = paidAt,
            )
            d.copy(paymentTransactionId = null)
        }
        return data.copy(debts = converted, debtPaymentBatches = batches, debtPayments = payments)
    }

    /**
     * Hutang, rencananya, dan bagian pembayarannya (dokumen 09 §1, §4). Tautan harus utuh: planId, batchId, dan debtId
     * harus mengacu ke baris yang ada di berkas. Setiap bagian harus berupa pengeluaran senilai bagiannya, dan setiap
     * transaksi hanya boleh dipakai sekali. Jumlah bagian untuk satu hutang tidak boleh melebihi hutangnya. Hutang lunas
     * harus tertutup penuh oleh bagiannya, atau dicatat lunas tanpa bagian; hutang yang baru sebagian tidak boleh bertanda lunas.
     */
    private fun validateDebtTables(
        plans: List<DebtPlanDto>,
        debts: List<DebtDto>,
        transactions: List<TransactionDto>,
        batches: List<DebtPaymentBatchDto>,
        payments: List<DebtPaymentDto>,
    ) {
        requireUnique(plans.map { it.id })
        requireUnique(debts.map { it.id })
        requireUnique(batches.map { it.id })
        requireUnique(payments.map { it.id })
        plans.forEach { validateDebtPlan(it) }
        batches.forEach { b ->
            if (!textOk(b.label, DebtRules.MAX_TITLE)) throw UserMessageException(userMsg(MsgKey.BACKUP_DEBT_INVALID))
        }

        val planById = plans.associateBy { it.id }
        val debtById = debts.associateBy { it.id }
        val batchIds = batches.map { it.id }.toSet()
        val txById = transactions.associateBy { it.id }
        if (payments.map { it.transactionId }.toSet().size != payments.size) {
            throw UserMessageException(userMsg(MsgKey.BACKUP_DEBT_PAYMENT_INVALID))
        }
        val paidByDebt = HashMap<Long, Long>()
        payments.forEach { p ->
            if (p.batchId !in batchIds || p.debtId !in debtById) throw UserMessageException(userMsg(MsgKey.BACKUP_DEBT_LINK_MISSING))
            val tx = txById[p.transactionId] ?: throw UserMessageException(userMsg(MsgKey.BACKUP_DEBT_LINK_MISSING))
            if (p.amount <= 0L || tx.type != "EXPENSE" || tx.amount != p.amount) {
                throw UserMessageException(userMsg(MsgKey.BACKUP_DEBT_PAYMENT_INVALID))
            }
            paidByDebt.merge(p.debtId, p.amount) { sum, part -> sum + part }
        }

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
            // Tautan lama sudah diubah menjadi bagian pembayaran, jadi di sini harus kosong.
            if (d.paymentTransactionId != null) throw UserMessageException(userMsg(MsgKey.BACKUP_DEBT_PAYMENT_INVALID))
            val paid = paidByDebt[d.id] ?: 0L
            val consistent = when {
                paid > d.amount -> false
                paid == d.amount -> d.paidAt != null
                paid > 0L -> d.paidAt == null
                else -> true
            }
            if (!consistent) throw UserMessageException(userMsg(MsgKey.BACKUP_DEBT_PAYMENT_INVALID))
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
            dateOrNull(d.dueEpochDay) != null &&
            d.offMonths.all { monthOrNull(it) != null } &&
            d.offMonths.toSet().size == d.offMonths.size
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

    /** Pengurangan proyeksi: jenis dikenal, bulan valid, nominal positif, dan tidak ganda untuk item dan bulan yang sama. */
    private fun validateMonthReductions(rows: List<MonthReductionDto>) {
        if (rows.size > MAX_ROWS) throw UserMessageException(userMsg(MsgKey.BACKUP_FILE_INVALID))
        val valid = rows.all { r ->
            ForecastItemKind.entries.any { it.name == r.kind } && monthOrNull(r.month) != null && r.amount > 0L
        }
        val unique = rows.mapTo(HashSet()) { Triple(it.kind, it.itemId, it.month) }.size == rows.size
        if (!valid || !unique) throw UserMessageException(userMsg(MsgKey.BACKUP_FILE_INVALID))
    }

    private fun dateOrNull(epochDay: Long): LocalDate? = runCatching { LocalDate.ofEpochDay(epochDay) }.getOrNull()
}
