package com.andreas.smartmoney.feature.hutang

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.time.DateFormat
import com.andreas.smartmoney.core.time.Periods
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.domain.model.DebtUrgency
import com.andreas.smartmoney.domain.model.InstallmentCategory
import java.time.LocalDate

/** Tanggal pendek untuk tampilan, misalnya "15 Nov 2026". */
internal fun LocalDate.shortLabel(): String =
    DateFormat.day(atStartOfDay(Periods.zone()).toInstant().toEpochMilli())

internal fun DebtUrgency.tone(): Tone = when (this) {
    DebtUrgency.PRIMER -> Tone.Rose
    DebtUrgency.TERSIER -> Tone.Peach
    DebtUrgency.SEKUNDER -> Tone.Neutral
}

@Composable
internal fun DebtUrgency.label(): String = stringResource(
    when (this) {
        DebtUrgency.PRIMER -> R.string.hutang_urgency_primer
        DebtUrgency.TERSIER -> R.string.hutang_urgency_tersier
        DebtUrgency.SEKUNDER -> R.string.hutang_urgency_sekunder
    },
)

@Composable
internal fun InstallmentCategory.label(): String = stringResource(
    when (this) {
        InstallmentCategory.BNPL -> R.string.hutang_category_bnpl
        InstallmentCategory.KREDIT -> R.string.hutang_category_kredit
        InstallmentCategory.PINJOL -> R.string.hutang_category_pinjol
        InstallmentCategory.KARTU_KREDIT -> R.string.hutang_category_kartu_kredit
        InstallmentCategory.LAINNYA -> R.string.hutang_category_lainnya
    },
)

/** Persentase bunga untuk tampilan: 250 basis poin menjadi "2,5%". */
internal fun Int.percentLabel(): String {
    val whole = this / 100
    val fraction = this % 100
    return when {
        fraction == 0 -> "$whole%"
        fraction % 10 == 0 -> "$whole,${fraction / 10}%"
        else -> "$whole,${"%02d".format(fraction)}%"
    }
}
