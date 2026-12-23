@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.xenon.core.ui.components.input

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.andreas.xenon.R
import com.andreas.xenon.core.ui.theme.isLight
import com.andreas.xenon.core.ui.components.feedback.SoftDialog
import com.andreas.xenon.core.ui.components.feedback.Tone
import com.andreas.xenon.core.ui.components.feedback.icon

/**
 * Dialog pemilih tanggal bersama. [onConfirm] menerima milidetik UTC tengah malam tanggal yang dipilih, lalu dialog ditutup.
 */
@Composable
fun AppDatePickerDialog(
    initialMillis: Long,
    onConfirm: (Long) -> Unit,
    onDismiss: () -> Unit,
    confirmLabel: String = stringResource(R.string.tx_date_confirm),
) {
    val scheme = MaterialTheme.colorScheme
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    val pickerColors = DatePickerDefaults.colors(
        containerColor = if (scheme.isLight) scheme.surfaceContainerLowest else scheme.surfaceContainerLow,
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        colors = pickerColors,
        confirmButton = {
            AppButton(
                confirmLabel,
                onClick = {
                    pickerState.selectedDateMillis?.let(onConfirm)
                    onDismiss()
                },
                variant = ButtonVariant.Text,
            )
        },
        dismissButton = { AppButton(stringResource(R.string.common_cancel), onDismiss, variant = ButtonVariant.Text) },
    ) {
        DatePicker(state = pickerState, colors = pickerColors)
    }
}

/** Dialog pemilih jam (format 24 jam). [onConfirm] menerima jam dan menit, lalu dialog ditutup. */
@Composable
fun AppTimePickerDialog(
    initialHour: Int,
    initialMinute: Int,
    onConfirm: (Int, Int) -> Unit,
    onDismiss: () -> Unit,
    title: String = stringResource(R.string.tx_time_label),
    confirmLabel: String = stringResource(R.string.tx_time_confirm),
) {
    val timeState = rememberTimePickerState(initialHour = initialHour, initialMinute = initialMinute, is24Hour = true)
    SoftDialog(
        title = title,
        onDismissRequest = onDismiss,
        icon = Icons.Rounded.Schedule,
        tone = Tone.Lavender,
        confirmLabel = confirmLabel,
        onConfirm = {
            onConfirm(timeState.hour, timeState.minute)
            onDismiss()
        },
    ) {
        TimePicker(state = timeState)
    }
}
