@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.smartmoney.feature.transactions

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.time.DateFormat
import com.andreas.smartmoney.domain.usecase.TransactionRules
import com.andreas.smartmoney.core.ui.components.ActionIcon
import com.andreas.smartmoney.core.ui.components.AppButton
import com.andreas.smartmoney.core.ui.components.AppCard
import com.andreas.smartmoney.core.ui.components.AppTextField
import com.andreas.smartmoney.core.ui.components.ButtonSize
import com.andreas.smartmoney.core.ui.components.ButtonVariant
import com.andreas.smartmoney.core.ui.components.CategoryPicker
import com.andreas.smartmoney.core.ui.components.EmptyAction
import com.andreas.smartmoney.core.ui.components.EmptyHint
import com.andreas.smartmoney.core.ui.components.FormSection
import com.andreas.smartmoney.core.ui.components.IconBadge
import com.andreas.smartmoney.core.ui.components.InfoNote
import com.andreas.smartmoney.core.ui.components.ListCard
import com.andreas.smartmoney.core.ui.components.ListDivider
import com.andreas.smartmoney.core.ui.components.ListRow
import com.andreas.smartmoney.core.ui.components.NoteKind
import com.andreas.smartmoney.core.ui.components.SectionCard
import com.andreas.smartmoney.core.ui.components.SelectField
import com.andreas.smartmoney.core.ui.components.SoftDialog
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.components.WalletPicker
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.domain.model.AttachmentFile
import com.andreas.smartmoney.domain.model.TransactionAttachment
import com.andreas.smartmoney.domain.model.TxType
import com.andreas.smartmoney.domain.speech.SpeechError
import com.andreas.smartmoney.core.ui.labels.messageRes
import java.time.ZonedDateTime

/** Dompet asal (atau dompet untuk transfer) dan dompet tujuan transfer, lalu kategori untuk pemasukan atau pengeluaran. */
@Composable
internal fun WalletCategorySection(
    vm: TransactionFormViewModel,
    ui: TransactionFormViewModel.Ui,
    onAddWallet: () -> Unit,
    onManageCategories: () -> Unit,
) {
    val isTransfer = ui.type == TxType.TRANSFER
    val destinations = remember(ui.wallets, ui.walletId) { ui.wallets.filter { it.id != ui.walletId } }
    AppCard(spacing = Spacing.xl) {
        FormSection(if (isTransfer) stringResource(R.string.tx_section_from_wallet) else stringResource(R.string.common_wallet)) {
            WalletPicker(
                wallets = ui.wallets,
                selectedId = ui.walletId,
                onSelect = vm::onWallet,
                emptyAction = EmptyAction(stringResource(R.string.tx_wallet_add_action), onAddWallet, Icons.Rounded.Add),
            )
        }
        if (isTransfer) {
            FormSection(stringResource(R.string.tx_section_to_wallet)) {
                // Tanpa wallet lain, bagian ini menjelaskan kenapa kosong alih-alih hanya menampilkan label.
                WalletPicker(
                    wallets = destinations,
                    selectedId = ui.toWalletId,
                    onSelect = vm::onToWallet,
                    emptyTitle = stringResource(R.string.tx_to_wallet_empty_title),
                    emptyMessage = when (val only = ui.wallets.singleOrNull()) {
                        null -> stringResource(R.string.tx_to_wallet_empty_message)
                        else -> stringResource(R.string.tx_to_wallet_empty_message_single, only.name)
                    },
                    emptyAction = EmptyAction(stringResource(R.string.tx_wallet_add_action), onAddWallet, Icons.Rounded.Add),
                )
            }
        } else {
            FormSection(stringResource(R.string.common_category)) {
                CategoryPicker(
                    categories = ui.categories,
                    selectedId = ui.categoryId,
                    onSelect = vm::onCategory,
                    emptyAction = EmptyAction(stringResource(R.string.tx_category_manage_action), onManageCategories, Icons.Rounded.Category),
                )
            }
        }
    }
}

/** Tanggal di field sendiri, lalu jam dengan shortcut Pagi, Siang, dan Malam. Shortcut yang sedang berlaku ditandai. */
@Composable
internal fun DateTimeFields(
    occurredAt: Long,
    localTime: ZonedDateTime,
    onDateClick: () -> Unit,
    onTimeClick: () -> Unit,
    onTimeOfDay: (Int, Int) -> Unit,
) {
    SelectField(
        label = stringResource(R.string.common_date),
        value = DateFormat.day(occurredAt),
        icon = Icons.Rounded.CalendarMonth,
        onClick = onDateClick,
    )
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SelectField(
            label = stringResource(R.string.tx_time_label),
            value = DateFormat.time(occurredAt),
            icon = Icons.Rounded.Schedule,
            onClick = onTimeClick,
            modifier = Modifier.weight(1f),
        )
        listOf(
            Triple(R.string.tx_time_morning, Icons.Rounded.WbTwilight, TransactionRules.MORNING),
            Triple(R.string.tx_time_afternoon, Icons.Rounded.WbSunny, TransactionRules.AFTERNOON),
            Triple(R.string.tx_time_evening, Icons.Rounded.NightsStay, TransactionRules.EVENING),
        ).forEach { (label, icon, time) ->
            ActionIcon(
                icon = icon,
                contentDescription = stringResource(label),
                onClick = { onTimeOfDay(time.first, time.second) },
                tonal = localTime.hour == time.first && localTime.minute == time.second,
            )
        }
    }
}

/** Catatan dengan tombol suara di dalam field, plus keterangan status pengenalan suara bila ada. */
@Composable
internal fun NoteField(
    note: String,
    isTransfer: Boolean,
    listening: Boolean,
    partialSpeech: String,
    speechError: SpeechError?,
    micDenied: Boolean,
    trailing: (@Composable () -> Unit)?,
    onNote: (String) -> Unit,
) {
    AppTextField(
        value = note,
        onValueChange = onNote,
        label = stringResource(R.string.tx_note_label),
        placeholder = if (isTransfer) {
            stringResource(R.string.tx_note_placeholder_transfer)
        } else {
            stringResource(R.string.tx_note_placeholder_default)
        },
        supportingText = "${note.length}/200",
        singleLine = false,
        trailingIcon = trailing,
    )
    if (listening) {
        InfoNote(partialSpeech.ifBlank { stringResource(R.string.voice_listening_hint) })
    }
    speechError?.takeIf { it != SpeechError.PERMISSION_DENIED }?.let {
        InfoNote(stringResource(it.messageRes()), kind = NoteKind.Warning)
    }
    if (micDenied) InfoNote(stringResource(R.string.voice_permission_denied), kind = NoteKind.Warning)
}

/** Kartu lampiran: daftar berkas yang sudah tersimpan dan yang baru dipilih, atau ajakan bila masih kosong. */
@Composable
internal fun AttachmentSection(
    saved: List<TransactionAttachment>,
    pending: List<AttachmentFile>,
    onAdd: () -> Unit,
    onOpenSaved: (Long) -> Unit,
    onRemoveSaved: (Long) -> Unit,
    onOpenPending: (AttachmentFile) -> Unit,
    onRemovePending: (Int) -> Unit,
) {
    SectionCard(title = stringResource(R.string.tx_attachments_title)) {
        if (saved.isEmpty() && pending.isEmpty()) {
            EmptyHint(
                title = stringResource(R.string.tx_attachments_empty_title),
                message = stringResource(R.string.tx_attachments_empty_message),
                icon = Icons.Rounded.AttachFile,
                tone = Tone.Lavender,
                action = EmptyAction(
                    stringResource(R.string.tx_attachments_add),
                    onAdd,
                    Icons.Rounded.AttachFile,
                ),
            )
        } else {
            ListCard {
                saved.forEachIndexed { index, item ->
                    if (index > 0) ListDivider()
                    AttachmentRow(
                        name = item.fileName,
                        sizeBytes = item.sizeBytes,
                        mimeType = item.mimeType,
                        onOpen = { onOpenSaved(item.id) },
                        onRemove = { onRemoveSaved(item.id) },
                    )
                }
                pending.forEachIndexed { index, file ->
                    if (saved.isNotEmpty() || index > 0) ListDivider()
                    AttachmentRow(
                        name = file.fileName,
                        sizeBytes = file.bytes.size.toLong(),
                        mimeType = file.mimeType,
                        onOpen = { onOpenPending(file) },
                        onRemove = { onRemovePending(index) },
                    )
                }
            }
            AppButton(
                text = stringResource(R.string.tx_attachments_add),
                onClick = onAdd,
                variant = ButtonVariant.Outline,
                size = ButtonSize.Medium,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Pilihan sumber lampiran: berkas, foto dari galeri, atau foto baru dari kamera. */
@Composable
internal fun AttachmentSourceDialog(
    onDismiss: () -> Unit,
    onFile: () -> Unit,
    onGallery: () -> Unit,
    onCamera: () -> Unit,
) {
    SoftDialog(
        title = stringResource(R.string.tx_attachment_source_title),
        onDismissRequest = onDismiss,
    ) {
        ListCard {
            ListRow(
                title = stringResource(R.string.tx_attachment_source_file),
                subtitle = stringResource(R.string.tx_attachment_source_file_desc),
                leading = { IconBadge(Icons.Rounded.AttachFile, Tone.Lavender) },
                onClick = onFile,
            )
            ListDivider()
            ListRow(
                title = stringResource(R.string.tx_attachment_source_gallery),
                subtitle = stringResource(R.string.tx_attachment_source_gallery_desc),
                leading = { IconBadge(Icons.Rounded.PhotoLibrary, Tone.Mint) },
                onClick = onGallery,
            )
            ListDivider()
            ListRow(
                title = stringResource(R.string.tx_attachment_source_camera),
                subtitle = stringResource(R.string.tx_attachment_source_camera_desc),
                leading = { IconBadge(Icons.Rounded.PhotoCamera, Tone.Peach) },
                onClick = onCamera,
            )
        }
    }
}
