package com.andreas.xenon.feature.future

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.andreas.xenon.R
import com.andreas.xenon.core.ui.components.feedback.IconBadge
import com.andreas.xenon.core.ui.components.feedback.NoteKind
import com.andreas.xenon.core.ui.components.feedback.container
import com.andreas.xenon.core.ui.components.feedback.onContainer
import com.andreas.xenon.core.ui.components.layout.SectionLabel
import com.andreas.xenon.core.ui.text.asString
import com.andreas.xenon.core.ui.text.toUiText
import com.andreas.xenon.core.ui.theme.BadgeSize
import com.andreas.xenon.core.ui.theme.Sizes
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.domain.model.Advice
import com.andreas.xenon.domain.model.AdviceSeverity

/**
 * Saran dan peringatan Future dalam satu baris yang bisa digulir mendatar. Semua kartu punya tinggi yang sama.
 * Bila hanya ada satu kartu, lebarnya penuh; bila lebih dari satu, sekitar 82% layar sebagai petunjuk geser.
 */
@Composable
internal fun AdviceRow(advice: List<Advice>) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SectionLabel(stringResource(R.string.future_advice_title), Modifier.padding(horizontal = Spacing.xs))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val cardWidth = if (advice.size == 1) maxWidth else maxWidth * CARD_WIDTH_FRACTION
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

private const val CARD_WIDTH_FRACTION = 0.82f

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
    val shape = MaterialTheme.shapes.large
    Row(
        modifier
            .clip(shape)
            .background(container, shape)
            .then(
                if (info) {
                    Modifier.border(Sizes.borderThin, scheme.outlineVariant.copy(alpha = 0.7f), shape)
                } else {
                    Modifier
                },
            )
            .padding(Spacing.md)
            .then(if (kind == NoteKind.Error) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        IconBadge(kind.icon, kind.tone, size = BadgeSize.Small)
        Text(
            text = advice.msg.toUiText().asString(),
            style = MaterialTheme.typography.bodySmall,
            color = content,
            modifier = Modifier.weight(1f),
        )
    }
}
