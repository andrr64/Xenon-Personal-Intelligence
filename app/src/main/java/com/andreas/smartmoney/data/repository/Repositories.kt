package com.andreas.smartmoney.data.repository

import androidx.room.withTransaction
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.core.time.AppClock
import com.andreas.smartmoney.core.time.Periods
import com.andreas.smartmoney.core.time.TimeRange
import com.andreas.smartmoney.data.db.AppDatabase
import com.andreas.smartmoney.data.db.CategoryEntity
import com.andreas.smartmoney.data.db.CategorySeeds
import com.andreas.smartmoney.data.db.StatDbRow
import com.andreas.smartmoney.data.db.TransactionAttachmentEntity
import com.andreas.smartmoney.data.db.TransactionEntity
import com.andreas.smartmoney.data.db.TransactionRow
import com.andreas.smartmoney.data.db.WalletBalanceRow
import com.andreas.smartmoney.data.db.WalletEntity
import com.andreas.smartmoney.domain.model.AttachmentFile
import com.andreas.smartmoney.domain.model.Category
import com.andreas.smartmoney.domain.model.CategoryKind
import com.andreas.smartmoney.domain.model.ExpenseSample
import com.andreas.smartmoney.domain.model.QuarterTotals
import com.andreas.smartmoney.domain.model.StatRow
import com.andreas.smartmoney.domain.model.TransactionAttachment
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
import com.andreas.smartmoney.domain.usecase.CategoryRules
import com.andreas.smartmoney.domain.usecase.NameRules
import com.andreas.smartmoney.domain.usecase.TransactionRules
import com.andreas.smartmoney.domain.usecase.WalletRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.YearMonth

/**
 * Repository hanya menerjemahkan antara Room dan domain. Aturan bisnis (validasi, saldo, kategori)
 * ada di domain/usecase; di sini hanya dipanggil dan galatnya dilempar sebagai pesan pengguna.
 */
/** Tipe untuk lampiran yang tidak memberi tipe. Berkas tetap bisa disimpan dan dibuka sebagai data biner. */
private const val DEFAULT_MIME = "application/octet-stream"

private fun validName(raw: String): String {
    val name = raw.trim()
    NameRules.error(name)?.let { throw UserMessageException(it) }
    return name
}

class WalletRepositoryImpl(private val db: AppDatabase, private val clock: AppClock) : WalletRepository {
    private val dao = db.walletDao()

    override fun observeWallets(): Flow<List<WalletWithBalance>> =
        dao.observeBalances().map { rows -> rows.map { it.toDomain() } }

    override fun observeWallet(id: Long): Flow<WalletWithBalance?> =
        observeWallets().map { list -> list.firstOrNull { it.wallet.id == id } }

    override fun observeNetWorth(): Flow<Money> = observeWallets().map { WalletRules.netWorth(it) }

    override suspend fun wallets(): List<Wallet> = dao.all().map { it.toWallet() }

    override suspend fun create(draft: WalletDraft): Long =
        dao.insert(
            WalletEntity(
                name = validName(draft.name),
                type = draft.type.name,
                initialBalance = draft.initialBalance.minor,
                colorHex = draft.colorHex,
                createdAt = clock.nowMillis(),
            ),
        )

    override suspend fun update(id: Long, draft: WalletDraft) {
        val existing = dao.byId(id) ?: throw UserMessageException(userMsg(MsgKey.WALLET_NOT_FOUND))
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
        val existing = dao.byId(id) ?: throw UserMessageException(userMsg(MsgKey.WALLET_NOT_FOUND))
        val balance = Money(dao.balanceOf(id)?.balance ?: 0L)
        WalletRules.archiveError(balance)?.let { throw UserMessageException(it) }
        dao.update(existing.copy(isArchived = true))
    }
}

class CategoryRepositoryImpl(private val db: AppDatabase, private val clock: AppClock) : CategoryRepository {
    private val dao = db.categoryDao()

    override fun observe(kind: CategoryKind?): Flow<List<Category>> =
        dao.observeAll().map { list ->
            list.filter { kind == null || it.kind == kind.name }.map { it.toDomain() }
        }

    override suspend fun all(): List<Category> = dao.all().map { it.toDomain() }

    override suspend fun create(name: String, kind: CategoryKind, iconKey: String, colorHex: String?): Long {
        val clean = validName(name)
        if (dao.nameTakenCount(kind.name, clean, excludeId = 0L) > 0) {
            throw UserMessageException(userMsg(MsgKey.CATEGORY_NAME_TAKEN))
        }
        return dao.insert(
            CategoryEntity(
                name = clean,
                kind = kind.name,
                iconKey = iconKey,
                colorHex = colorHex,
                systemKey = null,
                sortOrder = CUSTOM_SORT_ORDER,
                createdAt = clock.nowMillis(),
            ),
        )
    }

    override suspend fun update(id: Long, name: String, iconKey: String, colorHex: String?) {
        val existing = dao.byId(id) ?: throw UserMessageException(userMsg(MsgKey.CATEGORY_NOT_FOUND))
        val clean = validName(name)
        if (dao.nameTakenCount(existing.kind, clean, excludeId = id) > 0) {
            throw UserMessageException(userMsg(MsgKey.CATEGORY_NAME_TAKEN))
        }
        dao.update(existing.copy(name = clean, iconKey = iconKey, colorHex = colorHex))
    }

    override suspend fun setArchived(id: Long, archived: Boolean) {
        dao.setArchived(id, archived)
    }

    override suspend fun usageCount(id: Long): Int = dao.usageCount(id)

    override suspend fun delete(id: Long, moveTransactionsTo: Long?) {
        val category = dao.byId(id)?.toDomain() ?: throw UserMessageException(userMsg(MsgKey.CATEGORY_NOT_FOUND))
        CategoryRules.deleteError(category)?.let { throw UserMessageException(it) }
        db.withTransaction {
            val used = dao.usageCount(id)
            if (used > 0) {
                val target = moveTransactionsTo
                    ?: throw UserMessageException(CategoryRules.transferRequiredError(used))
                val targetCategory = dao.byId(target)?.toDomain()
                    ?: throw UserMessageException(userMsg(MsgKey.CATEGORY_TARGET_NOT_FOUND))
                CategoryRules.transferError(category, targetCategory)?.let { throw UserMessageException(it) }
                dao.moveTransactions(fromId = id, toId = target)
            }
            dao.delete(id)
        }
    }

    override suspend fun seedDefaults(nameOf: (systemKey: String) -> String) {
        CategorySeeds.all.forEach { seed ->
            dao.insertIgnore(
                CategoryEntity(
                    name = nameOf(seed.systemKey),
                    kind = seed.kind,
                    iconKey = seed.iconKey,
                    colorHex = null,
                    systemKey = seed.systemKey,
                    sortOrder = seed.order,
                    createdAt = clock.nowMillis(),
                ),
            )
        }
    }

    private companion object {
        const val CUSTOM_SORT_ORDER = 100
    }
}

class TransactionRepositoryImpl(private val db: AppDatabase, private val clock: AppClock) : TransactionRepository {
    private val dao = db.transactionDao()
    private val attachments = db.transactionAttachmentDao()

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
            val current = clock.currentYear(zone)
            val first = earliest?.let { Periods.yearOf(it, zone) } ?: current
            (current downTo minOf(first, current)).toList()
        }

    override fun observeStatRows(range: TimeRange): Flow<List<StatRow>> =
        dao.observeStatRows(range.fromMillis, range.toMillis).map { rows -> rows.map { it.toStat() } }

    override fun observeExpenseSamples(since: YearMonth, until: YearMonth): Flow<List<ExpenseSample>> {
        val zone = Periods.zone()
        val from = since.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val to = until.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return dao.observeExpenseRows(from, to).map { rows ->
            rows.map {
                ExpenseSample(
                    month = YearMonth.from(Instant.ofEpochMilli(it.occurredAt).atZone(zone)),
                    amount = Money(it.amount),
                    categoryId = it.categoryId,
                    categoryName = it.categoryName,
                )
            }
        }
    }

    override fun observeFirstTransactionMonth(): Flow<YearMonth?> {
        val zone = Periods.zone()
        return dao.observeEarliest().map { millis ->
            millis?.let { YearMonth.from(Instant.ofEpochMilli(it).atZone(zone)) }
        }
    }

    override suspend fun get(id: Long): TransactionRecord? = dao.byId(id)?.toRecord()

    override suspend fun save(id: Long?, draft: TransactionDraft): Long {
        val now = clock.nowMillis()
        val clean = draft.copy(note = draft.note.trim())
        return db.withTransaction {
            val wallets = db.walletDao().all().associate { it.id to it.toWallet() }
            val categories = db.categoryDao().all().associate { it.id to it.toDomain() }
            TransactionRules.validate(clean, wallets, categories)?.let { throw UserMessageException(it) }
            if (id != null && db.transactionDao().linkedDebtCount(id) > 0) {
                throw UserMessageException(userMsg(MsgKey.DEBT_TX_LINKED))
            }
            val existing = if (id == null) emptyList() else attachments.ofTransaction(id)
            TransactionRules.validateAttachments(clean, existing.map { it.id })?.let { throw UserMessageException(it) }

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
            val txId = if (id == null) {
                dao.insert(entity)
            } else {
                dao.update(entity)
                id
            }
            existing.filter { it.id in clean.removedAttachmentIds }.forEach { attachments.delete(it.id) }
            clean.newAttachments.forEach { file ->
                attachments.insert(
                    TransactionAttachmentEntity(
                        transactionId = txId,
                        fileName = TransactionRules.cleanAttachmentName(file),
                        mimeType = file.mimeType.ifBlank { DEFAULT_MIME },
                        sizeBytes = file.bytes.size.toLong(),
                        data = file.bytes,
                        createdAt = now,
                    ),
                )
            }
            txId
        }
    }

    override fun observeAttachments(transactionId: Long): Flow<List<TransactionAttachment>> =
        attachments.observeMeta(transactionId).map { rows ->
            rows.map { TransactionAttachment(it.id, it.transactionId, it.fileName, it.mimeType, it.sizeBytes, it.createdAt) }
        }

    override suspend fun attachmentFile(id: Long): AttachmentFile? =
        attachments.byId(id)?.let { AttachmentFile(it.fileName, it.mimeType, it.data) }

    override suspend fun delete(id: Long): TransactionRecord = db.withTransaction {
        val entity = dao.byId(id) ?: throw UserMessageException(userMsg(MsgKey.TX_NOT_FOUND))
        if (dao.linkedDebtCount(id) > 0) throw UserMessageException(userMsg(MsgKey.DEBT_TX_LINKED))
        // Lampiran dihapus eksplisit, tidak hanya lewat CASCADE, supaya simpanannya bisa dibawa ke record undo.
        val removed = attachments.ofTransaction(id)
        removed.forEach { attachments.delete(it.id) }
        dao.delete(id)
        entity.toRecord().copy(attachments = removed.map { AttachmentFile(it.fileName, it.mimeType, it.data) })
    }

    override suspend fun restore(record: TransactionRecord) = db.withTransaction {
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
        val now = clock.nowMillis()
        record.attachments.forEach { file ->
            attachments.insert(
                TransactionAttachmentEntity(
                    transactionId = record.id,
                    fileName = file.fileName,
                    mimeType = file.mimeType,
                    sizeBytes = file.bytes.size.toLong(),
                    data = file.bytes,
                    createdAt = now,
                ),
            )
        }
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
