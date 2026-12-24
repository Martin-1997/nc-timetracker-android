package com.zeitler_it.nc_timetracker_android.data.repository

import com.zeitler_it.nc_timetracker_android.data.api.TimeTrackerApi
import com.zeitler_it.nc_timetracker_android.data.api.dto.EditNameRequest
import com.zeitler_it.nc_timetracker_android.data.api.dto.TagDto
import com.zeitler_it.nc_timetracker_android.data.api.throwOnError
import com.zeitler_it.nc_timetracker_android.data.local.TagsCache
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TagsRepository
    @Inject
    constructor(
        private val api: TimeTrackerApi,
        private val cache: TagsCache,
    ) {
        /** Network-first with a cache fallback on failure — see
         *  fetchWithCacheFallback()'s kdoc for the rationale. */
        suspend fun getTags(): List<TagDto> = fetchWithCacheFallback(cache) { api.getTags().tags }

        suspend fun addTag(name: String) {
            api.addTag(name).throwOnError()
        }

        suspend fun editTag(
            id: Int,
            name: String,
        ) {
            api.editTag(id, EditNameRequest(name)).throwOnError()
        }

        suspend fun deleteTag(id: Int) {
            api.deleteTag(id).throwOnError()
        }
    }
