package com.andreas.xenon.feature.recurring

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.xenon.R
import com.andreas.xenon.core.time.DateFormat
import com.andreas.xenon.core.time.Periods
import com.andreas.xenon.core.ui.components.input.AddFab
import com.andreas.xenon.core.ui.components.finance.AmountText
import com.andreas.xenon.core.ui.components.input.AppButton
import com.andreas.xenon.core.ui.components.input.AppDatePickerDialog
import com.andreas.xenon.core.ui.components.input.AppTimePickerDialog
import com.andreas.xenon.core.ui.components.layout.BadgeRow
import com.andreas.xenon.core.ui.components.input.ButtonSize
import com.andreas.xenon.core.ui.components.input.ButtonVariant
import com.andreas.xenon.core.ui.components.layout.Chevron
import com.andreas.xenon.core.ui.components.layout.DetailScaffold
import com.andreas.xenon.core.ui.components.feedback.EmptyAction
import com.andreas.xenon.core.ui.components.feedback.EmptyHint
import com.andreas.xenon.core.ui.components.feedback.IconBadge
import com.andreas.xenon.core.ui.components.feedback.InfoNote
import com.andreas.xenon.core.ui.components.layout.ListRow
import com.andreas.xenon.core.ui.components.layout.LoadingBox
import com.andreas.xenon.core.ui.components.layout.SectionLabel
import com.andreas.xenon.core.ui.components.input.SelectField
import com.andreas.xenon.core.ui.components.feedback.SoftDialog
import com.andreas.xenon.core.ui.components.layout.StatusPill
import com.andreas.xenon.core.ui.components.feedback.Tone
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.ui.preview.XenonScreenPreview
import com.andreas.xenon.core.ui.text.resolve
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.theme.XenonTheme
import com.andreas.xenon.domain.model.RecurringBill
import com.andreas.xenon.domain.model.RecurringRule
import com.andreas.xenon.domain.model.TxType
import java.time.Instant
import java.time.YearMonth

/** Tagihan yang belum dibayar di atas, lalu daftar aturan. Tekan Bayar untuk mencatat tagihan sebagai transaksi. */
@Composable
fun RecurringListScreen(
    vm: RecurringListViewModel,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
) {
    val rules by vm.rules.collectAsStateWithLifecycle()
    val bills by vm.bills.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it.resolve(context)) } }
    RecurringListContent(
        rules = rules,
        bills = bills,
        nowMillis = vm::nowMillis,
        onBack = onBack,
        onAdd = onAdd,
        onOpen = onOpen,
        onPay = vm::pay,
        snackbar = snackbar,
    )
}

@Composable
internal fun RecurringListContent(
    rules: List<RecurringRule>?,
    bills: List<RecurringBill>,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
    onPay: (RecurringBill, Long) -> Unit,
    nowMillis: () -> Long = { System.currentTimeMillis() },
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    var paying by remember { mutableStateOf<RecurringBill?>(null) }
    paying?.let { bill ->
        PayBillDialog(
            bill = bill,
            initialOccurredAt = nowMillis(),
            onConfirm = { occurredAt ->
                onPay(bill, occurredAt)
                paying = null
            },
            onDismiss = { paying = null },
        )
    }

    DetailScaffold(
        title = stringResource(R.string.recurring_title),
        onBack = onBack,
        snackbar = snackbar,
        floatingActionButton = { AddFab(stringResource(R.string.recurring_add), onAdd) },
    ) { padding ->
        val list = rules
        when {
            list == null -> LoadingBox(Modifier.padding(padding))
            list.isEmpty() -> Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = Spacing.gutter, vertical = Spacing.sm),
            ) {
                EmptyHint(
                    title = stringResource(R.string.recurring_empty_title),
                    message = stringResource(R.string.recurring_empty_message),
                    icon = Icons.Rounded.Repeat,
                    action = EmptyAction(stringResource(R.string.recurring_empty_action), onAdd, Icons.Rounded.Add),
                )
            }
            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(
                    start = Spacing.gutter,
                    end = Spacing.gutter,
                    top = Spacing.sm,
                    bottom = Spacing.fabClearance,
                ),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                billsSection(bills, onOpen = { paying = it })
                item(key = "rulesHeader") {
                    SectionLabel(stringResource(R.string.recurring_title), Modifier.padding(horizontal = Spacing.xs))
                }
                items(list, key = { "rule-${it.id}" }) { rule ->
                    RuleRow(rule) { onOpen(rule.id) }
                }
                item(key = "formNote") {
                    InfoNote(
                        stringResource(R.string.recurring_form_note),
                        modifier = Modifier.padding(top = Spacing.md),
                    )
                }
            }
        }
    }
}

private fun LazyListScope.billsSection(bills: List<RecurringBill>, onOpen: (RecurringBill) -> Unit) {
    item(key = "billsHeader") {
        SectionLabel(stringResource(R.string.recurring_bills_title), Modifier.padding(horizontal = Spacing.xs))
    }
    if (bills.isEmpty()) {
        item(key = "billsEmpty") {
            EmptyHint(
                title = stringResource(R.string.recurring_bills_empty_title),
                message = stringResource(R.string.recurring_bills_empty_message),
                icon = Icons.Rounded.Repeat,
            )
        }
    } else {
        items(bills, key = { "bill-${it.rule.id}-${it.period}" }) { bill ->
            BillRow(bill, onPay = { onOpen(bill) })
        }
    }
}

/**
 * Tagihan belum dicatat. Tombol ada di bawah keterangan bulan, bukan di sisi kanan, supaya judul dan nominal
 * tidak berdesakan. Untuk pemasukan tombolnya "Terima", bukan "Bayar".
 */
@Composable
private fun BillRow(bill: RecurringBill, onPay: () -> Unit) {
    val income = bill.rule.type == TxType.INCOME
    ListRow(
        title = bill.rule.title,
        subtitleContent = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(
                    stringResource(R.string.recurring_bill_period, DateFormat.monthYearShort(bill.period)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                AppButton(
                    text = stringResource(if (income) R.string.recurring_bill_receive else R.string.recurring_bill_pay),
                    onClick = onPay,
                    variant = ButtonVariant.Tonal,
                    size = ButtonSize.Medium,
                )
            }
        },
        leading = {
            IconBadge(Icons.Rounded.Repeat, if (income) Tone.Mint else Tone.Rose)
        },
        trailing = { AmountText(bill.rule.amount, type = bill.rule.type) },
    )
}

/** Konfirmasi pembayaran tagihan. Tanggal dan jam default saat ini, dan bisa diubah sebelum transaksinya dicatat. */
@Composable
private fun PayBillDialog(
    bill: RecurringBill,
    initialOccurredAt: Long,
    onConfirm: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val income = bill.rule.type == TxType.INCOME
    var occurredAt by remember(bill, initialOccurredAt) { mutableLongStateOf(initialOccurredAt) }
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    val localTime = Instant.ofEpochMilli(occurredAt).atZone(Periods.zone())

    SoftDialog(
        title = stringResource(if (income) R.string.recurring_pay_title_income else R.string.recurring_pay_title_expense),
        onDismissRequest = onDismiss,
        confirmLabel = stringResource(if (income) R.string.recurring_bill_receive else R.string.recurring_bill_pay),
        onConfirm = { onConfirm(occurredAt) },
    ) {
        SelectField(
            label = stringResource(R.string.common_date),
            value = DateFormat.day(occurredAt),
            icon = Icons.Rounded.CalendarMonth,
            onClick = { showDate = true },
        )
        SelectField(
            label = stringResource(R.string.tx_time_label),
            value = DateFormat.time(occurredAt),
            icon = Icons.Rounded.Schedule,
            onClick = { showTime = true },
        )
        InfoNote(stringResource(R.string.recurring_pay_hint))
    }

    if (showDate) {
        AppDatePickerDialog(
            initialMillis = occurredAt,
            onConfirm = { utcMillis -> occurredAt = Periods.mergeUtcDateAndTime(occurredAt, utcMillis) },
            onDismiss = { showDate = false },
        )
    }
    if (showTime) {
        AppTimePickerDialog(
            initialHour = localTime.hour,
            initialMinute = localTime.minute,
            onConfirm = { hour, minute -> occurredAt = Periods.withTimeOfDay(occurredAt, hour, minute) },
            onDismiss = { showTime = false },
        )
    }
}

@Composable
private fun RuleRow(rule: RecurringRule, onClick: () -> Unit) {
    ListRow(
        title = rule.title,
        subtitleContent = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                AmountText(rule.amount, type = rule.type, style = MaterialTheme.typography.bodyMedium)
                BadgeRow {
                    StatusPill(stringResource(R.string.recurring_badge_monthly))
                    StatusPill(
                        stringResource(
                            R.string.recurring_badge_range,
                            DateFormat.monthYearShort(rule.startMonth),
                            DateFormat.monthYearShort(rule.endMonth),
                        ),
                    )
                }
            }
        },
        leading = {
            IconBadge(Icons.Rounded.Repeat, if (rule.type == TxType.INCOME) Tone.Mint else Tone.Rose)
        },
        trailing = { Chevron() },
        onClick = onClick,
    )
}

@XenonScreenPreview
@Composable
private fun RecurringListContentPreview() {
    val start = YearMonth.of(2026, 1)
    val end = YearMonth.of(2026, 12)
    val rule = RecurringRule(1L, TxType.EXPENSE, "Internet Rumah", Money(350_000L), 1L, 1L, start, end)
    XenonTheme {
        RecurringListContent(
            rules = listOf(rule),
            bills = listOf(RecurringBill(rule, YearMonth.of(2026, 12))),
            onBack = {},
            onAdd = {},
            onOpen = {},
            onPay = { _, _ -> },
        )
    }
}
