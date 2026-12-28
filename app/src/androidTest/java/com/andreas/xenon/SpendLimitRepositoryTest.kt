package com.andreas.xenon

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.UserMessageException
import com.andreas.xenon.core.time.Periods
import com.andreas.xenon.core.time.SystemAppClock
import com.andreas.xenon.data.db.AppDatabase
import com.andreas.xenon.data.db.CategoryEntity
import com.andreas.xenon.data.db.TransactionCategoryEntity
import com.andreas.xenon.data.db.TransactionEntity
import com.andreas.xenon.data.db.WalletEntity
import com.andreas.xenon.data.repository.SpendLimitRepositoryImpl
import com.andreas.xenon.domain.model.SpendLimitDraft
import com.andreas.xenon.domain.model.SpendLimitLevel
import com.andreas.xenon.domain.model.SpendLimitPeriod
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

/** Tes batas pengeluaran di perangkat: pemakaian dihitung dari transaksi dalam periode yang benar. */
@RunWith(AndroidJUnit4::class)
class SpendLimitRepositoryTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: AppDatabase
    private lateinit var limits: SpendLimitRepositoryImpl
    private var walletId = 0L

    @Before
    fun setUp() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        limits = SpendLimitRepositoryImpl(db, SystemAppClock)
        walletId = db.walletDao().insert(
            WalletEntity(name = "Dompet", type = "CASH", initialBalance = 0L, colorHex = null, createdAt = 0L),
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun category(name: String, kind: String = "EXPENSE"): Long =
        db.categoryDao().insert(
            CategoryEntity(
                name = name,
                kind = kind,
                iconKey = "food",
                colorHex = null,
                systemKey = null,
                createdAt = 0L,
            ),
        )

    private suspend fun expense(categoryId: Long, amount: Long, day: LocalDate) {
        val millis = day.atStartOfDay(Periods.zone()).toInstant().toEpochMilli()
        val txId = db.transactionDao().insert(
            TransactionEntity(
                type = "EXPENSE",
                amount = amount,
                walletId = walletId,
                toWalletId = null,
                categoryId = categoryId,
                occurredAt = millis,
                createdAt = millis,
                updatedAt = millis,
            ),
        )
        db.transactionDao().insertCategorySplits(
            listOf(
                TransactionCategoryEntity(
                    transactionId = txId,
                    categoryId = categoryId,
                    amount = amount,
                ),
            ),
        )
    }

    @Test
    fun `pemakaian_mingguan_hanya_menghitung_transaksi_Senin_sampai_Minggu`() = runBlocking {
        val food = category("Makan")
        limits.save(null, SpendLimitDraft(food, Money(100_000L), SpendLimitPeriod.WEEKLY))
        val wednesday = LocalDate.of(2026, 10, 21)
        expense(food, 30_000L, LocalDate.of(2026, 10, 19)) // Senin, masuk
        expense(food, 50_000L, LocalDate.of(2026, 10, 18)) // Minggu sebelumnya, tidak masuk
        expense(food, 20_000L, LocalDate.of(2026, 10, 25)) // Minggu, masuk
        expense(food, 10_000L, LocalDate.of(2026, 10, 26)) // Senin berikutnya, tidak masuk

        val status = limits.observeStatuses(wednesday).first().single()

        assertEquals(Money(50_000L), status.spent)
        assertEquals(SpendLimitLevel.OK, status.level)
    }

    @Test
    fun `pemakaian_bulanan_berubah_tingkat_saat_transaksi_bertambah`() = runBlocking {
        val food = category("Belanja")
        limits.save(null, SpendLimitDraft(food, Money(100_000L), SpendLimitPeriod.MONTHLY))
        val today = LocalDate.of(2026, 10, 21)
        expense(food, 85_000L, LocalDate.of(2026, 10, 3))
        assertEquals(SpendLimitLevel.NEAR, limits.observeStatuses(today).first().single().level)

        expense(food, 20_000L, LocalDate.of(2026, 10, 10))

        assertEquals(SpendLimitLevel.OVER, limits.observeStatuses(today).first().single().level)
    }

    @Test
    fun `satu_kategori_hanya_boleh_punya_satu_batas`() = runBlocking {
        val food = category("Makan")
        limits.save(null, SpendLimitDraft(food, Money(100_000L), SpendLimitPeriod.DAILY))
        try {
            limits.save(null, SpendLimitDraft(food, Money(200_000L), SpendLimitPeriod.MONTHLY))
            fail("Kategori yang sudah punya batas seharusnya ditolak")
        } catch (e: UserMessageException) {
            assertEquals(MsgKey.SPEND_LIMIT_CATEGORY_TAKEN, e.msg.key)
        }

        assertEquals(1, limits.observeStatuses(LocalDate.of(2026, 10, 21)).first().size)
    }

    @Test
    fun `kategori_pemasukan_tidak_boleh_diberi_batas`() = runBlocking {
        val salary = category("Gaji", kind = "INCOME")
        try {
            limits.save(null, SpendLimitDraft(salary, Money(1_000_000L), SpendLimitPeriod.MONTHLY))
            fail("Kategori pemasukan seharusnya ditolak")
        } catch (e: UserMessageException) {
            assertEquals(MsgKey.SPEND_LIMIT_CATEGORY_INVALID, e.msg.key)
        }

        assertEquals(0, limits.observeStatuses(LocalDate.of(2026, 10, 21)).first().size)
    }

    @Test
    fun `pemakaian_custom_mingguan_menghitung_siklus_7_hari_dari_tanggal_mulai`() = runBlocking {
        val food = category("Kopi")
        val anchor = LocalDate.of(2026, 10, 10)
        limits.save(
            null,
            SpendLimitDraft(food, Money(100_000L), SpendLimitPeriod.CUSTOM_WEEKLY, anchorDate = anchor),
        )
        // Siklus kedua: 17 Okt – 23 Okt
        expense(food, 25_000L, LocalDate.of(2026, 10, 16)) // siklus 1, tidak masuk
        expense(food, 40_000L, LocalDate.of(2026, 10, 17)) // masuk
        expense(food, 15_000L, LocalDate.of(2026, 10, 23)) // masuk
        expense(food, 30_000L, LocalDate.of(2026, 10, 24)) // siklus 3, tidak masuk

        val status = limits.observeStatuses(LocalDate.of(2026, 10, 20)).first().single()

        assertFalse(status.isUpcoming)
        assertEquals(Money(55_000L), status.spent)
        assertEquals(SpendLimitLevel.OK, status.level)
        assertEquals(LocalDate.of(2026, 10, 17), status.window.start)
        assertEquals(LocalDate.of(2026, 10, 23), status.window.end)
    }

    @Test
    fun `batas_dengan_tanggal_mulai_masa_depan_berstatus_upcoming_dan_pemakaian_nol`() = runBlocking {
        val travel = category("Liburan")
        val start = LocalDate.of(2027, 1, 10)
        limits.save(
            null,
            SpendLimitDraft(travel, Money(500_000L), SpendLimitPeriod.CUSTOM_WEEKLY, anchorDate = start),
        )
        val today = LocalDate.of(2026, 12, 28)
        expense(travel, 200_000L, today)

        val status = limits.observeStatuses(today).first().single()

        assertTrue(status.isUpcoming)
        assertEquals(Money.ZERO, status.spent)
        assertEquals(SpendLimitLevel.OK, status.level)
        assertEquals(LocalDate.of(2027, 1, 10), status.window.start)
        assertEquals(LocalDate.of(2027, 1, 16), status.window.end)
    }
}
