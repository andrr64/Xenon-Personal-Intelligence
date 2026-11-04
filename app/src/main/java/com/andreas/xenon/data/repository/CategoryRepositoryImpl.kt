package com.andreas.xenon.data.repository

import androidx.room.withTransaction
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.UserMessageException
import com.andreas.xenon.core.result.userMsg
import com.andreas.xenon.core.time.AppClock
import com.andreas.xenon.data.db.AppDatabase
import com.andreas.xenon.data.db.CategoryEntity
import com.andreas.xenon.data.db.CategorySeeds
import com.andreas.xenon.domain.model.Category
import com.andreas.xenon.domain.model.CategoryKind
import com.andreas.xenon.domain.repository.CategoryRepository
import com.andreas.xenon.domain.usecase.CategoryRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class CategoryRepositoryImpl(private val db: AppDatabase, private val clock: AppClock) : CategoryRepository {
    private val dao = db.categoryDao()

    override fun observe(kind: CategoryKind?): Flow<List<Category>> =
        dao.observeAll().map { list ->
            list.filter { kind == null || it.kind == kind.name }.map { it.toDomain() }
        }

    override suspend fun all(): List<Category> = dao.all().map { it.toDomain() }

    override suspend fun create(name: String, kind: CategoryKind, iconKey: String, colorHex: String?): Long {
        val clean = validName(name)
        if (dao.nameTakenCount(kind.name, clean, excludeId = 0L) > 0) {
            throw UserMessageException(userMsg(MsgKey.CATEGORY_NAME_TAKEN))
        }
        return dao.insert(
            CategoryEntity(
                name = clean,
                kind = kind.name,
                iconKey = iconKey,
                colorHex = colorHex,
                systemKey = null,
                sortOrder = CUSTOM_SORT_ORDER,
                createdAt = clock.nowMillis(),
            ),
        )
    }

    override suspend fun update(id: Long, name: String, iconKey: String, colorHex: String?) {
        val existing = dao.byId(id) ?: throw UserMessageException(userMsg(MsgKey.CATEGORY_NOT_FOUND))
        val clean = validName(name)
        if (dao.nameTakenCount(existing.kind, clean, excludeId = id) > 0) {
            throw UserMessageException(userMsg(MsgKey.CATEGORY_NAME_TAKEN))
        }
        dao.update(existing.copy(name = clean, iconKey = iconKey, colorHex = colorHex))
    }

    override suspend fun setArchived(id: Long, archived: Boolean) {
        dao.setArchived(id, archived)
    }

    override suspend fun usageCount(id: Long): Int = dao.usageCount(id)

    override suspend fun delete(id: Long, moveTransactionsTo: Long?) {
        val category = dao.byId(id)?.toDomain() ?: throw UserMessageException(userMsg(MsgKey.CATEGORY_NOT_FOUND))
        CategoryRules.deleteError(category)?.let { throw UserMessageException(it) }
        db.withTransaction {
            val used = dao.usageCount(id)
            if (used > 0) {
                val target = moveTransactionsTo
                    ?: throw UserMessageException(CategoryRules.transferRequiredError(used))
                val targetCategory = dao.byId(target)?.toDomain()
                    ?: throw UserMessageException(userMsg(MsgKey.CATEGORY_TARGET_NOT_FOUND))
                CategoryRules.transferError(category, targetCategory)?.let { throw UserMessageException(it) }
                dao.moveTransactions(fromId = id, toId = target)
                dao.moveTransactionCategories(fromId = id, toId = target)
            }
            dao.delete(id)
        }
    }

    override suspend fun seedDefaults(nameOf: (systemKey: String) -> String) {
        CategorySeeds.all.forEach { seed ->
            dao.insertIgnore(
                CategoryEntity(
                    name = nameOf(seed.systemKey),
                    kind = seed.kind,
                    iconKey = seed.iconKey,
                    colorHex = null,
                    systemKey = seed.systemKey,
                    sortOrder = seed.order,
                    createdAt = clock.nowMillis(),
                ),
            )
        }
    }

    private companion object {
        const val CUSTOM_SORT_ORDER = 100
    }
}

internal fun CategoryEntity.toDomain(): Category = Category(
    id = id,
    name = name,
    kind = CategoryKind.valueOf(kind),
    iconKey = iconKey,
    colorHex = colorHex,
    systemKey = systemKey,
    isArchived = isArchived,
)
