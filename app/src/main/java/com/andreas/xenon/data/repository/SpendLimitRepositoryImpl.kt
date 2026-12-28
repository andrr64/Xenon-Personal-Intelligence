package com.andreas.xenon.data.repository

import androidx.room.withTransaction
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.orFailMsg
import com.andreas.xenon.core.result.requireMsg
import com.andreas.xenon.core.result.throwIfPresent
import com.andreas.xenon.core.time.AppClock
import com.andreas.xenon.core.time.Periods
import com.andreas.xenon.core.time.startOfDayMillis
import com.andreas.xenon.data.db.AppDatabase
import com.andreas.xenon.data.db.SpendLimitEntity
import com.andreas.xenon.data.db.SpendLimitRow
import com.andreas.xenon.domain.model.CategoryKind
import com.andreas.xenon.domain.model.SpendLimit
import com.andreas.xenon.domain.model.SpendLimitDraft
import com.andreas.xenon.domain.model.SpendLimitLevel
import com.andreas.xenon.domain.model.SpendLimitPeriod
import com.andreas.xenon.domain.model.SpendLimitStatus
import com.andreas.xenon.domain.repository.SpendLimitRepository
import com.andreas.xenon.domain.usecase.SpendLimitRules
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart

class SpendLimitRepositoryImpl(private val db: AppDatabase, private val clock: AppClock) : SpendLimitRepository {
    private val dao = db.spendLimitDao()
    private val zone = Periods.zone()

    override fun observeStatuses(today: LocalDate): Flow<List<SpendLimitStatus>> {
        // Pemakaian dihitung ulang setiap kali transaksi, kategori, atau batas berubah.
        val changes = db.invalidationTracker.createFlow(TRANSACTIONS, CATEGORIES, LIMITS).onStart { emit(emptySet()) }
        return combine(dao.observeAll(), changes) { rows, _ ->
            if (rows.isEmpty()) return@combine emptyList()
            val limits = rows.map { it.toDomain() }
            val windowByLimitId = limits.associate {
                it.id to SpendLimitRules.windowOf(it.period, today, it.anchorDay, it.anchorDate)
            }
            val activeLimits = limits.filter { !SpendLimitRules.isUpcoming(windowByLimitId.getValue(it.id), today) }
            val spentByLimitId = HashMap<Long, Money>(activeLimits.size)
            for ((window, windowLimits) in activeLimits.groupBy { windowByLimitId.getValue(it.id) }) {
                val from = window.start.startOfDayMillis(zone)
                val to = window.end.plusDays(1).startOfDayMillis(zone)
                val totalsByCat = windowLimits.map { it.categoryId }.distinct().flatMapBatched { chunk ->
                    dao.spentInBatch(chunk, from, to)
                }.associate { it.categoryId to Money(it.total) }
                windowLimits.forEach { limit ->
                    spentByLimitId[limit.id] = totalsByCat[limit.categoryId] ?: Money.ZERO
                }
            }
            limits.map { limit ->
                val window = windowByLimitId.getValue(limit.id)
                val isUpcoming = SpendLimitRules.isUpcoming(window, today)
                val spent = if (isUpcoming) Money.ZERO else (spentByLimitId[limit.id] ?: Money.ZERO)
                val level = if (isUpcoming) SpendLimitLevel.OK else SpendLimitRules.levelOf(spent, limit.amount)
                SpendLimitStatus(
                    limit = limit,
                    spent = spent,
                    window = window,
                    level = level,
                    isUpcoming = isUpcoming,
                )
            }
        }
    }

    override suspend fun get(id: Long): SpendLimit? = dao.row(id)?.toDomain()

    override suspend fun save(id: Long?, draft: SpendLimitDraft): Long = db.withTransaction {
        SpendLimitRules.validate(draft).throwIfPresent()
        val categoryId = draft.categoryId.orFailMsg(MsgKey.SPEND_LIMIT_CATEGORY_REQUIRED)
        requireMsg(dao.categoryKind(categoryId) == CategoryKind.EXPENSE.name, MsgKey.SPEND_LIMIT_CATEGORY_INVALID)
        val existing = id?.let { dao.find(it).orFailMsg(MsgKey.SPEND_LIMIT_NOT_FOUND) }
        // Indeks unik di database juga menjaga aturan ini, tetapi pesan yang jelas perlu dicek lebih dulu.
        val taken = dao.byCategory(categoryId)
        requireMsg(taken == null || taken.id == id, MsgKey.SPEND_LIMIT_CATEGORY_TAKEN)
        val entity = SpendLimitEntity(
            id = existing?.id ?: 0L,
            categoryId = categoryId,
            amount = draft.amount.minor,
            period = draft.period.name,
            createdAt = existing?.createdAt ?: clock.nowMillis(),
            anchorDay = if (draft.period == SpendLimitPeriod.CUSTOM_DATE) {
                draft.anchorDate?.dayOfMonth ?: draft.anchorDay
            } else {
                null
            },
            anchorEpochDay = if (draft.period.isCustom) draft.anchorDate?.toEpochDay() else null,
        )
        if (existing == null) {
            dao.insert(entity)
        } else {
            dao.update(entity)
            existing.id
        }
    }

    override suspend fun delete(id: Long) = db.withTransaction {
        dao.find(id).orFailMsg(MsgKey.SPEND_LIMIT_NOT_FOUND)
        dao.delete(id)
    }

    private fun SpendLimitRow.toDomain(): SpendLimit = SpendLimit(
        id = limit.id,
        categoryId = limit.categoryId,
        categoryName = categoryName,
        amount = Money(limit.amount),
        period = SpendLimitPeriod.valueOf(limit.period),
        categoryIconKey = categoryIconKey,
        categoryColorHex = categoryColorHex,
        anchorDay = limit.anchorDay,
        anchorDate = limit.anchorEpochDay?.let(LocalDate::ofEpochDay),
    )

    private companion object {
        const val TRANSACTIONS = "transactions"
        const val CATEGORIES = "categories"
        const val LIMITS = "spend_limits"
    }
}
