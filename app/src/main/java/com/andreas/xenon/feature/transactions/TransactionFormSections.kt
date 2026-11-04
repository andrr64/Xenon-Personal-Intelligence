@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.xenon.feature.transactions

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.rounded.Close
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.dp
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.money.formatRupiah
import com.andreas.xenon.core.ui.theme.BadgeSize
import com.andreas.xenon.core.ui.components.CategoryAvatar
import com.andreas.xenon.core.ui.components.MoneyField
import com.andreas.xenon.core.ui.components.StatusPill
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import com.andreas.xenon.R
import com.andreas.xenon.core.time.DateFormat
import com.andreas.xenon.domain.usecase.TransactionRules
import com.andreas.xenon.core.ui.components.ActionIcon
import com.andreas.xenon.core.ui.components.AppButton
import com.andreas.xenon.core.ui.components.AppCard
import com.andreas.xenon.core.ui.components.AppTextField
import com.andreas.xenon.core.ui.components.ButtonSize
import com.andreas.xenon.core.ui.components.ButtonVariant
import com.andreas.xenon.core.ui.components.CategoryPicker
import com.andreas.xenon.core.ui.components.EmptyAction
import com.andreas.xenon.core.ui.components.EmptyHint
import com.andreas.xenon.core.ui.components.FormSection
import com.andreas.xenon.core.ui.components.IconBadge
import com.andreas.xenon.core.ui.components.InfoNote
import com.andreas.xenon.core.ui.components.ListCard
import com.andreas.xenon.core.ui.components.ListDivider
import com.andreas.xenon.core.ui.components.ListRow
import com.andreas.xenon.core.ui.components.NoteKind
import com.andreas.xenon.core.ui.components.SectionCard
import com.andreas.xenon.core.ui.components.SelectField
import com.andreas.xenon.core.ui.components.SoftDialog
import com.andreas.xenon.core.ui.components.Tone
import com.andreas.xenon.core.ui.components.WalletPicker
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.domain.model.AttachmentFile
import com.andreas.xenon.domain.model.TransactionAttachment
import com.andreas.xenon.domain.model.TxType
import com.andreas.xenon.domain.speech.SpeechError
import com.andreas.xenon.feature.chat.messageRes
import java.time.ZonedDateTime

/** Dompet asal (atau dompet untuk transfer) dan dompet tujuan transfer, lalu kategori untuk pemasukan atau pengeluaran. */
@Composable
internal fun WalletCategorySection(
    vm: TransactionFormViewModel,
    ui: TransactionFormViewModel.Ui,
    onAddWallet: () -> Unit,
    onManageCategories: () -> Unit,
    onAddCategory: () -> Unit,
) {
    val isTransfer = ui.type == TxType.TRANSFER
    val destinations = ui.wallets.filter { it.id != ui.walletId }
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
                    selectedIds = ui.selectedCategoryIds.toSet(),
                    onToggle = vm::onCategoryToggle,
                    onAddCategory = onAddCategory,
                    emptyAction = EmptyAction(stringResource(R.string.tx_category_manage_action), onManageCategories, Icons.Rounded.Category),
                )
            }
        }
    }
}

/** Tampilan alokasi per kategori ketika lebih dari satu kategori dipilih. */
@Composable
internal fun CategorySplitsSection(
    ui: TransactionFormViewModel.Ui,
    vm: TransactionFormViewModel,
) {
    val totalAmount = ui.transactionTotalMinor
    val allocated = ui.totalAllocatedMinor
    val diff = totalAmount - allocated

    AppCard(spacing = Spacing.md) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.tx_category_splits_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(Spacing.xxs))
                if (diff == 0L) {
                    StatusPill(
                        stringResource(R.string.tx_category_split_balanced, Money(totalAmount).formatRupiah()),
                        tone = Tone.Mint,
                    )
                } else if (diff > 0L) {
                    StatusPill(
                        stringResource(R.string.tx_category_split_remaining, Money(diff).formatRupiah()),
                        tone = Tone.Peach,
                    )
                } else {
                    StatusPill(
                        stringResource(R.string.tx_category_split_overflow, Money(-diff).formatRupiah()),
                        tone = Tone.Rose,
                    )
                }
            }
            AppButton(
                stringResource(R.string.tx_category_split_evenly),
                onClick = vm::splitEvenly,
                variant = ButtonVariant.Tonal,
                size = ButtonSize.Medium,
                icon = Icons.AutoMirrored.Rounded.CallSplit,
            )
        }

        ListDivider()

        val selectedCats = ui.categories.filter { it.id in ui.selectedCategoryIds }
            .sortedBy { ui.selectedCategoryIds.indexOf(it.id) }

        selectedCats.forEach { category ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                CategoryAvatar(category.iconKey, category.colorHex, size = BadgeSize.Small)
                Text(
                    category.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                )
                MoneyField(
                    label = "",
                    digits = ui.categoryAllocations[category.id].orEmpty(),
                    onDigitsChange = { vm.onSplitAllocationChange(category.id, it) },
                    modifier = Modifier.width(140.dp),
                )
                ActionIcon(
                    Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.tx_category_remove),
                    onClick = { vm.onCategoryToggle(category.id) },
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
