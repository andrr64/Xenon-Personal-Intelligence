package com.andreas.smartmoney.feature.future

import com.andreas.smartmoney.core.time.shortLabel
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.ui.components.AppCard
import com.andreas.smartmoney.core.ui.components.InfoNote
import com.andreas.smartmoney.core.ui.components.SectionLabel
import com.andreas.smartmoney.core.ui.theme.ControlShape
import com.andreas.smartmoney.core.ui.theme.Sizes
import com.andreas.smartmoney.core.ui.theme.Spacing
import java.time.YearMonth

/** Bulan dalam rentang [start]..[end], keduanya termasuk. Kosong bila akhir mendahului awal. */
internal fun monthRange(start: YearMonth, end: YearMonth): List<YearMonth> =
    generateSequence(start) { it.plusMonths(1) }.takeWhile { !it.isAfter(end) }.toList()

/**
 * Kisi bulan dalam rentang rencana, 3 kolom. Ketuk satu bulan untuk mengaktifkan atau menonaktifkannya
 * (dokumen 09 §2.3a). Bulan nonaktif tetap bagian dari rentang, hanya nilainya dihitung nol.
 */
@Composable
internal fun PlanMonthToggles(months: List<YearMonth>, inactive: Set<YearMonth>, onToggle: (YearMonth) -> Unit) {
    if (months.isEmpty()) return
    val activeCount = months.count { it !in inactive }
    Column {
        SectionLabel(
            stringResource(R.string.plan_months_title),
            Modifier.padding(horizontal = Spacing.xs),
            trailing = {
                Text(
                    stringResource(R.string.plan_months_summary, activeCount, months.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
        )
        AppCard(spacing = Spacing.sm) {
            months.chunked(GRID_COLUMNS).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    row.forEach { month ->
                        MonthToggleCell(
                            month = month,
                            off = month in inactive,
                            onToggle = { onToggle(month) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    // Baris terakhir yang belum penuh diisi kotak kosong, supaya lebar sel tetap sama.
                    repeat(GRID_COLUMNS - row.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
        InfoNote(stringResource(R.string.plan_months_note))
    }
}

/** Satu bulan di kisi. Aktif = latar lavender; nonaktif = garis tipis dengan teks dicoret. */
@Composable
private fun MonthToggleCell(month: YearMonth, off: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier
            .heightIn(min = Sizes.field)
            .clip(ControlShape)
            .background(if (off) scheme.surfaceContainerLowest else scheme.primaryContainer, ControlShape)
            .then(if (off) Modifier.border(1.dp, scheme.outlineVariant, ControlShape) else Modifier)
            .toggleable(value = !off, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(horizontal = Spacing.xs),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            month.shortLabel() + " " + month.year,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (off) FontWeight.Normal else FontWeight.SemiBold,
            color = if (off) scheme.onSurfaceVariant else scheme.onPrimaryContainer,
            textDecoration = if (off) TextDecoration.LineThrough else null,
        )
    }
}

private const val GRID_COLUMNS = 3
