@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.xenon.feature.wallets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.xenon.R
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.ui.components.ActionIcon
import com.andreas.xenon.core.ui.components.AmountText
import com.andreas.xenon.core.ui.components.AppButton
import com.andreas.xenon.core.ui.components.BadgeRow
import com.andreas.xenon.core.ui.components.BalanceSummary
import com.andreas.xenon.core.ui.components.ButtonSize
import com.andreas.xenon.core.ui.components.ButtonVariant
import com.andreas.xenon.core.ui.components.CatatButton
import com.andreas.xenon.core.ui.components.Chevron
import com.andreas.xenon.core.ui.components.ConfirmDialog
import com.andreas.xenon.core.ui.components.DetailScaffold
import com.andreas.xenon.core.ui.components.EmptyAction
import com.andreas.xenon.core.ui.components.EmptyHint
import com.andreas.xenon.core.ui.components.EmptyState
import com.andreas.xenon.core.ui.components.InfoNote
import com.andreas.xenon.core.ui.components.ListRow
import com.andreas.xenon.core.ui.components.ScreenHeader
import com.andreas.xenon.core.ui.components.SectionLabel
import com.andreas.xenon.core.ui.components.StatusPill
import com.andreas.xenon.core.ui.components.Tone
import com.andreas.xenon.core.ui.components.WalletAvatar
import com.andreas.xenon.core.ui.components.groupByDay
import com.andreas.xenon.core.ui.components.icon
import com.andreas.xenon.core.ui.components.transactionGroups
import com.andreas.xenon.core.ui.labels.labelRes
import com.andreas.xenon.core.ui.text.resolve
import com.andreas.xenon.core.ui.theme.LocalMoneyColors
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.theme.XenonTheme
import com.andreas.xenon.domain.model.Wallet
import com.andreas.xenon.domain.model.WalletType
import com.andreas.xenon.domain.model.WalletWithBalance

@Composable
fun WalletsScreen(
    vm: WalletsViewModel,
    onOpenWallet: (Long) -> Unit,
    onAddWallet: () -> Unit,
    onAddTransaction: () -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    WalletsContent(
        ui = ui,
        onOpenWallet = onOpenWallet,
        onAddWallet = onAddWallet,
        onAddTransaction = onAddTransaction,
    )
}

@Composable
internal fun WalletsContent(
    ui: WalletsViewModel.Ui,
    onOpenWallet: (Long) -> Unit,
    onAddWallet: () -> Unit,
    onAddTransaction: () -> Unit,
) {
    val active = remember(ui.wallets) { ui.wallets.filter { !it.wallet.isArchived } }
    val archived = remember(ui.wallets) { ui.wallets.filter { it.wallet.isArchived } }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = { CatatButton(onAddTransaction) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = Spacing.fabClearance),
        ) {
            item(key = "header") {
                ScreenHeader(stringResource(R.string.common_wallet), subtitle = stringResource(R.string.wallet_list_subtitle, active.size)) {
                    ActionIcon(
                        icon = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.wallet_new),
                        onClick = onAddWallet,
                        tonal = true,
                    )
                }
            }
            item(key = "summary") {
                BalanceSummary(
                    title = stringResource(R.string.wallet_summary_balance),
                    amount = ui.netWorth,
                    incomeLabel = stringResource(R.string.wallet_summary_income),
                    income = ui.totalIncome,
                    expenseLabel = stringResource(R.string.wallet_summary_expense),
                    expense = ui.totalExpense,
                    modifier = Modifier.padding(horizontal = Spacing.gutter),
                )
            }
            if (ui.monthly.isNotEmpty()) {
                item(key = "monthlyFlow") {
                    WalletFlowCard(ui.monthly, Modifier.padding(horizontal = Spacing.gutter).padding(top = Spacing.lg))
                }
            }
            item(key = "activeHeader") {
                SectionLabel(stringResource(R.string.wallet_section_active), Modifier.padding(horizontal = Spacing.textGutter))
            }
            if (ui.loaded && active.isEmpty()) {
                item(key = "activeEmpty") {
                    EmptyHint(
                        title = stringResource(R.string.wallet_empty_active_title),
                        message = stringResource(R.string.wallet_empty_active_message),
                        icon = WalletType.OTHER.icon(),
                        tone = Tone.Lavender,
                        action = EmptyAction(stringResource(R.string.wallet_empty_add), onAddWallet, Icons.Rounded.Add),
                        modifier = Modifier.padding(horizontal = Spacing.gutter),
                    )
                }
            }
            if (active.isNotEmpty()) {
                items(active, key = { "active-${it.wallet.id}" }) { item ->
                    WalletRow(
                        item = item,
                        onClick = { onOpenWallet(item.wallet.id) },
                        modifier = Modifier.padding(horizontal = Spacing.gutter),
                    )
                }
            }
            if (archived.isNotEmpty()) {
                item(key = "archivedHeader") {
                    SectionLabel(stringResource(R.string.wallet_archived), Modifier.padding(horizontal = Spacing.textGutter))
                }
                items(archived, key = { "archived-${it.wallet.id}" }) { item ->
                    WalletRow(
                        item = item,
                        onClick = { onOpenWallet(item.wallet.id) },
                        modifier = Modifier.padding(horizontal = Spacing.gutter),
                    )
                }
            }
        }
    }
}

@Composable
private fun WalletRow(item: WalletWithBalance, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val expense = LocalMoneyColors.current.expense
    ListRow(
        title = item.wallet.name,
        modifier = modifier,
        subtitleContent = {
            BadgeRow {
                StatusPill(stringResource(item.wallet.type.labelRes()), tone = Tone.Neutral)
                if (item.wallet.isArchived) StatusPill(stringResource(R.string.wallet_archived), tone = Tone.Peach)
            }
        },
        onClick = onClick,
        leading = { WalletAvatar(item.wallet.type, item.wallet.colorHex) },
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                AmountText(item.balance, color = if (item.balance.minor < 0) expense else Color.Unspecified)
                Chevron()
            }
        },
    )
}

@Composable
fun WalletDetailScreen(
    vm: WalletDetailViewModel,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onAddTransaction: () -> Unit,
    onOpenTransaction: (Long) -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val undoLabel = stringResource(R.string.common_undo)
    var confirmArchive by remember { mutableStateOf(false) }
    val groups = remember(ui.transactions) { groupByDay(ui.transactions) }

    LaunchedEffect(ui.archived) {
        if (ui.archived) onBack()
    }

    LaunchedEffect(Unit) {
        vm.events.collect { event ->
            val result = snackbar.showSnackbar(
                message = event.message.resolve(context),
                actionLabel = if (event.undo != null) undoLabel else null,
            )
            if (result == SnackbarResult.ActionPerformed) event.undo?.let { vm.undo(it) }
        }
    }

    DetailScaffold(
        title = ui.wallet?.wallet?.name ?: stringResource(R.string.common_wallet),
        onBack = onBack,
        actions = { ActionIcon(Icons.Rounded.Edit, stringResource(R.string.wallet_edit_desc), onEdit) },
        snackbar = snackbar,
        floatingActionButton = { CatatButton(onAddTransaction) },
    ) { padding ->
        val wallet = ui.wallet
        if (wallet == null) {
            if (ui.loaded) {
                EmptyState(
                    title = stringResource(R.string.wallet_not_found_title),
                    message = stringResource(R.string.wallet_not_found_message),
                    icon = Icons.Rounded.SearchOff,
                    modifier = Modifier.padding(padding),
                )
            }
            return@DetailScaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(top = Spacing.sm, bottom = Spacing.fabClearance),
        ) {
            item(key = "balanceSummary") {
                BalanceSummary(
                    title = stringResource(wallet.wallet.type.labelRes()),
                    amount = wallet.balance,
                    incomeLabel = stringResource(R.string.wallet_summary_income),
                    income = ui.income,
                    expenseLabel = stringResource(R.string.wallet_summary_expense),
                    expense = ui.expense,
                    icon = wallet.wallet.type.icon(),
                    modifier = Modifier.padding(horizontal = Spacing.gutter),
                )
            }
            if (ui.monthly.isNotEmpty()) {
                item(key = "monthlyFlow") {
                    WalletFlowCard(ui.monthly, Modifier.padding(horizontal = Spacing.gutter).padding(top = Spacing.lg))
                }
            }
            if (!wallet.wallet.isArchived) {
                item(key = "archiveAction") {
                    Column(
                        Modifier.padding(horizontal = Spacing.gutter).padding(top = Spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                    ) {
                        AppButton(
                            text = stringResource(R.string.wallet_archive_action),
                            onClick = { confirmArchive = true },
                            enabled = wallet.balance.minor == 0L,
                            variant = ButtonVariant.Outline,
                            size = ButtonSize.Medium,
                            icon = Icons.Rounded.Archive,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (wallet.balance.minor != 0L) {
                            InfoNote(stringResource(R.string.wallet_archive_note))
                        }
                    }
                }
            }
            item(key = "txHeader") {
                SectionLabel(stringResource(R.string.common_transactions), Modifier.padding(horizontal = Spacing.textGutter))
            }
            if (ui.loaded && ui.transactions.isEmpty()) {
                item(key = "txEmpty") {
                    EmptyHint(
                        title = stringResource(R.string.wallet_detail_empty_title),
                        message = stringResource(R.string.wallet_detail_empty_message),
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        tone = Tone.Lavender,
                        action = EmptyAction(stringResource(R.string.wallet_detail_add_transaction), onAddTransaction, Icons.Rounded.Add),
                        modifier = Modifier.padding(horizontal = Spacing.gutter),
                    )
                }
            }
            transactionGroups(groups, onOpen = onOpenTransaction, onDelete = vm::delete)
        }
    }

    if (confirmArchive) {
        ConfirmDialog(
            title = stringResource(R.string.wallet_archive_confirm_title),
            text = stringResource(R.string.wallet_archive_confirm_text),
            confirmLabel = stringResource(R.string.common_archive),
            icon = Icons.Rounded.Archive,
            onConfirm = {
                confirmArchive = false
                vm.archive()
            },
            onDismiss = { confirmArchive = false },
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun WalletsContentPreview() {
    XenonTheme {
        WalletsContent(
            ui = WalletsViewModel.Ui(
                wallets = listOf(
                    WalletWithBalance(
                        wallet = Wallet(1L, "Dompet Utama", WalletType.CASH, colorHex = null, isArchived = false),
                        balance = Money(1_250_000L),
                    ),
                ),
                netWorth = Money(1_250_000L),
                totalIncome = Money(2_000_000L),
                totalExpense = Money(750_000L),
                loaded = true,
            ),
            onOpenWallet = {},
            onAddWallet = {},
            onAddTransaction = {},
        )
    }
}
