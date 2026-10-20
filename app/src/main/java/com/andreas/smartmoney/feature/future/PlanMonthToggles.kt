package com.andreas.smartmoney.feature.future

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.ui.components.InfoNote
import com.andreas.smartmoney.core.ui.components.ListCard
import com.andreas.smartmoney.core.ui.components.ListDivider
import com.andreas.smartmoney.core.ui.components.ListRow
import com.andreas.smartmoney.core.ui.components.SectionLabel
import com.andreas.smartmoney.core.ui.components.StatusPill
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.theme.Spacing
import java.time.YearMonth

/** Bulan dalam rentang [start]..[end], keduanya termasuk. Kosong bila akhir mendahului awal. */
internal fun monthRange(start: YearMonth, end: YearMonth): List<YearMonth> =
    generateSequence(start) { it.plusMonths(1) }.takeWhile { !it.isAfter(end) }.toList()

/**
 * Daftar bulan dalam rentang rencana. Ketuk satu bulan untuk mengaktifkan atau menonaktifkannya (dokumen 09 §2.3a).
 * Bulan nonaktif tetap bagian dari rentang, hanya nilainya dihitung nol.
 */
@Composable
internal fun PlanMonthToggles(months: List<YearMonth>, inactive: Set<YearMonth>, onToggle: (YearMonth) -> Unit) {
    if (months.isEmpty()) return
    Column {
        SectionLabel(stringResource(R.string.plan_months_title), Modifier.padding(horizontal = Spacing.xs))
        ListCard {
            months.forEachIndexed { index, month ->
                if (index > 0) ListDivider()
                val off = month in inactive
                ListRow(
                    title = month.label(),
                    trailing = {
                        StatusPill(
                            stringResource(if (off) R.string.plan_month_off else R.string.plan_month_on),
                            tone = if (off) Tone.Neutral else Tone.Mint,
                        )
                    },
                    onClick = { onToggle(month) },
                )
            }
        }
        InfoNote(stringResource(R.string.plan_months_note))
    }
}
