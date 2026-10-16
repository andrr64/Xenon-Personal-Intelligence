package com.andreas.smartmoney

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.time.Periods
import com.andreas.smartmoney.data.backup.BackupRepositoryImpl
import com.andreas.smartmoney.data.db.AppDatabase
import com.andreas.smartmoney.data.prefs.AppPreferences
import com.andreas.smartmoney.data.repository.CategoryRepositoryImpl
import com.andreas.smartmoney.data.repository.TransactionRepositoryImpl
import com.andreas.smartmoney.data.repository.WalletRepositoryImpl
import com.andreas.smartmoney.domain.model.BackupSecretKind
import com.andreas.smartmoney.domain.model.CategoryKind
import com.andreas.smartmoney.core.time.SystemAppClock
import com.andreas.smartmoney.core.time.TimeRange
import com.andreas.smartmoney.domain.model.TransactionDraft
import com.andreas.smartmoney.domain.model.TxFilter
import com.andreas.smartmoney.domain.model.TxType
import com.andreas.smartmoney.domain.model.WalletDraft
import com.andreas.smartmoney.domain.model.WalletType
import com.andreas.smartmoney.domain.usecase.Stats
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId

/**
 * Tes alur bisnis di perangkat: repository asli di atas database in-memory.
 * Menguji aturan dokumen 02 (saldo, transfer netral, kuartal, validasi) dan backup (dokumen 04).
 */
@RunWith(AndroidJUnit4::class)
class RepositoryFlowTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: AppDatabase
    private lateinit var wallets: WalletRepositoryImpl
    private lateinit var categories: CategoryRepositoryImpl
    private lateinit var transactions: TransactionRepositoryImpl

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        wallets = WalletRepositoryImpl(db, SystemAppClock)
        categories = CategoryRepositoryImpl(db, SystemAppClock)
        transactions = TransactionRepositoryImpl(db, SystemAppClock)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun categoryId(systemKey: String): Long =
        categories.all().first { it.systemKey == systemKey }.id

    @Test
    fun saldoDihitungDariTransaksi_transferTidakMengubahTotal() = runBlocking {
        categories.seedDefaults { it }
        val tunai = wallets.create(WalletDraft("Tunai", WalletType.CASH, Money(1_000_000), null))
        val bca = wallets.create(WalletDraft("BCA", WalletType.BANK, Money.ZERO, null))
        val now = System.currentTimeMillis()

        transactions.save(null, TransactionDraft(TxType.INCOME, Money(500_000), tunai, null, categoryId("income_salary"), "", now))
        transactions.save(null, TransactionDraft(TxType.EXPENSE, Money(200_000), tunai, null, categoryId("expense_food"), "", now))
        transactions.save(null, TransactionDraft(TxType.TRANSFER, Money(300_000), tunai, bca, null, "", now))

        val byName = wallets.observeWallets().first().associateBy { it.wallet.name }
        assertEquals(Money(1_000_000), byName.getValue("Tunai").balance)
        assertEquals(Money(300_000), byName.getValue("BCA").balance)
        assertEquals(Money(1_300_000), wallets.observeNetWorth().first())
    }

    @Test
    fun validasiTransaksi_menolakKeadaanTidakSah() = runBlocking {
        categories.seedDefaults { it }
        val tunai = wallets.create(WalletDraft("Tunai", WalletType.CASH, Money(100_000), null))
        val now = System.currentTimeMillis()
        val salary = categoryId("income_salary")
        val food = categoryId("expense_food")

        assertThrows(UserMessageException::class.java) {
            runBlocking { transactions.save(null, TransactionDraft(TxType.EXPENSE, Money.ZERO, tunai, null, food, "", now)) }
        }
        assertThrows(UserMessageException::class.java) {
            runBlocking { transactions.save(null, TransactionDraft(TxType.EXPENSE, Money(10_000), tunai, null, salary, "", now)) }
        }
        assertThrows(UserMessageException::class.java) {
            runBlocking { transactions.save(null, TransactionDraft(TxType.TRANSFER, Money(10_000), tunai, tunai, null, "", now)) }
        }
        Unit
    }

    @Test
    fun wallet_hanyaBisaDiarsipkanSaatSaldoNol() = runBlocking {
        categories.seedDefaults { it }
        val tunai = wallets.create(WalletDraft("Tunai", WalletType.CASH, Money(50_000), null))
        assertThrows(UserMessageException::class.java) { runBlocking { wallets.archive(tunai) } }

        transactions.save(null, TransactionDraft(TxType.EXPENSE, Money(50_000), tunai, null, categoryId("expense_food"), "", System.currentTimeMillis()))
        wallets.archive(tunai)
        assertTrue(wallets.observeWallets().first().single { it.wallet.id == tunai }.wallet.isArchived)
    }

    @Test
    fun kuartal_dihitungSesuaiBatasKalender() = runBlocking {
        categories.seedDefaults { it }
        val tunai = wallets.create(WalletDraft("Tunai", WalletType.CASH, Money.ZERO, null))
        val zone = ZoneId.systemDefault()
        val year = 2025
        fun at(month: Int, day: Int) = LocalDate.of(year, month, day).atStartOfDay(zone).toInstant().toEpochMilli() + 3_600_000L

        transactions.save(null, TransactionDraft(TxType.INCOME, Money(100), tunai, null, categoryId("income_salary"), "", at(2, 10)))
        transactions.save(null, TransactionDraft(TxType.INCOME, Money(200), tunai, null, categoryId("income_salary"), "", at(12, 31)))
        transactions.save(null, TransactionDraft(TxType.EXPENSE, Money(50), tunai, null, categoryId("expense_food"), "", at(7, 1)))

        val totals = transactions.observeQuarterTotals(year).first()
        assertEquals(Money(100), totals.income[0])
        assertEquals(Money(200), totals.income[3])
        assertEquals(Money(50), totals.expense[2])
        assertEquals(Money.ZERO, totals.expense[0])
    }

    @Test
    fun statistik_tidakMenghitungTransfer() = runBlocking {
        categories.seedDefaults { it }
        val tunai = wallets.create(WalletDraft("Tunai", WalletType.CASH, Money(1_000), null))
        val bca = wallets.create(WalletDraft("BCA", WalletType.BANK, Money.ZERO, null))
        val now = System.currentTimeMillis()
        transactions.save(null, TransactionDraft(TxType.EXPENSE, Money(300), tunai, null, categoryId("expense_food"), "", now))
        transactions.save(null, TransactionDraft(TxType.TRANSFER, Money(700), tunai, bca, null, "", now))

        val rows = transactions.observeStatRows(TimeRange.ALL).first()
        val summary = Stats.summary(rows, days = 1)
        assertEquals(Money.ZERO, summary.income)
        assertEquals(Money(300), summary.expense)
        assertEquals(1, summary.count)
        assertEquals(Money(300), Stats.expenseByCategory(rows).single().amount)
    }

    @Test
    fun hapusKategoriTerpakai_harusDipindahkan() = runBlocking {
        categories.seedDefaults { it }
        val tunai = wallets.create(WalletDraft("Tunai", WalletType.CASH, Money(1_000), null))
        val custom = categories.create("Kopi", CategoryKind.EXPENSE, "coffee", null)
        transactions.save(null, TransactionDraft(TxType.EXPENSE, Money(100), tunai, null, custom, "", System.currentTimeMillis()))

        assertThrows(UserMessageException::class.java) { runBlocking { categories.delete(custom, null) } }
        val food = categoryId("expense_food")
        categories.delete(custom, food)

        val moved = transactions.observeList(TxFilter()).first().single()
        assertEquals(food, moved.categoryId)
        assertNull(categories.all().firstOrNull { it.id == custom })
    }

    @Test
    fun backupTerenkripsi_pulihKembali_danTolakKesalahan() = runBlocking {
        categories.seedDefaults { it }
        val tunai = wallets.create(WalletDraft("Tunai", WalletType.CASH, Money(1_000_000), null))
        val bca = wallets.create(WalletDraft("BCA", WalletType.BANK, Money.ZERO, null))
        transactions.save(null, TransactionDraft(TxType.INCOME, Money(250_000), tunai, null, categoryId("income_salary"), "", System.currentTimeMillis()))
        transactions.save(null, TransactionDraft(TxType.TRANSFER, Money(100_000), tunai, bca, null, "", System.currentTimeMillis()))
        val netBefore = wallets.observeNetWorth().first()

        val prefs = AppPreferences(
            PreferenceDataStoreFactory.create(produceFile = { context.filesDir.resolve("backup-test.preferences_pb") }),
        )
        val backup = BackupRepositoryImpl(db, prefs)
        val secret = "kata sandi aman 2026".toCharArray()
        val bytes = backup.createBackup(encrypt = true, secret = secret.copyOf(), secretKind = BackupSecretKind.PASSWORD, includeCredentials = false)
        assertNotNull(backup.lastBackupAt())

        // Rahasia salah ditolak tanpa mengubah data.
        assertThrows(UserMessageException::class.java) {
            runBlocking { backup.openBackup(bytes, "salah sama sekali".toCharArray()) }
        }

        // Berkas yang satu bitnya diubah harus ditolak.
        val tampered = bytes.copyOf().also { it[bytes.size - 5] = (it[bytes.size - 5].toInt() xor 1).toByte() }
        assertThrows(UserMessageException::class.java) {
            runBlocking { backup.openBackup(tampered, secret.copyOf()) }
        }

        // Kosongkan data, lalu pulihkan dari cadangan yang benar.
        val opened = backup.openBackup(bytes, secret.copyOf())
        assertEquals(2, opened.preview.walletCount)
        assertEquals(netBefore, opened.preview.netWorth)
        backup.restore(opened, includeCredentials = false)

        assertEquals(netBefore, wallets.observeNetWorth().first())
        assertEquals(1, transactions.observeList(TxFilter(type = TxType.INCOME)).first().size)
        secret.fill('\u0000')
    }

    @Test
    fun kodePemulihan_bisaDinormalkan() {
        val backup = BackupRepositoryImpl(db, AppPreferences(PreferenceDataStoreFactory.create(produceFile = { context.filesDir.resolve("code-test.preferences_pb") })))
        val code = backup.newRecoveryCode()
        assertEquals(8, code.split('-').size)
        assertEquals(code, backup.normalizeRecoveryCode(code.lowercase().replace("-", " ")))
        assertNull(backup.normalizeRecoveryCode("pendek"))
    }
}
