package com.andreas.xenon.feature.tools

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.andreas.xenon.R
import com.andreas.xenon.core.ui.components.ActionIcon
import com.andreas.xenon.core.ui.components.CatatButton
import com.andreas.xenon.core.ui.components.ListCard
import com.andreas.xenon.core.ui.components.NavRow
import com.andreas.xenon.core.ui.components.ScreenHeader
import com.andreas.xenon.core.ui.components.SectionLabel
import com.andreas.xenon.core.ui.components.Tone
import com.andreas.xenon.core.ui.theme.Spacing

/**
 * Layar tab Alat (Tools): pusat semua fitur perencanaan, hutang, tagihan, impian, dan analitik Xenon.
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
            item {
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
            item {
                SectionLabel(
                    text = stringResource(R.string.tools_section_planning),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.textGutter),
                )
            }
            item {
                ListCard(Modifier.padding(horizontal = Spacing.gutter)) {
                    NavRow(
                        title = stringResource(R.string.dashboard_future_title),
                        subtitle = stringResource(R.string.dashboard_future_desc),
                        icon = Icons.Rounded.Insights,
                        tone = Tone.Lavender,
                        onClick = onFuture,
                    )
                    NavRow(
                        title = stringResource(R.string.dashboard_debt_title),
                        subtitle = stringResource(R.string.dashboard_debt_desc),
                        icon = Icons.Rounded.Payments,
                        tone = Tone.Rose,
                        onClick = onDebts,
                    )
                    NavRow(
                        title = stringResource(R.string.dashboard_recurring_title),
                        subtitle = stringResource(R.string.dashboard_recurring_desc),
                        icon = Icons.Rounded.Repeat,
                        tone = Tone.Butter,
                        onClick = onRecurring,
                    )
                    NavRow(
                        title = stringResource(R.string.dashboard_goals_title),
                        subtitle = stringResource(R.string.dashboard_goals_desc),
                        icon = Icons.Rounded.Star,
                        tone = Tone.Sky,
                        onClick = onGoals,
                    )
                }
            }
            item {
                SectionLabel(
                    text = stringResource(R.string.tools_section_management),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.textGutter)
                        .padding(top = Spacing.lg),
                )
            }
            item {
                ListCard(Modifier.padding(horizontal = Spacing.gutter)) {
                    NavRow(
                        title = stringResource(R.string.dashboard_limit_title),
                        subtitle = stringResource(R.string.dashboard_limit_desc),
                        icon = Icons.Rounded.Speed,
                        tone = Tone.Mint,
                        onClick = onSpendLimits,
                    )
                    NavRow(
                        title = stringResource(R.string.common_transactions),
                        subtitle = stringResource(R.string.tx_subtitle),
                        icon = Icons.Rounded.Receipt,
                        tone = Tone.Neutral,
                        onClick = onTransactions,
                    )
                }
            }
        }
    }
}
