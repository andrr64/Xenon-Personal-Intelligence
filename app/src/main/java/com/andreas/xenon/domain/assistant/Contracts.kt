package com.andreas.xenon.domain.assistant

import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.result.UserMsg
import com.andreas.xenon.domain.model.Category
import com.andreas.xenon.domain.model.TxType
import com.andreas.xenon.domain.model.Wallet
import com.andreas.xenon.domain.model.WalletType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/*
 * Kontrak inti asisten (ADR-013). Berkas ini tidak boleh bergantung pada Android, suara, atau
 * bahasa tertentu: ia hanya mendefinisikan "apa itu kemampuan", "apa itu permintaan", dan "apa itu hasil".
 */

/** Dari mana ucapan berasal. Hanya untuk pencatatan kejadian; tidak memengaruhi perilaku. */
enum class InputSource { VOICE, TEXT }

data class Utterance(val text: String, val source: InputSource)

enum class ParamType { AMOUNT, TEXT, ENUM, DATE, INTEGER }

data class ToolParam(
    val name: String,
    val description: String,
    val type: ParamType,
    val required: Boolean,
    val enumValues: List<String> = emptyList(),
    /** Batas untuk [ParamType.INTEGER]. */
    val range: IntRange? = null,
)

/**
 * Tingkat dampak sebuah kemampuan. Menentukan jenis [Tool] yang boleh dipakai dan tingkat konfirmasi
 * minimum: READ tidak mengubah apa pun, WRITE menambah atau mengubah data, DESTRUCTIVE menghapus
 * atau tidak bisa dibatalkan.
 */
enum class Risk { READ, WRITE, DESTRUCTIVE }

/**
 * Deskripsi satu kemampuan, bentuknya sengaja mirip skema fungsi tool calling/MCP sehingga bisa diberikan
 * apa adanya ke resolver berbasis model. [examples] adalah contoh ucapan; tes kontrak memastikan setiap
 * contoh benar-benar menuju kemampuan ini.
 */
data class ToolSpec(
    val name: String,
    val description: String,
    val params: List<ToolParam>,
    val risk: Risk,
    val examples: List<String>,
)

/** Pemanggilan satu kemampuan. Semua argumen string; tipenya ada di [ToolSpec.params]. */
data class ToolCall(val tool: String, val args: Map<String, String>) {
    fun arg(name: String): String? = args[name]
}

/** Potongan data keuangan yang dilihat asisten. Potongan lain (kalender, catatan, dst.) menyusul sebagai modul sendiri. */
data class FinanceSnapshot(val wallets: List<Wallet>, val categories: List<Category>)

/** Keadaan saat satu permintaan diproses. Dibuat oleh [AssistantContextProvider]. */
data class AssistantContext(
    val nowMillis: Long,
    val zone: ZoneId,
    val finance: FinanceSnapshot,
) {
    val today: LocalDate get() = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
}

/** Penyebab sebuah permintaan tidak bisa dijalankan. Kalimatnya ada di lapisan UI. */
enum class Problem {
    NOT_UNDERSTOOD,
    AMOUNT_MISSING,
    MISSING_ARGUMENT,
    INVALID_ARGUMENT,
    NO_WALLET,
    WALLET_NOT_FOUND,
    WALLET_EXISTS,
    NO_CATEGORY,
    FAILED,
}

/** Ringkasan yang ditampilkan sebelum pengguna menyetujui kemampuan yang mengubah data. */
sealed interface ToolPreview {
    data class Transaction(
        val type: TxType,
        val amount: Money,
        val walletName: String,
        val categoryName: String?,
        val note: String,
        val occurredAt: Long,
    ) : ToolPreview

    data class NewWallet(val name: String, val type: WalletType, val initialBalance: Money) : ToolPreview
}

enum class SummaryPeriod {
    TODAY, YESTERDAY, THIS_WEEK, LAST_WEEK, THIS_MONTH, LAST_MONTH, THIS_QUARTER, LAST_QUARTER, THIS_YEAR, LAST_YEAR,
}

/** Jawaban akhir sebuah kemampuan. UI memetakannya ke teks lewat strings.xml. */
sealed interface ToolReply {
    data class TransactionSaved(val preview: ToolPreview.Transaction) : ToolReply

    data class WalletCreated(val preview: ToolPreview.NewWallet) : ToolReply

    /**
     * [month] atau [quarter] (bila ada) menggantikan [period]. [focus] = hanya pemasukan atau pengeluaran
     * yang ditanyakan; null = keduanya. [count] hanya menghitung jenis yang ditanyakan.
     */
    data class Summary(
        val period: SummaryPeriod,
        val month: Int?,
        val income: Money,
        val expense: Money,
        val count: Int,
        val topCategory: String?,
        val quarter: Int? = null,
        val focus: TxType? = null,
    ) : ToolReply {
        val net: Money get() = income - expense
    }

    data class Balance(val walletName: String?, val balance: Money) : ToolReply

    /** Balasan teks percakapan (mendukung Markdown ringan) bila tidak ada tool yang dijalankan. */
    data class Message(val text: String) : ToolReply

    data class Failure(val problem: Problem, val detail: UserMsg? = null, val param: String? = null) : ToolReply
}

/** Seberapa ketat konfirmasi yang diminta dari pengguna. */
enum class Confirmation { STANDARD, STRICT }
