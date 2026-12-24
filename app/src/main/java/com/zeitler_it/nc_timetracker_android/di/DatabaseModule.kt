package com.zeitler_it.nc_timetracker_android.di

import android.content.Context
import androidx.room.Room
import com.zeitler_it.nc_timetracker_android.data.local.AppDatabase
import com.zeitler_it.nc_timetracker_android.data.local.CacheMetadataDao
import com.zeitler_it.nc_timetracker_android.data.local.CacheStore
import com.zeitler_it.nc_timetracker_android.data.local.ClientCacheDao
import com.zeitler_it.nc_timetracker_android.data.local.ClientsCache
import com.zeitler_it.nc_timetracker_android.data.local.FoldedGroupsStore
import com.zeitler_it.nc_timetracker_android.data.local.ProjectCacheDao
import com.zeitler_it.nc_timetracker_android.data.local.ProjectsCache
import com.zeitler_it.nc_timetracker_android.data.local.RoomCacheStore
import com.zeitler_it.nc_timetracker_android.data.local.RoomClientsCache
import com.zeitler_it.nc_timetracker_android.data.local.RoomProjectsCache
import com.zeitler_it.nc_timetracker_android.data.local.RoomTagsCache
import com.zeitler_it.nc_timetracker_android.data.local.SharedPrefsFoldedGroupsStore
import com.zeitler_it.nc_timetracker_android.data.local.TagCacheDao
import com.zeitler_it.nc_timetracker_android.data.local.TagsCache
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

private const val DATABASE_NAME = "timetracker-cache.db"

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideAppDatabase(
        @ApplicationContext context: Context,
    ): AppDatabase =
        Room
            .databaseBuilder(context, AppDatabase::class.java, DATABASE_NAME)
            // This is purely a disposable response cache (PLAN.md §4), never
            // the source of truth, so a schema bump can just wipe and start
            // over rather than needing a real migration path.
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun provideProjectCacheDao(db: AppDatabase): ProjectCacheDao = db.projectCacheDao()

    @Provides
    fun provideClientCacheDao(db: AppDatabase): ClientCacheDao = db.clientCacheDao()

    @Provides
    fun provideTagCacheDao(db: AppDatabase): TagCacheDao = db.tagCacheDao()

    @Provides
    fun provideCacheMetadataDao(db: AppDatabase): CacheMetadataDao = db.cacheMetadataDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class CacheBindingsModule {
    @Binds
    abstract fun bindProjectsCache(impl: RoomProjectsCache): ProjectsCache

    @Binds
    abstract fun bindClientsCache(impl: RoomClientsCache): ClientsCache

    @Binds
    abstract fun bindTagsCache(impl: RoomTagsCache): TagsCache

    @Binds
    abstract fun bindCacheStore(impl: RoomCacheStore): CacheStore

    @Binds
    abstract fun bindFoldedGroupsStore(impl: SharedPrefsFoldedGroupsStore): FoldedGroupsStore
}
