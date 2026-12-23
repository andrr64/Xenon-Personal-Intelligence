package com.andreas.xenon.feature.dashboard

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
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
        QuickShortcutPill(stringResource(R.string.common_chat), Icons.Outlined.ChatBubbleOutline, onChat, Modifier.weight(1f), Tone.Butter)
        QuickShortcutPill(stringResource(R.string.dashboard_debt_title), Icons.Rounded.AccountBalanceWallet, onDebts, Modifier.weight(1f), Tone.Rose)
        QuickShortcutPill(stringResource(R.string.dashboard_future_title), Icons.AutoMirrored.Rounded.TrendingUp, onFuture, Modifier.weight(1f), Tone.Butter)
        QuickShortcutPill(stringResource(R.string.common_transactions), Icons.Rounded.SwapHoriz, onTransactions, Modifier.weight(1f), Tone.Butter)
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
                .padding(horizontal = Spacing.gutter)
                .padding(top = Spacing.xs),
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
                .padding(horizontal = Spacing.gutter)
                .padding(top = Spacing.xs),
            onClick = onSpendLimits,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                IconBadge(Icons.Rounded.AccountBalanceWallet, Tone.Mint)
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
                fontWeight = FontWeight.Bold,
                color = progressColor,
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
