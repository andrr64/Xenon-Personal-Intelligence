package com.andreas.smartmoney.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Metadata lampiran tanpa isi file, supaya daftar tidak memuat ulang data besar. */
data class AttachmentMetaRow(
    val id: Long,
    val transactionId: Long,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val createdAt: Long,
)

@Dao
interface TransactionAttachmentDao {
    @Query(
        "SELECT id, transactionId, fileName, mimeType, sizeBytes, createdAt FROM transaction_attachments " +
            "WHERE transactionId = :transactionId ORDER BY id ASC",
    )
    fun observeMeta(transactionId: Long): Flow<List<AttachmentMetaRow>>

    @Query("SELECT * FROM transaction_attachments WHERE transactionId = :transactionId ORDER BY id ASC")
    suspend fun ofTransaction(transactionId: Long): List<TransactionAttachmentEntity>

    @Query("SELECT * FROM transaction_attachments WHERE id = :id")
    suspend fun byId(id: Long): TransactionAttachmentEntity?

    @Query("SELECT * FROM transaction_attachments ORDER BY id ASC")
    suspend fun all(): List<TransactionAttachmentEntity>

    @Insert
    suspend fun insert(entity: TransactionAttachmentEntity): Long

    @Query("DELETE FROM transaction_attachments WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM transaction_attachments")
    suspend fun deleteAll()
}
