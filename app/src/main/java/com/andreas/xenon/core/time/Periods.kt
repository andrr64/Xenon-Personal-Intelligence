package com.andreas.xenon.core.time

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime

/** Periode kalender (Q1 = Jan–Mar, dst.) dalam zona waktu perangkat (dokumen 02 §5). */
object Periods {
    const val DAY_MILLIS = 86_400_000L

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
        ).map { it.startOfDayMillis(zone) }

    fun yearRange(year: Int, zone: ZoneId): TimeRange {
        val bounds = quarterBoundaries(year, zone)
        return TimeRange(bounds.first(), bounds.last())
    }

    fun monthRange(year: Int, month: Int, zone: ZoneId): TimeRange {
        val start = LocalDate.of(year, month, 1)
        val end = start.plusMonths(1)
        return TimeRange(start.startOfDayMillis(zone), end.startOfDayMillis(zone))
    }

    fun yearOf(epochMillis: Long, zone: ZoneId): Int = zoned(epochMillis, zone).year

    fun monthIndexOf(epochMillis: Long, zone: ZoneId): Int = zoned(epochMillis, zone).monthValue - 1

    fun dayOf(epochMillis: Long, zone: ZoneId): LocalDate = zoned(epochMillis, zone).toLocalDate()

    /** Menggabungkan tanggal dari pemilih tanggal (tengah malam UTC) dengan jam yang sudah dipilih di [zone]. */
    fun mergeUtcDateAndTime(currentMillis: Long, pickedUtcMillis: Long, zone: ZoneId = zone()): Long {
        val date = Instant.ofEpochMilli(pickedUtcMillis).atZone(ZoneOffset.UTC).toLocalDate()
        val time = Instant.ofEpochMilli(currentMillis).atZone(zone).toLocalTime()
        return date.atTime(time).atZone(zone).toInstant().toEpochMilli()
    }

    /** Mengganti jam dan menit dari [currentMillis] dengan [hour]:[minute]; detik dan milidetik dibuang. */
    fun withTimeOfDay(currentMillis: Long, hour: Int, minute: Int, zone: ZoneId = zone()): Long =
        Instant.ofEpochMilli(currentMillis).atZone(zone)
            .withHour(hour).withMinute(minute).withSecond(0).withNano(0)
            .toInstant().toEpochMilli()

    /** Daftar bulan berurutan dalam rentang [start]..[end] (keduanya termasuk). Kosong bila akhir mendahului awal. */
    fun monthRange(start: YearMonth, end: YearMonth): List<YearMonth> =
        generateSequence(start) { it.plusMonths(1) }.takeWhile { !it.isAfter(end) }.toList()

    private fun zoned(epochMillis: Long, zone: ZoneId): ZonedDateTime =
        Instant.ofEpochMilli(epochMillis).atZone(zone)
}

/** Bulan disimpan sebagai yyyyMM (Int), misalnya 2026-10 menjadi 202610. */
fun YearMonth.toKey(): Int = year * 100 + monthValue

fun Int.toYearMonth(): YearMonth = YearMonth.of(this / 100, this % 100)

fun Int.toYearMonthOrNull(): YearMonth? = runCatching { toYearMonth() }.getOrNull()

/** Awal hari (00:00) dalam epoch ms pada [zone]. */
fun LocalDate.startOfDayMillis(zone: ZoneId = Periods.zone()): Long =
    atStartOfDay(zone).toInstant().toEpochMilli()

/** True bila bulan berada dalam rentang inklusif [start]..[end]. */
fun YearMonth.isInRange(start: YearMonth, end: YearMonth): Boolean =
    !isBefore(start) && !isAfter(end)

/** Millis UTC tengah malam untuk tanggal ini, format yang dipakai pemilih tanggal Material 3. */
fun LocalDate.toUtcPickerMillis(): Long = toEpochDay() * Periods.DAY_MILLIS

/** Kebalikan [toUtcPickerMillis]: millis dari pemilih tanggal kembali menjadi tanggal lokal. */
fun utcPickerMillisToLocalDate(millis: Long): LocalDate = LocalDate.ofEpochDay(millis / Periods.DAY_MILLIS)
