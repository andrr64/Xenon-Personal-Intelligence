package com.andreas.smartmoney.data.backup

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCodecTest {

    @Test
    fun `encode lalu decode menghasilkan berkas yang sama`() {
        val file = sampleFile()
        val encoded = BackupCodec.encode(file)

        assertEquals(file, BackupCodec.decode(encoded))
        val text = String(encoded, Charsets.UTF_8)
        assertTrue(text.contains("\"incomePlans\""))
        assertTrue(text.contains("\"debtPlans\""))
        assertTrue(text.contains("\"debts\""))
    }

    @Test
    fun `berkas v2 lengkap lolos validasi dan pelunasan ikut total kekayaan`() {
        val payload = validate(sampleFile())

        // 1.000.000 + 500.000 − 358.333 (cicilan 1 dilunasi) − 35.000
        assertEquals(Money(1_106_667L), payload.preview.netWorth)
        assertEquals(3, payload.preview.transactionCount)
    }

    @Test
    fun `berkas v1 tanpa tiga tabel baru tetap dibuka dengan tabel kosong`() {
        val file = BackupCodec.decode(v1Json.toByteArray(Charsets.UTF_8))

        assertEquals(null, file.data.incomePlans)
        assertEquals(null, file.data.debts)
        val payload = validate(file)
        assertEquals(Money(65_000L), payload.preview.netWorth)
    }

    @Test
    fun `field tak dikenal dari versi lebih baru diabaikan`() {
        val withExtra = v1Json.replace("\"appVersion\":\"1.0.0\",", "\"appVersion\":\"1.0.0\",\"fiturBaru\":true,")
        assertTrue(withExtra.contains("fiturBaru"))

        assertEquals(65_000L, validate(BackupCodec.decode(withExtra.toByteArray())).preview.netWorth.minor)
    }

    @Test
    fun `berkas v2 yang tidak memuat tabel hutang ditolak`() {
        val file = sampleFile().edit { copy(debts = null) }

        assertEquals(MsgKey.BACKUP_FILE_INVALID, errorOf { validate(file) })
    }

    @Test
    fun `field wajib yang hilang di tabel hutang membuat berkas rusak`() {
        // Kolom title tidak ada, padahal wajib.
        val json = """
            {"format":"smartmoney-backup","version":2,"createdAt":1,"appVersion":"x","data":{
              "wallets":[],"categories":[],"transactions":[],"incomePlans":[],"debtPlans":[],
              "debts":[{"id":1,"description":"","creditor":"Teman","urgency":"PRIMER","amount":1,
                        "dueEpochDay":1,"createdAt":1}]}}
        """.trimIndent()

        assertEquals(MsgKey.BACKUP_FILE_CORRUPT, errorOf { BackupCodec.decode(json.toByteArray()) })
    }

    @Test
    fun `versi berkas yang lebih baru ditolak`() {
        val file = sampleFile().copy(version = 7)

        assertEquals(MsgKey.BACKUP_VERSION_NEWER, errorOf { validate(file) })
    }

    @Test
    fun `pelunasan yang mengacu ke transaksi tidak ada ditolak`() {
        val file = sampleFile().edit {
            copy(debts = debts.orEmpty().map { if (it.id == 1L) it.copy(paymentTransactionId = 99L) else it })
        }

        assertEquals(MsgKey.BACKUP_DEBT_LINK_MISSING, errorOf { validate(file) })
    }

    @Test
    fun `pelunasan harus pengeluaran dengan jumlah sama dengan hutang`() {
        val file = sampleFile().edit {
            copy(transactions = transactions.map { if (it.id == 2L) it.copy(amount = 1L) else it })
        }

        assertEquals(MsgKey.BACKUP_DEBT_PAYMENT_INVALID, errorOf { validate(file) })
    }

    @Test
    fun `dua hutang tidak boleh melunasi transaksi yang sama`() {
        val file = sampleFile().edit {
            copy(debts = debts.orEmpty().map { if (it.id == 2L) it.copy(paidAt = 1L, paymentTransactionId = 2L) else it })
        }

        assertEquals(MsgKey.BACKUP_DEBT_PAYMENT_INVALID, errorOf { validate(file) })
    }

    @Test
    fun `lunas tanpa transaksi diterima dan tidak mengubah total kekayaan`() {
        val file = sampleFile().edit {
            copy(debts = debts.orEmpty().map { if (it.id == 2L) it.copy(paidAt = 1L) else it })
        }

        assertEquals(Money(1_106_667L), validate(file).preview.netWorth)
    }

    @Test
    fun `transaksi pelunasan tanpa paidAt ditolak`() {
        val file = sampleFile().edit {
            copy(debts = debts.orEmpty().map { if (it.id == 1L) it.copy(paidAt = null) else it })
        }

        assertEquals(MsgKey.BACKUP_DEBT_PAYMENT_INVALID, errorOf { validate(file) })
    }

    @Test
    fun `cicilan yang mengacu ke rencana tidak ada ditolak`() {
        val file = sampleFile().edit {
            copy(debts = debts.orEmpty().map { if (it.id == 4L) it.copy(planId = 99L, installmentNo = 1) else it })
        }

        assertEquals(MsgKey.BACKUP_DEBT_LINK_MISSING, errorOf { validate(file) })
    }
}
