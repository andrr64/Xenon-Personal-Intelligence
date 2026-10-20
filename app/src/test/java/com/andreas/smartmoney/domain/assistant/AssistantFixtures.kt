package com.andreas.smartmoney.domain.assistant

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.time.AppClock
import com.andreas.smartmoney.core.time.TimeRange
import com.andreas.smartmoney.domain.model.AttachmentFile
import com.andreas.smartmoney.domain.model.Category
import com.andreas.smartmoney.domain.model.ExpenseSample
import com.andreas.smartmoney.domain.model.TransactionAttachment
import com.andreas.smartmoney.domain.model.CategoryKind
import com.andreas.smartmoney.domain.model.QuarterTotals
import com.andreas.smartmoney.domain.model.StatRow
import com.andreas.smartmoney.domain.model.TransactionDraft
import com.andreas.smartmoney.domain.model.TransactionItem
import com.andreas.smartmoney.domain.model.TransactionRecord
import com.andreas.smartmoney.domain.model.TxFilter
import com.andreas.smartmoney.domain.model.Wallet
import com.andreas.smartmoney.domain.model.WalletDraft
import com.andreas.smartmoney.domain.model.WalletType
import com.andreas.smartmoney.domain.model.WalletWithBalance
import com.andreas.smartmoney.domain.repository.CategoryRepository
import com.andreas.smartmoney.domain.repository.TransactionRepository
import com.andreas.smartmoney.domain.repository.WalletRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

internal val testZone: ZoneOffset = ZoneOffset.UTC
internal val testToday: LocalDate = LocalDate.of(2026, 10, 15)
internal val testNow: Long = testToday.atTime(10, 0).toInstant(testZone).toEpochMilli()

internal val cash = Wallet(1, "Tunai", WalletType.CASH, null, false)
internal val bca = Wallet(2, "BCA", WalletType.BANK, null, false)
internal val oldWallet = Wallet(3, "Lama", WalletType.OTHER, null, true)

private fun cat(id: Long, name: String, kind: CategoryKind, key: String?) =
    Category(id, name, kind, "other", null, key, false)

internal val testCategories = listOf(
    cat(10, "Makan", CategoryKind.EXPENSE, "expense_food"),
    cat(11, "Transport", CategoryKind.EXPENSE, "expense_transport"),
    cat(12, "Lainnya", CategoryKind.EXPENSE, "expense_other"),
    cat(13, "Gaji", CategoryKind.INCOME, "income_salary"),
    cat(14, "Lainnya", CategoryKind.INCOME, "income_other"),
    cat(15, "Kopi Kenangan", CategoryKind.EXPENSE, null),
)

internal fun testContext(wallets: List<Wallet> = listOf(cash, bca, oldWallet)) =
    AssistantContext(testNow, testZone, FinanceSnapshot(wallets, testCategories))

internal class FakeTransactions(var rows: List<StatRow> = emptyList()) : TransactionRepository {
    val saved = mutableListOf<TransactionDraft>()
    var lastRange: TimeRange? = null

    override fun observeRecent(limit: Int): Flow<List<TransactionItem>> = flowOf(emptyList())
    override fun observeList(filter: TxFilter): Flow<List<TransactionItem>> = flowOf(emptyList())
    override fun observeQuarterTotals(year: Int): Flow<QuarterTotals> = flowOf(QuarterTotals.EMPTY)
    override fun observeYears(): Flow<List<Int>> = flowOf(emptyList())
    override fun observeStatRows(range: TimeRange): Flow<List<StatRow>> {
        lastRange = range
        return flowOf(rows)
    }
    override fun observeExpenseSamples(since: YearMonth, until: YearMonth): Flow<List<ExpenseSample>> = flowOf(emptyList())
    override fun observeFirstTransactionMonth(): Flow<YearMonth?> = flowOf(null)

    override suspend fun get(id: Long): TransactionRecord? = null
    override suspend fun save(id: Long?, draft: TransactionDraft): Long {
        saved += draft
        return saved.size.toLong()
    }

    override fun observeAttachments(transactionId: Long): Flow<List<TransactionAttachment>> = flowOf(emptyList())
    override suspend fun attachmentFile(id: Long): AttachmentFile? = null

    override suspend fun delete(id: Long): TransactionRecord = error("tidak dipakai")
    override suspend fun restore(record: TransactionRecord) = error("tidak dipakai")
}

internal class FakeWallets(
    private val all: List<Wallet> = listOf(cash, bca, oldWallet),
    private val balances: Map<Long, Long> = mapOf(1L to 100_000L, 2L to 900_000L, 3L to 5L),
) : WalletRepository {
    override fun observeWallets(): Flow<List<WalletWithBalance>> =
        flowOf(all.map { WalletWithBalance(it, Money(balances[it.id] ?: 0L)) })

    override fun observeWallet(id: Long): Flow<WalletWithBalance?> =
        flowOf(all.firstOrNull { it.id == id }?.let { WalletWithBalance(it, Money(balances[id] ?: 0L)) })

    override fun observeNetWorth(): Flow<Money> =
        flowOf(Money(all.filter { !it.isArchived }.sumOf { balances[it.id] ?: 0L }))

    override suspend fun wallets(): List<Wallet> = all
    val created = mutableListOf<WalletDraft>()
    var failNext = false
    override suspend fun create(draft: WalletDraft): Long {
        if (failNext) throw com.andreas.smartmoney.core.result.UserMessageException(
            com.andreas.smartmoney.core.result.userMsg(com.andreas.smartmoney.core.result.MsgKey.NAME_EMPTY),
        )
        created += draft
        return 100L + created.size
    }

    override suspend fun update(id: Long, draft: WalletDraft) = error("tidak dipakai")
    override suspend fun archive(id: Long) = error("tidak dipakai")
}

internal class FakeCategories(private val all: List<Category> = testCategories) : CategoryRepository {
    override fun observe(kind: CategoryKind?): Flow<List<Category>> = flowOf(all.filter { kind == null || it.kind == kind })
    override suspend fun all(): List<Category> = all
    override suspend fun create(name: String, kind: CategoryKind, iconKey: String, colorHex: String?): Long = error("tidak dipakai")
    override suspend fun update(id: Long, name: String, iconKey: String, colorHex: String?) = error("tidak dipakai")
    override suspend fun setArchived(id: Long, archived: Boolean) = error("tidak dipakai")
    override suspend fun usageCount(id: Long): Int = 0
    override suspend fun delete(id: Long, moveTransactionsTo: Long?) = error("tidak dipakai")
    override suspend fun seedDefaults(nameOf: (systemKey: String) -> String) = error("tidak dipakai")
}

internal object FixedClock : AppClock {
    override fun nowMillis(): Long = testNow
}
