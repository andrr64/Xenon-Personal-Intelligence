package com.andreas.smartmoney

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.andreas.smartmoney.core.time.SystemAppClock
import com.andreas.smartmoney.data.backup.BackupRepositoryImpl
import com.andreas.smartmoney.data.db.AppDatabase
import com.andreas.smartmoney.data.db.GoalEntity
import com.andreas.smartmoney.data.db.GoalPhotoEntity
import com.andreas.smartmoney.data.db.SpendLimitEntity
import com.andreas.smartmoney.data.prefs.AppPreferences
import com.andreas.smartmoney.data.repository.CategoryRepositoryImpl
import com.andreas.smartmoney.domain.model.GoalPriority
import com.andreas.smartmoney.domain.model.SpendLimitPeriod
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Impian dan batas pengeluaran ikut cadangan v6 dan kembali utuh setelah dipulihkan. */
@RunWith(AndroidJUnit4::class)
class BackupGoalsDeviceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: AppDatabase
    private lateinit var categories: CategoryRepositoryImpl
    private lateinit var backup: BackupRepositoryImpl

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        categories = CategoryRepositoryImpl(db, SystemAppClock)
        val name = "backup-goals-${System.nanoTime()}.preferences_pb"
        val prefs = AppPreferences(PreferenceDataStoreFactory.create(produceFile = { context.filesDir.resolve(name) }))
        backup = BackupRepositoryImpl(db, prefs)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun impianDanBatasPengeluaranPulihKembali() = runBlocking {
        categories.seedDefaults { it }
        val categoryId = categories.all().first().id
        val goalId = db.goalDao().insert(
            GoalEntity(
                title = "Laptop",
                description = "untuk kuliah",
                amount = 15_000_000,
                priority = GoalPriority.PRIMARY.name,
                targetMonth = null,
                targetEpochDay = null,
                createdAt = 1L,
            ),
        )
        val photo = byteArrayOf(1, 2, 3, 4)
        db.goalPhotoDao().upsert(GoalPhotoEntity(goalId = goalId, mimeType = "image/jpeg", sizeBytes = photo.size.toLong(), data = photo))
        db.spendLimitDao().insert(
            SpendLimitEntity(categoryId = categoryId, amount = 500_000, period = SpendLimitPeriod.MONTHLY.name, createdAt = 1L),
        )

        val bytes = backup.createBackup(encrypt = false, secret = null, secretKind = null, includeCredentials = false)
        val opened = backup.openBackup(bytes, null)
        // Dikosongkan dulu supaya pemulihan benar-benar mengisi ulang.
        db.goalDao().deleteAll()
        db.spendLimitDao().deleteAll()
        backup.restore(opened, includeCredentials = false)

        val goal = db.goalDao().all().single()
        assertEquals("Laptop", goal.title)
        assertEquals(15_000_000L, goal.amount)
        assertArrayEquals(photo, db.goalPhotoDao().all().single().data)
        val limit = db.spendLimitDao().all().single()
        assertEquals(categoryId, limit.categoryId)
        assertEquals(500_000L, limit.amount)
    }
}
