package com.zeitler_it.nc_timetracker_android.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.zeitler_it.nc_timetracker_android.data.api.dto.ClientDto
import com.zeitler_it.nc_timetracker_android.data.api.dto.ProjectDto
import com.zeitler_it.nc_timetracker_android.data.api.dto.TagDto

/**
 * Thin response cache (PLAN.md §4: "online only... except maybe caching")
 * for Projects/Clients/Tags — the mostly-static reference lists used across
 * every screen's pickers. Deliberately NOT used for anything time-sensitive
 * (work intervals, goals, reports, timelines): those must always reflect
 * the server's current state, which is exactly what this session's
 * cross-device timer sync fix depends on.
 */
@Entity(tableName = "cached_projects")
data class CachedProjectEntity(
    @PrimaryKey val id: Int,
    val name: String,
    val color: String?,
    val clientId: Int?,
    val locked: Int?,
    val archived: Int?,
    val createdAt: Long?,
)

@Entity(tableName = "cached_clients")
data class CachedClientEntity(
    @PrimaryKey val id: Int,
    val name: String,
    val createdAt: Long?,
)

@Entity(tableName = "cached_tags")
data class CachedTagEntity(
    @PrimaryKey val id: Int,
    val name: String,
    val userUid: String?,
    val createdAt: Long?,
)

/** A row's mere presence means "put() has been called at least once for
 *  this cache" — the only way to tell "never cached" (get() should return
 *  null so callers fall back to a network error) apart from "cached and
 *  legitimately empty" (get() should return emptyList()), since an empty
 *  result set from the data table alone can't distinguish the two. */
@Entity(tableName = "cache_metadata")
data class CacheMetadataEntity(
    @PrimaryKey val cacheKey: String,
)

fun CachedProjectEntity.toDto() = ProjectDto(id, name, color, clientId, locked, archived, createdAt)

fun ProjectDto.toEntity() = CachedProjectEntity(id, name, color, clientId, locked, archived, createdAt)

fun CachedClientEntity.toDto() = ClientDto(id, name, createdAt)

fun ClientDto.toEntity() = CachedClientEntity(id, name, createdAt)

fun CachedTagEntity.toDto() = TagDto(id, name, userUid, createdAt)

fun TagDto.toEntity() = CachedTagEntity(id, name, userUid, createdAt)
