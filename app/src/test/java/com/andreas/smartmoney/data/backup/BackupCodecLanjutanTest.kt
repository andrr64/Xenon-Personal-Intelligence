package com.andreas.smartmoney.data.backup

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupCodecLanjutanTest {

    @Test
    fun `jumlah cicilan yang tidak sama dengan pokok ditambah bunga ditolak`() {
        val file = sampleFile().edit {
            copy(debts = debts.orEmpty().map { if (it.id == 3L) it.copy(amount = 358_335L) else it })
        }

        assertEquals(MsgKey.BACKUP_DEBT_INVALID, errorOf { validate(file) })
    }

    @Test
    fun `cicilan yang tidak lengkap terhadap jangka waktu ditolak`() {
        val file = sampleFile().edit { copy(debts = debts.orEmpty().filter { it.id != 3L }) }

        assertEquals(MsgKey.BACKUP_DEBT_INVALID, errorOf { validate(file) })
    }

    @Test
    fun `rencana pemasukan dengan bulan mulai setelah bulan akhir ditolak`() {
        val file = sampleFile().edit {
            copy(incomePlans = listOf(IncomePlanDto(id = 1, label = "Gaji", amount = 1L, startMonth = 202612, endMonth = 202610, createdAt = 1L)))
        }

        assertEquals(MsgKey.BACKUP_INCOME_INVALID, errorOf { validate(file) })
    }

    @Test
    fun `kontainer versi 1 lolos pemeriksaan versi dan versi tak dikenal ditolak`() {
        // m = 0 di luar batas, jadi berkas ditolak sebelum Argon2 dijalankan. Yang diuji hanya pemeriksaan versi.
        val v1 = containerHeader(version = 1)
        val v2 = containerHeader(version = 2)

        assertEquals(MsgKey.BACKUP_FILE_INVALID, errorOf { BackupCrypto.decrypt(v1, "rahasia".toCharArray()) })
        assertEquals(MsgKey.BACKUP_VERSION_UNSUPPORTED, errorOf { BackupCrypto.decrypt(v2, "rahasia".toCharArray()) })
    }

    @Test
    fun `berkas v3 dengan transaksi berulang lolos validasi`() {
        validate(v3WithRecurring())
    }

    @Test
    fun `berkas v3 yang tidak memuat transaksi berulang ditolak`() {
        val file = sampleFile().copy(version = 3)

        assertEquals(MsgKey.BACKUP_FILE_INVALID, errorOf { validate(file) })
    }

    @Test
    fun `kejadian yang mengacu ke aturan tidak ada ditolak`() {
        val file = v3WithRecurring().edit {
            copy(recurringPostings = listOf(RecurringPostingDto(id = 1L, ruleId = 99L, period = 202610, transactionId = 1L, postedAt = 1L)))
        }

        assertEquals(MsgKey.BACKUP_RECURRING_INVALID, errorOf { validate(file) })
    }

    @Test
    fun `aturan dengan kategori yang tidak sejenis dengan jenisnya ditolak`() {
        // Pemasukan memakai kategori pengeluaran (id 2, Tagihan).
        val file = v3WithRecurring().edit {
            copy(recurringRules = recurringRules.orEmpty().map { it.copy(categoryId = 2L) })
        }

        assertEquals(MsgKey.BACKUP_RECURRING_INVALID, errorOf { validate(file) })
    }

    @Test
    fun `aturan tanpa kategori atau dengan tanggal di luar 1 sampai 31 ditolak`() {
        val noCategory = v3WithRecurring().edit {
            copy(recurringRules = recurringRules.orEmpty().map { it.copy(categoryId = null) })
        }
        val badDay = v3WithRecurring().edit {
            copy(recurringRules = recurringRules.orEmpty().map { it.copy(dayOfMonth = 32) })
        }

        assertEquals(MsgKey.BACKUP_RECURRING_INVALID, errorOf { validate(noCategory) })
        assertEquals(MsgKey.BACKUP_RECURRING_INVALID, errorOf { validate(badDay) })
    }

    @Test
    fun `berkas v6 dengan aksi bayar lolos validasi dan total kekayaan tetap`() {
        assertEquals(Money(1_106_667L), validate(v6WithPayments()).preview.netWorth)
    }

    @Test
    fun `berkas v6 yang tidak memuat aksi bayar ditolak`() {
        val file = v6WithPayments().edit { copy(debtPayments = null) }

        assertEquals(MsgKey.BACKUP_FILE_INVALID, errorOf { validate(file) })
    }

    @Test
    fun `hutang lunas harus tertutup penuh oleh bagian pembayarannya`() {
        val file = v6WithPayments().edit {
            copy(
                transactions = transactions.map { if (it.id == 2L) it.copy(amount = 100_000L) else it },
                debtPayments = debtPayments.orEmpty().map { it.copy(amount = 100_000L) },
            )
        }

        assertEquals(MsgKey.BACKUP_DEBT_PAYMENT_INVALID, errorOf { validate(file) })
    }
}
