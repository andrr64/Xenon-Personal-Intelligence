@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.smartmoney.feature.wallets

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.smartmoney.core.ui.components.BadgeRow
import com.andreas.smartmoney.core.ui.components.Chevron
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.andreas.smartmoney.core.ui.text.resolve
import com.andreas.smartmoney.core.ui.labels.labelRes
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.ui.text.UiText
import com.andreas.smartmoney.core.ui.text.asString
import com.andreas.smartmoney.core.ui.components.ActionIcon
import com.andreas.smartmoney.core.ui.components.AmountText
import com.andreas.smartmoney.core.ui.components.AppButton
import com.andreas.smartmoney.core.ui.components.AppCard
import com.andreas.smartmoney.core.ui.components.AppTextField
import com.andreas.smartmoney.core.ui.components.BalanceSummary
import com.andreas.smartmoney.core.ui.components.BottomActionBar
import com.andreas.smartmoney.core.ui.components.ButtonSize
import com.andreas.smartmoney.core.ui.components.ButtonVariant
import com.andreas.smartmoney.core.ui.components.CatatButton
import com.andreas.smartmoney.core.ui.components.ColorChoices
import com.andreas.smartmoney.core.ui.components.ConfirmDialog
import com.andreas.smartmoney.core.ui.components.DetailScaffold
import com.andreas.smartmoney.core.ui.components.Dropdown
import com.andreas.smartmoney.core.ui.components.EmptyAction
import com.andreas.smartmoney.core.ui.components.EmptyHint
import com.andreas.smartmoney.core.ui.components.EmptyState
import com.andreas.smartmoney.core.ui.components.ErrorBanner
import com.andreas.smartmoney.core.ui.components.FormSection
import com.andreas.smartmoney.core.ui.components.InfoNote
import com.andreas.smartmoney.core.ui.components.ListCard
import com.andreas.smartmoney.core.ui.components.ListDivider
import com.andreas.smartmoney.core.ui.components.ListRow
import com.andreas.smartmoney.core.ui.components.MoneyField
import com.andreas.smartmoney.core.ui.components.ScreenHeader
import com.andreas.smartmoney.core.ui.components.SectionLabel
import com.andreas.smartmoney.core.ui.components.StatusPill
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.components.WalletAvatar
import com.andreas.smartmoney.core.ui.components.groupByDay
import com.andreas.smartmoney.core.ui.components.icon
import com.andreas.smartmoney.core.ui.components.transactionGroups
import com.andreas.smartmoney.core.ui.theme.BadgeSize
import com.andreas.smartmoney.core.ui.theme.LocalMoneyColors
import com.andreas.smartmoney.core.ui.theme.accentRingBrush
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.domain.model.TransactionRecord
import com.andreas.smartmoney.domain.model.WalletType
import com.andreas.smartmoney.domain.model.WalletWithBalance
import kotlinx.coroutines.launch

/** Pesan singkat untuk snackbar, termasuk aksi undo bila ada. */
data class UiEvent(val message: UiText, val undo: TransactionRecord? = null)

@Composable
fun WalletsScreen(
    vm: WalletsViewModel,
    onOpenWallet: (Long) -> Unit,
    onAddWallet: () -> Unit,
    onAddTransaction: () -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val active = ui.wallets.filter { !it.wallet.isArchived }
    val archived = ui.wallets.filter { it.wallet.isArchived }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = { CatatButton(onAddTransaction) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = Spacing.fabClearance),
        ) {
            item {
                ScreenHeader(stringResource(R.string.common_wallet), subtitle = stringResource(R.string.wallet_list_subtitle, active.size)) {
                    ActionIcon(
                        icon = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.wallet_new),
                        onClick = onAddWallet,
                        tonal = true,
                        modifier = Modifier.border(2.dp, MaterialTheme.colorScheme.accentRingBrush, CircleShape),
                    )
                }
            }
            item {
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
                item { WalletFlowCard(ui.monthly, Modifier.padding(horizontal = Spacing.gutter).padding(top = Spacing.lg)) }
            }
            item { SectionLabel(stringResource(R.string.wallet_section_active), Modifier.padding(horizontal = Spacing.textGutter)) }
            if (ui.loaded && active.isEmpty()) {
                item {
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
                item { WalletList(active, onOpenWallet) }
            }
            if (archived.isNotEmpty()) {
                item { SectionLabel(stringResource(R.string.wallet_archived), Modifier.padding(horizontal = Spacing.textGutter)) }
                item { WalletList(archived, onOpenWallet) }
            }
        }
    }
}

@Composable
private fun WalletList(wallets: List<WalletWithBalance>, onOpenWallet: (Long) -> Unit) {
    ListCard(Modifier.padding(horizontal = Spacing.gutter)) {
        wallets.forEachIndexed { index, item ->
            key(item.wallet.id) {
                if (index > 0) ListDivider()
                WalletRow(item, onClick = { onOpenWallet(item.wallet.id) })
            }
        }
    }
}

@Composable
private fun WalletRow(item: WalletWithBalance, onClick: () -> Unit) {
    val expense = LocalMoneyColors.current.expense
    ListRow(
        title = item.wallet.name,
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
            if (ui.monthly.isNotEmpty()) {
                item { WalletFlowCard(ui.monthly, Modifier.padding(horizontal = Spacing.gutter).padding(top = Spacing.lg)) }
            }
            if (!wallet.wallet.isArchived) {
                item {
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

@Composable
fun WalletFormScreen(vm: WalletFormViewModel, onBack: () -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    LaunchedEffect(ui.saved) { if (ui.saved) onBack() }
    val typeLabels = WalletType.entries.associateWith { stringResource(it.labelRes()) }
    DetailScaffold(
        title = stringResource(if (ui.isEdit) R.string.wallet_form_title_edit else R.string.wallet_new),
        onBack = onBack,
        bottomBar = {
            BottomActionBar {
                ui.error?.let { ErrorBanner(it.asString()) }
                AppButton(stringResource(R.string.common_save), vm::save, modifier = Modifier.fillMaxWidth())
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.gutter, vertical = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            AppCard {
                // Pratinjau langsung: nama, jenis, dan warna terlihat seperti di daftar wallet.
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md + Spacing.xxs)) {
                    WalletAvatar(ui.type, ui.colorHex, size = BadgeSize.Large)
                    Column {
                        Text(
                            ui.name.ifBlank { stringResource(R.string.wallet_form_name_empty) },
                            style = MaterialTheme.typography.titleMedium,
                            color = if (ui.name.isBlank()) MaterialTheme.colorScheme.outline else Color.Unspecified,
                        )
                        Text(stringResource(ui.type.labelRes()), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                AppTextField(
                    value = ui.name,
                    onValueChange = vm::onName,
                    label = stringResource(R.string.common_name),
                    placeholder = stringResource(R.string.wallet_form_name_placeholder),
                    isError = ui.error != null,
                )
                Dropdown(
                    label = stringResource(R.string.wallet_form_type_label),
                    items = WalletType.entries,
                    selected = ui.type,
                    itemLabel = { typeLabels.getValue(it) },
                    onSelect = vm::onType,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (!ui.isEdit) {
                // Saldo awal hanya dicatat saat wallet dibuat, jadi kelompok sendiri.
                AppCard {
                    MoneyField(
                        label = stringResource(R.string.wallet_form_balance_label),
                        digits = ui.balanceDigits,
                        onDigitsChange = vm::onBalance,
                        supportingText = stringResource(R.string.wallet_form_balance_support),
                    )
                }
            }
            AppCard {
                FormSection(stringResource(R.string.wallet_form_color_section)) {
                    ColorChoices(selected = ui.colorHex, onSelect = vm::onColor)
                }
            }
        }
    }
}
