package com.andreas.xenon.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import com.andreas.xenon.core.ui.theme.heroAmbientAuraBrush
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.andreas.xenon.R
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.money.formatRupiah
import com.andreas.xenon.core.ui.theme.BalanceAmountStyle
import com.andreas.xenon.core.ui.theme.LocalMoneyColors
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.theme.heroBrush
import com.andreas.xenon.core.ui.theme.isLight
import com.andreas.xenon.core.ui.theme.onLedgerHead

/**
 * Kartu besar untuk satu hal yang paling penting di layar (saldo):
 * sudut 24 dp, aksen frosted glass, dan pendaran ambient aura blur khas Spotify di belakang kartu.
 */
@Composable
fun HeroCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        // Pendaran ambient aura blur khas Spotify di belakang kartu
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(horizontal = Spacing.sm, vertical = Spacing.xs)
                .background(scheme.heroAmbientAuraBrush, MaterialTheme.shapes.extraLarge)
                .blur(radius = 28.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded),
        )
        // Badan kartu beraksen frosted glass
        val border = if (scheme.isLight) {
            null
        } else {
            BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.7f))
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.extraLarge)
                .background(scheme.surfaceContainerLowest.copy(alpha = if (scheme.isLight) 0.95f else 0.88f))
                .then(if (border != null) Modifier.border(border, MaterialTheme.shapes.extraLarge) else Modifier),
            content = content,
        )
    }
}

/**
 * Kartu saldo bergaya Google Play / Gemini: banner bergradien pastel lembut (Light) / indigo gelap (Dark),
 * dengan ikon dan judul serta satu angka saldo besar.
 * [footer] opsional untuk keterangan tambahan (mis. [FlowTiles]).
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
        Column(
            Modifier
                .fillMaxWidth()
                .background(scheme.heroBrush)
                .padding(horizontal = Spacing.xl, vertical = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            val visibility = LocalBalanceVisibility.current
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Icon(icon, contentDescription = null, tint = scheme.onLedgerHead, modifier = Modifier.size(18.dp))
                Text(
                    title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onLedgerHead,
                )
            }
            // Ikon mata ada di baris nominal, sejajar vertikal dengan angka saldo. Angka yang panjang diperkecil bertahap
            // supaya tidak terpotong dan mata tetap di sebelah angka, bukan terdorong ke tepi.
            val length = amount.formatRupiah().length
            val amountStyle = when {
                length > 20 -> BalanceAmountStyle.copy(fontSize = 22.sp, lineHeight = 28.sp)
                length > 16 -> BalanceAmountStyle.copy(fontSize = 28.sp, lineHeight = 36.sp)
                else -> BalanceAmountStyle
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                AmountText(
                    money = amount,
                    modifier = Modifier.weight(1f, fill = false),
                    style = amountStyle,
                    color = scheme.onLedgerHead,
                    fontWeight = null,
                )
                if (visibility != null) {
                    ActionIcon(
                        icon = if (visibility.hidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = stringResource(
                            if (visibility.hidden) R.string.balance_show else R.string.balance_hide,
                        ),
                        onClick = visibility.onToggle,
                        tint = scheme.onLedgerHead,
                    )
                }
            }
        }
        if (footer != null) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(scheme.surfaceContainerLowest)
                    .padding(horizontal = Spacing.xl, vertical = Spacing.md),
                content = footer,
            )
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
        FlowTiles(incomeLabel, income, expenseLabel, expense, onHero = false)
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
    val hidden = LocalBalanceVisibility.current?.hidden == true
    Column(modifier.fillMaxWidth()) {
        val incomeText = if (hidden) "+ $BALANCE_MASK" else "+ " + income.formatRupiah()
        val expenseText = if (hidden) "− $BALANCE_MASK" else "− " + expense.formatRupiah()
        FlowLine(incomeLabel, incomeText, Tone.Mint, money.income, divider = onHero)
        FlowLine(expenseLabel, expenseText, Tone.Rose, money.expense, divider = true)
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
