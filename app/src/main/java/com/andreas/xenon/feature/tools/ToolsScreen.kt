package com.andreas.xenon.feature.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.andreas.xenon.R
import com.andreas.xenon.core.ui.components.feedback.IconBadge
import com.andreas.xenon.core.ui.components.feedback.Tone
import com.andreas.xenon.core.ui.components.feedback.container
import com.andreas.xenon.core.ui.components.feedback.onContainer
import com.andreas.xenon.core.ui.components.input.ActionIcon
import com.andreas.xenon.core.ui.components.input.CatatButton
import com.andreas.xenon.core.ui.components.layout.AppCard
import com.andreas.xenon.core.ui.components.layout.ScreenHeader
import com.andreas.xenon.core.ui.components.layout.SectionLabel
import com.andreas.xenon.core.ui.components.layout.StatusPill
import com.andreas.xenon.core.ui.icons.XenonIcons
import com.andreas.xenon.core.ui.preview.XenonScreenPreview
import com.andreas.xenon.core.ui.theme.BadgeSize
import com.andreas.xenon.core.ui.theme.Sizes
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.theme.XenonTheme
import com.andreas.xenon.core.ui.theme.cardSurface
import com.andreas.xenon.core.ui.theme.isLight

/**
 * Layar tab Alat (Tools): Flat Editorial Pastel Bento yang menampilkan 6 alat Xenon
 * dengan seluruh ikon flat-design kustom ([XenonIcons]) dan 6 rona pastel Mode Terang yang kontras.
 */
@Composable
fun ToolsScreen(
    onFuture: () -> Unit,
    onDebts: () -> Unit,
    onRecurring: () -> Unit,
    onGoals: () -> Unit,
    onSpendLimits: () -> Unit,
    onTransactions: () -> Unit,
    onOpenDrawer: () -> Unit,
    onAddTransaction: () -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = { CatatButton(onAddTransaction) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = Spacing.fabClearance),
        ) {
            item(key = "header") {
                ScreenHeader(
                    title = stringResource(R.string.common_tools),
                    subtitle = stringResource(R.string.tools_subtitle),
                    navigationIcon = {
                        ActionIcon(
                            icon = Icons.Rounded.Menu,
                            contentDescription = stringResource(R.string.menu_open_description),
                            onClick = onOpenDrawer,
                            tonal = true,
                        )
                    },
                )
            }
            item(key = "featured") {
                ToolFeaturedCard(
                    title = stringResource(R.string.dashboard_future_title),
                    subtitle = stringResource(R.string.dashboard_future_desc),
                    badge = stringResource(R.string.tools_badge_forecast),
                    icon = XenonIcons.Future,
                    tone = Tone.Lavender,
                    onClick = onFuture,
                    modifier = Modifier
                        .padding(horizontal = Spacing.gutter)
                        .padding(top = Spacing.sm),
                )
            }
            item(key = "planning_label") {
                SectionLabel(
                    text = stringResource(R.string.tools_section_planning),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.textGutter),
                )
            }
            item(key = "planning_row_1") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max)
                        .padding(horizontal = Spacing.gutter),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    ToolBentoCard(
                        title = stringResource(R.string.dashboard_debt_title),
                        subtitle = stringResource(R.string.dashboard_debt_desc),
                        icon = XenonIcons.Debt,
                        tone = Tone.Rose,
                        onClick = onDebts,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    ToolBentoCard(
                        title = stringResource(R.string.dashboard_recurring_title),
                        subtitle = stringResource(R.string.dashboard_recurring_desc),
                        icon = XenonIcons.Recurring,
                        tone = Tone.Peach,
                        onClick = onRecurring,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }
            item(key = "planning_row_2") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max)
                        .padding(horizontal = Spacing.gutter)
                        .padding(top = Spacing.md),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    ToolBentoCard(
                        title = stringResource(R.string.dashboard_goals_title),
                        subtitle = stringResource(R.string.dashboard_goals_desc),
                        icon = XenonIcons.Goal,
                        tone = Tone.Butter,
                        onClick = onGoals,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    ToolBentoCard(
                        title = stringResource(R.string.dashboard_limit_title),
                        subtitle = stringResource(R.string.dashboard_limit_desc),
                        icon = XenonIcons.SpendLimit,
                        tone = Tone.Mint,
                        onClick = onSpendLimits,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }
            item(key = "management_label") {
                SectionLabel(
                    text = stringResource(R.string.tools_section_management),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.textGutter),
                )
            }
            item(key = "management_card") {
                ToolWideCard(
                    title = stringResource(R.string.common_transactions),
                    subtitle = stringResource(R.string.tx_subtitle),
                    icon = XenonIcons.Transactions,
                    tone = Tone.Sky,
                    onClick = onTransactions,
                    modifier = Modifier.padding(horizontal = Spacing.gutter),
                )
            }
        }
    }
}

@Composable
private fun ToolFeaturedCard(
    title: String,
    subtitle: String,
    badge: String,
    icon: ImageVector,
    tone: Tone,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val iconBg = if (scheme.isLight) scheme.cardSurface else scheme.surfaceContainerHigh
    val iconFg = scheme.onSurface
    val fg = tone.onContainer()
    AppCard(
        modifier = modifier,
        contentPadding = PaddingValues(Spacing.xl),
        spacing = Spacing.md,
        tone = tone,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconBadge(icon = icon, container = iconBg, content = iconFg, size = BadgeSize.Large)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                StatusPill(badge, tone = tone)
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = fg.copy(alpha = 0.7f),
                    modifier = Modifier.size(Sizes.iconSmall),
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = fg,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = fg.copy(alpha = 0.78f),
            )
        }
    }
}

@Composable
private fun ToolBentoCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tone: Tone,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val iconBg = if (scheme.isLight) scheme.cardSurface else scheme.surfaceContainerHigh
    val iconFg = scheme.onSurface
    val fg = tone.onContainer()
    AppCard(
        modifier = modifier,
        contentPadding = PaddingValues(Spacing.lg),
        spacing = Spacing.lg,
        tone = tone,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconBadge(icon = icon, container = iconBg, content = iconFg, size = BadgeSize.Medium)
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = fg.copy(alpha = 0.65f),
                modifier = Modifier.size(Sizes.iconSmall),
            )
        }
        Column(
            modifier = Modifier.weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = fg,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = fg.copy(alpha = 0.78f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ToolWideCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tone: Tone,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val iconBg = if (scheme.isLight) scheme.cardSurface else scheme.surfaceContainerHigh
    val iconFg = scheme.onSurface
    val fg = tone.onContainer()
    AppCard(
        modifier = modifier,
        contentPadding = PaddingValues(Spacing.lg),
        tone = tone,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            IconBadge(icon = icon, container = iconBg, content = iconFg, size = BadgeSize.Large)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = fg,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = fg.copy(alpha = 0.78f),
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = fg.copy(alpha = 0.7f),
                modifier = Modifier.size(Sizes.iconSmall),
            )
        }
    }
}

@XenonScreenPreview
@Composable
private fun ToolsScreenPreview() {
    XenonTheme {
        ToolsScreen(
            onFuture = {},
            onDebts = {},
            onRecurring = {},
            onGoals = {},
            onSpendLimits = {},
            onTransactions = {},
            onOpenDrawer = {},
            onAddTransaction = {},
        )
    }
}
