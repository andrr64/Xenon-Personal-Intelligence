package com.andreas.xenon.feature.chat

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.xenon.R
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.ui.components.input.ActionIcon
import com.andreas.xenon.core.ui.components.input.AppButton
import com.andreas.xenon.core.ui.components.input.ButtonSize
import com.andreas.xenon.core.ui.components.input.ButtonVariant
import com.andreas.xenon.core.ui.components.ChatBubble
import com.andreas.xenon.core.ui.components.ChatBubbleText
import com.andreas.xenon.core.ui.components.ChatComposer
import com.andreas.xenon.core.ui.components.feedback.ConfirmDialog
import com.andreas.xenon.core.ui.components.feedback.InfoNote
import com.andreas.xenon.core.ui.components.feedback.NoteKind
import com.andreas.xenon.core.ui.components.layout.ScreenHeader
import com.andreas.xenon.core.ui.components.layout.StatusPill
import com.andreas.xenon.core.ui.components.feedback.Tone
import com.andreas.xenon.core.ui.preview.XenonScreenPreview
import com.andreas.xenon.core.ui.theme.ChatAssistantTextStyle
import com.andreas.xenon.core.ui.theme.Sizes
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.theme.XenonTheme
import com.andreas.xenon.domain.assistant.Confirmation
import com.andreas.xenon.domain.assistant.Problem
import com.andreas.xenon.domain.assistant.SummaryPeriod
import com.andreas.xenon.domain.assistant.ToolPreview
import com.andreas.xenon.domain.assistant.ToolReply
import com.andreas.xenon.domain.assistant.understanding.DataBoundary

@Composable
fun ChatScreen(vm: ChatViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    ChatContent(
        ui = ui,
        onDraft = vm::onDraft,
        onSend = vm::send,
        onRemoteToggle = { vm.onRemoteToggle(!ui.remoteAllowed) },
        onGrantRemote = vm::grantRemote,
        onDismissConsent = vm::dismissConsent,
        onClear = vm::clear,
        onConfirm = vm::confirm,
        onDecline = vm::decline,
    )
}

@Composable
internal fun ChatContent(
    ui: ChatViewModel.Ui,
    onDraft: (String) -> Unit,
    onSend: () -> Unit,
    onRemoteToggle: () -> Unit,
    onGrantRemote: () -> Unit,
    onDismissConsent: () -> Unit,
    onClear: () -> Unit,
    onConfirm: (Long) -> Unit,
    onDecline: (Long) -> Unit,
) {
    val listState = rememberLazyListState()
    var confirmClear by remember { mutableStateOf(false) }

    // Selalu tampilkan pesan terbaru.
    val rowCount = ui.items.size + if (ui.working) 1 else 0
    LaunchedEffect(rowCount) { if (rowCount > 0) listState.animateScrollToItem(rowCount - 1) }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            Column(Modifier.fillMaxSize()) {
                ScreenHeader(
                    title = stringResource(R.string.chat_title),
                    subtitle = stringResource(if (ui.remoteAllowed) R.string.chat_subtitle_ai else R.string.chat_subtitle_local),
                ) {
                    ActionIcon(
                        Icons.Rounded.AutoAwesome,
                        stringResource(R.string.chat_ai_description),
                        onRemoteToggle,
                        tonal = true,
                        tint = if (ui.remoteAllowed) MaterialTheme.colorScheme.primary else Color.Unspecified,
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
                    if (ui.items.isEmpty()) item(key = "empty") { EmptyChat(ui, onPick = onDraft) }
                    items(ui.items.size, key = { ui.items[it].id }) { index ->
                        ChatRow(ui.items[index], onConfirm = onConfirm, onDecline = onDecline)
                    }
                    if (ui.working) item(key = "working") {
                        ChatBubble(fromUser = false) { ChatBubbleText(stringResource(R.string.chat_thinking), fromUser = false) }
                    }
                }

                if (ui.remoteAllowed && !ui.aiModelSelected) {
                    InfoNote(
                        text = stringResource(R.string.voice_ai_no_model),
                        kind = NoteKind.Warning,
                        modifier = Modifier.padding(horizontal = Spacing.gutter),
                        richText = true,
                    )
                }

                ChatComposer(
                    value = ui.draft,
                    onValueChange = onDraft,
                    onSend = onSend,
                    label = stringResource(R.string.chat_composer_label),
                    placeholder = stringResource(R.string.chat_composer_placeholder),
                    sendDescription = stringResource(R.string.chat_send_description),
                    sendEnabled = ui.draft.isNotBlank() && !ui.working,
                )
            }
        }
    }

    if (ui.askingConsent) {
        ConfirmDialog(
            title = stringResource(R.string.voice_ai_consent_title),
            text = stringResource(R.string.voice_ai_consent_text),
            confirmLabel = stringResource(R.string.voice_ai_consent_allow),
            onConfirm = onGrantRemote,
            onDismiss = onDismissConsent,
        )
    }
    if (confirmClear) {
        ConfirmDialog(
            title = stringResource(R.string.chat_clear_title),
            text = stringResource(R.string.chat_clear_text),
            confirmLabel = stringResource(R.string.common_delete),
            onConfirm = {
                onClear()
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
            InfoNote(stringResource(R.string.voice_confirm_ai_note), kind = NoteKind.Warning, richText = true)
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
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.xl),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text(
                text = stringResource(R.string.chat_empty_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Medium,
                color = scheme.onSurface,
            )
            Text(
                text = stringResource(R.string.chat_empty_message),
                style = ChatAssistantTextStyle,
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
                            modifier = Modifier.size(Sizes.iconSmall),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(Spacing.xxs))
        InfoNote(stringResource(R.string.voice_privacy), title = stringResource(R.string.voice_privacy_title), richText = true)
    }
}

@XenonScreenPreview
@Composable
private fun ChatContentPreview() {
    XenonTheme {
        ChatContent(
            ui = ChatViewModel.Ui(
                items = listOf(
                    ChatItem.User(1L, "Ringkasan bulan ini"),
                    ChatItem.Reply(
                        2L,
                        ToolReply.Summary(
                            period = SummaryPeriod.THIS_MONTH,
                            month = null,
                            income = Money(6_500_000L),
                            expense = Money(2_350_000L),
                            count = 18,
                            topCategory = "Makan",
                        ),
                    ),
                    ChatItem.User(3L, "Halo apa kabar"),
                    ChatItem.Reply(4L, ToolReply.Failure(Problem.NOT_UNDERSTOOD)),
                ),
            ),
            onDraft = {},
            onSend = {},
            onRemoteToggle = {},
            onGrantRemote = {},
            onDismissConsent = {},
            onClear = {},
            onConfirm = {},
            onDecline = {},
        )
    }
}
