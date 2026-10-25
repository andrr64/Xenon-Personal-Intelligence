package com.andreas.smartmoney.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.money.formatCompact
import com.andreas.smartmoney.core.money.formatRupiah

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
        stringResource(R.string.ui_donut_empty_desc)
    } else {
        stringResource(R.string.ui_donut_desc) + " " + slices.map { (name, money) ->
            stringResource(R.string.ui_donut_slice_desc, name, money.formatRupiah(), money.minor * 100 / total)
        }.joinToString(". ")
    }
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    Row(
        modifier.fillMaxWidth().semantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(132.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(132.dp)) {
                val stroke = 16.dp.toPx()
                val inset = stroke / 2f
                val arcSize = Size(size.width - stroke, size.height - stroke)
                drawArc(track, startAngle = 0f, sweepAngle = 360f, useCenter = false, topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke))
                if (total > 0L) {
                    // Celah kecil antar irisan agar batas terbaca tanpa bergantung pada warna.
                    val gapDegrees = if (slices.size > 1) 2.5f else 0f
                    var start = -90f
                    slices.forEachIndexed { i, (_, money) ->
                        val sweep = 360f * money.minor / total
                        drawArc(
                            color = colors[i % colors.size],
                            startAngle = start + gapDegrees / 2f,
                            sweepAngle = maxOf(0.5f, sweep - gapDegrees),
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(stroke, cap = StrokeCap.Butt),
                        )
                        start += sweep
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(centerLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(Money(total).formatCompact(), style = MaterialTheme.typography.titleLarge)
            }
        }
        Spacer(Modifier.width(20.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            slices.forEachIndexed { i, (name, money) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Canvas(Modifier.size(10.dp)) { drawCircle(colors[i % colors.size]) }
                    Spacer(Modifier.width(8.dp))
                    Text(name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    val percent = if (total > 0L) (money.minor * 100 / total).toInt() else 0
                    BadgeRow {
                        StatusPill(money.formatCompact())
                        StatusPill("$percent%", tone = Tone.Lavender)
                    }
                }
            }
        }
    }
}
