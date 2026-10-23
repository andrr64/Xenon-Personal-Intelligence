package com.andreas.smartmoney.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

/**
 * Cache kurs harian. [date] adalah tanggal transaksi yang diminta (ISO yyyy-MM-dd), [sourceDate] adalah tanggal kurs yang
 * benar-benar dipakai penyedia. Kurs disimpan sebagai teks supaya presisinya tidak hilang.
 */
@Entity(tableName = "exchange_rates", primaryKeys = ["currency", "date"])
data class ExchangeRateEntity(
    val currency: String,
    val date: String,
    val idrPerUnit: String,
    val sourceDate: String,
    val source: String,
)

@Dao
interface ExchangeRateDao {
    @Query("SELECT * FROM exchange_rates WHERE currency = :currency AND date = :date")
    suspend fun find(currency: String, date: String): ExchangeRateEntity?

    /** Kurs terakhir sebelum atau pada [date], dipakai bila penyedia tidak bisa dihubungi. */
    @Query("SELECT * FROM exchange_rates WHERE currency = :currency AND date <= :date ORDER BY date DESC LIMIT 1")
    suspend fun nearestBefore(currency: String, date: String): ExchangeRateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ExchangeRateEntity)
}
