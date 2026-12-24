package com.zeitler_it.nc_timetracker_android.data.repository

import com.zeitler_it.nc_timetracker_android.data.api.TimeTrackerApi
import com.zeitler_it.nc_timetracker_android.data.api.dto.AddProjectRequest
import com.zeitler_it.nc_timetracker_android.data.api.dto.EditProjectRequest
import com.zeitler_it.nc_timetracker_android.data.api.dto.ProjectDto
import com.zeitler_it.nc_timetracker_android.data.api.dto.ProjectTableRowDto
import com.zeitler_it.nc_timetracker_android.data.api.throwOnError
import com.zeitler_it.nc_timetracker_android.data.local.ProjectsCache
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProjectsRepository
    @Inject
    constructor(
        private val api: TimeTrackerApi,
        private val cache: ProjectsCache,
    ) {
        /**
         * Basic project list, e.g. for the Timer's inline project picker.
         * Network-first: a successful response refreshes the cache; a
         * failed one (offline, server down) falls back to the last cached
         * list rather than leaving the picker empty, and only rethrows if
         * there's nothing cached either (PLAN.md §4's "thin response
         * cache" — this list is what makes it worth having: mostly-static
         * reference data, not the timer's own live state). See
         * fetchWithCacheFallback()'s kdoc for why this isn't runCatching.
         */
        suspend fun getProjects(): List<ProjectDto> = fetchWithCacheFallback(cache) { api.getProjects().projects }

        suspend fun getProjectsTable(showArchived: Boolean): List<ProjectTableRowDto> =
            api.getProjectsTable(if (showArchived) 1 else 0).items

        suspend fun addProject(
            name: String,
            clientId: Int?,
            color: String,
        ) {
            api.addProject(name, AddProjectRequest(clientId?.toString() ?: "", color)).throwOnError()
        }

        @Suppress("LongParameterList")
        suspend fun editProject(
            id: Int,
            name: String,
            clientId: Int?,
            color: String,
            locked: Boolean,
            archived: Boolean,
            allowedTagIds: List<Int>?,
            allowedUserUids: List<String>?,
        ) {
            api
                .editProject(
                    id,
                    EditProjectRequest(
                        name = name,
                        clientId = clientId?.toString() ?: "",
                        color = color,
                        locked = if (locked) "1" else "0",
                        archived = if (archived) "1" else "0",
                        allowedTags = allowedTagIds?.joinToString(","),
                        allowedUsers = allowedUserUids?.joinToString(","),
                    ),
                ).throwOnError()
        }

        suspend fun deleteProjectWithData(id: Int) {
            api.deleteProjectWithData(id).throwOnError()
        }
    }
