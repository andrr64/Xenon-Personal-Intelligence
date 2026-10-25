package com.andreas.smartmoney.domain.assistant.understanding.rules

import com.andreas.smartmoney.domain.assistant.AssistantContext
import com.andreas.smartmoney.domain.assistant.tools.SummaryTool
import com.andreas.smartmoney.domain.assistant.understanding.IndonesianAmount
import com.andreas.smartmoney.domain.assistant.understanding.RuleMatcher
import com.andreas.smartmoney.domain.assistant.understanding.ScoredCall
import com.andreas.smartmoney.domain.assistant.text.Words

internal object SummaryRules : RuleMatcher {
    override val tool = SummaryTool.NAME

    override fun match(text: String, ctx: AssistantContext): ScoredCall? {
        val words = Words.words(text)
        val joined = words.joinToString(" ")
        val amount = IndonesianAmount.find(IndonesianAmount.tokenize(text))
        val keyword = Words.containsAny(words, KEYWORDS)
        val hasExpense = Words.containsAny(words, EXPENSE_WORDS)
        val hasIncome = Words.containsAny(words, INCOME_WORDS)
        val typeWord = hasExpense || hasIncome || "keuangan" in words
        val month = words.firstNotNullOfOrNull { MONTHS[it] }
        val quarter = quarterIn(words)
        val period = periodIn(joined) ?: yearIn(words, ctx.today.year)
        val hasPeriod = period != null || month != null || quarter != null
        var score = when {
            keyword -> 0.55
            typeWord && hasPeriod -> 0.5
            else -> return null
        }
        if (typeWord) score += 0.1
        if (hasPeriod) score += 0.1
        if (amount != null) score -= 0.4
        if (score < MIN_SCORE) return null

        val args = linkedMapOf<String, String>()
        when {
            month != null -> args["month"] = month.toString()
            quarter != null -> args["quarter"] = quarter.toString()
            else -> args["period"] = period ?: "THIS_MONTH"
        }
        if (hasExpense != hasIncome) args["type"] = if (hasExpense) "EXPENSE" else "INCOME"
        return ScoredCall(args, score)
    }

    /** Kuartal: "kuartal 2", "kuartal dua", "q2", "triwulan ketiga". Null bila bukan nomor kuartal (mis. "kuartal ini"). */
    private fun quarterIn(words: List<String>): Int? {
        words.firstNotNullOfOrNull { Regex("q([1-4])").matchEntire(it)?.groupValues?.get(1)?.toInt() }?.let { return it }
        val i = words.indexOfFirst { it in QUARTER_WORDS }
        if (i < 0 || i + 1 >= words.size) return null
        return NUMBER_WORDS[words[i + 1]]?.takeIf { it in 1..4 }
    }

    /** "tahun 2026": tahun ini atau tahun lalu bila cocok dengan hari ini; tahun lain belum didukung. */
    private fun yearIn(words: List<String>, thisYear: Int): String? {
        val i = words.indexOf("tahun")
        val year = words.getOrNull(i + 1)?.toIntOrNull() ?: return null
        return when (year) {
            thisYear -> "THIS_YEAR"
            thisYear - 1 -> "LAST_YEAR"
            else -> null
        }
    }

    private fun periodIn(joined: String): String? = when {
        "bulan lalu" in joined || "bulan kemarin" in joined -> "LAST_MONTH"
        "bulan ini" in joined -> "THIS_MONTH"
        "minggu lalu" in joined || "pekan lalu" in joined -> "LAST_WEEK"
        "minggu ini" in joined || "pekan ini" in joined -> "THIS_WEEK"
        QUARTER_WORDS.any { "$it lalu" in joined || "$it kemarin" in joined } -> "LAST_QUARTER"
        QUARTER_WORDS.any { "$it ini" in joined } -> "THIS_QUARTER"
        "tahun lalu" in joined -> "LAST_YEAR"
        "tahun ini" in joined -> "THIS_YEAR"
        "hari ini" in joined -> "TODAY"
        "kemarin" in joined -> "YESTERDAY"
        else -> null
    }

    private val KEYWORDS = setOf("ringkasan", "rangkuman", "laporan", "rekap", "total", "berapa")
    private val EXPENSE_WORDS = setOf("pengeluaran", "keluar")
    private val INCOME_WORDS = setOf("pemasukan", "pendapatan", "masuk")
    private val QUARTER_WORDS = setOf("kuartal", "kwartal", "quartal", "triwulan")
    private val NUMBER_WORDS = mapOf(
        "1" to 1, "2" to 2, "3" to 3, "4" to 4,
        "satu" to 1, "dua" to 2, "tiga" to 3, "empat" to 4,
        "pertama" to 1, "kedua" to 2, "ketiga" to 3, "keempat" to 4,
    )
    private val MONTHS = listOf(
        "januari", "februari", "maret", "april", "mei", "juni", "juli", "agustus", "september", "oktober", "november", "desember",
    ).withIndex().associate { (i, name) -> name to i + 1 }
}
