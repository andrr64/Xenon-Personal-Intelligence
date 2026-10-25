package com.andreas.smartmoney.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Pengurangan nominal satu item proyeksi Masa depan pada satu bulan (versi 11). Hanya memengaruhi proyeksi bulan itu.
 * [kind] berisi nama ForecastItemKind (DEBT, EXPENSE_PLAN, INCOME_PLAN). [itemId] tidak punya FK karena bisa merujuk
 * tiga tabel berbeda; baris dihapus bersama itemnya lewat MonthReductionDao.deleteFor. [month] disimpan sebagai yyyyMM.
 */
@Entity(tableName = "month_reductions", primaryKeys = ["kind", "itemId", "month"])
data class MonthReductionEntity(
    val kind: String,
    val itemId: Long,
    val month: Int,
    val amount: Long,
)

@Dao
interface MonthReductionDao {
    @Query("SELECT * FROM month_reductions")
    fun observeAll(): Flow<List<MonthReductionEntity>>

    @Query("SELECT * FROM month_reductions")
    suspend fun all(): List<MonthReductionEntity>

    @Query("DELETE FROM month_reductions")
    suspend fun deleteAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: MonthReductionEntity)

    @Query("DELETE FROM month_reductions WHERE kind = :kind AND itemId = :itemId AND month = :month")
    suspend fun delete(kind: String, itemId: Long, month: Int)

    /** Dipanggil saat item dihapus, supaya id yang dipakai ulang tidak mewarisi pengurangan lama. */
    @Query("DELETE FROM month_reductions WHERE kind = :kind AND itemId = :itemId")
    suspend fun deleteFor(kind: String, itemId: Long)
}
