package com.andreas.smartmoney.feature.limits

import com.andreas.smartmoney.core.time.label
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.money.formatRupiah
import com.andreas.smartmoney.core.time.DateFormat
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.domain.model.PeriodWindow
import com.andreas.smartmoney.domain.model.SpendLimitLevel
import com.andreas.smartmoney.domain.model.SpendLimitPeriod
import com.andreas.smartmoney.domain.model.SpendLimitStatus
import java.time.LocalDate
import java.time.ZoneOffset

private const val DAY_MILLIS = 86_400_000L

@StringRes
internal fun SpendLimitPeriod.labelRes(): Int = when (this) {
    SpendLimitPeriod.DAILY -> R.string.limit_period_daily
    SpendLimitPeriod.WEEKLY -> R.string.limit_period_weekly
    SpendLimitPeriod.MONTHLY -> R.string.limit_period_monthly
}

/** Warna pemakaian: hijau selama aman, peach saat mendekati batas, rose saat batas tercapai. */
internal fun SpendLimitLevel.tone(): Tone = when (this) {
    SpendLimitLevel.OK -> Tone.Mint
    SpendLimitLevel.NEAR -> Tone.Peach
    SpendLimitLevel.OVER -> Tone.Rose
}

/** Bagian batas yang sudah terpakai, 0 sampai 1, untuk lebar batang pemakaian. */
internal fun SpendLimitStatus.fraction(): Float =
    (spent.minor.toFloat() / limit.amount.minor).coerceIn(0f, 1f)

/** Kalimat status di bawah nama kategori. */
@Composable
internal fun SpendLimitStatus.message(): String = when (level) {
    SpendLimitLevel.OK -> stringResource(R.string.limit_remaining, remaining.formatRupiah())
    SpendLimitLevel.NEAR -> stringResource(R.string.limit_near, remaining.formatRupiah())
    SpendLimitLevel.OVER -> stringResource(R.string.limit_reached)
}

/** Rentang periode dalam format biasa, misalnya "1 Okt 2026 – 31 Okt 2026". */
@Composable
internal fun PeriodWindow.label(): String =
    stringResource(R.string.limit_window, start.dayLabel(), end.dayLabel())

private fun LocalDate.dayLabel(): String = DateFormat.day(toEpochDay() * DAY_MILLIS, ZoneOffset.UTC)
