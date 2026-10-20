package com.andreas.smartmoney.data.repository

import androidx.room.withTransaction
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.core.time.AppClock
import com.andreas.smartmoney.data.db.AppDatabase
import com.andreas.smartmoney.data.db.DebtEntity
import com.andreas.smartmoney.data.db.DebtPlanEntity
import com.andreas.smartmoney.data.db.IncomePlanEntity
import com.andreas.smartmoney.data.db.PlanKind
import com.andreas.smartmoney.data.db.TransactionEntity
import com.andreas.smartmoney.domain.model.ClassicDebtDraft
import com.andreas.smartmoney.domain.model.Debt
import com.andreas.smartmoney.domain.model.DebtEditDraft
import com.andreas.smartmoney.domain.model.DebtPayment
import com.andreas.smartmoney.domain.model.DebtPlan
import com.andreas.smartmoney.domain.model.DebtUrgency
import com.andreas.smartmoney.domain.model.IncomePlan
import com.andreas.smartmoney.domain.model.IncomePlanDraft
import com.andreas.smartmoney.domain.model.InstallmentCategory
import com.andreas.smartmoney.domain.model.InstallmentPlanDraft
import com.andreas.smartmoney.domain.repository.DebtRepository
import com.andreas.smartmoney.domain.repository.IncomePlanRepository
import com.andreas.smartmoney.domain.usecase.DebtRules
import com.andreas.smartmoney.domain.usecase.IncomePlanRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.YearMonth

private const val TAGIHAN_KEY = "expense_bills"

class DebtRepositoryImpl(private val db: AppDatabase, private val clock: AppClock) : DebtRepository {
    private val debts = db.debtDao()
    private val plans = db.debtPlanDao()

    override fun observeDebts(): Flow<List<Debt>> =
        debts.observeAll().map { rows -> rows.map { it.toDomain() } }

    override fun observePlans(): Flow<List<DebtPlan>> =
        plans.observeAll().map { rows -> rows.map { it.toDomain() } }

    override suspend fun debt(id: Long): Debt? = debts.byId(id)?.toDomain()

    override suspend fun plan(id: Long): DebtPlan? = plans.byId(id)?.toDomain()

    override suspend fun installments(planId: Long): List<Debt> = debts.byPlan(planId).map { it.toDomain() }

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
            debts.update(existing.copy(title = title, description = description, creditor = creditor))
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
    }

    /**
     * Menghapus kredit beserta seluruh cicilannya, termasuk yang sudah lunas. Pelunasan yang dibayar dari dompet
     * dibatalkan: tautannya dilepas dulu, lalu transaksinya dihapus, sehingga saldo dompet kembali. Cicilan yang
     * lunas tanpa transaksi (dicatat saat input) tidak mengubah saldo apa pun.
     */
    override suspend fun deletePlan(planId: Long) = db.withTransaction {
        plans.byId(planId) ?: throw UserMessageException(userMsg(MsgKey.DEBT_PLAN_NOT_FOUND))
        for (installment in debts.byPlan(planId)) {
            val txId = installment.paymentTransactionId ?: continue
            // Tautan dilepas dulu, karena kolom itu memakai aturan RESTRICT (sama seperti unpay).
            debts.update(installment.copy(paidAt = null, paymentTransactionId = null))
            db.transactionDao().delete(txId)
        }
        debts.deleteByPlan(planId)
        plans.delete(planId)
    }

    override suspend fun pay(debtId: Long, walletId: Long) = db.withTransaction {
        payOne(debtId, walletId)
    }

    override suspend fun payAll(payments: List<DebtPayment>) = db.withTransaction {
        for (payment in payments) payOne(payment.debtId, payment.walletId)
    }

    /** Dipanggil di dalam transaksi. Bila satu hutang gagal, seluruh transaksi ikut batal. */
    private suspend fun payOne(debtId: Long, walletId: Long) {
        val debt = requireDebt(debtId)
        if (debt.paidAt != null) throw UserMessageException(userMsg(MsgKey.DEBT_ALREADY_PAID))
        val wallet = db.walletDao().byId(walletId) ?: throw UserMessageException(userMsg(MsgKey.WALLET_NOT_FOUND))
        if (wallet.isArchived) throw UserMessageException(userMsg(MsgKey.WALLET_ARCHIVED))
        val now = clock.nowMillis()
        val txId = db.transactionDao().insert(
            TransactionEntity(
                type = "EXPENSE",
                amount = debt.amount,
                walletId = walletId,
                toWalletId = null,
                categoryId = paymentCategoryId(),
                note = debt.title + debt.installmentNo?.let { " (cicilan $it)" }.orEmpty(),
                occurredAt = now,
                createdAt = now,
                updatedAt = now,
            ),
        )
        debts.update(debt.copy(paidAt = now, paymentTransactionId = txId))
    }

    override suspend fun unpay(debtId: Long) = db.withTransaction {
        val debt = requireDebt(debtId)
        if (debt.paidAt == null) throw UserMessageException(userMsg(MsgKey.DEBT_NOT_PAID))
        val txId = debt.paymentTransactionId
        // Tautan dilepas dulu, baru transaksinya dihapus, karena kolom itu memakai aturan RESTRICT.
        // Lunas yang dicatat saat input tidak punya transaksi, jadi cukup tandanya yang dilepas.
        debts.update(debt.copy(paidAt = null, paymentTransactionId = null))
        if (txId != null) db.transactionDao().delete(txId)
    }

    private suspend fun requireDebt(id: Long): DebtEntity =
        debts.byId(id) ?: throw UserMessageException(userMsg(MsgKey.DEBT_NOT_FOUND))

    /** Hutang yang belum lunas. Yang sudah lunas harus dibatalkan pelunasannya dulu. */
    private suspend fun requireEditable(id: Long): DebtEntity {
        val entity = requireDebt(id)
        if (entity.paidAt != null) throw UserMessageException(userMsg(MsgKey.DEBT_PAID_LOCKED))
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
    }
}

private fun DebtEntity.toDomain(): Debt = Debt(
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
    paymentTransactionId = paymentTransactionId,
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
