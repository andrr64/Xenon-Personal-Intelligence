package com.andreas.smartmoney.feature.recurring

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.time.AppClock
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
import com.andreas.smartmoney.core.ui.components.StatusPill
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.text.UiText
import com.andreas.smartmoney.core.ui.text.resolve
import com.andreas.smartmoney.core.ui.text.toUiText
import com.andreas.smartmoney.core.ui.text.uiText
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.domain.model.RecurringBill
import com.andreas.smartmoney.domain.model.RecurringRule
import com.andreas.smartmoney.domain.model.TxType
import com.andreas.smartmoney.domain.repository.RecurringRepository
import com.andreas.smartmoney.feature.future.shortLabel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

class RecurringListViewModel(
    private val recurring: RecurringRepository,
    clock: AppClock,
) : ViewModel() {
    /** Null selama data belum terbaca. */
    val rules: StateFlow<List<RecurringRule>?> = recurring.observe()
        .map<List<RecurringRule>, List<RecurringRule>?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Tagihan yang sudah jatuh tempo dan belum dibayar. Berubah otomatis saat ada pembayaran. */
    val bills: StateFlow<List<RecurringBill>> = recurring.observePending(clock.today())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val messages = MutableSharedFlow<UiText>(extraBufferCapacity = 4)

    /** Membayar satu tagihan: membuatnya menjadi transaksi. Galat (misalnya dompet diarsipkan) ditampilkan. */
    fun pay(bill: RecurringBill) {
        viewModelScope.launch {
            try {
                recurring.pay(bill.rule.id, bill.period)
                messages.emit(uiText(R.string.recurring_paid_message))
            } catch (e: UserMessageException) {
                messages.emit(e.toUiText())
            }
        }
    }
}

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
                    BillsSection(bills, onPay = vm::pay)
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
private fun BillsSection(bills: List<RecurringBill>, onPay: (RecurringBill) -> Unit) {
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
                    BillRow(bill, onPay = { onPay(bill) })
                }
            }
        }
    }
}

@Composable
private fun BillRow(bill: RecurringBill, onPay: () -> Unit) {
    ListRow(
        title = bill.rule.title,
        subtitle = stringResource(R.string.recurring_bill_due, bill.date.dayLabel()),
        leading = {
            IconBadge(Icons.Rounded.Repeat, if (bill.rule.type == TxType.INCOME) Tone.Mint else Tone.Rose)
        },
        trailing = {
            AmountText(bill.rule.amount, type = bill.rule.type)
            AppButton(
                text = stringResource(R.string.recurring_bill_pay),
                onClick = onPay,
                variant = ButtonVariant.Tonal,
                size = ButtonSize.Medium,
            )
        },
    )
}

@Composable
private fun RuleRow(rule: RecurringRule, onClick: () -> Unit) {
    ListRow(
        title = rule.title,
        subtitleContent = {
            BadgeRow {
                StatusPill(stringResource(R.string.recurring_badge_day, rule.dayOfMonth))
                StatusPill(
                    stringResource(R.string.recurring_badge_range, rule.startMonth.compact(), rule.endMonth.compact()),
                )
            }
        },
        leading = {
            IconBadge(Icons.Rounded.Repeat, if (rule.type == TxType.INCOME) Tone.Mint else Tone.Rose)
        },
        trailing = {
            AmountText(rule.amount, type = rule.type)
            Chevron()
        },
        onClick = onClick,
    )
}

/** Bulan singkat dengan tahun, mis. Okt 2026, agar muat di badge. */
private fun YearMonth.compact(): String = "${shortLabel()} $year"

/** Tanggal lengkap untuk tagihan, mis. 10 Okt 2026. */
private fun LocalDate.dayLabel(): String = DateFormat.day(atStartOfDay(Periods.zone()).toInstant().toEpochMilli())
