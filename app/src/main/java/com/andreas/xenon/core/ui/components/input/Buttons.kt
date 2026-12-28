package com.andreas.xenon.core.ui.components.input

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.andreas.xenon.R
import com.andreas.xenon.core.ui.theme.ControlShape
import com.andreas.xenon.core.ui.theme.Sizes
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.theme.isLight
import com.andreas.xenon.core.ui.components.feedback.icon

/**
 * Hierarki tombol. Satu layar idealnya hanya punya satu [Primary].
 * - [Primary]: aksi utama (Simpan, Buka, Lanjut).
 * - [Tonal]: aksi kedua yang tetap penting (Ubah PIN, Tes semua).
 * - [Outline]: alternatif netral (Pulihkan, Kata sandi sendiri).
 * - [Danger]: aksi merusak yang sudah dikonfirmasi (tombol di dialog hapus).
 * - [DangerSoft]: pintu masuk ke aksi merusak (Atur ulang, Arsipkan) — belum merusak, membuka konfirmasi.
 * - [Text]: aksi ringan tanpa latar (Batal, Lewati).
 */
enum class ButtonVariant { Primary, Tonal, Outline, Danger, DangerSoft, Text }

enum class ButtonSize(val height: Dp) { Large(Sizes.buttonLarge), Medium(Sizes.buttonMedium) }

/** Tombol standar aplikasi: selalu berbentuk pil, tinggi tetap, ikon opsional, dan status memuat. */
@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.Primary,
    size: ButtonSize = ButtonSize.Large,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val colors = when (variant) {
        ButtonVariant.Primary -> ButtonDefaults.buttonColors(
            containerColor = scheme.primary,
            contentColor = scheme.onPrimary,
        )
        ButtonVariant.Tonal -> ButtonDefaults.buttonColors(
            containerColor = scheme.primaryContainer,
            contentColor = scheme.onPrimaryContainer,
        )
        ButtonVariant.Outline -> ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = scheme.onSurface,
            disabledContainerColor = Color.Transparent,
        )
        ButtonVariant.Danger -> ButtonDefaults.buttonColors(containerColor = scheme.error, contentColor = scheme.onError)
        ButtonVariant.DangerSoft -> ButtonDefaults.buttonColors(
            containerColor = scheme.errorContainer,
            contentColor = scheme.onErrorContainer,
        )
        ButtonVariant.Text -> ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = scheme.primary,
            disabledContainerColor = Color.Transparent,
        )
    }
    val border = if (variant == ButtonVariant.Outline) {
        BorderStroke(Sizes.borderThin, if (enabled) scheme.outlineVariant else scheme.outlineVariant.copy(alpha = 0.45f))
    } else {
        null
    }
    Button(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = size.height),
        enabled = enabled && !loading,
        shape = ControlShape,
        colors = colors,
        border = border,
        elevation = null,
        contentPadding = PaddingValues(horizontal = if (variant == ButtonVariant.Text) Spacing.md else Spacing.xl),
    ) {
        when {
            loading -> {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = LocalContentColor.current,
                )
                Spacer(Modifier.width(Spacing.sm))
            }
            icon != null -> {
                Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(Spacing.sm))
            }
        }
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

/**
 * Tombol ikon standar. [tonal] = berlatar lembut, untuk aksi yang perlu terlihat jelas
 * (tambah wallet di header, panah periode). Polos untuk aksi di app bar dan baris.
 */
@Composable
fun ActionIcon(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tonal: Boolean = false,
    tint: Color = Color.Unspecified,
) {
    val scheme = MaterialTheme.colorScheme
    IconButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        colors = if (tonal) {
            IconButtonDefaults.iconButtonColors(
                containerColor = if (scheme.isLight) scheme.surfaceContainerLow else scheme.surfaceContainer,
                contentColor = scheme.onSurface,
                disabledContainerColor = if (scheme.isLight) scheme.surfaceContainerLow else scheme.surfaceContainer.copy(alpha = 0.5f),
            )
        } else {
            IconButtonDefaults.iconButtonColors()
        },
    ) {
        Icon(icon, contentDescription = contentDescription, tint = if (tint == Color.Unspecified) LocalContentColor.current else tint)
    }
}

/** FAB standar: kapsul penuh dengan warna utama teal, tanpa bayangan. Semua layar memakai bentuk ini. */
@Composable
fun AddFab(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector = Icons.Rounded.Add) {
    ExtendedFloatingActionButton(
        onClick = onClick,
        modifier = modifier,
        shape = CircleShape,
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
        icon = { Icon(icon, contentDescription = null) },
        text = { Text(label, style = MaterialTheme.typography.titleMedium) },
    )
}

/** Aksi utama di seluruh aplikasi: mencatat transaksi. */
@Composable
fun CatatButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    AddFab(stringResource(R.string.ui_fab_record), onClick, modifier)
}
