package com.andreas.smartmoney.data.backup

import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMessageException
import java.time.LocalDate

internal val firstDue = LocalDate.of(2026, 11, 15)

/**
 * Berkas v2 yang lengkap: satu rencana cicilan 3 kali (pokok 1.000.000, bunga 2,5% per bulan, total bunga
 * 75.000, total bayar 1.075.000), cicilan pertama sudah dilunasi lewat transaksi 2, dan satu hutang sekali
 * yang belum lunas.
 */
internal fun sampleFile(): BackupFile = BackupFile(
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
internal val v1Json = """

/** Berkas v3: sampleFile ditambah satu aturan gaji berulang dan satu kejadiannya yang sudah tercatat. */
internal fun v3WithRecurring(): BackupFile = sampleFile().copy(version = 3).edit {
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

/**
 * Berkas v6 lengkap: setiap tabel yang diwajibkan versi sebelumnya juga ada (lampiran, rencana pengeluaran, dan
 * transaksi berulang kosong). Pelunasan hutang 1 memakai satu aksi bayar, bukan tautan lama.
 */
internal fun v6WithPayments(): BackupFile = sampleFile().copy(version = 6).edit {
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

internal fun validate(file: BackupFile): BackupPayload = BackupValidator.validate(file, encrypted = false)

internal fun BackupFile.edit(block: BackupData.() -> BackupData): BackupFile = copy(data = data.block())

internal fun errorOf(block: () -> Unit): MsgKey {
    try {
        block()
    } catch (e: UserMessageException) {
        return e.msg.key
    }
    throw AssertionError("Seharusnya ditolak, tetapi berhasil")
}

internal fun tx(id: Long, type: String, amount: Long, categoryId: Long?, walletId: Long = 1L) = TransactionDto(
    id = id, type = type, amount = amount, walletId = walletId, categoryId = categoryId,
    occurredAt = 1L, createdAt = 1L, updatedAt = 1L,
)

internal fun cicilan(id: Long, no: Int, amount: Long, due: LocalDate, paymentTransactionId: Long? = null) = DebtDto(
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

internal fun containerHeader(version: Int): ByteArray {
    val bytes = ByteArray(BackupCrypto.HEADER_LEN + 16)
    "SMBK".toByteArray(Charsets.US_ASCII).copyInto(bytes)
    bytes[4] = version.toByte()
    bytes[5] = 1
    return bytes
}
