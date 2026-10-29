package com.andreas.xenon.domain.usecase

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToLong

/**
 * Prediksi pengeluaran bulan berikutnya untuk satu kategori dari deret pengeluaran bulanan.
 *
 * Algoritma: ensemble (rata-rata berbobot) dari empat peramal sederhana. Bobot setiap peramal diturunkan dari
 * backtest satu langkah ke depan pada riwayat kategori itu sendiri: peramal yang lebih sering meleset diberi bobot
 * lebih kecil. Dengan begitu kategori yang stabil memakai rata-rata, dan kategori yang sedang naik atau turun
 * memakai peramal yang lebih cepat mengikuti perubahan. Batas atas diambil dari sebaran galat backtest (persentil 90).
 *
 * Murni dan deterministik; uang tetap Long, Double hanya di dalam perhitungan.
 */
object ExpensePredictor {
    /** Bobot EWMA: makin besar, makin cepat mengikuti bulan terbaru. */
    private const val EWMA_ALPHA = 0.35
    private const val RECENT_WINDOW = 3

    /** Riwayat minimal sebelum sebuah bulan bisa dijadikan titik uji backtest. */
    private const val MIN_BACKTEST_PREFIX = 3

    /** Jumlah bulan minimal agar prediksi dianggap cukup yakin (sama dengan FutureForecaster.MIN_CONFIDENT_MONTHS). */
    private const val MIN_CONFIDENT_MONTHS = 3

    private const val Z_P90 = 1.2816
    private const val MAD_TO_SIGMA = 1.4826

    /** Galat rata-rata ditambah satu rupiah agar pembagian tidak nol saat peramal tepat sempurna. */
    private const val ERROR_FLOOR = 1.0

    /** Hasil prediksi satu kategori untuk bulan berikutnya. [confident] false bila riwayatnya masih sedikit. */
    data class Estimate(val expected: Long, val high: Long, val confident: Boolean)

    private val forecasters: List<(List<Double>) -> Double> = listOf(
        { series -> series.average() },
        { series -> median(series) },
        { series -> ewma(series) },
        { series -> series.takeLast(RECENT_WINDOW).average() },
    )

    /**
     * Prediksi untuk bulan setelah deret [series] berakhir. [series] diurutkan dari bulan terlama, dan bulan tanpa
     * pengeluaran harus tetap berisi nol.
     */
    fun next(series: List<Long>): Estimate {
        if (series.isEmpty()) return Estimate(expected = 0L, high = 0L, confident = false)
        val y = series.map { it.toDouble() }
        val weights = weights(y)
        val expected = ensemble(y, weights)
        val residuals = backtestResiduals(y, weights)
        val sigma = if (residuals.isEmpty()) {
            // Riwayat terlalu pendek untuk backtest: sebaran diambil dari data itu sendiri.
            val medY = median(y)
            MAD_TO_SIGMA * median(y.map { abs(it - medY) })
        } else {
            val medRes = median(residuals)
            MAD_TO_SIGMA * median(residuals.map { abs(it - medRes) })
        }
        val high = max(expected, expected + Z_P90 * sigma)
        return Estimate(
            expected = max(0.0, expected).roundToLong(),
            high = max(0.0, high).roundToLong(),
            confident = y.size >= MIN_CONFIDENT_MONTHS,
        )
    }

    /** Bobot tiap peramal, dijumlahkan menjadi 1. Tanpa cukup riwayat untuk backtest, bobotnya sama rata. */
    private fun weights(y: List<Double>): DoubleArray {
        val uniform = DoubleArray(forecasters.size) { 1.0 / forecasters.size }
        if (y.size <= MIN_BACKTEST_PREFIX) return uniform
        val errors = DoubleArray(forecasters.size)
        var tests = 0
        for (t in MIN_BACKTEST_PREFIX until y.size) {
            val prefix = y.subList(0, t)
            forecasters.forEachIndexed { i, f -> errors[i] += abs(f(prefix) - y[t]) }
            tests++
        }
        val inverse = DoubleArray(forecasters.size) { i -> 1.0 / (errors[i] / tests + ERROR_FLOOR) }
        val total = inverse.sum()
        return DoubleArray(forecasters.size) { i -> inverse[i] / total }
    }

    /** Ramalan ensemble untuk bulan setelah [series]. */
    private fun ensemble(series: List<Double>, weights: DoubleArray): Double =
        forecasters.indices.sumOf { i -> weights[i] * forecasters[i](series) }

    /** Galat ensemble pada setiap bulan uji, untuk mengukur sebaran (dan batas atas). */
    private fun backtestResiduals(y: List<Double>, weights: DoubleArray): List<Double> {
        if (y.size <= MIN_BACKTEST_PREFIX) return emptyList()
        return (MIN_BACKTEST_PREFIX until y.size).map { t -> y[t] - ensemble(y.subList(0, t), weights) }
    }

    private fun ewma(series: List<Double>): Double {
        var level = series.first()
        for (i in 1 until series.size) level = EWMA_ALPHA * series[i] + (1 - EWMA_ALPHA) * level
        return level
    }

    private fun median(values: List<Double>): Double {
        if (values.isEmpty()) return 0.0
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2.0
    }
}
