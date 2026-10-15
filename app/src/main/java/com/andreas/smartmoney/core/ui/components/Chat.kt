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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.andreas.smartmoney.core.ui.theme.Spacing

/**
 * Gelembung percakapan. Pesan pengguna rata kanan berlatar lavender; jawaban asisten rata kiri berlatar kartu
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
                .background(scheme.primaryContainer, MaterialTheme.shapes.large)
        } else {
            Modifier
                .fillMaxWidth(ASSISTANT_FRACTION)
                .background(scheme.surfaceContainerLowest, MaterialTheme.shapes.large)
                .border(1.dp, scheme.outlineVariant, MaterialTheme.shapes.large)
        }
        Column(
            bubble.padding(Spacing.md),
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
 * Kolom tulis pesan: satu field dengan tombol mikrofon (opsional) dan kirim di ujung kanan.
 * [onMic] null = mikrofon tidak tersedia dan tombolnya disembunyikan. Menempel di atas keyboard.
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
    Surface(modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.background) {
        AppTextField(
            value = value,
            onValueChange = onValueChange,
            label = label,
            placeholder = placeholder,
            singleLine = false,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { if (sendEnabled) onSend() }),
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onMic != null) {
                        ActionIcon(
                            icon = if (listening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = if (listening) micStopDescription else micStartDescription,
                            onClick = onMic,
                            tonal = listening,
                        )
                    }
                    ActionIcon(
                        icon = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = sendDescription,
                        onClick = onSend,
                        enabled = sendEnabled,
                    )
                }
            },
            modifier = Modifier
                .imePadding()
                .padding(horizontal = Spacing.gutter, vertical = Spacing.sm),
        )
    }
}

private val USER_BUBBLE_MAX = 280.dp
private const val ASSISTANT_FRACTION = 0.94f
