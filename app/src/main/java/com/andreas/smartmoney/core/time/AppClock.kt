package com.andreas.smartmoney.core.time

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Sumber waktu aplikasi. Disuntik (bukan dipanggil langsung) supaya logika tanggal
 * bisa diuji dengan waktu tetap.
 */
interface AppClock {
    fun nowMillis(): Long

    fun today(zone: ZoneId = Periods.zone()): LocalDate =
        Instant.ofEpochMilli(nowMillis()).atZone(zone).toLocalDate()

    fun currentYear(zone: ZoneId = Periods.zone()): Int = today(zone).year
}

object SystemAppClock : AppClock {
    override fun nowMillis(): Long = System.currentTimeMillis()
}
