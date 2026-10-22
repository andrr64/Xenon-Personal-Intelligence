package com.andreas.smartmoney.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.core.ui.theme.isLight

private val UserBubbleShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp)
private val ComposerPillShape = RoundedCornerShape(28.dp)

/**
 * Gelembung percakapan. Pesan pengguna rata kanan berlatar pastel sky; jawaban asisten rata kiri berlatar kartu
 * dan selebar [widgetFraction] layar agar widget hasil (kartu, ubin) punya ruang. [content] bebas: teks atau widget.
 */
@Composable
fun ChatBubble(
    fromUser: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth(), horizontalArrangement = if (fromUser) Arrangement.End else Arrangement.Start) {
        val bubble = if (fromUser) {
            Modifier
                .widthIn(max = USER_BUBBLE_MAX)
                .background(scheme.primaryContainer, UserBubbleShape)
        } else {
            Modifier
                .fillMaxWidth(ASSISTANT_FRACTION)
                .background(scheme.surfaceContainerLowest, MaterialTheme.shapes.large)
                .border(1.dp, scheme.outlineVariant, MaterialTheme.shapes.large)
        }
        Column(
            bubble.padding(Spacing.md + Spacing.xxs),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            content = content,
        )
    }
}

/** Teks di dalam [ChatBubble] dengan warna yang sesuai pengirim. */
@Composable
fun ChatBubbleText(text: String, fromUser: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Text(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium,
        color = if (fromUser) scheme.onPrimaryContainer else scheme.onSurface,
    )
}

/**
 * Kolom tulis pesan bergaya Gemini Mobile: kapsul mengambang (floating pill) tanpa garis kotak field,
 * dengan tombol mikrofon dan tombol kirim bulat beraksen di sisi kanan.
 */
@Composable
fun ChatComposer(
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    label: String,
    placeholder: String,
    sendDescription: String,
    modifier: Modifier = Modifier,
    sendEnabled: Boolean = value.isNotBlank(),
    onMic: (() -> Unit)? = null,
    listening: Boolean = false,
    micStartDescription: String = "",
    micStopDescription: String = "",
) {
    val scheme = MaterialTheme.colorScheme
    val light = scheme.isLight
    val pillContainer = if (light) scheme.surfaceContainerLowest else scheme.surfaceContainer
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .imePadding()
            .padding(horizontal = Spacing.gutter, vertical = Spacing.sm),
        shape = ComposerPillShape,
        color = pillContainer,
        border = androidx.compose.foundation.BorderStroke(1.dp, scheme.outlineVariant),
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(placeholder, color = scheme.outline) },
            singleLine = false,
            maxLines = 4,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { if (sendEnabled) onSend() }),
            shape = ComposerPillShape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                disabledContainerColor = Color.Transparent,
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
                disabledBorderColor = Color.Transparent,
            ),
            trailingIcon = {
                Row(
                    modifier = Modifier.padding(end = Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    if (onMic != null) {
                        ActionIcon(
                            icon = if (listening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = if (listening) micStopDescription else micStartDescription,
                            onClick = onMic,
                            tonal = listening,
                        )
                    }
                    IconButton(
                        onClick = onSend,
                        enabled = sendEnabled,
                        modifier = Modifier.size(40.dp),
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = if (sendEnabled) scheme.primary else scheme.surfaceContainerHigh,
                            contentColor = if (sendEnabled) scheme.onPrimary else scheme.outline,
                            disabledContainerColor = scheme.surfaceContainerHigh,
                            disabledContentColor = scheme.outline,
                        ),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Send,
                            contentDescription = sendDescription,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = label },
        )
    }
}

private val USER_BUBBLE_MAX = 280.dp
private const val ASSISTANT_FRACTION = 0.94f
