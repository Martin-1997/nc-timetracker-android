package com.zeitler_it.nc_timetracker_android.fakes

import com.zeitler_it.nc_timetracker_android.data.api.dto.ClientDto
import com.zeitler_it.nc_timetracker_android.data.api.dto.ProjectDto
import com.zeitler_it.nc_timetracker_android.data.api.dto.TagDto
import com.zeitler_it.nc_timetracker_android.data.local.ClientsCache
import com.zeitler_it.nc_timetracker_android.data.local.ProjectsCache
import com.zeitler_it.nc_timetracker_android.data.local.TagsCache

/** In-memory stand-ins for the Room-backed caches — avoids pulling Room
 *  (which needs a real Android SQLite driver) into plain JVM unit tests. */
class FakeProjectsCache : ProjectsCache {
    private var stored: List<ProjectDto>? = null

    override suspend fun get(): List<ProjectDto>? = stored

    override suspend fun put(projects: List<ProjectDto>) {
        stored = projects
    }

    override suspend fun clear() {
        stored = null
    }
}

class FakeClientsCache : ClientsCache {
    private var stored: List<ClientDto>? = null

    override suspend fun get(): List<ClientDto>? = stored

    override suspend fun put(clients: List<ClientDto>) {
        stored = clients
    }

    override suspend fun clear() {
        stored = null
    }
}

class FakeTagsCache : TagsCache {
    private var stored: List<TagDto>? = null

    override suspend fun get(): List<TagDto>? = stored

    override suspend fun put(tags: List<TagDto>) {
        stored = tags
    }

    override suspend fun clear() {
        stored = null
    }
}
