package com.andreas.smartmoney.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.money.formatRupiah
import kotlin.math.abs

/** Satu seri pada [ForecastBarChart]: satu batang per bulan, dengan warna dan nama di legenda. */
data class ChartSeries(
    val label: String,
    val color: Color,
    val values: List<Money>,
)

/**
 * Batang berkelompok per bulan. Setiap bulan punya satu batang per seri, dan semua seri memakai skala linear yang sama.
 * Garis nol ditarik sebagai acuan, jadi saldo yang minus turun di bawahnya. Legenda ada di atas grafik. Canvas, tanpa
 * pustaka grafik (ADR-006).
 */
@Composable
fun ForecastBarChart(
    labels: List<String>,
    series: List<ChartSeries>,
    modifier: Modifier = Modifier,
    height: Dp = 200.dp,
) {
    val allValues = series.flatMap { s -> s.values.map { it.minor } } + 0L
    val maxVal = allValues.max()
    val minVal = allValues.min()
    val description = buildString {
        append(stringResource(R.string.future_chart_description)).append(' ')
        labels.forEachIndexed { i, label ->
            val values = series.joinToString(", ") { s ->
                s.label + " " + (s.values.getOrNull(i) ?: Money.ZERO).formatRupiah()
            }
            append(stringResource(R.string.future_chart_item, label, values)).append(' ')
        }
    }
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Column(Modifier.fillMaxWidth().semantics { contentDescription = description }) {
        BadgeRow {
            series.forEach { LegendDot(it.color, it.label) }
        }
        Canvas(Modifier.fillMaxWidth().height(height).padding(top = 8.dp)) {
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
                            drawRoundRect(
                                color = s.color,
                                topLeft = topLeft,
                                size = Size(barWidth, length),
                                cornerRadius = CornerRadius(barWidth / 2f),
                            )
                        }
                    }
                }
            }
            drawLabels(measurer, labelStyle, labels, size.width, size.height)
        }
    }
}
