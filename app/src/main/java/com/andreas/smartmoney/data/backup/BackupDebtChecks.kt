package com.andreas.smartmoney.data.backup

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.domain.model.DebtUrgency
import com.andreas.smartmoney.domain.model.InstallmentCategory
import com.andreas.smartmoney.domain.usecase.DebtRules

internal object BackupDebtChecks {
    /**
     * Berkas v5 dan sebelumnya mencatat pelunasan sebagai satu tautan [DebtDto.paymentTransactionId]. Tautan itu diubah
     * menjadi satu aksi bayar dengan satu bagian senilai hutangnya, lalu tautannya dikosongkan. Lunas tanpa transaksi
     * tidak diubah. Tautan yang tidak punya paidAt ditolak di sini, seperti pada versi sebelumnya.
     */
    internal fun withLegacyPayments(data: BackupData): BackupData {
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
    internal fun validateDebtTables(
        plans: List<DebtPlanDto>,
        debts: List<DebtDto>,
        transactions: List<TransactionDto>,
        batches: List<DebtPaymentBatchDto>,
        payments: List<DebtPaymentDto>,
    ) {
        BackupChecks.requireUnique(plans.map { it.id })
        BackupChecks.requireUnique(debts.map { it.id })
        BackupChecks.requireUnique(batches.map { it.id })
        BackupChecks.requireUnique(payments.map { it.id })
        plans.forEach { validateDebtPlan(it) }
        batches.forEach { b ->
            if (!BackupChecks.textOk(b.label, DebtRules.MAX_TITLE)) throw UserMessageException(userMsg(MsgKey.BACKUP_DEBT_INVALID))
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

    internal fun validateDebtPlan(p: DebtPlanDto) {
        val ok = BackupChecks.textOk(p.title, DebtRules.MAX_TITLE) &&
            BackupChecks.textOk(p.description, DebtRules.MAX_DESCRIPTION, allowEmpty = true) &&
            BackupChecks.textOk(p.creditor, DebtRules.MAX_CREDITOR) &&
            enumOk<InstallmentCategory>(p.category) &&
            enumOk<DebtUrgency>(p.urgency) &&
            p.principal in 1L..Money.MAX_PER_TRANSACTION &&
            p.principal >= p.tenor &&
            p.interestBps in 0..DebtRules.MAX_BPS &&
            p.tenor in 1..DebtRules.MAX_TENOR &&
            BackupChecks.dateOrNull(p.firstDueEpochDay) != null
        if (!ok) throw UserMessageException(userMsg(MsgKey.BACKUP_DEBT_INVALID))
    }

    internal fun validateDebt(d: DebtDto) {
        val ok = BackupChecks.textOk(d.title, DebtRules.MAX_TITLE) &&
            BackupChecks.textOk(d.description, DebtRules.MAX_DESCRIPTION, allowEmpty = true) &&
            BackupChecks.textOk(d.creditor, DebtRules.MAX_CREDITOR) &&
            enumOk<DebtUrgency>(d.urgency) &&
            d.amount in 1L..Money.MAX_PER_TRANSACTION &&
            BackupChecks.dateOrNull(d.dueEpochDay) != null
        if (!ok) throw UserMessageException(userMsg(MsgKey.BACKUP_DEBT_INVALID))
    }
}
