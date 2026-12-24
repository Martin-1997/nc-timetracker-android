package com.zeitler_it.nc_timetracker_android.ui.timer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zeitler_it.nc_timetracker_android.R
import com.zeitler_it.nc_timetracker_android.data.api.dto.ProjectDto
import com.zeitler_it.nc_timetracker_android.data.api.dto.TagDto
import com.zeitler_it.nc_timetracker_android.ui.common.DateTimePickerButton
import com.zeitler_it.nc_timetracker_android.ui.common.formatDurationHms

@Composable
internal fun ProjectPicker(
    projects: List<ProjectDto>,
    selectedId: Int?,
    onSelected: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = stringResource(R.string.timer_project),
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedName = projects.firstOrNull { it.id == selectedId }?.name ?: placeholder

    Box(modifier = modifier) {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text(selectedName, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("—") }, onClick = {
                onSelected(null)
                expanded = false
            })
            projects.forEach { project ->
                DropdownMenuItem(
                    text = { Text(project.name) },
                    onClick = {
                        onSelected(project.id)
                        expanded = false
                    },
                )
            }
        }
    }
}

/** A button showing the selected tags; opens a picker. [onConfirm] gets tag ids, and with [allowNew] a new tag's name. */
@Composable
internal fun TagsPicker(
    allTags: List<TagDto>,
    selectedIds: Set<Int>,
    allowNew: Boolean,
    onConfirm: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = stringResource(R.string.timer_tags),
) {
    var showDialog by remember { mutableStateOf(false) }
    val selectedNames = allTags.filter { it.id in selectedIds }.map { it.name }
    val label = if (selectedNames.isEmpty()) placeholder else selectedNames.joinToString(", ")

    OutlinedButton(onClick = { showDialog = true }, modifier = modifier) {
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }

    if (showDialog) {
        TagsPickerDialog(
            allTags = allTags,
            selectedTagIds = selectedIds,
            allowNew = allowNew,
            onDismiss = { showDialog = false },
            onConfirm = { selectedIdsOrNames ->
                onConfirm(selectedIdsOrNames)
                showDialog = false
            },
        )
    }
}

@Composable
private fun TagsPickerDialog(
    allTags: List<TagDto>,
    selectedTagIds: Set<Int>,
    allowNew: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (List<String>) -> Unit,
) {
    var selected by remember { mutableStateOf(selectedTagIds) }
    var newTagName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.timer_tags)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                allTags.forEach { tag ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = selected.contains(tag.id),
                            onCheckedChange = { checked ->
                                selected = if (checked) selected + tag.id else selected - tag.id
                            },
                        )
                        Text(tag.name)
                    }
                }
                if (allowNew) {
                    OutlinedTextField(
                        value = newTagName,
                        onValueChange = { newTagName = it },
                        label = { Text(stringResource(R.string.tags_new_name)) },
                        singleLine = true,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val ids = selected.map { it.toString() }
                val extra = newTagName.trim().takeIf { allowNew && it.isNotEmpty() }?.let { listOf(it) } ?: emptyList()
                onConfirm(ids + extra)
            }) { Text(stringResource(R.string.timer_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

/** "Duration: 01:00:00", or that the end must be after the start. */
@Composable
private fun DurationHint(seconds: Long) {
    if (seconds > 0) {
        Text(
            text = stringResource(R.string.timer_duration, formatDurationHms(seconds)),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
    } else {
        Text(
            text = stringResource(R.string.timer_end_after_start),
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Suppress("LongMethod")
@Composable
internal fun TimerDialogs(viewModel: TimerViewModel) {
    val state = viewModel.uiState

    viewModel.editingNameDetails?.let { editState ->
        AlertDialog(
            onDismissRequest = viewModel::cancelEditingNameDetails,
            title = { Text(stringResource(R.string.timer_edit_entry)) },
            text = {
                Column {
                    OutlinedTextField(
                        value = editState.name,
                        onValueChange = { name -> viewModel.updateEditingNameDetails { it.copy(name = name) } },
                        label = { Text(stringResource(R.string.timer_name)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { viewModel.saveNameDetails() }),
                    )
                    OutlinedTextField(
                        value = editState.details,
                        onValueChange = { details -> viewModel.updateEditingNameDetails { it.copy(details = details) } },
                        label = { Text(stringResource(R.string.timer_details)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { viewModel.saveNameDetails() }),
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            },
            confirmButton = { Button(onClick = viewModel::saveNameDetails) { Text(stringResource(R.string.timer_save)) } },
            dismissButton = {
                TextButton(onClick = viewModel::cancelEditingNameDetails) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }

    viewModel.editingTime?.let { editState ->
        AlertDialog(
            onDismissRequest = viewModel::cancelEditingTime,
            title = { Text(stringResource(R.string.timer_edit_time)) },
            text = {
                Column {
                    Text(stringResource(R.string.timer_start_time))
                    DateTimePickerButton(
                        value = editState.start,
                        onValueChanged = { start -> viewModel.updateEditingTime { it.copy(start = start) } },
                    )
                    Text(stringResource(R.string.timer_end_time), modifier = Modifier.padding(top = 8.dp))
                    DateTimePickerButton(
                        value = editState.end,
                        onValueChanged = { end -> viewModel.updateEditingTime { it.copy(end = end) } },
                    )
                    DurationHint(editState.durationSeconds)
                }
            },
            confirmButton = {
                Button(onClick = viewModel::saveEditingTime, enabled = editState.durationSeconds > 0) {
                    Text(stringResource(R.string.timer_save))
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cancelEditingTime) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }

    viewModel.manualEntry?.let { entry ->
        AlertDialog(
            onDismissRequest = viewModel::cancelManualEntry,
            title = { Text(stringResource(R.string.timer_add_entry)) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(
                        value = entry.name,
                        onValueChange = { name -> viewModel.updateManualEntry { it.copy(name = name) } },
                        label = { Text(stringResource(R.string.timer_what_did_you_work_on)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { viewModel.saveManualEntry() }),
                    )
                    OutlinedTextField(
                        value = entry.details,
                        onValueChange = { details -> viewModel.updateManualEntry { it.copy(details = details) } },
                        label = { Text(stringResource(R.string.timer_details_optional)) },
                        singleLine = true,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    Text(stringResource(R.string.timer_project), modifier = Modifier.padding(top = 8.dp))
                    ProjectPicker(
                        projects = state.projects,
                        selectedId = entry.projectId,
                        onSelected = { id -> viewModel.updateManualEntry { it.copy(projectId = id) } },
                        placeholder = stringResource(R.string.timer_no_project),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(stringResource(R.string.timer_tags), modifier = Modifier.padding(top = 8.dp))
                    TagsPicker(
                        allTags = state.tags,
                        selectedIds = entry.tagIds,
                        allowNew = false,
                        onConfirm = { ids ->
                            viewModel.updateManualEntry { it.copy(tagIds = ids.mapNotNull(String::toIntOrNull).toSet()) }
                        },
                        placeholder = stringResource(R.string.timer_no_tags),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(stringResource(R.string.timer_start_time), modifier = Modifier.padding(top = 8.dp))
                    DateTimePickerButton(
                        value = entry.start,
                        onValueChanged = { start -> viewModel.updateManualEntry { it.copy(start = start) } },
                    )
                    Text(stringResource(R.string.timer_end_time), modifier = Modifier.padding(top = 8.dp))
                    DateTimePickerButton(
                        value = entry.end,
                        onValueChanged = { end -> viewModel.updateManualEntry { it.copy(end = end) } },
                    )
                    DurationHint(entry.durationSeconds)
                }
            },
            confirmButton = {
                Button(onClick = viewModel::saveManualEntry, enabled = entry.durationSeconds > 0) {
                    Text(stringResource(R.string.timer_add_entry))
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cancelManualEntry) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }

    viewModel.pendingDelete?.let { item ->
        AlertDialog(
            onDismissRequest = viewModel::cancelDelete,
            title = { Text(stringResource(R.string.timer_delete_confirm_title)) },
            text = { Text(stringResource(R.string.timer_delete_confirm_message, item.name)) },
            confirmButton = {
                Button(onClick = viewModel::confirmDelete) { Text(stringResource(R.string.common_confirm)) }
            },
            dismissButton = { TextButton(onClick = viewModel::cancelDelete) { Text(stringResource(R.string.common_cancel)) } },
        )
    }
}
