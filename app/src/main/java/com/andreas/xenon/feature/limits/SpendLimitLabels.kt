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
    SpendLimitPeriod.CUSTOM_WEEKLY -> R.string.limit_period_custom_weekly
    SpendLimitPeriod.CUSTOM_DATE -> R.string.limit_period_custom_monthly
}

/** Label badge periode batas; menampilkan tanggal mulai atau tanggal reset untuk siklus custom. */
@Composable
internal fun SpendLimit.periodLabel(): String = when (period) {
    SpendLimitPeriod.CUSTOM_WEEKLY -> anchorDate?.let {
        stringResource(R.string.limit_period_custom_weekly_badge, DateFormat.day(it))
    } ?: stringResource(R.string.limit_period_custom_weekly_badge_short)
    SpendLimitPeriod.CUSTOM_DATE -> {
        val day = anchorDate?.dayOfMonth ?: anchorDay
        if (day != null) {
            stringResource(R.string.limit_period_custom_date_badge, day)
        } else {
            stringResource(period.labelRes())
        }
    }
    SpendLimitPeriod.DAILY, SpendLimitPeriod.WEEKLY, SpendLimitPeriod.MONTHLY ->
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
internal fun SpendLimitStatus.message(): String = when {
    isUpcoming -> stringResource(R.string.limit_upcoming_message, DateFormat.day(window.start))
    level == SpendLimitLevel.OK -> stringResource(R.string.limit_remaining, remaining.formatRupiah())
    level == SpendLimitLevel.NEAR -> stringResource(R.string.limit_near, remaining.formatRupiah())
    else -> stringResource(R.string.limit_reached)
}

/** Rentang periode dalam format biasa, misalnya "1 Okt 2026 – 31 Okt 2026". */
@Composable
internal fun PeriodWindow.label(): String =
    stringResource(R.string.limit_window, DateFormat.day(start), DateFormat.day(end))
