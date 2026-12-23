package com.andreas.xenon.core.ui.components.input

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.andreas.xenon.R
import com.andreas.xenon.core.time.DateFormat
import java.time.YearMonth
import com.andreas.xenon.core.ui.components.feedback.icon

/**
 * Field bulan mulai dan bulan akhir. Keduanya membuka [MonthPickerDialog] dengan batas [first]..[last],
 * jadi pengguna memilih lewat kalender kecil, bukan daftar panjang.
 */
@Composable
fun MonthRangeFields(
    startLabel: String,
    endLabel: String,
    start: YearMonth,
    end: YearMonth,
    first: YearMonth,
    last: YearMonth,
    onStart: (YearMonth) -> Unit,
    onEnd: (YearMonth) -> Unit,
) {
    var pickingStart by remember { mutableStateOf(false) }
    var pickingEnd by remember { mutableStateOf(false) }

    SelectField(
        label = startLabel,
        value = DateFormat.monthYear(start),
        icon = Icons.Rounded.CalendarMonth,
        onClick = { pickingStart = true },
    )
    SelectField(
        label = endLabel,
        value = DateFormat.monthYear(end),
        icon = Icons.Rounded.CalendarMonth,
        onClick = { pickingEnd = true },
    )

    if (pickingStart) {
        MonthPickerDialog(
            title = stringResource(R.string.plan_pick_start),
            selected = start,
            first = first,
            last = last,
            onSelect = {
                onStart(it)
                pickingStart = false
            },
            onDismiss = { pickingStart = false },
        )
    }
    if (pickingEnd) {
        MonthPickerDialog(
            title = stringResource(R.string.plan_pick_end),
            selected = end,
            first = first,
            last = last,
            onSelect = {
                onEnd(it)
                pickingEnd = false
            },
            onDismiss = { pickingEnd = false },
        )
    }
}
