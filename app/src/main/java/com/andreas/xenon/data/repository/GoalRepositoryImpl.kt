package com.andreas.xenon.data.repository

import androidx.room.withTransaction
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.UserMessageException
import com.andreas.xenon.core.result.userMsg
import com.andreas.xenon.core.time.AppClock
import com.andreas.xenon.core.time.toKey
import com.andreas.xenon.core.time.toYearMonth
import com.andreas.xenon.data.db.AppDatabase
import com.andreas.xenon.data.db.GoalEntity
import com.andreas.xenon.data.db.GoalPhotoEntity
import com.andreas.xenon.data.db.GoalRow
import com.andreas.xenon.domain.model.Goal
import com.andreas.xenon.domain.model.GoalDraft
import com.andreas.xenon.domain.model.GoalPhotoChange
import com.andreas.xenon.domain.model.GoalPriority
import com.andreas.xenon.domain.model.GoalTarget
import com.andreas.xenon.domain.repository.GoalRepository
import com.andreas.xenon.domain.usecase.GoalRules
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class GoalRepositoryImpl(private val db: AppDatabase, private val clock: AppClock) : GoalRepository {
    private val goals = db.goalDao()
    private val photos = db.goalPhotoDao()

    override fun observe(): Flow<List<Goal>> = goals.observeAll().map { rows -> rows.map { it.toDomain() } }

    override suspend fun get(id: Long): Goal? = goals.row(id)?.toDomain()

    override suspend fun photo(goalId: Long): ByteArray? = photos.dataOf(goalId)

    override suspend fun save(id: Long?, draft: GoalDraft): Long = db.withTransaction {
        GoalRules.validate(draft)?.let { throw UserMessageException(it) }
        val existing = id?.let { goals.find(it) ?: throw UserMessageException(userMsg(MsgKey.GOAL_NOT_FOUND)) }
        val entity = GoalEntity(
            id = existing?.id ?: 0L,
            title = draft.title.trim(),
            description = draft.description.trim(),
            amount = draft.price.minor,
            priority = draft.priority.name,
            targetMonth = (draft.target as? GoalTarget.Month)?.month?.toKey(),
            targetEpochDay = (draft.target as? GoalTarget.Day)?.date?.toEpochDay(),
            createdAt = existing?.createdAt ?: clock.nowMillis(),
        )
        val goalId = if (existing == null) {
            goals.insert(entity)
        } else {
            goals.update(entity)
            existing.id
        }
        when (val change = draft.photo) {
            GoalPhotoChange.Keep -> Unit
            GoalPhotoChange.Remove -> photos.delete(goalId)
            is GoalPhotoChange.Replace -> photos.upsert(
                GoalPhotoEntity(
                    goalId = goalId,
                    mimeType = JPEG_MIME,
                    sizeBytes = change.jpeg.size.toLong(),
                    data = change.jpeg,
                ),
            )
        }
        goalId
    }

    override suspend fun delete(id: Long) = db.withTransaction {
        goals.find(id) ?: throw UserMessageException(userMsg(MsgKey.GOAL_NOT_FOUND))
        photos.delete(id)
        goals.delete(id)
    }

    private fun GoalRow.toDomain(): Goal = Goal(
        id = goal.id,
        title = goal.title,
        description = goal.description,
        price = Money(goal.amount),
        priority = GoalPriority.valueOf(goal.priority),
        target = goal.targetMonth?.let { GoalTarget.Month(it.toYearMonth()) }
            ?: goal.targetEpochDay?.let { GoalTarget.Day(LocalDate.ofEpochDay(it)) }
            ?: GoalTarget.None,
        hasPhoto = hasPhoto,
    )

    private companion object {
        const val JPEG_MIME = "image/jpeg"
    }
}
