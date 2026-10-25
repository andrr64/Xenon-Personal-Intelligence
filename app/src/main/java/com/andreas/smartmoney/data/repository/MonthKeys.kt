package com.andreas.smartmoney.data.repository

import java.time.YearMonth

/** Bulan disimpan sebagai yyyyMM (Int), misalnya 2026-10 menjadi 202610. */
fun YearMonth.toKey(): Int = year * 100 + monthValue

fun Int.toYearMonth(): YearMonth = YearMonth.of(this / 100, this % 100)
