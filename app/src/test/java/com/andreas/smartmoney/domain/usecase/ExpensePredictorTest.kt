package com.andreas.smartmoney.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpensePredictorTest {
    @Test
    fun `tanpa riwayat prediksinya nol dan tidak yakin`() {
        val estimate = ExpensePredictor.next(emptyList())
        assertEquals(0L, estimate.expected)
        assertEquals(0L, estimate.high)
        assertFalse(estimate.confident)
    }

    @Test
    fun `pengeluaran yang selalu sama diprediksi persis sama`() {
        val estimate = ExpensePredictor.next(List(6) { 600_000L })
        assertEquals(600_000L, estimate.expected)
        assertEquals(600_000L, estimate.high)
        assertTrue(estimate.confident)
    }

    @Test
    fun `bulan tanpa pengeluaran yang dihitung nol menurunkan prediksi`() {
        val estimate = ExpensePredictor.next(listOf(0L, 0L, 0L, 0L, 900_000L, 0L))
        assertTrue(estimate.expected in 0L..400_000L)
    }

    @Test
    fun `riwayat yang naik diprediksi di atas rata-rata dan tidak melewati nilai tertinggi`() {
        val series = (1..9).map { 100_000L * it }
        val estimate = ExpensePredictor.next(series)
        assertTrue(estimate.expected > 500_000L)
        assertTrue(estimate.expected <= 900_000L)
    }

    @Test
    fun `satu lonjakan besar tidak menarik prediksi ke rata-rata`() {
        val estimate = ExpensePredictor.next(listOf(100_000L, 100_000L, 100_000L, 100_000L, 100_000L, 1_000_000L))
        // Rata-ratanya sekitar 233 ribu. Median dan rata-rata 3 bulan terakhir tidak terpengaruh penuh oleh lonjakan.
        assertTrue(estimate.expected < 400_000L)
        assertTrue(estimate.expected >= 100_000L)
    }

    @Test
    fun `batas atas tidak pernah lebih kecil dari prediksi`() {
        val estimate = ExpensePredictor.next(listOf(300_000L, 900_000L, 100_000L, 700_000L, 500_000L, 1_200_000L))
        assertTrue(estimate.high >= estimate.expected)
    }

    @Test
    fun `riwayat kurang dari tiga bulan diberi tanda belum yakin`() {
        assertFalse(ExpensePredictor.next(listOf(500_000L, 600_000L)).confident)
        assertTrue(ExpensePredictor.next(listOf(500_000L, 600_000L, 550_000L)).confident)
    }

    @Test
    fun `hasil sama untuk masukan yang sama`() {
        val series = listOf(250_000L, 400_000L, 150_000L, 380_000L, 420_000L, 390_000L, 610_000L)
        assertEquals(ExpensePredictor.next(series), ExpensePredictor.next(series))
    }
}
