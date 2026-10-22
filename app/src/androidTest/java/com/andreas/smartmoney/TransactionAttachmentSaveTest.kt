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
import com.andreas.smartmoney.data.repository.TransactionRepositoryImpl
import com.andreas.smartmoney.data.repository.WalletRepositoryImpl
import com.andreas.smartmoney.domain.model.AttachmentFile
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
 * Menyimpan ulang transaksi berlampiran (P-03). Validasi jumlah dan penghapusan lampiran hanya memakai id, tanpa
 * membaca isi berkas yang tidak diubah.
 */
@RunWith(AndroidJUnit4::class)
class TransactionAttachmentSaveTest {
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

    private fun draft(
        walletId: Long,
        categoryId: Long,
        note: String = "makan",
        newAttachments: List<AttachmentFile> = emptyList(),
        removedAttachmentIds: Set<Long> = emptySet(),
    ) = TransactionDraft(
        type = TxType.EXPENSE,
        amount = Money(50_000),
        walletId = walletId,
        toWalletId = null,
        categoryId = categoryId,
        note = note,
        occurredAt = System.currentTimeMillis(),
        newAttachments = newAttachments,
        removedAttachmentIds = removedAttachmentIds,
    )

    private fun photo(name: String, size: Int) = AttachmentFile(name, "image/jpeg", ByteArray(size) { (it % 199).toByte() })

    @Test
    fun ubahCatatan_membiarkanSemuaLampiran() = runBlocking {
        categories.seedDefaults { it }
        val tunai = wallets.create(WalletDraft("Tunai", WalletType.CASH, Money(1_000_000), null))
        val food = categoryId("expense_food")
        val first = photo("a.jpg", 1 shl 20)
        val txId = transactions.save(null, draft(tunai, food, newAttachments = listOf(first, photo("b.jpg", 1 shl 20))))
        val before = db.transactionAttachmentDao().idsOfTransaction(txId)

        transactions.save(txId, draft(tunai, food, note = "catatan baru"))

        assertEquals(before, db.transactionAttachmentDao().idsOfTransaction(txId))
        assertArrayEquals(first.bytes, transactions.attachmentFile(before.first())!!.bytes)
    }

    @Test
    fun hapusLampiranYangDitandai_hanyaItu() = runBlocking {
        categories.seedDefaults { it }
        val tunai = wallets.create(WalletDraft("Tunai", WalletType.CASH, Money(1_000_000), null))
        val food = categoryId("expense_food")
        val txId = transactions.save(
            null,
            draft(tunai, food, newAttachments = listOf(photo("a.jpg", 1 shl 20), photo("b.jpg", 1 shl 20))),
        )
        val ids = db.transactionAttachmentDao().idsOfTransaction(txId)

        transactions.save(txId, draft(tunai, food, removedAttachmentIds = setOf(ids.first())))

        assertEquals(listOf(ids.last()), db.transactionAttachmentDao().idsOfTransaction(txId))
        assertNull(transactions.attachmentFile(ids.first()))
    }

    @Test
    fun batasJumlahDihitungDariLampiranYangTersisa() = runBlocking {
        categories.seedDefaults { it }
        val tunai = wallets.create(WalletDraft("Tunai", WalletType.CASH, Money(1_000_000), null))
        val food = categoryId("expense_food")
        val txId = transactions.save(
            null,
            draft(tunai, food, newAttachments = listOf(photo("a.jpg", 1024), photo("b.jpg", 1024))),
        )
        val ids = db.transactionAttachmentDao().idsOfTransaction(txId)

        // 2 yang ada, 1 dihapus, 9 ditambah: total 10, masih boleh.
        transactions.save(
            txId,
            draft(tunai, food, removedAttachmentIds = setOf(ids.first()), newAttachments = List(9) { photo("n$it.jpg", 1024) }),
        )
        assertEquals(10, db.transactionAttachmentDao().idsOfTransaction(txId).size)

        // Kini sudah 10 yang tersisa, jadi menambah satu lagi ditolak.
        val key = assertThrows(UserMessageException::class.java) {
            runBlocking { transactions.save(txId, draft(tunai, food, newAttachments = listOf(photo("x.jpg", 1024)))) }
        }.msg.key
        assertEquals(MsgKey.ATTACHMENT_TOO_MANY, key)
    }
}
