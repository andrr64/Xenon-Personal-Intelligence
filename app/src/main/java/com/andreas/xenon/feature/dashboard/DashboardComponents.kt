package com.andreas.xenon.feature.dashboard

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import com.andreas.xenon.core.ui.icons.XenonIcons
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.andreas.xenon.R
import com.andreas.xenon.core.money.formatRupiah
import com.andreas.xenon.core.money.percentOf
import com.andreas.xenon.core.time.DateFormat
import com.andreas.xenon.core.ui.components.input.ActionIcon
import com.andreas.xenon.core.ui.components.input.AppButton
import com.andreas.xenon.core.ui.components.layout.AppCard
import com.andreas.xenon.core.ui.components.finance.BALANCE_MASK
import com.andreas.xenon.core.ui.components.input.ButtonSize
import com.andreas.xenon.core.ui.components.input.ButtonVariant
import com.andreas.xenon.core.ui.components.feedback.CategoryAvatar
import com.andreas.xenon.core.ui.components.feedback.IconBadge
import com.andreas.xenon.core.ui.components.finance.LocalBalanceVisibility
import com.andreas.xenon.core.ui.components.feedback.QuickShortcutPill
import com.andreas.xenon.core.ui.components.layout.StatusPill
import com.andreas.xenon.core.ui.components.feedback.Tone
import com.andreas.xenon.core.ui.components.feedback.UsageProgressBar
import com.andreas.xenon.core.ui.components.feedback.onContainer
import com.andreas.xenon.core.ui.text.asString
import com.andreas.xenon.core.ui.theme.BadgeSize
import com.andreas.xenon.core.ui.theme.LocalMoneyColors
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.domain.model.SpendLimitLevel
import com.andreas.xenon.domain.model.SpendLimitStatus


@Composable
internal fun DashboardShortcutsRow(
    onChat: () -> Unit,
    onDebts: () -> Unit,
    onFuture: () -> Unit,
    onTransactions: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.gutter)
            .padding(top = Spacing.md),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        QuickShortcutPill(stringResource(R.string.common_chat), R.drawable.ic_dashboard_chat, onChat, Modifier.weight(1f), Tone.Lavender)
        QuickShortcutPill(stringResource(R.string.dashboard_debt_title), R.drawable.ic_dashboard_debt, onDebts, Modifier.weight(1f), Tone.Rose)
        QuickShortcutPill(stringResource(R.string.dashboard_future_title), R.drawable.ic_dashboard_future, onFuture, Modifier.weight(1f), Tone.Mint)
        QuickShortcutPill(stringResource(R.string.common_transactions), R.drawable.ic_dashboard_transactions, onTransactions, Modifier.weight(1f), Tone.Sky)
    }
}

@Composable
internal fun DashboardLimitsCard(
    limits: List<SpendLimitStatus>,
    onOpenLimit: (Long) -> Unit,
    onSpendLimits: () -> Unit,
) {
    if (limits.isNotEmpty()) {
        val topLimits = limits.take(3)
        AppCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.gutter),
            spacing = Spacing.md,
        ) {
            topLimits.forEach { status ->
                LimiterDashboardRow(status = status, onClick = { onOpenLimit(status.limit.id) })
            }
            if (limits.size > 3) {
                AppButton(
                    text = stringResource(R.string.limit_see_more),
                    onClick = onSpendLimits,
                    variant = ButtonVariant.Tonal,
                    size = ButtonSize.Medium,
                    icon = Icons.Rounded.ChevronRight,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    } else {
        AppCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.gutter),
            contentPadding = PaddingValues(horizontal = Spacing.xl, vertical = Spacing.xxl),
            onClick = onSpendLimits,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                IconBadge(XenonIcons.SpendLimit, Tone.Mint, size = BadgeSize.XLarge)
                Text(
                    text = stringResource(R.string.limit_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * Baris ringkasan batas pengeluaran di beranda: ikon kategori + nominal terpakai vs batas + progress bar persentase.
 */
@Composable
internal fun LimiterDashboardRow(
    status: SpendLimitStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val limit = status.limit
    val fraction = status.usageFraction()
    val percent = status.spent.percentOf(limit.amount)
    val isHidden = LocalBalanceVisibility.current?.hidden == true
    val progressColor = when {
        status.isUpcoming -> MaterialTheme.colorScheme.onSurfaceVariant
        status.level == SpendLimitLevel.OK -> LocalMoneyColors.current.income
        status.level == SpendLimitLevel.NEAR -> Tone.Peach.onContainer()
        else -> MaterialTheme.colorScheme.error
    }
    val spentText = if (isHidden) "Rp $BALANCE_MASK" else status.spent.formatRupiah()
    val limitText = if (isHidden) "Rp $BALANCE_MASK" else limit.amount.formatRupiah()
    val subtitleText = if (status.isUpcoming) {
        stringResource(R.string.limit_upcoming_message, DateFormat.day(status.window.start))
    } else {
        "$spentText / $limitText"
    }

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
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitleText,
                    style = if (status.isUpcoming) {
                        MaterialTheme.typography.bodySmall
                    } else {
                        MaterialTheme.typography.labelMedium
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            UsageProgressBar(
                fraction = fraction,
                color = progressColor,
                height = Spacing.sm,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "$percent%",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = progressColor,
                softWrap = false,
            )
        }
    }
}

/** Panah kiri/kanan dengan nama periode di tengah. Tahun diganti lewat pemilih tahun di header. */
@Composable
internal fun PeriodStepper(ui: DashboardUi, onPrevious: () -> Unit, onNext: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        ActionIcon(Icons.Rounded.ChevronLeft, stringResource(R.string.period_previous), onPrevious, enabled = ui.selected > 0, tonal = true)
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(ui.periodLabel.asString(), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            ui.periodHint?.let { StatusPill(it.asString(), Modifier.padding(top = Spacing.xs)) }
        }
        ActionIcon(Icons.Rounded.ChevronRight, stringResource(R.string.period_next), onNext, enabled = ui.selected < ui.income.lastIndex, tonal = true)
    }
}
