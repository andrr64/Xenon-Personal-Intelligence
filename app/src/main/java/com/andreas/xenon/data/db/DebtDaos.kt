package com.andreas.xenon.data.db

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** Hutang beserta jumlah yang sudah dibayar sebagian (jumlah dari [DebtPaymentEntity]). */
data class DebtWithPaid(
    @Embedded val debt: DebtEntity,
    val paidAmount: Long,
)

/** Subkueri jumlah pembayaran per hutang, dipakai bersama oleh query yang butuh sisa. */
private const val PAID_SUM = "COALESCE((SELECT SUM(p.amount) FROM debt_payments p WHERE p.debtId = d.id), 0)"

@Dao
interface DebtDao {
    @Query("SELECT * FROM debts ORDER BY dueEpochDay ASC, id ASC")
    fun observeAll(): Flow<List<DebtEntity>>

    @Query("SELECT d.*, $PAID_SUM AS paidAmount FROM debts d ORDER BY d.dueEpochDay ASC, d.id ASC")
    fun observeAllWithPaid(): Flow<List<DebtWithPaid>>

    @Query("SELECT * FROM debts ORDER BY id ASC")
    suspend fun all(): List<DebtEntity>

    @Query("SELECT * FROM debts WHERE id = :id")
    suspend fun byId(id: Long): DebtEntity?

    @Query("SELECT d.*, $PAID_SUM AS paidAmount FROM debts d WHERE d.id = :id")
    suspend fun byIdWithPaid(id: Long): DebtWithPaid?

    @Query("SELECT * FROM debts WHERE planId = :planId ORDER BY installmentNo ASC")
    suspend fun byPlan(planId: Long): List<DebtEntity>

    @Query("SELECT d.*, $PAID_SUM AS paidAmount FROM debts d WHERE d.planId = :planId ORDER BY d.installmentNo ASC")
    suspend fun byPlanWithPaid(planId: Long): List<DebtWithPaid>

    /** Cicilan dari nomor [fromNo] sampai terakhir, untuk pembayaran yang melewati satu cicilan. */
    @Query("SELECT d.*, $PAID_SUM AS paidAmount FROM debts d WHERE d.planId = :planId AND d.installmentNo >= :fromNo ORDER BY d.installmentNo ASC")
    suspend fun installmentsFrom(planId: Long, fromNo: Int): List<DebtWithPaid>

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
interface DebtPaymentDao {
    @Query("SELECT * FROM debt_payments ORDER BY id ASC")
    suspend fun all(): List<DebtPaymentEntity>

    @Query("SELECT * FROM debt_payments WHERE debtId = :debtId ORDER BY paidAt ASC, id ASC")
    fun observeByDebt(debtId: Long): Flow<List<DebtPaymentEntity>>

    @Query("SELECT * FROM debt_payments WHERE debtId = :debtId ORDER BY paidAt ASC, id ASC")
    suspend fun byDebt(debtId: Long): List<DebtPaymentEntity>

    @Query("SELECT * FROM debt_payments WHERE batchId = :batchId")
    suspend fun byBatch(batchId: Long): List<DebtPaymentEntity>

    @Query("SELECT COUNT(*) FROM debt_payments WHERE debtId = :debtId")
    suspend fun countForDebt(debtId: Long): Int

    @Query("SELECT COUNT(*) FROM debt_payments WHERE debtId IN (SELECT id FROM debts WHERE planId = :planId)")
    suspend fun countForPlan(planId: Long): Int

    @Insert
    suspend fun insert(entity: DebtPaymentEntity): Long

    @Insert
    suspend fun insertAll(entities: List<DebtPaymentEntity>)

    @Query("DELETE FROM debt_payments WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM debt_payments WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM debt_payments")
    suspend fun deleteAll()
}

@Dao
interface DebtPaymentBatchDao {
    @Query("SELECT * FROM debt_payment_batches ORDER BY id ASC")
    suspend fun all(): List<DebtPaymentBatchEntity>

    @Query("SELECT * FROM debt_payment_batches WHERE id = :id")
    suspend fun byId(id: Long): DebtPaymentBatchEntity?

    @Insert
    suspend fun insert(entity: DebtPaymentBatchEntity): Long

    @Insert
    suspend fun insertAll(entities: List<DebtPaymentBatchEntity>)

    @Query("DELETE FROM debt_payment_batches WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM debt_payment_batches WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM debt_payment_batches")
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
