package com.andreas.smartmoney.feature.about

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.ui.components.AppButton
import com.andreas.smartmoney.core.ui.components.ButtonVariant
import com.andreas.smartmoney.core.ui.components.InfoNote
import com.andreas.smartmoney.core.ui.components.KeyValueRow
import com.andreas.smartmoney.core.ui.components.NoteKind
import com.andreas.smartmoney.core.ui.components.SectionCard
import com.andreas.smartmoney.core.ui.components.Tone

/**
 * Bagian pembaruan di layar Tentang. Pengecekan hanya lewat tombol. Unduhan dibuka di browser, jadi kegagalan unduhan
 * ditangani browser, dan aplikasi tidak memasang APK sendiri.
 */
@Composable
fun UpdateSection(ui: UpdateUi, installedVersion: String, onCheck: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    SectionCard(title = stringResource(R.string.update_section_title), icon = Icons.Rounded.Update, tone = Tone.Sky) {
        KeyValueRow(stringResource(R.string.update_installed_label), installedVersion)
        when (ui) {
            UpdateUi.Idle -> AppButton(
                text = stringResource(R.string.update_check),
                onClick = onCheck,
                variant = ButtonVariant.Tonal,
                modifier = Modifier.fillMaxWidth(),
            )
            UpdateUi.Checking -> AppButton(
                text = stringResource(R.string.update_checking),
                onClick = {},
                variant = ButtonVariant.Tonal,
                enabled = false,
                loading = true,
                modifier = Modifier.fillMaxWidth(),
            )
            UpdateUi.UpToDate -> {
                InfoNote(stringResource(R.string.update_up_to_date), kind = NoteKind.Success)
                AppButton(
                    text = stringResource(R.string.update_recheck),
                    onClick = onCheck,
                    variant = ButtonVariant.Tonal,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            UpdateUi.Failed -> {
                InfoNote(stringResource(R.string.update_failed), kind = NoteKind.Warning)
                AppButton(
                    text = stringResource(R.string.update_retry),
                    onClick = onCheck,
                    variant = ButtonVariant.Tonal,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            is UpdateUi.Available -> {
                InfoNote(stringResource(R.string.update_available, ui.release.version), kind = NoteKind.Success)
                Text(stringResource(R.string.update_notes_title), style = MaterialTheme.typography.titleSmall)
                Text(
                    releaseNotesText(ui.release.notes.ifBlank { stringResource(R.string.update_notes_empty) }),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                InfoNote(stringResource(R.string.update_download_note))
                AppButton(
                    text = stringResource(R.string.update_download),
                    onClick = { uriHandler.openUri(ui.release.downloadUrl) },
                    icon = Icons.Rounded.Download,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
