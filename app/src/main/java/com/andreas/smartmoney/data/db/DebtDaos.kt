package com.andreas.smartmoney.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DebtDao {
    @Query("SELECT * FROM debts ORDER BY dueEpochDay ASC, id ASC")
    fun observeAll(): Flow<List<DebtEntity>>

    @Query("SELECT * FROM debts ORDER BY id ASC")
    suspend fun all(): List<DebtEntity>

    @Query("SELECT * FROM debts WHERE id = :id")
    suspend fun byId(id: Long): DebtEntity?

    @Query("SELECT * FROM debts WHERE planId = :planId ORDER BY installmentNo ASC")
    suspend fun byPlan(planId: Long): List<DebtEntity>

    @Query("SELECT COUNT(*) FROM debts WHERE planId = :planId AND paidAt IS NOT NULL")
    suspend fun paidCountByPlan(planId: Long): Int

    @Insert
    suspend fun insert(entity: DebtEntity): Long

    @Insert
    suspend fun insertAll(entities: List<DebtEntity>)

    @Update
    suspend fun update(entity: DebtEntity)

    @Update
    suspend fun updateAll(entities: List<DebtEntity>)

    @Query("DELETE FROM debts WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM debts WHERE planId = :planId")
    suspend fun deleteByPlan(planId: Long)

    @Query("DELETE FROM debts")
    suspend fun deleteAll()
}

@Dao
interface DebtPlanDao {
    @Query("SELECT * FROM debt_plans ORDER BY id ASC")
    fun observeAll(): Flow<List<DebtPlanEntity>>

    @Query("SELECT * FROM debt_plans ORDER BY id ASC")
    suspend fun all(): List<DebtPlanEntity>

    @Query("SELECT * FROM debt_plans WHERE id = :id")
    suspend fun byId(id: Long): DebtPlanEntity?

    @Insert
    suspend fun insert(entity: DebtPlanEntity): Long

    @Update
    suspend fun update(entity: DebtPlanEntity)

    @Query("DELETE FROM debt_plans WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM debt_plans")
    suspend fun deleteAll()
}

@Dao
interface IncomePlanDao {
    @Query("SELECT * FROM income_plans ORDER BY startMonth ASC, id ASC")
    fun observeAll(): Flow<List<IncomePlanEntity>>

    @Query("SELECT * FROM income_plans ORDER BY id ASC")
    suspend fun all(): List<IncomePlanEntity>

    @Query("SELECT * FROM income_plans WHERE id = :id")
    suspend fun byId(id: Long): IncomePlanEntity?

    @Insert
    suspend fun insert(entity: IncomePlanEntity): Long

    @Update
    suspend fun update(entity: IncomePlanEntity)

    @Query("DELETE FROM income_plans WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM income_plans")
    suspend fun deleteAll()
}
