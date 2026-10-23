package com.andreas.smartmoney.data.db

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** Baris impian beserta penanda ada foto. Isi fotonya tidak ikut dimuat, supaya daftar tetap ringan. */
data class GoalRow(
    @Embedded val goal: GoalEntity,
    val hasPhoto: Boolean,
)

/** Kolom penanda foto dihitung di SQL, lalu dipetakan ke [GoalRow]. */
@Dao
interface GoalDao {
    @Query(
        "SELECT g.*, EXISTS(SELECT 1 FROM goal_photos p WHERE p.goalId = g.id) AS hasPhoto FROM goals g " +
            "ORDER BY CASE g.priority WHEN 'PRIMARY' THEN 0 WHEN 'SECONDARY' THEN 1 ELSE 2 END, g.id ASC",
    )
    fun observeAll(): Flow<List<GoalRow>>

    @Query(
        "SELECT g.*, EXISTS(SELECT 1 FROM goal_photos p WHERE p.goalId = g.id) AS hasPhoto FROM goals g " +
            "WHERE g.id = :id",
    )
    suspend fun row(id: Long): GoalRow?

    @Query("SELECT * FROM goals WHERE id = :id")
    suspend fun find(id: Long): GoalEntity?

    @Insert
    suspend fun insert(entity: GoalEntity): Long

    @Update
    suspend fun update(entity: GoalEntity)

    @Query("DELETE FROM goals WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM goals ORDER BY id ASC")
    suspend fun all(): List<GoalEntity>

    @Query("DELETE FROM goals")
    suspend fun deleteAll()
}

@Dao
interface GoalPhotoDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: GoalPhotoEntity)

    @Query("SELECT data FROM goal_photos WHERE goalId = :goalId")
    suspend fun dataOf(goalId: Long): ByteArray?

    @Query("DELETE FROM goal_photos WHERE goalId = :goalId")
    suspend fun delete(goalId: Long)

    @Query("SELECT * FROM goal_photos")
    suspend fun all(): List<GoalPhotoEntity>

    @Query("DELETE FROM goal_photos")
    suspend fun deleteAll()
}
