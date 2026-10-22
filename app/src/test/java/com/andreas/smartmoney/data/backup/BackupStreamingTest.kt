package com.andreas.smartmoney.data.backup

import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMessageException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Base64

/**
 * Jalur JSON bertahap (aliran) untuk ekspor dan impor: keluarannya sama dengan jalur lama. Jalur terenkripsi memakai
 * Argon2 yang native, jadi diuji di perangkat (`BackupStreamingDeviceTest`).
 */
class BackupStreamingTest {
    /** Lampiran cukup besar supaya penulisan melewati beberapa blok buffer. */
    private val pdf = ByteArray(300_000) { (it * 31 % 251).toByte() }

    private fun file(): BackupFile = BackupFile(
        format = FORMAT,
        version = BACKUP_JSON_VERSION,
        createdAt = 1_760_000_000_000L,
        appVersion = "0.4.11",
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
            attachments = listOf(
                AttachmentDto(
                    id = 1L,
                    transactionId = 1L,
                    fileName = "struk.pdf",
                    mimeType = "application/pdf",
                    sizeBytes = pdf.size.toLong(),
                    dataBase64 = Base64.getEncoder().encodeToString(pdf),
                    createdAt = 1L,
                ),
            ),
        ),
    )

    private fun keyOf(block: () -> Unit): MsgKey? = try {
        block()
        null
    } catch (e: UserMessageException) {
        e.msg.key
    }

    @Test
    fun `jalur aliran menghasilkan byte yang sama dengan encode lama`() {
        val buffer = ByteArrayOutputStream()
        BackupCodec.encodeTo(file(), buffer)

        assertArrayEquals(BackupCodec.encode(file()), buffer.toByteArray())
    }

    @Test
    fun `decodeFrom membaca hasil encode dan isinya utuh`() {
        val decoded = BackupCodec.decodeFrom(ByteArrayInputStream(BackupCodec.encode(file())))

        assertEquals(file(), decoded)
    }
}
