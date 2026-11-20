package com.andreas.xenon.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RecurringDao {
    @Query("SELECT * FROM recurring_rules ORDER BY title COLLATE NOCASE ASC, id ASC")
    fun observeAll(): Flow<List<RecurringRuleEntity>>

    @Query("SELECT * FROM recurring_rules ORDER BY id ASC")
    suspend fun all(): List<RecurringRuleEntity>

    @Query("SELECT * FROM recurring_rules WHERE id = :id")
    suspend fun byId(id: Long): RecurringRuleEntity?

    @Insert
    suspend fun insertRule(entity: RecurringRuleEntity): Long

    @Update
    suspend fun updateRule(entity: RecurringRuleEntity)

    @Query("DELETE FROM recurring_rules WHERE id = :id")
    suspend fun deleteRule(id: Long)

    @Query("SELECT EXISTS(SELECT 1 FROM recurring_postings WHERE ruleId = :ruleId AND period = :period)")
    suspend fun hasPosting(ruleId: Long, period: Int): Boolean

    @Query("SELECT ruleId, period FROM recurring_postings")
    fun observePostedKeys(): Flow<List<RecurringPostedKey>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPosting(entity: RecurringPostingEntity): Long

    @Query("SELECT * FROM recurring_postings ORDER BY id ASC")
    suspend fun allPostings(): List<RecurringPostingEntity>

    @Query("DELETE FROM recurring_rules")
    suspend fun deleteAllRules()

    @Query("DELETE FROM recurring_postings")
    suspend fun deleteAllPostings()
}

/** Pasangan aturan dan periode yang sudah dicatat. */
data class RecurringPostedKey(val ruleId: Long, val period: Int)
