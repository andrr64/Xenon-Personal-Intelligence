package com.andreas.xenon.data.backup

import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.failMsg
import com.andreas.xenon.core.result.orFailMsg
import com.andreas.xenon.core.result.requireMsg
import com.andreas.xenon.core.time.isInRange
import com.andreas.xenon.core.time.toYearMonthOrNull
import com.andreas.xenon.core.validation.allUnique
import com.andreas.xenon.core.validation.enumValueOrNull
import com.andreas.xenon.core.validation.isValidText
import com.andreas.xenon.data.ai.UrlRules
import com.andreas.xenon.domain.model.AiProviderId
import com.andreas.xenon.domain.model.BackupPreview
import com.andreas.xenon.domain.model.DebtUrgency
import com.andreas.xenon.domain.model.InstallmentCategory
import com.andreas.xenon.domain.model.RecurringDraft
import com.andreas.xenon.domain.model.TxType
import com.andreas.xenon.domain.model.WalletType
import com.andreas.xenon.domain.usecase.debt.DebtRules
import com.andreas.xenon.domain.usecase.future.ExpensePlanRules
import com.andreas.xenon.domain.usecase.future.IncomePlanRules
import com.andreas.xenon.domain.usecase.RecurringRules
import com.andreas.xenon.domain.usecase.transaction.TransactionRules
import java.time.LocalDate
import java.util.Base64

/** Validasi berkas sebagai input tak tepercaya (dokumen 04 §7). */
object BackupValidator {
    fun validate(
        file: BackupFile,
        encrypted: Boolean,
        env: BackupRuntimeEnv = BackupRuntimeEnv.current(),
        nowMillis: Long = System.currentTimeMillis(),
    ): BackupPayload {
        requireMsg(file.format == FORMAT, MsgKey.BACKUP_NOT_BACKUP_FILE)
        requireMsg(file.version >= MIN_SUPPORTED_JSON_VERSION, MsgKey.BACKUP_FILE_INVALID)
        requireMsg(file.version <= BACKUP_JSON_VERSION, MsgKey.BACKUP_VERSION_NEWER)
        // Verifikasi metadata, kompatibilitas, dan checksum SHA-384 sebelum transformasi data lama.
        val compatibility = BackupCompatibilityEvaluator.evaluate(file, encrypted, env, nowMillis)
        // Berkas v7 menstandarisasi seluruh tabel wajib agar tidak ada tabel yang hilang diam-diam.
        if (file.version >= JSON_VERSION_WITH_STANDARD_METADATA) {
            val raw = file.data
            requireMsg(
                raw.incomePlans != null && raw.expensePlans != null &&
                    raw.debtPlans != null && raw.debts != null &&
                    raw.debtPaymentBatches != null && raw.debtPayments != null &&
                    raw.recurringRules != null && raw.recurringPostings != null &&
                    raw.attachments != null && raw.goals != null &&
                    raw.spendLimits != null && raw.transactionCategories != null,
                MsgKey.BACKUP_FILE_INVALID,
            )
        }
        val data = if (file.version < JSON_VERSION_WITH_DEBT_PAYMENTS) withLegacyPayments(file.data) else file.data
        // Berkas v1 memang belum punya ketiga tabel ini. Berkas v2 yang tidak memuatnya dianggap tidak lengkap.
        requireMsg(
            file.version < JSON_VERSION_WITH_DEBT ||
                (data.incomePlans != null && data.debtPlans != null && data.debts != null),
            MsgKey.BACKUP_FILE_INVALID,
        )
        // Berkas v3 yang tidak memuat transaksi berulang dianggap tidak lengkap, seperti tabel hutang di v2.
        requireMsg(
            file.version < JSON_VERSION_WITH_RECURRING || (data.recurringRules != null && data.recurringPostings != null),
            MsgKey.BACKUP_FILE_INVALID,
        )
        // Berkas v4 yang tidak memuat rencana pengeluaran dianggap tidak lengkap, seperti tabel di versi sebelumnya.
        requireMsg(file.version < JSON_VERSION_WITH_EXPENSE_PLANS || data.expensePlans != null, MsgKey.BACKUP_FILE_INVALID)
        // Berkas v5 yang tidak memuat lampiran dianggap tidak lengkap, seperti tabel di versi sebelumnya.
        requireMsg(file.version < JSON_VERSION_WITH_ATTACHMENTS || data.attachments != null, MsgKey.BACKUP_FILE_INVALID)
        // Berkas v6 yang tidak memuat aksi bayar dan bagiannya dianggap tidak lengkap.
        requireMsg(
            file.version < JSON_VERSION_WITH_DEBT_PAYMENTS ||
                (data.debtPaymentBatches != null && data.debtPayments != null),
            MsgKey.BACKUP_FILE_INVALID,
        )
        val incomePlans = data.incomePlans.orEmpty()
        val expensePlans = data.expensePlans.orEmpty()
        val debtPlans = data.debtPlans.orEmpty()
        val debts = data.debts.orEmpty()
        val debtPaymentBatches = data.debtPaymentBatches.orEmpty()
        val debtPayments = data.debtPayments.orEmpty()
        val recurringRules = data.recurringRules.orEmpty()
        val recurringPostings = data.recurringPostings.orEmpty()
        requireMsg(
            listOf(
                data.wallets.size, data.categories.size, data.transactions.size,
                data.transactionCategories.orEmpty().size,
                incomePlans.size, expensePlans.size, debtPlans.size, debts.size,
                data.attachments.orEmpty().size, debtPaymentBatches.size, debtPayments.size,
                recurringRules.size, recurringPostings.size,
                data.goals.orEmpty().size, data.spendLimits.orEmpty().size,
                data.monthReductions.size, data.credentials.orEmpty().size,
            ).all { it <= MAX_ROWS },
            MsgKey.BACKUP_FILE_TOO_LARGE,
        )

        val walletIds = data.wallets.map { it.id }
        val categoryIds = data.categories.map { it.id }
        val transactionIds = data.transactions.map { it.id }
        requireUnique(walletIds)
        requireUnique(categoryIds)
        requireUnique(transactionIds)
        val walletIdSet = walletIds.toSet()
        val transactionIdSet = transactionIds.toSet()
        data.wallets.forEach {
            requireMsg(isValidText(it.name, MAX_WALLET_NAME), MsgKey.BACKUP_WALLET_NAME_INVALID, MAX_WALLET_NAME)
            requireMsg(enumValueOrNull<WalletType>(it.type) != null, MsgKey.BACKUP_WALLET_TYPE_INVALID)
        }
        val categoryById = data.categories.associateBy { it.id }
        val seenNames = HashSet<String>()
        data.categories.forEach {
            requireMsg(it.kind == "INCOME" || it.kind == "EXPENSE", MsgKey.BACKUP_CATEGORY_KIND_INVALID)
            requireMsg(isValidText(it.name, MAX_CATEGORY_NAME), MsgKey.BACKUP_CATEGORY_NAME_INVALID, MAX_CATEGORY_NAME)
            requireMsg(seenNames.add(it.kind + "|" + it.name.lowercase()), MsgKey.BACKUP_CATEGORY_NAME_DUPLICATE)
        }

        validateCurrenciesAndFx(data.wallets, data.transactions)
        validateMonthReductions(
            rows = data.monthReductions,
            debtIds = debts.map { it.id }.toSet(),
            incomePlanIds = incomePlans.map { it.id }.toSet(),
            expensePlanIds = expensePlans.map { it.id }.toSet(),
        )
        validateGoals(data.goals.orEmpty())
        validateSpendLimits(data.spendLimits.orEmpty(), categoryById)

        var netWorth = Money.ZERO
        data.wallets.forEach { netWorth += Money(it.initialBalance) }
        data.transactions.forEach { tx ->
            requireMsg(tx.amount in 1L..Money.MAX_PER_TRANSACTION, MsgKey.BACKUP_TX_AMOUNT_INVALID)
            requireMsg(tx.note.length <= MAX_NOTE, MsgKey.BACKUP_NOTE_TOO_LONG, MAX_NOTE)
            requireMsg(tx.walletId in walletIdSet, MsgKey.BACKUP_TX_WALLET_MISSING)
            when (tx.type) {
                "TRANSFER" -> {
                    val to = tx.toWalletId.orFailMsg(MsgKey.BACKUP_TRANSFER_INCOMPLETE)
                    requireMsg(to != tx.walletId && to in walletIdSet, MsgKey.BACKUP_TRANSFER_TARGET_INVALID)
                    requireMsg(tx.categoryId == null, MsgKey.BACKUP_TRANSFER_HAS_CATEGORY)
                }
                "INCOME", "EXPENSE" -> {
                    requireMsg(tx.toWalletId == null, MsgKey.BACKUP_TX_DATA_INVALID)
                    val categoryId = tx.categoryId.orFailMsg(MsgKey.BACKUP_CATEGORY_REQUIRED)
                    val category = categoryById[categoryId].orFailMsg(MsgKey.BACKUP_CATEGORY_MISSING)
                    requireMsg(category.kind == tx.type, MsgKey.BACKUP_CATEGORY_KIND_MISMATCH)
                }
                else -> failMsg(MsgKey.BACKUP_TX_TYPE_INVALID)
            }
            // Total kekayaan: transfer netral, hanya pemasukan dan pengeluaran yang mengubah total (dokumen 02 §4).
            netWorth = when (tx.type) {
                "INCOME" -> netWorth + Money(tx.amount)
                "EXPENSE" -> netWorth - Money(tx.amount)
                else -> netWorth
            }
        }
        val txById = data.transactions.associateBy { it.id }
        validateTransactionCategories(data.transactionCategories, txById, categoryById)
        // Pelunasan hutang sudah termasuk di transaksi di atas, jadi total kekayaan tidak berubah oleh tabel hutang.
        validatePlans(
            plans = incomePlans,
            maxLabel = IncomePlanRules.MAX_LABEL,
            errorKey = MsgKey.BACKUP_INCOME_INVALID,
            idOf = { it.id }, labelOf = { it.label }, amountOf = { it.amount },
            startOf = { it.startMonth }, endOf = { it.endMonth }, inactiveOf = { it.inactiveMonths },
        )
        validatePlans(
            plans = expensePlans,
            maxLabel = ExpensePlanRules.MAX_LABEL,
            errorKey = MsgKey.BACKUP_EXPENSE_INVALID,
            idOf = { it.id }, labelOf = { it.label }, amountOf = { it.amount },
            startOf = { it.startMonth }, endOf = { it.endMonth }, inactiveOf = { it.inactiveMonths },
        )
        validateDebtTables(debtPlans, debts, txById, debtPaymentBatches, debtPayments)
        validateRecurring(
            recurringRules,
            recurringPostings,
            walletIds = walletIdSet,
            categories = categoryById,
            transactionIds = transactionIdSet,
        )
        validateAttachments(data.attachments.orEmpty(), transactionIdSet)
        data.credentials.orEmpty().forEach { dto ->
            requireMsg(enumValueOrNull<AiProviderId>(dto.provider) != null, MsgKey.BACKUP_PROVIDER_INVALID)
            requireMsg(dto.apiKey.length >= 8, MsgKey.BACKUP_API_KEY_INVALID)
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
            formatVersion = file.version,
            appVersion = file.appVersion,
            appVersionCode = file.metadata?.appVersionCode,
            dbSchemaVersion = file.metadata?.dbSchemaVersion,
            backupId = file.metadata?.backupId,
            integrity = compatibility.integrity,
            compatibility = compatibility.compatibility,
            warnings = compatibility.warnings,
            goalCount = data.goals.orEmpty().size,
            spendLimitCount = data.spendLimits.orEmpty().size,
            debtCount = debts.size,
            attachmentCount = data.attachments.orEmpty().size,
        )
        return BackupPayload(data, preview, file.metadata)
    }

    /** Rincian alokasi per kategori untuk transaksi multi-kategori. Null di berkas lama; bila ada, harus sah dan cocok jumlahnya. */
    private fun validateTransactionCategories(
        splits: List<TransactionCategoryDto>?,
        txById: Map<Long, TransactionDto>,
        categories: Map<Long, CategoryDto>,
    ) {
        if (splits == null) return
        requireUnique(splits.map { it.id })
        splits.forEach { split ->
            val tx = txById[split.transactionId].orFailMsg(MsgKey.BACKUP_TX_DATA_INVALID)
            requireMsg(tx.type != "TRANSFER", MsgKey.BACKUP_TRANSFER_HAS_CATEGORY)
            requireMsg(split.amount in 1L..Money.MAX_PER_TRANSACTION, MsgKey.BACKUP_TX_AMOUNT_INVALID)
            val category = categories[split.categoryId].orFailMsg(MsgKey.BACKUP_CATEGORY_MISSING)
            requireMsg(category.kind == tx.type, MsgKey.BACKUP_CATEGORY_KIND_MISMATCH)
        }
        splits.groupBy { it.transactionId }.forEach { (txId, group) ->
            val tx = txById.getValue(txId)
            var sum = 0L
            for (item in group) {
                requireMsg(item.amount <= tx.amount - sum, MsgKey.BACKUP_TX_DATA_INVALID)
                sum += item.amount
            }
            requireMsg(sum == tx.amount, MsgKey.BACKUP_TX_DATA_INVALID)
        }
    }

    /**
     * Lampiran harus mengacu ke transaksi yang ada di berkas, dan namanya, tipenya, serta ukurannya harus sesuai batas.
     * Isi base64 harus bisa didekode dan panjangnya harus sama dengan [AttachmentDto.sizeBytes].
     */
    private fun validateAttachments(attachments: List<AttachmentDto>, transactionIds: Set<Long>) {
        requireUnique(attachments.map { it.id })
        attachments.forEach { dto ->
            val valid = dto.transactionId in transactionIds &&
                isValidText(dto.fileName, TransactionRules.MAX_ATTACHMENT_NAME) &&
                isValidText(dto.mimeType, MAX_MIME) &&
                dto.sizeBytes in 1L..TransactionRules.MAX_ATTACHMENT_BYTES
            requireMsg(valid, MsgKey.BACKUP_ATTACHMENT_INVALID)
            val decoded = runCatching { Base64.getDecoder().decode(dto.dataBase64) }.getOrNull()
                .orFailMsg(MsgKey.BACKUP_ATTACHMENT_INVALID)
            requireMsg(decoded.size.toLong() == dto.sizeBytes, MsgKey.BACKUP_ATTACHMENT_INVALID)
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
            val type = enumValueOrNull<TxType>(r.type)
            val start = r.startMonth.toYearMonthOrNull()
            val end = r.endMonth.toYearMonthOrNull()
            val draft = if (type != null && start != null && end != null) {
                RecurringDraft(type, r.title, Money(r.amount), r.walletId, r.categoryId, start, end)
            } else {
                null
            }
            val expectedKind = if (type == TxType.INCOME) "INCOME" else "EXPENSE"
            // Kolom hari tidak dipakai lagi, tetapi nilainya tetap diperiksa supaya berkas yang rusak tetap ditolak.
            val ok = draft != null && r.dayOfMonth in RecurringRules.MIN_DAY..RecurringRules.MAX_DAY &&
                RecurringRules.validate(draft) == null && r.walletId in walletIds &&
                r.categoryId?.let { categories[it] }?.kind == expectedKind
            requireMsg(ok, MsgKey.BACKUP_RECURRING_INVALID)
        }
        val ruleIds = rules.map { it.id }.toSet()
        postings.forEach { p ->
            val ok = p.ruleId in ruleIds && p.period.toYearMonthOrNull() != null &&
                (p.transactionId == null || p.transactionId in transactionIds)
            requireMsg(ok, MsgKey.BACKUP_RECURRING_INVALID)
        }
        requireMsg(postings.map { it.ruleId to it.period }.allUnique(), MsgKey.BACKUP_RECURRING_INVALID)
    }

    /** Validasi rencana pemasukan dan pengeluaran (dokumen 09 §2.3, §2.3b). */
    private fun <T> validatePlans(
        plans: List<T>,
        maxLabel: Int,
        errorKey: MsgKey,
        idOf: (T) -> Long,
        labelOf: (T) -> String,
        amountOf: (T) -> Long,
        startOf: (T) -> Int,
        endOf: (T) -> Int,
        inactiveOf: (T) -> List<Int>,
    ) {
        requireUnique(plans.map(idOf))
        plans.forEach { p ->
            requireMsg(planOk(labelOf(p), maxLabel, amountOf(p), startOf(p), endOf(p), inactiveOf(p)), errorKey)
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
        val start = startKey.toYearMonthOrNull() ?: return false
        val end = endKey.toYearMonthOrNull() ?: return false
        if (!isValidText(label, maxLabel) || amount !in 1L..Money.MAX_PER_TRANSACTION || start.isAfter(end)) return false
        val inactive = inactiveKeys.map { it.toYearMonthOrNull() ?: return false }
        return inactive.allUnique() && inactive.all { it.isInRange(start, end) }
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
            val paidAt = d.paidAt.orFailMsg(MsgKey.BACKUP_DEBT_PAYMENT_INVALID)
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
        txById: Map<Long, TransactionDto>,
        batches: List<DebtPaymentBatchDto>,
        payments: List<DebtPaymentDto>,
    ) {
        requireUnique(plans.map { it.id })
        requireUnique(debts.map { it.id })
        requireUnique(batches.map { it.id })
        requireUnique(payments.map { it.id })
        plans.forEach { validateDebtPlan(it) }
        batches.forEach { requireMsg(isValidText(it.label, DebtRules.MAX_TITLE), MsgKey.BACKUP_DEBT_INVALID) }

        val planById = plans.associateBy { it.id }
        val debtById = debts.associateBy { it.id }
        val batchIds = batches.map { it.id }.toSet()
        requireMsg(payments.map { it.transactionId }.allUnique(), MsgKey.BACKUP_DEBT_PAYMENT_INVALID)
        val paidByDebt = HashMap<Long, Long>()
        payments.forEach { p ->
            requireMsg(p.batchId in batchIds && p.debtId in debtById, MsgKey.BACKUP_DEBT_LINK_MISSING)
            val tx = txById[p.transactionId].orFailMsg(MsgKey.BACKUP_DEBT_LINK_MISSING)
            requireMsg(p.amount > 0L && tx.type == "EXPENSE" && tx.amount == p.amount, MsgKey.BACKUP_DEBT_PAYMENT_INVALID)
            paidByDebt.merge(p.debtId, p.amount) { sum, part -> sum + part }
        }

        debts.forEach { d ->
            validateDebt(d)
            val planId = d.planId
            if (planId == null) {
                requireMsg(d.installmentNo == null, MsgKey.BACKUP_DEBT_INVALID)
            } else {
                val plan = planById[planId].orFailMsg(MsgKey.BACKUP_DEBT_LINK_MISSING)
                val no = d.installmentNo.orFailMsg(MsgKey.BACKUP_DEBT_INVALID)
                requireMsg(no in 1..plan.tenor, MsgKey.BACKUP_DEBT_INVALID)
            }
            // Tautan lama sudah diubah menjadi bagian pembayaran, jadi di sini harus kosong.
            requireMsg(d.paymentTransactionId == null, MsgKey.BACKUP_DEBT_PAYMENT_INVALID)
            val paid = paidByDebt[d.id] ?: 0L
            val consistent = when {
                paid > d.amount -> false
                paid == d.amount -> d.paidAt != null
                paid > 0L -> d.paidAt == null
                else -> true
            }
            requireMsg(consistent, MsgKey.BACKUP_DEBT_PAYMENT_INVALID)
        }

        // Setiap rencana harus punya cicilan 1..tenor tepat sekali, dan jumlahnya sama dengan pokok + bunga.
        val installmentsByPlan = debts.filter { it.planId != null }.groupBy { it.planId!! }
        plans.forEach { plan ->
            val installments = installmentsByPlan[plan.id].orEmpty()
            val numbers = installments.mapNotNull { it.installmentNo }.toSet()
            val total = DebtRules.totalInterest(Money(plan.principal), plan.interestBps, plan.tenor).minor + plan.principal
            val complete = installments.size == plan.tenor && numbers == (1..plan.tenor).toSet()
            requireMsg(complete && installments.sumOf { it.amount } == total, MsgKey.BACKUP_DEBT_INVALID)
        }
    }

    private fun validateDebtPlan(p: DebtPlanDto) {
        val ok = isValidText(p.title, DebtRules.MAX_TITLE) &&
            isValidText(p.description, DebtRules.MAX_DESCRIPTION, allowEmpty = true) &&
            isValidText(p.creditor, DebtRules.MAX_CREDITOR) &&
            enumValueOrNull<InstallmentCategory>(p.category) != null &&
            enumValueOrNull<DebtUrgency>(p.urgency) != null &&
            p.principal in 1L..Money.MAX_PER_TRANSACTION &&
            p.principal >= p.tenor &&
            p.interestBps in 0..DebtRules.MAX_BPS &&
            p.tenor in 1..DebtRules.MAX_TENOR &&
            dateOrNull(p.firstDueEpochDay) != null
        requireMsg(ok, MsgKey.BACKUP_DEBT_INVALID)
    }

    private fun validateDebt(d: DebtDto) {
        val ok = isValidText(d.title, DebtRules.MAX_TITLE) &&
            isValidText(d.description, DebtRules.MAX_DESCRIPTION, allowEmpty = true) &&
            isValidText(d.creditor, DebtRules.MAX_CREDITOR) &&
            enumValueOrNull<DebtUrgency>(d.urgency) != null &&
            d.amount in 1L..Money.MAX_PER_TRANSACTION &&
            dateOrNull(d.dueEpochDay) != null &&
            d.offMonths.all { it.toYearMonthOrNull() != null } &&
            d.offMonths.allUnique()
        requireMsg(ok, MsgKey.BACKUP_DEBT_INVALID)
    }

    private fun requireUnique(ids: List<Long>) {
        requireMsg(ids.allUnique(), MsgKey.BACKUP_ID_DUPLICATE)
    }

    private fun dateOrNull(epochDay: Long): LocalDate? = runCatching { LocalDate.ofEpochDay(epochDay) }.getOrNull()
}
