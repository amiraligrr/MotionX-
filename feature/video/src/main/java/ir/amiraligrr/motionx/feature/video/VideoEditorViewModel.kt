package ir.amiraligrr.motionx.feature.video

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.view.Surface
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.compose.ui.graphics.asImageBitmap
import androidx.media3.common.Player
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import ir.amiraligrr.motionx.core.common.ApplicationScope
import ir.amiraligrr.motionx.core.common.IoDispatcher
import ir.amiraligrr.motionx.core.data.EntitlementRepository
import ir.amiraligrr.motionx.core.data.ProjectRepository
import ir.amiraligrr.motionx.core.data.SettingsRepository
import ir.amiraligrr.motionx.core.data.isActive
import ir.amiraligrr.motionx.core.model.EditHistory
import ir.amiraligrr.motionx.core.model.EffectInstance
import ir.amiraligrr.motionx.core.model.ExportResolution
import ir.amiraligrr.motionx.core.model.Keyframe
import ir.amiraligrr.motionx.core.model.MotionXProject
import ir.amiraligrr.motionx.core.model.TextSpec
import ir.amiraligrr.motionx.core.model.TimelineClip
import ir.amiraligrr.motionx.core.model.TimelineEngine
import ir.amiraligrr.motionx.core.model.TrackType
import ir.amiraligrr.motionx.core.model.VideoCodec
import ir.amiraligrr.motionx.core.model.VideoExportOptions
import ir.amiraligrr.motionx.core.storage.MediaProbe
import ir.amiraligrr.motionx.core.storage.MediaStoreWriter
import ir.amiraligrr.motionx.core.storage.ProjectFiles
import ir.amiraligrr.motionx.engine.effects.EffectCatalog
import ir.amiraligrr.motionx.engine.video.CompositionFactory
import ir.amiraligrr.motionx.engine.video.DeviceCapabilities
import ir.amiraligrr.motionx.engine.video.TimelineThumbnailLoader
import ir.amiraligrr.motionx.engine.video.ExportSummary
import ir.amiraligrr.motionx.engine.video.VideoExporter
import ir.amiraligrr.motionx.engine.video.VideoPreviewController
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
import java.io.File
import java.util.UUID
import javax.inject.Inject

sealed interface ExportUiState {
    data object Idle : ExportUiState
    data class Preparing(val message: String = "") : ExportUiState
    data class Exporting(val progress: Float) : ExportUiState
    data class Success(val summary: ExportSummary, val publishedUri: Uri?) : ExportUiState
    data class Error(val message: String) : ExportUiState
}

data class VideoEditorUiState(
    val loading: Boolean = true,
    val project: MotionXProject? = null,
    val selectedClipId: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val saving: Boolean = false,
    val lastSavedAt: Long = 0L,
    val isPremium: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val error: String? = null,
    val export: ExportUiState = ExportUiState.Idle,
    val codecSupport: DeviceCapabilities.CodecSupport? = null,
    val importing: Boolean = false,
    val timelineFrames: Map<String, List<androidx.compose.ui.graphics.ImageBitmap>> = emptyMap(),
)

@HiltViewModel
class VideoEditorViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val projectRepository: ProjectRepository,
    private val mediaProbe: MediaProbe,
    private val projectFiles: ProjectFiles,
    private val mediaStoreWriter: MediaStoreWriter,
    entitlementRepository: EntitlementRepository,
    private val settingsRepository: SettingsRepository,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @IoDispatcher private val io: CoroutineDispatcher,
) : ViewModel() {

    private val _state = MutableStateFlow(VideoEditorUiState())
    val state: StateFlow<VideoEditorUiState> = _state.asStateFlow()

    private var history: EditHistory<MotionXProject>? = null
    private var preview: VideoPreviewController? = null
    private val exporter = VideoExporter(appContext)
    private val thumbnailLoader = TimelineThumbnailLoader(appContext)
    private var saveJob: Job? = null
    private var previewJob: Job? = null
    private var exportJob: Job? = null
    private var premium = false
    private var loaded = false

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
                _state.update { state ->
                    state.copy(durationMs = preview?.durationMs()?.takeIf { it > 0 } ?: state.durationMs)
                }
            }
        }

        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
            _state.update { it.copy(error = error.message ?: "Preview error") }
        }
    }

    init {
        viewModelScope.launch {
            entitlementRepository.premiumState.collectLatest { premiumState ->
                premium = premiumState.isActive()
                _state.update { it.copy(isPremium = premium) }
                if (loaded) refreshPreview()
            }
        }
        viewModelScope.launch {
            while (true) {
                delay(120)
                val controller = preview ?: continue
                if (_state.value.isPlaying) {
                    _state.update {
                        it.copy(
                            positionMs = controller.currentPositionMs(),
                            durationMs = controller.durationMs().takeIf { duration -> duration > 0 } ?: it.durationMs,
                        )
                    }
                }
            }
        }
        _state.update { it.copy(codecSupport = DeviceCapabilities.query()) }
    }

    fun load(projectId: String) {
        if (loaded) return
        loaded = true
        viewModelScope.launch {
            val project = withContext(io) { projectRepository.get(projectId) }
            if (project == null) {
                _state.update { it.copy(loading = false, error = "Project not found") }
                return@launch
            }
            history = EditHistory(project)
            _state.update {
                it.copy(
                    loading = false,
                    project = project,
                    durationMs = TimelineEngine.durationMs(project),
                    canUndo = false,
                    canRedo = false,
                    selectedClipId = TimelineEngine.videoClips(project).firstOrNull()?.id,
                )
            }
            initPreview(project)
            loadTimelineFrames(project)
        }
    }

    private fun initPreview(project: MotionXProject) {
        if (preview == null) {
            preview = VideoPreviewController(appContext).also { it.addListener(playerListener) }
        }
        viewModelScope.launch {
            val composition = withContext(io) {
                CompositionFactory.build(appContext, project, includeWatermark = !premium, includeText = false)
            }
            preview?.setComposition(composition)
        }
    }

    fun attachSurface(surface: Surface, width: Int, height: Int) {
        preview?.attachSurface(surface, width, height)
    }

    fun detachSurface() {
        preview?.detachSurface()
    }

    fun togglePlayback() {
        val controller = preview ?: return
        if (controller.isPlaying()) controller.pause() else controller.play()
    }

    fun seekTo(positionMs: Long) {
        preview?.seekTo(positionMs.coerceAtLeast(0L))
        _state.update { it.copy(positionMs = positionMs) }
    }

    fun selectClip(clipId: String?) {
        _state.update { it.copy(selectedClipId = clipId) }
        val project = _state.value.project ?: return
        val clip = clipId?.let { TimelineEngine.findClip(project, it)?.second } ?: return
        if (clip.text != null && _state.value.positionMs !in clip.startMs..clip.endMs) {
            seekTo(clip.startMs)
        }
    }

    fun currentProject(): MotionXProject? = _state.value.project

    fun undo() {
        val previous = history?.undo() ?: return
        _state.update { it.copy(project = previous, canUndo = history?.canUndo == true, canRedo = history?.canRedo == true) }
        afterEdit(previous, rebuild = true)
    }

    fun redo() {
        val next = history?.redo() ?: return
        _state.update { it.copy(project = next, canUndo = history?.canUndo == true, canRedo = history?.canRedo == true) }
        afterEdit(next, rebuild = true)
    }

    fun addMedia(uris: List<Uri>, onDone: (() -> Unit)? = null) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _state.update { it.copy(importing = true) }
            val imported = mutableListOf<ir.amiraligrr.motionx.core.model.MediaAsset>()
            uris.forEach { uri ->
                mediaProbe.takePersistablePermission(uri)
                mediaProbe.probe(uri)?.let { asset ->
                    imported += if (asset.kind == ir.amiraligrr.motionx.core.model.AssetKind.IMAGE && asset.durationMs <= 0L) {
                        asset.copy(durationMs = 4_000L)
                    } else asset
                }
            }
            var project = _state.value.project
            imported.forEach { asset ->
                project = project?.let { TimelineEngine.appendVideoClip(it, asset) }
            }
            _state.update { it.copy(importing = false) }
            if (project != null) {
                updateProject(project, rebuild = true)
            } else {
                _state.update { it.copy(error = "Could not import the selected media.") }
            }
            onDone?.invoke()
        }
    }

    fun addAudio(uri: Uri) {
        viewModelScope.launch {
            _state.update { it.copy(importing = true) }
            mediaProbe.takePersistablePermission(uri)
            val asset = mediaProbe.probe(uri)
            _state.update { it.copy(importing = false) }
            val project = _state.value.project ?: return@launch
            if (asset == null || asset.kind != ir.amiraligrr.motionx.core.model.AssetKind.AUDIO) {
                _state.update { it.copy(error = "The selected file is not audio.") }
                return@launch
            }
            updateProject(TimelineEngine.appendAudioClip(project, asset, _state.value.positionMs), rebuild = true)
        }
    }

    fun addText(spec: TextSpec) {
        val project = _state.value.project ?: return
        updateProject(
            TimelineEngine.addTextClip(project, spec, startMs = _state.value.positionMs, durationMs = 3_000L),
            rebuild = false,
        )
    }

    fun updateText(clipId: String, spec: TextSpec) {
        val project = _state.value.project ?: return
        updateProject(TimelineEngine.updateText(project, clipId, spec), rebuild = false)
    }

    fun splitAtPlayhead() {
        val project = _state.value.project ?: return
        val selected = _state.value.selectedClipId
        val frame = TimelineEngine.findClip(project, selected ?: "")?.second
            ?: TimelineEngine.clipAt(project, TrackType.VIDEO, _state.value.positionMs)
            ?: return
        updateProject(TimelineEngine.splitClip(project, frame.id, _state.value.positionMs), rebuild = true)
    }

    fun deleteSelected() {
        val project = _state.value.project ?: return
        val clipId = _state.value.selectedClipId ?: return
        updateProject(TimelineEngine.deleteClip(project, clipId), rebuild = true)
        _state.update { it.copy(selectedClipId = null) }
    }

    fun duplicateSelected() {
        val project = _state.value.project ?: return
        val clipId = _state.value.selectedClipId ?: return
        updateProject(TimelineEngine.duplicateClip(project, clipId), rebuild = true)
    }

    fun trimSelected(trimStartMs: Long, trimEndMs: Long) {
        val project = _state.value.project ?: return
        val clipId = _state.value.selectedClipId ?: return
        updateProject(TimelineEngine.trimClip(project, clipId, trimStartMs, trimEndMs), rebuild = true)
    }

    fun setClipVolume(volume: Float) {
        val project = _state.value.project ?: return
        val clip = TimelineEngine.findClip(project, _state.value.selectedClipId ?: return)?.second ?: return
        updateProject(TimelineEngine.updateClip(project, clip.copy(volume = volume.coerceIn(0f, 2f))), rebuild = true)
    }

    fun addEffect(typeId: String) {
        val project = _state.value.project ?: return
        val clip = TimelineEngine.findClip(project, _state.value.selectedClipId ?: "")?.second
        val definition = EffectCatalog.find(typeId) ?: return
        if (definition.premium && !premium) {
            _state.update { it.copy(error = "PREMIUM_REQUIRED") }
            return
        }
        val effect = EffectCatalog.create(
            typeId = typeId,
            startMs = 0L,
            endMs = clip?.durationMs,
        ) ?: return
        updateProject(TimelineEngine.addEffect(project, clip?.id, effect), rebuild = true)
    }

    fun applyFilter(presetId: String) {
        val project = _state.value.project ?: return
        val clipId = _state.value.selectedClipId ?: return
        val clip = TimelineEngine.findClip(project, clipId)?.second ?: return
        val withoutFilters = clip.effects.filterNot { it.typeId.startsWith("motionx.filter.") }
        val preset = EffectCatalog.filtersList.firstOrNull { it.id == presetId } ?: return
        if (preset.premium && !premium) {
            _state.update { it.copy(error = "PREMIUM_REQUIRED") }
            return
        }
        val filter = EffectCatalog.filterEffect(preset)
        val updated = if (filter == null) withoutFilters else withoutFilters + filter
        updateProject(TimelineEngine.updateClip(project, clip.copy(effects = updated)), rebuild = true)
    }

    fun duplicateEffect(effectId: String) {
        val project = _state.value.project ?: return
        val clip = TimelineEngine.findClip(project, _state.value.selectedClipId ?: "")?.second
        val source = clip?.effects?.firstOrNull { it.id == effectId }
            ?: project.globalEffects.firstOrNull { it.id == effectId } ?: return
        val copy = source.copy(
            id = UUID.randomUUID().toString(),
            keyframes = source.keyframes.mapValues { (_, frames) -> frames.map { it.copy() } },
        )
        val updatedClip = clip?.copy(effects = clip.effects + copy)
        if (updatedClip != null) {
            updateProject(TimelineEngine.updateClip(project, updatedClip), rebuild = true)
        } else {
            updateProject(project.copy(globalEffects = project.globalEffects + copy), rebuild = true)
        }
    }

    fun updateEffect(effect: EffectInstance) {
        val project = _state.value.project ?: return
        val clipId = _state.value.selectedClipId
        val isGlobal = project.globalEffects.any { it.id == effect.id }
        updateProject(TimelineEngine.updateEffect(project, if (isGlobal) null else clipId, effect), rebuild = true)
    }

    fun removeEffect(effectId: String) {
        val project = _state.value.project ?: return
        val clipId = _state.value.selectedClipId
        val isGlobal = project.globalEffects.any { it.id == effectId }
        updateProject(TimelineEngine.removeEffect(project, if (isGlobal) null else clipId, effectId), rebuild = true)
    }

    fun addKeyframe(effectId: String, paramKey: String) {
        val project = _state.value.project ?: return
        val clip = TimelineEngine.findClip(project, _state.value.selectedClipId ?: "")?.second
        val effect = (clip?.effects?.firstOrNull { it.id == effectId })
            ?: project.globalEffects.firstOrNull { it.id == effectId } ?: return
        val baseTimeMs = if (clip != null) (_state.value.positionMs - clip.startMs).coerceAtLeast(0L) else _state.value.positionMs
        val value = effect.valueAt(paramKey, baseTimeMs, effect.params[paramKey] ?: 0f)
        val existing = effect.keyframes[paramKey].orEmpty().filterNot { it.timeMs == baseTimeMs }
        val updated = effect.copy(keyframes = effect.keyframes + (paramKey to (existing + Keyframe(baseTimeMs, value)).sortedBy { it.timeMs }))
        updateEffect(updated)
    }

    fun removeKeyframe(effectId: String, paramKey: String, timeMs: Long) {
        val project = _state.value.project ?: return
        val clip = TimelineEngine.findClip(project, _state.value.selectedClipId ?: "")?.second
        val effect = (clip?.effects?.firstOrNull { it.id == effectId })
            ?: project.globalEffects.firstOrNull { it.id == effectId } ?: return
        val updatedFrames = effect.keyframes[paramKey].orEmpty().filterNot { it.timeMs == timeMs }
        val updated = effect.copy(
            keyframes = if (updatedFrames.isEmpty()) effect.keyframes - paramKey else effect.keyframes + (paramKey to updatedFrames),
        )
        updateEffect(updated)
    }

    fun updateClipTransformKeyframes(clipId: String, param: String, atMs: Long, value: Float) {
        val project = _state.value.project ?: return
        val clip = TimelineEngine.findClip(project, clipId)?.second ?: return
        val effect = clip.effects.firstOrNull { it.typeId == "motionx.transform" }
            ?: EffectInstance(id = UUID.randomUUID().toString(), typeId = "motionx.transform", endMs = clip.durationMs)
        val frames = effect.keyframes[param].orEmpty().filterNot { it.timeMs == atMs } + Keyframe(atMs, value)
        val updated = effect.copy(keyframes = effect.keyframes + (param to frames.sortedBy { it.timeMs }))
        val others = clip.effects.filterNot { it.id == effect.id }
        updateProject(TimelineEngine.updateClip(project, clip.copy(effects = others + updated)), rebuild = true)
    }

    fun updateProjectSettings(title: String, canvas: ir.amiraligrr.motionx.core.model.CanvasSpec) {
        val project = _state.value.project ?: return
        updateProject(project.copy(title = title.trim().ifBlank { project.title }, canvas = canvas), rebuild = true)
    }

    fun setTrackHidden(trackId: String, hidden: Boolean) {
        val project = _state.value.project ?: return
        updateProject(TimelineEngine.setTrackHidden(project, trackId, hidden), rebuild = true)
    }

    fun setTrackMuted(trackId: String, muted: Boolean) {
        val project = _state.value.project ?: return
        updateProject(TimelineEngine.setTrackMuted(project, trackId, muted), rebuild = true)
    }

    fun setTrackLocked(trackId: String, locked: Boolean) {
        val project = _state.value.project ?: return
        updateProject(TimelineEngine.setTrackLocked(project, trackId, locked), rebuild = false)
    }

    fun moveClip(clipId: String, newStartMs: Long) {
        val project = _state.value.project ?: return
        updateProject(TimelineEngine.moveClip(project, clipId, newStartMs), rebuild = true)
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    private fun updateProject(project: MotionXProject, rebuild: Boolean) {
        val next = history?.push(project) ?: project
        _state.update {
            it.copy(
                project = next,
                durationMs = TimelineEngine.durationMs(next),
                canUndo = history?.canUndo == true,
                canRedo = history?.canRedo == true,
            )
        }
        afterEdit(next, rebuild)
    }

    private fun afterEdit(project: MotionXProject, rebuild: Boolean) {
        loadTimelineFrames(project)
        scheduleSave()
        if (rebuild) refreshPreview()
    }

    private fun loadTimelineFrames(project: MotionXProject) {
        val current = _state.value.timelineFrames
        val missing = TimelineEngine.videoClips(project).filter { clip ->
            clip.id !in current && project.assets.any { it.id == clip.assetId }
        }
        if (missing.isEmpty()) return
        viewModelScope.launch {
            val loaded = withContext(io) {
                missing.mapNotNull { clip ->
                    val asset = project.assets.firstOrNull { it.id == clip.assetId } ?: return@mapNotNull null
                    val frames = thumbnailLoader.load(
                        uri = asset.uri,
                        trimStartMs = clip.trimStartMs,
                        trimEndMs = clip.trimEndMs,
                        isImage = asset.kind == ir.amiraligrr.motionx.core.model.AssetKind.IMAGE,
                        heightPx = 64,
                        count = 3,
                    )
                    if (frames.isEmpty()) null else clip.id to frames.map { it.asImageBitmap() }
                }.toMap()
            }
            if (loaded.isNotEmpty()) {
                _state.update { it.copy(timelineFrames = it.timelineFrames + loaded) }
            }
        }
    }

    private fun scheduleSave() {
        val project = _state.value.project ?: return
        saveJob?.cancel()
        _state.update { it.copy(saving = true) }
        saveJob = viewModelScope.launch {
            delay(450)
            runCatching { projectRepository.save(project) }
                .onSuccess { saved ->
                    _state.update { it.copy(saving = false, lastSavedAt = saved.updatedAt, project = saved) }
                }
                .onFailure { error ->
                    _state.update { it.copy(saving = false, error = error.message ?: "Autosave failed") }
                }
        }
    }

    fun saveNow() {
        val project = _state.value.project ?: return
        applicationScope.launch {
            runCatching { projectRepository.save(project) }
        }
    }

    private fun refreshPreview() {
        val project = _state.value.project ?: return
        if (TimelineEngine.videoClips(project).isEmpty()) return
        previewJob?.cancel()
        previewJob = viewModelScope.launch {
            delay(320)
            val wasPlaying = _state.value.isPlaying
            val position = preview?.currentPositionMs() ?: 0L
            val controller = preview ?: return@launch
            val composition = withContext(io) {
                CompositionFactory.build(appContext, project, includeWatermark = !premium, includeText = false)
            }
            controller.setComposition(composition)
            if (wasPlaying) controller.play()
            if (position > 0) controller.seekTo(position)
        }
    }

    fun export(options: VideoExportOptions) {
        if (exportJob?.isActive == true) return
        val project = _state.value.project ?: return
        if (options.resolution != ExportResolution.P1080 && !premium) {
            _state.update { it.copy(export = ExportUiState.Error("PREMIUM_REQUIRED")) }
            return
        }
        exportJob = viewModelScope.launch {
            _state.update { it.copy(export = ExportUiState.Preparing()) }
            val freeSpace = projectFiles.freeSpaceBytes()
            val target = DeviceCapabilities.outputSize(project.canvas.width, project.canvas.height, options.resolution)
            val estimated = target.first.toLong() * target.second * 3L * options.fps / 8L
            if (freeSpace < estimated) {
                _state.update { it.copy(export = ExportUiState.Error("STORAGE_LOW")) }
                return@launch
            }
            val output = projectFiles.newExportFile("mp4")
            runCatching {
                exporter.export(
                    project = project,
                    options = options.copy(includeWatermark = !premium),
                    includeWatermark = !premium,
                    outputFile = output,
                    onProgress = { progress ->
                        _state.update { it.copy(export = ExportUiState.Exporting(progress)) }
                    },
                )
            }.onSuccess { summary ->
                val published = runCatching { mediaStoreWriter.publishVideo(summary.file) }.getOrNull()
                saveThumbnail(project.id, summary.file)
                _state.update { it.copy(export = ExportUiState.Success(summary, published)) }
            }.onFailure { error ->
                output.delete()
                _state.update {
                    it.copy(export = ExportUiState.Error(error.message ?: error::class.java.simpleName))
                }
            }
        }
    }

    fun cancelExport() {
        exporter.cancel()
        exportJob?.cancel()
        _state.update { it.copy(export = ExportUiState.Idle) }
    }

    fun dismissExport() {
        _state.update { it.copy(export = ExportUiState.Idle) }
    }

    private suspend fun saveThumbnail(projectId: String, video: File) {
        withContext(io) {
            runCatching {
                val retriever = MediaMetadataRetriever()
                retriever.setDataSource(video.absolutePath)
                val frame = retriever.getFrameAtTime(500_000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                retriever.release()
                frame?.let {
                    val scaled = Bitmap.createScaledBitmap(it, 480, (480f * it.height / it.width).toInt().coerceAtLeast(1), true)
                    val path = projectFiles.saveThumbnail(projectId, scaled)
                    if (path != null) projectRepository.setThumbnail(projectId, path)
                    if (scaled !== it) it.recycle()
                }
            }
        }
    }

    fun suggestedExportOptions(): VideoExportOptions {
        val project = _state.value.project
        val codecSupport = DeviceCapabilities.query()
        val codec = if (!codecSupport.h264 && codecSupport.hevc) VideoCodec.HEVC else VideoCodec.H264
        return VideoExportOptions(
            resolution = ExportResolution.P1080,
            fps = project?.canvas?.fps?.coerceIn(24, 60) ?: 30,
            codec = codec,
            includeWatermark = !premium,
        )
    }

    override fun onCleared() {
        saveNow()
        exporter.cancel()
        preview?.removeListener(playerListener)
        preview?.release()
        preview = null
        super.onCleared()
    }
}
