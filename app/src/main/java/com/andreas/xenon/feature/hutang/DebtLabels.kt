package com.andreas.xenon.feature.hutang

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.andreas.xenon.R
import com.andreas.xenon.domain.model.DebtUrgency
import com.andreas.xenon.domain.model.InstallmentCategory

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
