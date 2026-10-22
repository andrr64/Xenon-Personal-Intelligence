package com.andreas.smartmoney.feature.recurring

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.time.DateFormat
import com.andreas.smartmoney.core.time.Periods
import com.andreas.smartmoney.core.ui.components.AddFab
import com.andreas.smartmoney.core.ui.components.AmountText
import com.andreas.smartmoney.core.ui.components.AppButton
import com.andreas.smartmoney.core.ui.components.BadgeRow
import com.andreas.smartmoney.core.ui.components.ButtonSize
import com.andreas.smartmoney.core.ui.components.ButtonVariant
import com.andreas.smartmoney.core.ui.components.Chevron
import com.andreas.smartmoney.core.ui.components.DetailScaffold
import com.andreas.smartmoney.core.ui.components.EmptyAction
import com.andreas.smartmoney.core.ui.components.EmptyHint
import com.andreas.smartmoney.core.ui.components.IconBadge
import com.andreas.smartmoney.core.ui.components.InfoNote
import com.andreas.smartmoney.core.ui.components.ListCard
import com.andreas.smartmoney.core.ui.components.ListDivider
import com.andreas.smartmoney.core.ui.components.ListRow
import com.andreas.smartmoney.core.ui.components.LoadingBox
import com.andreas.smartmoney.core.ui.components.SectionLabel
import com.andreas.smartmoney.core.ui.components.SelectField
import com.andreas.smartmoney.core.ui.components.SoftDialog
import com.andreas.smartmoney.core.ui.components.StatusPill
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.text.resolve
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.domain.model.RecurringBill
import com.andreas.smartmoney.domain.model.RecurringRule
import com.andreas.smartmoney.domain.model.TxType
import com.andreas.smartmoney.feature.future.shortLabel
import com.andreas.smartmoney.feature.transactions.TransactionDatePicker
import com.andreas.smartmoney.feature.transactions.TransactionTimePicker
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneOffset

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
    var paying by remember { mutableStateOf<RecurringBill?>(null) }
    paying?.let { bill ->
        PayBillDialog(
            bill = bill,
            onConfirm = { occurredAt ->
                vm.pay(bill, occurredAt)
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
        Column(
            Modifier
                .fillMaxWidth()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.gutter, vertical = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            val list = rules
            when {
                list == null -> LoadingBox()
                list.isEmpty() -> EmptyHint(
                    title = stringResource(R.string.recurring_empty_title),
                    message = stringResource(R.string.recurring_empty_message),
                    icon = Icons.Rounded.Repeat,
                    action = EmptyAction(stringResource(R.string.recurring_empty_action), onAdd, Icons.Rounded.Add),
                )
                else -> {
                    BillsSection(bills, onOpen = { paying = it })
                    Column {
                        SectionLabel(stringResource(R.string.recurring_title), Modifier.padding(horizontal = Spacing.xs))
                        ListCard {
                            list.forEachIndexed { index, rule ->
                                if (index > 0) ListDivider()
                                RuleRow(rule) { onOpen(rule.id) }
                            }
                        }
                    }
                    InfoNote(stringResource(R.string.recurring_form_note))
                }
            }
        }
    }
}

@Composable
private fun BillsSection(bills: List<RecurringBill>, onOpen: (RecurringBill) -> Unit) {
    Column {
        SectionLabel(stringResource(R.string.recurring_bills_title), Modifier.padding(horizontal = Spacing.xs))
        if (bills.isEmpty()) {
            EmptyHint(
                title = stringResource(R.string.recurring_bills_empty_title),
                message = stringResource(R.string.recurring_bills_empty_message),
                icon = Icons.Rounded.Repeat,
            )
        } else {
            ListCard {
                bills.forEachIndexed { index, bill ->
                    if (index > 0) ListDivider()
                    BillRow(bill, onPay = { onOpen(bill) })
                }
            }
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
                    stringResource(R.string.recurring_bill_period, bill.period.compact()),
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

/**
 * Konfirmasi pembayaran tagihan. Tanggal dan jam default hari ini, seperti form transaksi, dan bisa diubah sebelum
 * transaksinya dicatat.
 */
@Composable
private fun PayBillDialog(bill: RecurringBill, onConfirm: (Long) -> Unit, onDismiss: () -> Unit) {
    val income = bill.rule.type == TxType.INCOME
    var occurredAt by remember { mutableStateOf(System.currentTimeMillis()) }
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
        TransactionDatePicker(
            occurredAt = occurredAt,
            onPicked = { utcMillis -> occurredAt = withDate(occurredAt, utcMillis) },
            onDismiss = { showDate = false },
        )
    }
    if (showTime) {
        TransactionTimePicker(
            localTime = localTime,
            onPicked = { hour, minute -> occurredAt = withTime(occurredAt, hour, minute) },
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
                        stringResource(R.string.recurring_badge_range, rule.startMonth.compact(), rule.endMonth.compact()),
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

/** Bulan singkat dengan tahun, mis. Okt 2026, agar muat di badge. */
private fun YearMonth.compact(): String = "${shortLabel()} $year"

/** Tanggal dari pemilih tanggal (milidetik UTC tengah malam) digabung dengan jam yang sudah dipilih. */
private fun withDate(current: Long, pickedUtcMillis: Long): Long {
    val zone = Periods.zone()
    val date = Instant.ofEpochMilli(pickedUtcMillis).atZone(ZoneOffset.UTC).toLocalDate()
    val time = Instant.ofEpochMilli(current).atZone(zone).toLocalTime()
    return date.atTime(time).atZone(zone).toInstant().toEpochMilli()
}

/** Jam dan menit dari pemilih jam digabung dengan tanggal yang sudah dipilih. Detik dan milidetik dibuang. */
private fun withTime(current: Long, hour: Int, minute: Int): Long =
    Instant.ofEpochMilli(current).atZone(Periods.zone())
        .withHour(hour).withMinute(minute).withSecond(0).withNano(0)
        .toInstant().toEpochMilli()
