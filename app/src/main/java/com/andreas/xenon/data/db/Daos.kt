package com.andreas.xenon.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Kolom saldo per wallet: saldo awal + semua kaki transaksi (dokumen 02 §4). */
private const val BALANCE_COLUMNS = """
    w.id AS id, w.name AS name, w.type AS type, w.colorHex AS colorHex, w.isArchived AS isArchived,
    w.initialBalance + COALESCE((
        SELECT SUM(CASE
            WHEN t.type = 'INCOME' AND t.walletId = w.id THEN t.amount
            WHEN t.type = 'EXPENSE' AND t.walletId = w.id THEN -t.amount
            WHEN t.type = 'TRANSFER' AND t.walletId = w.id THEN -t.amount
            WHEN t.type = 'TRANSFER' AND t.toWalletId = w.id THEN t.amount
            ELSE 0 END)
        FROM transactions t
        WHERE t.walletId = w.id OR t.toWalletId = w.id), 0) AS balance
"""

private const val TX_COLUMNS = """
    t.id AS id, t.type AS type, t.amount AS amount, t.occurredAt AS occurredAt, t.note AS note,
    t.walletId AS walletId, w.name AS walletName, t.toWalletId AS toWalletId, tw.name AS toWalletName,
    t.categoryId AS categoryId, c.name AS categoryName, c.iconKey AS iconKey, c.colorHex AS colorHex,
    t.currency AS currency, t.originalAmount AS originalAmount
"""

private const val TX_FROM = """
    FROM transactions t
    JOIN wallets w ON w.id = t.walletId
    LEFT JOIN wallets tw ON tw.id = t.toWalletId
    LEFT JOIN categories c ON c.id = t.categoryId
"""

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallets ORDER BY isArchived ASC, id ASC")
    suspend fun all(): List<WalletEntity>

    @Query("SELECT * FROM wallets WHERE id = :id")
    suspend fun byId(id: Long): WalletEntity?

    @Query("SELECT * FROM wallets WHERE id IN (:ids)")
    suspend fun byIds(ids: List<Long>): List<WalletEntity>

    @Query("SELECT $BALANCE_COLUMNS FROM wallets w ORDER BY w.isArchived ASC, w.id ASC")
    fun observeBalances(): Flow<List<WalletBalanceRow>>

    @Query("SELECT $BALANCE_COLUMNS FROM wallets w WHERE w.id = :id")
    suspend fun balanceOf(id: Long): WalletBalanceRow?

    @Query("SELECT $BALANCE_COLUMNS FROM wallets w ORDER BY w.isArchived ASC, w.id ASC")
    suspend fun balances(): List<WalletBalanceRow>

    @Insert
    suspend fun insert(entity: WalletEntity): Long

    @Update
    suspend fun update(entity: WalletEntity)

    @Query("DELETE FROM wallets")
    suspend fun deleteAll()
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY isArchived ASC, sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY isArchived ASC, sortOrder ASC, id ASC")
    suspend fun all(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun byId(id: Long): CategoryEntity?

    @Query("SELECT * FROM categories WHERE id IN (:ids)")
    suspend fun byIds(ids: List<Long>): List<CategoryEntity>

    @Query("SELECT COUNT(*) FROM (SELECT id FROM transactions WHERE categoryId = :id UNION SELECT transactionId AS id FROM transaction_categories WHERE categoryId = :id)")
    suspend fun usageCount(id: Long): Int

    /** Nama unik per jenis, tanpa membedakan huruf besar-kecil (dokumen 02 §2.2). */
    @Query("SELECT COUNT(*) FROM categories WHERE kind = :kind AND lower(name) = lower(:name) AND id != :excludeId")
    suspend fun nameTakenCount(kind: String, name: String, excludeId: Long): Int

    @Insert
    suspend fun insert(entity: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entity: CategoryEntity): Long

    @Update
    suspend fun update(entity: CategoryEntity)

    @Query("UPDATE categories SET isArchived = :archived WHERE id = :id")
    suspend fun setArchived(id: Long, archived: Boolean)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE transactions SET categoryId = :toId WHERE categoryId = :fromId")
    suspend fun moveTransactions(fromId: Long, toId: Long)

    @Query("UPDATE transaction_categories SET categoryId = :toId WHERE categoryId = :fromId")
    suspend fun moveTransactionCategories(fromId: Long, toId: Long)

    @Query("SELECT * FROM categories WHERE systemKey = :key")
    suspend fun bySystemKey(key: String): CategoryEntity?

    @Query("SELECT * FROM categories WHERE kind = 'EXPENSE' AND isArchived = 0 ORDER BY sortOrder ASC, id ASC LIMIT 1")
    suspend fun firstActiveExpense(): CategoryEntity?

    @Query("DELETE FROM categories")
    suspend fun deleteAll()
}

@Dao
interface TransactionDao {
    @Query("SELECT $TX_COLUMNS $TX_FROM ORDER BY t.occurredAt DESC, t.id DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<TransactionRow>>

    @Query(
        """
        SELECT $TX_COLUMNS $TX_FROM
        WHERE t.occurredAt >= :from AND t.occurredAt < :to
          AND (:type IS NULL OR t.type = :type)
          AND (:walletId IS NULL OR t.walletId = :walletId OR t.toWalletId = :walletId)
        ORDER BY t.occurredAt DESC, t.id DESC
        """,
    )
    fun observeFiltered(type: String?, walletId: Long?, from: Long, to: Long): Flow<List<TransactionRow>>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun byId(id: Long): TransactionEntity?

    @Query("SELECT MIN(occurredAt) FROM transactions")
    fun observeEarliest(): Flow<Long?>

    @Query(QUARTER_SQL)
    fun observeQuarters(b0: Long, b1: Long, b2: Long, b3: Long, b4: Long): Flow<QuarterRow>

    @Query(
        """
        SELECT t.type AS type, 
               COALESCE(tc.amount, t.amount) AS amount, 
               t.occurredAt AS occurredAt, 
               COALESCE(tc.categoryId, t.categoryId) AS categoryId,
               c.name AS categoryName, 
               c.iconKey AS iconKey, 
               c.colorHex AS colorHex
        FROM transactions t
        LEFT JOIN transaction_categories tc ON tc.transactionId = t.id
        LEFT JOIN categories c ON c.id = COALESCE(tc.categoryId, t.categoryId)
        WHERE t.occurredAt >= :from AND t.occurredAt < :to
        """,
    )
    fun observeStatRows(from: Long, to: Long): Flow<List<StatDbRow>>

    @Query("SELECT COUNT(*) FROM debt_payments WHERE transactionId = :id")
    suspend fun linkedDebtCount(id: Long): Int

    @Insert
    suspend fun insert(entity: TransactionEntity): Long

    @Update
    suspend fun update(entity: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM transactions WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("SELECT COUNT(*) FROM transactions WHERE walletId = :walletId OR toWalletId = :walletId")
    suspend fun countForWallet(walletId: Long): Int

    @Query("SELECT * FROM transactions ORDER BY id ASC")
    suspend fun all(): List<TransactionEntity>

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()

    @Insert
    suspend fun insertCategorySplits(splits: List<TransactionCategoryEntity>)

    @Query("DELETE FROM transaction_categories WHERE transactionId = :transactionId")
    suspend fun deleteCategorySplits(transactionId: Long)

    @Query("SELECT * FROM transaction_categories WHERE transactionId = :transactionId ORDER BY id ASC")
    suspend fun categorySplits(transactionId: Long): List<TransactionCategoryEntity>

    @Query("SELECT * FROM transaction_categories ORDER BY id ASC")
    suspend fun allCategorySplits(): List<TransactionCategoryEntity>

    @Query("DELETE FROM transaction_categories")
    suspend fun deleteAllCategorySplits()
}

@Dao
interface AiDao {
    @Query("SELECT * FROM ai_credentials WHERE provider = :provider ORDER BY priority ASC, id ASC")
    fun observeByProvider(provider: String): Flow<List<AiCredentialEntity>>

    @Query("SELECT * FROM ai_credentials WHERE provider = :provider ORDER BY priority ASC, id ASC")
    suspend fun byProvider(provider: String): List<AiCredentialEntity>

    @Query("SELECT * FROM ai_credentials WHERE id = :id")
    suspend fun byId(id: Long): AiCredentialEntity?

    @Query("SELECT MAX(priority) FROM ai_credentials WHERE provider = :provider")
    suspend fun maxPriority(provider: String): Int?

    @Query("SELECT * FROM ai_credentials ORDER BY provider ASC, priority ASC, id ASC")
    suspend fun allCredentials(): List<AiCredentialEntity>

    @Insert
    suspend fun insert(entity: AiCredentialEntity): Long

    @Update
    suspend fun update(entity: AiCredentialEntity)

    @Query("DELETE FROM ai_credentials WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM ai_provider_configs WHERE provider = :provider")
    fun observeConfig(provider: String): Flow<AiProviderConfigEntity?>

    @Query("SELECT * FROM ai_provider_configs WHERE provider = :provider")
    suspend fun config(provider: String): AiProviderConfigEntity?

    @Upsert
    suspend fun upsertConfig(entity: AiProviderConfigEntity)
}

data class WalletBalanceRow(
    val id: Long,
    val name: String,
    val type: String,
    val colorHex: String?,
    val isArchived: Boolean,
    val balance: Long,
)

data class TransactionRow(
    val id: Long,
    val type: String,
    val amount: Long,
    val occurredAt: Long,
    val note: String,
    val walletId: Long,
    val walletName: String,
    val toWalletId: Long?,
    val toWalletName: String?,
    val categoryId: Long?,
    val categoryName: String?,
    val iconKey: String?,
    val colorHex: String?,
    val currency: String = "IDR",
    val originalAmount: Long? = null,
)

data class QuarterRow(
    val incomeQ1: Long,
    val incomeQ2: Long,
    val incomeQ3: Long,
    val incomeQ4: Long,
    val expenseQ1: Long,
    val expenseQ2: Long,
    val expenseQ3: Long,
    val expenseQ4: Long,
)

data class StatDbRow(
    val type: String,
    val amount: Long,
    val occurredAt: Long,
    val categoryId: Long?,
    val categoryName: String?,
    val iconKey: String?,
    val colorHex: String?,
)

/** Pemasukan dan pengeluaran per kuartal dalam satu query (dokumen 02 §5.1). */
private const val QUARTER_SQL = """
    SELECT
        COALESCE(SUM(CASE WHEN type = 'INCOME'  AND occurredAt >= :b0 AND occurredAt < :b1 THEN amount END), 0) AS incomeQ1,
        COALESCE(SUM(CASE WHEN type = 'INCOME'  AND occurredAt >= :b1 AND occurredAt < :b2 THEN amount END), 0) AS incomeQ2,
        COALESCE(SUM(CASE WHEN type = 'INCOME'  AND occurredAt >= :b2 AND occurredAt < :b3 THEN amount END), 0) AS incomeQ3,
        COALESCE(SUM(CASE WHEN type = 'INCOME'  AND occurredAt >= :b3 AND occurredAt < :b4 THEN amount END), 0) AS incomeQ4,
        COALESCE(SUM(CASE WHEN type = 'EXPENSE' AND occurredAt >= :b0 AND occurredAt < :b1 THEN amount END), 0) AS expenseQ1,
        COALESCE(SUM(CASE WHEN type = 'EXPENSE' AND occurredAt >= :b1 AND occurredAt < :b2 THEN amount END), 0) AS expenseQ2,
        COALESCE(SUM(CASE WHEN type = 'EXPENSE' AND occurredAt >= :b2 AND occurredAt < :b3 THEN amount END), 0) AS expenseQ3,
        COALESCE(SUM(CASE WHEN type = 'EXPENSE' AND occurredAt >= :b3 AND occurredAt < :b4 THEN amount END), 0) AS expenseQ4
    FROM transactions
    WHERE occurredAt >= :b0 AND occurredAt < :b4
"""
