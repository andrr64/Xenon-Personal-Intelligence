package com.andreas.smartmoney

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.time.SystemAppClock
import com.andreas.smartmoney.data.backup.BackupRepositoryImpl
import com.andreas.smartmoney.data.db.AppDatabase
import com.andreas.smartmoney.data.db.TransactionAttachmentEntity
import com.andreas.smartmoney.data.prefs.AppPreferences
import com.andreas.smartmoney.data.repository.CategoryRepositoryImpl
import com.andreas.smartmoney.data.repository.TransactionRepositoryImpl
import com.andreas.smartmoney.data.repository.WalletRepositoryImpl
import com.andreas.smartmoney.domain.model.AttachmentFile
import com.andreas.smartmoney.domain.model.BackupSecretKind
import com.andreas.smartmoney.domain.model.TransactionDraft
import com.andreas.smartmoney.domain.model.TxType
import com.andreas.smartmoney.domain.model.WalletDraft
import com.andreas.smartmoney.domain.model.WalletType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Cadangan dengan lampiran di perangkat (P-01, P-02). Argon2 memakai pustaka native, jadi jalur terenkripsi hanya
 * bisa diuji di sini, tidak di JVM biasa. Yang diuji: lampiran pulih utuh lewat jalur bertahap, dan cadangan di atas
 * batas 64 MiB ditolak saat dibuat, bukan dibuat lalu tidak bisa dipulihkan.
 */
@RunWith(AndroidJUnit4::class)
class BackupStreamingDeviceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: AppDatabase
    private lateinit var wallets: WalletRepositoryImpl
    private lateinit var categories: CategoryRepositoryImpl
    private lateinit var transactions: TransactionRepositoryImpl
    private lateinit var backup: BackupRepositoryImpl

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        wallets = WalletRepositoryImpl(db, SystemAppClock)
        categories = CategoryRepositoryImpl(db, SystemAppClock)
        transactions = TransactionRepositoryImpl(db, SystemAppClock)
        // Berkas preferensi unik per tes, supaya dua DataStore tidak berbagi berkas yang sama dalam satu proses.
        val name = "backup-stream-${System.nanoTime()}.preferences_pb"
        val prefs = AppPreferences(PreferenceDataStoreFactory.create(produceFile = { context.filesDir.resolve(name) }))
        backup = BackupRepositoryImpl(db, prefs)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun categoryId(systemKey: String): Long =
        categories.all().first { it.systemKey == systemKey }.id

    /** Foto sebesar kamera (3 MiB), cukup besar untuk melewati satu blok baca. */
    private val photo = ByteArray(3 shl 20) { (it * 31 % 251).toByte() }

    @Test
    fun cadanganTerenkripsiDenganLampiran_pulihKembaliUtuh() = runBlocking {
        categories.seedDefaults { it }
        val tunai = wallets.create(WalletDraft("Tunai", WalletType.CASH, Money(1_000_000), null))
        val txId = transactions.save(
            null,
            TransactionDraft(
                type = TxType.EXPENSE,
                amount = Money(50_000),
                walletId = tunai,
                toWalletId = null,
                categoryId = categoryId("expense_food"),
                note = "struk",
                occurredAt = System.currentTimeMillis(),
                newAttachments = listOf(AttachmentFile("struk.jpg", "image/jpeg", photo)),
            ),
        )
        val secret = "kata sandi aman 2026".toCharArray()

        val bytes = backup.createBackup(encrypt = true, secret = secret.copyOf(), secretKind = BackupSecretKind.PASSWORD, includeCredentials = false)
        val opened = backup.openBackup(bytes, secret.copyOf())
        backup.restore(opened, includeCredentials = false)

        val restored = transactions.observeAttachments(txId).first()
        assertEquals(1, restored.size)
        assertArrayEquals(photo, transactions.attachmentFile(restored.single().id)!!.bytes)
        secret.fill('\u0000')
    }

    @Test
    fun lampiranLebihDari64MiB_cadanganDitolakSaatDibuat() = runBlocking {
        categories.seedDefaults { it }
        val tunai = wallets.create(WalletDraft("Tunai", WalletType.CASH, Money(1_000_000), null))
        val txId = transactions.save(
            null,
            TransactionDraft(TxType.EXPENSE, Money(10_000), tunai, null, categoryId("expense_food"), "", System.currentTimeMillis()),
        )
        // 7 x 10 MiB = 70 MiB, di atas batas 64 MiB. Ditulis satu per satu lewat DAO supaya tidak semua ada di heap.
        val tenMiB = 10 shl 20
        repeat(7) {
            db.transactionAttachmentDao().insert(
                TransactionAttachmentEntity(
                    transactionId = txId,
                    fileName = "video-$it.mp4",
                    mimeType = "video/mp4",
                    sizeBytes = tenMiB.toLong(),
                    data = ByteArray(tenMiB),
                    createdAt = 1L,
                ),
            )
        }
        val secret = "kata sandi aman 2026".toCharArray()

        val key = assertThrows(UserMessageException::class.java) {
            runBlocking { backup.createBackup(encrypt = true, secret = secret.copyOf(), secretKind = BackupSecretKind.PASSWORD, includeCredentials = false) }
        }.msg.key

        assertEquals(MsgKey.BACKUP_EXPORT_TOO_LARGE, key)
        assertNull(backup.lastBackupAt())
        secret.fill('\u0000')
    }
}
