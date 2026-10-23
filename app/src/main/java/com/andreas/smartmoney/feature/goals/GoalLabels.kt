package com.andreas.smartmoney.feature.goals

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.time.DateFormat
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.domain.model.GoalPriority
import com.andreas.smartmoney.domain.model.GoalTarget
import com.andreas.smartmoney.feature.future.label
import java.time.LocalDate
import java.time.ZoneOffset

private const val DAY_MILLIS = 86_400_000L

@StringRes
internal fun GoalPriority.labelRes(): Int = when (this) {
    GoalPriority.PRIMARY -> R.string.goals_priority_primary
    GoalPriority.SECONDARY -> R.string.goals_priority_secondary
    GoalPriority.TERTIARY -> R.string.goals_priority_tertiary
}

/** Warna lencana prioritas: primer paling menonjol. */
internal fun GoalPriority.tone(): Tone = when (this) {
    GoalPriority.PRIMARY -> Tone.Rose
    GoalPriority.SECONDARY -> Tone.Peach
    GoalPriority.TERTIARY -> Tone.Sky
}

/** Tanggal target dalam format biasa, misalnya "15 Jun 2027". */
internal fun LocalDate.dayLabel(): String = DateFormat.day(toEpochDay() * DAY_MILLIS, ZoneOffset.UTC)

/** Millis UTC tengah malam untuk tanggal ini, format yang dipakai pemilih tanggal. */
internal fun LocalDate.toPickerMillis(): Long = toEpochDay() * DAY_MILLIS

/** Kebalikan [toPickerMillis]: millis dari pemilih tanggal kembali menjadi tanggal. */
internal fun pickedDate(millis: Long): LocalDate = LocalDate.ofEpochDay(millis / DAY_MILLIS)

/** Teks target untuk daftar, atau null bila tanpa target. */
@Composable
internal fun GoalTarget.summaryOrNull(): String? = when (this) {
    GoalTarget.None -> null
    is GoalTarget.Month -> stringResource(R.string.goals_target_value, month.label())
    is GoalTarget.Day -> stringResource(R.string.goals_target_value, date.dayLabel())
}
