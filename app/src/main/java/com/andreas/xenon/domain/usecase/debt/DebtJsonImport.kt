package com.andreas.xenon.domain.usecase.debt

import com.andreas.xenon.core.json.JsonDepthLimitExceededException
import com.andreas.xenon.core.json.SafeJson
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.UserMsg
import com.andreas.xenon.core.result.userMsg
import com.andreas.xenon.domain.model.ClassicDebtDraft
import com.andreas.xenon.domain.model.CustomInstallmentEntry
import com.andreas.xenon.domain.model.CustomSchedulePlanDraft
import com.andreas.xenon.domain.model.DebtUrgency
import com.andreas.xenon.domain.model.InstallmentCategory
import com.andreas.xenon.domain.model.InstallmentPlanDraft
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import java.time.LocalDate
import java.time.format.DateTimeParseException

/**
 * Impor hutang dari JSON yang dibuat AI (prompt ada di `hutang_json_prompt`, strings.xml). Hanya membaca dan
 * memeriksa, tidak menulis apa pun. Aturan validasi memakai [DebtRules] yang sama dengan form. Bila satu hutang
 * tidak sah, tidak ada yang disimpan.
 */
object DebtJsonImport {
    /** Satu hutang yang sudah sah, dalam urutan yang sama dengan JSON. */
    sealed interface Item {
        data class Classic(val draft: ClassicDebtDraft) : Item
        data class Plan(val draft: InstallmentPlanDraft) : Item
        data class CustomPlan(val draft: CustomSchedulePlanDraft) : Item
    }

    /** Galat untuk hutang ke-[index] (mulai dari 1). [index] null bila galat ada di JSON secara keseluruhan. */
    data class Problem(val index: Int?, val msg: UserMsg)

    sealed interface ParseResult {
        data class Ok(val items: List<Item>) : ParseResult
        data class Invalid(val problems: List<Problem>) : ParseResult
    }

    /** Menerima array hutang, atau objek dengan kunci "hutang". Pagar markdown (```json) ikut dibuang. */
    fun parse(raw: String): ParseResult {
        if (raw.length > MAX_INPUT_CHARS) return rejected(MsgKey.DEBT_JSON_INVALID)
        val body = unwrapFence(raw.trim())
        if (body.isEmpty()) return rejected(MsgKey.DEBT_JSON_EMPTY)
        val root = try {
            SafeJson.checkDepth(body)
            Json.parseToJsonElement(body)
        } catch (_: JsonDepthLimitExceededException) {
            return rejected(MsgKey.DEBT_JSON_INVALID)
        } catch (_: IllegalArgumentException) {
            return rejected(MsgKey.DEBT_JSON_INVALID)
        }
        val list = when (root) {
            is JsonArray -> root
            is JsonObject -> root["hutang"] as? JsonArray ?: return rejected(MsgKey.DEBT_JSON_NO_ITEMS)
            else -> return rejected(MsgKey.DEBT_JSON_INVALID)
        }
        if (list.isEmpty()) return rejected(MsgKey.DEBT_JSON_NO_ITEMS)
        if (list.size > MAX_IMPORT_ITEMS) return rejected(MsgKey.DEBT_JSON_INVALID)

        val items = mutableListOf<Item>()
        val problems = mutableListOf<Problem>()
        var totalRows = 0
        list.forEachIndexed { i, element ->
            try {
                val parsed = parseItem(element)
                totalRows += when (parsed) {
                    is Item.Classic -> 1
                    is Item.Plan -> parsed.draft.tenor
                    is Item.CustomPlan -> parsed.draft.entries.size
                }
                if (totalRows > MAX_TOTAL_ROWS) return rejected(MsgKey.DEBT_JSON_INVALID)
                items += parsed
            } catch (failure: ItemFailure) {
                problems += Problem(i + 1, failure.msg)
            }
        }
        return if (problems.isEmpty()) ParseResult.Ok(items) else ParseResult.Invalid(problems)
    }

    private fun rejected(key: MsgKey): ParseResult.Invalid =
        ParseResult.Invalid(listOf(Problem(null, userMsg(key))))

    private fun parseItem(element: JsonElement): Item {
        val obj = element as? JsonObject ?: throw ItemFailure(userMsg(MsgKey.DEBT_JSON_ITEM_NOT_OBJECT))
        val f = Fields(obj)
        val title = f.required("judul").content
        val creditor = f.requiredAny("kreditur", "provider").content
        val description = f.optional("deskripsi")?.content.orEmpty()
        val urgency = f.choice("urgensi", DebtUrgency.entries) ?: DebtUrgency.PRIMER
        val jenis = f.optional("jenis")?.content?.trim()?.lowercase() ?: "sekali"

        return when (jenis) {
            "sekali", "sekali_bayar" -> {
                // Validasi kategori opsional bila AI mengirimkannya pada hutang 1x bayar.
                f.categoryChoice("kategori")
                val draft = ClassicDebtDraft(
                    title = title,
                    description = description,
                    creditor = creditor,
                    urgency = urgency,
                    amount = f.amount("jumlah"),
                    dueDate = f.date("jatuh_tempo"),
                    alreadyPaid = f.flag("sudah_lunas") ?: false,
                )
                failIf(DebtRules.validateClassic(draft))
                Item.Classic(draft)
            }
            "cicilan", "cicilan_variabel", "jadwal" -> {
                val rawSchedule = obj["jadwal"]
                if (rawSchedule != null && rawSchedule !is JsonNull) {
                    val scheduleArray = rawSchedule as? JsonArray ?: fieldInvalid("jadwal")
                    val hasFlatField = listOf("pokok", "cicilan_per_bulan", "bunga_persen_per_bulan").any { key ->
                        val v = obj[key]
                        v != null && v !is JsonNull
                    }
                    if (hasFlatField) fieldInvalid("jadwal")
                    val entries = parseScheduleEntries(scheduleArray)
                    val draft = CustomSchedulePlanDraft(
                        title = title,
                        description = description,
                        creditor = creditor,
                        category = f.categoryChoice("kategori") ?: InstallmentCategory.BNPL,
                        urgency = urgency,
                        entries = entries,
                    )
                    failIf(DebtRules.validateCustomSchedule(draft))
                    Item.CustomPlan(draft)
                } else if (jenis == "cicilan_variabel" || jenis == "jadwal") {
                    throw ItemFailure(userMsg(MsgKey.DEBT_JSON_FIELD_MISSING, "jadwal"))
                } else {
                    val principal = f.amount("pokok")
                    val tenor = f.integer("tenor")
                    val draft = InstallmentPlanDraft(
                        title = title,
                        description = description,
                        creditor = creditor,
                        category = f.categoryChoice("kategori") ?: InstallmentCategory.KREDIT,
                        urgency = urgency,
                        principal = principal,
                        interestBps = interestBps(f, principal, tenor),
                        tenor = tenor,
                        firstDueDate = f.date("cicilan_pertama"),
                        paidCount = f.optionalInteger("jumlah_lunas") ?: 0,
                    )
                    failIf(DebtRules.validateInstallment(draft))
                    Item.Plan(draft)
                }
            }
            else -> throw ItemFailure(userMsg(MsgKey.DEBT_JSON_FIELD_INVALID, "jenis"))
        }
    }

    private fun parseScheduleEntries(array: JsonArray): List<CustomInstallmentEntry> {
        if (array.isEmpty()) fieldInvalid("jadwal")
        return array.map { element ->
            val obj = element as? JsonObject ?: fieldInvalid("jadwal")
            val ef = Fields(obj)
            CustomInstallmentEntry(
                amount = ef.amount("jumlah"),
                dueDate = ef.date("jatuh_tempo"),
                alreadyPaid = ef.flag("sudah_lunas") ?: false,
            )
        }.sortedBy { it.dueDate }
    }

    /**
     * Bunga per bulan dalam basis poin. Boleh lewat persen (`bunga_persen_per_bulan`, default 0) atau lewat cicilan
     * per bulan (`cicilan_per_bulan`), tetapi tidak keduanya.
     */
    private fun interestBps(f: Fields, principal: Money, tenor: Int): Int {
        val percent = f.optional("bunga_persen_per_bulan")
        val installment = f.optional("cicilan_per_bulan")
        if (percent != null && installment != null) throw ItemFailure(userMsg(MsgKey.DEBT_INTEREST_INVALID))
        if (installment == null) {
            if (percent == null) return 0
            return DebtRules.parseInterestBps(percent.content)
                ?: throw ItemFailure(userMsg(MsgKey.DEBT_INTEREST_INVALID))
        }
        if (tenor !in 1..DebtRules.MAX_TENOR) throw ItemFailure(userMsg(MsgKey.DEBT_TENOR_INVALID))
        val monthly = Money(wholeNumber(installment, "cicilan_per_bulan"))
        return DebtRules.monthlyBpsFromInstallment(principal, tenor, monthly)
            ?: throw ItemFailure(userMsg(MsgKey.DEBT_INSTALLMENT_INVALID))
    }

    /** Pembaca kolom satu hutang. Kolom yang salah tipe, salah format, atau wajib tapi kosong menjadi galat hutang itu. */
    private class Fields(private val obj: JsonObject) {
        fun optional(name: String): JsonPrimitive? {
            val value = obj[name] ?: return null
            if (value is JsonNull) return null
            return value as? JsonPrimitive ?: fieldInvalid(name)
        }

        fun required(name: String): JsonPrimitive =
            optional(name) ?: throw ItemFailure(userMsg(MsgKey.DEBT_JSON_FIELD_MISSING, name))

        fun requiredAny(primary: String, vararg aliases: String): JsonPrimitive {
            optional(primary)?.let { return it }
            for (alias in aliases) {
                optional(alias)?.let { return it }
            }
            throw ItemFailure(userMsg(MsgKey.DEBT_JSON_FIELD_MISSING, primary))
        }

        fun amount(name: String): Money = Money(wholeNumber(required(name), name))

        fun date(name: String): LocalDate = try {
            LocalDate.parse(required(name).content)
        } catch (_: DateTimeParseException) {
            fieldInvalid(name)
        }

        fun integer(name: String): Int = required(name).content.toIntOrNull() ?: fieldInvalid(name)

        fun optionalInteger(name: String): Int? = optional(name)?.let { it.content.toIntOrNull() ?: fieldInvalid(name) }

        fun flag(name: String): Boolean? = optional(name)?.let { it.booleanOrNull ?: fieldInvalid(name) }

        fun <T : Enum<T>> choice(name: String, values: List<T>): T? = optional(name)?.let { p ->
            values.firstOrNull { it.name == p.content.trim().uppercase() } ?: fieldInvalid(name)
        }

        fun categoryChoice(name: String): InstallmentCategory? = optional(name)?.let { p ->
            when (val normalized = p.content.trim().uppercase()) {
                "PAYLATER", "BUY_NOW_PAY_LATER" -> InstallmentCategory.BNPL
                "CC", "CREDIT_CARD" -> InstallmentCategory.KARTU_KREDIT
                "PINJAMAN_ONLINE" -> InstallmentCategory.PINJOL
                else -> InstallmentCategory.entries.firstOrNull { it.name == normalized } ?: fieldInvalid(name)
            }
        }
    }

    private class ItemFailure(val msg: UserMsg) : RuntimeException(msg.key.name)

    private fun failIf(msg: UserMsg?) {
        if (msg != null) throw ItemFailure(msg)
    }

    private fun fieldInvalid(name: String): Nothing = throw ItemFailure(userMsg(MsgKey.DEBT_JSON_FIELD_INVALID, name))

    /** Rupiah harus angka bulat tanpa pemisah. Titik atau koma tidak diterima, karena "5.5" bisa salah dibaca. */
    private fun wholeNumber(p: JsonPrimitive, name: String): Long {
        val digits = p.content
        if (digits.isEmpty() || !digits.all { it in '0'..'9' }) fieldInvalid(name)
        return digits.toLongOrNull() ?: fieldInvalid(name)
    }

    private const val MAX_INPUT_CHARS = 512 * 1024
    private const val MAX_IMPORT_ITEMS = 200
    private const val MAX_TOTAL_ROWS = 1_000

    private fun unwrapFence(text: String): String {
        val openIndex = text.indexOf("```")
        if (openIndex < 0) return text
        val afterOpen = text.substring(openIndex + 3)
        val closeIndex = afterOpen.indexOf("```")
        val inside = if (closeIndex >= 0) afterOpen.substring(0, closeIndex) else afterOpen
        return inside.substringAfter('\n', missingDelimiterValue = inside).trim()
    }
}
