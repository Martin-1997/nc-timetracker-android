package com.zeitler_it.nc_timetracker_android.data.api.dto

import kotlinx.serialization.Serializable

@Serializable
data class EditNameRequest(
    val name: String,
)

@Serializable
data class AddProjectRequest(
    val clientId: String = "",
    val color: String = "",
)

@Serializable
data class EditProjectRequest(
    val name: String,
    val clientId: String = "",
    val color: String = "",
    val locked: String = "0",
    val archived: String = "0",
    // null = not sent: the server then leaves the project's allowed tags /
    // members unchanged. Only sent for locked projects, and members only once
    // the user list has loaded — an empty list would remove everyone (#364).
    val allowedTags: String? = null,
    val allowedUsers: String? = null,
)

@Serializable
data class StartTimerRequest(
    val projectId: String = "",
    val tags: String = "",
)

@Serializable
data class UpdateNameDetailsRequest(
    val name: String? = null,
    val details: String? = null,
)

@Serializable
data class UpdateProjectRequest(
    val projectId: String = "",
)

@Serializable
data class UpdateTagsRequest(
    val tagId: String,
)

@Serializable
data class UpdateTimeRequest(
    val start: String,
    val end: String,
    // UTC offsets on the start and end dates, not today's (#151)
    val tzoffset: Int,
    val tzoffsetEnd: Int,
)

@Serializable
data class AddWorkIntervalRequest(
    val start: String,
    val end: String,
    val tzoffset: Int,
    val tzoffsetEnd: Int,
    val details: String = "",
    val projectId: String = "",
    val tagId: String = "",
)

@Serializable
data class AddCostRequest(
    val cost: String,
)

@Serializable
data class EditTimelineStatusRequest(
    val status: String,
)

@Serializable
data class EmailTimelineRequest(
    val email: String,
    val subject: String,
    val content: String,
)
