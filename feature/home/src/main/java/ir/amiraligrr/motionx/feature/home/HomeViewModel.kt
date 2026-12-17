package ir.amiraligrr.motionx.feature.home

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import ir.amiraligrr.motionx.core.data.AppSettings
import ir.amiraligrr.motionx.core.data.EntitlementRepository
import ir.amiraligrr.motionx.core.data.ProjectCreator
import ir.amiraligrr.motionx.core.data.ProjectRepository
import ir.amiraligrr.motionx.core.data.SettingsRepository
import ir.amiraligrr.motionx.core.data.isActive
import ir.amiraligrr.motionx.core.model.PreviewQualitySettings
import ir.amiraligrr.motionx.core.model.PreviewRuntime
import ir.amiraligrr.motionx.core.model.PreviewRuntimeStats
import ir.amiraligrr.motionx.core.model.ProjectSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val recentProjects: List<ProjectSummary> = emptyList(),
    val isPremium: Boolean = false,
    val settings: AppSettings = AppSettings(),
    val creatingProject: Boolean = false,
    val loadingProjects: Boolean = true,
    val previewQuality: PreviewQualitySettings = PreviewQualitySettings(),
    val previewStats: PreviewRuntimeStats? = null,
    val error: String? = null,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val projectRepository: ProjectRepository,
    private val projectCreator: ProjectCreator,
    entitlementRepository: EntitlementRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val local = MutableStateFlow(LocalState())

    val uiState: StateFlow<HomeUiState> = combine(
        projectRepository.observeRecent(8),
        entitlementRepository.premiumState,
        settingsRepository.settings,
        PreviewRuntime.stats,
        local,
    ) { projects, premium, settings, stats, localState ->
        HomeUiState(
            recentProjects = projects,
            isPremium = premium.isActive(),
            settings = settings,
            creatingProject = localState.creating,
            loadingProjects = false,
            previewQuality = settings.previewQuality,
            previewStats = stats,
            error = localState.error,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun createVideoProject(
        uris: List<Uri>,
        title: String? = null,
        canvas: ir.amiraligrr.motionx.core.model.CanvasSpec? = null,
        onCreated: (String) -> Unit,
    ) {
        if (uris.isEmpty() || local.value.creating) return
        viewModelScope.launch {
            local.value = LocalState(creating = true)
            runCatching {
                val baseTitle = title?.takeIf { it.isNotBlank() } ?: "MotionX " + java.text.SimpleDateFormat(
                    "MMM d, HH:mm",
                    java.util.Locale.getDefault(),
                ).format(java.util.Date())
                projectCreator.createVideoProject(baseTitle, uris, canvas = canvas, fps = canvas?.fps ?: 30)
            }.onSuccess { project ->
                local.value = LocalState(creating = false)
                if (project == null) {
                    local.value = LocalState(error = "MEDIA_IMPORT_FAILED")
                } else {
                    onCreated(project.id)
                }
            }.onFailure { error ->
                local.value = LocalState(creating = false, error = error.message ?: "IMPORT_ERROR")
            }
        }
    }

    fun createPhotoProject(uri: Uri, onCreated: (projectId: String, assetId: String) -> Unit) {
        if (local.value.creating) return
        viewModelScope.launch {
            local.value = LocalState(creating = true)
            runCatching {
                val baseTitle = "Photo " + java.text.SimpleDateFormat("MMM d, HH:mm", java.util.Locale.getDefault())
                    .format(java.util.Date())
                projectCreator.createPhotoProject(baseTitle, uri)
            }.onSuccess { result ->
                local.value = LocalState(creating = false)
                if (result == null) {
                    local.value = LocalState(error = "MEDIA_IMPORT_FAILED")
                } else {
                    onCreated(result.first.id, result.second)
                }
            }.onFailure { error ->
                local.value = LocalState(creating = false, error = error.message ?: "IMPORT_ERROR")
            }
        }
    }

    fun clearError() {
        local.value = local.value.copy(error = null)
    }

    fun setPreviewQuality(settings: PreviewQualitySettings) {
        viewModelScope.launch {
            settingsRepository.setPreviewQuality(settings.sanitized())
        }
    }

    private data class LocalState(
        val creating: Boolean = false,
        val error: String? = null,
    )
}
