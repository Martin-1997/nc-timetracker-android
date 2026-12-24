package com.zeitler_it.nc_timetracker_android.ui.timer

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.zeitler_it.nc_timetracker_android.R
import com.zeitler_it.nc_timetracker_android.data.api.dto.WorkIntervalItemDto
import com.zeitler_it.nc_timetracker_android.ui.common.DateRangeRow
import com.zeitler_it.nc_timetracker_android.ui.common.formatDurationHms
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val CLOCK_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/** HH:MM in the phone's local time. */
private fun formatClock(epochSecond: Long): String =
    CLOCK_FORMATTER.format(Instant.ofEpochSecond(epochSecond).atZone(ZoneId.systemDefault()))

private fun timeRange(item: WorkIntervalItemDto): String {
    val start = formatClock(item.start)
    return if (item.running == 1) "$start –" else "$start – ${formatClock(item.start + (item.duration ?: 0))}"
}

@Composable
fun TimerScreen(
    modifier: Modifier = Modifier,
    viewModel: TimerViewModel = hiltViewModel(),
) {
    val state = viewModel.uiState

    LazyColumn(modifier = modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item {
            Column(modifier = Modifier.padding(top = 16.dp)) {
                state.runningEntry?.let { RunningCard(it, viewModel) }
                StartBar(viewModel)
                AddEntryRow(viewModel)
                DateRangeRow(
                    from = viewModel.rangeFrom,
                    to = viewModel.rangeTo,
                    onFromChanged = viewModel::onRangeFromChanged,
                    onToChanged = viewModel::onRangeToChanged,
                    onPreset = viewModel::applyPreset,
                    onRefresh = viewModel::refresh,
                )
                if (viewModel.hasFoldableGroups()) {
                    val allFolded = viewModel.allFolded()
                    TextButton(onClick = { viewModel.setAllFolded(!allFolded) }) {
                        Icon(
                            if (allFolded) Icons.AutoMirrored.Filled.KeyboardArrowRight else Icons.Filled.KeyboardArrowDown,
                            contentDescription = null,
                        )
                        Text(stringResource(if (allFolded) R.string.timer_unfold_all else R.string.timer_fold_all))
                    }
                }
                state.errorMessage?.let {
                    Text(text = it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
                }
                if (state.isLoading && state.days.isEmpty()) {
                    CircularProgressIndicator(modifier = Modifier.padding(top = 32.dp))
                }
            }
        }

        state.days.forEach { day ->
            item(key = "day-${day.label}") {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
                ) {
                    Text(text = day.label, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = formatDurationHms(viewModel.totalOf(day.entries)),
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 12.dp),
                    )
                }
                HorizontalDivider()
            }
            day.groups.forEach { group ->
                if (group.isFoldable) {
                    item(key = "group-${day.label}-${group.name}") {
                        GroupRow(day, group, viewModel)
                        HorizontalDivider()
                    }
                }
                if (!viewModel.isFolded(day, group)) {
                    items(group.children, key = { it.id }) { workItem ->
                        WorkIntervalRow(workItem, inGroup = group.isFoldable, viewModel = viewModel)
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    TimerDialogs(viewModel)
}

/** The running entry: editable name, project and tags, its live time, and Stop. */
@Composable
private fun RunningCard(
    entry: WorkIntervalItemDto,
    viewModel: TimerViewModel,
) {
    val state = viewModel.uiState
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RunningDot()
                OutlinedTextField(
                    value = viewModel.runningNameDraft ?: entry.name,
                    onValueChange = viewModel::onRunningNameChanged,
                    label = { Text(stringResource(R.string.timer_running)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { viewModel.commitRunningName() }),
                    modifier =
                        Modifier
                            .weight(1f)
                            .padding(start = 8.dp)
                            .onFocusChanged { if (!it.isFocused) viewModel.commitRunningName() },
                )
            }
            Row(modifier = Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ProjectPicker(
                    projects = state.projects,
                    selectedId = entry.projectId,
                    onSelected = { viewModel.updateProject(entry, it) },
                    modifier = Modifier.weight(1f),
                )
                TagsPicker(
                    allTags = state.tags,
                    selectedIds = entry.tags.map { it.id }.toSet(),
                    allowNew = false,
                    onConfirm = { viewModel.updateTags(entry, it) },
                    modifier = Modifier.weight(1f),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = formatDurationHms(state.liveElapsedSeconds),
                        style = MaterialTheme.typography.headlineSmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.timer_running_since, formatClock(entry.start)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Button(onClick = viewModel::stopTimer) {
                    Icon(Icons.Filled.Pause, contentDescription = null)
                    Text(stringResource(R.string.timer_stop), modifier = Modifier.padding(start = 4.dp))
                }
            }
        }
    }
}

@Composable
private fun RunningDot() {
    val transition = rememberInfiniteTransition(label = "running-dot")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = PULSE_MIN_ALPHA,
        animationSpec = infiniteRepeatable(tween(PULSE_MS), RepeatMode.Reverse),
        label = "running-dot-alpha",
    )
    Box(
        modifier =
            Modifier
                .size(12.dp)
                .alpha(alpha)
                .background(MaterialTheme.colorScheme.error, CircleShape),
    )
}

/** Name, project and tags for the next timer; while one runs, starting it switches tasks (#298). */
@Composable
private fun StartBar(viewModel: TimerViewModel) {
    val state = viewModel.uiState
    val next = viewModel.newTimer
    val isRunning = state.isRunning
    OutlinedCard(
        modifier = Modifier.fillMaxWidth().padding(top = if (isRunning) 8.dp else 0.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            OutlinedTextField(
                value = next.name,
                onValueChange = { name -> viewModel.updateNewTimer { it.copy(name = name) } },
                label = {
                    Text(stringResource(if (isRunning) R.string.timer_switch_to else R.string.timer_what_are_you_working_on))
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { viewModel.startFromBar() }),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(modifier = Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ProjectPicker(
                    projects = state.projects,
                    selectedId = next.projectId,
                    onSelected = { id -> viewModel.updateNewTimer { it.copy(projectId = id) } },
                    modifier = Modifier.weight(1f),
                )
                TagsPicker(
                    allTags = state.tags,
                    selectedIds = next.tagIds,
                    allowNew = false,
                    onConfirm = { ids -> viewModel.updateNewTimer { it.copy(tagIds = ids.mapNotNull(String::toIntOrNull).toSet()) } },
                    modifier = Modifier.weight(1f),
                )
            }
            val label = stringResource(if (isRunning) R.string.timer_switch else R.string.timer_start)
            if (isRunning) {
                OutlinedButton(onClick = viewModel::startFromBar, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Text(label, modifier = Modifier.padding(start = 4.dp))
                }
                Text(
                    text = stringResource(R.string.timer_switch_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Button(onClick = viewModel::startFromBar, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Text(label, modifier = Modifier.padding(start = 4.dp))
                }
            }
        }
    }
}

@Composable
private fun AddEntryRow(viewModel: TimerViewModel) {
    Column(modifier = Modifier.padding(vertical = 8.dp)) {
        OutlinedButton(onClick = { viewModel.openManualEntry() }) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Text(stringResource(R.string.timer_add_entry_manually), modifier = Modifier.padding(start = 4.dp))
        }
        Text(
            text = stringResource(R.string.timer_add_entry_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** A group of same-name entries of a day: resume, fold toggle, count and subtotal. */
@Composable
private fun GroupRow(
    day: DayGroup,
    group: NameGroup,
    viewModel: TimerViewModel,
) {
    val folded = viewModel.isFolded(day, group)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        IconButton(onClick = { viewModel.resume(group.children.first()) }) {
            Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.timer_resume))
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
                Modifier
                    .weight(1f)
                    .clickable { viewModel.toggleFolded(day, group) }
                    .padding(vertical = 8.dp),
        ) {
            Icon(
                if (folded) Icons.AutoMirrored.Filled.KeyboardArrowRight else Icons.Filled.KeyboardArrowDown,
                contentDescription = stringResource(if (folded) R.string.timer_unfold else R.string.timer_fold),
            )
            Text(
                text = group.name,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Text(
                text = group.children.size.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier =
                    Modifier
                        .padding(start = 8.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(12.dp))
                        .padding(horizontal = 8.dp),
            )
        }
        Text(
            text = formatDurationHms(viewModel.totalOf(group.children)),
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
    }
}

@Composable
private fun WorkIntervalRow(
    item: WorkIntervalItemDto,
    inGroup: Boolean,
    viewModel: TimerViewModel,
) {
    val isRunning = item.running == 1
    val background =
        when {
            item.id == viewModel.highlightId -> MaterialTheme.colorScheme.tertiaryContainer
            isRunning -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.surface
        }
    Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).background(background)) {
        if (inGroup) {
            Spacer(
                modifier =
                    Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.primaryContainer),
            )
        }
        Column(modifier = Modifier.weight(1f).padding(vertical = 8.dp, horizontal = if (inGroup) 8.dp else 0.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isRunning) {
                    IconButton(onClick = viewModel::stopTimer) {
                        Icon(Icons.Filled.Pause, contentDescription = stringResource(R.string.timer_stop))
                    }
                } else {
                    IconButton(onClick = { viewModel.resume(item) }) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.timer_resume))
                    }
                }
                Column(
                    modifier =
                        Modifier
                            .weight(1f)
                            .clickable { viewModel.openEditNameDetails(item) },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(text = item.name, modifier = Modifier.weight(1f, fill = false))
                        if (isRunning) RunningBadge()
                    }
                    item.details?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(onClick = { viewModel.requestDelete(item) }) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.common_delete))
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                ProjectPicker(
                    projects = viewModel.uiState.projects,
                    selectedId = item.projectId,
                    onSelected = { viewModel.updateProject(item, it) },
                    modifier = Modifier.weight(1f),
                )
                TagsPicker(
                    allTags = viewModel.uiState.tags,
                    selectedIds = item.tags.map { it.id }.toSet(),
                    allowNew = true,
                    onConfirm = { viewModel.updateTags(item, it) },
                    modifier = Modifier.weight(1f),
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                Column(
                    modifier =
                        Modifier
                            .weight(1f)
                            .clickable(enabled = !isRunning) { viewModel.openEditTime(item) }
                            .padding(vertical = 4.dp),
                ) {
                    Text(text = timeRange(item), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = formatDurationHms(viewModel.elapsed(item)),
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                val status = viewModel.costStatus[item.id]
                OutlinedTextField(
                    value = viewModel.costDraft(item),
                    onValueChange = { viewModel.onCostDraftChanged(item, it) },
                    label = { Text(stringResource(R.string.timer_cost)) },
                    singleLine = true,
                    isError = status == CostStatus.ERROR,
                    supportingText =
                        if (status == CostStatus.SUCCESS) {
                            { Text(stringResource(R.string.timer_cost_saved)) }
                        } else {
                            null
                        },
                    modifier =
                        Modifier
                            .width(COST_FIELD_WIDTH.dp)
                            .onFocusChanged { focusState ->
                                if (!focusState.isFocused) viewModel.commitCost(item)
                            },
                )
            }
        }
    }
}

@Composable
private fun RunningBadge() {
    Text(
        text = stringResource(R.string.timer_running),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onPrimary,
        modifier =
            Modifier
                .padding(start = 6.dp)
                .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

private const val PULSE_MIN_ALPHA = 0.3f
private const val PULSE_MS = 750
private const val COST_FIELD_WIDTH = 110
