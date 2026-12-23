package com.andreas.xenon.feature.hutang

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.andreas.xenon.R
import com.andreas.xenon.core.ui.icons.CategoryPalette
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.time.DateFormat
import com.andreas.xenon.core.ui.components.feedback.AppBottomSheet
import com.andreas.xenon.core.ui.components.feedback.EmptyHint
import com.andreas.xenon.core.ui.components.layout.SectionCard
import com.andreas.xenon.core.ui.components.finance.toComposeColor
import com.andreas.xenon.domain.model.DebtUrgency
import com.andreas.xenon.domain.usecase.debt.CreditorShare
import com.andreas.xenon.domain.usecase.debt.HutangKindFilter
import com.andreas.xenon.domain.usecase.debt.HutangStats
import com.andreas.xenon.domain.usecase.debt.HutangStatusFilter
import com.andreas.xenon.domain.usecase.debt.MonthDue

/** Sheet filter lengkap (status, jenis, kreditur, urgensi) agar layar utama tetap ringkas. */
@Composable
internal fun HutangFilterSheet(
    ui: HutangUi,
    onStatus: (HutangStatusFilter) -> Unit,
    onKind: (HutangKindFilter) -> Unit,
    onCreditor: (String?) -> Unit,
    onUrgency: (DebtUrgency?) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    AppBottomSheet(
        title = stringResource(R.string.hutang_filter_title),
        onDismissRequest = onDismiss,
        confirmLabel = stringResource(R.string.hutang_filter_apply),
        onConfirm = onDismiss,
    ) {
        FilterControls(
            ui = ui,
            onStatus = onStatus,
            onKind = onKind,
            onCreditor = onCreditor,
            onUrgency = onUrgency,
            onClear = onClear,
        )
    }
}

/** Sheet statistik & grafik rincian hutang (donat kreditur + jatuh tempo 12 bulan ke depan). */
@Composable
internal fun HutangStatsSheet(ui: HutangUi, onDismiss: () -> Unit) {
    AppBottomSheet(
        title = stringResource(R.string.hutang_stats_sheet_title),
        onDismissRequest = onDismiss,
        confirmLabel = stringResource(R.string.hutang_close),
        onConfirm = onDismiss,
    ) {
        ui.stats?.let { StatsSection(it) }
        ChartSection(ui)
    }
}

/** Sisa per kreditur dan jatuh tempo per bulan. Keduanya mengikuti hasil filter. */
@Composable
private fun ChartSection(ui: HutangUi) {
    val palette = CategoryPalette.hexes.mapNotNull { it.toComposeColor() }
    val otherLabel = stringResource(R.string.hutang_chart_creditor_other)

    if (ui.creditorShares.isEmpty()) {
        EmptyHint(
            title = stringResource(R.string.hutang_chart_creditor_empty_title),
            message = stringResource(R.string.hutang_chart_creditor_empty_message),
            icon = Icons.Rounded.Payments,
        )
    } else {
        val total = Money.sum(ui.creditorShares.map { it.amount })
        SectionCard(title = stringResource(R.string.hutang_chart_creditor_title)) {
            CreditorBreakdown(
                shares = ui.creditorShares,
                colors = ui.creditorShares.indices.map { palette[it % palette.size] },
                total = total,
                otherLabel = otherLabel,
            )
        }
    }

    val hasDue = ui.monthlyDue.any { it.paid.minor > 0L || it.unpaid.minor > 0L }
    if (!hasDue) {
        EmptyHint(
            title = stringResource(R.string.hutang_chart_month_empty_title),
            message = stringResource(R.string.hutang_chart_month_empty_message),
            icon = Icons.Rounded.Payments,
        )
    } else {
        SectionCard(title = stringResource(R.string.hutang_chart_month_title)) {
            DueByMonthChart(
                months = ui.monthlyDue,
                labels = ui.monthlyDue.map { DateFormat.monthShort(it.month.monthValue - 1) },
                paidLabel = stringResource(R.string.hutang_chart_paid),
                unpaidLabel = stringResource(R.string.hutang_chart_unpaid),
                description = stringResource(R.string.hutang_chart_month_desc),
            )
        }
    }
}
