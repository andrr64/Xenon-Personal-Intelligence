package com.andreas.smartmoney.spike

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase

/** Spike M0: satu tabel dan satu DAO untuk membuktikan Room + SQLCipher. */
@Entity(tableName = "spike_secret")
data class SpikeSecret(
    @PrimaryKey val id: Long,
    val label: String,
)

@Dao
interface SpikeDao {
    @Insert
    suspend fun insert(row: SpikeSecret)

    @Query("SELECT label FROM spike_secret WHERE id = :id")
    suspend fun labelOf(id: Long): String?
}

@Database(entities = [SpikeSecret::class], version = 1, exportSchema = false)
abstract class SpikeDatabase : RoomDatabase() {
    abstract fun dao(): SpikeDao
}
