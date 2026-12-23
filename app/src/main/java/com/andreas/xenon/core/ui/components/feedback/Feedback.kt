package com.andreas.xenon.core.ui.components.feedback

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.andreas.xenon.core.ui.theme.BadgeSize
import com.andreas.xenon.core.ui.theme.ChatAssistantNoteStyle
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.components.RichChatText
import com.andreas.xenon.core.ui.components.input.AppButton
import com.andreas.xenon.core.ui.components.input.ButtonSize
import com.andreas.xenon.core.ui.components.input.ButtonVariant

/** Tombol opsional di keadaan kosong. */
data class EmptyAction(val label: String, val onClick: () -> Unit, val icon: ImageVector? = null)

/**
 * Keadaan kosong satu layar penuh: lencana besar, judul, penjelasan, dan aksi opsional.
 * Untuk kosong di dalam bagian layar (daftar, pilihan di form), pakai [EmptyHint].
 */
@Composable
fun EmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.Inbox,
    tone: Tone = Tone.Lavender,
    action: EmptyAction? = null,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(Spacing.xxxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        IconBadge(icon, tone, size = BadgeSize.Large)
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.padding(top = Spacing.lg))
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Spacing.xs),
        )
        if (action != null) {
            AppButton(
                text = action.label,
                onClick = action.onClick,
                icon = action.icon,
                variant = ButtonVariant.Tonal,
                size = ButtonSize.Medium,
                modifier = Modifier.padding(top = Spacing.lg),
            )
        }
    }
}

/**
 * Keadaan kosong ringkas di dalam sebuah bagian: kotak bergaris putus-putus lembut berisi lencana kecil,
 * judul, penjelasan, dan aksi opsional. Selalu jelaskan *mengapa* kosong dan *apa* yang bisa dilakukan,
 * jangan biarkan bagian tampil hanya dengan label.
 */
@Composable
fun EmptyHint(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.Inbox,
    tone: Tone = Tone.Neutral,
    action: EmptyAction? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier
            .fillMaxWidth()
            .background(scheme.surfaceContainerLow, MaterialTheme.shapes.large)
            .padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            IconBadge(icon, tone, size = BadgeSize.Medium)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = scheme.onSurface)
                Text(message, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
        }
        if (action != null) {
            AppButton(
                text = action.label,
                onClick = action.onClick,
                icon = action.icon,
                variant = ButtonVariant.Tonal,
                size = ButtonSize.Medium,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Nada catatan: info netral, berhasil, peringatan, atau galat. */
enum class NoteKind(val icon: ImageVector, val tone: Tone) {
    Info(Icons.Rounded.Info, Tone.Lavender),
    Success(Icons.Rounded.CheckCircle, Tone.Mint),
    Warning(Icons.Rounded.WarningAmber, Tone.Peach),
    Error(Icons.Rounded.ErrorOutline, Tone.Rose),
}

/**
 * Catatan penjelas atau pesan hasil, berlatar pastel sesuai [kind]. Menggantikan teks kecil lepas dan teks merah
 * di bawah form supaya semua pesan tampil dengan bentuk yang sama.
 */
@Composable
fun InfoNote(
    text: String,
    modifier: Modifier = Modifier,
    kind: NoteKind = NoteKind.Info,
    title: String? = null,
    richText: Boolean = false,
) {
    val container = if (kind == NoteKind.Info) MaterialTheme.colorScheme.surfaceContainerLow else kind.tone.container()
    val content = if (kind == NoteKind.Info) MaterialTheme.colorScheme.onSurfaceVariant else kind.tone.onContainer()
    Row(
        modifier
            .fillMaxWidth()
            .background(container, MaterialTheme.shapes.large)
            .padding(Spacing.md)
            .then(if (kind == NoteKind.Error) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier),
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        verticalAlignment = Alignment.Top,
    ) {
        IconBadge(kind.icon, kind.tone, size = BadgeSize.XSmall)
        Column(Modifier.weight(1f).padding(top = Spacing.xxs)) {
            title?.let { Text(it, style = MaterialTheme.typography.labelLarge, color = content) }
            if (richText) {
                RichChatText(
                    text = text,
                    style = ChatAssistantNoteStyle,
                    color = content,
                    codeBg = content.copy(alpha = 0.10f),
                    codeColor = content,
                    quoteBarColor = content.copy(alpha = 0.45f),
                    linkColor = content,
                )
            } else {
                Text(text, style = MaterialTheme.typography.bodySmall, color = content)
            }
        }
    }
}

/** Pesan galat form. Singkatan dari [InfoNote] dengan [NoteKind.Error]. */
@Composable
fun ErrorBanner(text: String, modifier: Modifier = Modifier) {
    InfoNote(text, modifier, kind = NoteKind.Error)
}
