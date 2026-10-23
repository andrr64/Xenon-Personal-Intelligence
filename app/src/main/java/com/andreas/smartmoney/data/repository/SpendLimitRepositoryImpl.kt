package com.andreas.smartmoney.data.repository

import androidx.room.withTransaction
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.core.time.AppClock
import com.andreas.smartmoney.core.time.Periods
import com.andreas.smartmoney.data.db.AppDatabase
import com.andreas.smartmoney.data.db.SpendLimitEntity
import com.andreas.smartmoney.data.db.SpendLimitRow
import com.andreas.smartmoney.domain.model.CategoryKind
import com.andreas.smartmoney.domain.model.SpendLimit
import com.andreas.smartmoney.domain.model.SpendLimitDraft
import com.andreas.smartmoney.domain.model.SpendLimitPeriod
import com.andreas.smartmoney.domain.model.SpendLimitStatus
import com.andreas.smartmoney.domain.repository.SpendLimitRepository
import com.andreas.smartmoney.domain.usecase.SpendLimitRules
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
            rows.map { row ->
                val limit = row.toDomain()
                val window = SpendLimitRules.windowOf(limit.period, today)
                val spent = Money(
                    dao.spentIn(
                        categoryId = limit.categoryId,
                        from = window.start.atStartOfDay(zone).toInstant().toEpochMilli(),
                        to = window.end.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(),
                    ),
                )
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
    )

    private companion object {
        const val TRANSACTIONS = "transactions"
        const val CATEGORIES = "categories"
        const val LIMITS = "spend_limits"
    }
}
