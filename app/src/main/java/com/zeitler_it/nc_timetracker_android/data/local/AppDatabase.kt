package com.zeitler_it.nc_timetracker_android.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        CachedProjectEntity::class,
        CachedClientEntity::class,
        CachedTagEntity::class,
        CacheMetadataEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun projectCacheDao(): ProjectCacheDao

    abstract fun clientCacheDao(): ClientCacheDao

    abstract fun tagCacheDao(): TagCacheDao

    abstract fun cacheMetadataDao(): CacheMetadataDao
}
