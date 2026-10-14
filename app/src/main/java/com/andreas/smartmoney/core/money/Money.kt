package com.andreas.smartmoney.core.money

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

    companion object {
        val ZERO = Money(0L)

        /** Batas satu transaksi: Rp 1 triliun (dokumen 02 §2.3). */
        const val MAX_PER_TRANSACTION = 1_000_000_000_000L

        fun sum(items: Iterable<Money>): Money = items.fold(ZERO) { acc, m -> acc + m }
    }
}

/** Format rupiah sendiri agar hasilnya sama di semua perangkat. Contoh: Rp 1.234.567 */
fun Money.formatRupiah(): String {
    val digits = abs(minor).toString().reversed().chunked(3).joinToString(".").reversed()
    return (if (minor < 0) "-Rp " else "Rp ") + digits
}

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

/** Input uang: hanya digit, dikelompokkan dengan titik sambil mengetik. */
object MoneyInput {
    private const val MAX_DIGITS = 15

    fun digitsOnly(text: String): String = text.filter { it.isDigit() }.take(MAX_DIGITS)

    fun grouped(text: String): String =
        digitsOnly(text).trimStart('0').reversed().chunked(3).joinToString(".").reversed()

    /** Null bila kosong atau nol; pemanggil menampilkan pesan validasi. */
    fun parse(text: String): Money? = digitsOnly(text).trimStart('0').toLongOrNull()?.let { Money(it) }
}
