package com.zeitler_it.nc_timetracker_android.fakes

import com.zeitler_it.nc_timetracker_android.data.auth.CredentialStorage
import com.zeitler_it.nc_timetracker_android.data.auth.Credentials

class FakeCredentialStore : CredentialStorage {
    private var stored: Credentials? = null

    override fun save(credentials: Credentials) {
        stored = credentials
    }

    override fun load(): Credentials? = stored

    override fun clear() {
        stored = null
    }
}
