package com.zeitler_it.nc_timetracker_android.ui.projects

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zeitler_it.nc_timetracker_android.data.api.dto.ClientDto
import com.zeitler_it.nc_timetracker_android.data.api.dto.ProjectTableRowDto
import com.zeitler_it.nc_timetracker_android.data.api.dto.TagDto
import com.zeitler_it.nc_timetracker_android.data.repository.ClientsRepository
import com.zeitler_it.nc_timetracker_android.data.repository.NextcloudUser
import com.zeitler_it.nc_timetracker_android.data.repository.ProjectsRepository
import com.zeitler_it.nc_timetracker_android.data.repository.TagsRepository
import com.zeitler_it.nc_timetracker_android.data.repository.UsersRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProjectsUiState(
    val projects: List<ProjectTableRowDto> = emptyList(),
    val clients: List<ClientDto> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val showArchived: Boolean = false,
    // Locked-project allowed-tags/allowed-users editing is admin-only
    // server-side (AjaxController::editProject) — see README's "Known V1
    // MVP limitations" note this closes.
    val isAdmin: Boolean = false,
    val tags: List<TagDto> = emptyList(),
    val users: List<NextcloudUser> = emptyList(),
    // false until the user list loaded; until then the members can't be
    // changed, and aren't sent (an empty list would remove everyone, #364)
    val usersLoaded: Boolean = false,
)

data class ProjectEditState(
    val project: ProjectTableRowDto?,
    val name: String,
    val clientId: Int?,
    val color: String,
    val locked: Boolean,
    val archived: Boolean,
    val allowedTagIds: Set<Int> = emptySet(),
    val allowedUserUids: Set<String> = emptySet(),
)

@HiltViewModel
class ProjectsViewModel
    @Inject
    constructor(
        private val projectsRepository: ProjectsRepository,
        private val clientsRepository: ClientsRepository,
        private val tagsRepository: TagsRepository,
        private val usersRepository: UsersRepository,
    ) : ViewModel() {
        var uiState by mutableStateOf(ProjectsUiState())
            private set

        var newProjectName by mutableStateOf("")
            private set

        var newProjectClientId by mutableStateOf<Int?>(null)
            private set

        var newProjectColor by mutableStateOf(PROJECT_COLOR_PALETTE.first())
            private set

        var editState by mutableStateOf<ProjectEditState?>(null)
            private set

        var pendingDelete by mutableStateOf<ProjectTableRowDto?>(null)
            private set

        init {
            refresh()
            loadClients()
            loadAdminData()
        }

        fun refresh() {
            uiState = uiState.copy(isLoading = true, errorMessage = null)
            viewModelScope.launch {
                runCatching { projectsRepository.getProjectsTable(uiState.showArchived) }
                    .onSuccess { uiState = uiState.copy(projects = it, isLoading = false) }
                    .onFailure { uiState = uiState.copy(isLoading = false, errorMessage = it.message) }
            }
        }

        private fun loadClients() {
            viewModelScope.launch {
                runCatching { clientsRepository.getClients() }
                    .onSuccess { uiState = uiState.copy(clients = it) }
            }
        }

        /** Tags/users for the locked-project pickers are only ever usable
         *  by an admin (see editProject's server-side gating), so there's
         *  no point fetching the users list for a non-admin account. */
        private fun loadAdminData() {
            viewModelScope.launch {
                val isAdmin = runCatching { usersRepository.isCurrentUserAdmin() }.getOrDefault(false)
                uiState = uiState.copy(isAdmin = isAdmin)
                if (!isAdmin) return@launch
                runCatching { tagsRepository.getTags() }
                    .onSuccess { uiState = uiState.copy(tags = it) }
                runCatching { usersRepository.getUsers() }
                    .onSuccess { uiState = uiState.copy(users = it, usersLoaded = true) }
            }
        }

        fun toggleShowArchived(show: Boolean) {
            uiState = uiState.copy(showArchived = show)
            refresh()
        }

        fun onNewProjectNameChanged(value: String) {
            newProjectName = value
        }

        fun onNewProjectClientChanged(clientId: Int?) {
            newProjectClientId = clientId
        }

        fun onNewProjectColorChanged(color: String) {
            newProjectColor = color
        }

        fun addProject() {
            val name = newProjectName.trim()
            if (name.isEmpty()) return
            viewModelScope.launch {
                runCatching { projectsRepository.addProject(name, newProjectClientId, newProjectColor) }
                    .onSuccess {
                        newProjectName = ""
                        newProjectClientId = null
                        refresh()
                    }.onFailure { uiState = uiState.copy(errorMessage = it.message) }
            }
        }

        fun startEditing(project: ProjectTableRowDto) {
            editState =
                ProjectEditState(
                    project = project,
                    name = project.name,
                    clientId = project.clientId,
                    color = project.color ?: PROJECT_COLOR_PALETTE.first(),
                    locked = project.locked == 1,
                    archived = project.archived == 1,
                    allowedTagIds = project.allowedTags.map { it.id }.toSet(),
                    allowedUserUids = project.allowedUsers.toSet(),
                )
        }

        fun updateEditState(transform: (ProjectEditState) -> ProjectEditState) {
            editState = editState?.let(transform)
        }

        fun toggleAllowedTag(tagId: Int) {
            updateEditState { state ->
                state.copy(
                    allowedTagIds =
                        if (tagId in state.allowedTagIds) state.allowedTagIds - tagId else state.allowedTagIds + tagId,
                )
            }
        }

        fun toggleAllowedUser(uid: String) {
            updateEditState { state ->
                state.copy(
                    allowedUserUids =
                        if (uid in state.allowedUserUids) state.allowedUserUids - uid else state.allowedUserUids + uid,
                )
            }
        }

        fun cancelEditing() {
            editState = null
        }

        fun saveEditing() {
            val state = editState ?: return
            val project = state.project ?: return
            viewModelScope.launch {
                runCatching {
                    projectsRepository.editProject(
                        id = project.id,
                        name = state.name,
                        clientId = state.clientId,
                        color = state.color,
                        locked = state.locked,
                        archived = state.archived,
                        // only for locked projects, like the web app
                        allowedTagIds = state.allowedTagIds.toList().takeIf { uiState.isAdmin && state.locked },
                        allowedUserUids =
                            state.allowedUserUids.toList().takeIf {
                                uiState.isAdmin && state.locked && uiState.usersLoaded
                            },
                    )
                }.onSuccess {
                    editState = null
                    refresh()
                }.onFailure { uiState = uiState.copy(errorMessage = it.message) }
            }
        }

        fun requestDelete(project: ProjectTableRowDto) {
            pendingDelete = project
        }

        fun cancelDelete() {
            pendingDelete = null
        }

        fun confirmDelete() {
            val project = pendingDelete ?: return
            viewModelScope.launch {
                runCatching { projectsRepository.deleteProjectWithData(project.id) }
                    .onSuccess {
                        pendingDelete = null
                        editState = null
                        refresh()
                    }.onFailure { uiState = uiState.copy(errorMessage = it.message) }
            }
        }
    }
