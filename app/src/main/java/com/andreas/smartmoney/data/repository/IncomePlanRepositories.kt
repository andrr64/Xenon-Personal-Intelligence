package com.andreas.smartmoney.data.repository

import androidx.room.withTransaction
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.core.time.AppClock
import com.andreas.smartmoney.data.db.AppDatabase
import com.andreas.smartmoney.data.db.IncomePlanEntity
import com.andreas.smartmoney.data.db.PlanKind
import com.andreas.smartmoney.domain.model.IncomePlan
import com.andreas.smartmoney.domain.model.IncomePlanDraft
import com.andreas.smartmoney.domain.repository.IncomePlanRepository
import com.andreas.smartmoney.domain.usecase.IncomePlanRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.YearMonth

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

internal fun IncomePlanEntity.toDomain(inactive: Set<YearMonth>): IncomePlan = IncomePlan(
    id = id,
    label = label,
    amount = Money(amount),
    startMonth = startMonth.toYearMonth(),
    endMonth = endMonth.toYearMonth(),
    inactiveMonths = inactive,
)
