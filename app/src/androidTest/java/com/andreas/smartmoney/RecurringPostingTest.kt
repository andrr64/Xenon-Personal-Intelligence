package com.andreas.smartmoney

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.andreas.smartmoney.core.money.Money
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
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * Tes transaksi berulang di perangkat: posting ke database in-memory yang sebenarnya.
 * Memastikan setiap kejadian tercatat sekali, tanggal 31 jatuh ke akhir bulan, dan aturan yang dihapus
 * tidak menghapus transaksi yang sudah tercatat.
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

    @Test
    fun kejadianTercatatSekaliDanTidakDuplikat() = runBlocking {
        categories.seedDefaults { it }
        val walletId = tunai()
        recurring.save(null, incomeDraft(walletId, 5, YearMonth.of(2026, 1), YearMonth.of(2026, 12)))

        val first = recurring.postDue(LocalDate.of(2026, 3, 10))
        val second = recurring.postDue(LocalDate.of(2026, 3, 10))

        assertEquals(3, first)
        assertEquals(0, second)
        assertEquals(
            listOf(LocalDate.of(2026, 1, 5), LocalDate.of(2026, 2, 5), LocalDate.of(2026, 3, 5)),
            postedDates(),
        )
        val balance = wallets.observeWallets().first().single { it.wallet.id == walletId }.balance
        assertEquals(Money(1_500_000L), balance)
    }

    @Test
    fun tanggal31JatuhKeAkhirFebruari() = runBlocking {
        categories.seedDefaults { it }
        val walletId = tunai()
        recurring.save(null, incomeDraft(walletId, 31, YearMonth.of(2027, 2), YearMonth.of(2027, 2)))

        assertEquals(1, recurring.postDue(LocalDate.of(2027, 3, 1)))
        assertEquals(listOf(LocalDate.of(2027, 2, 28)), postedDates())
    }

    @Test
    fun kejadianDenganDompetTidakAdaDilewatiDanTidakDicatat() = runBlocking {
        categories.seedDefaults { it }
        recurring.save(null, incomeDraft(walletId = 999L, day = 5, start = YearMonth.of(2026, 1), end = YearMonth.of(2026, 1)))

        assertEquals(0, recurring.postDue(LocalDate.of(2026, 3, 10)))
        assertTrue(postedDates().isEmpty())
    }

    @Test
    fun pengeluaranRutinTidakMasukStatistikFuture() = runBlocking {
        categories.seedDefaults { it }
        val walletId = wallets.create(WalletDraft("Tunai", WalletType.CASH, Money(1_000_000L), null))
        val food = categories.all().first { it.systemKey == "expense_food" }.id
        val bills = categories.all().first { it.systemKey == "expense_bills" }.id
        recurring.save(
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
        recurring.postDue(LocalDate.of(2026, 3, 10))
        val february = LocalDate.of(2026, 2, 10).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        transactions.save(null, TransactionDraft(TxType.EXPENSE, Money(70_000L), walletId, null, food, "", february))

        // Hanya pengeluaran biasa yang masuk baseline Future. Listrik berulang dimodelkan sendiri.
        val samples = transactions.observeExpenseSamples(YearMonth.of(2025, 12), YearMonth.of(2026, 4)).first()
        assertEquals(listOf(Money(70_000L)), samples.map { it.amount })
    }

    @Test
    fun menghapusAturanTidakMenghapusTransaksiYangSudahTercatat() = runBlocking {
        categories.seedDefaults { it }
        val walletId = tunai()
        val id = recurring.save(null, incomeDraft(walletId, 5, YearMonth.of(2026, 1), YearMonth.of(2026, 1)))
        recurring.postDue(LocalDate.of(2026, 3, 10))

        recurring.delete(id)

        assertEquals(1, postedDates().size)
        assertEquals(0, recurring.postDue(LocalDate.of(2026, 3, 10)))
    }
}
