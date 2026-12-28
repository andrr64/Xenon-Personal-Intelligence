package com.andreas.xenon.core.ui.components.chart

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.andreas.xenon.R
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.money.formatCompact
import com.andreas.xenon.core.money.formatRupiah
import com.andreas.xenon.core.money.percentOf
import com.andreas.xenon.core.ui.icons.XenonIcons
import com.andreas.xenon.core.ui.theme.AmountTitleStyle
import com.andreas.xenon.core.ui.theme.BadgeSize
import com.andreas.xenon.core.ui.theme.LocalMoneyColors
import com.andreas.xenon.core.ui.theme.Sizes
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.components.feedback.IconBadge
import com.andreas.xenon.core.ui.components.feedback.Tone
import com.andreas.xenon.core.ui.components.layout.StatusPill
import kotlin.random.Random

/** Keadaan kosong standar untuk seluruh grafik: ikon kustom besar di atas teks acak yang ramah. */
@Composable
fun ChartEmptyState(
    modifier: Modifier = Modifier,
    text: String? = null,
    icon: ImageVector = XenonIcons.Chart,
    tone: Tone = Tone.Lavender,
) {
    val resolvedText = if (text != null) {
        text
    } else {
        val messages = stringArrayResource(R.array.ui_chart_empty_messages)
        remember(messages.size) { messages[Random.nextInt(messages.size)] }
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.lg, vertical = Spacing.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        IconBadge(icon, tone, size = BadgeSize.XLarge)
        Text(
            text = resolvedText,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
    }
}

/** Batang berpasangan (pemasukan dan pengeluaran) per label. Canvas, tanpa pustaka grafik (ADR-006). */
@Composable
fun BarChart(
    labels: List<String>,
    first: List<Money>,
    second: List<Money>,
    firstLabel: String,
    secondLabel: String,
    modifier: Modifier = Modifier,
    height: Dp = Sizes.chartBar,
    selected: Int? = null,
    emptyText: String? = null,
) {
    val colors = LocalMoneyColors.current
    val max = remember(first, second) { (first + second).maxOfOrNull { it.minor } ?: 0L }
    if (labels.isEmpty() || max <= 0L) {
        ChartEmptyState(modifier = modifier, text = emptyText)
        return
    }
    val descPrefix = stringResource(R.string.ui_chart_bar_desc)
    val descItems = labels.mapIndexed { i, label ->
        stringResource(
            R.string.ui_chart_bar_item,
            label,
            firstLabel,
            first.getOrNull(i)?.formatRupiah() ?: "-",
            secondLabel,
            second.getOrNull(i)?.formatRupiah() ?: "-",
        )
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
    val density = LocalDensity.current
    val dashEffect = remember(density) {
        with(density) { PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())) }
    }

    Column(modifier.fillMaxWidth().semantics { contentDescription = description }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LegendDot(colors.income, firstLabel)
            Spacer(Modifier.width(Spacing.lg))
            LegendDot(colors.expense, secondLabel)
            Spacer(Modifier.weight(1f))
            if (max > 0L) {
                Text(
                    stringResource(R.string.ui_chart_max, Money(max).formatCompact()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Canvas(Modifier.fillMaxWidth().height(height).padding(top = Spacing.md)) {
            val labelHeight = 22.dp.toPx()
            val chartHeight = size.height - labelHeight
            // Garis dasar penuh dan garis puncak putus-putus sebagai skala.
            drawLine(gridColor, Offset(0f, chartHeight), Offset(size.width, chartHeight), strokeWidth = 1.dp.toPx())
            if (max > 0L) {
                drawLine(gridColor.copy(alpha = 0.7f), Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = 1.dp.toPx(), pathEffect = dashEffect)
            }
            if (max <= 0L) {
                drawLabels(measurer, labelStyle, labels, size.width, size.height)
                return@Canvas
            }
            val groupWidth = size.width / labels.size
            val barWidth = minOf(groupWidth * 0.3f, 14.dp.toPx())
            val gap = 2.dp.toPx()
            labels.indices.forEach { i ->
                val left = i * groupWidth + (groupWidth - barWidth * 2 - gap) / 2f
                // Periode terpilih tampil penuh; yang lain diredupkan agar pandangan tetap tertuju ke satu periode.
                val fade = if (selected == null || selected == i) 1f else 0.35f
                drawBar(first.getOrNull(i)?.minor ?: 0L, max, chartHeight, left, barWidth, colors.income.copy(alpha = fade))
                drawBar(second.getOrNull(i)?.minor ?: 0L, max, chartHeight, left + barWidth + gap, barWidth, colors.expense.copy(alpha = fade))
            }
            drawLabels(measurer, labelStyle, labels, size.width, size.height)
        }
    }
}

private fun DrawScope.drawBar(value: Long, max: Long, chartHeight: Float, left: Float, width: Float, color: Color) {
    if (value <= 0L) return
    val height = maxOf(3.dp.toPx(), chartHeight * (value.toFloat() / max.toFloat()))
    if (height >= 8.dp.toPx()) {
        val radius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
        drawRoundRect(
            color = color,
            topLeft = Offset(left, chartHeight - height),
            size = Size(width, height),
            cornerRadius = radius,
        )
    } else {
        drawRect(
            color = color,
            topLeft = Offset(left, chartHeight - height),
            size = Size(width, height),
        )
    }
}

internal fun DrawScope.drawLabels(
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
fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(Sizes.legendDotSmall)) { drawCircle(color) }
        Spacer(Modifier.width(Spacing.xs + Spacing.xxs))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Kolom kuartal: pasangan batang kecil dengan nominal ringkas di bawahnya.
 * Semua kolom memakai skala yang sama sehingga tinggi batang bisa dibandingkan.
 */
@Composable
fun QuarterColumns(
    income: List<Money>,
    expense: List<Money>,
    modifier: Modifier = Modifier,
    selected: Int? = null,
    emptyText: String? = null,
) {
    val hasData = remember(income, expense) { (income + expense).any { it.minor > 0L } }
    if (!hasData) {
        ChartEmptyState(modifier = modifier, text = emptyText)
        return
    }
    val labels = (0 until 4).map { stringResource(R.string.ui_quarter_short, it + 1) }
    val descItems = (0 until 4).map { i ->
        stringResource(
            R.string.ui_quarter_desc,
            i + 1,
            income.getOrNull(i)?.formatRupiah() ?: "-",
            expense.getOrNull(i)?.formatRupiah() ?: "-",
        )
    }
    val description = remember(descItems) { descItems.joinToString(". ") }
    PeriodColumns(
        labels = labels,
        income = income,
        expense = expense,
        description = description,
        selected = selected,
        columnSpacing = Spacing.xs,
        chartHeight = Sizes.chartSmall,
        barWidth = 14.dp,
        inactiveAlpha = 0.35f,
        modifier = modifier,
    )
}

/**
 * Kolom deret bulan (misal 3 bulan): pasangan batang dengan nominal ringkas di bawahnya.
 * Semua kolom memakai skala yang sama sehingga tinggi batang bisa dibandingkan.
 */
@Composable
fun MonthColumns(
    labels: List<String>,
    income: List<Money>,
    expense: List<Money>,
    modifier: Modifier = Modifier,
    selected: Int? = null,
    emptyText: String? = null,
) {
    val colors = LocalMoneyColors.current
    val max = remember(income, expense) { (income + expense).maxOfOrNull { it.minor } ?: 0L }
    if (labels.isEmpty() || max <= 0L) {
        ChartEmptyState(modifier = modifier, text = emptyText)
        return
    }
    val incomeWord = stringResource(R.string.common_income)
    val expenseWord = stringResource(R.string.common_expense)
    val descItems = labels.indices.map { i ->
        stringResource(
            R.string.ui_chart_bar_item,
            labels[i],
            incomeWord,
            income.getOrNull(i)?.formatRupiah() ?: "-",
            expenseWord,
            expense.getOrNull(i)?.formatRupiah() ?: "-",
        )
    }
    val description = remember(descItems) { descItems.joinToString(". ") }

    Column(modifier.fillMaxWidth().semantics { contentDescription = description }) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LegendDot(colors.income, incomeWord)
            Spacer(Modifier.width(Spacing.lg))
            LegendDot(colors.expense, expenseWord)
            Spacer(Modifier.weight(1f))
            if (max > 0L) {
                Text(
                    stringResource(R.string.ui_chart_max, Money(max).formatCompact()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        PeriodColumns(
            labels = labels,
            income = income,
            expense = expense,
            description = null,
            selected = selected,
            columnSpacing = Spacing.sm,
            chartHeight = Sizes.chartMedium,
            barWidth = Spacing.lg,
            inactiveAlpha = 0.45f,
        )
    }
}

@Composable
private fun PeriodColumns(
    labels: List<String>,
    income: List<Money>,
    expense: List<Money>,
    description: String?,
    selected: Int?,
    columnSpacing: Dp,
    chartHeight: Dp,
    barWidth: Dp,
    inactiveAlpha: Float,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMoneyColors.current
    val max = remember(income, expense) { (income + expense).maxOfOrNull { it.minor } ?: 0L }
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val semanticsModifier = if (description != null) {
        modifier.fillMaxWidth().semantics { contentDescription = description }
    } else {
        modifier.fillMaxWidth()
    }
    Row(semanticsModifier, horizontalArrangement = Arrangement.spacedBy(columnSpacing)) {
        labels.indices.forEach { i ->
            val inc = income.getOrNull(i) ?: Money.ZERO
            val exp = expense.getOrNull(i) ?: Money.ZERO
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.fillMaxWidth().height(chartHeight)) {
                    val base = size.height
                    drawLine(gridColor, Offset(0f, base), Offset(size.width, base), strokeWidth = 1.dp.toPx())
                    if (max > 0L) {
                        val barPx = barWidth.toPx()
                        val gap = 3.dp.toPx()
                        val left = (size.width - barPx * 2 - gap) / 2f
                        val fade = if (selected == null || selected == i) 1f else inactiveAlpha
                        drawBar(inc.minor, max, base, left, barPx, colors.income.copy(alpha = fade))
                        drawBar(exp.minor, max, base, left + barPx + gap, barPx, colors.expense.copy(alpha = fade))
                    }
                }
                Text(labels[i], style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = Spacing.xs + Spacing.xxs))
                Text(
                    "+ ${inc.formatCompact()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.income,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                )
                Text(
                    "− ${exp.formatCompact()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.expense,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                )
            }
        }
    }
}

/** Donat pengeluaran per kategori. Irisan kecil digabung oleh pemanggil. */
@Composable
fun DonutChart(
    slices: List<Pair<String, Money>>,
    colors: List<Color>,
    centerLabel: String,
    modifier: Modifier = Modifier,
    emptyText: String? = null,
) {
    val total = remember(slices) { Money(slices.sumOf { it.second.minor }) }
    if (slices.isEmpty() || total.minor <= 0L) {
        ChartEmptyState(modifier = modifier, text = emptyText)
        return
    }
    val emptyDesc = stringResource(R.string.ui_donut_empty_desc)
    val donutPrefix = stringResource(R.string.ui_donut_desc)
    val sliceItems = if (total.minor <= 0L) emptyList() else slices.map { (name, money) ->
        stringResource(R.string.ui_donut_slice_desc, name, money.formatRupiah(), money.percentOf(total))
    }
    val description = remember(total, emptyDesc, donutPrefix, sliceItems) {
        if (total.minor <= 0L) emptyDesc else donutPrefix + " " + sliceItems.joinToString(". ")
    }
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Column(
        modifier = modifier.fillMaxWidth().semantics { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Box(
            modifier = Modifier
                .padding(vertical = Spacing.xs)
                .size(Sizes.donutSize),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(Sizes.donutSize)) {
                val stroke = 18.dp.toPx()
                val inset = stroke / 2f
                val arcSize = Size(size.width - stroke, size.height - stroke)
                drawArc(track, startAngle = 0f, sweepAngle = 360f, useCenter = false, topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke))
                if (total.minor > 0L) {
                    // Celah kecil antar irisan agar batas terbaca tanpa bergantung pada warna.
                    val gapDegrees = if (slices.size > 1) 2.5f else 0f
                    var start = -90f
                    slices.forEachIndexed { i, (_, money) ->
                        val sweep = 360f * money.minor / total.minor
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
                Text(total.formatCompact(), style = AmountTitleStyle)
            }
        }
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            slices.forEachIndexed { i, (name, money) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Canvas(Modifier.size(Sizes.legendDotMedium)) { drawCircle(colors[i % colors.size]) }
                    Spacer(Modifier.width(Spacing.sm))
                    Text(
                        text = name,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(Spacing.sm))
                    val percent = money.percentOf(total)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    ) {
                        StatusPill(money.formatCompact())
                        StatusPill("$percent%", tone = Tone.Lavender)
                    }
                }
            }
        }
    }
}
