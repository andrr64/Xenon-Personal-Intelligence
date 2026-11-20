package com.andreas.xenon.data.repository

import androidx.room.withTransaction
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.UserMessageException
import com.andreas.xenon.core.result.UserMsg
import com.andreas.xenon.core.result.userMsg
import com.andreas.xenon.core.time.AppClock
import com.andreas.xenon.core.time.toKey
import com.andreas.xenon.core.time.toYearMonth
import com.andreas.xenon.data.db.AppDatabase
import com.andreas.xenon.data.db.ExpensePlanEntity
import com.andreas.xenon.data.db.IncomePlanEntity
import com.andreas.xenon.data.db.PlanKind
import com.andreas.xenon.data.db.PlanOffMonthDao
import com.andreas.xenon.data.db.PlanOffMonthEntity
import com.andreas.xenon.domain.model.ExpensePlan
import com.andreas.xenon.domain.model.ExpensePlanDraft
import com.andreas.xenon.domain.model.ForecastItemKind
import com.andreas.xenon.domain.model.IncomePlan
import com.andreas.xenon.domain.model.IncomePlanDraft
import com.andreas.xenon.domain.repository.ExpensePlanRepository
import com.andreas.xenon.domain.repository.IncomePlanRepository
import com.andreas.xenon.domain.usecase.ExpensePlanRules
import com.andreas.xenon.domain.usecase.IncomePlanRules
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class IncomePlanRepositoryImpl(private val db: AppDatabase, private val clock: AppClock) : IncomePlanRepository {
    private val dao = db.incomePlanDao()
    private val offMonths = db.planOffMonthDao()

    override fun observe(): Flow<List<IncomePlan>> =
        combine(dao.observeAll(), offMonths.observeAll()) { rows, offs ->
            val inactive = offs.inactiveByPlan(PlanKind.INCOME)
            rows.map { it.toDomain(inactive[it.id].orEmpty()) }
        }

    override suspend fun get(id: Long): IncomePlan? =
        dao.byId(id)?.toDomain(offMonths.forPlan(PlanKind.INCOME, id).monthSet())

    override suspend fun save(id: Long?, draft: IncomePlanDraft): Long = db.savePlan(
        planKind = PlanKind.INCOME,
        id = id,
        startMonth = draft.startMonth,
        endMonth = draft.endMonth,
        inactiveMonths = draft.inactiveMonths,
        validationError = IncomePlanRules.validate(draft),
        notFoundKey = MsgKey.INCOME_NOT_FOUND,
        findById = dao::byId,
        createdAtOf = { it.createdAt },
        buildEntity = { createdAt ->
            IncomePlanEntity(
                id = id ?: 0L,
                label = draft.label.trim(),
                amount = draft.amount.minor,
                startMonth = draft.startMonth.toKey(),
                endMonth = draft.endMonth.toKey(),
                createdAt = createdAt,
            )
        },
        nowMillis = clock.nowMillis(),
        insert = dao::insert,
        update = dao::update,
    )

    override suspend fun delete(id: Long) = db.deletePlan(
        planKind = PlanKind.INCOME,
        reductionKind = ForecastItemKind.INCOME_PLAN,
        id = id,
        notFoundKey = MsgKey.INCOME_NOT_FOUND,
        findById = dao::byId,
        deleteRow = dao::delete,
    )
}

class ExpensePlanRepositoryImpl(private val db: AppDatabase, private val clock: AppClock) : ExpensePlanRepository {
    private val dao = db.expensePlanDao()
    private val offMonths = db.planOffMonthDao()

    override fun observe(): Flow<List<ExpensePlan>> =
        combine(dao.observeAll(), offMonths.observeAll()) { rows, offs ->
            val inactive = offs.inactiveByPlan(PlanKind.EXPENSE)
            rows.map { it.toDomain(inactive[it.id].orEmpty()) }
        }

    override suspend fun get(id: Long): ExpensePlan? =
        dao.byId(id)?.toDomain(offMonths.forPlan(PlanKind.EXPENSE, id).monthSet())

    override suspend fun save(id: Long?, draft: ExpensePlanDraft): Long = db.savePlan(
        planKind = PlanKind.EXPENSE,
        id = id,
        startMonth = draft.startMonth,
        endMonth = draft.endMonth,
        inactiveMonths = draft.inactiveMonths,
        validationError = ExpensePlanRules.validate(draft),
        notFoundKey = MsgKey.EXPENSE_NOT_FOUND,
        findById = dao::byId,
        createdAtOf = { it.createdAt },
        buildEntity = { createdAt ->
            ExpensePlanEntity(
                id = id ?: 0L,
                label = draft.label.trim(),
                amount = draft.amount.minor,
                startMonth = draft.startMonth.toKey(),
                endMonth = draft.endMonth.toKey(),
                createdAt = createdAt,
            )
        },
        nowMillis = clock.nowMillis(),
        insert = dao::insert,
        update = dao::update,
    )

    override suspend fun delete(id: Long) = db.deletePlan(
        planKind = PlanKind.EXPENSE,
        reductionKind = ForecastItemKind.EXPENSE_PLAN,
        id = id,
        notFoundKey = MsgKey.EXPENSE_NOT_FOUND,
        findById = dao::byId,
        deleteRow = dao::delete,
    )
}

private suspend inline fun <E> AppDatabase.savePlan(
    planKind: String,
    id: Long?,
    startMonth: YearMonth,
    endMonth: YearMonth,
    inactiveMonths: Set<YearMonth>,
    validationError: UserMsg?,
    notFoundKey: MsgKey,
    crossinline findById: suspend (Long) -> E?,
    crossinline createdAtOf: (E) -> Long,
    crossinline buildEntity: (createdAt: Long) -> E,
    nowMillis: Long,
    crossinline insert: suspend (E) -> Long,
    crossinline update: suspend (E) -> Unit,
): Long = withTransaction {
    validationError?.let { throw UserMessageException(it) }
    val planId = if (id == null) {
        insert(buildEntity(nowMillis))
    } else {
        val existing = findById(id) ?: throw UserMessageException(userMsg(notFoundKey))
        update(buildEntity(createdAtOf(existing)))
        id
    }
    planOffMonthDao().replaceFor(planKind, planId, startMonth, endMonth, inactiveMonths)
    planId
}

private suspend inline fun <E> AppDatabase.deletePlan(
    planKind: String,
    reductionKind: ForecastItemKind,
    id: Long,
    notFoundKey: MsgKey,
    crossinline findById: suspend (Long) -> E?,
    crossinline deleteRow: suspend (Long) -> Unit,
) = withTransaction {
    findById(id) ?: throw UserMessageException(userMsg(notFoundKey))
    deleteRow(id)
    planOffMonthDao().deleteFor(planKind, id)
    monthReductionDao().deleteFor(reductionKind.name, id)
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

private fun IncomePlanEntity.toDomain(inactive: Set<YearMonth>): IncomePlan = IncomePlan(
    id = id,
    label = label,
    amount = Money(amount),
    startMonth = startMonth.toYearMonth(),
    endMonth = endMonth.toYearMonth(),
    inactiveMonths = inactive,
)

private fun ExpensePlanEntity.toDomain(inactive: Set<YearMonth>): ExpensePlan = ExpensePlan(
    id = id,
    label = label,
    amount = Money(amount),
    startMonth = startMonth.toYearMonth(),
    endMonth = endMonth.toYearMonth(),
    inactiveMonths = inactive,
)
