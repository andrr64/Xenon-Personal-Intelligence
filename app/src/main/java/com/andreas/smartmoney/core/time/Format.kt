package com.andreas.smartmoney.core.time

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Judul kelompok harian. Penanda untuk hari ini dan kemarin diterjemahkan di UI lewat strings.xml,
 * sedangkan [Date] sudah berupa teks tanggal.
 */
sealed interface DayLabel {
    data object Today : DayLabel
    data object Yesterday : DayLabel
    data class Date(val text: String) : DayLabel
}

/** Format tanggal Bahasa Indonesia untuk tampilan (zona waktu perangkat). */
object DateFormat {
    private val locale = Locale.forLanguageTag("id-ID")
    private val day = DateTimeFormatter.ofPattern("d MMM yyyy", locale)
    private val dayTime = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", locale)
    private val time = DateTimeFormatter.ofPattern("HH:mm", locale)
    private val monthShort = DateTimeFormatter.ofPattern("MMM", locale)
    private val monthName = DateTimeFormatter.ofPattern("MMMM", locale)
    private val monthYear = DateTimeFormatter.ofPattern("MMMM yyyy", locale)

    fun day(millis: Long, zone: ZoneId = Periods.zone()): String =
        day.format(Instant.ofEpochMilli(millis).atZone(zone))

    fun dayTime(millis: Long, zone: ZoneId = Periods.zone()): String =
        dayTime.format(Instant.ofEpochMilli(millis).atZone(zone))

    /** Jam dan menit saja, misalnya "09:00". */
    fun time(millis: Long, zone: ZoneId = Periods.zone()): String =
        time.format(Instant.ofEpochMilli(millis).atZone(zone))

    /** Label bulan singkat untuk grafik, misalnya "Jan". */
    fun monthShort(monthIndex: Int): String =
        monthShort.format(java.time.LocalDate.of(2000, monthIndex + 1, 1))

    /** Nama bulan lengkap, misalnya "Oktober". */
    fun monthName(monthIndex: Int): String =
        monthName.format(java.time.LocalDate.of(2000, monthIndex + 1, 1)).replaceFirstChar { it.uppercase() }

    fun monthYear(millis: Long, zone: ZoneId = Periods.zone()): String =
        monthYear.format(Instant.ofEpochMilli(millis).atZone(zone))

    /** Judul kelompok harian: [DayLabel.Today], [DayLabel.Yesterday], atau tanggal pendek (dengan tahun bila bukan tahun ini). */
    fun dayLabel(date: LocalDate, today: LocalDate): DayLabel = when {
        date == today -> DayLabel.Today
        date == today.minusDays(1) -> DayLabel.Yesterday
        date.year == today.year -> DayLabel.Date(dayShort.format(date))
        else -> DayLabel.Date(dayShortYear.format(date))
    }

    private val dayShort = DateTimeFormatter.ofPattern("EEE, d MMM", locale)
    private val dayShortYear = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", locale)
}
