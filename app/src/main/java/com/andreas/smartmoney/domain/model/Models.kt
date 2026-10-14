package com.andreas.smartmoney.domain.model

import com.andreas.smartmoney.core.money.Money

enum class WalletType(val label: String) {
    CASH("Tunai"),
    BANK("Rekening bank"),
    EWALLET("E-wallet"),
    SAVINGS("Tabungan"),
    OTHER("Lainnya"),
}

enum class TxType(val label: String) {
    INCOME("Pemasukan"),
    EXPENSE("Pengeluaran"),
    TRANSFER("Transfer"),
}

enum class CategoryKind { INCOME, EXPENSE }

data class Wallet(
    val id: Long,
    val name: String,
    val type: WalletType,
    val colorHex: String?,
    val isArchived: Boolean,
)

data class WalletWithBalance(val wallet: Wallet, val balance: Money)

data class WalletDraft(
    val name: String,
    val type: WalletType,
    val initialBalance: Money,
    val colorHex: String?,
)

data class Category(
    val id: Long,
    val name: String,
    val kind: CategoryKind,
    val iconKey: String,
    val colorHex: String?,
    val systemKey: String?,
    val isArchived: Boolean,
)

data class TransactionRecord(
    val id: Long,
    val type: TxType,
    val amount: Money,
    val walletId: Long,
    val toWalletId: Long?,
    val categoryId: Long?,
    val note: String,
    val occurredAt: Long,
    val createdAt: Long,
    val updatedAt: Long,
)

data class TransactionDraft(
    val type: TxType,
    val amount: Money,
    val walletId: Long,
    val toWalletId: Long?,
    val categoryId: Long?,
    val note: String,
    val occurredAt: Long,
)

/** Baris daftar transaksi, sudah digabung dengan nama wallet dan kategori. */
data class TransactionItem(
    val id: Long,
    val type: TxType,
    val amount: Money,
    val occurredAt: Long,
    val note: String,
    val walletId: Long,
    val walletName: String,
    val toWalletId: Long?,
    val toWalletName: String?,
    val categoryId: Long?,
    val categoryName: String?,
    val iconKey: String?,
    val colorHex: String?,
)

/** Baris ringkas untuk statistik. */
data class StatRow(
    val type: TxType,
    val amount: Money,
    val occurredAt: Long,
    val categoryId: Long?,
    val categoryName: String?,
    val iconKey: String?,
    val colorHex: String?,
)

data class QuarterTotals(val income: List<Money>, val expense: List<Money>) {
    companion object {
        val EMPTY = QuarterTotals(List(4) { Money.ZERO }, List(4) { Money.ZERO })
    }
}

data class TxFilter(
    val type: TxType? = null,
    val walletId: Long? = null,
    val range: TimeRange = TimeRange.ALL,
)

data class TimeRange(val fromMillis: Long, val toMillis: Long) {
    companion object {
        val ALL = TimeRange(0L, Long.MAX_VALUE)
    }
}

enum class AiProviderId(val label: String, val defaultBaseUrl: String?) {
    OPENAI("OpenAI", "https://api.openai.com/v1"),
    GEMINI("Google Gemini", "https://generativelanguage.googleapis.com"),
    CLAUDE("Anthropic Claude", "https://api.anthropic.com"),
    OPENROUTER("OpenRouter", "https://openrouter.ai/api/v1"),
    CUSTOM_OPENAI("Kustom (kompatibel OpenAI)", null),
}

enum class CredentialStatus(val label: String) {
    ACTIVE("Aktif"),
    COOLING_DOWN("Cooldown"),
    EXHAUSTED("Kuota habis"),
    INVALID("Tidak valid"),
}

data class AiCredential(
    val id: Long,
    val provider: AiProviderId,
    val label: String,
    val apiKey: String,
    val baseUrl: String?,
    val priority: Int,
    val enabled: Boolean,
    val status: CredentialStatus,
    val cooldownUntil: Long?,
    val failCount: Int,
    val lastError: String?,
) {
    /** API key tidak boleh ikut tercetak lewat toString (dokumen 05 §3). */
    override fun toString(): String = "AiCredential(id=$id, provider=$provider, label=$label)"
}

data class AiConfig(val activeProvider: AiProviderId, val model: String?)

data class AiTestResult(
    val ok: Boolean,
    val message: String,
    val model: String?,
    val latencyMs: Long?,
)

/** Jenis rahasia cadangan. Disimpan di header berkas agar pemulihan tidak menebak. */
enum class BackupSecretKind(val code: Int) {
    RECOVERY_CODE(1),
    PASSWORD(2),
}

interface OpenedBackup {
    val preview: BackupPreview
}

data class BackupPreview(
    val createdAt: Long,
    val walletCount: Int,
    val categoryCount: Int,
    val transactionCount: Int,
    val credentialCount: Int,
    val earliestMillis: Long?,
    val latestMillis: Long?,
    val netWorth: Money,
    val encrypted: Boolean,
)

/** Pilihan tema tampilan. SYSTEM mengikuti pengaturan terang/gelap ponsel. */
enum class ThemeMode(val label: String, val hint: String) {
    SYSTEM("Ikuti sistem", "Terang atau gelap mengikuti pengaturan ponsel"),
    LIGHT("Terang", "Latar kertas terang"),
    DARK("Gelap", "Latar gelap, nyaman untuk malam hari"),
}
