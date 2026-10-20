package com.andreas.smartmoney

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.time.SystemAppClock
import com.andreas.smartmoney.data.db.AppDatabase
import com.andreas.smartmoney.data.repository.CategoryRepositoryImpl
import com.andreas.smartmoney.data.repository.RecurringRepositoryImpl
import com.andreas.smartmoney.data.repository.TransactionRepositoryImpl
import com.andreas.smartmoney.data.repository.WalletRepositoryImpl
import com.andreas.smartmoney.domain.model.RecurringDraft
import com.andreas.smartmoney.domain.model.TransactionDraft
import com.andreas.smartmoney.domain.model.TxType
import com.andreas.smartmoney.domain.model.WalletDraft
import com.andreas.smartmoney.domain.model.WalletType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * Tes transaksi berulang di perangkat. Aturannya hanya pengingat: tagihan tetap muncul sampai dibayar, dan pembayaran
 * menjadi transaksi tepat satu kali. Aturan yang dihapus tidak menghapus transaksi yang sudah dibayar.
 */
@RunWith(AndroidJUnit4::class)
class RecurringPostingTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: AppDatabase
    private lateinit var wallets: WalletRepositoryImpl
    private lateinit var categories: CategoryRepositoryImpl
    private lateinit var transactions: TransactionRepositoryImpl
    private lateinit var recurring: RecurringRepositoryImpl

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        wallets = WalletRepositoryImpl(db, SystemAppClock)
        categories = CategoryRepositoryImpl(db, SystemAppClock)
        transactions = TransactionRepositoryImpl(db, SystemAppClock)
        recurring = RecurringRepositoryImpl(db, SystemAppClock, transactions)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun tunai(): Long = wallets.create(WalletDraft("Tunai", WalletType.CASH, Money.ZERO, null))

    private suspend fun salaryId(): Long = categories.all().first { it.systemKey == "income_salary" }.id

    private suspend fun incomeDraft(walletId: Long, day: Int, start: YearMonth, end: YearMonth) = RecurringDraft(
        type = TxType.INCOME,
        title = "Gaji",
        amount = Money(500_000L),
        walletId = walletId,
        categoryId = salaryId(),
        startMonth = start,
        endMonth = end,
        dayOfMonth = day,
    )

    private suspend fun postedDates(): List<LocalDate> =
        transactions.observeRecent(50).first().map { it.occurredAt }
            .map { java.time.Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate() }
            .sorted()

    private suspend fun pendingPeriods(today: LocalDate): List<YearMonth> =
        recurring.observePending(today).first().map { it.period }

    private suspend fun balanceOf(walletId: Long): Money =
        wallets.observeWallets().first().single { it.wallet.id == walletId }.balance

    @Test
    fun tagihanTetapPengingatSampaiDibayar() = runBlocking {
        categories.seedDefaults { it }
        val walletId = tunai()
        recurring.save(null, incomeDraft(walletId, 5, YearMonth.of(2026, 1), YearMonth.of(2026, 12)))

        val today = LocalDate.of(2026, 3, 10)
        assertEquals(listOf(YearMonth.of(2026, 1), YearMonth.of(2026, 2), YearMonth.of(2026, 3)), pendingPeriods(today))
        assertTrue(postedDates().isEmpty())
        assertEquals(Money.ZERO, balanceOf(walletId))
    }

    @Test
    fun bayarMembuatTransaksiSekaliDanMenghapusDariPengingat() = runBlocking {
        categories.seedDefaults { it }
        val walletId = tunai()
        val ruleId = recurring.save(null, incomeDraft(walletId, 5, YearMonth.of(2026, 1), YearMonth.of(2026, 12)))

        recurring.pay(ruleId, YearMonth.of(2026, 2))

        assertEquals(listOf(LocalDate.of(2026, 2, 5)), postedDates())
        assertEquals(Money(500_000L), balanceOf(walletId))
        assertEquals(listOf(YearMonth.of(2026, 1), YearMonth.of(2026, 3)), pendingPeriods(LocalDate.of(2026, 3, 10)))
        assertEquals(MsgKey.RECURRING_ALREADY_PAID, errorOf { recurring.pay(ruleId, YearMonth.of(2026, 2)) })
        assertEquals(1, postedDates().size)
    }

    @Test
    fun tagihanBelumJatuhTempoTidakBisaDibayar() = runBlocking {
        categories.seedDefaults { it }
        val walletId = tunai()
        val ruleId = recurring.save(null, incomeDraft(walletId, 5, YearMonth.of(2099, 1), YearMonth.of(2099, 3)))

        assertEquals(MsgKey.RECURRING_NOT_DUE, errorOf { recurring.pay(ruleId, YearMonth.of(2099, 2)) })
        assertTrue(postedDates().isEmpty())
    }

    @Test
    fun tanggal31JatuhKeAkhirFebruari() = runBlocking {
        categories.seedDefaults { it }
        val walletId = tunai()
        val ruleId = recurring.save(null, incomeDraft(walletId, 31, YearMonth.of(2026, 2), YearMonth.of(2026, 2)))

        assertEquals(listOf(YearMonth.of(2026, 2)), pendingPeriods(LocalDate.of(2026, 3, 1)))
        recurring.pay(ruleId, YearMonth.of(2026, 2))
        assertEquals(listOf(LocalDate.of(2026, 2, 28)), postedDates())
    }

    @Test
    fun pembayaranDenganDompetTidakAdaGagalDanTidakMencatat() = runBlocking {
        categories.seedDefaults { it }
        val ruleId = recurring.save(null, incomeDraft(walletId = 999L, day = 5, start = YearMonth.of(2026, 1), end = YearMonth.of(2026, 1)))

        assertEquals(MsgKey.WALLET_NOT_FOUND, errorOf { recurring.pay(ruleId, YearMonth.of(2026, 1)) })
        assertTrue(postedDates().isEmpty())
    }

    @Test
    fun pengeluaranRutinTidakMasukStatistikFuture() = runBlocking {
        categories.seedDefaults { it }
        val walletId = wallets.create(WalletDraft("Tunai", WalletType.CASH, Money(1_000_000L), null))
        val food = categories.all().first { it.systemKey == "expense_food" }.id
        val bills = categories.all().first { it.systemKey == "expense_bills" }.id
        val ruleId = recurring.save(
            null,
            RecurringDraft(
                type = TxType.EXPENSE,
                title = "Listrik",
                amount = Money(350_000L),
                walletId = walletId,
                categoryId = bills,
                startMonth = YearMonth.of(2026, 1),
                endMonth = YearMonth.of(2026, 3),
                dayOfMonth = 5,
            ),
        )
        recurring.pay(ruleId, YearMonth.of(2026, 2))
        val february = LocalDate.of(2026, 2, 10).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        transactions.save(null, TransactionDraft(TxType.EXPENSE, Money(70_000L), walletId, null, food, "", february))

        // Hanya pengeluaran biasa yang masuk baseline Future. Listrik berulang dimodelkan sendiri.
        val samples = transactions.observeExpenseSamples(YearMonth.of(2025, 12), YearMonth.of(2026, 4)).first()
        assertEquals(listOf(Money(70_000L)), samples.map { it.amount })
    }

    @Test
    fun menghapusAturanTidakMenghapusTransaksiYangSudahDibayar() = runBlocking {
        categories.seedDefaults { it }
        val walletId = tunai()
        val id = recurring.save(null, incomeDraft(walletId, 5, YearMonth.of(2026, 1), YearMonth.of(2026, 1)))
        recurring.pay(id, YearMonth.of(2026, 1))

        recurring.delete(id)

        assertEquals(1, postedDates().size)
        assertTrue(pendingPeriods(LocalDate.of(2026, 3, 10)).isEmpty())
    }

    /** Pesan galat domain dari blok yang diharapkan gagal, atau null bila tidak gagal. */
    private suspend fun errorOf(block: suspend () -> Unit): MsgKey? = try {
        block()
        fail("Seharusnya gagal")
        null
    } catch (e: UserMessageException) {
        e.msg.key
    }
}
