package com.andreas.smartmoney.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.style.TextAlign
import com.andreas.smartmoney.core.ui.theme.ledgerHead
import com.andreas.smartmoney.core.ui.theme.onLedgerHead
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.money.formatRupiah
import com.andreas.smartmoney.core.ui.theme.BalanceAmountStyle
import com.andreas.smartmoney.core.ui.theme.LocalMoneyColors
import com.andreas.smartmoney.core.ui.theme.Spacing

/**
 * Kartu besar bergaya pernyataan rekening untuk satu hal yang paling penting di layar (saldo): latar putih,
 * sudut paling besar. Kepala navy dibuat oleh [BalanceHero]; komponen ini hanya badan kartunya.
 */
@Composable
fun HeroCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest),
        content = content,
    )
}

/**
 * Kartu saldo bergaya pernyataan rekening: kepala navy berisi ikon dan judul, lalu satu angka besar di badan putih.
 * [footer] opsional untuk keterangan tambahan (mis. [FlowTiles] dengan `onHero = true`).
 */
@Composable
fun BalanceHero(
    title: String,
    amount: Money,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.AccountBalanceWallet,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    HeroCard(modifier) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(scheme.ledgerHead)
                .padding(horizontal = Spacing.xl, vertical = Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Icon(icon, contentDescription = null, tint = scheme.onLedgerHead, modifier = Modifier.size(18.dp))
            Text(
                title,
                style = MaterialTheme.typography.labelLarge,
                color = scheme.onLedgerHead,
            )
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.xl, vertical = Spacing.lg)) {
            // Angka sangat panjang (ratusan miliar ke atas) mengecil agar tidak terpotong.
            val long = amount.formatRupiah().length > 16
            AmountText(
                money = amount,
                style = if (long) BalanceAmountStyle.copy(fontSize = 28.sp, lineHeight = 36.sp) else BalanceAmountStyle,
                color = scheme.onSurface,
                fontWeight = null,
            )
            footer?.invoke(this)
        }
    }
}

/** Kartu saldo dengan baris pemasukan dan pengeluaran di bawah angka saldo. Dipakai di Wallets dan detail wallet. */
@Composable
fun BalanceSummary(
    title: String,
    amount: Money,
    incomeLabel: String,
    income: Money,
    expenseLabel: String,
    expense: Money,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.AccountBalanceWallet,
) {
    BalanceHero(title, amount, modifier, icon) {
        FlowTiles(incomeLabel, income, expenseLabel, expense, Modifier.padding(top = Spacing.md), onHero = true)
    }
}

/**
 * Arus kas sebagai baris mutasi: badge label (mint untuk pemasukan, mawar untuk pengeluaran) di kiri,
 * nominal bertanda di kanan, dipisah garis putus-putus seperti lembar rekening.
 * [onHero] = berada tepat di bawah angka saldo, jadi baris pertama juga diberi garis di atasnya.
 */
@Composable
fun FlowTiles(
    incomeLabel: String,
    income: Money,
    expenseLabel: String,
    expense: Money,
    modifier: Modifier = Modifier,
    onHero: Boolean = false,
) {
    val money = LocalMoneyColors.current
    Column(modifier.fillMaxWidth()) {
        FlowLine(incomeLabel, "+ " + income.formatRupiah(), Tone.Mint, money.income, divider = onHero)
        FlowLine(expenseLabel, "− " + expense.formatRupiah(), Tone.Rose, money.expense, divider = true)
    }
}

@Composable
private fun FlowLine(label: String, value: String, tone: Tone, valueColor: Color, divider: Boolean) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (divider) Modifier.dashedTopLine(MaterialTheme.colorScheme.outlineVariant) else Modifier)
            .padding(vertical = Spacing.sm + Spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        StatusPill(label, tone = tone)
        Text(
            value,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            color = valueColor,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End,
        )
    }
}

/** Garis putus-putus tipis di tepi atas, untuk baris bergaya lembar rekening. Path dibuat sekali per ukuran. */
fun Modifier.dashedTopLine(color: Color): Modifier = drawWithCache {
    val stroke = 1.dp.toPx()
    val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
    onDrawBehind {
        drawLine(color, Offset(0f, stroke / 2), Offset(size.width, stroke / 2), strokeWidth = stroke, pathEffect = dash)
    }
}
