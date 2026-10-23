package com.andreas.smartmoney.domain.model

import java.math.BigDecimal
import java.time.LocalDate

/**
 * Mata uang yang didukung. [digits] adalah jumlah desimal pada nominal asal: rupiah dan yen tanpa desimal, yang lain
 * dua. Semua nominal disimpan dalam satuan terkecil (minor units), sama seperti [Money].
 */
enum class Currency(val digits: Int) {
    IDR(0), USD(2), AUD(2), SGD(2), EUR(2), JPY(0), CNY(2);

    companion object {
        /** Mata uang dari kode yang tersimpan. Kode tak dikenal dianggap rupiah, supaya data lama tetap terbaca. */
        fun of(code: String): Currency = entries.firstOrNull { it.name == code } ?: IDR
    }
}

/** Faktor satuan terkecil untuk satu satuan utuh, misalnya 100 untuk USD dan 1 untuk IDR. */
val Currency.minorPerUnit: Long
    get() {
        var factor = 1L
        repeat(digits) { factor *= 10 }
        return factor
    }

/**
 * Mata uang asal sebuah transaksi. [originalAmount] adalah nominal dalam [currency] (satuan terkecil), [idrPerUnit]
 * kurs yang dipakai, dan [source] asal kursnya. Transaksi rupiah memakai [RUPIAH] dengan semua nilainya null.
 */
data class TxFx(
    val currency: Currency,
    val originalAmount: Long?,
    val idrPerUnit: BigDecimal?,
    val source: RateSource?,
) {
    companion object {
        val RUPIAH = TxFx(Currency.IDR, null, null, null)
    }
}

/** Sumber kurs: diambil dari penyedia, dibaca dari cache lokal, atau diisi pengguna sendiri. */
enum class RateSource { AUTO, CACHE, MANUAL }

/**
 * Kurs satu mata uang terhadap rupiah. [idrPerUnit] adalah rupiah untuk satu satuan mata uang asal (misalnya satu USD).
 * [date] adalah tanggal transaksi yang dipakai; [sourceDate] adalah tanggal kurs yang sebenarnya dipakai, karena akhir
 * pekan dan hari libur memakai kurs hari kerja sebelumnya.
 */
data class ExchangeRate(
    val currency: Currency,
    val date: LocalDate,
    val idrPerUnit: BigDecimal,
    val sourceDate: LocalDate,
    val source: RateSource,
)
