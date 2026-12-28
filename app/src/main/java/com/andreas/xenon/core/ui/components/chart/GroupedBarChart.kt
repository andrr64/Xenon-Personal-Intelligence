package com.andreas.xenon.core.ui.components.chart

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.andreas.xenon.R
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.money.formatRupiah
import com.andreas.xenon.core.ui.theme.Sizes
import com.andreas.xenon.core.ui.theme.Spacing
import kotlin.math.abs
import kotlin.math.roundToInt
import com.andreas.xenon.core.ui.components.layout.BadgeRow

/** Satu seri pada [GroupedBarChart]: satu batang per label, dengan warna dan nama di legenda. */
data class ChartSeries(
    val label: String,
    val color: Color,
    val values: List<Money>,
)

/**
 * Batang berkelompok per label (biasanya bulan). Setiap label punya satu batang per seri, dan semua seri memakai skala
 * linear yang sama. Garis nol ditarik sebagai acuan, jadi nilai negatif turun di bawahnya. Legenda ada di atas grafik.
 *
 * Lebar layar hanya memuat [visibleCount] label. Sisanya bisa digeser mendatar. [focusIndex] memusatkan label itu saat
 * grafik pertama tampil. Di tepi grafik pemusatan tidak bisa penuh, jadi posisinya dibatasi sampai tepi. Canvas, tanpa
 * pustaka grafik (ADR-006).
 */
@Composable
fun GroupedBarChart(
    labels: List<String>,
    series: List<ChartSeries>,
    visibleCount: Int,
    modifier: Modifier = Modifier,
    focusIndex: Int? = null,
    height: Dp = Sizes.chartLarge,
    emptyText: String? = null,
) {
    val allValues = remember(series) { series.flatMap { s -> s.values.map { it.minor } } + 0L }
    val maxVal = allValues.max()
    val minVal = allValues.min()
    if (labels.isEmpty() || (maxVal == 0L && minVal == 0L)) {
        ChartEmptyState(modifier = modifier, text = emptyText)
        return
    }
    val descPrefix = stringResource(R.string.chart_bar_description)
    val descItems = labels.mapIndexed { i, label ->
        val values = series.joinToString(", ") { s ->
            s.label + " " + (s.values.getOrNull(i) ?: Money.ZERO).formatRupiah()
        }
        stringResource(R.string.chart_bar_item, label, values)
    }
    val description = remember(descPrefix, descItems) {
        buildString {
            append(descPrefix).append(' ')
            descItems.forEach { append(it).append(' ') }
        }
    }
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val scroll = rememberScrollState()
    val density = LocalDensity.current

    Column(modifier.fillMaxWidth().semantics { contentDescription = description }) {
        BadgeRow {
            series.forEach { LegendDot(it.color, it.label) }
        }
        BoxWithConstraints(Modifier.fillMaxWidth().padding(top = Spacing.sm)) {
            val contentWidth = maxWidth * (labels.size.toFloat() / visibleCount).coerceAtLeast(1f)
            LaunchedEffect(labels.size, focusIndex) {
                if (focusIndex == null) return@LaunchedEffect
                with(density) {
                    val groupPx = (maxWidth / visibleCount).toPx()
                    val viewportPx = maxWidth.toPx()
                    val target = (focusIndex + 0.5f) * groupPx - viewportPx / 2f
                    scroll.scrollTo(target.roundToInt().coerceIn(0, scroll.maxValue))
                }
            }
            Box(Modifier.fillMaxWidth().horizontalScroll(scroll)) {
                Canvas(Modifier.width(contentWidth).height(height)) {
                    if (labels.isEmpty()) return@Canvas
                    val labelHeight = 22.dp.toPx()
                    val top = 8.dp.toPx()
                    val chartHeight = size.height - labelHeight - top
                    val range = (maxVal - minVal).toFloat()
                    if (range > 0f) {
                        val unit = chartHeight / range
                        val zeroY = top + maxVal.toFloat() * unit
                        drawLine(gridColor, Offset(0f, zeroY), Offset(size.width, zeroY), strokeWidth = 1.dp.toPx())
                        val groupWidth = size.width / labels.size
                        val gap = 1.dp.toPx()
                        val barWidth = minOf((groupWidth * 0.9f - gap * (series.size - 1)) / series.size, 12.dp.toPx())
                        val groupInner = barWidth * series.size + gap * (series.size - 1)
                        labels.indices.forEach { i ->
                            val groupLeft = i * groupWidth + (groupWidth - groupInner) / 2f
                            series.forEachIndexed { k, s ->
                                val value = s.values.getOrNull(i)?.minor ?: 0L
                                if (value != 0L) {
                                    val length = maxOf(3.dp.toPx(), abs(value).toFloat() * unit)
                                    val left = groupLeft + k * (barWidth + gap)
                                    val topLeft = if (value > 0L) Offset(left, zeroY - length) else Offset(left, zeroY)
                                    drawRect(color = s.color, topLeft = topLeft, size = Size(barWidth, length))
                                }
                            }
                        }
                    }
                    drawLabels(measurer, labelStyle, labels, size.width, size.height)
                }
            }
        }
    }
}
