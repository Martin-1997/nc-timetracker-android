package com.zeitler_it.nc_timetracker_android.fakes

import com.zeitler_it.nc_timetracker_android.data.auth.SsoAccountManager

class FakeSsoAccountManager : SsoAccountManager {
    var cleared = false
        private set

    var clearError: Throwable? = null

    override fun clearAccount() {
        clearError?.let { throw it }
        cleared = true
    }
}
