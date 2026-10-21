package com.andreas.smartmoney.core.time

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** Periode kalender (Q1 = Jan–Mar, dst.) dalam zona waktu perangkat (dokumen 02 §5). */
object Periods {
    /** Pilihan bulan untuk rencana Future dan transaksi berulang: dari bulan ini sampai 5 tahun ke depan. */
    const val PICKER_HORIZON_MONTHS = 60L

    fun zone(): ZoneId = ZoneId.systemDefault()

    fun currentYear(zone: ZoneId = zone()): Int = LocalDate.now(zone).year

    /** Lima batas (epoch ms): awal Q1, Q2, Q3, Q4, dan awal tahun berikutnya. */
    fun quarterBoundaries(year: Int, zone: ZoneId): List<Long> =
        listOf(
            LocalDate.of(year, 1, 1),
            LocalDate.of(year, 4, 1),
            LocalDate.of(year, 7, 1),
            LocalDate.of(year, 10, 1),
            LocalDate.of(year + 1, 1, 1),
        ).map { it.atStartOfDay(zone).toInstant().toEpochMilli() }

    fun yearRange(year: Int, zone: ZoneId): TimeRange {
        val bounds = quarterBoundaries(year, zone)
        return TimeRange(bounds.first(), bounds.last())
    }

    fun monthRange(year: Int, month: Int, zone: ZoneId): TimeRange {
        val start = LocalDate.of(year, month, 1)
        val end = start.plusMonths(1)
        return TimeRange(
            start.atStartOfDay(zone).toInstant().toEpochMilli(),
            end.atStartOfDay(zone).toInstant().toEpochMilli(),
        )
    }

    fun yearOf(epochMillis: Long, zone: ZoneId): Int = zoned(epochMillis, zone).year

    fun monthIndexOf(epochMillis: Long, zone: ZoneId): Int = zoned(epochMillis, zone).monthValue - 1

    fun dayOf(epochMillis: Long, zone: ZoneId): LocalDate = zoned(epochMillis, zone).toLocalDate()

    private fun zoned(epochMillis: Long, zone: ZoneId): ZonedDateTime =
        Instant.ofEpochMilli(epochMillis).atZone(zone)
}
