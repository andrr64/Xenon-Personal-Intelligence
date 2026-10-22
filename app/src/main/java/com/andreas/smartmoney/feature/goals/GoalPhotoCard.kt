package com.andreas.smartmoney.feature.goals

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.ui.attachments.decodeGoalPhoto
import com.andreas.smartmoney.core.ui.components.AppButton
import com.andreas.smartmoney.core.ui.components.AppCard
import com.andreas.smartmoney.core.ui.components.ButtonSize
import com.andreas.smartmoney.core.ui.components.ButtonVariant
import com.andreas.smartmoney.core.ui.theme.Spacing

/** Kartu foto impian: tampilkan foto yang ada, lalu tombol pilih atau hapus. Tanpa foto, teks penjelas tampil. */
@Composable
internal fun GoalPhotoCard(photo: ByteArray?, onPick: () -> Unit, onRemove: () -> Unit) {
    val image = remember(photo) { photo?.decodeGoalPhoto() }
    AppCard {
        Text(stringResource(R.string.goals_photo_title), style = MaterialTheme.typography.titleSmall)
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = stringResource(R.string.goals_photo_content),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(MaterialTheme.shapes.medium),
            )
        } else {
            Text(
                stringResource(R.string.goals_photo_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
