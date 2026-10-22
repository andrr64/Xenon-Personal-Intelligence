package com.andreas.smartmoney.data.repository

import androidx.room.withTransaction
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.core.time.AppClock
import com.andreas.smartmoney.data.db.AppDatabase
import com.andreas.smartmoney.data.db.RecurringPostingEntity
import com.andreas.smartmoney.data.db.RecurringRuleEntity
import com.andreas.smartmoney.domain.model.RecurringBill
import com.andreas.smartmoney.domain.model.RecurringDraft
import com.andreas.smartmoney.domain.model.RecurringRule
import com.andreas.smartmoney.domain.model.TransactionDraft
import com.andreas.smartmoney.domain.model.TxType
import com.andreas.smartmoney.domain.repository.RecurringRepository
import com.andreas.smartmoney.domain.repository.TransactionRepository
import com.andreas.smartmoney.domain.usecase.RecurringRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.YearMonth

/**
 * Nilai kolom `dayOfMonth` untuk aturan baru. Kolom itu tinggal di tabel dan cadangan karena format keduanya sudah
 * dipakai; aturan tidak lagi memakainya, karena aturannya per bulan.
 */
private const val LEGACY_DAY_OF_MONTH = 1

class RecurringRepositoryImpl(
    private val db: AppDatabase,
    private val clock: AppClock,
    private val transactions: TransactionRepository,
) : RecurringRepository {
    private val dao = db.recurringDao()

    override fun observe(): Flow<List<RecurringRule>> =
        dao.observeAll().map { rows -> rows.map { it.toDomain() } }

    override suspend fun get(id: Long): RecurringRule? = dao.byId(id)?.toDomain()

    override suspend fun save(id: Long?, draft: RecurringDraft): Long {
        RecurringRules.validate(draft)?.let { throw UserMessageException(it) }
        val entity = RecurringRuleEntity(
            id = id ?: 0L,
            type = draft.type.name,
            title = draft.title.trim(),
            amount = draft.amount.minor,
            walletId = draft.walletId,
            categoryId = draft.categoryId,
            startMonth = draft.startMonth.toKey(),
            endMonth = draft.endMonth.toKey(),
            dayOfMonth = LEGACY_DAY_OF_MONTH,
            createdAt = clock.nowMillis(),
        )
        if (id == null) return dao.insertRule(entity)
        val existing = dao.byId(id) ?: throw UserMessageException(userMsg(MsgKey.RECURRING_NOT_FOUND))
        // Nilai kolom lama dibiarkan apa adanya saat diubah; tidak ada gunanya menimpanya.
        dao.updateRule(entity.copy(createdAt = existing.createdAt, dayOfMonth = existing.dayOfMonth))
        return id
    }

    override suspend fun delete(id: Long) {
        dao.byId(id) ?: throw UserMessageException(userMsg(MsgKey.RECURRING_NOT_FOUND))
        dao.deleteRule(id)
    }

    override fun observePending(today: LocalDate): Flow<List<RecurringBill>> =
        combine(dao.observeAll(), dao.observePostedKeys()) { rows, posted ->
            rows.map { it.toDomain() }
                .flatMap { rule ->
                    val paid = posted.filter { it.ruleId == rule.id }.mapTo(HashSet()) { it.period.toYearMonth() }
                    RecurringRules.pending(rule, today, paid).map { RecurringBill(rule, it) }
                }
                .sortedWith(compareBy<RecurringBill>({ it.period }, { it.rule.id }))
        }

    override suspend fun pay(ruleId: Long, period: YearMonth, occurredAt: Long) {
        db.withTransaction {
            val rule = dao.byId(ruleId)?.toDomain() ?: throw UserMessageException(userMsg(MsgKey.RECURRING_NOT_FOUND))
            if (period !in RecurringRules.dueMonths(rule, clock.today())) {
                throw UserMessageException(userMsg(MsgKey.RECURRING_NOT_DUE))
            }
            val key = period.toKey()
            if (dao.postedKeys().any { it.ruleId == ruleId && it.period == key }) {
                throw UserMessageException(userMsg(MsgKey.RECURRING_ALREADY_PAID))
            }
            val txId = transactions.save(
                null,
                TransactionDraft(
                    type = rule.type,
                    amount = rule.amount,
                    walletId = rule.walletId,
                    toWalletId = null,
                    categoryId = rule.categoryId,
                    note = rule.title,
                    occurredAt = occurredAt,
                ),
            )
            dao.insertPosting(
                RecurringPostingEntity(ruleId = ruleId, period = key, transactionId = txId, postedAt = clock.nowMillis()),
            )
        }
    }
}

private fun RecurringRuleEntity.toDomain(): RecurringRule = RecurringRule(
    id = id,
    type = TxType.valueOf(type),
    title = title,
    amount = Money(amount),
    walletId = walletId,
    categoryId = categoryId,
    startMonth = startMonth.toYearMonth(),
    endMonth = endMonth.toYearMonth(),
)
