package com.andreas.xenon.data.repository

import androidx.room.withTransaction
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.UserMessageException
import com.andreas.xenon.core.result.userMsg
import com.andreas.xenon.core.time.AppClock
import com.andreas.xenon.core.time.Periods
import com.andreas.xenon.data.db.AppDatabase
import com.andreas.xenon.data.db.SpendLimitEntity
import com.andreas.xenon.data.db.SpendLimitRow
import com.andreas.xenon.domain.model.CategoryKind
import com.andreas.xenon.domain.model.SpendLimit
import com.andreas.xenon.domain.model.SpendLimitDraft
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
            val windowsByPeriod = limits.map { it.period }.distinct().associateWith { SpendLimitRules.windowOf(it, today) }
            val spentByLimitId = HashMap<Long, Money>(limits.size)
            for ((period, window) in windowsByPeriod) {
                val periodLimits = limits.filter { it.period == period }
                val from = window.start.atStartOfDay(zone).toInstant().toEpochMilli()
                val to = window.end.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                val totalsByCat = periodLimits.map { it.categoryId }.distinct().chunked(500).flatMap { chunk ->
                    dao.spentInBatch(chunk, from, to)
                }.associate { it.categoryId to Money(it.total) }
                periodLimits.forEach { limit ->
                    spentByLimitId[limit.id] = totalsByCat[limit.categoryId] ?: Money.ZERO
                }
            }
            limits.map { limit ->
                val spent = spentByLimitId[limit.id] ?: Money.ZERO
                val window = windowsByPeriod.getValue(limit.period)
                SpendLimitStatus(
                    limit = limit,
                    spent = spent,
                    window = window,
                    level = SpendLimitRules.levelOf(spent, limit.amount),
                )
            }
        }
    }

    override suspend fun get(id: Long): SpendLimit? = dao.row(id)?.toDomain()

    override suspend fun save(id: Long?, draft: SpendLimitDraft): Long = db.withTransaction {
        SpendLimitRules.validate(draft)?.let { throw UserMessageException(it) }
        val categoryId = draft.categoryId ?: throw UserMessageException(userMsg(MsgKey.SPEND_LIMIT_CATEGORY_REQUIRED))
        if (dao.categoryKind(categoryId) != CategoryKind.EXPENSE.name) {
            throw UserMessageException(userMsg(MsgKey.SPEND_LIMIT_CATEGORY_INVALID))
        }
        val existing = id?.let { dao.find(it) ?: throw UserMessageException(userMsg(MsgKey.SPEND_LIMIT_NOT_FOUND)) }
        // Indeks unik di database juga menjaga aturan ini, tetapi pesan yang jelas perlu dicek lebih dulu.
        val taken = dao.byCategory(categoryId)
        if (taken != null && taken.id != id) {
            throw UserMessageException(userMsg(MsgKey.SPEND_LIMIT_CATEGORY_TAKEN))
        }
        val entity = SpendLimitEntity(
            id = existing?.id ?: 0L,
            categoryId = categoryId,
            amount = draft.amount.minor,
            period = draft.period.name,
            createdAt = existing?.createdAt ?: clock.nowMillis(),
        )
        if (existing == null) {
            dao.insert(entity)
        } else {
            dao.update(entity)
            existing.id
        }
    }

    override suspend fun delete(id: Long) = db.withTransaction {
        dao.find(id) ?: throw UserMessageException(userMsg(MsgKey.SPEND_LIMIT_NOT_FOUND))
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
    )

    private companion object {
        const val TRANSACTIONS = "transactions"
        const val CATEGORIES = "categories"
        const val LIMITS = "spend_limits"
    }
}
