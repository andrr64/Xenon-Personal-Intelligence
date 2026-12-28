package com.andreas.xenon.core.ui.components.input

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import com.andreas.xenon.R
import com.andreas.xenon.core.ui.theme.Sizes
import com.andreas.xenon.core.ui.theme.isLight

/** Pemilih tahun berbentuk pil kecil dengan menu. */
@Composable
fun YearPicker(years: List<Int>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        PillChip(
            label = selected.toString(),
            selected = true,
            onClick = { expanded = true },
            trailingIcon = Icons.Rounded.ExpandMore,
            contentDescription = stringResource(R.string.ui_year_picker_desc, selected),
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = MaterialTheme.shapes.medium,
            containerColor = if (MaterialTheme.colorScheme.isLight) {
                MaterialTheme.colorScheme.surfaceContainerLowest
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
            tonalElevation = Sizes.elevationNone,
            shadowElevation = Sizes.elevationNone,
            border = BorderStroke(Sizes.borderThin, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        ) {
            years.ifEmpty { listOf(selected) }.forEach { year ->
                DropdownMenuItem(
                    text = {
                        Text(
                            year.toString(),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (year == selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (year == selected) MaterialTheme.colorScheme.primary else Color.Unspecified,
                        )
                    },
                    onClick = {
                        onSelect(year)
                        expanded = false
                    },
                )
            }
        }
    }
}
