package com.andreas.smartmoney.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ExpensePlanDao {
    @Query("SELECT * FROM expense_plans ORDER BY startMonth ASC, id ASC")
    fun observeAll(): Flow<List<ExpensePlanEntity>>

    @Query("SELECT * FROM expense_plans ORDER BY id ASC")
    suspend fun all(): List<ExpensePlanEntity>

    @Query("SELECT * FROM expense_plans WHERE id = :id")
    suspend fun byId(id: Long): ExpensePlanEntity?

    @Insert
    suspend fun insert(entity: ExpensePlanEntity): Long

    @Update
    suspend fun update(entity: ExpensePlanEntity)

    @Query("DELETE FROM expense_plans WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM expense_plans")
    suspend fun deleteAll()
}

@Dao
interface PlanOffMonthDao {
    @Query("SELECT * FROM plan_off_months")
    fun observeAll(): Flow<List<PlanOffMonthEntity>>

    @Query("SELECT * FROM plan_off_months")
    suspend fun all(): List<PlanOffMonthEntity>

    @Query("SELECT * FROM plan_off_months WHERE kind = :kind AND planId = :planId")
    suspend fun forPlan(kind: String, planId: Long): List<PlanOffMonthEntity>

    @Insert
    suspend fun insertAll(entities: List<PlanOffMonthEntity>)

    @Query("DELETE FROM plan_off_months WHERE kind = :kind AND planId = :planId")
    suspend fun deleteFor(kind: String, planId: Long)

    @Query("DELETE FROM plan_off_months WHERE kind = :kind")
    suspend fun deleteKind(kind: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOne(entity: PlanOffMonthEntity)

    @Query("DELETE FROM plan_off_months WHERE kind = :kind AND planId = :planId AND month = :month")
    suspend fun deleteOne(kind: String, planId: Long, month: Int)
}
