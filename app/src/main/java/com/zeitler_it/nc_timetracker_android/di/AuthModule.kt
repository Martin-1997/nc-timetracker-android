package com.zeitler_it.nc_timetracker_android.di

import com.zeitler_it.nc_timetracker_android.data.auth.CredentialStorage
import com.zeitler_it.nc_timetracker_android.data.auth.CredentialStore
import com.zeitler_it.nc_timetracker_android.data.auth.NextcloudSsoManager
import com.zeitler_it.nc_timetracker_android.data.auth.SsoAccountManager
import com.zeitler_it.nc_timetracker_android.data.auth.SsoLoginManager
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class AuthModule {
    @Binds
    abstract fun bindCredentialStorage(impl: CredentialStore): CredentialStorage

    @Binds
    abstract fun bindSsoAccountManager(impl: NextcloudSsoManager): SsoAccountManager

    @Binds
    abstract fun bindSsoLoginManager(impl: NextcloudSsoManager): SsoLoginManager
}
