package com.andreas.xenon.feature.limits

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.andreas.xenon.R
import com.andreas.xenon.core.money.formatRupiah
import com.andreas.xenon.core.time.DateFormat
import com.andreas.xenon.core.ui.components.feedback.Tone
import com.andreas.xenon.domain.model.PeriodWindow
import com.andreas.xenon.domain.model.SpendLimit
import com.andreas.xenon.domain.model.SpendLimitLevel
import com.andreas.xenon.domain.model.SpendLimitPeriod
import com.andreas.xenon.domain.model.SpendLimitStatus

@StringRes
internal fun SpendLimitPeriod.labelRes(): Int = when (this) {
    SpendLimitPeriod.DAILY -> R.string.limit_period_daily
    SpendLimitPeriod.WEEKLY -> R.string.limit_period_weekly
    SpendLimitPeriod.MONTHLY -> R.string.limit_period_monthly
    SpendLimitPeriod.CUSTOM_DATE -> R.string.limit_period_custom_date
}

/** Label badge periode batas; menampilkan tanggal reset untuk siklus per tanggal. */
@Composable
internal fun SpendLimit.periodLabel(): String =
    if (period == SpendLimitPeriod.CUSTOM_DATE && anchorDay != null) {
        stringResource(R.string.limit_period_custom_date_badge, anchorDay)
    } else {
        stringResource(period.labelRes())
    }

/** Warna pemakaian: hijau selama aman, peach saat mendekati batas, rose saat batas tercapai. */
internal fun SpendLimitLevel.tone(): Tone = when (this) {
    SpendLimitLevel.OK -> Tone.Mint
    SpendLimitLevel.NEAR -> Tone.Peach
    SpendLimitLevel.OVER -> Tone.Rose
}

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
    stringResource(R.string.limit_window, DateFormat.day(start), DateFormat.day(end))
