package com.andreas.xenon.data.db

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

/**
 * Isi lampiran (BLOB) tidak pernah dibaca dengan SELECT biasa. Baris di atas sekitar 2 MB tidak muat di CursorWindow
 * Android dan gagal dengan SQLiteBlobTooBigException. Isi dibaca per potongan lewat [chunk] (lihat [readBytes]).
 */
@Dao
interface TransactionAttachmentDao {
    @Query(
        "SELECT id, transactionId, fileName, mimeType, sizeBytes, createdAt FROM transaction_attachments " +
            "WHERE transactionId = :transactionId ORDER BY id ASC",
    )
    fun observeMeta(transactionId: Long): Flow<List<AttachmentMetaRow>>

    /** Metadata satu transaksi, tanpa BLOB. */
    @Query(
        "SELECT id, transactionId, fileName, mimeType, sizeBytes, createdAt FROM transaction_attachments " +
            "WHERE transactionId = :transactionId ORDER BY id ASC",
    )
    suspend fun metaOfTransaction(transactionId: Long): List<AttachmentMetaRow>

    /** Metadata semua lampiran, tanpa BLOB. */
    @Query("SELECT id, transactionId, fileName, mimeType, sizeBytes, createdAt FROM transaction_attachments ORDER BY id ASC")
    suspend fun allMeta(): List<AttachmentMetaRow>

    @Query("SELECT id, transactionId, fileName, mimeType, sizeBytes, createdAt FROM transaction_attachments WHERE id = :id")
    suspend fun metaById(id: Long): AttachmentMetaRow?

    /** Hanya id, tanpa BLOB. Dipakai saat transaksi disimpan, supaya isi berkas tidak dimuat ke memori. */
    @Query("SELECT id FROM transaction_attachments WHERE transactionId = :transactionId ORDER BY id ASC")
    suspend fun idsOfTransaction(transactionId: Long): List<Long>

    /** Total ukuran lampiran mentah. Dipakai untuk menolak cadangan yang pasti terlalu besar sebelum BLOB dimuat. */
    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM transaction_attachments")
    suspend fun totalBytes(): Long

    /** Potongan isi berkas mulai dari [from] (dihitung dari 1, seperti substr di SQLite) sepanjang [length] byte. */
    @Query("SELECT substr(data, :from, :length) FROM transaction_attachments WHERE id = :id")
    suspend fun chunk(id: Long, from: Int, length: Int): ByteArray?

    @Insert
    suspend fun insert(entity: TransactionAttachmentEntity): Long

    @Query("DELETE FROM transaction_attachments WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM transaction_attachments WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM transaction_attachments")
    suspend fun deleteAll()
}

/** Ukuran satu potongan baca. Di bawah batas CursorWindow (2 MB) dengan ruang untuk overhead baris. */
private const val READ_CHUNK_BYTES = 1 shl 20

/**
 * Membaca seluruh isi lampiran [id] yang berukuran [size] byte, potongan demi potongan. Tiap potongan dibaca
 * terpisah, jadi berkas sebesar apa pun tidak melewati batas baris di CursorWindow.
 */
internal suspend fun TransactionAttachmentDao.readBytes(id: Long, size: Long): ByteArray {
    val out = ByteArray(size.toInt())
    var offset = 0
    while (offset < out.size) {
        val length = minOf(READ_CHUNK_BYTES, out.size - offset)
        val part = chunk(id, offset + 1, length)
        // Isi yang kurang dari ukuran tercatat berarti baris rusak. Lebih baik gagal daripada menyimpan berkas terpotong.
        check(part != null && part.size == length) { "Isi lampiran $id tidak lengkap" }
        part.copyInto(out, destinationOffset = offset)
        offset += length
    }
    return out
}
