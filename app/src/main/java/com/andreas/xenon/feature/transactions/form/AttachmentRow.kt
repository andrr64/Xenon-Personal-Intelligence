@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.xenon.feature.transactions.form

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.andreas.xenon.core.ui.components.input.ActionIcon
import com.andreas.xenon.core.ui.components.layout.BadgeRow
import com.andreas.xenon.core.ui.components.feedback.IconBadge
import com.andreas.xenon.core.ui.components.layout.ListRow
import com.andreas.xenon.core.ui.components.layout.StatusPill
import com.andreas.xenon.core.ui.components.feedback.Tone
import com.andreas.xenon.R

/** Satu baris lampiran: nama dan ukuran, ketuk untuk membuka, tombol tutup untuk menghapus dari daftar. */
@Composable
internal fun AttachmentRow(
    name: String,
    sizeBytes: Long,
    mimeType: String,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
) {
    ListRow(
        title = name,
        subtitleContent = {
            BadgeRow {
                StatusPill(formatSize(sizeBytes), tone = Tone.Neutral)
                StatusPill(mimeType, tone = Tone.Neutral)
            }
        },
        leading = { IconBadge(Icons.Rounded.AttachFile, Tone.Lavender) },
        trailing = { ActionIcon(Icons.Rounded.Close, stringResource(R.string.tx_attachment_remove), onRemove) },
        onClick = onOpen,
    )
}

@Composable
internal fun formatSize(bytes: Long): String = if (bytes < 1024L * 1024L) {
    stringResource(R.string.tx_attachment_size_kb, (bytes / 1024L).coerceAtLeast(1L))
} else {
    stringResource(R.string.tx_attachment_size_mb, bytes / (1024.0 * 1024.0))
}
