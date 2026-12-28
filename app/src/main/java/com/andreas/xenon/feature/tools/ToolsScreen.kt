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
import androidx.compose.material3.Surface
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
import com.andreas.xenon.core.ui.theme.ledgerHead

/**
 * Layar tab Alat (Tools): bento editorial bersih bernuansa Soft Lavender-Stone dan netral minim outline
 * dengan seluruh ikon pure flat 2D monokrom ([XenonIcons]).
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
                        onClick = onDebts,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    ToolBentoCard(
                        title = stringResource(R.string.dashboard_recurring_title),
                        subtitle = stringResource(R.string.dashboard_recurring_desc),
                        icon = XenonIcons.Recurring,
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
                        onClick = onGoals,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    ToolBentoCard(
                        title = stringResource(R.string.dashboard_limit_title),
                        subtitle = stringResource(R.string.dashboard_limit_desc),
                        icon = XenonIcons.SpendLimit,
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val iconBg = if (scheme.isLight) scheme.cardSurface else scheme.surfaceContainerHigh
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = scheme.ledgerHead,
    ) {
        Column(
            modifier = Modifier.padding(Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconBadge(icon = icon, container = iconBg, content = scheme.onSurface, size = BadgeSize.Large)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    StatusPill(badge, tone = Tone.Neutral)
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(Sizes.iconSmall),
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = scheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ToolBentoCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val iconBg = if (scheme.isLight) scheme.surfaceContainerLow else scheme.surfaceContainerHigh
    AppCard(
        modifier = modifier,
        contentPadding = PaddingValues(Spacing.lg),
        spacing = Spacing.lg,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconBadge(icon = icon, container = iconBg, content = scheme.onSurface, size = BadgeSize.Medium)
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = scheme.onSurfaceVariant.copy(alpha = 0.7f),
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
                color = scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val iconBg = if (scheme.isLight) scheme.surfaceContainerLow else scheme.surfaceContainerHigh
    AppCard(
        modifier = modifier,
        contentPadding = PaddingValues(Spacing.lg),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            IconBadge(icon = icon, container = iconBg, content = scheme.onSurface, size = BadgeSize.Large)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = scheme.onSurfaceVariant.copy(alpha = 0.7f),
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
