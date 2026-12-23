package com.andreas.xenon.feature.about

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import com.andreas.xenon.R
import com.andreas.xenon.core.ui.components.input.ActionIcon
import com.andreas.xenon.core.ui.components.input.AppButton
import com.andreas.xenon.core.ui.components.layout.AppCard
import com.andreas.xenon.core.ui.components.layout.ListCard
import com.andreas.xenon.core.ui.components.layout.ListRow
import com.andreas.xenon.core.ui.components.layout.StatusPill
import com.andreas.xenon.core.ui.components.feedback.Tone
import com.andreas.xenon.core.ui.theme.BadgeSize
import com.andreas.xenon.core.ui.theme.Sizes
import com.andreas.xenon.domain.model.ReleaseInfo

/**
 * Bagian pembaruan di layar Tentang: satu baris yang diketuk untuk memeriksa, dengan keadaannya di subjudul. Bila ada
 * versi baru, catatan rilis dan tombol unduh tampil di bawahnya. Pengecekan hanya lewat ketukan. Unduhan dibuka di
 * browser, jadi kegagalan unduhan ditangani browser, dan aplikasi tidak memasang APK sendiri.
 */
@Composable
fun UpdateSection(ui: UpdateUi, onCheck: () -> Unit) {
    val checking = ui == UpdateUi.Checking
    ListCard {
        ListRow(
            title = if (ui is UpdateUi.Available) {
                stringResource(R.string.update_available, ui.release.version)
            } else {
                stringResource(R.string.update_check)
            },
            subtitle = when (ui) {
                UpdateUi.Idle -> stringResource(R.string.update_idle_hint)
                UpdateUi.Checking -> stringResource(R.string.update_checking)
                UpdateUi.UpToDate -> stringResource(R.string.update_up_to_date)
                UpdateUi.Failed -> stringResource(R.string.update_failed)
                is UpdateUi.Available -> stringResource(R.string.update_download_note)
            },
            onClick = onCheck,
            enabled = !checking,
            trailing = {
                when (ui) {
                    UpdateUi.Checking -> CircularProgressIndicator(
                        modifier = Modifier.size(BadgeSize.XSmall.box),
                        strokeWidth = Sizes.spinnerStroke,
                    )
                    UpdateUi.UpToDate -> StatusPill(stringResource(R.string.update_badge_latest), tone = Tone.Mint)
                    is UpdateUi.Available -> StatusPill(stringResource(R.string.update_badge_new), tone = Tone.Lavender)
                    else -> ActionIcon(Icons.Rounded.Refresh, stringResource(R.string.update_check), onCheck)
                }
            },
        )
    }
    if (ui is UpdateUi.Available) ReleaseCard(ui.release)
}

@Composable
private fun ReleaseCard(release: ReleaseInfo) {
    val uriHandler = LocalUriHandler.current
    AppCard {
        Text(stringResource(R.string.update_notes_title), style = MaterialTheme.typography.titleSmall)
        Text(
            releaseNotesText(release.notes.ifBlank { stringResource(R.string.update_notes_empty) }),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AppButton(
            text = stringResource(R.string.update_download),
            onClick = { uriHandler.openUri(release.downloadUrl) },
            icon = Icons.Rounded.Download,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
