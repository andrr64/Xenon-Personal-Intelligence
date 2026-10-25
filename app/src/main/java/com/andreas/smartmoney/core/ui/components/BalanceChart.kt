package com.andreas.smartmoney.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.money.formatRupiah
import com.andreas.smartmoney.core.ui.theme.LocalMoneyColors

/**
 * Batang saldo per bulan dengan garis nol di tengah. Nilai negatif turun ke bawah garis dengan warna pengeluaran,
 * jadi berbeda dari [BarChart] yang hanya menggambar nilai positif. Skalanya simetris agar tinggi bisa dibandingkan.
 */
@Composable
fun BalanceChart(
    labels: List<String>,
    values: List<Money>,
    modifier: Modifier = Modifier,
    height: androidx.compose.ui.unit.Dp = 180.dp,
) {
    val colors = LocalMoneyColors.current
    val maxAbs = values.maxOfOrNull { kotlin.math.abs(it.minor) } ?: 0L
    val description = buildString {
        append(stringResource(R.string.future_chart_description)).append(' ')
        labels.forEachIndexed { i, label ->
            append(stringResource(R.string.future_chart_item, label, (values.getOrNull(i) ?: Money.ZERO).formatRupiah()))
            append(' ')
        }
    }
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Canvas(modifier.fillMaxWidth().height(height).semantics { contentDescription = description }) {
        if (labels.isEmpty()) return@Canvas
        val labelHeight = 22.dp.toPx()
        val chartHeight = size.height - labelHeight
        val zeroY = chartHeight / 2f
        drawLine(gridColor, Offset(0f, zeroY), Offset(size.width, zeroY), strokeWidth = 1.dp.toPx())
        if (maxAbs > 0L) {
            val half = zeroY
            val groupWidth = size.width / labels.size
            val barWidth = minOf(groupWidth * 0.5f, 18.dp.toPx())
            labels.indices.forEach { i ->
                val value = values.getOrNull(i)?.minor ?: 0L
                if (value != 0L) {
                    val left = i * groupWidth + (groupWidth - barWidth) / 2f
                    val length = maxOf(3.dp.toPx(), half * (kotlin.math.abs(value).toFloat() / maxAbs.toFloat()))
                    if (value > 0L) {
                        drawRoundRect(
                            color = colors.income,
                            topLeft = Offset(left, zeroY - length),
                            size = Size(barWidth, length),
                            cornerRadius = CornerRadius(5.dp.toPx()),
                        )
                    } else {
                        drawRoundRect(
                            color = colors.expense,
                            topLeft = Offset(left, zeroY),
                            size = Size(barWidth, length),
                            cornerRadius = CornerRadius(5.dp.toPx()),
                        )
                    }
                }
            }
        }
        drawLabels(measurer, labelStyle, labels, size.width, size.height)
    }
}
