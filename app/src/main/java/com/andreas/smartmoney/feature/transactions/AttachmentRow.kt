@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.smartmoney.feature.transactions

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.andreas.smartmoney.core.ui.components.ActionIcon
import com.andreas.smartmoney.core.ui.components.IconBadge
import com.andreas.smartmoney.core.ui.components.ListRow
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.R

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
        subtitle = "${formatSize(sizeBytes)} · $mimeType",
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
