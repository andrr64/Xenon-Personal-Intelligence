package com.andreas.smartmoney.domain.assistant.understanding

import com.andreas.smartmoney.core.money.Money
import java.math.BigDecimal

/** Nominal yang ditemukan di ucapan. [tokens] adalah rentang token [start, end) yang dipakai. */
data class AmountMatch(val money: Money, val start: Int, val end: Int)

/**
 * Membaca nominal rupiah dari ucapan: "50 ribu", "50rb", "50k", "Rp50.000", "2,5 juta",
 * "dua ratus lima puluh ribu", "seratus ribu", "setengah juta". Hasil selalu bilangan bulat.
 * BigDecimal hanya perantara untuk pecahan seperti "2,5 juta"; hasil akhirnya Long (ADR-004).
 */
object IndonesianAmount {
    private val digits = mapOf(
        "nol" to 0L, "satu" to 1L, "dua" to 2L, "tiga" to 3L, "empat" to 4L,
        "lima" to 5L, "enam" to 6L, "tujuh" to 7L, "delapan" to 8L, "sembilan" to 9L,
    )
    private val scales = mapOf(
        "ribu" to 1_000L, "rb" to 1_000L, "k" to 1_000L,
        "juta" to 1_000_000L, "jt" to 1_000_000L,
        "miliar" to 1_000_000_000L, "milyar" to 1_000_000_000L,
        "triliun" to 1_000_000_000_000L,
    )
    private val numberWords = digits.keys + setOf(
        "sepuluh", "sebelas", "belas", "puluh", "ratus", "seratus", "seribu", "sejuta", "semiliar", "setengah",
    ) + scales.keys
    private val grouped = Regex("""\d{1,3}(\.\d{3})+""")
    private val numeric = Regex("""(\d+(?:[.,]\d+)?)(rb|ribu|k|jt|juta)?""")

    /** Memecah teks menjadi token huruf kecil tanpa tanda baca di ujung dan tanpa awalan "rp". */
    fun tokenize(text: String): List<String> =
        text.lowercase().split(Regex("""\s+""")).mapNotNull { raw ->
            var t = raw.trim(',', ';', ':', '!', '?', '"', '\'', '(', ')')
            t = t.trimEnd('.', ',')
            val withoutRp = t.removePrefix("rp.").removePrefix("rp")
            if (withoutRp != t && withoutRp.firstOrNull()?.isDigit() == true) t = withoutRp
            t.ifEmpty { null }
        }.filterNot { it == "rupiah" }

    /**
     * Mencari nominal pada [tokens]. Yang dipilih adalah deretan token angka pertama yang terlihat seperti
     * uang (ada satuan ribu/juta, ratus/puluh, atau angka empat digit ke atas); angka kecil biasa
     * ("2 gelas") diabaikan supaya tidak dianggap rupiah.
     */
    fun find(tokens: List<String>): AmountMatch? {
        var i = 0
        while (i < tokens.size) {
            if (!isNumberToken(tokens[i])) { i++; continue }
            if (isYear(tokens[i], tokens.getOrNull(i - 1))) { i++; continue }
            var j = i
            while (j < tokens.size && isNumberToken(tokens[j])) j++
            val run = tokens.subList(i, j)
            val value = parseRun(run)
            if (value != null && value > 0L && looksLikeMoney(run, value)) return AmountMatch(Money(value), i, j)
            i = j
        }
        return null
    }

    /** "oktober 2026" atau "tahun 2026": angka polos 4 digit setelah nama bulan/kata tahun adalah tahun, bukan rupiah. */
    private fun isYear(token: String, previous: String?): Boolean {
        val year = token.toIntOrNull() ?: return false
        return year in 1900..2100 && previous != null && (previous == "tahun" || previous in MONTH_NAMES)
    }

    private val MONTH_NAMES = setOf(
        "januari", "februari", "maret", "april", "mei", "juni", "juli", "agustus", "september", "oktober", "november", "desember",
    )

    private fun isNumberToken(t: String): Boolean = t in numberWords || numeric.matchEntire(t) != null ||
        grouped.matches(t)

    private fun looksLikeMoney(run: List<String>, value: Long): Boolean {
        val hasUnit = run.any { it in scales || it in setOf("ratus", "seratus", "puluh", "belas", "sebelas", "sepuluh") ||
            numeric.matchEntire(it)?.groupValues?.get(2).orEmpty().isNotEmpty() }
        return hasUnit || value >= 1_000L
    }

    private fun parseRun(run: List<String>): Long? {
        var total = BigDecimal.ZERO
        var group = BigDecimal.ZERO
        var lastDigit = BigDecimal.ZERO
        var half = false
        var pendingNumber = false
        for (t in run) {
            when {
                t in digits -> { lastDigit = digits.getValue(t).toBigDecimal(); group += lastDigit; pendingNumber = true }
                t == "sepuluh" -> { group += BigDecimal.TEN; lastDigit = BigDecimal.ZERO; pendingNumber = true }
                t == "sebelas" -> { group += BigDecimal(11); lastDigit = BigDecimal.ZERO; pendingNumber = true }
                t == "belas" -> { group = group - lastDigit + BigDecimal.TEN + lastDigit; lastDigit = BigDecimal.ZERO }
                t == "puluh" -> { group = group - lastDigit + lastDigit * BigDecimal.TEN; lastDigit = BigDecimal.ZERO }
                t == "ratus" -> { group = group - lastDigit + lastDigit * BigDecimal(100); lastDigit = BigDecimal.ZERO }
                t == "seratus" -> { group += BigDecimal(100); lastDigit = BigDecimal.ZERO; pendingNumber = true }
                t == "seribu" -> { total += BigDecimal(1_000); pendingNumber = true }
                t == "sejuta" -> { total += BigDecimal(1_000_000); pendingNumber = true }
                t == "semiliar" -> { total += BigDecimal(1_000_000_000); pendingNumber = true }
                t == "setengah" -> half = true
                t in scales -> {
                    val scale = scales.getValue(t).toBigDecimal()
                    var count = group
                    if (half) count += BigDecimal("0.5")
                    if (count.signum() == 0) return null
                    total += count * scale
                    group = BigDecimal.ZERO; lastDigit = BigDecimal.ZERO; half = false; pendingNumber = false
                }
                grouped.matches(t) -> { group += BigDecimal(t.replace(".", "")); pendingNumber = true }
                else -> {
                    val m = numeric.matchEntire(t) ?: return null
                    val number = BigDecimal(m.groupValues[1].replace(',', '.'))
                    val unit = m.groupValues[2]
                    if (unit.isEmpty()) { group += number; pendingNumber = true }
                    else total += number * scales.getValue(unit).toBigDecimal()
                }
            }
        }
        if (half && pendingNumber.not() && group.signum() == 0) return null
        val result = total + group
        if (result.signum() <= 0) return null
        return runCatching { result.setScale(0, java.math.RoundingMode.DOWN).longValueExact() }.getOrNull()
    }
}
