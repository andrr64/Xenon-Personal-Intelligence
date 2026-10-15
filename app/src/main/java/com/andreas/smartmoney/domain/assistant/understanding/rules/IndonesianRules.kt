package com.andreas.smartmoney.domain.assistant.understanding.rules

import com.andreas.smartmoney.domain.assistant.AssistantContext
import com.andreas.smartmoney.domain.assistant.tools.AddWalletTool
import com.andreas.smartmoney.domain.assistant.tools.BalanceTool
import com.andreas.smartmoney.domain.assistant.tools.RecordTransactionTool
import com.andreas.smartmoney.domain.assistant.tools.SummaryTool
import com.andreas.smartmoney.domain.assistant.understanding.AmountMatch
import com.andreas.smartmoney.domain.assistant.understanding.IndonesianAmount
import com.andreas.smartmoney.domain.assistant.understanding.RuleBasedResolver
import com.andreas.smartmoney.domain.assistant.understanding.RuleMatcher
import com.andreas.smartmoney.domain.assistant.understanding.ScoredCall
import com.andreas.smartmoney.domain.assistant.text.Words
import com.andreas.smartmoney.domain.model.Category
import com.andreas.smartmoney.domain.model.CategoryKind
import com.andreas.smartmoney.domain.model.TxType
import com.andreas.smartmoney.domain.usecase.TransactionRules

/** Aturan Bahasa Indonesia bawaan, satu [RuleMatcher] per tool. */
object IndonesianRules {
    fun default(): List<RuleMatcher> = listOf(RecordTransactionRules, AddWalletRules, SummaryRules, BalanceRules)

    fun resolver(): RuleBasedResolver = RuleBasedResolver(default())
}

private const val MIN_SCORE = 0.5

/** Kata yang menandakan jenis dompet. Dipakai untuk menebak jenis dompet baru dan mengenali sebutan dompet. */
internal object WalletKeywords {
    val cash = setOf("tunai", "cash")
    val bank = setOf("bank", "atm", "debit", "bca", "bni", "bri", "mandiri", "cimb", "btn", "bsi", "permata", "jago", "jenius")
    val ewallet = setOf("e-wallet", "ewallet", "gopay", "ovo", "dana", "shopeepay", "linkaja", "e-money")
    val savings = setOf("tabungan", "deposito", "celengan")
    val all: Set<String> = cash + bank + ewallet + savings
}

internal object RecordTransactionRules : RuleMatcher {
    override val tool = RecordTransactionTool.NAME

    override fun match(text: String, ctx: AssistantContext): ScoredCall? {
        val tokens = IndonesianAmount.tokenize(text)
        val words = tokens.flatMap { Words.words(it) }
        val amount: AmountMatch? = IndonesianAmount.find(tokens)
        val verb = Words.containsAny(words, VERBS)
        val typeWord = words.firstOrNull { it in INCOME_WORDS || it in EXPENSE_WORDS }
        var score = 0.0
        if (amount != null) score += 0.4
        if (verb) score += 0.3
        if (typeWord != null) score += 0.3
        if (score < MIN_SCORE) return null

        val type = if (typeWord != null && typeWord in INCOME_WORDS) TxType.INCOME else TxType.EXPENSE
        val args = linkedMapOf("type" to type.name)
        if (amount != null) args["amount"] = amount.money.minor.toString()

        val normalized = tokens.map { Words.normalize(it) }
        val used = mutableSetOf<Int>()
        if (amount != null) used += (amount.start until amount.end)

        val wallet = Words.longestMention(words, ctx.finance.wallets.filter { !it.isArchived }) { it.name }
        if (wallet != null) {
            args["wallet"] = wallet.name
            val nameWords = Words.words(wallet.name)
            val at = Words.indexOfSequence(normalized, nameWords)
            if (at >= 0) used += (at until at + nameWords.size)
        } else {
            // "pakai <kata>" yang bukan nama dompet manapun: jangan diam-diam dipindah ke dompet lain.
            // Hanya bila kata itu jelas nama dompet/rekening (tunai, bank, e-wallet). "pakai sambal" atau
            // "lewat tol" adalah catatan biasa, bukan dompet.
            val i = normalized.indexOfFirst { it in WALLET_PREPOSITIONS }
            if (i >= 0 && i + 1 < normalized.size && normalized[i + 1] in WalletKeywords.all) {
                args["wallet"] = normalized[i + 1]
            }
        }

        val kind = if (type == TxType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE
        categoryFor(words, ctx.finance.categories, kind)?.let { args["category"] = it.name }

        val daysAgo = daysAgo(normalized, used)
        if (daysAgo > 0) args["date"] = ctx.today.minusDays(daysAgo.toLong()).toString()

        val note = buildNote(normalized, used)
        if (note.isNotEmpty()) args["note"] = note.take(TransactionRules.MAX_NOTE_LENGTH)

        return ScoredCall(args, score)
    }

    /** Kategori yang disebut atau tersirat. Null = tidak ada petunjuk; tool memakai kategori Lainnya. */
    private fun categoryFor(words: List<String>, all: List<Category>, kind: CategoryKind): Category? {
        val candidates = all.filter { !it.isArchived && it.kind == kind }
        Words.longestMention(words, candidates) { it.name }?.let { return it }
        for (category in candidates) {
            val hints = SYNONYMS[category.systemKey] ?: continue
            if (Words.containsAny(words, hints)) return category
        }
        return null
    }

    /** Hari yang lalu: "kemarin" = 1, "3 hari lalu" = 3. Token yang dipakai dicatat di [used] agar tidak masuk catatan. */
    private fun daysAgo(tokens: List<String>, used: MutableSet<Int>): Int {
        val k = tokens.indexOf("kemarin")
        if (k >= 0) {
            used += k
            if (k + 1 < tokens.size && tokens[k + 1] == "lusa") {
                used += k + 1
                return 2
            }
            return 1
        }
        val h = tokens.indexOf("hari")
        if (h > 0 && h + 1 < tokens.size && tokens[h + 1] == "lalu") {
            val n = tokens[h - 1].toIntOrNull() ?: SMALL_NUMBERS[tokens[h - 1]]
            if (n != null && n in 1..30) {
                used += setOf(h - 1, h, h + 1)
                return n
            }
        }
        return 0
    }

    private fun buildNote(tokens: List<String>, used: Set<Int>): String {
        val kept = tokens.withIndex()
            .filter { (i, t) -> i !in used && t.isNotEmpty() && t !in NOISE }
            .map { it.value }
        var from = 0
        var to = kept.size
        while (from < to && kept[from] in EDGE_WORDS) from++
        while (to > from && kept[to - 1] in EDGE_WORDS) to--
        return kept.subList(from, to).joinToString(" ").replaceFirstChar { it.uppercase() }
    }

    private val VERBS = setOf("catat", "catatkan", "tambah", "tambahkan", "masukkan", "input", "simpan")
    private val INCOME_WORDS = setOf(
        "pemasukan", "pendapatan", "gaji", "terima", "menerima", "diterima", "dapat", "mendapat", "bonus", "masuk", "plus",
    )
    private val EXPENSE_WORDS = setOf(
        "pengeluaran", "beli", "membeli", "bayar", "membayar", "belanja", "jajan", "keluar", "habis", "traktir", "minus",
    )
    private val WALLET_PREPOSITIONS = setOf("pakai", "pake", "lewat", "via")
    private val NOISE = setOf(
        "catat", "catatkan", "tambah", "tambahkan", "masukkan", "input", "simpan", "transaksi", "baru",
        "pengeluaran", "pemasukan", "tadi", "rupiah",
    )
    private val EDGE_WORDS = setOf(
        "untuk", "buat", "pakai", "pake", "dari", "lewat", "via", "dengan", "di", "ke", "sebesar", "senilai",
        "seharga", "dompet", "kategori", "yang", "saya", "aku", "sebanyak", "dan", "hari", "ini",
    )
    private val SMALL_NUMBERS = mapOf("satu" to 1, "dua" to 2, "tiga" to 3, "empat" to 4, "lima" to 5, "enam" to 6, "tujuh" to 7)

    /** Petunjuk kategori bawaan per systemKey. Kategori buatan pengguna dicocokkan lewat namanya. */
    private val SYNONYMS: Map<String, Set<String>> = mapOf(
        "expense_food" to setOf("makan", "minum", "kopi", "jajan", "sarapan", "bakso", "nasi", "warung", "restoran", "makanan", "minuman", "snack", "lunch"),
        "expense_transport" to setOf("bensin", "parkir", "ojek", "grab", "gojek", "tol", "bus", "kereta", "angkot", "transport", "ongkos", "taksi"),
        "expense_shopping" to setOf("belanja", "baju", "sepatu", "tas", "shopee", "tokopedia", "kemeja", "celana"),
        "expense_bills" to setOf("tagihan", "listrik", "pulsa", "internet", "wifi", "cicilan", "sewa", "kontrakan", "pdam", "token"),
        "expense_entertainment" to setOf("nonton", "bioskop", "game", "film", "hiburan", "netflix", "spotify", "liburan", "wisata"),
        "expense_health" to setOf("obat", "dokter", "apotek", "kesehatan", "klinik", "vitamin"),
        "expense_education" to setOf("sekolah", "kuliah", "kursus", "buku", "spp", "pendidikan", "les"),
        "income_salary" to setOf("gaji", "upah"),
        "income_bonus" to setOf("bonus", "thr", "insentif"),
        "income_gift" to setOf("hadiah", "angpao"),
    )
}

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

/** "buat dompet baru bernama BCA dengan saldo 500 ribu": kata kerja + kata benda dompet, lalu nama sampai kata pembatas. */
internal object AddWalletRules : RuleMatcher {
    override val tool = AddWalletTool.NAME

    override fun match(text: String, ctx: AssistantContext): ScoredCall? {
        val raw = text.trim().split(Regex("\\s+")).map { it.trim(',', '.', ';', ':', '!', '?', '"') }.filter { it.isNotEmpty() }
        val lower = raw.map { it.lowercase() }
        val noun = lower.indexOfFirst { it in NOUNS }
        if (noun < 0 || lower.none { it in VERBS }) return null

        val tokens = IndonesianAmount.tokenize(text)
        val amount = IndonesianAmount.find(tokens)
        // "tambahkan 50 ribu ke dompet BCA" bukan membuat dompet; saldo awal harus disebut dengan kata kuncinya.
        if (amount != null && lower.none { it in BALANCE_WORDS }) return null

        val nameWords = mutableListOf<String>()
        var i = noun + 1
        while (i < raw.size && lower[i] in SKIP) i++
        while (i < raw.size && nameWords.size < MAX_NAME_WORDS) {
            val w = lower[i]
            if (w in STOP || w.first().isDigit() || w == "rp" || w.startsWith("rp") && w.drop(2).firstOrNull()?.isDigit() == true) break
            nameWords += raw[i]
            i++
        }

        val args = linkedMapOf<String, String>()
        if (nameWords.isNotEmpty()) args["name"] = titleCaseIfLower(nameWords).joinToString(" ")
        typeOf(lower)?.let { args["type"] = it }
        if (amount != null) args["initial_balance"] = amount.money.minor.toString()
        return ScoredCall(args, 0.9 + if ("baru" in lower) 0.05 else 0.0)
    }

    private fun titleCaseIfLower(words: List<String>): List<String> =
        if (words.all { it == it.lowercase() }) words.map { w -> w.replaceFirstChar { it.uppercase() } } else words

    private fun typeOf(lower: List<String>): String? {
        val flat = lower.flatMap { it.split('-') }
        return when {
            lower.any { it in WalletKeywords.ewallet } || flat.contains("ewallet") -> "EWALLET"
            lower.any { it in WalletKeywords.savings } -> "SAVINGS"
            lower.any { it in WalletKeywords.bank } -> "BANK"
            lower.any { it in WalletKeywords.cash } -> "CASH"
            else -> null
        }
    }

    private const val MAX_NAME_WORDS = 4
    private val NOUNS = setOf("dompet", "wallet", "rekening")
    private val VERBS = setOf("buat", "buatkan", "bikin", "bikinkan", "tambah", "tambahkan", "daftarkan")
    private val SKIP = setOf("baru", "bernama", "namanya", "nama", "yang", "dengan", "untuk")
    private val STOP = setOf("dengan", "saldo", "jenis", "jenisnya", "tipe", "bertipe", "isi", "berisi", "awal", "sebesar", "senilai", "modal", "mulai", "warna", "dan")
    private val BALANCE_WORDS = setOf("saldo", "awal", "isi", "berisi", "modal", "mulai")
}

internal object BalanceRules : RuleMatcher {
    override val tool = BalanceTool.NAME

    override fun match(text: String, ctx: AssistantContext): ScoredCall? {
        val words = Words.words(text)
        val joined = words.joinToString(" ")
        val keyword = "saldo" in words || "sisa uang" in joined || "uang saya" in joined || "punya uang" in joined
        if (!keyword) return null
        val args = linkedMapOf<String, String>()
        Words.longestMention(words, ctx.finance.wallets.filter { !it.isArchived }) { it.name }?.let { args["wallet"] = it.name }
        return ScoredCall(args, 0.7 + if ("berapa" in words) 0.1 else 0.0)
    }
}
