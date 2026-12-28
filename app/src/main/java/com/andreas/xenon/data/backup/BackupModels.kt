package com.andreas.xenon.data.backup

import com.andreas.xenon.domain.model.BackupPreview
import com.andreas.xenon.domain.model.OpenedBackup
import kotlinx.serialization.Serializable

/** Format JSON berversi (dokumen 04 §5.1). Field tak dikenal diabaikan agar versi lama tahan terhadap field baru. */
@Serializable
data class BackupFile(
    val format: String,
    val version: Int,
    val createdAt: Long,
    val appVersion: String,
    val data: BackupData,
    /** Metadata standar wajib untuk v7+. Null di berkas lama v1–v6. */
    val metadata: BackupMetadata? = null,
)

@Serializable
data class BackupData(
    val wallets: List<WalletDto>,
    val categories: List<CategoryDto>,
    val transactions: List<TransactionDto>,
    /** Null di berkas v1. Berkas v2 wajib memuatnya; lihat [BackupValidator]. */
    val incomePlans: List<IncomePlanDto>? = null,
    val debtPlans: List<DebtPlanDto>? = null,
    val debts: List<DebtDto>? = null,
    /** Null di berkas v1 dan v2. Berkas v3 wajib memuatnya. */
    val recurringRules: List<RecurringRuleDto>? = null,
    val recurringPostings: List<RecurringPostingDto>? = null,
    /** Null di berkas sebelum v4. Berkas v4 wajib memuatnya; lihat [BackupValidator]. */
    val expensePlans: List<ExpensePlanDto>? = null,
    /** Null di berkas sebelum v5. Berkas v5 wajib memuatnya; lihat [BackupValidator]. */
    val attachments: List<AttachmentDto>? = null,
    /** Null di berkas sebelum v6. Berkas v6 wajib memuatnya. Berkas lama diubah lewat [BackupValidator]. */
    val debtPaymentBatches: List<DebtPaymentBatchDto>? = null,
    val debtPayments: List<DebtPaymentDto>? = null,
    val credentials: List<CredentialDto>? = null,
    /**
     * Impian dan batas pengeluaran. Ditambahkan di dalam format v6 sebagai bidang opsional: versi lama mengabaikannya
     * (ignoreUnknownKeys), dan berkas lama tidak memuatnya (null), sehingga data yang ada tidak dihapus saat dipulihkan.
     */
    val goals: List<GoalDto>? = null,
    val spendLimits: List<SpendLimitDto>? = null,
    /**
     * Pengurangan nominal proyeksi Masa depan. Bidang opsional di dalam v6: berkas lama tidak memuatnya dan dianggap
     * tanpa pengurangan. Pengurangan menempel pada hutang dan rencana yang ikut diganti saat dipulihkan, jadi tabelnya
     * selalu diganti, tidak dibiarkan apa adanya.
     */
    val monthReductions: List<MonthReductionDto> = emptyList(),
    /**
     * Alokasi nominal per kategori untuk transaksi multi-kategori. Bidang opsional di dalam v6: berkas lama tidak
     * memuatnya (null) sehingga saat dipulihkan diisi satu baris per transaksi dari [TransactionDto.categoryId].
     */
    val transactionCategories: List<TransactionCategoryDto>? = null,
)

/** Rincian alokasi nominal per kategori untuk transaksi multi-kategori. Lihat [com.andreas.xenon.data.db.TransactionCategoryEntity]. */
@Serializable
data class TransactionCategoryDto(
    val id: Long,
    val transactionId: Long,
    val categoryId: Long,
    val amount: Long,
)

/**
 * Pengurangan nominal satu item pada satu bulan proyeksi. [kind] berisi nama ForecastItemKind; [month] berbentuk yyyyMM.
 * Bidang opsional, jadi versi lama mengabaikannya (ignoreUnknownKeys).
 */
@Serializable
data class MonthReductionDto(
    val kind: String,
    val itemId: Long,
    val month: Int,
    val amount: Long,
)

/** Impian. Foto ikut dalam bentuk Base64 bila ada. Lihat [com.andreas.xenon.data.db.GoalEntity]. */
@Serializable
data class GoalDto(
    val id: Long,
    val title: String,
    val description: String,
    val amount: Long,
    val priority: String,
    val targetMonth: Int? = null,
    val targetEpochDay: Long? = null,
    val createdAt: Long,
    val photoMimeType: String? = null,
    val photoBase64: String? = null,
)

/** Batas pengeluaran per kategori. Lihat [com.andreas.xenon.data.db.SpendLimitEntity]. */
@Serializable
data class SpendLimitDto(
    val id: Long,
    val categoryId: Long,
    val amount: Long,
    val period: String,
    val createdAt: Long,
    val anchorDay: Int? = null,
    val anchorEpochDay: Long? = null,
)

/** Aksi bayar hutang (induk). Lihat [com.andreas.xenon.data.db.DebtPaymentBatchEntity]. */
@Serializable
data class DebtPaymentBatchDto(
    val id: Long,
    val label: String,
    val createdAt: Long,
)

/** Bagian pembayaran satu hutang (anak aksi bayar). Lihat [com.andreas.xenon.data.db.DebtPaymentEntity]. */
@Serializable
data class DebtPaymentDto(
    val id: Long,
    val batchId: Long,
    val debtId: Long,
    val transactionId: Long,
    val amount: Long,
    val paidAt: Long,
)

/** Lampiran transaksi. Isi file disimpan sebagai base64 karena JSON tidak punya tipe biner. */
@Serializable
data class AttachmentDto(
    val id: Long,
    val transactionId: Long,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val dataBase64: String,
    val createdAt: Long,
)

@Serializable
data class WalletDto(
    val id: Long,
    val name: String,
    val type: String,
    val initialBalance: Long,
    val currency: String = "IDR",
    val colorHex: String? = null,
    val isArchived: Boolean = false,
    val createdAt: Long,
)

@Serializable
data class CategoryDto(
    val id: Long,
    val name: String,
    val kind: String,
    val iconKey: String,
    val colorHex: String? = null,
    val systemKey: String? = null,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long,
)

@Serializable
data class TransactionDto(
    val id: Long,
    val type: String,
    val amount: Long,
    val walletId: Long,
    val toWalletId: Long? = null,
    val categoryId: Long? = null,
    val note: String = "",
    val occurredAt: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val source: String = "USER",
    /** Mata uang dan kurs asal. Null di berkas sebelum mata uang ada (dianggap rupiah). Bidang opsional, jadi versi lama mengabaikannya. */
    val currency: String? = null,
    val originalAmount: Long? = null,
    val idrPerUnit: String? = null,
    val rateSource: String? = null,
)

@Serializable
data class IncomePlanDto(
    val id: Long,
    val label: String,
    val amount: Long,
    val startMonth: Int,
    val endMonth: Int,
    val createdAt: Long,
    /** Bulan nonaktif dalam bentuk yyyyMM. Kosong di berkas sebelum v4. */
    val inactiveMonths: List<Int> = emptyList(),
)

@Serializable
data class ExpensePlanDto(
    val id: Long,
    val label: String,
    val amount: Long,
    val startMonth: Int,
    val endMonth: Int,
    val createdAt: Long,
    val inactiveMonths: List<Int> = emptyList(),
)

@Serializable
data class RecurringRuleDto(
    val id: Long,
    val type: String,
    val title: String,
    val amount: Long,
    val walletId: Long,
    val categoryId: Long?,
    val startMonth: Int,
    val endMonth: Int,
    val dayOfMonth: Int,
    val createdAt: Long,
)

@Serializable
data class RecurringPostingDto(
    val id: Long,
    val ruleId: Long,
    val period: Int,
    val transactionId: Long?,
    val postedAt: Long,
)

@Serializable
data class DebtPlanDto(
    val id: Long,
    val title: String,
    val description: String,
    val creditor: String,
    val category: String,
    val urgency: String,
    val principal: Long,
    val interestBps: Int,
    val tenor: Int,
    val firstDueEpochDay: Long,
    val createdAt: Long,
)

@Serializable
data class DebtDto(
    val id: Long,
    val planId: Long? = null,
    val installmentNo: Int? = null,
    val title: String,
    val description: String,
    val creditor: String,
    val urgency: String,
    val amount: Long,
    val dueEpochDay: Long,
    val paidAt: Long? = null,
    /**
     * Hanya dibaca dari berkas v5 dan sebelumnya, lalu diubah menjadi [DebtPaymentDto] oleh [BackupValidator].
     * Tidak pernah ditulis lagi; di berkas v6 nilainya selalu null.
     */
    val paymentTransactionId: Long? = null,
    val createdAt: Long,
    /**
     * Bulan (yyyyMM) saat hutang ini dinonaktifkan di proyeksi Masa depan. Bidang opsional: berkas yang tidak memuatnya
     * berarti tidak ada bulan nonaktif, dan versi yang tidak mengenalnya mengabaikannya.
     */
    val offMonths: List<Int> = emptyList(),
)

@Serializable
data class CredentialDto(
    val provider: String,
    val label: String,
    val apiKey: String,
    val baseUrl: String? = null,
    val priority: Int,
)

/** Hasil pembukaan berkas yang sudah tervalidasi. Dipakai langsung oleh restore. */
class BackupPayload(
    val data: BackupData,
    override val preview: BackupPreview,
    val metadata: BackupMetadata? = null,
) : OpenedBackup {
    internal fun carries(table: BackupTable): Boolean = metadata?.tables?.contains(table.key) ?: data.carries(table)
}

/** Tabel yang ikut cadangan (dokumen 04 §8, 09 §4). */
internal enum class BackupTable(val key: String) {
    WALLETS("wallets"),
    CATEGORIES("categories"),
    TRANSACTIONS("transactions"),
    TRANSACTION_ATTACHMENTS("attachments"),
    TRANSACTION_CATEGORIES("transactionCategories"),
    INCOME_PLANS("incomePlans"),
    EXPENSE_PLANS("expensePlans"),
    DEBT_PLANS("debtPlans"),
    DEBTS("debts"),
    DEBT_PAYMENT_BATCHES("debtPaymentBatches"),
    DEBT_PAYMENTS("debtPayments"),
    RECURRING_RULES("recurringRules"),
    RECURRING_POSTINGS("recurringPostings"),
    GOALS("goals"),
    SPEND_LIMITS("spendLimits"),
    MONTH_REDUCTIONS("monthReductions"),
}

/**
 * Urutan isi ulang: induk sebelum anak, karena kolom FK memakai RESTRICT. Hutang mengacu ke rencana (planId).
 * Bagian pembayaran mengacu ke aksi bayar, hutang, dan transaksi, jadi ditulis sesudah ketiganya.
 * Penghapusan memakai kebalikannya: anak dihapus dulu.
 */
internal val RESTORE_INSERT_ORDER: List<BackupTable> = listOf(
    BackupTable.WALLETS,
    BackupTable.CATEGORIES,
    BackupTable.SPEND_LIMITS,
    BackupTable.TRANSACTIONS,
    // Lampiran dan rincian kategori mengacu ke transaksi, jadi harus diisi sesudahnya.
    BackupTable.TRANSACTION_ATTACHMENTS,
    BackupTable.TRANSACTION_CATEGORIES,
    BackupTable.INCOME_PLANS,
    BackupTable.EXPENSE_PLANS,
    BackupTable.DEBT_PLANS,
    BackupTable.DEBTS,
    BackupTable.DEBT_PAYMENT_BATCHES,
    BackupTable.DEBT_PAYMENTS,
    BackupTable.GOALS,
    // Aturan sebelum kejadiannya, karena kejadian mengacu ke aturan.
    BackupTable.RECURRING_RULES,
    BackupTable.RECURRING_POSTINGS,
    // Tanpa FK, tetapi diisi sesudah hutang dan rencananya agar pengurangan selalu mengacu ke item yang sudah ada.
    BackupTable.MONTH_REDUCTIONS,
)

internal val RESTORE_DELETE_ORDER: List<BackupTable> = RESTORE_INSERT_ORDER.reversed()

/**
 * Apakah berkas ini memuat tabel [table]. Impian dan batas pengeluaran hanya ada di berkas yang menyertakannya; berkas
 * lama tidak memuatnya, dan tabel itu tidak boleh dikosongkan saat dipulihkan.
 */
internal fun BackupData.carries(table: BackupTable): Boolean = when (table) {
    BackupTable.GOALS -> goals != null
    BackupTable.SPEND_LIMITS -> spendLimits != null
    else -> true
}
