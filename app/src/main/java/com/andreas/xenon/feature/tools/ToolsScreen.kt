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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.andreas.xenon.R
import com.andreas.xenon.core.ui.components.feedback.IconBadge
import com.andreas.xenon.core.ui.components.feedback.Tone
import com.andreas.xenon.core.ui.components.input.ActionIcon
import com.andreas.xenon.core.ui.components.input.CatatButton
import com.andreas.xenon.core.ui.components.layout.AppCard
import com.andreas.xenon.core.ui.components.layout.Chevron
import com.andreas.xenon.core.ui.components.layout.ListDivider
import com.andreas.xenon.core.ui.components.layout.NavRow
import com.andreas.xenon.core.ui.components.layout.ScreenHeader
import com.andreas.xenon.core.ui.components.layout.SectionLabel
import com.andreas.xenon.core.ui.preview.XenonScreenPreview
import com.andreas.xenon.core.ui.theme.BadgeSize
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.theme.XenonTheme

/**
 * Layar tab Alat (Tools): pusat semua fitur perencanaan, hutang, tagihan, impian, dan analitik Xenon
 * dengan kisi bento 2×2 untuk perencanaan dan kartu terkelompok untuk manajemen.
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
                    ToolGridCard(
                        title = stringResource(R.string.dashboard_future_title),
                        subtitle = stringResource(R.string.dashboard_future_desc),
                        icon = Icons.Rounded.Insights,
                        tone = Tone.Lavender,
                        onClick = onFuture,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    ToolGridCard(
                        title = stringResource(R.string.dashboard_debt_title),
                        subtitle = stringResource(R.string.dashboard_debt_desc),
                        icon = Icons.Rounded.Payments,
                        tone = Tone.Rose,
                        onClick = onDebts,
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
                    ToolGridCard(
                        title = stringResource(R.string.dashboard_recurring_title),
                        subtitle = stringResource(R.string.dashboard_recurring_desc),
                        icon = Icons.Rounded.Repeat,
                        tone = Tone.Sky,
                        onClick = onRecurring,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    ToolGridCard(
                        title = stringResource(R.string.dashboard_goals_title),
                        subtitle = stringResource(R.string.dashboard_goals_desc),
                        icon = Icons.Rounded.Star,
                        tone = Tone.Mint,
                        onClick = onGoals,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }
            item(key = "management_label") {
                SectionLabel(
                    text = stringResource(R.string.tools_section_management),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.textGutter)
                        .padding(top = Spacing.xl),
                )
            }
            item(key = "management_card") {
                AppCard(
                    modifier = Modifier.padding(horizontal = Spacing.gutter),
                    contentPadding = PaddingValues(horizontal = Spacing.sm, vertical = Spacing.xs),
                    spacing = 0.dp,
                ) {
                    NavRow(
                        title = stringResource(R.string.dashboard_limit_title),
                        subtitle = stringResource(R.string.dashboard_limit_desc),
                        icon = Icons.Rounded.Speed,
                        tone = Tone.Mint,
                        onClick = onSpendLimits,
                    )
                    ListDivider(inset = true)
                    NavRow(
                        title = stringResource(R.string.common_transactions),
                        subtitle = stringResource(R.string.tx_subtitle),
                        icon = Icons.Rounded.Receipt,
                        tone = Tone.Sky,
                        onClick = onTransactions,
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolGridCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tone: Tone,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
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
            IconBadge(icon = icon, tone = tone, size = BadgeSize.Medium)
            Chevron()
        }
        Column(
            modifier = Modifier.weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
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
