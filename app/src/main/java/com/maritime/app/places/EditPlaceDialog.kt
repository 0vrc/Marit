package com.maritime.app.places

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.maritime.app.R

/** Used for a new place and an existing one. [initialGroup] is the group's name, or null for none. */
@Composable
fun EditPlaceDialog(
    isNew: Boolean,
    initialName: String,
    initialGroup: String?,
    groups: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (name: String, groupName: String?) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var selected by rememberSaveable { mutableStateOf(initialGroup) }
    var newGroup by rememberSaveable { mutableStateOf("") }
    val group = newGroup.trim().ifEmpty { selected }
    val valid = isValidName(name) && (group == null || group.length <= MAX_NAME_LENGTH)
    val colors = MaterialTheme.colorScheme

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = { Text(stringResource(if (isNew) R.string.place_dialog_title_new else R.string.place_dialog_title_edit)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.place_name_label)) },
                    supportingText = { Text(stringResource(R.string.place_name_counter, name.trim().length, MAX_NAME_LENGTH)) },
                    isError = name.trim().length > MAX_NAME_LENGTH,
                    singleLine = true,
                )
                if (groups.isNotEmpty()) {
                    Text(stringResource(R.string.place_group_label), style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        groups.forEach { existing ->
                            val isSelected = newGroup.isBlank() && selected == existing
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    newGroup = ""
                                    selected = if (isSelected) null else existing
                                },
                                label = { Text(existing) },
                                leadingIcon = if (isSelected) {
                                    { Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) }
                                } else {
                                    null
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colors.surfaceVariant,
                                    selectedLabelColor = colors.onSurface,
                                    selectedLeadingIconColor = colors.onSurface,
                                    labelColor = colors.onSurfaceVariant,
                                ),
                            )
                        }
                    }
                    Text(stringResource(R.string.place_group_hint), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                OutlinedTextField(
                    value = newGroup,
                    onValueChange = { newGroup = it },
                    label = { Text(stringResource(R.string.place_group_new)) },
                    isError = newGroup.trim().length > MAX_NAME_LENGTH,
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name.trim(), group) }, enabled = valid) { Text(stringResource(R.string.place_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.place_cancel)) } },
    )
}
