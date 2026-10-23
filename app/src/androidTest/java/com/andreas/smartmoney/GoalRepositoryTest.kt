package com.andreas.smartmoney

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.time.SystemAppClock
import com.andreas.smartmoney.data.db.AppDatabase
import com.andreas.smartmoney.data.repository.GoalRepositoryImpl
import com.andreas.smartmoney.domain.model.GoalDraft
import com.andreas.smartmoney.domain.model.GoalPhotoChange
import com.andreas.smartmoney.domain.model.GoalPriority
import com.andreas.smartmoney.domain.model.GoalTarget
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.YearMonth

/** Tes impian di perangkat: urutan prioritas, target, foto, dan penghapusan foto bersama impiannya. */
@RunWith(AndroidJUnit4::class)
class GoalRepositoryTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: AppDatabase
    private lateinit var goals: GoalRepositoryImpl

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        goals = GoalRepositoryImpl(db, SystemAppClock)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun draft(
        title: String,
        priority: GoalPriority = GoalPriority.SECONDARY,
        target: GoalTarget = GoalTarget.None,
        photo: GoalPhotoChange = GoalPhotoChange.Keep,
    ) = GoalDraft(
        title = title,
        description = "",
        price = Money(1_000_000L),
        priority = priority,
        target = target,
        photo = photo,
    )

    @Test
    fun `daftar_impian_diurutkan_menurut_prioritas_lalu_urutan_dibuat`() = runBlocking {
        goals.save(null, draft("Tersier", GoalPriority.TERTIARY))
        goals.save(null, draft("Primer", GoalPriority.PRIMARY))
        goals.save(null, draft("Sekunder", GoalPriority.SECONDARY))

        assertEquals(listOf("Primer", "Sekunder", "Tersier"), goals.observe().first().map { it.title })
    }

    @Test
    fun `target_bulan_dan_tanggal_tersimpan_sesuai_jenisnya`() = runBlocking {
        val month = goals.save(null, draft("Motor", target = GoalTarget.Month(YearMonth.of(2027, 6))))
        val day = goals.save(null, draft("Liburan", target = GoalTarget.Day(LocalDate.of(2027, 12, 25))))

        assertEquals(GoalTarget.Month(YearMonth.of(2027, 6)), goals.get(month)?.target)
        assertEquals(GoalTarget.Day(LocalDate.of(2027, 12, 25)), goals.get(day)?.target)
    }

    @Test
    fun `foto_bisa_diganti_dan_dihapus_dan_penanda_foto_ikut_berubah`() = runBlocking {
        val id = goals.save(null, draft("Sepeda", photo = GoalPhotoChange.Replace(byteArrayOf(1, 2, 3))))
        assertTrue(goals.get(id)!!.hasPhoto)
        assertArrayEquals(byteArrayOf(1, 2, 3), goals.photo(id))

        goals.save(id, draft("Sepeda", photo = GoalPhotoChange.Replace(byteArrayOf(9))))
        assertArrayEquals(byteArrayOf(9), goals.photo(id))

        goals.save(id, draft("Sepeda", photo = GoalPhotoChange.Remove))
        assertFalse(goals.get(id)!!.hasPhoto)
        assertNull(goals.photo(id))
    }

    @Test
    fun `simpan_dengan_foto_Keep_membiarkan_foto_lama`() = runBlocking {
        val id = goals.save(null, draft("Kamera", photo = GoalPhotoChange.Replace(byteArrayOf(7))))

        goals.save(id, draft("Kamera baru", photo = GoalPhotoChange.Keep))

        assertEquals("Kamera baru", goals.get(id)?.title)
        assertArrayEquals(byteArrayOf(7), goals.photo(id))
    }

    @Test
    fun `hapus_impian_ikut_menghapus_fotonya`() = runBlocking {
        val id = goals.save(null, draft("Tas", photo = GoalPhotoChange.Replace(byteArrayOf(4))))

        goals.delete(id)

        assertNull(goals.get(id))
        assertNull(goals.photo(id))
    }

    @Test
    fun `isian_tidak_valid_tidak_menyimpan_apa_pun`() = runBlocking {
        try {
            goals.save(null, draft("   "))
            fail("Judul kosong seharusnya ditolak")
        } catch (e: UserMessageException) {
            assertEquals(MsgKey.GOAL_TITLE_INVALID, e.msg.key)
        }

        assertTrue(goals.observe().first().isEmpty())
    }

    @Test
    fun `ubah_impian_yang_tidak_ada_menolak_dan_tidak_membuat_baris_baru`() = runBlocking {
        try {
            goals.save(42L, draft("Hantu"))
            fail("Impian yang tidak ada seharusnya ditolak")
        } catch (e: UserMessageException) {
            assertEquals(MsgKey.GOAL_NOT_FOUND, e.msg.key)
        }

        assertTrue(goals.observe().first().isEmpty())
    }
}
