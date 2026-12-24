@file:OptIn(ExperimentalCoroutinesApi::class)

package com.zeitler_it.nc_timetracker_android.ui.timer

import androidx.lifecycle.viewModelScope
import com.zeitler_it.nc_timetracker_android.MainDispatcherRule
import com.zeitler_it.nc_timetracker_android.data.api.dto.DayGroupDto
import com.zeitler_it.nc_timetracker_android.data.api.dto.RunningIntervalDto
import com.zeitler_it.nc_timetracker_android.data.api.dto.StartTimerRequest
import com.zeitler_it.nc_timetracker_android.data.api.dto.WorkIntervalItemDto
import com.zeitler_it.nc_timetracker_android.data.api.dto.WorkIntervalsResponse
import com.zeitler_it.nc_timetracker_android.data.local.InMemoryFoldedGroupsStore
import com.zeitler_it.nc_timetracker_android.data.repository.ProjectsRepository
import com.zeitler_it.nc_timetracker_android.data.repository.TagsRepository
import com.zeitler_it.nc_timetracker_android.data.repository.TimerRepository
import com.zeitler_it.nc_timetracker_android.fakes.FakeProjectsCache
import com.zeitler_it.nc_timetracker_android.fakes.FakeTagsCache
import com.zeitler_it.nc_timetracker_android.fakes.FakeTimeTrackerApi
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant

/**
 * Regression coverage for the cross-device sync bug fixed this session:
 * TimerViewModel's init{} always starts an infinite sync-poll loop (and,
 * once a timer is running, an infinite ticker too). Two things follow:
 * - tests use runCurrent()/advanceTimeBy(), never advanceUntilIdle().
 * - every test MUST cancel viewModel.viewModelScope, in a finally block,
 *   before its runTest{} body returns. runTest's own internal wind-down
 *   drains the scheduler to idle regardless of what the test body calls,
 *   and an uncancelled infinite loop hangs that drain forever — an early
 *   assertion failure skipping a bare (non-finally) cancel() call is
 *   exactly what caused that once, and cost real debugging time to find.
 */
@Suppress("TooManyFunctions")
class TimerViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val api = FakeTimeTrackerApi()

    private fun viewModel(): TimerViewModel =
        TimerViewModel(
            TimerRepository(api),
            ProjectsRepository(api, FakeProjectsCache()),
            TagsRepository(api, FakeTagsCache()),
            InMemoryFoldedGroupsStore(),
        )

    @Test
    fun `the sync poller keeps re-querying work intervals on a timer, unprompted`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val viewModel = viewModel()
            try {
                runCurrent()
                assertTrue(api.getWorkIntervalsCalls.isNotEmpty())

                // Advance virtual time well past the 5s sync-poll interval with
                // no user action in between.
                advanceTimeBy(SYNC_POLL_INTERVAL_MS_FOR_TEST)
                runCurrent()

                assertTrue(api.getWorkIntervalsCalls.size >= 2)
            } finally {
                viewModel.viewModelScope.cancel()
            }
        }

    @Test
    fun `picking an explicit preset stops the range from sliding on the next poll`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val viewModel = viewModel()
            try {
                runCurrent()

                val fixedFrom = Instant.ofEpochSecond(1_000)
                val fixedTo = Instant.ofEpochSecond(2_000)
                viewModel.applyPreset(fixedFrom to fixedTo)
                runCurrent()

                advanceTimeBy(SYNC_POLL_INTERVAL_MS_FOR_TEST)
                runCurrent()

                assertEquals(fixedFrom, viewModel.rangeFrom)
                assertEquals(fixedTo, viewModel.rangeTo)
            } finally {
                viewModel.viewModelScope.cancel()
            }
        }

    @Test
    fun `refresh maps a running interval into isRunning and starts the ticker`() =
        runTest(mainDispatcherRule.testDispatcher) {
            api.workIntervalsResponse =
                WorkIntervalsResponse(running = listOf(RunningIntervalDto(id = 1, name = "task", start = Instant.now().epochSecond)))
            val viewModel = viewModel()
            try {
                runCurrent()

                assertTrue(viewModel.uiState.isRunning)
            } finally {
                viewModel.viewModelScope.cancel()
            }
        }

    @Test
    fun `the start bar starts a timer with the double-encoded trimmed name, project and tags`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val viewModel = viewModel()
            try {
                runCurrent()

                viewModel.updateNewTimer { NewTimerState(name = "  write tests  ", projectId = 7, tagIds = setOf(3)) }
                viewModel.startFromBar()
                runCurrent()

                // "write tests" -> once: "write+tests" -> twice: the literal
                // "+" is itself re-encoded (see ApiNameEncodingTest).
                assertEquals("write%2Btests" to StartTimerRequest("7", "3"), api.startTimerCalls.single())
                assertTrue(api.stopTimerCalls.isEmpty())
                assertEquals(NewTimerState(), viewModel.newTimer)
            } finally {
                viewModel.viewModelScope.cancel()
            }
        }

    @Test
    fun `the start bar switches tasks while running - stops keeping the name, then starts`() =
        runTest(mainDispatcherRule.testDispatcher) {
            api.workIntervalsResponse =
                WorkIntervalsResponse(running = listOf(RunningIntervalDto(id = 1, name = "task", start = Instant.now().epochSecond)))
            val viewModel = viewModel()
            try {
                runCurrent()

                viewModel.updateNewTimer { it.copy(name = "next") }
                viewModel.startFromBar()
                runCurrent()

                // "no description" double-encoded: the server keeps the entry's name.
                assertEquals(listOf("no%2Bdescription"), api.stopTimerCalls)
                assertEquals("next", api.startTimerCalls.single().first)
            } finally {
                viewModel.viewModelScope.cancel()
            }
        }

    @Test
    fun `stop never renames the running entry`() =
        runTest(mainDispatcherRule.testDispatcher) {
            api.workIntervalsResponse =
                WorkIntervalsResponse(running = listOf(RunningIntervalDto(id = 1, name = "task", start = Instant.now().epochSecond)))
            val viewModel = viewModel()
            try {
                runCurrent()

                viewModel.updateNewTimer { it.copy(name = "typed but not started") }
                viewModel.stopTimer()
                runCurrent()

                assertEquals(listOf("no%2Bdescription"), api.stopTimerCalls)
                assertTrue(api.startTimerCalls.isEmpty())
            } finally {
                viewModel.viewModelScope.cancel()
            }
        }

    @Test
    fun `same-name entries of a day form a foldable group, newest group first`() =
        runTest(mainDispatcherRule.testDispatcher) {
            api.workIntervalsResponse =
                WorkIntervalsResponse(
                    days =
                        mapOf(
                            "Nov 29, 2026" to
                                mapOf(
                                    "a" to DayGroupDto(listOf(item(1, "a", 100), item(2, "a", 300))),
                                    "b" to DayGroupDto(listOf(item(3, "b", 200))),
                                ),
                        ),
                )
            val viewModel = viewModel()
            try {
                runCurrent()

                val day = viewModel.uiState.days.single()
                assertEquals(listOf("a", "b"), day.groups.map { it.name })
                assertEquals(listOf(2, 1), day.groups[0].children.map { it.id })
                assertEquals(60L + 60L + 60L, viewModel.totalOf(day.entries))

                assertTrue(viewModel.hasFoldableGroups())
                assertFalse(viewModel.isFolded(day, day.groups[0]))
                viewModel.toggleFolded(day, day.groups[0])
                assertTrue(viewModel.isFolded(day, day.groups[0]))
                assertTrue(viewModel.allFolded())
                // a single entry never folds
                assertFalse(viewModel.isFolded(day, day.groups[1]))

                viewModel.setAllFolded(false)
                assertFalse(viewModel.isFolded(day, day.groups[0]))
            } finally {
                viewModel.viewModelScope.cancel()
            }
        }

    @Test
    fun `the manual entry dialog ends at now, rounded down to 5 minutes, one hour long by default`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val viewModel = viewModel()
            try {
                runCurrent()

                viewModel.openManualEntry()
                val entry = viewModel.manualEntry!!

                assertEquals(0L, entry.end.epochSecond % 300)
                assertEquals(3_600L, entry.durationSeconds)
            } finally {
                viewModel.viewModelScope.cancel()
            }
        }

    @Test
    fun `a failed refresh surfaces the error message and stops loading`() =
        runTest(mainDispatcherRule.testDispatcher) {
            api.workIntervalsError = RuntimeException("HTTP 500")
            val viewModel = viewModel()
            try {
                runCurrent()

                assertEquals("HTTP 500", viewModel.uiState.errorMessage)
                assertTrue(!viewModel.uiState.isLoading)
            } finally {
                viewModel.viewModelScope.cancel()
            }
        }

    private fun item(
        id: Int,
        name: String,
        start: Long,
    ) = WorkIntervalItemDto(id = id, name = name, start = start, duration = 60)

    private companion object {
        const val SYNC_POLL_INTERVAL_MS_FOR_TEST = 6_000L
    }
}
