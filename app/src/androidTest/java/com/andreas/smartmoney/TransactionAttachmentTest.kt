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
import com.andreas.smartmoney.domain.model.CategoryKind
import com.andreas.smartmoney.domain.model.TransactionDraft
import com.andreas.smartmoney.domain.model.TxType
import com.andreas.smartmoney.domain.model.WalletDraft
import com.andreas.smartmoney.domain.model.WalletType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

/** Lampiran transaksi di Room sungguhan: simpan, ubah, hapus lalu batalkan, dan batas jumlah. */
@RunWith(AndroidJUnit4::class)
class TransactionAttachmentTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: AppDatabase
    private lateinit var wallets: WalletRepositoryImpl
    private lateinit var categories: CategoryRepositoryImpl
    private lateinit var transactions: TransactionRepositoryImpl
    private var walletId = 0L
    private var categoryId = 0L

    @Before
    fun setUp() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        wallets = WalletRepositoryImpl(db, SystemAppClock)
        categories = CategoryRepositoryImpl(db, SystemAppClock)
        transactions = TransactionRepositoryImpl(db, SystemAppClock)
        categories.seedDefaults { it }
        walletId = wallets.create(WalletDraft("Tunai", WalletType.CASH, Money(1_000_000), null))
        categoryId = categories.observe(CategoryKind.EXPENSE).first().first().id
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun draft(
        newAttachments: List<AttachmentFile> = emptyList(),
        removed: Set<Long> = emptySet(),
    ) = TransactionDraft(
        type = TxType.EXPENSE,
        amount = Money(50_000),
        walletId = walletId,
        toWalletId = null,
        categoryId = categoryId,
        note = "makan",
        occurredAt = Instant.parse("2026-10-17T06:00:00Z").toEpochMilli(),
        newAttachments = newAttachments,
        removedAttachmentIds = removed,
    )

    private fun struk(name: String, size: Int) = AttachmentFile(name, "application/pdf", ByteArray(size) { (it % 13).toByte() })

    @Test
    fun lampiranTersimpanBersamaTransaksiDanIsinyaUtuh() = runBlocking {
        val file = struk("struk.pdf", 4096)
        val txId = transactions.save(null, draft(listOf(file)))

        val listed = transactions.observeAttachments(txId).first()
        assertEquals(listOf("struk.pdf"), listed.map { it.fileName })
        assertEquals(4096L, listed.single().sizeBytes)
        assertArrayEquals(file.bytes, transactions.attachmentFile(listed.single().id)!!.bytes)
    }

    @Test
    fun hapusTransaksiLaluBatalkanMengembalikanLampiran() = runBlocking {
        val txId = transactions.save(null, draft(listOf(struk("a.pdf", 100), struk("b.pdf", 200))))

        val record = transactions.delete(txId)
        assertEquals(listOf("a.pdf", "b.pdf"), record.attachments.map { it.fileName })
        assertTrue(transactions.observeAttachments(txId).first().isEmpty())

        transactions.restore(record)
        assertEquals(listOf("a.pdf", "b.pdf"), transactions.observeAttachments(txId).first().map { it.fileName })
    }

    @Test
    fun ubahTransaksiMenghapusLampiranYangDitandaiDanMenambahYangBaru() = runBlocking {
        val txId = transactions.save(null, draft(listOf(struk("lama.pdf", 100), struk("tetap.pdf", 200))))
        val oldId = transactions.observeAttachments(txId).first().first { it.fileName == "lama.pdf" }.id

        transactions.save(txId, draft(listOf(struk("baru.pdf", 300)), removed = setOf(oldId)))

        assertEquals(listOf("tetap.pdf", "baru.pdf"), transactions.observeAttachments(txId).first().map { it.fileName })
    }

    @Test
    fun lebihDariBatasJumlahDitolakDanTidakAdaYangTersimpan() = runBlocking {
        val tooMany = (1..11).map { struk("f$it.pdf", 10) }
        try {
            transactions.save(null, draft(tooMany))
            fail("Seharusnya ditolak karena melebihi batas jumlah lampiran")
        } catch (e: UserMessageException) {
            assertEquals(MsgKey.ATTACHMENT_TOO_MANY, e.msg.key)
        }
        // Penyimpanan dibatalkan seluruhnya: transaksi pun tidak ikut tersimpan.
        assertEquals(0, db.transactionDao().all().size)
    }
}
