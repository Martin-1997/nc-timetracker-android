package com.zeitler_it.nc_timetracker_android.ui.timer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zeitler_it.nc_timetracker_android.data.api.dto.ProjectDto
import com.zeitler_it.nc_timetracker_android.data.api.dto.TagDto
import com.zeitler_it.nc_timetracker_android.data.api.dto.WorkIntervalItemDto
import com.zeitler_it.nc_timetracker_android.data.local.FoldedGroupsStore
import com.zeitler_it.nc_timetracker_android.data.repository.NO_DESCRIPTION
import com.zeitler_it.nc_timetracker_android.data.repository.ProjectsRepository
import com.zeitler_it.nc_timetracker_android.data.repository.TagsRepository
import com.zeitler_it.nc_timetracker_android.data.repository.TimerRepository
import com.zeitler_it.nc_timetracker_android.ui.common.formatCents
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import javax.inject.Inject

enum class CostStatus { SUCCESS, ERROR }

/** Entries of one day with the same name, newest first. */
data class NameGroup(
    val name: String,
    val children: List<WorkIntervalItemDto>,
) {
    val isFoldable: Boolean get() = children.size > 1
}

/** A day of the list; groups are ordered by their newest entry. */
data class DayGroup(
    val label: String,
    val groups: List<NameGroup>,
) {
    val entries: List<WorkIntervalItemDto> get() = groups.flatMap { it.children }
}

data class TimerUiState(
    val days: List<DayGroup> = emptyList(),
    // The running entry with its tags from the list; if it started before
    // the shown range, the server's plain entry without tags.
    val runningEntry: WorkIntervalItemDto? = null,
    // "now" on the server's clock, ticking every second while a timer runs
    val nowEpochSecond: Long = Instant.now().epochSecond,
    val projects: List<ProjectDto> = emptyList(),
    val tags: List<TagDto> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
) {
    val isRunning: Boolean get() = runningEntry != null
    val liveElapsedSeconds: Long get() = runningEntry?.let { (nowEpochSecond - it.start).coerceAtLeast(0) } ?: 0
}

/** The next timer's name, project and tags (the start bar). */
data class NewTimerState(
    val name: String = "",
    val projectId: Int? = null,
    val tagIds: Set<Int> = emptySet(),
)

data class EditNameDetailsState(
    val item: WorkIntervalItemDto,
    val name: String,
    val details: String,
)

data class EditTimeState(
    val item: WorkIntervalItemDto,
    val start: Instant,
    val end: Instant,
) {
    val durationSeconds: Long get() = end.epochSecond - start.epochSecond
}

data class ManualEntryState(
    val name: String = "",
    val details: String = "",
    val projectId: Int? = null,
    val tagIds: Set<Int> = emptySet(),
    val start: Instant,
    val end: Instant,
) {
    val durationSeconds: Long get() = end.epochSecond - start.epochSecond
}

@Suppress("TooManyFunctions")
@HiltViewModel
class TimerViewModel
    @Inject
    constructor(
        private val timerRepository: TimerRepository,
        private val projectsRepository: ProjectsRepository,
        private val tagsRepository: TagsRepository,
        private val foldedGroupsStore: FoldedGroupsStore,
    ) : ViewModel() {
        var uiState by mutableStateOf(TimerUiState())
            private set

        var newTimer by mutableStateOf(NewTimerState())
            private set

        /** The running entry's name while it's being edited; null when not edited. */
        var runningNameDraft by mutableStateOf<String?>(null)
            private set

        /** A just added entry, highlighted for a moment. */
        var highlightId by mutableStateOf<Int?>(null)
            private set

        /** Folded groups, as "<day label>\u0000<name>" keys; groups are unfolded unless listed. */
        var foldedKeys by mutableStateOf(foldedGroupsStore.read())
            private set

        var rangeFrom by mutableStateOf(Instant.now().minus(DEFAULT_RANGE_DAYS, ChronoUnit.DAYS))
            private set

        var rangeTo by mutableStateOf(Instant.now())
            private set

        // Until the user explicitly picks a range (preset or date field), the
        // Timer screen shows a "live" window that must keep sliding forward
        // with real time. Otherwise an interval started after this
        // ViewModel's construction — i.e. any interval in a normal session —
        // ends up past the frozen `rangeTo` the moment it's stopped, and the
        // periodic sync poll (see startSyncPolling) silently drops it from
        // the list even though it's gone from the server's `running` array.
        private var isLiveRange = true

        var costDrafts by mutableStateOf<Map<Int, String>>(emptyMap())
            private set

        var costStatus by mutableStateOf<Map<Int, CostStatus>>(emptyMap())
            private set

        var editingNameDetails by mutableStateOf<EditNameDetailsState?>(null)
            private set

        var editingTime by mutableStateOf<EditTimeState?>(null)
            private set

        var manualEntry by mutableStateOf<ManualEntryState?>(null)
            private set

        var pendingDelete by mutableStateOf<WorkIntervalItemDto?>(null)
            private set

        private var tickerJob: Job? = null
        private var highlightJob: Job? = null

        init {
            refresh()
            startSyncPolling()
            viewModelScope.launch {
                runCatching { projectsRepository.getProjects() }
                    .onSuccess { uiState = uiState.copy(projects = it) }
            }
            viewModelScope.launch {
                runCatching { tagsRepository.getTags() }
                    .onSuccess { uiState = uiState.copy(tags = it) }
            }
        }

        /**
         * The timer can be started/stopped from another client (browser, a
         * different device) at any time, so this screen polls the server so a
         * change made elsewhere shows up without a manual refresh.
         */
        private fun startSyncPolling() {
            viewModelScope.launch {
                while (true) {
                    delay(SYNC_POLL_INTERVAL_MS)
                    refresh()
                }
            }
        }

        // --- Date range

        fun applyPreset(range: Pair<Instant, Instant>) {
            isLiveRange = false
            rangeFrom = range.first
            rangeTo = range.second
            refresh()
        }

        fun onRangeFromChanged(value: Instant) {
            isLiveRange = false
            rangeFrom = value
        }

        fun onRangeToChanged(value: Instant) {
            isLiveRange = false
            rangeTo = value
        }

        // --- Loading

        fun refresh() {
            viewModelScope.launch { load() }
        }

        /** Loads the entries; false if that failed. */
        private suspend fun load(): Boolean {
            if (isLiveRange) {
                rangeFrom = Instant.now().minus(DEFAULT_RANGE_DAYS, ChronoUnit.DAYS)
                rangeTo = Instant.now()
            }
            uiState = uiState.copy(isLoading = true)
            return runCatching { timerRepository.getWorkIntervals(rangeFrom, rangeTo) }
                .onSuccess { response ->
                    val days =
                        response.days.map { (label, nameGroups) ->
                            val groups =
                                nameGroups
                                    .map { (name, group) -> NameGroup(name, group.children.sortedByDescending { it.start }) }
                                    .filter { it.children.isNotEmpty() }
                                    .sortedByDescending { it.children.first().start }
                            DayGroup(label, groups)
                        }
                    val running = response.running.firstOrNull()
                    val runningEntry =
                        running?.let { r ->
                            days.firstNotNullOfOrNull { day -> day.entries.firstOrNull { it.id == r.id } }
                                ?: WorkIntervalItemDto(
                                    id = r.id,
                                    name = r.name,
                                    details = r.details,
                                    projectId = r.projectId,
                                    running = 1,
                                    start = r.start,
                                    userUid = r.userUid,
                                    cost = r.cost,
                                )
                        }
                    uiState =
                        uiState.copy(
                            days = days,
                            runningEntry = runningEntry,
                            isLoading = false,
                            errorMessage = null,
                        )
                    setupTicker(if (runningEntry != null) response.now else null)
                }.onFailure { uiState = uiState.copy(isLoading = false, errorMessage = it.message) }
                .isSuccess
        }

        /** Ticks "now" every second while a timer runs, corrected by the server clock's skew. */
        private fun setupTicker(serverNow: Long?) {
            tickerJob?.cancel()
            tickerJob = null
            val skew = if (serverNow != null && serverNow > 0) Instant.now().epochSecond - serverNow else 0
            uiState = uiState.copy(nowEpochSecond = Instant.now().epochSecond - skew)
            if (serverNow == null) return
            tickerJob =
                viewModelScope.launch {
                    while (true) {
                        uiState = uiState.copy(nowEpochSecond = Instant.now().epochSecond - skew)
                        delay(TICKER_INTERVAL_MS)
                    }
                }
        }

        private fun showError(error: Throwable) {
            uiState = uiState.copy(errorMessage = error.message)
        }

        fun dismissError() {
            uiState = uiState.copy(errorMessage = null)
        }

        // --- Durations

        /** Seconds of an entry; a running entry counts with its live elapsed time. */
        fun elapsed(item: WorkIntervalItemDto): Long =
            if (item.running == 1) {
                (uiState.nowEpochSecond - item.start).coerceAtLeast(0)
            } else {
                (item.duration ?: 0).toLong()
            }

        fun totalOf(items: List<WorkIntervalItemDto>): Long = items.sumOf { elapsed(it) }

        // --- Folding

        private fun groupKey(
            day: DayGroup,
            group: NameGroup,
        ) = "${day.label}\u0000${group.name}"

        fun isFolded(
            day: DayGroup,
            group: NameGroup,
        ): Boolean = group.isFoldable && groupKey(day, group) in foldedKeys

        fun toggleFolded(
            day: DayGroup,
            group: NameGroup,
        ) {
            val key = groupKey(day, group)
            foldedKeys = if (key in foldedKeys) foldedKeys - key else foldedKeys + key
            foldedGroupsStore.write(foldedKeys)
        }

        /** Keys of the shown groups that can fold (more than one entry). */
        private fun foldableKeys(): List<String> =
            uiState.days.flatMap { day -> day.groups.filter { it.isFoldable }.map { groupKey(day, it) } }

        fun hasFoldableGroups(): Boolean = foldableKeys().isNotEmpty()

        fun allFolded(): Boolean {
            val foldable = foldableKeys()
            return foldable.isNotEmpty() && foldable.all { it in foldedKeys }
        }

        fun setAllFolded(folded: Boolean) {
            val shown = foldableKeys().toSet()
            val others = foldedKeys.filter { it !in shown }
            foldedKeys = if (folded) others + shown else others
            foldedGroupsStore.write(foldedKeys)
        }

        // --- Start bar, running timer, task switching

        fun updateNewTimer(transform: (NewTimerState) -> NewTimerState) {
            newTimer = transform(newTimer)
        }

        /** Starts the next timer; a running one is stopped first, keeping its name (#298). */
        fun startFromBar() {
            viewModelScope.launch {
                if (uiState.isRunning && !stop()) return@launch
                val next = newTimer
                if (start(next.name.trim().ifEmpty { NO_DESCRIPTION }, next.projectId, next.tagIds.map { it.toString() })) {
                    newTimer = NewTimerState()
                }
            }
        }

        fun onRunningNameChanged(value: String) {
            runningNameDraft = value
        }

        fun commitRunningName() {
            viewModelScope.launch { renameRunning(reload = true) }
        }

        /** Saves a changed name of the running entry; false if that failed. */
        private suspend fun renameRunning(reload: Boolean): Boolean {
            val name = runningNameDraft
            runningNameDraft = null
            val entry = uiState.runningEntry
            if (name == null || entry == null || name.trim() == entry.name) return true
            return runCatching {
                timerRepository.updateNameDetails(entry.id, name.trim().ifEmpty { NO_DESCRIPTION }, entry.details ?: "")
            }.onSuccess { if (reload) load() }
                .onFailure(::showError)
                .isSuccess
        }

        fun stopTimer() {
            viewModelScope.launch { stop() }
        }

        /** true if the timer stopped. A name still being edited is saved first. */
        private suspend fun stop(): Boolean {
            if (!renameRunning(reload = false)) return false
            // "no description": the entry keeps its name
            return runCatching { timerRepository.stopTimer(NO_DESCRIPTION) }
                .onSuccess { load() }
                .onFailure(::showError)
                .isSuccess
        }

        /** true if the timer started. */
        private suspend fun start(
            name: String,
            projectId: Int?,
            tagIds: List<String>,
        ): Boolean =
            runCatching { timerRepository.startTimer(name, projectId, tagIds) }
                .onSuccess { load() }
                .onFailure(::showError)
                .isSuccess

        fun resume(item: WorkIntervalItemDto) {
            viewModelScope.launch {
                if (uiState.isRunning && !stop()) return@launch
                start(item.name, item.projectId, item.tags.map { it.id.toString() })
            }
        }

        // --- Entry edits

        fun openEditNameDetails(item: WorkIntervalItemDto) {
            editingNameDetails = EditNameDetailsState(item, item.name, item.details ?: "")
        }

        fun updateEditingNameDetails(transform: (EditNameDetailsState) -> EditNameDetailsState) {
            editingNameDetails = editingNameDetails?.let(transform)
        }

        fun cancelEditingNameDetails() {
            editingNameDetails = null
        }

        fun saveNameDetails() {
            val state = editingNameDetails ?: return
            viewModelScope.launch {
                runCatching { timerRepository.updateNameDetails(state.item.id, state.name, state.details) }
                    .onSuccess {
                        editingNameDetails = null
                        load()
                    }.onFailure(::showError)
            }
        }

        fun updateProject(
            item: WorkIntervalItemDto,
            projectId: Int?,
        ) {
            viewModelScope.launch {
                runCatching { timerRepository.updateProject(item.id, projectId) }
                    .onSuccess { load() }
                    .onFailure(::showError)
            }
        }

        fun updateTags(
            item: WorkIntervalItemDto,
            tagIdsOrNames: List<String>,
        ) {
            viewModelScope.launch {
                runCatching { timerRepository.updateTags(item.id, tagIdsOrNames) }
                    .onSuccess { load() }
                    .onFailure(::showError)
            }
        }

        fun openEditTime(item: WorkIntervalItemDto) {
            if (item.running == 1) return
            editingTime =
                EditTimeState(
                    item = item,
                    start = Instant.ofEpochSecond(item.start),
                    end = Instant.ofEpochSecond(item.start + (item.duration ?: 0)),
                )
        }

        fun updateEditingTime(transform: (EditTimeState) -> EditTimeState) {
            editingTime = editingTime?.let(transform)
        }

        fun cancelEditingTime() {
            editingTime = null
        }

        fun saveEditingTime() {
            val state = editingTime ?: return
            if (state.durationSeconds <= 0) return
            viewModelScope.launch {
                runCatching { timerRepository.updateTime(state.item.id, state.start, state.end) }
                    .onSuccess {
                        editingTime = null
                        load()
                    }.onFailure(::showError)
            }
        }

        // --- Manual entry

        /**
         * Default times: until now (rounded down to 5 minutes), from the end
         * of today's last finished entry, or one hour.
         */
        fun openManualEntry(zone: ZoneId = ZoneId.systemDefault()) {
            val now = Instant.now().truncatedTo(ChronoUnit.MINUTES)
            val minute = now.atZone(zone).minute
            val end = now.minus((minute % MANUAL_ROUND_MINUTES).toLong(), ChronoUnit.MINUTES)
            val todayStart =
                end
                    .atZone(zone)
                    .toLocalDate()
                    .atStartOfDay(zone)
                    .toEpochSecond()
            val lastEnd =
                allEntries()
                    .filter { it.running != 1 && it.start >= todayStart }
                    .maxOfOrNull { it.start + (it.duration ?: 0) }
            val start =
                if (lastEnd != null && lastEnd > 0 && lastEnd < end.epochSecond) {
                    Instant.ofEpochSecond(lastEnd)
                } else {
                    end.minus(1, ChronoUnit.HOURS)
                }
            manualEntry = ManualEntryState(start = start, end = end)
        }

        private fun allEntries(): List<WorkIntervalItemDto> = uiState.days.flatMap { it.entries }

        fun updateManualEntry(transform: (ManualEntryState) -> ManualEntryState) {
            manualEntry = manualEntry?.let(transform)
        }

        fun cancelManualEntry() {
            manualEntry = null
        }

        fun saveManualEntry() {
            val state = manualEntry ?: return
            if (state.durationSeconds <= 0) return
            viewModelScope.launch {
                val before = allEntries().map { it.id }.toSet()
                runCatching {
                    timerRepository.addManualEntry(
                        name = state.name.trim().ifEmpty { NO_DESCRIPTION },
                        details = state.details,
                        start = state.start,
                        end = state.end,
                        projectId = state.projectId,
                        tagIds = state.tagIds.toList(),
                    )
                }.onSuccess {
                    manualEntry = null
                    showEntryDay(state.start)
                    load()
                    highlight(allEntries().firstOrNull { it.id !in before }?.id)
                }.onFailure(::showError)
            }
        }

        /** Widens the shown range to the entry's day, even if it's outside the range. */
        private fun showEntryDay(
            start: Instant,
            zone: ZoneId = ZoneId.systemDefault(),
        ) {
            val day = start.atZone(zone).toLocalDate()
            val dayStart = day.atStartOfDay(zone).toInstant()
            val dayEnd = day.plusDays(1).atStartOfDay(zone).toInstant()
            if (dayStart < rangeFrom) {
                isLiveRange = false
                rangeFrom = dayStart
            }
            if (dayEnd > rangeTo && !isLiveRange) {
                rangeTo = dayEnd
            }
        }

        private fun highlight(id: Int?) {
            highlightId = id
            highlightJob?.cancel()
            highlightJob =
                viewModelScope.launch {
                    delay(HIGHLIGHT_MS)
                    highlightId = null
                }
        }

        // --- Cost

        fun costDraft(item: WorkIntervalItemDto): String = costDrafts[item.id] ?: formatCents(item.cost ?: 0)

        fun onCostDraftChanged(
            item: WorkIntervalItemDto,
            value: String,
        ) {
            costDrafts = costDrafts + (item.id to value)
        }

        fun commitCost(item: WorkIntervalItemDto) {
            val value = costDrafts[item.id] ?: return
            viewModelScope.launch {
                runCatching { timerRepository.addCost(item.id, value) }
                    .onSuccess {
                        costStatus = costStatus + (item.id to CostStatus.SUCCESS)
                        load()
                        delay(COST_FEEDBACK_FLASH_MS)
                        costStatus = costStatus - item.id
                    }.onFailure {
                        costStatus = costStatus + (item.id to CostStatus.ERROR)
                        showError(it)
                    }
            }
        }

        // --- Delete

        fun requestDelete(item: WorkIntervalItemDto) {
            pendingDelete = item
        }

        fun cancelDelete() {
            pendingDelete = null
        }

        fun confirmDelete() {
            val item = pendingDelete ?: return
            viewModelScope.launch {
                runCatching { timerRepository.deleteWorkInterval(item.id) }
                    .onSuccess {
                        pendingDelete = null
                        load()
                    }.onFailure(::showError)
            }
        }
    }

private const val DEFAULT_RANGE_DAYS = 30L
private const val TICKER_INTERVAL_MS = 1_000L
private const val SYNC_POLL_INTERVAL_MS = 5_000L
private const val COST_FEEDBACK_FLASH_MS = 3_000L
private const val HIGHLIGHT_MS = 3_000L
private const val MANUAL_ROUND_MINUTES = 5
