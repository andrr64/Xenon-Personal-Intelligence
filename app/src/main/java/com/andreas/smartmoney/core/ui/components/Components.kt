package com.andreas.smartmoney.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.icons.IconCatalog
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.money.formatRupiah
import com.andreas.smartmoney.core.ui.labels.labelRes
import com.andreas.smartmoney.core.ui.theme.BadgeSize
import com.andreas.smartmoney.core.ui.theme.BalanceAmountStyle
import com.andreas.smartmoney.core.ui.theme.LocalMoneyColors
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.core.ui.theme.isLight
import com.andreas.smartmoney.core.ui.theme.shape
import com.andreas.smartmoney.domain.model.TxType
import com.andreas.smartmoney.domain.model.WalletType

/* ---------- Nominal ---------- */

/** Nominal dengan tanda dan warna sesuai jenis. Angka tabular agar kolom nominal rata. */
@Composable
fun AmountText(
    money: Money,
    modifier: Modifier = Modifier,
    type: TxType? = null,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = FontWeight.SemiBold,
) {
    val colors = LocalMoneyColors.current
    val (prefix, typeColor) = when (type) {
        TxType.INCOME -> "+ " to colors.income
        TxType.EXPENSE -> "− " to colors.expense
        TxType.TRANSFER -> "" to MaterialTheme.colorScheme.onSurface
        null -> "" to MaterialTheme.colorScheme.onSurface
    }
    // Dengan jenis, tanda +/− ditampilkan sebagai awalan; tanpa jenis (saldo), tanda minus asli dipertahankan.
    val text = if (type != null) prefix + money.formatRupiah().removePrefix("-") else money.formatRupiah().replaceFirst("-", "−")
    val typeLabel = type?.let { stringResource(it.labelRes()) } ?: stringResource(R.string.ui_money_fallback)
    val description = typeLabel + " " + money.formatRupiah()
    Text(
        text = text,
        modifier = modifier.semantics {
            contentDescription = description
        },
        style = style,
        color = if (color == Color.Unspecified) typeColor else color,
        fontWeight = fontWeight,
        maxLines = 1,
    )
}

fun String.toComposeColor(): Color? = runCatching { Color(this.toColorInt()) }.getOrNull()

/* ---------- Ikon ---------- */

/**
 * Pasangan warna pastel (latar, isi) untuk lencana ikon dan badge; dipakai berselang-seling agar layar tidak monoton.
 * [Lavender] memakai warna utama (kini biru navy muda); namanya dipertahankan supaya pemanggil tidak perlu berubah.
 */
enum class Tone { Lavender, Mint, Peach, Rose, Neutral }

@Composable
fun Tone.container(): Color = with(MaterialTheme.colorScheme) {
    when (this@container) {
        Tone.Lavender -> primaryContainer
        Tone.Mint -> secondaryContainer
        Tone.Peach -> tertiaryContainer
        Tone.Rose -> errorContainer
        Tone.Neutral -> surfaceContainerHigh
    }
}

@Composable
fun Tone.onContainer(): Color = with(MaterialTheme.colorScheme) {
    when (this@onContainer) {
        Tone.Lavender -> onPrimaryContainer
        Tone.Mint -> onSecondaryContainer
        Tone.Peach -> onTertiaryContainer
        Tone.Rose -> onErrorContainer
        Tone.Neutral -> onSurfaceVariant
    }
}

/**
 * Satu-satunya cara menampilkan ikon berlatar di aplikasi: kotak membulat dengan ukuran dari [BadgeSize].
 * Kategori, wallet, baris pengaturan, dialog, dan keadaan kosong semuanya memakai bentuk ini.
 */
@Composable
fun IconBadge(
    icon: ImageVector,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    size: BadgeSize = BadgeSize.Medium,
) {
    Box(
        modifier.size(size.box).background(container, size.shape()),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(size.icon))
    }
}

@Composable
fun IconBadge(icon: ImageVector, tone: Tone, modifier: Modifier = Modifier, size: BadgeSize = BadgeSize.Medium) {
    IconBadge(icon, tone.container(), tone.onContainer(), modifier, size)
}

/**
 * Lencana berwarna kustom (kategori/wallet): warna dipakai sebagai semburat pastel di latar dan warna ikon.
 * Tanpa warna kustom, memakai [fallback].
 */
@Composable
fun TintedBadge(
    icon: ImageVector,
    colorHex: String?,
    modifier: Modifier = Modifier,
    size: BadgeSize = BadgeSize.Medium,
    fallback: Tone = Tone.Mint,
) {
    val tint = colorHex?.toComposeColor()
    if (tint == null) {
        IconBadge(icon, fallback, modifier, size)
        return
    }
    val light = MaterialTheme.colorScheme.isLight
    // Di mode gelap warna gelap dicerahkan agar ikon tetap terbaca di atas semburat.
    val foreground = if (light) tint else lerp(tint, Color.White, 0.4f)
    IconBadge(icon, tint.copy(alpha = if (light) 0.16f else 0.24f), foreground, modifier, size)
}

/** Lencana kategori. Kunci ikon tak dikenal memakai ikon generik. */
@Composable
fun CategoryAvatar(iconKey: String?, colorHex: String?, modifier: Modifier = Modifier, size: BadgeSize = BadgeSize.Medium) {
    TintedBadge(IconCatalog.iconFor(iconKey), colorHex, modifier, size)
}

/** Ikon wallet menurut jenisnya, supaya tunai, rekening, dan e-wallet bisa dibedakan sekilas. */
fun WalletType.icon(): ImageVector = when (this) {
    WalletType.CASH -> Icons.Rounded.Payments
    WalletType.BANK -> Icons.Rounded.AccountBalance
    WalletType.EWALLET -> Icons.Rounded.PhoneAndroid
    WalletType.SAVINGS -> Icons.Rounded.Savings
    WalletType.OTHER -> Icons.Rounded.AccountBalanceWallet
}

@Composable
fun WalletAvatar(type: WalletType?, colorHex: String?, modifier: Modifier = Modifier, size: BadgeSize = BadgeSize.Medium) {
    TintedBadge(type?.icon() ?: Icons.Rounded.AccountBalanceWallet, colorHex, modifier, size, fallback = Tone.Lavender)
}

/** Lencana transfer antar wallet: selalu warna utama (navy) agar tidak tertukar dengan kategori. */
@Composable
fun TransferAvatar(modifier: Modifier = Modifier, size: BadgeSize = BadgeSize.Medium) {
    IconBadge(Icons.Rounded.SwapHoriz, Tone.Lavender, modifier, size)
}

/* ---------- Kartu saldo ---------- */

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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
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
            maxLines = 1,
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

/* ---------- Teks dan tata letak ---------- */

/** Judul bagian, kecil dan redup. Pemanggil menambah padding horizontal ([Spacing.textGutter]) bila perlu. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: (@Composable RowScope.() -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().padding(top = Spacing.xxl, bottom = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke(this)
    }
}

/** Judul layar untuk tab utama: besar, rata kiri, tanpa app bar. */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = Spacing.textGutter, end = Spacing.gutter, top = Spacing.md, bottom = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Column(Modifier.weight(1f)) {
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(title, style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        actions()
    }
}

@Composable
fun KeyValueRow(label: String, value: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(vertical = Spacing.xs + Spacing.xxs), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun LoadingBox(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

/**
 * Baris yang bisa digeser ke kiri untuk menghapus. Pemanggil menampilkan "Urungkan" setelahnya.
 * Aksi hapus juga tersedia sebagai aksi aksesibilitas.
 */
@Composable
fun SwipeToDeleteRow(
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    background: Color = MaterialTheme.colorScheme.background,
    content: @Composable () -> Unit,
) {
    val deleteLabel = stringResource(R.string.ui_swipe_delete_action)
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onDelete()
                true
            } else {
                false
            }
        },
    )
    SwipeToDismissBox(
        state = state,
        modifier = modifier.semantics {
            customActions = listOf(CustomAccessibilityAction(deleteLabel) { onDelete(); true })
        },
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.errorContainer).padding(end = Spacing.xxl),
                contentAlignment = Alignment.CenterEnd,
            ) {
                IconBadge(Icons.Rounded.Delete, MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.onError, size = BadgeSize.Small)
            }
        },
        content = { Box(Modifier.background(background)) { content() } },
    )
}

/** Pemilih tahun berbentuk pil kecil dengan menu. */
@Composable
fun YearPicker(years: List<Int>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        PillChip(
            label = selected.toString(),
            selected = true,
            onClick = { expanded = true },
            trailingIcon = Icons.Rounded.ExpandMore,
            contentDescription = stringResource(R.string.ui_year_picker_desc, selected),
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = MaterialTheme.shapes.medium,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        ) {
            years.ifEmpty { listOf(selected) }.forEach { year ->
                DropdownMenuItem(
                    text = {
                        Text(
                            year.toString(),
                            fontWeight = if (year == selected) FontWeight.SemiBold else null,
                            color = if (year == selected) MaterialTheme.colorScheme.primary else Color.Unspecified,
                        )
                    },
                    onClick = {
                        onSelect(year)
                        expanded = false
                    },
                )
            }
        }
    }
}

/** Titik bulat kecil, mis. penanda status. */
@Composable
fun Dot(color: Color, modifier: Modifier = Modifier) {
    Box(modifier.size(8.dp).background(color, CircleShape))
}
