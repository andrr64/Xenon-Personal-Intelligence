package com.andreas.smartmoney

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.time.SystemAppClock
import com.andreas.smartmoney.data.db.AppDatabase
import com.andreas.smartmoney.data.repository.CategoryRepositoryImpl
import com.andreas.smartmoney.data.repository.DebtRepositoryImpl
import com.andreas.smartmoney.data.repository.WalletRepositoryImpl
import com.andreas.smartmoney.domain.model.ClassicDebtDraft
import com.andreas.smartmoney.domain.model.DebtPayment
import com.andreas.smartmoney.domain.model.DebtUrgency
import com.andreas.smartmoney.domain.model.WalletDraft
import com.andreas.smartmoney.domain.model.WalletType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Tes "lunasi bulan ini" di Room sungguhan: pelunasan campuran antardompet, dan batal semua bila satu gagal. */
@RunWith(AndroidJUnit4::class)
class DebtPayMonthTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: AppDatabase
    private lateinit var wallets: WalletRepositoryImpl
    private lateinit var categories: CategoryRepositoryImpl
    private lateinit var debts: DebtRepositoryImpl

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        wallets = WalletRepositoryImpl(db, SystemAppClock)
        categories = CategoryRepositoryImpl(db, SystemAppClock)
        debts = DebtRepositoryImpl(db, SystemAppClock)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun balanceOf(walletId: Long): Money =
        wallets.observeWallets().first().single { it.wallet.id == walletId }.balance

    private suspend fun classic(title: String, amount: Long): Long {
        debts.createClassic(
            ClassicDebtDraft(
                title = title,
                description = "",
                creditor = "Kredivo",
                urgency = DebtUrgency.TERSIER,
                amount = Money(amount),
                dueDate = LocalDate.of(2026, 10, 20),
            ),
        )
        return debts.observeDebts().first().single { it.title == title }.id
    }

    @Test
    fun pelunasanCampuran_setiapHutangDipotongDariDompetSumbernya() = runBlocking {
        categories.seedDefaults { it }
        val tunai = wallets.create(WalletDraft("Tunai", WalletType.CASH, Money(1_000_000), null))
        val bca = wallets.create(WalletDraft("BCA", WalletType.BANK, Money(500_000), null))
        val a = classic("A", 100_000)
        val b = classic("B", 200_000)

        debts.payAll(listOf(DebtPayment(a, tunai, Money(100_000)), DebtPayment(b, bca, Money(200_000))))

        assertEquals(Money(900_000), balanceOf(tunai))
        assertEquals(Money(300_000), balanceOf(bca))
        assertTrue(debts.observeDebts().first().all { it.isPaid })
    }

    @Test
    fun satuGagal_makaSemuaPelunasanDibatalkan() = runBlocking {
        categories.seedDefaults { it }
        val tunai = wallets.create(WalletDraft("Tunai", WalletType.CASH, Money(1_000_000), null))
        val a = classic("A", 100_000)
        val b = classic("B", 200_000)

        try {
            // Dompet 9999 tidak ada, jadi pelunasan kedua gagal setelah yang pertama sudah dicatat.
            debts.payAll(listOf(DebtPayment(a, tunai, Money(100_000)), DebtPayment(b, 9999L, Money(200_000))))
            fail("Seharusnya gagal karena dompet tidak ditemukan")
        } catch (_: UserMessageException) {
            // diharapkan
        }

        assertEquals(Money(1_000_000), balanceOf(tunai))
        assertFalse(debts.observeDebts().first().any { it.isPaid })
    }
}
