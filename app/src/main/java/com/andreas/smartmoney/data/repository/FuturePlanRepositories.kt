package com.andreas.smartmoney.data.repository

import androidx.room.withTransaction
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.core.time.AppClock
import com.andreas.smartmoney.data.db.AppDatabase
import com.andreas.smartmoney.data.db.ExpensePlanEntity
import com.andreas.smartmoney.data.db.PlanKind
import com.andreas.smartmoney.data.db.PlanOffMonthDao
import com.andreas.smartmoney.data.db.PlanOffMonthEntity
import com.andreas.smartmoney.domain.model.ExpensePlan
import com.andreas.smartmoney.domain.model.ExpensePlanDraft
import com.andreas.smartmoney.domain.model.ForecastItemKind
import com.andreas.smartmoney.domain.repository.ExpensePlanRepository
import com.andreas.smartmoney.domain.usecase.ExpensePlanRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.YearMonth

class ExpensePlanRepositoryImpl(private val db: AppDatabase, private val clock: AppClock) : ExpensePlanRepository {
    private val dao = db.expensePlanDao()
    private val offMonths = db.planOffMonthDao()

    override fun observe(): Flow<List<ExpensePlan>> =
        combine(dao.observeAll(), offMonths.observeAll()) { rows, offs ->
            val inactive = offs.inactiveByPlan(PlanKind.EXPENSE)
            rows.map { it.toDomain(inactive[it.id].orEmpty()) }
        }

    override suspend fun get(id: Long): ExpensePlan? {
        val row = dao.byId(id) ?: return null
        return row.toDomain(offMonths.forPlan(PlanKind.EXPENSE, id).monthSet())
    }

    override suspend fun save(id: Long?, draft: ExpensePlanDraft): Long = db.withTransaction {
        ExpensePlanRules.validate(draft)?.let { throw UserMessageException(it) }
        val now = clock.nowMillis()
        val entity = ExpensePlanEntity(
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
            val existing = dao.byId(id) ?: throw UserMessageException(userMsg(MsgKey.EXPENSE_NOT_FOUND))
            dao.update(entity.copy(createdAt = existing.createdAt))
            id
        }
        offMonths.replaceFor(PlanKind.EXPENSE, planId, draft.startMonth, draft.endMonth, draft.inactiveMonths)
        planId
    }

    override suspend fun delete(id: Long) = db.withTransaction {
        dao.byId(id) ?: throw UserMessageException(userMsg(MsgKey.EXPENSE_NOT_FOUND))
        dao.delete(id)
        offMonths.deleteFor(PlanKind.EXPENSE, id)
        db.monthReductionDao().deleteFor(ForecastItemKind.EXPENSE_PLAN.name, id)
    }
}

/** Bulan nonaktif per rencana untuk [kind], dikelompokkan menurut id rencana. */
internal fun List<PlanOffMonthEntity>.inactiveByPlan(kind: String): Map<Long, Set<YearMonth>> =
    filter { it.kind == kind }.groupBy { it.planId }.mapValues { (_, rows) -> rows.monthSet() }

internal fun List<PlanOffMonthEntity>.monthSet(): Set<YearMonth> =
    map { it.month.toYearMonth() }.toSet()

/** Mengganti seluruh bulan nonaktif sebuah rencana. Bulan di luar rentang rencana tidak disimpan. */
internal suspend fun PlanOffMonthDao.replaceFor(
    kind: String,
    planId: Long,
    start: YearMonth,
    end: YearMonth,
    inactive: Set<YearMonth>,
) {
    deleteFor(kind, planId)
    val rows = inactive
        .filter { !it.isBefore(start) && !it.isAfter(end) }
        .map { PlanOffMonthEntity(kind, planId, it.toKey()) }
    if (rows.isNotEmpty()) insertAll(rows)
}

private fun ExpensePlanEntity.toDomain(inactive: Set<YearMonth>): ExpensePlan = ExpensePlan(
    id = id,
    label = label,
    amount = Money(amount),
    startMonth = startMonth.toYearMonth(),
    endMonth = endMonth.toYearMonth(),
    inactiveMonths = inactive,
)
