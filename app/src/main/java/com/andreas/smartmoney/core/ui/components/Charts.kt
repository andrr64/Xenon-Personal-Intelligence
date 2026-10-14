package com.andreas.smartmoney.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.TextStyle
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.money.formatRupiah
import com.andreas.smartmoney.core.ui.theme.LocalMoneyColors

/** Batang berpasangan (pemasukan dan pengeluaran) per label. Canvas, tanpa pustaka grafik (ADR-006). */
@Composable
fun BarChart(
    labels: List<String>,
    first: List<Money>,
    second: List<Money>,
    firstLabel: String,
    secondLabel: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMoneyColors.current
    val max = (first + second).maxOfOrNull { it.minor } ?: 0L
    val description = buildString {
        append("Grafik batang. ")
        labels.forEachIndexed { i, label ->
            append("$label: $firstLabel ${first.getOrNull(i)?.formatRupiah() ?: "-"}, ")
            append("$secondLabel ${second.getOrNull(i)?.formatRupiah() ?: "-"}. ")
        }
    }
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)

    Column(modifier.fillMaxWidth().semantics { contentDescription = description }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LegendDot(colors.income, firstLabel)
            Spacer(Modifier.width(16.dp))
            LegendDot(colors.expense, secondLabel)
        }
        Canvas(Modifier.fillMaxWidth().height(180.dp).padding(top = 8.dp)) {
            val labelHeight = 24.dp.toPx()
            val chartHeight = size.height - labelHeight
            drawLine(gridColor, Offset(0f, chartHeight), Offset(size.width, chartHeight), strokeWidth = 1.dp.toPx())
            if (max <= 0L) {
                drawLabels(measurer, labelStyle, labels, size.width, size.height)
                return@Canvas
            }
            val groupWidth = size.width / labels.size
            val barWidth = groupWidth * 0.32f
            labels.indices.forEach { i ->
                val left = i * groupWidth + groupWidth * 0.16f
                drawBar(first.getOrNull(i)?.minor ?: 0L, max, chartHeight, left, barWidth, colors.income)
                drawBar(second.getOrNull(i)?.minor ?: 0L, max, chartHeight, left + barWidth + 4.dp.toPx(), barWidth, colors.expense)
            }
            drawLabels(measurer, labelStyle, labels, size.width, size.height)
        }
    }
}

private fun DrawScope.drawBar(value: Long, max: Long, chartHeight: Float, left: Float, width: Float, color: Color) {
    if (value <= 0L) return
    val height = maxOf(2.dp.toPx(), chartHeight * (value.toFloat() / max.toFloat()))
    drawRect(color, topLeft = Offset(left, chartHeight - height), size = Size(width, height))
}

private fun DrawScope.drawLabels(
    measurer: TextMeasurer,
    style: TextStyle,
    labels: List<String>,
    width: Float,
    height: Float,
) {
    if (labels.isEmpty()) return
    val group = width / labels.size
    labels.forEachIndexed { i, label ->
        val result = measurer.measure(label, style)
        drawText(result, topLeft = Offset(i * group + (group - result.size.width) / 2f, height - result.size.height))
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.width(10.dp).height(10.dp)) { drawRect(color) }
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

/** Donat pengeluaran per kategori. Irisan kecil digabung oleh pemanggil. */
@Composable
fun DonutChart(
    slices: List<Pair<String, Money>>,
    colors: List<Color>,
    centerLabel: String,
    modifier: Modifier = Modifier,
) {
    val total = slices.sumOf { it.second.minor }
    val description = if (total <= 0L) {
        "Belum ada pengeluaran."
    } else {
        "Pengeluaran per kategori. " + slices.joinToString(". ") { (name, money) ->
            "$name ${money.formatRupiah()} (${(money.minor * 100 / total)} persen)"
        }
    }
    Row(modifier.fillMaxWidth().semantics { contentDescription = description }, verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.width(140.dp).height(140.dp)) {
            val stroke = 26.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val track = Color.Gray.copy(alpha = 0.15f)
            drawArc(track, startAngle = 0f, sweepAngle = 360f, useCenter = false, topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke))
            if (total > 0L) {
                var start = -90f
                slices.forEachIndexed { i, (_, money) ->
                    val sweep = 360f * money.minor / total
                    drawArc(
                        color = colors[i % colors.size],
                        startAngle = start,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(stroke),
                    )
                    start += sweep
                }
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(centerLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            slices.forEachIndexed { i, (name, money) ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                    Canvas(Modifier.width(10.dp).height(10.dp)) { drawRect(colors[i % colors.size]) }
                    Spacer(Modifier.width(6.dp))
                    Text(name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, maxLines = 1)
                    Text(money.formatRupiah(), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
