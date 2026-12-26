@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.xenon.core.ui.components.feedback

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.andreas.xenon.R
import com.andreas.xenon.core.ui.theme.BadgeSize
import com.andreas.xenon.core.ui.theme.Sizes
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.theme.cardSurface
import com.andreas.xenon.core.ui.components.input.AppButton
import com.andreas.xenon.core.ui.components.input.ButtonSize
import com.andreas.xenon.core.ui.components.input.ButtonVariant

/**
 * Dialog standar: sudut lembut (`shapes.extraLarge`), latar kartu bersih bertepi tipis `outlineVariant`, lencana ikon opsional,
 * dan tombol bertumpuk selebar dialog supaya label panjang tetap muat.
 */
@Composable
fun SoftDialog(
    title: String,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tone: Tone = Tone.Lavender,
    confirmLabel: String? = null,
    onConfirm: () -> Unit = {},
    confirmEnabled: Boolean = true,
    destructive: Boolean = false,
    secondaryLabel: String? = stringResource(R.string.common_cancel),
    onSecondary: () -> Unit = onDismissRequest,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    BasicAlertDialog(onDismissRequest = onDismissRequest, modifier = modifier) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = scheme.cardSurface,
            border = BorderStroke(Sizes.borderThin, scheme.outlineVariant.copy(alpha = 0.7f)),
        ) {
            Column(Modifier.padding(Spacing.xxl)) {
                if (icon != null) {
                    IconBadge(icon, tone, Modifier.align(Alignment.CenterHorizontally), size = BadgeSize.Large)
                    Spacer(Modifier.height(Spacing.lg))
                }
                Text(
                    title,
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = if (icon != null) TextAlign.Center else TextAlign.Start,
                    modifier = Modifier.fillMaxWidth(),
                )
                Column(
                    Modifier
                        .padding(top = Spacing.md)
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(Spacing.md),
                    content = content,
                )
                if (confirmLabel != null || secondaryLabel != null) {
                    Column(Modifier.padding(top = Spacing.xxl), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        if (confirmLabel != null) {
                            AppButton(
                                text = confirmLabel,
                                onClick = onConfirm,
                                enabled = confirmEnabled,
                                variant = if (destructive) ButtonVariant.Danger else ButtonVariant.Primary,
                                size = ButtonSize.Medium,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (secondaryLabel != null) {
                            AppButton(
                                text = secondaryLabel,
                                onClick = onSecondary,
                                variant = if (confirmLabel == null) ButtonVariant.Tonal else ButtonVariant.Text,
                                size = ButtonSize.Medium,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Dialog konfirmasi. Yang merusak (hapus, atur ulang) diberi lencana peringatan mawar dan tombol merah. */
@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
    icon: ImageVector? = null,
) {
    SoftDialog(
        title = title,
        onDismissRequest = onDismiss,
        icon = icon ?: if (destructive) Icons.Rounded.Warning else null,
        tone = if (destructive) Tone.Rose else Tone.Lavender,
        confirmLabel = confirmLabel,
        onConfirm = onConfirm,
        destructive = destructive,
    ) {
        DialogText(text, centered = icon != null || destructive)
    }
}

/** Teks isi dialog standar. */
@Composable
fun DialogText(text: String, centered: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = if (centered) TextAlign.Center else TextAlign.Start,
        modifier = Modifier.fillMaxWidth(),
    )
}

/**
 * Bottom sheet standar untuk form singkat (mis. kategori): judul, isi yang bisa digulir, dan tombol utama
 * di bawah. Sudut atas mengikuti kartu besar.
 */
@Composable
fun AppBottomSheet(
    title: String,
    onDismissRequest: () -> Unit,
    confirmLabel: String? = null,
    onConfirm: (() -> Unit)? = null,
    confirmEnabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = scheme.cardSurface,
        tonalElevation = Sizes.elevationNone,
        shape = MaterialTheme.shapes.extraLarge.copy(bottomStart = CornerSize(0.dp), bottomEnd = CornerSize(0.dp)),
        dragHandle = { BottomSheetDefaults.DragHandle(color = scheme.outlineVariant) },
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(horizontal = Spacing.xxl).padding(bottom = Spacing.lg),
            )
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.xxl),
                verticalArrangement = Arrangement.spacedBy(Spacing.xl),
                content = content,
            )
            if (confirmLabel != null && onConfirm != null) {
                Row(Modifier.padding(Spacing.xxl)) {
                    AppButton(confirmLabel, onConfirm, enabled = confirmEnabled, modifier = Modifier.fillMaxWidth())
                }
            } else {
                Spacer(Modifier.height(Spacing.xxl))
            }
        }
    }
}
