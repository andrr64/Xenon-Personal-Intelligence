package com.andreas.smartmoney.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Hutang yang dinonaktifkan pada proyeksi Masa depan di satu bulan. Hanya memengaruhi proyeksi, tidak mengubah hutangnya.
 * [month] disimpan sebagai yyyyMM, sama seperti plan_off_months.
 */
@Entity(
    tableName = "debt_off_months",
    primaryKeys = ["debtId", "month"],
    foreignKeys = [
        ForeignKey(
            entity = DebtEntity::class,
            parentColumns = ["id"],
            childColumns = ["debtId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class DebtOffMonthEntity(
    val debtId: Long,
    val month: Int,
)

@Dao
interface DebtOffMonthDao {
    @Query("SELECT * FROM debt_off_months")
    fun observeAll(): Flow<List<DebtOffMonthEntity>>

    @Query("SELECT * FROM debt_off_months")
    suspend fun all(): List<DebtOffMonthEntity>

    @Query("DELETE FROM debt_off_months")
    suspend fun deleteAll()

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: DebtOffMonthEntity)

    @Query("DELETE FROM debt_off_months WHERE debtId = :debtId AND month = :month")
    suspend fun delete(debtId: Long, month: Int)
}
