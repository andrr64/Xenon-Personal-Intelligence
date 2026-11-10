package com.andreas.xenon.feature.dashboard

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.xenon.R
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.money.formatRupiah
import com.andreas.xenon.core.time.DateFormat
import com.andreas.xenon.core.time.Periods
import com.andreas.xenon.core.ui.components.ActionIcon
import com.andreas.xenon.core.ui.components.AppCard
import com.andreas.xenon.core.ui.components.BALANCE_MASK
import com.andreas.xenon.core.ui.components.BalanceHero
import com.andreas.xenon.core.ui.components.BarChart
import com.andreas.xenon.core.ui.components.CatatButton
import com.andreas.xenon.core.ui.components.CategoryAvatar
import com.andreas.xenon.core.ui.components.EmptyAction
import com.andreas.xenon.core.ui.components.EmptyHint
import com.andreas.xenon.core.ui.components.ListCard
import com.andreas.xenon.core.ui.components.LocalBalanceVisibility
import com.andreas.xenon.core.ui.components.MetricTile
import com.andreas.xenon.core.ui.components.NavRow
import com.andreas.xenon.core.ui.components.NavTile
import com.andreas.xenon.core.ui.components.QuarterColumns
import com.andreas.xenon.core.ui.components.ScreenHeader
import com.andreas.xenon.core.ui.components.SectionLabel
import com.andreas.xenon.core.ui.components.SegmentedChoice
import com.andreas.xenon.core.ui.components.StatusPill
import com.andreas.xenon.core.ui.components.Tone
import com.andreas.xenon.core.ui.components.YearPicker
import com.andreas.xenon.core.ui.components.container
import com.andreas.xenon.core.ui.components.groupByDay
import com.andreas.xenon.core.ui.components.onContainer
import com.andreas.xenon.core.ui.components.transactionGroups
import com.andreas.xenon.core.ui.text.UiText
import com.andreas.xenon.core.ui.text.asString
import com.andreas.xenon.core.ui.text.uiText
import com.andreas.xenon.core.ui.theme.BadgeSize
import com.andreas.xenon.core.ui.theme.LocalMoneyColors
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.domain.model.SpendLimitLevel
import com.andreas.xenon.domain.model.SpendLimitStatus
import com.andreas.xenon.domain.model.TransactionItem
import com.andreas.xenon.domain.model.TxType
import com.andreas.xenon.feature.limits.fraction

/** Cara melihat pemasukan dan pengeluaran di beranda: per bulan (12 periode) atau per kuartal (4 periode). */
enum class PeriodMode(@param:StringRes val labelRes: Int) { MONTH(R.string.common_month), QUARTER(R.string.common_quarter) }

data class DashboardUi(
    val netWorth: Money = Money.ZERO,
    val year: Int = Periods.currentYear(),
    val years: List<Int> = emptyList(),
    val mode: PeriodMode = PeriodMode.MONTH,
    /** Total per periode sepanjang tahun terpilih: 12 entri (bulan) atau 4 entri (kuartal). */
    val income: List<Money> = emptyList(),
    val expense: List<Money> = emptyList(),
    /** Indeks periode yang ditampilkan di ubin. */
    val selected: Int = 0,
    val recent: List<TransactionItem> = emptyList(),
    val limits: List<SpendLimitStatus> = emptyList(),
    val loaded: Boolean = false,
) {
    val periodLabel: UiText
        get() = when (mode) {
            PeriodMode.MONTH -> uiText(R.string.period_month_label, DateFormat.monthName(selected), year)
            PeriodMode.QUARTER -> uiText(R.string.period_quarter_label, selected + 1, year)
        }

    /** Keterangan kecil di bawah label, mis. "Okt – Des" untuk kuartal. */
    val periodHint: UiText?
        get() = if (mode == PeriodMode.QUARTER) {
            uiText(R.string.period_quarter_range, DateFormat.monthShort(selected * 3), DateFormat.monthShort(selected * 3 + 2))
        } else {
            null
        }
}

@Composable
fun DashboardScreen(
    vm: DashboardViewModel,
    onAddTransaction: () -> Unit,
    onOpenTransaction: (Long) -> Unit,
    onChat: () -> Unit,
    onFuture: () -> Unit,
    onDebts: () -> Unit,
    onRecurring: () -> Unit,
    onGoals: () -> Unit,
    onSpendLimits: () -> Unit,
    onOpenLimit: (Long) -> Unit = {},
    onOpenDrawer: () -> Unit = {},
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val groups = remember(ui.recent) { groupByDay(ui.recent) }
    val monthLabels = remember { List(12) { DateFormat.monthShort(it) } }
    val sortedLimits = remember(ui.limits) {
        ui.limits.sortedByDescending {
            if (it.limit.amount.minor <= 0L) 0.0 else (it.spent.minor.toDouble() / it.limit.amount.minor.toDouble())
        }
    }
    // Label mode dihitung di sini (konteks Composable), karena SegmentedChoice meminta lambda biasa.
    val monthLabel = stringResource(PeriodMode.MONTH.labelRes)
    val quarterLabel = stringResource(PeriodMode.QUARTER.labelRes)
    val modeLabels = remember(monthLabel, quarterLabel) {
        mapOf(PeriodMode.MONTH to monthLabel, PeriodMode.QUARTER to quarterLabel)
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = { CatatButton(onAddTransaction) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            // Ruang di bawah agar tombol Catat tidak menutupi baris terakhir.
            contentPadding = PaddingValues(bottom = Spacing.fabClearance),
        ) {
            item {
                ScreenHeader(
                    title = stringResource(R.string.app_name),
                    subtitle = stringResource(R.string.dashboard_subtitle),
                    navigationIcon = {
                        ActionIcon(
                            icon = Icons.Rounded.Menu,
                            contentDescription = stringResource(R.string.menu_open_description),
                            onClick = onOpenDrawer,
                            tonal = true,
                        )
                    },
                ) {
                    ActionIcon(
                        icon = Icons.Rounded.Mic,
                        contentDescription = stringResource(R.string.chat_open_description),
                        onClick = onChat,
                        tonal = true,
                    )
                    YearPicker(ui.years, ui.year, vm::selectYear)
                }
            }
            item {
                BalanceHero(
                    stringResource(R.string.dashboard_total_balance),
                    ui.netWorth,
                    Modifier.padding(horizontal = Spacing.gutter).padding(top = Spacing.sm),
                )
            }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.gutter)
                        .padding(top = Spacing.lg),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    if (ui.income.isNotEmpty()) {
                        MetricTile(stringResource(R.string.common_income), ui.income[ui.selected], TxType.INCOME, Modifier.weight(1f))
                        MetricTile(stringResource(R.string.common_expense), ui.expense[ui.selected], TxType.EXPENSE, Modifier.weight(1f))
                    }
                }
            }
            // Bagian Batas Pengeluaran (Limiter) langsung di Beranda
            item {
                SectionLabel(
                    text = stringResource(R.string.dashboard_limit_title),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.textGutter)
                        .padding(top = Spacing.lg),
                )
            }
            if (sortedLimits.isNotEmpty()) {
                val topLimits = sortedLimits.take(3)
                val hasMore = sortedLimits.size > 3
                item {
                    AppCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Spacing.gutter)
                            .padding(top = Spacing.xs),
                    ) {
                        topLimits.forEachIndexed { index, status ->
                            if (index > 0) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = Spacing.xs),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                )
                            }
                            LimiterDashboardRow(
                                status = status,
                                onClick = { onOpenLimit(status.limit.id) },
                            )
                        }
                        if (hasMore) {
                            HorizontalDivider(
                                modifier = Modifier.padding(top = Spacing.xs),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable(onClick = onSpendLimits)
                                    .padding(vertical = Spacing.sm),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.limit_see_more),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.width(Spacing.xs))
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            } else {
                item {
                    AppCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Spacing.gutter)
                            .padding(top = Spacing.xs),
                        onClick = onSpendLimits,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(Spacing.md),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Speed,
                                contentDescription = null,
                                tint = Tone.Mint.onContainer(),
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(Tone.Mint.container(), shape = MaterialTheme.shapes.small)
                                    .padding(Spacing.sm),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.limit_empty_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = stringResource(R.string.limit_add),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.limit_add),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            item {
                AppCard(Modifier.padding(horizontal = Spacing.gutter).padding(top = Spacing.lg)) {
                    SegmentedChoice(PeriodMode.entries, ui.mode, { modeLabels.getValue(it) }, vm::selectMode)
                    PeriodStepper(ui, onPrevious = { vm.step(-1) }, onNext = { vm.step(1) })
                    if (ui.income.isNotEmpty()) {
                        if (ui.mode == PeriodMode.MONTH) {
                            BarChart(
                                labels = monthLabels,
                                first = ui.income,
                                second = ui.expense,
                                firstLabel = stringResource(R.string.common_income),
                                secondLabel = stringResource(R.string.common_expense),
                                height = 150.dp,
                                selected = ui.selected,
                            )
                        } else {
                            QuarterColumns(income = ui.income, expense = ui.expense, selected = ui.selected)
                        }
                    }
                }
            }
            item { SectionLabel(stringResource(R.string.dashboard_recent_title), Modifier.padding(horizontal = Spacing.textGutter)) }
            if (ui.recent.isEmpty() && ui.loaded) {
                item {
                    EmptyHint(
                        title = stringResource(R.string.dashboard_empty_title),
                        message = stringResource(R.string.dashboard_empty_message),
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        tone = Tone.Lavender,
                        action = EmptyAction(stringResource(R.string.dashboard_empty_action), onAddTransaction, Icons.Rounded.Add),
                        modifier = Modifier.padding(horizontal = Spacing.gutter),
                    )
                }
            }
            transactionGroups(groups, onOpen = onOpenTransaction)
        }
    }
}

/**
 * Baris ringkasan batas pengeluaran di beranda:
 * - Baris atas: Icon Kategori di kiri, Nama Kategori & Nominal terpakai / Batas di kanan
 * - Baris bawah: Progres bar di kiri, persentase di kanan
 */
@Composable
private fun LimiterDashboardRow(
    status: SpendLimitStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val limit = status.limit
    val fraction = status.fraction()
    val percent = if (limit.amount.minor <= 0L) 0 else ((status.spent.minor.toFloat() / limit.amount.minor.toFloat()) * 100).toInt()
    val isHidden = LocalBalanceVisibility.current?.hidden == true

    val progressColor = when (status.level) {
        SpendLimitLevel.OK -> LocalMoneyColors.current.income
        SpendLimitLevel.NEAR -> Tone.Peach.onContainer()
        SpendLimitLevel.OVER -> MaterialTheme.colorScheme.error
    }

    val spentText = if (isHidden) "Rp $BALANCE_MASK" else status.spent.formatRupiah()
    val limitText = if (isHidden) "Rp $BALANCE_MASK" else limit.amount.formatRupiah()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(vertical = Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            CategoryAvatar(
                iconKey = limit.categoryIconKey,
                colorHex = limit.categoryColorHex,
                size = BadgeSize.Medium,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
            ) {
                Text(
                    text = limit.categoryName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "$spentText / $limitText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(Spacing.sm)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .clip(MaterialTheme.shapes.extraSmall)
                        .background(progressColor),
                )
            }
            Text(
                text = "$percent%",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = progressColor,
            )
        }
    }
}

/** Panah kiri/kanan dengan nama periode di tengah. Tahun diganti lewat pemilih tahun di header. */
@Composable
private fun PeriodStepper(ui: DashboardUi, onPrevious: () -> Unit, onNext: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        ActionIcon(Icons.Rounded.ChevronLeft, stringResource(R.string.period_previous), onPrevious, enabled = ui.selected > 0, tonal = true)
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(ui.periodLabel.asString(), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            ui.periodHint?.let { StatusPill(it.asString(), Modifier.padding(top = Spacing.xs)) }
        }
        ActionIcon(Icons.Rounded.ChevronRight, stringResource(R.string.period_next), onNext, enabled = ui.selected < ui.income.lastIndex, tonal = true)
    }
}
