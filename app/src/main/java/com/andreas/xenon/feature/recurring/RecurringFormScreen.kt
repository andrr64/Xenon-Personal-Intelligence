package com.andreas.xenon.feature.recurring

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.xenon.R
import com.andreas.xenon.core.ui.components.input.ActionIcon
import com.andreas.xenon.core.ui.components.layout.AppCard
import com.andreas.xenon.core.ui.components.input.AppTextField
import com.andreas.xenon.core.ui.components.feedback.ConfirmDialog
import com.andreas.xenon.core.ui.components.input.Dropdown
import com.andreas.xenon.core.ui.components.layout.FormScaffold
import com.andreas.xenon.core.ui.components.feedback.InfoNote
import com.andreas.xenon.core.ui.components.input.MoneyField
import com.andreas.xenon.core.ui.components.input.MonthRangeFields
import com.andreas.xenon.core.ui.components.feedback.NoteKind
import com.andreas.xenon.core.ui.components.input.SegmentedChoice
import com.andreas.xenon.core.ui.preview.XenonScreenPreview
import com.andreas.xenon.core.ui.text.UiText
import com.andreas.xenon.core.ui.theme.XenonTheme
import com.andreas.xenon.domain.model.Category
import com.andreas.xenon.domain.model.CategoryKind
import com.andreas.xenon.domain.model.TxType
import com.andreas.xenon.domain.model.Wallet
import com.andreas.xenon.domain.model.WalletType
import java.time.YearMonth

data class RecurringFormUi(
    val loaded: Boolean = false,
    val editId: Long? = null,
    val type: TxType = TxType.EXPENSE,
    val title: String = "",
    val amountDigits: String = "",
    val walletId: Long? = null,
    val categoryId: Long? = null,
    val start: YearMonth,
    val end: YearMonth,
    val wallets: List<Wallet> = emptyList(),
    val categories: List<Category> = emptyList(),
    val busy: Boolean = false,
    val error: UiText? = null,
    val saved: Boolean = false,
    val deleted: Boolean = false,
    val confirmDelete: Boolean = false,
) {
    val isEdit: Boolean get() = editId != null
}

/** Form transaksi berulang: jenis, nama, nominal, dompet, kategori, dan rentang bulan. Tanggal tidak diisi di sini. */
@Composable
fun RecurringFormScreen(
    vm: RecurringFormViewModel,
    onBack: () -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    LaunchedEffect(ui.saved, ui.deleted) { if (ui.saved || ui.deleted) onBack() }
    RecurringFormContent(
        ui = ui,
        firstMonth = vm.firstMonth,
        lastMonth = vm.lastMonth,
        onBack = onBack,
        onType = vm::onType,
        onTitle = vm::onTitle,
        onAmount = vm::onAmount,
        onWallet = vm::onWallet,
        onCategory = vm::onCategory,
        onStart = vm::onStart,
        onEnd = vm::onEnd,
        onSave = vm::save,
        onAskDelete = vm::askDelete,
        onDelete = vm::delete,
    )
}

@Composable
internal fun RecurringFormContent(
    ui: RecurringFormUi,
    firstMonth: YearMonth,
    lastMonth: YearMonth,
    onBack: () -> Unit,
    onType: (TxType) -> Unit,
    onTitle: (String) -> Unit,
    onAmount: (String) -> Unit,
    onWallet: (Long) -> Unit,
    onCategory: (Long) -> Unit,
    onStart: (YearMonth) -> Unit,
    onEnd: (YearMonth) -> Unit,
    onSave: () -> Unit,
    onAskDelete: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    // Label dihitung di sini (konteks Composable), karena SegmentedChoice meminta lambda biasa.
    val incomeLabel = stringResource(R.string.common_income)
    val expenseLabel = stringResource(R.string.common_expense)

    FormScaffold(
        title = stringResource(if (ui.isEdit) R.string.recurring_form_edit_title else R.string.recurring_form_new_title),
        onBack = onBack,
        saveLabel = stringResource(R.string.common_save),
        onSave = onSave,
        busy = ui.busy,
        error = ui.error,
        saveEnabled = ui.loaded,
        actions = {
            if (ui.isEdit) {
                ActionIcon(
                    icon = Icons.Rounded.Delete,
                    contentDescription = stringResource(R.string.recurring_form_delete),
                    onClick = { onAskDelete(true) },
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        },
    ) {
            AppCard {
                SegmentedChoice(
                    items = listOf(TxType.INCOME, TxType.EXPENSE),
                    selected = ui.type,
                    label = { if (it == TxType.INCOME) incomeLabel else expenseLabel },
                    onSelect = onType,
                )
                AppTextField(
                    value = ui.title,
                    onValueChange = onTitle,
                    label = stringResource(R.string.recurring_form_name),
                    placeholder = stringResource(R.string.recurring_form_name_placeholder),
                )
                MoneyField(
                    label = stringResource(R.string.recurring_form_amount),
                    digits = ui.amountDigits,
                    onDigitsChange = onAmount,
                )
                Dropdown(
                    label = stringResource(R.string.recurring_form_wallet),
                    items = ui.wallets,
                    selected = ui.wallets.firstOrNull { it.id == ui.walletId },
                    itemLabel = { it.name },
                    onSelect = { onWallet(it.id) },
                )
                Dropdown(
                    label = stringResource(R.string.recurring_form_category),
                    items = ui.categories,
                    selected = ui.categories.firstOrNull { it.id == ui.categoryId },
                    itemLabel = { it.name },
                    onSelect = { onCategory(it.id) },
                )
                MonthRangeFields(
                    startLabel = stringResource(R.string.recurring_form_start),
                    endLabel = stringResource(R.string.recurring_form_end),
                    start = ui.start,
                    end = ui.end,
                    first = firstMonth,
                    last = lastMonth,
                    onStart = onStart,
                    onEnd = onEnd,
                )
            }
            InfoNote(stringResource(R.string.recurring_form_month_note))
            if (ui.end.isBefore(ui.start)) {
                InfoNote(stringResource(R.string.income_form_months_hint), kind = NoteKind.Warning)
            }
    }

    if (ui.confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.recurring_form_delete_title),
            text = stringResource(R.string.recurring_form_delete_text),
            confirmLabel = stringResource(R.string.common_delete),
            onConfirm = onDelete,
            onDismiss = { onAskDelete(false) },
            destructive = true,
        )
    }
}

@XenonScreenPreview
@Composable
private fun RecurringFormContentPreview() {
    val start = YearMonth.of(2026, 1)
    val end = YearMonth.of(2026, 12)
    XenonTheme {
        RecurringFormContent(
            ui = RecurringFormUi(
                loaded = true,
                type = TxType.EXPENSE,
                title = "Internet Rumah",
                amountDigits = "350000",
                walletId = 1L,
                categoryId = 1L,
                start = start,
                end = end,
                wallets = listOf(Wallet(1L, "BCA Utama", WalletType.BANK, null, false)),
                categories = listOf(Category(1L, "Tagihan", CategoryKind.EXPENSE, "receipt", null, systemKey = null, isArchived = false)),
            ),
            firstMonth = start.minusYears(1),
            lastMonth = end.plusYears(1),
            onBack = {},
            onType = {},
            onTitle = {},
            onAmount = {},
            onWallet = {},
            onCategory = {},
            onStart = {},
            onEnd = {},
            onSave = {},
            onAskDelete = {},
            onDelete = {},
        )
    }
}
