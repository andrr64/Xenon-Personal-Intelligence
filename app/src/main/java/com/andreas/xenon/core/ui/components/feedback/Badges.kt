package com.andreas.xenon.core.ui.components.feedback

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import com.andreas.xenon.core.ui.components.finance.toComposeColor
import com.andreas.xenon.core.ui.icons.IconCatalog
import com.andreas.xenon.core.ui.theme.BadgeSize
import com.andreas.xenon.core.ui.theme.LocalPastelTones
import com.andreas.xenon.core.ui.theme.cardSurface
import com.andreas.xenon.core.ui.theme.isLight
import com.andreas.xenon.core.ui.theme.shape
import com.andreas.xenon.domain.model.WalletType

/**
 * Pasangan warna (latar, isi) untuk lencana ikon dan badge, diturunkan dari `MaterialTheme.colorScheme` dan [LocalPastelTones].
 */
enum class Tone { Lavender, Sky, Mint, Peach, Rose, Butter, Neutral }

@Composable
fun Tone.container(): Color {
    val scheme = MaterialTheme.colorScheme
    val pastels = LocalPastelTones.current
    return when (this) {
        Tone.Lavender -> scheme.primaryContainer
        Tone.Sky -> scheme.tertiaryContainer
        Tone.Mint -> scheme.secondaryContainer
        Tone.Peach -> pastels.peachContainer
        Tone.Butter -> pastels.butterContainer
        Tone.Rose -> scheme.errorContainer
        Tone.Neutral -> scheme.surfaceContainerHigh
    }
}

/**
 * Latar kartu bernada halus untuk [AppCard], [MetricTile], dsb., diturunkan dari `MaterialTheme.colorScheme` dan [LocalPastelTones].
 */
@Composable
fun Tone.cardContainer(): Color = with(MaterialTheme.colorScheme) {
    if (this@cardContainer == Tone.Neutral) {
        cardSurface
    } else {
        lerp(cardSurface, container(), if (isLight) 0.72f else 0.58f)
    }
}

@Composable
fun Tone.onContainer(): Color {
    val scheme = MaterialTheme.colorScheme
    val pastels = LocalPastelTones.current
    return when (this) {
        Tone.Lavender -> scheme.onPrimaryContainer
        Tone.Sky -> scheme.onTertiaryContainer
        Tone.Mint -> scheme.onSecondaryContainer
        Tone.Peach -> pastels.onPeachContainer
        Tone.Butter -> pastels.onButterContainer
        Tone.Rose -> scheme.onErrorContainer
        Tone.Neutral -> scheme.onSurfaceVariant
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
    IconBadge(icon, tint.copy(alpha = 0.24f), foreground, modifier, size)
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
