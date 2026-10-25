package com.andreas.smartmoney.feature.wallets

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.andreas.smartmoney.core.ui.text.resolve
import com.andreas.smartmoney.core.ui.labels.labelRes
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.ui.components.ActionIcon
import com.andreas.smartmoney.core.ui.components.AppButton
import com.andreas.smartmoney.core.ui.components.BalanceSummary
import com.andreas.smartmoney.core.ui.components.ButtonSize
import com.andreas.smartmoney.core.ui.components.ButtonVariant
import com.andreas.smartmoney.core.ui.components.CatatButton
import com.andreas.smartmoney.core.ui.components.ConfirmDialog
import com.andreas.smartmoney.core.ui.components.DetailScaffold
import com.andreas.smartmoney.core.ui.components.EmptyAction
import com.andreas.smartmoney.core.ui.components.EmptyHint
import com.andreas.smartmoney.core.ui.components.EmptyState
import com.andreas.smartmoney.core.ui.components.InfoNote
import com.andreas.smartmoney.core.ui.components.SectionLabel
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.components.groupByDay
import com.andreas.smartmoney.core.ui.components.icon
import com.andreas.smartmoney.core.ui.components.transactionGroups
import com.andreas.smartmoney.core.ui.theme.Spacing
import kotlinx.coroutines.launch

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
    val uiScope = rememberCoroutineScope()
    val context = LocalContext.current
    val undoLabel = stringResource(R.string.common_undo)
    var confirmArchive by remember { mutableStateOf(false) }
    val groups = remember(ui.transactions) { groupByDay(ui.transactions) }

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
            item {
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
            if (!wallet.wallet.isArchived) {
                item {
                    Column(
                        Modifier.padding(horizontal = Spacing.gutter).padding(top = Spacing.md),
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
            item { SectionLabel(stringResource(R.string.common_transactions), Modifier.padding(horizontal = Spacing.textGutter)) }
            if (ui.loaded && ui.transactions.isEmpty()) {
                item {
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
                uiScope.launch { onBack() }
            },
            onDismiss = { confirmArchive = false },
        )
    }
}
