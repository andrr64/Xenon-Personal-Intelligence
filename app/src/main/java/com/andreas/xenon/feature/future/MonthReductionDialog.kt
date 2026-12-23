package com.andreas.xenon.feature.future

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.andreas.xenon.R
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.money.MoneyInput
import com.andreas.xenon.core.money.formatRupiah
import com.andreas.xenon.core.ui.components.feedback.InfoNote
import com.andreas.xenon.core.ui.components.layout.KeyValueRow
import com.andreas.xenon.core.ui.components.input.MoneyField
import com.andreas.xenon.core.ui.components.feedback.SoftDialog
import com.andreas.xenon.domain.model.ForecastItemKind
import com.andreas.xenon.domain.usecase.future.MonthReductionRules

/** Satu item yang sedang diatur pengurangannya untuk satu bulan. [reduction] adalah pengurangan yang sudah berlaku. */
data class ReductionTarget(
    val kind: ForecastItemKind,
    val itemId: Long,
    val title: String,
    /** Nominal bulan ini sebelum dikurangi. */
    val amount: Money,
    val reduction: Money?,
)

/**
 * Mengurangi nominal satu item pada bulan yang sedang dibuka. Hanya memengaruhi proyeksi bulan itu. Nol mengembalikan
 * nominal semula.
 */
@Composable
fun MonthReductionDialog(
    target: ReductionTarget,
    onSave: (Money) -> Unit,
    onDismiss: () -> Unit,
) {
    var digits by remember { mutableStateOf(target.reduction?.minor?.toString().orEmpty()) }
    val reduction = MoneyInput.parse(digits) ?: Money.ZERO
    SoftDialog(
        title = target.title,
        onDismissRequest = onDismiss,
        confirmLabel = stringResource(R.string.common_save),
        onConfirm = { onSave(reduction) },
    ) {
        KeyValueRow(stringResource(R.string.future_month_reduce_original), target.amount.formatRupiah())
        MoneyField(
            label = stringResource(R.string.future_month_reduce_field),
            digits = digits,
            onDigitsChange = { digits = it },
        )
        KeyValueRow(
            stringResource(R.string.future_month_reduce_after),
            MonthReductionRules.effective(target.amount, reduction).formatRupiah(),
        )
        InfoNote(stringResource(R.string.future_month_reduce_note))
    }
}
