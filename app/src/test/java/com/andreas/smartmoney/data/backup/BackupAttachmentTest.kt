package com.andreas.smartmoney.data.backup

import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMessageException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import java.util.Base64

class BackupAttachmentTest {
    private val pdf = ByteArray(2048) { (it % 251).toByte() }

    private fun attachment(
        transactionId: Long = 1L,
        sizeBytes: Long = pdf.size.toLong(),
    ) = AttachmentDto(
        id = 1L,
        transactionId = transactionId,
        fileName = "struk.pdf",
        mimeType = "application/pdf",
        sizeBytes = sizeBytes,
        dataBase64 = Base64.getEncoder().encodeToString(pdf),
        createdAt = 1L,
    )

    /** Berkas kecil yang lengkap: satu dompet, satu kategori, satu transaksi, dan tabel lain kosong. */
    private fun file(
        version: Int = 5,
        attachments: List<AttachmentDto>? = listOf(attachment()),
    ) = BackupFile(
        format = "smartmoney-backup",
        version = version,
        createdAt = 1_760_000_000_000L,
        appVersion = "0.4.7",
        data = BackupData(
            wallets = listOf(WalletDto(id = 1, name = "Tunai", type = "CASH", initialBalance = 0L, createdAt = 1L)),
            categories = listOf(CategoryDto(id = 1, name = "Makan", kind = "EXPENSE", iconKey = "food", createdAt = 1L)),
            transactions = listOf(
                TransactionDto(
                    id = 1L,
                    type = "EXPENSE",
                    amount = 50_000L,
                    walletId = 1L,
                    categoryId = 1L,
                    occurredAt = 1_760_000_000_000L,
                    createdAt = 1L,
                    updatedAt = 1L,
                ),
            ),
            incomePlans = emptyList(),
            debtPlans = emptyList(),
            debts = emptyList(),
            recurringRules = emptyList(),
            recurringPostings = emptyList(),
            expensePlans = emptyList(),
            attachments = attachments,
        ),
    )

    private fun keyOf(block: () -> Unit): MsgKey? = try {
        block()
        null
    } catch (e: UserMessageException) {
        e.msg.key
    }

    @Test
    fun `lampiran v5 lolos validasi dan isinya utuh setelah dikodekan lalu dibaca`() {
        val decoded = BackupCodec.decode(BackupCodec.encode(file()))

        BackupValidator.validate(decoded, encrypted = false)
        assertArrayEquals(pdf, Base64.getDecoder().decode(decoded.data.attachments!!.single().dataBase64))
    }

    @Test
    fun `lampiran yang mengacu ke transaksi yang tidak ada di berkas ditolak`() {
        assertEquals(
            MsgKey.BACKUP_ATTACHMENT_INVALID,
            keyOf { BackupValidator.validate(file(attachments = listOf(attachment(transactionId = 99L))), encrypted = false) },
        )
    }

    @Test
    fun `ukuran yang tidak sesuai dengan isi base64 ditolak`() {
        assertEquals(
            MsgKey.BACKUP_ATTACHMENT_INVALID,
            keyOf { BackupValidator.validate(file(attachments = listOf(attachment(sizeBytes = 7L))), encrypted = false) },
        )
    }

    @Test
    fun `berkas v5 yang tidak memuat lampiran dianggap tidak lengkap`() {
        assertEquals(
            MsgKey.BACKUP_FILE_INVALID,
            keyOf { BackupValidator.validate(file(attachments = null), encrypted = false) },
        )
    }

    @Test
    fun `berkas v4 tanpa lampiran tetap dibuka dengan lampiran kosong`() {
        val payload = BackupValidator.validate(file(version = 4, attachments = null), encrypted = false)
        assertEquals(1, payload.preview.transactionCount)
    }

    @Test
    fun `berkas v5 dengan lampiran yang benar lolos validasi`() {
        try {
            BackupValidator.validate(file(), encrypted = false)
        } catch (e: UserMessageException) {
            fail("Berkas v5 yang benar tidak boleh ditolak: ${e.msg.key}")
        }
    }
}
