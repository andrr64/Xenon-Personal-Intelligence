package com.andreas.smartmoney.feature.future

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.ui.components.IconBadge
import com.andreas.smartmoney.core.ui.components.NoteKind
import com.andreas.smartmoney.core.ui.components.SectionLabel
import com.andreas.smartmoney.core.ui.components.container
import com.andreas.smartmoney.core.ui.components.onContainer
import com.andreas.smartmoney.core.ui.text.asString
import com.andreas.smartmoney.core.ui.text.toUiText
import com.andreas.smartmoney.core.ui.theme.BadgeSize
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.domain.model.Advice
import com.andreas.smartmoney.domain.model.AdviceSeverity

/**
 * Saran dan peringatan Future dalam satu baris yang bisa digulir mendatar. Semua kartu punya tinggi yang sama.
 * Lebar satu kartu sekitar 80% layar, supaya kartu berikutnya terlihat sebagai petunjuk untuk digulir.
 */
@Composable
internal fun AdviceRow(advice: List<Advice>) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SectionLabel(stringResource(R.string.future_advice_title), Modifier.padding(horizontal = Spacing.xs))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val cardWidth = maxWidth * CARD_WIDTH_FRACTION
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                advice.forEach { AdviceCard(it, Modifier.width(cardWidth).fillMaxHeight()) }
            }
        }
    }
}

private const val CARD_WIDTH_FRACTION = 0.8f

@Composable
private fun AdviceCard(advice: Advice, modifier: Modifier) {
    val kind = when (advice.severity) {
        AdviceSeverity.CRITICAL -> NoteKind.Error
        AdviceSeverity.WARNING -> NoteKind.Warning
        AdviceSeverity.INFO -> NoteKind.Info
    }
    val scheme = MaterialTheme.colorScheme
    val info = kind == NoteKind.Info
    val container = if (info) scheme.surfaceContainerLow else kind.tone.container()
    val content = if (info) scheme.onSurfaceVariant else kind.tone.onContainer()
    Column(
        modifier
            .clip(MaterialTheme.shapes.large)
            .background(container)
            .padding(Spacing.md)
            .then(if (kind == NoteKind.Error) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        IconBadge(kind.icon, kind.tone, size = BadgeSize.XSmall)
        Text(advice.msg.toUiText().asString(), style = MaterialTheme.typography.bodySmall, color = content)
    }
}
