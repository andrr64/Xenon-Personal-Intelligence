package com.andreas.smartmoney.core.time

import java.time.YearMonth

/** Bulan panjang untuk tampilan, misalnya "Oktober 2026". */
fun YearMonth.label(): String = "${DateFormat.monthName(monthValue - 1)} $year"

/** Bulan singkat untuk grafik dan lencana, misalnya "Okt". */
fun YearMonth.shortLabel(): String = DateFormat.monthShort(monthValue - 1)
