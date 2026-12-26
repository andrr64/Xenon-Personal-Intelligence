package com.andreas.xenon.feature.goals

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import com.andreas.xenon.R
import com.andreas.xenon.core.ui.attachments.rememberGoalPhoto
import com.andreas.xenon.core.ui.components.input.AppButton
import com.andreas.xenon.core.ui.components.layout.AppCard
import com.andreas.xenon.core.ui.components.input.ButtonSize
import com.andreas.xenon.core.ui.components.input.ButtonVariant
import com.andreas.xenon.core.ui.components.feedback.InfoNote
import com.andreas.xenon.core.ui.components.layout.FormSection
import com.andreas.xenon.core.ui.theme.Spacing

/** Kartu foto impian: tampilkan foto yang ada, lalu tombol pilih atau hapus. Tanpa foto, teks penjelas tampil. */
@Composable
internal fun GoalPhotoCard(photo: ByteArray?, onPick: () -> Unit, onRemove: () -> Unit) {
    val image = rememberGoalPhoto(photo)
    AppCard {
        FormSection(stringResource(R.string.goals_photo_title)) {
            if (image != null) {
                Image(
                    bitmap = image,
                    contentDescription = stringResource(R.string.goals_photo_content),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(MaterialTheme.shapes.medium),
                )
            } else {
                InfoNote(stringResource(R.string.goals_photo_empty))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                AppButton(
                    text = stringResource(R.string.goals_photo_pick),
                    onClick = onPick,
                    variant = ButtonVariant.Tonal,
                    size = ButtonSize.Medium,
                    modifier = Modifier.weight(1f),
                )
                if (image != null) {
                    AppButton(
                        text = stringResource(R.string.goals_photo_remove),
                        onClick = onRemove,
                        variant = ButtonVariant.Outline,
                        size = ButtonSize.Medium,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
