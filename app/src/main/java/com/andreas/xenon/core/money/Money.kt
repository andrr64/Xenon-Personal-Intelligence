package com.andreas.xenon.core.money

import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.UserMsg
import com.andreas.xenon.core.result.userMsg
import kotlin.math.abs

/**
 * Uang dalam satuan terkecil (rupiah utuh). Tidak pernah Double (ADR-004).
 * Operasi memakai *Exact agar luapan langsung melempar error, bukan diam-diam salah.
 */
@JvmInline
value class Money(val minor: Long) : Comparable<Money> {
    operator fun plus(other: Money): Money = Money(Math.addExact(minor, other.minor))
    operator fun minus(other: Money): Money = Money(Math.subtractExact(minor, other.minor))
    operator fun unaryMinus(): Money = Money(Math.negateExact(minor))
    override fun compareTo(other: Money): Int = minor.compareTo(other.minor)

    /**
     * Memastikan nominal bernilai positif (> 0) dan tidak melebihi [MAX_PER_TRANSACTION].
     * Mengembalikan pesan galat untuk pengguna, atau null bila sah.
     */
    fun validatePositive(): UserMsg? = when {
        minor <= 0L -> userMsg(MsgKey.AMOUNT_NOT_POSITIVE)
        minor > MAX_PER_TRANSACTION -> userMsg(MsgKey.AMOUNT_TOO_LARGE)
        else -> null
    }

    companion object {
        val ZERO = Money(0L)

        /** Batas satu transaksi: Rp 1 triliun (dokumen 02 §2.3). */
        const val MAX_PER_TRANSACTION = 1_000_000_000_000L

        fun sum(items: Iterable<Money>): Money = items.fold(ZERO) { acc, m -> acc + m }
    }
}

/** Persentase bulat ke bawah terhadap [whole]. Nol bila pembagi tidak positif. */
fun Money.percentOf(whole: Money): Int =
    if (whole.minor <= 0L) 0 else ((minor * 100L) / whole.minor).toInt()

/** Membagi [totalMinor] rata ke [count] bagian; sisa pembagian diberikan ke elemen pertama. */
fun splitEvenlyMinor(totalMinor: Long, count: Int): List<Long> {
    if (count <= 0) return emptyList()
    val base = totalMinor / count
    val rem = totalMinor % count
    return List(count) { index -> if (index == 0) base + rem else base }
}

/** 10 pangkat [digits]: faktor satuan terkecil untuk satu satuan utuh mata uang. */
fun pow10(digits: Int): Long {
    var factor = 1L
    repeat(digits) { factor *= 10L }
    return factor
}

/** Format rupiah sendiri agar hasilnya sama di semua perangkat. Contoh: Rp 1.234.567 */
fun Money.formatRupiah(): String =
    (if (minor < 0) "-Rp " else "Rp ") + abs(minor).toString().groupThousands()

private fun String.groupThousands(): String = reversed().chunked(3).joinToString(".").reversed()

/**
 * Ringkas untuk label grafik, tanpa "Rp": 350 rb, 1,2 jt, 2,5 M (miliar), 1 T (triliun).
 * Satu desimal untuk angka di bawah 10; selebihnya dibulatkan ke bawah.
 */
fun Money.formatCompact(): String {
    val v = abs(minor)
    val sign = if (minor < 0) "-" else ""
    val (unit, suffix) = when {
        v >= 1_000_000_000_000L -> 1_000_000_000_000L to "T"
        v >= 1_000_000_000L -> 1_000_000_000L to "M"
        v >= 1_000_000L -> 1_000_000L to "jt"
        v >= 1_000L -> 1_000L to "rb"
        else -> return sign + v.toString()
    }
    val tenths = v / (unit / 10)
    val whole = tenths / 10
    val fraction = tenths % 10
    val number = if (whole >= 10 || fraction == 0L) "$whole" else "$whole,$fraction"
    return "$sign$number $suffix"
}

/**
 * Input uang: hanya digit, dikelompokkan dengan titik sambil mengetik.
 * Isi field disimpan sebagai digit mentah; titik hanya tampilan. Posisi kursor dipetakan antara
 * keduanya lewat [displayOffset] dan [digitOffset], supaya kursor tidak bergeser saat titik muncul atau hilang.
 */
object MoneyInput {
    private const val MAX_DIGITS = 15

    fun digitsOnly(text: String): String = text.filter { it.isDigit() }.take(MAX_DIGITS)

    /** Digit mentah yang disimpan di state: tanpa nol di depan, karena tampilannya memang tidak menampilkannya. */
    fun normalize(text: String): String = digitsOnly(text).trimStart('0')

    fun grouped(text: String): String = normalize(text).groupThousands()

    /**
     * Posisi kursor di teks yang dikelompokkan, dari posisi [offset] di digit mentah [digits].
     * Kursor di depan digit ke-n ditaruh setelah digit ke-n itu, jadi titik di sebelah kiri tidak ikut mendorongnya.
     */
    fun displayOffset(digits: String, offset: Int): Int {
        val shown = grouped(digits)
        val shownDigits = offset - leadingZeros(digits)
        if (shownDigits <= 0) return 0
        var seen = 0
        shown.forEachIndexed { index, c ->
            if (c.isDigit()) {
                seen++
                if (seen == shownDigits) return index + 1
            }
        }
        return shown.length
    }

    /** Kebalikan [displayOffset]: posisi di digit mentah dari posisi kursor di teks yang dikelompokkan. */
    fun digitOffset(digits: String, displayOffset: Int): Int {
        val shown = grouped(digits)
        val before = shown.take(displayOffset.coerceIn(0, shown.length)).count { it.isDigit() }
        return leadingZeros(digits) + before
    }

    /** Nol di depan yang tidak tampil. Dihitung sebagai digit mentah, tetapi tidak punya posisi di teks tampilan. */
    private fun leadingZeros(digits: String): Int = digits.length - digits.trimStart('0').length

    /** Null bila kosong atau nol; pemanggil menampilkan pesan validasi. */
    fun parse(text: String): Money? = normalize(text).toLongOrNull()?.let { Money(it) }

    fun parseOrZero(text: String): Money = parse(text) ?: Money.ZERO
}
