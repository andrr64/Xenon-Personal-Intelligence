package com.andreas.xenon.feature.hutang

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.andreas.xenon.R
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.money.formatRupiah
import com.andreas.xenon.core.time.DateFormat
import com.andreas.xenon.core.ui.components.ActionIcon
import com.andreas.xenon.core.ui.components.AmountText
import com.andreas.xenon.core.ui.components.AppBottomSheet
import com.andreas.xenon.core.ui.components.AppCard
import com.andreas.xenon.core.ui.components.BadgeRow
import com.andreas.xenon.core.ui.components.Chevron
import com.andreas.xenon.core.ui.components.IconBadge
import com.andreas.xenon.core.ui.components.KeyValueRow
import com.andreas.xenon.core.ui.components.ListCard
import com.andreas.xenon.core.ui.components.ListDivider
import com.andreas.xenon.core.ui.components.ListRow
import com.andreas.xenon.core.ui.components.StatusPill
import com.andreas.xenon.core.ui.components.Tone
import com.andreas.xenon.core.ui.theme.ControlShape
import com.andreas.xenon.core.ui.theme.LocalMoneyColors
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.domain.usecase.DebtRules
import java.time.LocalDate
import java.time.YearMonth

/** Pemilih bulan plus ringkasan sisa & pembayaran bulan terpilih pada mode Bulanan. */
@Composable
internal fun MonthSummaryBar(
    selectedMonth: YearMonth,
    total: Money,
    paid: Money,
    remaining: Money,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onPickMonth: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val money = LocalMoneyColors.current
    AppCard(spacing = Spacing.sm) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ActionIcon(
                icon = Icons.Rounded.ChevronLeft,
                contentDescription = stringResource(R.string.hutang_monthly_prev),
                onClick = onPrev,
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(ControlShape)
                    .clickable(onClick = onPickMonth)
                    .padding(vertical = Spacing.xs),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = selectedMonth.monthYearLabel(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Icon(
                    imageVector = Icons.Rounded.ArrowDropDown,
                    contentDescription = stringResource(R.string.hutang_monthly_pick),
                    tint = scheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
            ActionIcon(
                icon = Icons.Rounded.ChevronRight,
                contentDescription = stringResource(R.string.hutang_monthly_next),
                onClick = onNext,
            )
        }
        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                Text(
                    text = stringResource(R.string.hutang_monthly_total_due),
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurfaceVariant,
                )
                if (paid.minor > 0L) {
                    Text(
                        text = stringResource(R.string.hutang_monthly_paid_summary, paid.formatRupiah()),
                        style = MaterialTheme.typography.bodySmall,
                        color = money.income,
                    )
                }
            }
            Text(
                text = remaining.formatRupiah(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = if (remaining.minor == 0L && total.minor > 0L) money.income else scheme.onSurface,
            )
        }
    }
}

/** Satu baris agregat tagihan kreditur pada bulan terpilih. */
@Composable
internal fun CreditorMonthRow(summary: CreditorMonthSummary, onClick: () -> Unit) {
    val isAllPaid = summary.remaining.minor == 0L
    val hasOverdue = summary.overdueCount > 0
    val status = debtStatus(isAllPaid, hasOverdue)
    val badgeTone = when {
        isAllPaid -> Tone.Mint
        hasOverdue -> Tone.Rose
        else -> Tone.Sky
    }
    ListRow(
        title = summary.creditor,
        subtitleContent = {
            BadgeRow {
                StatusPill(stringResource(R.string.hutang_monthly_creditor_items, summary.debtCount), tone = Tone.Neutral)
                if (hasOverdue) {
                    StatusPill(stringResource(R.string.hutang_monthly_creditor_overdue, summary.overdueCount), tone = Tone.Rose)
                } else if (summary.paid.minor > 0L && !isAllPaid) {
                    StatusPill(
                        stringResource(
                            R.string.hutang_monthly_detail_remaining,
                            summary.remaining.formatRupiah(),
                            summary.total.formatRupiah(),
                        ),
                        tone = Tone.Sky,
                    )
                }
            }
        },
        leading = { IconBadge(Icons.Rounded.AccountBalanceWallet, badgeTone) },
        trailing = {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                AmountText(if (isAllPaid) summary.total else summary.remaining)
                StatusPill(status.first, tone = status.second)
            }
            Chevron()
        },
        onClick = onClick,
    )
}

/** Sheet rincian tagihan satu kreditur di bulan terpilih supaya tiap item tetap mudah dibuka. */
@Composable
internal fun CreditorMonthDetailSheet(
    summary: CreditorMonthSummary,
    selectedMonth: YearMonth,
    today: LocalDate,
    onDismiss: () -> Unit,
    onOpenDebt: (Long) -> Unit,
) {
    val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    AppBottomSheet(
        title = stringResource(R.string.hutang_monthly_detail_title, summary.creditor, selectedMonth.monthYearLabel()),
        onDismissRequest = onDismiss,
        confirmLabel = stringResource(R.string.hutang_close),
        onConfirm = onDismiss,
    ) {
        AppCard(spacing = Spacing.xs) {
            KeyValueRow(stringResource(R.string.common_total), summary.total.formatRupiah())
            HorizontalDivider(color = dividerColor)
            KeyValueRow(stringResource(R.string.hutang_stats_paid), summary.paid.formatRupiah())
            HorizontalDivider(color = dividerColor)
            KeyValueRow(stringResource(R.string.hutang_monthly_total_due), summary.remaining.formatRupiah())
        }
        ListCard {
            summary.items.forEachIndexed { index, debt ->
                if (index > 0) ListDivider()
                val status = debtStatus(debt.isPaid, DebtRules.isOverdue(debt, today))
                ListRow(
                    title = debt.title,
                    subtitleContent = {
                        BadgeRow {
                            debt.installmentNo?.let { no ->
                                StatusPill(stringResource(R.string.hutang_pay_month_installment, no), tone = Tone.Sky)
                            }
                            StatusPill(stringResource(R.string.hutang_badge_due, debt.dueDate.shortLabel()), tone = Tone.Neutral)
                        }
                    },
                    leading = { IconBadge(Icons.Rounded.Receipt, if (debt.isPaid) Tone.Mint else debt.urgency.tone()) },
                    trailing = {
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                            AmountText(if (debt.isPaid) debt.amount else debt.remaining)
                            StatusPill(status.first, tone = status.second)
                        }
                        Chevron()
                    },
                    onClick = { onOpenDebt(debt.id) },
                )
            }
        }
    }
}

private fun YearMonth.monthYearLabel(): String = "${DateFormat.monthName(monthValue - 1)} $year"
