package com.andreas.smartmoney.core.ui.components

import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.andreas.smartmoney.core.ui.theme.shape

/**
 * Field teks dengan saran dari [suggestions] yang cocok dengan isinya. Pengguna tetap bebas mengetik nilai baru;
 * saran hanya muncul bila ada yang cocok dan belum sama persis dengan isi field. Dipakai untuk kreditur.
 */
@Composable
fun SuggestField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    suggestions: List<String>,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    supportingText: String? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    val query = value.trim()
    val matches = remember(query, suggestions) {
        suggestions.filter { it.contains(query, ignoreCase = true) && !it.equals(query, ignoreCase = true) }
    }
    val open = expanded && matches.isNotEmpty()
    ExposedDropdownMenuBox(
        expanded = open,
        onExpandedChange = { expanded = it },
        modifier = modifier,
    ) {
        AppTextField(
            value = value,
            onValueChange = {
                onValueChange(it)
                expanded = true
            },
            label = label,
            placeholder = placeholder,
            supportingText = supportingText,
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryEditable, enabled = true),
        )
        ExposedDropdownMenu(
            expanded = open,
            onDismissRequest = { expanded = false },
            shape = MaterialTheme.shapes.medium,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        ) {
            matches.forEach { name ->
                DropdownMenuItem(
                    text = { Text(name) },
                    onClick = {
                        onValueChange(name)
                        expanded = false
                    },
                )
            }
        }
    }
}
