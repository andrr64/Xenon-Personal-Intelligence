package com.andreas.xenon.core.ui.components.layout

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import com.andreas.xenon.R
import com.andreas.xenon.core.ui.theme.BadgeSize
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.components.feedback.IconBadge

/**
 * Baris yang bisa digeser ke kiri untuk menghapus. Pemanggil menampilkan "Urungkan" setelahnya.
 * Aksi hapus juga tersedia sebagai aksi aksesibilitas.
 */
@Composable
fun SwipeToDeleteRow(
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    background: Color = MaterialTheme.colorScheme.background,
    content: @Composable () -> Unit,
) {
    val deleteLabel = stringResource(R.string.ui_swipe_delete_action)
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onDelete()
                true
            } else {
                false
            }
        },
    )
    SwipeToDismissBox(
        state = state,
        modifier = modifier.semantics {
            customActions = listOf(CustomAccessibilityAction(deleteLabel) { onDelete(); true })
        },
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.errorContainer).padding(end = Spacing.xxl),
                contentAlignment = Alignment.CenterEnd,
            ) {
                IconBadge(Icons.Rounded.Delete, MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.onError, size = BadgeSize.Small)
            }
        },
        content = { Box(Modifier.background(background)) { content() } },
    )
}
