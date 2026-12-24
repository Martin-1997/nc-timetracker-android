package com.zeitler_it.nc_timetracker_android.data.repository

import com.zeitler_it.nc_timetracker_android.data.api.TimeTrackerApi
import com.zeitler_it.nc_timetracker_android.data.api.doubleEncodeName
import com.zeitler_it.nc_timetracker_android.data.api.dto.AddCostRequest
import com.zeitler_it.nc_timetracker_android.data.api.dto.AddWorkIntervalRequest
import com.zeitler_it.nc_timetracker_android.data.api.dto.StartTimerRequest
import com.zeitler_it.nc_timetracker_android.data.api.dto.UpdateNameDetailsRequest
import com.zeitler_it.nc_timetracker_android.data.api.dto.UpdateProjectRequest
import com.zeitler_it.nc_timetracker_android.data.api.dto.UpdateTagsRequest
import com.zeitler_it.nc_timetracker_android.data.api.dto.UpdateTimeRequest
import com.zeitler_it.nc_timetracker_android.data.api.dto.WorkIntervalsResponse
import com.zeitler_it.nc_timetracker_android.data.api.throwOnError
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TimerRepository
    @Inject
    constructor(
        private val api: TimeTrackerApi,
    ) {
        suspend fun getWorkIntervals(
            from: Instant,
            to: Instant,
        ): WorkIntervalsResponse = api.getWorkIntervals(from.epochSecond, to.epochSecond, currentTzOffsetMinutes())

        suspend fun startTimer(
            name: String,
            projectId: Int?,
            tagIds: List<String>,
        ) {
            api
                .startTimer(
                    doubleEncodeName(name),
                    StartTimerRequest(projectId?.toString() ?: "", tagIds.joinToString(",")),
                ).throwOnError()
        }

        /** The server keeps an existing name (#213); [name] only names an
         *  entry that has none. "no description" never renames. */
        suspend fun stopTimer(name: String = NO_DESCRIPTION) {
            api.stopTimer(doubleEncodeName(name)).throwOnError()
        }

        suspend fun resume(
            name: String,
            projectId: Int?,
            tagIds: List<String>,
        ) {
            startTimer(name, projectId, tagIds)
        }

        suspend fun updateNameDetails(
            id: Int,
            name: String,
            details: String,
        ) {
            api.updateWorkIntervalNameDetails(id, UpdateNameDetailsRequest(name, details)).throwOnError()
        }

        suspend fun updateProject(
            id: Int,
            projectId: Int?,
        ) {
            api.updateWorkIntervalProject(id, UpdateProjectRequest(projectId?.toString() ?: "")).throwOnError()
        }

        /** [tagIdsOrNames] entries are either existing numeric tag ids, or a
         *  freshly-typed tag name — the backend creates a new Tag row for any
         *  non-numeric value here (unlike Projects' allowedTags — see
         *  PLAN.md / TimerView.vue history for why that distinction matters). */
        suspend fun updateTags(
            id: Int,
            tagIdsOrNames: List<String>,
        ) {
            api.updateWorkIntervalTags(id, UpdateTagsRequest(tagIdsOrNames.joinToString(","))).throwOnError()
        }

        suspend fun updateTime(
            id: Int,
            start: Instant,
            end: Instant,
        ) {
            api
                .updateWorkIntervalTime(
                    id,
                    UpdateTimeRequest(
                        start = start.toApiDateString(),
                        end = end.toApiDateString(),
                        tzoffset = start.tzOffsetMinutes(),
                        tzoffsetEnd = end.tzOffsetMinutes(),
                    ),
                ).throwOnError()
        }

        @Suppress("LongParameterList")
        suspend fun addManualEntry(
            name: String,
            details: String,
            start: Instant,
            end: Instant,
            projectId: Int? = null,
            tagIds: List<Int> = emptyList(),
        ) {
            api
                .addWorkInterval(
                    doubleEncodeName(name),
                    AddWorkIntervalRequest(
                        start = start.toApiDateString(),
                        end = end.toApiDateString(),
                        tzoffset = start.tzOffsetMinutes(),
                        tzoffsetEnd = end.tzOffsetMinutes(),
                        details = details,
                        projectId = projectId?.toString() ?: "",
                        tagId = tagIds.joinToString(","),
                    ),
                ).throwOnError()
        }

        suspend fun deleteWorkInterval(id: Int) {
            api.deleteWorkInterval(id).throwOnError()
        }

        suspend fun addCost(
            id: Int,
            cost: String,
        ) {
            api.addCost(id, AddCostRequest(cost)).throwOnError()
        }
    }

const val NO_DESCRIPTION = "no description"
