package com.andreas.smartmoney.data.repository

import androidx.room.withTransaction
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.core.time.AppClock
import com.andreas.smartmoney.core.time.Periods
import com.andreas.smartmoney.data.db.AppDatabase
import com.andreas.smartmoney.data.db.RecurringPostingEntity
import com.andreas.smartmoney.data.db.RecurringRuleEntity
import com.andreas.smartmoney.domain.model.RecurringDraft
import com.andreas.smartmoney.domain.model.RecurringRule
import com.andreas.smartmoney.domain.model.TransactionDraft
import com.andreas.smartmoney.domain.model.TxType
import com.andreas.smartmoney.domain.repository.RecurringRepository
import com.andreas.smartmoney.domain.repository.TransactionRepository
import com.andreas.smartmoney.domain.usecase.RecurringRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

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
            dayOfMonth = draft.dayOfMonth,
            createdAt = clock.nowMillis(),
        )
        if (id == null) return dao.insertRule(entity)
        val existing = dao.byId(id) ?: throw UserMessageException(userMsg(MsgKey.RECURRING_NOT_FOUND))
        dao.updateRule(entity.copy(createdAt = existing.createdAt))
        return id
    }

    override suspend fun delete(id: Long) {
        dao.byId(id) ?: throw UserMessageException(userMsg(MsgKey.RECURRING_NOT_FOUND))
        dao.deleteRule(id)
    }

    override suspend fun postDue(today: LocalDate): Int = db.withTransaction {
        val posted = dao.postedKeys().mapTo(HashSet()) { it.ruleId to it.period }
        val zone = Periods.zone()
        var created = 0
        for (rule in dao.all().map { it.toDomain() }) {
            for (occurrence in RecurringRules.dueOccurrences(rule, today)) {
                val period = occurrence.period.toKey()
                if ((rule.id to period) in posted) continue
                val draft = TransactionDraft(
                    type = rule.type,
                    amount = rule.amount,
                    walletId = rule.walletId,
                    toWalletId = null,
                    categoryId = rule.categoryId,
                    note = rule.title,
                    occurredAt = occurrence.date.atStartOfDay(zone).toInstant().toEpochMilli(),
                )
                // Dompet diarsipkan atau kategori tidak cocok: dilewati, dan dicoba lagi saat app dibuka berikutnya.
                val txId = try {
                    transactions.save(null, draft)
                } catch (e: UserMessageException) {
                    null
                } ?: continue
                dao.insertPosting(
                    RecurringPostingEntity(
                        ruleId = rule.id,
                        period = period,
                        transactionId = txId,
                        postedAt = clock.nowMillis(),
                    ),
                )
                created++
            }
        }
        created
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
    dayOfMonth = dayOfMonth,
)
