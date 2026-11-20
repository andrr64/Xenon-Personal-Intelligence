package com.andreas.xenon.data.db

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** Baris batas beserta nama kategorinya. */
data class SpendLimitRow(
    @Embedded val limit: SpendLimitEntity,
    val categoryName: String,
    val categoryIconKey: String? = null,
    val categoryColorHex: String? = null,
)

data class CategorySpentRow(
    val categoryId: Long,
    val total: Long,
)

@Dao
interface SpendLimitDao {
    @Query(
        "SELECT l.*, c.name AS categoryName, c.iconKey AS categoryIconKey, c.colorHex AS categoryColorHex FROM spend_limits l " +
            "JOIN categories c ON c.id = l.categoryId ORDER BY l.id ASC",
    )
    fun observeAll(): Flow<List<SpendLimitRow>>

    @Query(
        "SELECT l.*, c.name AS categoryName, c.iconKey AS categoryIconKey, c.colorHex AS categoryColorHex FROM spend_limits l " +
            "JOIN categories c ON c.id = l.categoryId WHERE l.id = :id",
    )
    suspend fun row(id: Long): SpendLimitRow?

    @Query("SELECT * FROM spend_limits WHERE id = :id")
    suspend fun find(id: Long): SpendLimitEntity?

    @Query("SELECT * FROM spend_limits WHERE categoryId = :categoryId")
    suspend fun byCategory(categoryId: Long): SpendLimitEntity?

    @Query("SELECT kind FROM categories WHERE id = :categoryId")
    suspend fun categoryKind(categoryId: Long): String?

    /**
     * Total pengeluaran satu kategori dalam rentang [from] sampai [to] (milidetik, [to] tidak ikut). Membaca tabel
     * transactions, jadi grup ini ikut terpicu ulang saat transaksi berubah.
     */
    @Query(
        "SELECT COALESCE(SUM(tc.amount), 0) FROM transaction_categories tc " +
            "JOIN transactions t ON t.id = tc.transactionId " +
            "WHERE t.type = 'EXPENSE' AND tc.categoryId = :categoryId AND t.occurredAt >= :from AND t.occurredAt < :to",
    )
    suspend fun spentIn(categoryId: Long, from: Long, to: Long): Long

    @Query(
        "SELECT tc.categoryId AS categoryId, COALESCE(SUM(tc.amount), 0) AS total FROM transaction_categories tc " +
            "JOIN transactions t ON t.id = tc.transactionId " +
            "WHERE t.type = 'EXPENSE' AND tc.categoryId IN (:categoryIds) AND t.occurredAt >= :from AND t.occurredAt < :to " +
            "GROUP BY tc.categoryId",
    )
    suspend fun spentInBatch(categoryIds: List<Long>, from: Long, to: Long): List<CategorySpentRow>

    @Insert
    suspend fun insert(entity: SpendLimitEntity): Long

    @Update
    suspend fun update(entity: SpendLimitEntity)

    @Query("DELETE FROM spend_limits WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM spend_limits ORDER BY id ASC")
    suspend fun all(): List<SpendLimitEntity>

    @Query("DELETE FROM spend_limits")
    suspend fun deleteAll()
}
