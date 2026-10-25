package com.andreas.smartmoney.feature.settings

import com.andreas.smartmoney.core.ui.components.BadgeRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.ui.components.ActionIcon
import com.andreas.smartmoney.core.ui.components.AppButton
import com.andreas.smartmoney.core.ui.components.AppCard
import com.andreas.smartmoney.core.ui.components.ButtonSize
import com.andreas.smartmoney.core.ui.components.ButtonVariant
import com.andreas.smartmoney.core.ui.components.ConfirmDialog
import com.andreas.smartmoney.core.ui.components.IconBadge
import com.andreas.smartmoney.core.ui.components.InfoNote
import com.andreas.smartmoney.core.ui.components.ListRow
import com.andreas.smartmoney.core.ui.components.NoteKind
import com.andreas.smartmoney.core.ui.components.StatusPill
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.domain.model.AiCredential

@Composable
internal fun CredentialCard(
    credential: AiCredential,
    busy: Boolean,
    onTest: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onUp: () -> Unit,
    onDown: () -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    val (statusRes, statusTone) = status(credential)
    AppCard(contentPadding = PaddingValues(top = Spacing.sm, bottom = Spacing.md), spacing = Spacing.xs) {
        ListRow(
            title = credential.label,
            subtitleContent = {
                BadgeRow {
                    StatusPill(maskKey(credential.apiKey))
                    credential.baseUrl?.let { StatusPill(it, tone = Tone.Neutral) }
                }
            },
            leading = { IconBadge(Icons.Rounded.Key, statusTone) },
            trailing = { Switch(checked = credential.enabled, onCheckedChange = onToggle) },
        )
        Column(Modifier.padding(horizontal = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                StatusPill(stringResource(statusRes), tone = statusTone, dot = true)
            }
            credential.lastError?.let { InfoNote(stringResource(R.string.ai_last_error, it.lowercase()), kind = NoteKind.Error) }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                AppButton(
                    stringResource(R.string.ai_test),
                    onTest,
                    loading = busy,
                    variant = ButtonVariant.Tonal,
                    size = ButtonSize.Medium,
                    icon = Icons.Rounded.NetworkCheck,
                )
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End) {
                    ActionIcon(Icons.Rounded.KeyboardArrowUp, stringResource(R.string.ai_priority_up), onUp)
                    ActionIcon(Icons.Rounded.KeyboardArrowDown, stringResource(R.string.ai_priority_down), onDown)
                    ActionIcon(Icons.Rounded.Edit, stringResource(R.string.common_edit), onEdit)
                    ActionIcon(
                        Icons.Rounded.Delete,
                        stringResource(R.string.common_delete),
                        { confirmDelete = true },
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.ai_delete_title),
            text = stringResource(R.string.ai_delete_named_message, credential.label),
            confirmLabel = stringResource(R.string.common_delete),
            onConfirm = {
                confirmDelete = false
                onDelete()
            },
            onDismiss = { confirmDelete = false },
            destructive = true,
        )
    }
}
