package com.andreas.xenon.data.repository

import androidx.room.withTransaction
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.UserMessageException
import com.andreas.xenon.core.result.userMsg
import com.andreas.xenon.core.time.AppClock
import com.andreas.xenon.core.time.Periods
import com.andreas.xenon.core.time.TimeRange
import com.andreas.xenon.data.db.AppDatabase
import com.andreas.xenon.data.db.StatDbRow
import com.andreas.xenon.data.db.TransactionAttachmentEntity
import com.andreas.xenon.data.db.TransactionCategoryEntity
import com.andreas.xenon.domain.model.CategorySplit
import com.andreas.xenon.data.db.TransactionEntity
import com.andreas.xenon.data.db.TransactionRow
import com.andreas.xenon.data.db.readBytes
import com.andreas.xenon.domain.model.AttachmentFile
import com.andreas.xenon.domain.model.Currency
import com.andreas.xenon.domain.model.RateSource
import com.andreas.xenon.domain.model.TxFx
import java.math.BigDecimal
import com.andreas.xenon.domain.model.QuarterTotals
import com.andreas.xenon.domain.model.StatRow
import com.andreas.xenon.domain.model.TransactionAttachment
import com.andreas.xenon.domain.model.TransactionDraft
import com.andreas.xenon.domain.model.TransactionItem
import com.andreas.xenon.domain.model.TransactionRecord
import com.andreas.xenon.domain.model.TxFilter
import com.andreas.xenon.domain.model.TxType
import com.andreas.xenon.domain.repository.TransactionRepository
import com.andreas.xenon.domain.usecase.TransactionRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.YearMonth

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

    override suspend fun get(id: Long): TransactionRecord? {
        val entity = dao.byId(id) ?: return null
        val splits = dao.categorySplits(id).map {
            CategorySplit(categoryId = it.categoryId, amount = Money(it.amount))
        }
        return entity.toRecord().copy(splits = splits)
    }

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
            val existingIds = if (id == null) emptyList() else attachments.idsOfTransaction(id)
            TransactionRules.validateAttachments(clean, existingIds)?.let { throw UserMessageException(it) }

            val createdAt = if (id == null) now else (dao.byId(id)?.createdAt ?: now)
            val primaryCategoryId = if (clean.type == TxType.TRANSFER) {
                null
            } else {
                clean.splits.firstOrNull()?.categoryId ?: clean.categoryId
            }
            val entity = TransactionEntity(
                id = id ?: 0L,
                type = clean.type.name,
                amount = clean.amount.minor,
                walletId = clean.walletId,
                toWalletId = clean.toWalletId,
                categoryId = primaryCategoryId,
                note = clean.note,
                occurredAt = clean.occurredAt,
                createdAt = createdAt,
                updatedAt = now,
                currency = clean.fx.currency.name,
                originalAmount = clean.fx.originalAmount,
                idrPerUnit = clean.fx.idrPerUnit?.toPlainString(),
                rateSource = clean.fx.source?.name,
            )
            val txId = if (id == null) {
                dao.insert(entity)
            } else {
                dao.update(entity)
                id
            }
            dao.deleteCategorySplits(txId)
            if (clean.type != TxType.TRANSFER) {
                val splitsToInsert = if (clean.splits.isNotEmpty()) {
                    clean.splits.map { split ->
                        TransactionCategoryEntity(
                            transactionId = txId,
                            categoryId = split.categoryId,
                            amount = split.amount.minor,
                        )
                    }
                } else if (clean.categoryId != null) {
                    listOf(
                        TransactionCategoryEntity(
                            transactionId = txId,
                            categoryId = clean.categoryId,
                            amount = clean.amount.minor,
                        ),
                    )
                } else {
                    emptyList()
                }
                if (splitsToInsert.isNotEmpty()) {
                    dao.insertCategorySplits(splitsToInsert)
                }
            }
            existingIds.filter { it in clean.removedAttachmentIds }.forEach { attachments.delete(it) }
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
        attachments.metaById(id)?.let { meta ->
            AttachmentFile(meta.fileName, meta.mimeType, attachments.readBytes(id, meta.sizeBytes))
        }

    override suspend fun delete(id: Long): TransactionRecord = db.withTransaction {
        val entity = dao.byId(id) ?: throw UserMessageException(userMsg(MsgKey.TX_NOT_FOUND))
        if (dao.linkedDebtCount(id) > 0) throw UserMessageException(userMsg(MsgKey.DEBT_TX_LINKED))
        // Lampiran dan split kategori disimpan ke record undo sebelum dihapus.
        val removedSplits = dao.categorySplits(id).map {
            CategorySplit(categoryId = it.categoryId, amount = Money(it.amount))
        }
        dao.deleteCategorySplits(id)
        val removed = attachments.metaOfTransaction(id)
        val files = removed.map { AttachmentFile(it.fileName, it.mimeType, attachments.readBytes(it.id, it.sizeBytes)) }
        removed.forEach { attachments.delete(it.id) }
        dao.delete(id)
        entity.toRecord().copy(attachments = files, splits = removedSplits)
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
                currency = record.fx.currency.name,
                originalAmount = record.fx.originalAmount,
                idrPerUnit = record.fx.idrPerUnit?.toPlainString(),
                rateSource = record.fx.source?.name,
            ),
        )
        dao.deleteCategorySplits(record.id)
        if (record.splits.isNotEmpty()) {
            dao.insertCategorySplits(
                record.splits.map {
                    TransactionCategoryEntity(
                        transactionId = record.id,
                        categoryId = it.categoryId,
                        amount = it.amount.minor,
                    )
                },
            )
        } else if (record.categoryId != null) {
            dao.insertCategorySplits(
                listOf(
                    TransactionCategoryEntity(
                        transactionId = record.id,
                        categoryId = record.categoryId,
                        amount = record.amount.minor,
                    ),
                ),
            )
        }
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
    fx = toFx(),
)

private fun TransactionEntity.toFx(): TxFx = TxFx(
    currency = Currency.of(currency),
    originalAmount = originalAmount,
    idrPerUnit = idrPerUnit?.let { BigDecimal(it) },
    source = rateSource?.let { RateSource.valueOf(it) },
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
    currency = Currency.of(currency),
    originalAmount = originalAmount,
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
