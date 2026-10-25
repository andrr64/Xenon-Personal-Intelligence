package com.andreas.smartmoney

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.andreas.smartmoney.data.backup.BackupRepositoryImpl
import com.andreas.smartmoney.data.db.AppDatabase
import com.andreas.smartmoney.data.db.DebtEntity
import com.andreas.smartmoney.data.db.MonthReductionEntity
import com.andreas.smartmoney.data.prefs.AppPreferences
import com.andreas.smartmoney.domain.model.DebtUrgency
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Pengurangan nominal proyeksi Masa depan ikut cadangan dan kembali utuh setelah dipulihkan. */
@RunWith(AndroidJUnit4::class)
class BackupMonthReductionsDeviceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: AppDatabase
    private lateinit var backup: BackupRepositoryImpl

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val name = "backup-reductions-${System.nanoTime()}.preferences_pb"
        val prefs = AppPreferences(PreferenceDataStoreFactory.create(produceFile = { context.filesDir.resolve(name) }))
        backup = BackupRepositoryImpl(db, prefs)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun penguranganPerBulanPulihKembali() = runBlocking {
        val debtId = db.debtDao().insert(
            DebtEntity(
                planId = null,
                installmentNo = null,
                title = "Cicilan",
                description = "",
                creditor = "Bank",
                urgency = DebtUrgency.SEKUNDER.name,
                amount = 1_000_000L,
                dueEpochDay = LocalDate.of(2026, 11, 5).toEpochDay(),
                paidAt = null,
                paymentTransactionId = null,
                createdAt = 1L,
            ),
        )
        db.monthReductionDao().insert(MonthReductionEntity("DEBT", debtId, 202611, 400_000L))

        val bytes = backup.createBackup(encrypt = false, secret = null, secretKind = null, includeCredentials = false)
        val opened = backup.openBackup(bytes, null)
        // Dikosongkan dulu supaya pemulihan benar-benar mengisi ulang.
        db.monthReductionDao().deleteAll()
        db.debtDao().delete(debtId)
        backup.restore(opened, includeCredentials = false)

        val restored = db.monthReductionDao().all().single()
        assertEquals("DEBT", restored.kind)
        assertEquals(debtId, restored.itemId)
        assertEquals(202611, restored.month)
        assertEquals(400_000L, restored.amount)
    }
}
