package ir.amiraligrr.motionx.feature.photo

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import ir.amiraligrr.motionx.core.common.ApplicationScope
import ir.amiraligrr.motionx.core.common.IoDispatcher
import ir.amiraligrr.motionx.core.data.EntitlementRepository
import ir.amiraligrr.motionx.core.data.ProjectRepository
import ir.amiraligrr.motionx.core.data.isActive
import ir.amiraligrr.motionx.core.model.EditHistory
import ir.amiraligrr.motionx.core.model.MotionXProject
import ir.amiraligrr.motionx.core.model.NormalizedRect
import ir.amiraligrr.motionx.core.model.PhotoAdjustments
import ir.amiraligrr.motionx.core.model.PhotoDocument
import ir.amiraligrr.motionx.core.model.PhotoLayer
import ir.amiraligrr.motionx.core.model.PhotoLayerType
import ir.amiraligrr.motionx.core.storage.MediaStoreWriter
import ir.amiraligrr.motionx.core.storage.ProjectFiles
import ir.amiraligrr.motionx.engine.photo.PhotoExportFormat
import ir.amiraligrr.motionx.engine.photo.PhotoExportOptions
import ir.amiraligrr.motionx.engine.photo.PhotoExporter
import ir.amiraligrr.motionx.engine.photo.PhotoRenderer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject

sealed interface PhotoExportUiState {
    data object Idle : PhotoExportUiState
    data object Exporting : PhotoExportUiState
    data class Success(val uri: Uri?, val file: java.io.File, val width: Int, val height: Int, val size: Long) : PhotoExportUiState
    data class Error(val message: String) : PhotoExportUiState
}

data class PhotoEditorUiState(
    val loading: Boolean = true,
    val project: MotionXProject? = null,
    val document: PhotoDocument? = null,
    val preview: Bitmap? = null,
    val cropPreview: Bitmap? = null,
    val processing: Boolean = false,
    val isPremium: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val selectedLayerId: String? = null,
    val export: PhotoExportUiState = PhotoExportUiState.Idle,
    val error: String? = null,
    val savedAt: Long = 0L,
)

@HiltViewModel
class PhotoEditorViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: ProjectRepository,
    private val entitlements: EntitlementRepository,
    private val projectFiles: ProjectFiles,
    private val mediaStoreWriter: MediaStoreWriter,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @IoDispatcher private val io: CoroutineDispatcher,
) : ViewModel() {

    private val _state = MutableStateFlow(PhotoEditorUiState())
    val state: StateFlow<PhotoEditorUiState> = _state.asStateFlow()

    private var history: EditHistory<PhotoDocument>? = null
    private var sourcePreview: Bitmap? = null
    private var project: MotionXProject? = null
    private var sourceUri: Uri? = null
    private var previewJob: Job? = null
    private var cropPreviewJob: Job? = null
    private var saveJob: Job? = null
    private var exportJob: Job? = null
    private var premium = false

    init {
        viewModelScope.launch {
            entitlements.premiumState.collectLatest {
                premium = it.isActive()
                _state.update { state -> state.copy(isPremium = premium) }
            }
        }
    }

    fun load(projectId: String) {
        if (project != null) return
        viewModelScope.launch {
            val loaded = withContext(io) { repository.get(projectId) }
            if (loaded == null) {
                _state.update { it.copy(loading = false, error = "Project not found") }
                return@launch
            }
            project = loaded
            val asset = loaded.assets.firstOrNull()
            if (asset == null) {
                _state.update { it.copy(loading = false, error = "No image in this project") }
                return@launch
            }
            sourceUri = Uri.parse(asset.uri)
            val document = loaded.photo ?: PhotoDocument(assetId = asset.id)
            history = EditHistory(document)
            val bitmap = withContext(io) {
                sourcePreview = PhotoRenderer.decode(context, Uri.parse(asset.uri), maxDimension = 1800, applyOrientation = true)
                sourcePreview
            }
            if (bitmap == null) {
                _state.update { it.copy(loading = false, error = "Could not decode the image") }
                return@launch
            }
            _state.update {
                it.copy(
                    loading = false,
                    project = loaded,
                    document = document,
                    processing = true,
                    canUndo = false,
                    canRedo = false,
                )
            }
            renderPreview(document)
        }
    }

    private fun renderPreview(document: PhotoDocument) {
        val source = sourcePreview ?: return
        previewJob?.cancel()
        previewJob = viewModelScope.launch {
            delay(120)
            _state.update { it.copy(processing = true) }
            val rendered = withContext(io) {
                runCatching { PhotoRenderer.render(source, document, maxDimension = 1280) }.getOrNull()
            }
            _state.update { it.copy(preview = rendered ?: it.preview, processing = false) }
        }
    }

    fun prepareCropPreview() {
        val document = _state.value.document ?: return
        val source = sourcePreview ?: return
        cropPreviewJob?.cancel()
        cropPreviewJob = viewModelScope.launch {
            _state.update { it.copy(processing = true) }
            val rendered = withContext(io) {
                runCatching {
                    PhotoRenderer.render(source, document.copy(crop = NormalizedRect()), maxDimension = 1280)
                }.getOrNull()
            }
            _state.update { it.copy(cropPreview = rendered, processing = false) }
        }
    }

    fun updateDocument(renderPreview: Boolean = true, transform: (PhotoDocument) -> PhotoDocument) {
        val current = _state.value.document ?: return
        val next = transform(current)
        if (next == current) return
        val accepted = history?.push(next) ?: next
        _state.update {
            it.copy(
                document = accepted,
                canUndo = history?.canUndo == true,
                canRedo = history?.canRedo == true,
            )
        }
        scheduleSave(accepted)
        if (renderPreview) renderPreview(accepted)
    }

    fun undo() {
        val previous = history?.undo() ?: return
        _state.update { it.copy(document = previous, canUndo = history?.canUndo == true, canRedo = history?.canRedo == true) }
        scheduleSave(previous)
        renderPreview(previous)
    }

    fun redo() {
        val next = history?.redo() ?: return
        _state.update { it.copy(document = next, canUndo = history?.canUndo == true, canRedo = history?.canRedo == true) }
        scheduleSave(next)
        renderPreview(next)
    }

    fun setCrop(rect: NormalizedRect) {
        updateDocument { it.copy(crop = rect) }
    }

    fun rotate90() {
        updateDocument { it.copy(rotationDegrees = ((it.rotationDegrees + 90) % 360 + 360) % 360) }
    }

    fun flipHorizontal() {
        updateDocument { it.copy(flipHorizontal = !it.flipHorizontal) }
    }

    fun flipVertical() {
        updateDocument { it.copy(flipVertical = !it.flipVertical) }
    }

    fun setStraighten(value: Float) {
        updateDocument { it.copy(straighten = value.coerceIn(-45f, 45f)) }
    }

    fun setFilter(id: String) {
        updateDocument { it.copy(filterId = if (id == "none") null else id) }
    }

    fun updateAdjustments(transform: (PhotoAdjustments) -> PhotoAdjustments) {
        updateDocument { it.copy(adjustments = transform(it.adjustments)) }
    }

    fun addTextLayer(text: String, color: String, fontSize: Float) {
        if (text.isBlank()) return
        val layer = PhotoLayer(
            id = UUID.randomUUID().toString(),
            type = PhotoLayerType.TEXT,
            text = text.trim(),
            color = color,
            fontSize = fontSize,
        )
        updateDocument { it.copy(layers = it.layers + layer) }
        _state.update { it.copy(selectedLayerId = layer.id) }
    }

    fun addStickerLayer(sticker: String) {
        val layer = PhotoLayer(
            id = UUID.randomUUID().toString(),
            type = PhotoLayerType.STICKER,
            text = sticker,
            fontSize = 84f,
        )
        updateDocument { it.copy(layers = it.layers + layer) }
        _state.update { it.copy(selectedLayerId = layer.id) }
    }

    fun updateLayer(layer: PhotoLayer) {
        updateDocument { doc ->
            doc.copy(layers = doc.layers.map { if (it.id == layer.id) layer else it })
        }
    }

    fun deleteLayer(layerId: String) {
        updateDocument { doc -> doc.copy(layers = doc.layers.filterNot { it.id == layerId }) }
        _state.update { it.copy(selectedLayerId = null) }
    }

    fun selectLayer(id: String?) {
        _state.update { it.copy(selectedLayerId = id) }
    }

    fun resetAdjustments() {
        updateDocument { it.copy(adjustments = PhotoAdjustments(), filterId = null) }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    fun dismissExport() {
        _state.update { it.copy(export = PhotoExportUiState.Idle) }
    }

    private fun scheduleSave(document: PhotoDocument) {
        val currentProject = project ?: return
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(500)
            val updatedProject = currentProject.copy(
                photo = document,
                updatedAt = System.currentTimeMillis(),
            )
            runCatching { repository.save(updatedProject) }.onSuccess { saved ->
                project = saved
                _state.update { it.copy(project = saved, savedAt = saved.updatedAt) }
            }
        }
    }

    fun saveNow() {
        val currentProject = project ?: return
        val document = _state.value.document ?: return
        applicationScope.launch {
            runCatching { repository.save(currentProject.copy(photo = document, updatedAt = System.currentTimeMillis())) }
        }
    }

    fun export(options: PhotoExportOptions) {
        if (exportJob?.isActive == true) return
        val document = _state.value.document ?: return
        val uri = sourceUri ?: return
        exportJob = viewModelScope.launch {
            _state.update { it.copy(export = PhotoExportUiState.Exporting) }
            val file = projectFiles.newExportFile(options.format.extension)
            runCatching {
                PhotoExporter.export(
                    context = context,
                    sourceUri = uri,
                    document = document,
                    options = options.copy(includeWatermark = !premium, watermarkCorner = options.watermarkCorner),
                    outputFile = file,
                )
            }.onSuccess { summary ->
                val published = runCatching { mediaStoreWriter.publishImage(summary.file, summary.format.mimeType) }.getOrNull()
                saveThumbnail()
                _state.update {
                    it.copy(
                        export = PhotoExportUiState.Success(
                            uri = published,
                            file = summary.file,
                            width = summary.width,
                            height = summary.height,
                            size = summary.sizeBytes,
                        )
                    )
                }
            }.onFailure { error ->
                file.delete()
                _state.update { it.copy(export = PhotoExportUiState.Error(error.message ?: "Export failed")) }
            }
        }
    }

    private fun saveThumbnail() {
        val bitmap = _state.value.preview ?: return
        val projectId = project?.id ?: return
        viewModelScope.launch {
            val scaled = Bitmap.createScaledBitmap(bitmap, 480, (480f * bitmap.height / bitmap.width).toInt().coerceAtLeast(1), true)
            val path = projectFiles.saveThumbnail(projectId, scaled)
            if (path != null) repository.setThumbnail(projectId, path)
            if (scaled !== bitmap) scaled.recycle()
        }
    }

    override fun onCleared() {
        saveNow()
        previewJob?.cancel()
        cropPreviewJob?.cancel()
        super.onCleared()
    }
}
