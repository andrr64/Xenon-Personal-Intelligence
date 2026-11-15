package com.andreas.xenon.feature.chat

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.xenon.R
import com.andreas.xenon.core.ui.components.ActionIcon
import com.andreas.xenon.core.ui.components.AppButton
import com.andreas.xenon.core.ui.components.ButtonSize
import com.andreas.xenon.core.ui.components.ButtonVariant
import com.andreas.xenon.core.ui.components.ChatBubble
import com.andreas.xenon.core.ui.components.ChatBubbleText
import com.andreas.xenon.core.ui.components.ChatComposer
import com.andreas.xenon.core.ui.components.ConfirmDialog
import com.andreas.xenon.core.ui.components.EmptyAction
import com.andreas.xenon.core.ui.components.EmptyHint
import com.andreas.xenon.core.ui.components.InfoNote
import com.andreas.xenon.core.ui.components.NoteKind
import com.andreas.xenon.core.ui.components.ScreenHeader
import com.andreas.xenon.core.ui.components.StatusPill
import com.andreas.xenon.core.ui.components.Tone
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.theme.geminiAmbientBrush
import com.andreas.xenon.core.ui.theme.geminiSparkleBrush
import com.andreas.xenon.domain.assistant.Confirmation
import com.andreas.xenon.domain.assistant.ToolPreview
import com.andreas.xenon.domain.assistant.understanding.DataBoundary
import com.andreas.xenon.domain.speech.SpeechError

@Composable
fun ChatScreen(vm: ChatViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = LocalActivity.current
    val listState = rememberLazyListState()
    var confirmClear by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            vm.startListening()
        } else {
            // Setelah penolakan, bila sistem tidak lagi mau menampilkan dialog izin, pengguna harus lewat pengaturan.
            val canAskAgain = activity?.let {
                ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.RECORD_AUDIO)
            } ?: false
            vm.onMicPermissionDenied(blocked = !canAskAgain)
        }
    }
    val onMic = {
        when {
            ui.listening -> vm.stopListening()
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED ->
                vm.startListening()
            else -> permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Selalu tampilkan pesan terbaru.
    val rowCount = ui.items.size + if (ui.working) 1 else 0
    LaunchedEffect(rowCount) { if (rowCount > 0) listState.animateScrollToItem(rowCount - 1) }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            // Ambient glow bergaya Gemini di bagian bawah layar
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .align(Alignment.BottomCenter)
                    .background(MaterialTheme.colorScheme.geminiAmbientBrush),
            )
            Column(Modifier.fillMaxSize()) {
                ScreenHeader(
                    title = stringResource(R.string.chat_title),
                    subtitle = stringResource(if (ui.remoteAllowed) R.string.chat_subtitle_ai else R.string.chat_subtitle_local),
                ) {
                    ActionIcon(
                        Icons.Rounded.AutoAwesome,
                        stringResource(R.string.chat_ai_description),
                        { vm.onRemoteToggle(!ui.remoteAllowed) },
                        tonal = true,
                        tint = if (ui.remoteAllowed) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Unspecified,
                    )
                    if (ui.items.isNotEmpty()) {
                        ActionIcon(Icons.Rounded.Delete, stringResource(R.string.chat_clear_description), { confirmClear = true }, tonal = true)
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = Spacing.gutter, vertical = Spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    if (ui.items.isEmpty()) item(key = "empty") { EmptyChat(ui, onPick = vm::onDraft) }
                    items(ui.items.size, key = { ui.items[it].id }) { index ->
                        ChatRow(ui.items[index], onConfirm = vm::confirm, onDecline = vm::decline)
                    }
                    if (ui.working) item(key = "working") {
                        ChatBubble(fromUser = false) { ChatBubbleText(stringResource(R.string.chat_thinking), fromUser = false) }
                    }
                }

                Notices(ui, onOpenSettings = {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                    )
                })

                ChatComposer(
                    value = ui.draft,
                    onValueChange = vm::onDraft,
                    onSend = vm::send,
                    label = stringResource(R.string.chat_composer_label),
                    placeholder = stringResource(R.string.chat_composer_placeholder),
                    sendDescription = stringResource(R.string.chat_send_description),
                    sendEnabled = ui.draft.isNotBlank() && !ui.working,
                    onMic = if (ui.speechAvailable) onMic else null,
                    listening = ui.listening,
                    micStartDescription = stringResource(R.string.voice_mic_start),
                    micStopDescription = stringResource(R.string.voice_mic_stop),
                )
            }
        }
    }

    if (ui.askingConsent) {
        ConfirmDialog(
            title = stringResource(R.string.voice_ai_consent_title),
            text = stringResource(R.string.voice_ai_consent_text),
            confirmLabel = stringResource(R.string.voice_ai_consent_allow),
            onConfirm = vm::grantRemote,
            onDismiss = vm::dismissConsent,
            icon = Icons.Rounded.AutoAwesome,
        )
    }
    if (confirmClear) {
        ConfirmDialog(
            title = stringResource(R.string.chat_clear_title),
            text = stringResource(R.string.chat_clear_text),
            confirmLabel = stringResource(R.string.common_delete),
            onConfirm = {
                vm.clear()
                confirmClear = false
            },
            onDismiss = { confirmClear = false },
            destructive = true,
        )
    }
}

@Composable
private fun ChatRow(item: ChatItem, onConfirm: (Long) -> Unit, onDecline: (Long) -> Unit) {
    when (item) {
        is ChatItem.User -> ChatBubble(fromUser = true) { ChatBubbleText(item.text, fromUser = true) }
        is ChatItem.Reply -> ChatBubble(fromUser = false) { ReplyWidget(item.reply) }
        is ChatItem.Proposal -> ProposalBubble(item, onConfirm, onDecline)
    }
}

@Composable
private fun ProposalBubble(item: ChatItem.Proposal, onConfirm: (Long) -> Unit, onDecline: (Long) -> Unit) {
    val preview = item.pending.preview
    ChatBubble(fromUser = false) {
        ChatBubbleText(
            stringResource(if (preview is ToolPreview.NewWallet) R.string.voice_confirm_wallet_title else R.string.voice_confirm_title),
            fromUser = false,
        )
        // Setelah diputuskan, rincian cukup ada di gelembung hasil di bawahnya; di sini tinggal judul dan status.
        val open = item.status == ProposalStatus.PENDING || item.status == ProposalStatus.CONFIRMING
        if (open) PreviewWidget(preview)
        if (open && item.pending.origin == DataBoundary.REMOTE) {
            InfoNote(stringResource(R.string.voice_confirm_ai_note), kind = NoteKind.Warning)
        }
        when (item.status) {
            ProposalStatus.PENDING, ProposalStatus.CONFIRMING -> {
                val busy = item.status == ProposalStatus.CONFIRMING
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    AppButton(
                        text = stringResource(R.string.common_cancel),
                        onClick = { onDecline(item.id) },
                        variant = ButtonVariant.Outline,
                        size = ButtonSize.Medium,
                        enabled = !busy,
                        modifier = Modifier.weight(1f),
                    )
                    AppButton(
                        text = stringResource(R.string.common_save),
                        onClick = { onConfirm(item.id) },
                        variant = if (item.pending.confirmation == Confirmation.STRICT) ButtonVariant.Danger else ButtonVariant.Primary,
                        size = ButtonSize.Medium,
                        loading = busy,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            ProposalStatus.SAVED -> StatusPill(stringResource(R.string.chat_status_confirmed), tone = Tone.Mint, dot = true)
            ProposalStatus.DECLINED -> StatusPill(stringResource(R.string.chat_status_declined), tone = Tone.Peach, dot = true)
            ProposalStatus.FAILED -> StatusPill(stringResource(R.string.chat_status_failed), tone = Tone.Rose, dot = true)
        }
    }
}

@Composable
private fun EmptyChat(ui: ChatViewModel.Ui, onPick: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val sparkleBrush = scheme.geminiSparkleBrush
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.xl),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                modifier = Modifier
                    .size(36.dp)
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawWithContent {
                        drawContent()
                        drawRect(brush = sparkleBrush, blendMode = BlendMode.SrcIn)
                    },
            )
            Text(
                text = stringResource(R.string.chat_empty_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Medium,
                color = scheme.onSurface,
            )
            Text(
                text = stringResource(R.string.chat_empty_message),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            ui.tools.mapNotNull { it.examples.firstOrNull() }.forEach { example ->
                Surface(
                    onClick = { onPick(example) },
                    shape = MaterialTheme.shapes.large,
                    color = scheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md + Spacing.xxs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = example,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = scheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(Spacing.xxs))
        if (!ui.speechAvailable) InfoNote(stringResource(R.string.voice_unavailable), kind = NoteKind.Warning)
        InfoNote(stringResource(R.string.voice_privacy), title = stringResource(R.string.voice_privacy_title))
    }
}

/** Pesan status di atas kolom tulis: mendengarkan, galat suara, izin mikrofon, model AI belum dipilih. */
@Composable
private fun Notices(ui: ChatViewModel.Ui, onOpenSettings: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.gutter),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        if (ui.listening) {
            InfoNote(
                text = ui.partial.ifEmpty { stringResource(R.string.voice_listening_hint) },
                title = stringResource(R.string.voice_listening),
            )
        }
        ui.speechError?.let { error ->
            if (error != SpeechError.PERMISSION_DENIED) InfoNote(stringResource(error.messageRes()), kind = NoteKind.Warning)
        }
        when (ui.micPermission) {
            MicPermission.UNKNOWN -> Unit
            MicPermission.DENIED -> InfoNote(stringResource(R.string.voice_permission_denied), kind = NoteKind.Warning)
            MicPermission.BLOCKED -> EmptyHint(
                title = stringResource(R.string.voice_permission_blocked_title),
                message = stringResource(R.string.voice_permission_blocked_message),
                icon = Icons.Rounded.MicOff,
                tone = Tone.Peach,
                action = EmptyAction(stringResource(R.string.voice_permission_open_settings), onOpenSettings),
            )
        }
        if (ui.remoteAllowed && !ui.aiModelSelected) {
            InfoNote(stringResource(R.string.voice_ai_no_model), kind = NoteKind.Warning)
        }
    }
}

/** Teks galat pengenal suara. Dipakai juga oleh form transaksi. */
internal fun SpeechError.messageRes(): Int = when (this) {
    SpeechError.NO_SPEECH -> R.string.voice_error_no_speech
    SpeechError.BUSY -> R.string.voice_error_busy
    SpeechError.LANGUAGE_UNAVAILABLE -> R.string.voice_error_language
    SpeechError.UNAVAILABLE -> R.string.voice_unavailable
    SpeechError.PERMISSION_DENIED, SpeechError.OTHER -> R.string.voice_error_other
}
