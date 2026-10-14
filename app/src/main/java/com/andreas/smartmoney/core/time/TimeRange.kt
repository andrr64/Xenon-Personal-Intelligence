package com.andreas.smartmoney.core.time

/** Rentang waktu setengah terbuka [fromMillis, toMillis) dalam epoch milidetik. */
data class TimeRange(val fromMillis: Long, val toMillis: Long) {
    companion object {
        val ALL = TimeRange(0L, Long.MAX_VALUE)
    }
}
