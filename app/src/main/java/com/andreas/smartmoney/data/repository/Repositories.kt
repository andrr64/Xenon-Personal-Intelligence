package com.andreas.smartmoney.data.repository

import androidx.room.withTransaction
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.time.Periods
import com.andreas.smartmoney.data.db.AppDatabase
import com.andreas.smartmoney.data.db.CategoryEntity
import com.andreas.smartmoney.data.db.CategorySeeds
import com.andreas.smartmoney.data.db.StatDbRow
import com.andreas.smartmoney.data.db.TransactionEntity
import com.andreas.smartmoney.data.db.TransactionRow
import com.andreas.smartmoney.data.db.WalletBalanceRow
import com.andreas.smartmoney.data.db.WalletEntity
import com.andreas.smartmoney.domain.model.Category
import com.andreas.smartmoney.domain.model.CategoryKind
import com.andreas.smartmoney.domain.model.QuarterTotals
import com.andreas.smartmoney.domain.model.StatRow
import com.andreas.smartmoney.domain.model.TimeRange
import com.andreas.smartmoney.domain.model.TransactionDraft
import com.andreas.smartmoney.domain.model.TransactionItem
import com.andreas.smartmoney.domain.model.TransactionRecord
import com.andreas.smartmoney.domain.model.TxFilter
import com.andreas.smartmoney.domain.model.TxType
import com.andreas.smartmoney.domain.model.Wallet
import com.andreas.smartmoney.domain.model.WalletDraft
import com.andreas.smartmoney.domain.model.WalletType
import com.andreas.smartmoney.domain.model.WalletWithBalance
import com.andreas.smartmoney.domain.repository.CategoryRepository
import com.andreas.smartmoney.domain.repository.TransactionRepository
import com.andreas.smartmoney.domain.repository.WalletRepository
import com.andreas.smartmoney.domain.usecase.TransactionRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private const val MAX_NAME_LENGTH = 40

private fun validName(raw: String): String {
    val name = raw.trim()
    if (name.isEmpty()) throw UserMessageException("Nama tidak boleh kosong")
    if (name.length > MAX_NAME_LENGTH) throw UserMessageException("Nama maksimal $MAX_NAME_LENGTH karakter")
    return name
}

class WalletRepositoryImpl(private val db: AppDatabase) : WalletRepository {
    private val dao = db.walletDao()

    override fun observeWallets(): Flow<List<WalletWithBalance>> =
        dao.observeBalances().map { rows -> rows.map { it.toDomain() } }

    override fun observeWallet(id: Long): Flow<WalletWithBalance?> =
        observeWallets().map { list -> list.firstOrNull { it.wallet.id == id } }

    override fun observeNetWorth(): Flow<Money> =
        observeWallets().map { list ->
            Money.sum(list.filter { !it.wallet.isArchived }.map { it.balance })
        }

    override suspend fun wallets(): List<Wallet> = dao.all().map { it.toWallet() }

    override suspend fun create(draft: WalletDraft): Long =
        dao.insert(
            WalletEntity(
                name = validName(draft.name),
                type = draft.type.name,
                initialBalance = draft.initialBalance.minor,
                colorHex = draft.colorHex,
                createdAt = System.currentTimeMillis(),
            ),
        )

    override suspend fun update(id: Long, draft: WalletDraft) {
        val existing = dao.byId(id) ?: throw UserMessageException("Wallet tidak ditemukan")
        dao.update(
            existing.copy(
                name = validName(draft.name),
                type = draft.type.name,
                initialBalance = draft.initialBalance.minor,
                colorHex = draft.colorHex,
            ),
        )
    }

    override suspend fun archive(id: Long) {
        val existing = dao.byId(id) ?: throw UserMessageException("Wallet tidak ditemukan")
        val balance = dao.balanceOf(id)?.balance ?: 0L
        if (balance != 0L) throw UserMessageException("Saldo wallet harus Rp 0 sebelum diarsipkan")
        dao.update(existing.copy(isArchived = true))
    }
}

class CategoryRepositoryImpl(private val db: AppDatabase) : CategoryRepository {
    private val dao = db.categoryDao()

    override fun observe(kind: CategoryKind?): Flow<List<Category>> =
        dao.observeAll().map { list ->
            list.filter { kind == null || it.kind == kind.name }.map { it.toDomain() }
        }

    override suspend fun all(): List<Category> = dao.all().map { it.toDomain() }

    override suspend fun create(name: String, kind: CategoryKind, iconKey: String, colorHex: String?): Long {
        val clean = validName(name)
        if (dao.nameTakenCount(kind.name, clean, excludeId = 0L) > 0) {
            throw UserMessageException("Nama kategori sudah dipakai")
        }
        return dao.insert(
            CategoryEntity(
                name = clean,
                kind = kind.name,
                iconKey = iconKey,
                colorHex = colorHex,
                systemKey = null,
                sortOrder = CUSTOM_SORT_ORDER,
                createdAt = System.currentTimeMillis(),
            ),
        )
    }

    override suspend fun update(id: Long, name: String, iconKey: String, colorHex: String?) {
        val existing = dao.byId(id) ?: throw UserMessageException("Kategori tidak ditemukan")
        val clean = validName(name)
        if (dao.nameTakenCount(existing.kind, clean, excludeId = id) > 0) {
            throw UserMessageException("Nama kategori sudah dipakai")
        }
        dao.update(existing.copy(name = clean, iconKey = iconKey, colorHex = colorHex))
    }

    override suspend fun setArchived(id: Long, archived: Boolean) {
        dao.setArchived(id, archived)
    }

    override suspend fun usageCount(id: Long): Int = dao.usageCount(id)

    override suspend fun delete(id: Long, moveTransactionsTo: Long?) {
        val category = dao.byId(id) ?: throw UserMessageException("Kategori tidak ditemukan")
        if (category.systemKey != null) {
            throw UserMessageException("Kategori bawaan tidak bisa dihapus, arsipkan saja")
        }
        db.withTransaction {
            val used = dao.usageCount(id)
            if (used > 0) {
                val target = moveTransactionsTo
                    ?: throw UserMessageException("Pilih kategori tujuan untuk $used transaksi")
                val targetCategory = dao.byId(target) ?: throw UserMessageException("Kategori tujuan tidak ditemukan")
                if (targetCategory.kind != category.kind) {
                    throw UserMessageException("Kategori tujuan harus berjenis sama")
                }
                dao.moveTransactions(fromId = id, toId = target)
            }
            dao.delete(id)
        }
    }

    override suspend fun seedDefaults() {
        CategorySeeds.all.forEach { seed ->
            dao.insertIgnore(
                CategoryEntity(
                    name = seed.name,
                    kind = seed.kind,
                    iconKey = seed.iconKey,
                    colorHex = null,
                    systemKey = seed.systemKey,
                    sortOrder = seed.order,
                    createdAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    private companion object {
        const val CUSTOM_SORT_ORDER = 100
    }
}

class TransactionRepositoryImpl(private val db: AppDatabase) : TransactionRepository {
    private val dao = db.transactionDao()

    override fun observeRecent(limit: Int): Flow<List<TransactionItem>> =
        dao.observeRecent(limit).map { rows -> rows.map { it.toItem() } }

    override fun observeList(filter: TxFilter): Flow<List<TransactionItem>> =
        dao.observeFiltered(
            type = filter.type?.name,
            walletId = filter.walletId,
            from = filter.range.fromMillis,
            to = filter.range.toMillis,
        ).map { rows -> rows.map { it.toItem() } }

    override fun observeQuarterTotals(year: Int): Flow<QuarterTotals> {
        val b = Periods.quarterBoundaries(year, Periods.zone())
        return dao.observeQuarters(b[0], b[1], b[2], b[3], b[4]).map { row ->
            QuarterTotals(
                income = listOf(row.incomeQ1, row.incomeQ2, row.incomeQ3, row.incomeQ4).map { Money(it) },
                expense = listOf(row.expenseQ1, row.expenseQ2, row.expenseQ3, row.expenseQ4).map { Money(it) },
            )
        }
    }

    override fun observeYears(): Flow<List<Int>> =
        dao.observeEarliest().map { earliest ->
            val zone = Periods.zone()
            val current = Periods.currentYear(zone)
            val first = earliest?.let { Periods.yearOf(it, zone) } ?: current
            (current downTo minOf(first, current)).toList()
        }

    override fun observeStatRows(range: TimeRange): Flow<List<StatRow>> =
        dao.observeStatRows(range.fromMillis, range.toMillis).map { rows -> rows.map { it.toStat() } }

    override suspend fun get(id: Long): TransactionRecord? = dao.byId(id)?.toRecord()

    override suspend fun save(id: Long?, draft: TransactionDraft): Long {
        val now = System.currentTimeMillis()
        val clean = draft.copy(note = draft.note.trim())
        return db.withTransaction {
            val wallets = db.walletDao().all().associate { it.id to it.toWallet() }
            val categories = db.categoryDao().all().associate { entity ->
                entity.id to com.andreas.smartmoney.domain.model.Category(
                    id = entity.id,
                    name = entity.name,
                    kind = CategoryKind.valueOf(entity.kind),
                    iconKey = entity.iconKey,
                    colorHex = entity.colorHex,
                    systemKey = entity.systemKey,
                    isArchived = entity.isArchived,
                )
            }
            TransactionRules.validate(clean, wallets, categories)?.let { throw UserMessageException(it) }

            val createdAt = if (id == null) now else (dao.byId(id)?.createdAt ?: now)
            val entity = TransactionEntity(
                id = id ?: 0L,
                type = clean.type.name,
                amount = clean.amount.minor,
                walletId = clean.walletId,
                toWalletId = clean.toWalletId,
                categoryId = clean.categoryId,
                note = clean.note,
                occurredAt = clean.occurredAt,
                createdAt = createdAt,
                updatedAt = now,
            )
            if (id == null) {
                dao.insert(entity)
            } else {
                dao.update(entity)
                id
            }
        }
    }

    override suspend fun delete(id: Long): TransactionRecord = db.withTransaction {
        val entity = dao.byId(id) ?: throw UserMessageException("Transaksi tidak ditemukan")
        dao.delete(id)
        entity.toRecord()
    }

    override suspend fun restore(record: TransactionRecord) {
        dao.insert(
            TransactionEntity(
                id = record.id,
                type = record.type.name,
                amount = record.amount.minor,
                walletId = record.walletId,
                toWalletId = record.toWalletId,
                categoryId = record.categoryId,
                note = record.note,
                occurredAt = record.occurredAt,
                createdAt = record.createdAt,
                updatedAt = record.updatedAt,
            ),
        )
    }
}

private fun WalletBalanceRow.toDomain(): WalletWithBalance = WalletWithBalance(
    wallet = Wallet(
        id = id,
        name = name,
        type = WalletType.valueOf(type),
        colorHex = colorHex,
        isArchived = isArchived,
    ),
    balance = Money(balance),
)

private fun WalletEntity.toWallet(): Wallet = Wallet(
    id = id,
    name = name,
    type = WalletType.valueOf(type),
    colorHex = colorHex,
    isArchived = isArchived,
)

private fun CategoryEntity.toDomain(): Category = Category(
    id = id,
    name = name,
    kind = CategoryKind.valueOf(kind),
    iconKey = iconKey,
    colorHex = colorHex,
    systemKey = systemKey,
    isArchived = isArchived,
)

private fun TransactionEntity.toRecord(): TransactionRecord = TransactionRecord(
    id = id,
    type = TxType.valueOf(type),
    amount = Money(amount),
    walletId = walletId,
    toWalletId = toWalletId,
    categoryId = categoryId,
    note = note,
    occurredAt = occurredAt,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

private fun TransactionRow.toItem(): TransactionItem = TransactionItem(
    id = id,
    type = TxType.valueOf(type),
    amount = Money(amount),
    occurredAt = occurredAt,
    note = note,
    walletId = walletId,
    walletName = walletName,
    toWalletId = toWalletId,
    toWalletName = toWalletName,
    categoryId = categoryId,
    categoryName = categoryName,
    iconKey = iconKey,
    colorHex = colorHex,
)

private fun StatDbRow.toStat(): StatRow = StatRow(
    type = TxType.valueOf(type),
    amount = Money(amount),
    occurredAt = occurredAt,
    categoryId = categoryId,
    categoryName = categoryName,
    iconKey = iconKey,
    colorHex = colorHex,
)
