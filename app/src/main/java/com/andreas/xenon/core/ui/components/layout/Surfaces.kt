package com.andreas.xenon.core.ui.components.layout

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.ui.theme.BadgeSize
import com.andreas.xenon.core.ui.theme.LocalMoneyColors
import com.andreas.xenon.core.ui.theme.PillShape
import com.andreas.xenon.core.ui.theme.Sizes
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.theme.cardSurface
import com.andreas.xenon.domain.model.TxType
import com.andreas.xenon.core.ui.components.feedback.IconBadge
import com.andreas.xenon.core.ui.components.feedback.Tone
import com.andreas.xenon.core.ui.components.feedback.cardContainer
import com.andreas.xenon.core.ui.components.feedback.container
import com.andreas.xenon.core.ui.components.feedback.icon
import com.andreas.xenon.core.ui.components.feedback.onContainer
import com.andreas.xenon.core.ui.components.finance.AmountText
import com.andreas.xenon.core.ui.components.finance.BALANCE_MASK
import com.andreas.xenon.core.ui.components.finance.Dot
import com.andreas.xenon.core.ui.components.finance.LocalBalanceVisibility

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(Spacing.cardPadding),
    spacing: Dp = Spacing.lg,
    tone: Tone? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.large
    val color = tone?.cardContainer() ?: scheme.cardSurface
    val border = BorderStroke(Sizes.borderThin, scheme.outlineVariant.copy(alpha = 0.7f))
    val inner: @Composable () -> Unit = {
        Column(Modifier.padding(contentPadding), verticalArrangement = Arrangement.spacedBy(spacing), content = content)
    }
    if (onClick != null) {
        Surface(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = shape, color = color, border = border, content = inner)
    } else {
        Surface(modifier = modifier.fillMaxWidth(), shape = shape, color = color, border = border, content = inner)
    }
}

/**
 * Wadah baris daftar: transparan dengan jarak vertikal halus antar baris.
 */
@Composable
fun ListCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
        content = content,
    )
}

/** Garis pemisah tipis antar baris daftar. */
@Composable
fun ListDivider(modifier: Modifier = Modifier, inset: Boolean = true) {
    HorizontalDivider(
        modifier = modifier.padding(start = if (inset) Spacing.xxxl + Spacing.xxl else 0.dp),
        thickness = Sizes.borderThin,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
    )
}

@Composable
fun SectionCard(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    tone: Tone = Tone.Lavender,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = scheme.cardSurface,
        border = BorderStroke(Sizes.borderThin, scheme.outlineVariant.copy(alpha = 0.7f)),
    ) {
        Column {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(
                        start = Spacing.xl,
                        end = Spacing.xl,
                        top = Spacing.lg,
                        bottom = if (content != null) Spacing.md else Spacing.lg,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                if (icon != null) IconBadge(icon, tone, size = if (content != null) BadgeSize.Small else BadgeSize.Medium)
                Column(Modifier.weight(1f)) {
                    Text(
                        title,
                        style = if (icon != null) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
                        color = if (icon != null) scheme.onSurface else scheme.onSurfaceVariant,
                    )
                    subtitle?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                }
                trailing?.invoke(this)
            }
            if (content != null) {
                HorizontalDivider(
                    thickness = Sizes.borderThin,
                    color = scheme.outlineVariant.copy(alpha = 0.45f),
                )
                Column(
                    Modifier.padding(
                        start = Spacing.cardPadding,
                        end = Spacing.cardPadding,
                        top = Spacing.lg,
                        bottom = Spacing.cardPadding,
                    ),
                    verticalArrangement = Arrangement.spacedBy(Spacing.lg),
                    content = content,
                )
            }
        }
    }
}

@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    role: Role? = null,
    titleColor: Color = Color.Unspecified,
    subtitleContent: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .then(if (onClick != null) Modifier.clickable(enabled = enabled, role = role, onClick = onClick) else Modifier)
            .heightIn(min = Sizes.listRowMin)
            .padding(horizontal = Spacing.sm, vertical = Spacing.sm + Spacing.xxs)
            .then(if (enabled) Modifier else Modifier.alpha(0.5f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md + Spacing.xxs),
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = titleColor,
            )
            when {
                subtitleContent != null -> subtitleContent()
                subtitle != null -> Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        trailing?.invoke(this)
    }
}

/**
 * Penanda "buka detail": lingkaran pastel dengan panah kanan di tengahnya. Dipakai di setiap baris yang membuka layar
 * lain, supaya semua kartu detail memakai tanda yang sama.
 */
@Composable
fun Chevron() {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(CHEVRON_SIZE)
            .clip(CircleShape)
            .background(scheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(CHEVRON_ICON_SIZE),
        )
    }
}

private val CHEVRON_SIZE = 28.dp
private val CHEVRON_ICON_SIZE = 18.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BadgeRow(modifier: Modifier = Modifier, content: @Composable FlowRowScope.() -> Unit) {
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs + Spacing.xxs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        content = content,
    )
}

/**
 * Deretan badge dalam satu baris yang tidak membungkus. Badge yang tidak muat bisa digulir mendatar, jadi tinggi baris
 * tetap sama. Pakai untuk daftar yang badgenya banyak, misalnya rincian per bulan.
 */
@Composable
fun BadgeScrollRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs + Spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
fun StatusPill(text: String, modifier: Modifier = Modifier, tone: Tone = Tone.Neutral, dot: Boolean = false) {
    Row(
        modifier
            .background(tone.container(), PillShape)
            .padding(horizontal = Spacing.sm + Spacing.xs, vertical = Spacing.xxs + 1.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs + Spacing.xxs),
    ) {
        if (dot) Dot(tone.onContainer())
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = tone.onContainer(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun MetricTile(
    label: String,
    amount: Money,
    type: TxType,
    modifier: Modifier = Modifier,
    isWithPositiveNegatif: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val money = LocalMoneyColors.current
    val isIncome = type == TxType.INCOME
    val tone = if (isIncome) Tone.Mint else Tone.Rose
    val icon = if (isIncome) Icons.Rounded.Add else Icons.Rounded.Remove
    val iconTint = if (isIncome) money.income else money.expense
    val shape = MaterialTheme.shapes.large

    val isBalanceHidden = LocalBalanceVisibility.current?.hidden == true

    Row(
        modifier
            .clip(shape)
            .background(tone.cardContainer(), shape)
            .border(
                Sizes.borderThin,
                scheme.outlineVariant.copy(alpha = 0.65f),
                shape,
            )
            .padding(
                horizontal = Spacing.md,
                vertical = Spacing.lg,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        IconBadge(
            icon = icon,
            container = tone.container(),
            content = iconTint,
            size = BadgeSize.Small,
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            if (isBalanceHidden) {
                val sign = if (isWithPositiveNegatif) {
                    if (isIncome) "+ " else "− "
                } else {
                    ""
                }

                Text(
                    text = "${sign}Rp $BALANCE_MASK",
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                    maxLines = 1,
                )
            } else {
                AmountText(
                    amount,
                    type = type,
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                    showSign = isWithPositiveNegatif,
                )
            }
        }
    }
}
/** Baris pratinjau di atas editor entitas (kategori/dompet): avatar besar dengan nama dan subjudul. */
@Composable
fun PreviewHeaderRow(
    title: String,
    subtitle: String,
    titleColor: Color = Color.Unspecified,
    avatar: @Composable () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md + Spacing.xxs),
    ) {
        avatar()
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium, color = titleColor)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
