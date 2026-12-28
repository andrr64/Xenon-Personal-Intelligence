package com.andreas.xenon.data.backup

import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.UserMessageException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BackupCodecTest {
    private val firstDue = LocalDate.of(2026, 11, 15)

    /**
     * Berkas v2 yang lengkap: satu rencana cicilan 3 kali (pokok 1.000.000, bunga 2,5% per bulan, total bunga
     * 75.000, total bayar 1.075.000), cicilan pertama sudah dilunasi lewat transaksi 2, dan satu hutang sekali
     * yang belum lunas.
     */
    private fun sampleFile(): BackupFile = BackupFile(
        format = "smartmoney-backup",
        version = 2,
        createdAt = 1_760_000_000_000L,
        appVersion = "0.1.2",
        data = BackupData(
            wallets = listOf(WalletDto(id = 1, name = "Tunai", type = "CASH", initialBalance = 1_000_000L, createdAt = 1L)),
            categories = listOf(
                CategoryDto(id = 1, name = "Makan", kind = "EXPENSE", iconKey = "food", systemKey = "expense_food", createdAt = 1L),
                CategoryDto(id = 2, name = "Tagihan", kind = "EXPENSE", iconKey = "bills", systemKey = "expense_bills", createdAt = 1L),
                CategoryDto(id = 3, name = "Gaji", kind = "INCOME", iconKey = "salary", systemKey = "income_salary", createdAt = 1L),
            ),
            transactions = listOf(
                tx(1, "INCOME", 500_000L, categoryId = 3),
                tx(2, "EXPENSE", 358_333L, categoryId = 2),
                tx(3, "EXPENSE", 35_000L, categoryId = 1),
            ),
            incomePlans = listOf(
                IncomePlanDto(id = 1, label = "Gaji", amount = 5_000_000L, startMonth = 202610, endMonth = 202612, createdAt = 1L),
            ),
            debtPlans = listOf(
                DebtPlanDto(
                    id = 1, title = "Cicilan HP", description = "", creditor = "Toko", category = "BNPL",
                    urgency = "PRIMER", principal = 1_000_000L, interestBps = 250, tenor = 3,
                    firstDueEpochDay = firstDue.toEpochDay(), createdAt = 1L,
                ),
            ),
            debts = listOf(
                cicilan(1, 1, 358_333L, firstDue, paymentTransactionId = 2L),
                cicilan(2, 2, 358_333L, firstDue.plusMonths(1)),
                cicilan(3, 3, 358_334L, firstDue.plusMonths(2)),
                DebtDto(
                    id = 4, title = "Pinjaman teman", description = "", creditor = "Teman", urgency = "TERSIER",
                    amount = 300_000L, dueEpochDay = firstDue.toEpochDay(), createdAt = 1L,
                ),
            ),
        ),
    )

    /** Berkas v1 sebelum ada Future dan Hutang: tidak punya kunci income_plans, debt_plans, atau debts. */
    private val v1Json = """
        {"format":"smartmoney-backup","version":1,"createdAt":1760000000000,"appVersion":"1.0.0",
         "data":{
           "wallets":[{"id":1,"name":"Tunai","type":"CASH","initialBalance":100000,"currency":"IDR",
                       "colorHex":null,"isArchived":false,"createdAt":1760000000000}],
           "categories":[{"id":1,"name":"Makan","kind":"EXPENSE","iconKey":"food","colorHex":null,
                          "systemKey":"expense_food","isArchived":false,"sortOrder":0,"createdAt":1760000000000}],
           "transactions":[{"id":1,"type":"EXPENSE","amount":35000,"walletId":1,"toWalletId":null,"categoryId":1,
                            "note":"Makan siang","occurredAt":1760000000000,"createdAt":1760000000000,
                            "updatedAt":1760000000000,"source":"USER"}],
           "credentials":null}}
    """.trimIndent()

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
        val file = sampleFile().copy(version = BACKUP_JSON_VERSION + 1)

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

    /** Berkas v3: sampleFile ditambah satu aturan gaji berulang dan satu kejadiannya yang sudah tercatat. */
    private fun v3WithRecurring(): BackupFile = sampleFile().copy(version = 3).edit {
        copy(
            recurringRules = listOf(
                RecurringRuleDto(
                    id = 1L, type = "INCOME", title = "Gaji", amount = 500_000L, walletId = 1L, categoryId = 3L,
                    startMonth = 202610, endMonth = 202612, dayOfMonth = 5, createdAt = 1L,
                ),
            ),
            recurringPostings = listOf(RecurringPostingDto(id = 1L, ruleId = 1L, period = 202610, transactionId = 1L, postedAt = 1L)),
        )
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

    /**
     * Berkas v6 lengkap: setiap tabel yang diwajibkan versi sebelumnya juga ada (lampiran, rencana pengeluaran, dan
     * transaksi berulang kosong). Pelunasan hutang 1 memakai satu aksi bayar, bukan tautan lama.
     */
    private fun v6WithPayments(): BackupFile = sampleFile().copy(version = 6).edit {
        copy(
            attachments = emptyList(),
            expensePlans = emptyList(),
            recurringRules = emptyList(),
            recurringPostings = emptyList(),
            debts = debts.orEmpty().map { if (it.id == 1L) it.copy(paymentTransactionId = null) else it },
            debtPaymentBatches = listOf(DebtPaymentBatchDto(id = 1L, label = "Cicilan HP", createdAt = 1L)),
            debtPayments = listOf(
                DebtPaymentDto(id = 1L, batchId = 1L, debtId = 1L, transactionId = 2L, amount = 358_333L, paidAt = 1L),
            ),
        )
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

    private fun BackupFile.withDebt1OffMonths(months: List<Int>): BackupFile = edit {
        copy(debts = debts.orEmpty().map { if (it.id == 1L) it.copy(offMonths = months) else it })
    }

    @Test
    fun `bulan nonaktif hutang ikut berkas dan lolos validasi`() {
        val file = v6WithPayments().withDebt1OffMonths(listOf(202611, 202612))

        assertEquals(file, BackupCodec.decode(BackupCodec.encode(file)))
        assertEquals(Money(1_106_667L), validate(file).preview.netWorth)
    }

    @Test
    fun `bulan nonaktif hutang yang tidak valid atau ganda ditolak`() {
        val badMonth = v6WithPayments().withDebt1OffMonths(listOf(202613))
        val duplicate = v6WithPayments().withDebt1OffMonths(listOf(202611, 202611))

        assertEquals(MsgKey.BACKUP_DEBT_INVALID, errorOf { validate(badMonth) })
        assertEquals(MsgKey.BACKUP_DEBT_INVALID, errorOf { validate(duplicate) })
    }

    private fun BackupFile.withMonthReductions(rows: List<MonthReductionDto>): BackupFile = edit {
        copy(monthReductions = rows)
    }

    @Test
    fun `pengurangan proyeksi ikut berkas dan lolos validasi`() {
        val file = v6WithPayments().withMonthReductions(
            listOf(
                MonthReductionDto("DEBT", 1L, 202612, 400_000L),
                MonthReductionDto("INCOME_PLAN", 1L, 202611, 1_000_000L),
            ),
        )

        assertEquals(file, BackupCodec.decode(BackupCodec.encode(file)))
        validate(file)
    }

    @Test
    fun `pengurangan proyeksi dengan jenis tak dikenal, bulan tak valid, nominal nol, atau ganda ditolak`() {
        val unknownKind = v6WithPayments().withMonthReductions(listOf(MonthReductionDto("RUTIN", 1L, 202612, 1L)))
        val badMonth = v6WithPayments().withMonthReductions(listOf(MonthReductionDto("DEBT", 1L, 202613, 1L)))
        val zero = v6WithPayments().withMonthReductions(listOf(MonthReductionDto("DEBT", 1L, 202612, 0L)))
        val duplicate = v6WithPayments().withMonthReductions(
            listOf(MonthReductionDto("DEBT", 1L, 202612, 1L), MonthReductionDto("DEBT", 1L, 202612, 2L)),
        )

        listOf(unknownKind, badMonth, zero, duplicate).forEach {
            assertEquals(MsgKey.BACKUP_FILE_INVALID, errorOf { validate(it) })
        }
    }

    @Test
    fun `rincian multi-kategori ikut berkas dan jumlah tidak cocok ditolak`() {
        val validSplits = listOf(
            TransactionCategoryDto(id = 1L, transactionId = 3L, categoryId = 1L, amount = 20_000L),
            TransactionCategoryDto(id = 2L, transactionId = 3L, categoryId = 2L, amount = 15_000L),
        )
        val okFile = v6WithPayments().edit { copy(transactionCategories = validSplits) }
        assertEquals(okFile, BackupCodec.decode(BackupCodec.encode(okFile)))
        validate(okFile)

        val mismatch = v6WithPayments().edit {
            copy(
                transactionCategories = listOf(
                    TransactionCategoryDto(id = 1L, transactionId = 3L, categoryId = 1L, amount = 20_000L),
                    TransactionCategoryDto(id = 2L, transactionId = 3L, categoryId = 2L, amount = 10_000L),
                ),
            )
        }
        assertEquals(MsgKey.BACKUP_TX_DATA_INVALID, errorOf { validate(mismatch) })

        val wrongKind = v6WithPayments().edit {
            copy(
                transactionCategories = listOf(
                    TransactionCategoryDto(id = 1L, transactionId = 3L, categoryId = 3L, amount = 35_000L),
                ),
            )
        }
        assertEquals(MsgKey.BACKUP_CATEGORY_KIND_MISMATCH, errorOf { validate(wrongKind) })
    }

    private fun validate(file: BackupFile): BackupPayload = BackupValidator.validate(file, encrypted = false)

    private fun BackupFile.edit(block: BackupData.() -> BackupData): BackupFile = copy(data = data.block())

    private fun errorOf(block: () -> Unit): MsgKey {
        try {
            block()
        } catch (e: UserMessageException) {
            return e.msg.key
        }
        throw AssertionError("Seharusnya ditolak, tetapi berhasil")
    }

    private fun tx(id: Long, type: String, amount: Long, categoryId: Long?, walletId: Long = 1L) = TransactionDto(
        id = id, type = type, amount = amount, walletId = walletId, categoryId = categoryId,
        occurredAt = 1L, createdAt = 1L, updatedAt = 1L,
    )

    private fun cicilan(id: Long, no: Int, amount: Long, due: LocalDate, paymentTransactionId: Long? = null) = DebtDto(
        id = id,
        planId = 1L,
        installmentNo = no,
        title = "Cicilan HP",
        description = "",
        creditor = "Toko",
        urgency = "PRIMER",
        amount = amount,
        dueEpochDay = due.toEpochDay(),
        paidAt = paymentTransactionId?.let { 1_760_000_000_000L },
        paymentTransactionId = paymentTransactionId,
        createdAt = 1L,
    )

    private fun containerHeader(version: Int): ByteArray {
        val bytes = ByteArray(BackupCrypto.HEADER_LEN + 16)
        "SMBK".toByteArray(Charsets.US_ASCII).copyInto(bytes)
        bytes[4] = version.toByte()
        bytes[5] = 1
        return bytes
    }
}
