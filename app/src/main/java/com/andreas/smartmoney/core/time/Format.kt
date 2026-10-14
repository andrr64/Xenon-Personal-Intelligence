package com.andreas.smartmoney.core.time

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Format tanggal Bahasa Indonesia untuk tampilan (zona waktu perangkat). */
object DateFormat {
    private val locale = Locale.forLanguageTag("id-ID")
    private val day = DateTimeFormatter.ofPattern("d MMM yyyy", locale)
    private val dayTime = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", locale)
    private val monthShort = DateTimeFormatter.ofPattern("MMM", locale)
    private val monthYear = DateTimeFormatter.ofPattern("MMMM yyyy", locale)

    fun day(millis: Long, zone: ZoneId = Periods.zone()): String =
        day.format(Instant.ofEpochMilli(millis).atZone(zone))

    fun dayTime(millis: Long, zone: ZoneId = Periods.zone()): String =
        dayTime.format(Instant.ofEpochMilli(millis).atZone(zone))

    /** Label bulan singkat untuk grafik, misalnya "Jan". */
    fun monthShort(monthIndex: Int): String =
        monthShort.format(java.time.LocalDate.of(2000, monthIndex + 1, 1))

    fun monthYear(millis: Long, zone: ZoneId = Periods.zone()): String =
        monthYear.format(Instant.ofEpochMilli(millis).atZone(zone))
}
