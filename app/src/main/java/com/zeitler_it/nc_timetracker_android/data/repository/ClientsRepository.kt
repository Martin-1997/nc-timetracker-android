package com.zeitler_it.nc_timetracker_android.data.repository

import com.zeitler_it.nc_timetracker_android.data.api.TimeTrackerApi
import com.zeitler_it.nc_timetracker_android.data.api.dto.ClientDto
import com.zeitler_it.nc_timetracker_android.data.api.dto.EditNameRequest
import com.zeitler_it.nc_timetracker_android.data.api.throwOnError
import com.zeitler_it.nc_timetracker_android.data.local.ClientsCache
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ClientsRepository
    @Inject
    constructor(
        private val api: TimeTrackerApi,
        private val cache: ClientsCache,
    ) {
        /** Network-first with a cache fallback on failure — see
         *  fetchWithCacheFallback()'s kdoc for the rationale. */
        suspend fun getClients(): List<ClientDto> = fetchWithCacheFallback(cache) { api.getClients().clients }

        suspend fun addClient(name: String) {
            api.addClient(name).throwOnError()
        }

        suspend fun editClient(
            id: Int,
            name: String,
        ) {
            api.editClient(id, EditNameRequest(name)).throwOnError()
        }

        suspend fun deleteClient(id: Int) {
            api.deleteClient(id).throwOnError()
        }
    }
