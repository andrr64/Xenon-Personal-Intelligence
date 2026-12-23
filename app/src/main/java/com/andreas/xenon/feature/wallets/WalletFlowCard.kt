package com.andreas.xenon.feature.wallets

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.andreas.xenon.R
import com.andreas.xenon.core.time.DateFormat
import com.andreas.xenon.core.ui.components.chart.ChartSeries
import com.andreas.xenon.core.ui.components.chart.GroupedBarChart
import com.andreas.xenon.core.ui.components.layout.SectionCard
import com.andreas.xenon.core.ui.theme.LocalMoneyColors
import com.andreas.xenon.domain.usecase.transaction.MonthFlow

/** Kartu grafik pemasukan dan pengeluaran per bulan, dipakai di Dompet dan Detail dompet. */
@Composable
fun WalletFlowCard(months: List<MonthFlow>, modifier: Modifier = Modifier) {
    val money = LocalMoneyColors.current
    SectionCard(
        title = stringResource(R.string.wallet_chart_title),
        subtitle = stringResource(R.string.wallet_chart_subtitle),
        modifier = modifier,
        content = {
            GroupedBarChart(
                visibleCount = 6,
                focusIndex = months.lastIndex,
                labels = months.map { DateFormat.monthShort(it.month.monthValue - 1) },
                series = listOf(
                    ChartSeries(stringResource(R.string.common_income), money.income, months.map { it.income }),
                    ChartSeries(stringResource(R.string.common_expense), money.expense, months.map { it.expense }),
                ),
            )
        },
    )
}
