package com.zeitler_it.nc_timetracker_android.fakes

import com.zeitler_it.nc_timetracker_android.data.local.CacheStore

class FakeCacheStore : CacheStore {
    var cleared = false
        private set

    var clearError: Throwable? = null

    override suspend fun clearAll() {
        clearError?.let { throw it }
        cleared = true
    }
}
