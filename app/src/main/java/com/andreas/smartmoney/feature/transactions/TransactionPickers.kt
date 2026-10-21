@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.smartmoney.feature.transactions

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
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.ui.components.AppButton
import com.andreas.smartmoney.core.ui.components.ButtonVariant
import com.andreas.smartmoney.core.ui.components.SoftDialog
import com.andreas.smartmoney.core.ui.components.Tone
import java.time.ZonedDateTime

/** Pilih tanggal. [onPicked] menerima milidetik UTC tengah malam tanggal yang dipilih, lalu dialog ditutup. */
@Composable
internal fun TransactionDatePicker(occurredAt: Long, onPicked: (Long) -> Unit, onDismiss: () -> Unit) {
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = occurredAt)
    val pickerColors = DatePickerDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        colors = pickerColors,
        confirmButton = {
            AppButton(
                stringResource(R.string.tx_date_confirm),
                onClick = {
                    pickerState.selectedDateMillis?.let(onPicked)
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

/** Pilih jam (format 24 jam). [onPicked] menerima jam dan menit, lalu dialog ditutup. */
@Composable
internal fun TransactionTimePicker(localTime: ZonedDateTime, onPicked: (Int, Int) -> Unit, onDismiss: () -> Unit) {
    val timeState = rememberTimePickerState(initialHour = localTime.hour, initialMinute = localTime.minute, is24Hour = true)
    SoftDialog(
        title = stringResource(R.string.tx_time_label),
        onDismissRequest = onDismiss,
        icon = Icons.Rounded.Schedule,
        tone = Tone.Lavender,
        confirmLabel = stringResource(R.string.tx_time_confirm),
        onConfirm = {
            onPicked(timeState.hour, timeState.minute)
            onDismiss()
        },
    ) {
        TimePicker(state = timeState)
    }
}
