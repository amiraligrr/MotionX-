package ir.amiraligrr.motionx.feature.projects

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import ir.amiraligrr.motionx.core.data.ProjectCreator
import ir.amiraligrr.motionx.core.data.ProjectRepository
import ir.amiraligrr.motionx.core.model.ProjectSummary
import ir.amiraligrr.motionx.core.model.ProjectType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProjectsUiState(
    val projects: List<ProjectSummary> = emptyList(),
    val filter: ProjectType? = null,
    val loading: Boolean = true,
    val creating: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class ProjectsViewModel @Inject constructor(
    private val repository: ProjectRepository,
    private val creator: ProjectCreator,
) : ViewModel() {

    private val filter = MutableStateFlow<ProjectType?>(null)
    private val local = MutableStateFlow(Local())

    val uiState: StateFlow<ProjectsUiState> = combine(
        repository.observeAll(),
        filter,
        local,
    ) { projects, selectedFilter, state ->
        ProjectsUiState(
            projects = projects.filter { selectedFilter == null || it.type == selectedFilter },
            filter = selectedFilter,
            loading = false,
            creating = state.creating,
            error = state.error,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProjectsUiState())

    init {
        viewModelScope.launch {
            repository.observeAll().collect { projects ->
                projects.filter { it.thumbnailPath.isNullOrBlank() }
                    .take(4)
                    .forEach { project -> creator.ensureThumbnail(project.id) }
            }
        }
    }

    fun setFilter(type: ProjectType?) {
        filter.value = type
    }

    fun createVideo(
        uris: List<Uri>,
        title: String? = null,
        canvas: ir.amiraligrr.motionx.core.model.CanvasSpec? = null,
        onCreated: (String) -> Unit,
    ) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            local.value = Local(creating = true)
            val fallbackTitle = "MotionX " + java.text.SimpleDateFormat("MMM d, HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
            val project = runCatching {
                creator.createVideoProject(
                    title = title?.takeIf { it.isNotBlank() } ?: fallbackTitle,
                    uris = uris,
                    canvas = canvas,
                    fps = canvas?.fps ?: 30,
                )
            }.getOrNull()
            local.value = Local()
            if (project != null) onCreated(project.id)
            else local.value = Local(error = "IMPORT_ERROR")
        }
    }

    fun createPhoto(uri: Uri, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            local.value = Local(creating = true)
            val title = "Photo " + java.text.SimpleDateFormat("MMM d, HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
            val project = runCatching { creator.createPhotoProject(title, uri)?.first }.getOrNull()
            local.value = Local()
            if (project != null) onCreated(project.id)
            else local.value = Local(error = "IMPORT_ERROR")
        }
    }

    fun rename(id: String, title: String) {
        if (title.isBlank()) return
        viewModelScope.launch { runCatching { repository.rename(id, title) } }
    }

    fun duplicate(id: String) {
        viewModelScope.launch { runCatching { repository.duplicate(id) } }
    }

    fun delete(id: String) {
        viewModelScope.launch { runCatching { repository.delete(id) } }
    }

    fun clearError() {
        local.value = local.value.copy(error = null)
    }

    private data class Local(
        val creating: Boolean = false,
        val error: String? = null,
    )
}
