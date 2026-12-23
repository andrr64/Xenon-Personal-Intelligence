package com.andreas.xenon.feature.goals

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.andreas.xenon.R
import com.andreas.xenon.core.time.DateFormat
import com.andreas.xenon.core.ui.components.feedback.Tone
import com.andreas.xenon.domain.model.GoalPriority
import com.andreas.xenon.domain.model.GoalTarget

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

/** Teks target untuk daftar, atau null bila tanpa target. */
@Composable
internal fun GoalTarget.summaryOrNull(): String? = when (this) {
    GoalTarget.None -> null
    is GoalTarget.Month -> stringResource(R.string.goals_target_value, DateFormat.monthYear(month))
    is GoalTarget.Day -> stringResource(R.string.goals_target_value, DateFormat.day(date))
}
