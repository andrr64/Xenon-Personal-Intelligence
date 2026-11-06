package com.andreas.xenon.data.repository

import androidx.room.withTransaction
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.UserMessageException
import com.andreas.xenon.core.result.userMsg
import com.andreas.xenon.core.time.AppClock
import com.andreas.xenon.data.db.AppDatabase
import com.andreas.xenon.data.db.DebtEntity
import com.andreas.xenon.data.db.DebtPaymentBatchEntity
import com.andreas.xenon.data.db.DebtPaymentEntity
import com.andreas.xenon.data.db.DebtPlanEntity
import com.andreas.xenon.data.db.DebtWithPaid
import com.andreas.xenon.data.db.IncomePlanEntity
import com.andreas.xenon.data.db.PlanKind
import com.andreas.xenon.data.db.TransactionEntity
import com.andreas.xenon.domain.model.ClassicDebtDraft
import com.andreas.xenon.domain.model.Debt
import com.andreas.xenon.domain.model.DebtEditDraft
import com.andreas.xenon.domain.model.DebtPayment
import com.andreas.xenon.domain.model.DebtPaymentRecord
import com.andreas.xenon.domain.model.DebtPlan
import com.andreas.xenon.domain.model.DebtUrgency
import com.andreas.xenon.domain.model.ForecastItemKind
import com.andreas.xenon.domain.model.IncomePlan
import com.andreas.xenon.domain.model.IncomePlanDraft
import com.andreas.xenon.domain.model.InstallmentCategory
import com.andreas.xenon.domain.model.InstallmentPlanDraft
import com.andreas.xenon.domain.repository.DebtRepository
import com.andreas.xenon.domain.repository.IncomePlanRepository
import com.andreas.xenon.domain.usecase.DebtRules
import com.andreas.xenon.domain.usecase.IncomePlanRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.YearMonth

private const val TAGIHAN_KEY = "expense_bills"

class DebtRepositoryImpl(private val db: AppDatabase, private val clock: AppClock) : DebtRepository {
    private val debts = db.debtDao()
    private val plans = db.debtPlanDao()
    private val payments = db.debtPaymentDao()
    private val batches = db.debtPaymentBatchDao()

    override fun observeDebts(): Flow<List<Debt>> =
        debts.observeAllWithPaid().map { rows -> rows.map { it.toDomain() } }

    override fun observePlans(): Flow<List<DebtPlan>> =
        plans.observeAll().map { rows -> rows.map { it.toDomain() } }

    override fun observePayments(debtId: Long): Flow<List<DebtPaymentRecord>> =
        payments.observeByDebt(debtId).map { rows -> rows.map { it.toRecord() } }

    override suspend fun debt(id: Long): Debt? = debts.byIdWithPaid(id)?.toDomain()

    override suspend fun plan(id: Long): DebtPlan? = plans.byId(id)?.toDomain()

    override suspend fun installments(planId: Long): List<Debt> = debts.byPlanWithPaid(planId).map { it.toDomain() }

    override suspend fun createClassic(draft: ClassicDebtDraft): Long = db.withTransaction { insertClassic(draft) }

    private suspend fun insertClassic(draft: ClassicDebtDraft): Long {
        DebtRules.validateClassic(draft)?.let { throw UserMessageException(it) }
        val now = clock.nowMillis()
        return debts.insert(
            DebtEntity(
                planId = null,
                installmentNo = null,
                title = draft.title.trim(),
                description = draft.description.trim(),
                creditor = draft.creditor.trim(),
                urgency = draft.urgency.name,
                amount = draft.amount.minor,
                dueEpochDay = draft.dueDate.toEpochDay(),
                paidAt = if (draft.alreadyPaid) now else null,
                paymentTransactionId = null,
                createdAt = now,
            ),
        )
    }

    /**
     * Hanya judul, deskripsi, dan kreditur yang ditulis, dengan atau tanpa pembayaran. Jumlah, jatuh tempo, dan
     * urgensi tidak pernah ditulis di sini, jadi tetap seperti data tersimpan.
     */
    override suspend fun updateDebt(id: Long, draft: DebtEditDraft) = db.withTransaction {
        val existing = requireDebt(id)
        DebtRules.validateEdit(draft)?.let { throw UserMessageException(it) }

        val title = draft.title.trim()
        val description = draft.description.trim()
        val creditor = draft.creditor.trim()
        val planId = existing.planId
        if (planId == null) {
            val hasPayment = existing.paidAt != null || payments.countForDebt(id) > 0
            val dueEpochDay = if (!hasPayment && draft.dueDate != null) {
                draft.dueDate.toEpochDay()
            } else {
                existing.dueEpochDay
            }
            debts.update(
                existing.copy(
                    title = title,
                    description = description,
                    creditor = creditor,
                    dueEpochDay = dueEpochDay,
                ),
            )
            return@withTransaction
        }
        // Induk dan semua cicilan memakai teks yang sama, supaya tidak ada cicilan yang namanya berbeda.
        val plan = plans.byId(planId) ?: throw UserMessageException(userMsg(MsgKey.DEBT_PLAN_NOT_FOUND))
        plans.update(
            plan.copy(
                title = title,
                description = description,
                creditor = creditor,
                category = draft.category?.name ?: plan.category,
            ),
        )
        debts.updateAll(
            debts.byPlan(planId).map { it.copy(title = title, description = description, creditor = creditor) },
        )
    }

    override suspend fun createPlan(draft: InstallmentPlanDraft): Long = db.withTransaction { insertPlan(draft) }

    private suspend fun insertPlan(draft: InstallmentPlanDraft): Long {
        DebtRules.validateInstallment(draft)?.let { throw UserMessageException(it) }
        val now = clock.nowMillis()
        val schedule = DebtRules.schedule(draft.principal, draft.interestBps, draft.tenor, draft.firstDueDate)
        val planId = plans.insert(
            DebtPlanEntity(
                title = draft.title.trim(),
                description = draft.description.trim(),
                creditor = draft.creditor.trim(),
                category = draft.category.name,
                urgency = draft.urgency.name,
                principal = draft.principal.minor,
                interestBps = draft.interestBps,
                tenor = draft.tenor,
                firstDueEpochDay = draft.firstDueDate.toEpochDay(),
                createdAt = now,
            ),
        )
        debts.insertAll(
            schedule.installments.map { item ->
                DebtEntity(
                    planId = planId,
                    installmentNo = item.no,
                    title = draft.title.trim(),
                    description = draft.description.trim(),
                    creditor = draft.creditor.trim(),
                    urgency = draft.urgency.name,
                    amount = item.amount.minor,
                    dueEpochDay = item.dueDate.toEpochDay(),
                    paidAt = if (item.no <= draft.paidCount) now else null,
                    paymentTransactionId = null,
                    createdAt = now,
                )
            },
        )
        return planId
    }

    override suspend fun importDebts(classic: List<ClassicDebtDraft>, plans: List<InstallmentPlanDraft>) = db.withTransaction {
        classic.forEach { insertClassic(it) }
        plans.forEach { insertPlan(it) }
    }

    override suspend fun deleteDebt(id: Long) = db.withTransaction {
        val existing = requireEditable(id)
        if (existing.planId != null) throw UserMessageException(userMsg(MsgKey.DEBT_INSTALLMENT_NOT_EDITABLE))
        debts.delete(id)
        db.monthReductionDao().deleteFor(ForecastItemKind.DEBT.name, id)
    }

    /**
     * Menghapus kredit beserta seluruh cicilannya, termasuk yang sudah lunas. Pelunasan yang dibayar dari dompet
     * dibatalkan: tautannya dilepas dulu, lalu transaksinya dihapus, sehingga saldo dompet kembali. Cicilan yang
     * lunas tanpa transaksi (dicatat saat input) tidak mengubah saldo apa pun.
     */
    /**
     * Menghapus kredit beserta seluruh cicilannya. Setiap aksi bayar yang memuat cicilannya dibatalkan dulu, jadi saldo
     * dompet kembali dan tidak ada tautan yang tersisa.
     */
    override suspend fun deletePlan(planId: Long) = db.withTransaction {
        plans.byId(planId) ?: throw UserMessageException(userMsg(MsgKey.DEBT_PLAN_NOT_FOUND))
        for (installment in debts.byPlan(planId)) {
            cancelBatchesOf(installment.id)
            db.monthReductionDao().deleteFor(ForecastItemKind.DEBT.name, installment.id)
        }
        debts.deleteByPlan(planId)
        plans.delete(planId)
    }

    override suspend fun pay(debtId: Long, walletId: Long, amount: Money) = db.withTransaction {
        val chosen = requireDebtWithPaid(debtId)
        if (chosen.debt.paidAt != null) throw UserMessageException(userMsg(MsgKey.DEBT_ALREADY_PAID))
        val planId = chosen.debt.planId
        // Cicilan yang melewati satu bulan: sisa di atas cicilan ini turun ke cicilan berikutnya dari rencana yang sama.
        val chain = if (planId == null) {
            listOf(chosen.toDomain())
        } else {
            debts.installmentsFrom(planId, chosen.debt.installmentNo ?: 0).map { it.toDomain() }
        }
        DebtRules.partialIssue(amount, DebtRules.outstanding(chain))?.let { throw UserMessageException(it) }
        val parts = DebtRules.fillInOrder(amount, chain) ?: throw UserMessageException(userMsg(MsgKey.DEBT_PARTIAL_EXCEEDS_REMAINING))
        writePayments(parts.map { (id, part) -> DebtPayment(id, walletId, part) })
    }

    override suspend fun payAll(payments: List<DebtPayment>) = db.withTransaction {
        writePayments(payments)
    }

    /**
     * Mencatat satu aksi bayar: satu batch, lalu satu transaksi dan satu bagian per hutang. Dipanggil di dalam transaksi,
     * jadi bila satu bagian gagal, seluruh aksi ikut batal. Bagian untuk hutang yang sama boleh lebih dari satu.
     */
    private suspend fun writePayments(parts: List<DebtPayment>) {
        if (parts.isEmpty()) throw UserMessageException(userMsg(MsgKey.DEBT_PARTIAL_NOT_POSITIVE))
        val now = clock.nowMillis()
        val titles = parts.map { requireDebtWithPaid(it.debtId).debt.title }
        val batchId = batches.insert(DebtPaymentBatchEntity(label = DebtRules.batchLabel(titles), createdAt = now))
        for (part in parts) {
            // Dibaca ulang setiap bagian, supaya bagian sebelumnya dari batch yang sama ikut terhitung.
            val current = requireDebtWithPaid(part.debtId)
            if (current.debt.paidAt != null) throw UserMessageException(userMsg(MsgKey.DEBT_ALREADY_PAID))
            DebtRules.partialIssue(part.amount, Money(current.debt.amount - current.paidAmount))
                ?.let { throw UserMessageException(it) }
            val wallet = db.walletDao().byId(part.walletId) ?: throw UserMessageException(userMsg(MsgKey.WALLET_NOT_FOUND))
            if (wallet.isArchived) throw UserMessageException(userMsg(MsgKey.WALLET_ARCHIVED))
            val txId = db.transactionDao().insert(
                TransactionEntity(
                    type = "EXPENSE",
                    amount = part.amount.minor,
                    walletId = part.walletId,
                    toWalletId = null,
                    categoryId = paymentCategoryId(),
                    note = current.debt.title + current.debt.installmentNo?.let { " (cicilan $it)" }.orEmpty(),
                    occurredAt = now,
                    createdAt = now,
                    updatedAt = now,
                ),
            )
            payments.insert(
                DebtPaymentEntity(
                    batchId = batchId,
                    debtId = current.debt.id,
                    transactionId = txId,
                    amount = part.amount.minor,
                    paidAt = now,
                ),
            )
            if (current.paidAmount + part.amount.minor == current.debt.amount) {
                debts.update(current.debt.copy(paidAt = now))
            }
        }
    }

    override suspend fun unpay(debtId: Long) = db.withTransaction {
        val debt = requireDebt(debtId)
        if (payments.countForDebt(debtId) == 0) {
            // Lunas yang dicatat saat input tidak punya transaksi, jadi cukup tanda lunasnya yang dilepas.
            if (debt.paidAt == null) throw UserMessageException(userMsg(MsgKey.DEBT_NOT_PAID))
            debts.update(debt.copy(paidAt = null))
            return@withTransaction
        }
        cancelBatchesOf(debtId)
    }

    /**
     * Membatalkan setiap aksi bayar yang memuat [debtId]. Satu aksi membatalkan semua bagiannya beserta transaksinya,
     * termasuk bagian untuk hutang lain di aksi yang sama. Setelah itu tanda lunas tiap hutang yang terdampak dihitung
     * ulang dari sisa pembayarannya.
     */
    private suspend fun cancelBatchesOf(debtId: Long) {
        val batchIds = payments.byDebt(debtId).map { it.batchId }.distinct()
        if (batchIds.isEmpty()) return
        val affected = linkedSetOf<Long>()
        for (batchId in batchIds) {
            val rows = payments.byBatch(batchId)
            affected += rows.map { it.debtId }
            // Bagian dihapus dulu, karena tautannya ke hutang dan transaksi memakai aturan RESTRICT.
            rows.forEach { payments.delete(it.id) }
            rows.forEach { db.transactionDao().delete(it.transactionId) }
            batches.delete(batchId)
        }
        for (id in affected) {
            val current = debts.byIdWithPaid(id) ?: continue
            // Lunas tetap lunas bila sudah tertutup oleh aksi lain. Selain itu tandanya dilepas.
            val full = current.paidAmount == current.debt.amount
            debts.update(current.debt.copy(paidAt = if (full) current.debt.paidAt else null))
        }
    }

    private suspend fun requireDebt(id: Long): DebtEntity =
        debts.byId(id) ?: throw UserMessageException(userMsg(MsgKey.DEBT_NOT_FOUND))

    private suspend fun requireDebtWithPaid(id: Long): DebtWithPaid =
        debts.byIdWithPaid(id) ?: throw UserMessageException(userMsg(MsgKey.DEBT_NOT_FOUND))

    /** Hutang yang belum dibayar sama sekali. Yang sudah lunas atau sudah dibayar sebagian harus dibatalkan dulu. */
    private suspend fun requireEditable(id: Long): DebtEntity {
        val entity = requireDebt(id)
        if (entity.paidAt != null || payments.countForDebt(id) > 0) {
            throw UserMessageException(userMsg(MsgKey.DEBT_PAID_LOCKED))
        }
        return entity
    }

    /** Kategori Tagihan bawaan. Bila terarsip, pakai kategori pengeluaran aktif pertama. */
    private suspend fun paymentCategoryId(): Long {
        val bills = db.categoryDao().bySystemKey(TAGIHAN_KEY)
        if (bills != null && !bills.isArchived) return bills.id
        return db.categoryDao().firstActiveExpense()?.id
            ?: throw UserMessageException(userMsg(MsgKey.CATEGORY_NOT_FOUND))
    }
}

class IncomePlanRepositoryImpl(private val db: AppDatabase, private val clock: AppClock) : IncomePlanRepository {
    private val dao = db.incomePlanDao()
    private val offMonths = db.planOffMonthDao()

    override fun observe(): Flow<List<IncomePlan>> =
        combine(dao.observeAll(), offMonths.observeAll()) { rows, offs ->
            val inactive = offs.inactiveByPlan(PlanKind.INCOME)
            rows.map { it.toDomain(inactive[it.id].orEmpty()) }
        }

    override suspend fun get(id: Long): IncomePlan? {
        val row = dao.byId(id) ?: return null
        return row.toDomain(offMonths.forPlan(PlanKind.INCOME, id).monthSet())
    }

    override suspend fun save(id: Long?, draft: IncomePlanDraft): Long = db.withTransaction {
        IncomePlanRules.validate(draft)?.let { throw UserMessageException(it) }
        val now = clock.nowMillis()
        val entity = IncomePlanEntity(
            id = id ?: 0L,
            label = draft.label.trim(),
            amount = draft.amount.minor,
            startMonth = draft.startMonth.toKey(),
            endMonth = draft.endMonth.toKey(),
            createdAt = now,
        )
        val planId = if (id == null) {
            dao.insert(entity)
        } else {
            val existing = dao.byId(id) ?: throw UserMessageException(userMsg(MsgKey.INCOME_NOT_FOUND))
            dao.update(entity.copy(createdAt = existing.createdAt))
            id
        }
        offMonths.replaceFor(PlanKind.INCOME, planId, draft.startMonth, draft.endMonth, draft.inactiveMonths)
        planId
    }

    override suspend fun delete(id: Long) = db.withTransaction {
        dao.byId(id) ?: throw UserMessageException(userMsg(MsgKey.INCOME_NOT_FOUND))
        dao.delete(id)
        offMonths.deleteFor(PlanKind.INCOME, id)
        db.monthReductionDao().deleteFor(ForecastItemKind.INCOME_PLAN.name, id)
    }
}

private fun DebtEntity.toDomain(paidAmount: Long = 0L): Debt = Debt(
    id = id,
    planId = planId,
    installmentNo = installmentNo,
    title = title,
    description = description,
    creditor = creditor,
    urgency = DebtUrgency.valueOf(urgency),
    amount = Money(amount),
    dueDate = LocalDate.ofEpochDay(dueEpochDay),
    paidAt = paidAt,
    paidAmount = Money(paidAmount),
)

private fun DebtWithPaid.toDomain(): Debt = debt.toDomain(paidAmount)

private fun DebtPaymentEntity.toRecord(): DebtPaymentRecord = DebtPaymentRecord(
    id = id,
    batchId = batchId,
    debtId = debtId,
    amount = Money(amount),
    paidAt = paidAt,
)

private fun DebtPlanEntity.toDomain(): DebtPlan = DebtPlan(
    id = id,
    title = title,
    description = description,
    creditor = creditor,
    category = InstallmentCategory.valueOf(category),
    urgency = DebtUrgency.valueOf(urgency),
    principal = Money(principal),
    interestBps = interestBps,
    tenor = tenor,
    firstDueDate = LocalDate.ofEpochDay(firstDueEpochDay),
)

private fun IncomePlanEntity.toDomain(inactive: Set<YearMonth>): IncomePlan = IncomePlan(
    id = id,
    label = label,
    amount = Money(amount),
    startMonth = startMonth.toYearMonth(),
    endMonth = endMonth.toYearMonth(),
    inactiveMonths = inactive,
)

/** Bulan disimpan sebagai yyyyMM (Int), misalnya 2026-10 menjadi 202610. */
fun YearMonth.toKey(): Int = year * 100 + monthValue

fun Int.toYearMonth(): YearMonth = YearMonth.of(this / 100, this % 100)
