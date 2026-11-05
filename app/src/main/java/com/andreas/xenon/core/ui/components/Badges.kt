package com.andreas.xenon.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import com.andreas.xenon.core.icons.IconCatalog
import com.andreas.xenon.core.ui.theme.BadgeSize
import com.andreas.xenon.core.ui.theme.isLight
import com.andreas.xenon.core.ui.theme.shape
import com.andreas.xenon.domain.model.WalletType

/**
 * Pasangan warna (latar, isi) untuk lencana ikon dan badge.
 * Multi-Pastel Colorful Soft di Light Mode dan tinta halus redup di Dark Mode.
 */
enum class Tone { Lavender, Sky, Mint, Peach, Rose, Butter, Neutral }

@Composable
fun Tone.container(): Color = with(MaterialTheme.colorScheme) {
    when (this@container) {
        Tone.Lavender -> if (isLight) Color(0xFFE6DEFF) else Color(0xFF232038)
        Tone.Sky -> if (isLight) primaryContainer else Color(0xFF162947)
        Tone.Mint -> secondaryContainer
        Tone.Peach -> tertiaryContainer
        Tone.Rose -> errorContainer
        Tone.Butter -> if (isLight) Color(0xFFFFF2C2) else Color(0xFF332B12)
        Tone.Neutral -> surfaceContainerHigh
    }
}

/**
 * Latar kartu bernada lembut (Tint tipis) untuk [AppCard], [MetricTile], [NavTile], dsb.
 * Mode terang: warna pastel sangat lembut agar teks di atasnya tetap berpenampilan kontras tinggi.
 * Mode gelap: semburat warna gelap halus di atas permukaan OLED.
 */
@Composable
fun Tone.cardContainer(): Color = with(MaterialTheme.colorScheme) {
    if (isLight) {
        when (this@cardContainer) {
            Tone.Mint -> Color(0xFFE6F7ED)
            Tone.Rose -> Color(0xFFFDE8EC)
            Tone.Peach -> Color(0xFFFDF0E4)
            Tone.Sky -> Color(0xFFEBF2FF)
            Tone.Butter -> Color(0xFFFFF7DB)
            Tone.Lavender -> Color(0xFFF1ECFE)
            Tone.Neutral -> surfaceContainerLow
        }
    } else {
        when (this@cardContainer) {
            Tone.Mint -> Color(0xFF13221B)
            Tone.Rose -> Color(0xFF241519)
            Tone.Peach -> Color(0xFF241A13)
            Tone.Sky -> Color(0xFF141C2A)
            Tone.Butter -> Color(0xFF241E10)
            Tone.Lavender -> Color(0xFF1D172A)
            Tone.Neutral -> surfaceContainerLowest
        }
    }
}

@Composable
fun Tone.onContainer(): Color = with(MaterialTheme.colorScheme) {
    when (this@onContainer) {
        Tone.Lavender -> if (isLight) Color(0xFF2E1A6E) else Color(0xFFD3C4FF)
        Tone.Sky -> if (isLight) onPrimaryContainer else Color(0xFFA8C7FA)
        Tone.Mint -> onSecondaryContainer
        Tone.Peach -> onTertiaryContainer
        Tone.Rose -> onErrorContainer
        Tone.Butter -> if (isLight) Color(0xFF523C00) else Color(0xFFF7DF8B)
        Tone.Neutral -> onSurfaceVariant
    }
}

/**
 * Satu-satunya cara menampilkan ikon berlatar di aplikasi: squircle dengan ukuran dari [BadgeSize].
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
    TintedBadge(type?.icon() ?: Icons.Rounded.AccountBalanceWallet, colorHex, modifier, size, fallback = Tone.Neutral)
}

/** Lencana transfer antar wallet: selalu warna aksen utama Sky agar tidak tertukar dengan kategori. */
@Composable
fun TransferAvatar(modifier: Modifier = Modifier, size: BadgeSize = BadgeSize.Medium) {
    IconBadge(Icons.Rounded.SwapHoriz, Tone.Sky, modifier, size)
}
