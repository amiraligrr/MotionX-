package ir.amiraligrr.motionx.feature.three

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.provider.OpenableColumns
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import ir.amiraligrr.motionx.core.common.IoDispatcher
import ir.amiraligrr.motionx.core.data.ProjectRepository
import ir.amiraligrr.motionx.core.data.SettingsRepository
import ir.amiraligrr.motionx.core.model.Camera3D
import ir.amiraligrr.motionx.core.model.CameraProjection
import ir.amiraligrr.motionx.core.model.Effect3DCatalog
import ir.amiraligrr.motionx.core.model.Effect3DPreset
import ir.amiraligrr.motionx.core.model.EffectInstance
import ir.amiraligrr.motionx.core.model.Interpolation
import ir.amiraligrr.motionx.core.model.Keyframe
import ir.amiraligrr.motionx.core.model.Light3D
import ir.amiraligrr.motionx.core.model.Light3DType
import ir.amiraligrr.motionx.core.model.Material3D
import ir.amiraligrr.motionx.core.model.Material3DPresets
import ir.amiraligrr.motionx.core.model.MaterialChannels
import ir.amiraligrr.motionx.core.model.ModelAsset3D
import ir.amiraligrr.motionx.core.model.MotionBlurSettings3D
import ir.amiraligrr.motionx.core.model.MotionXProject
import ir.amiraligrr.motionx.core.model.Object3DType
import ir.amiraligrr.motionx.core.model.PreviewQualitySettings
import ir.amiraligrr.motionx.core.model.Primitive3D
import ir.amiraligrr.motionx.core.model.Primitive3DType
import ir.amiraligrr.motionx.core.model.Scene3DDocument
import ir.amiraligrr.motionx.core.model.Scene3DFactory
import ir.amiraligrr.motionx.core.model.Scene3DEngine
import ir.amiraligrr.motionx.core.model.SceneBackground3D
import ir.amiraligrr.motionx.core.model.SceneEnvironment3D
import ir.amiraligrr.motionx.core.model.SceneObject3D
import ir.amiraligrr.motionx.core.model.Text3D
import ir.amiraligrr.motionx.core.model.Transform3D
import ir.amiraligrr.motionx.core.model.TransformChannels
import ir.amiraligrr.motionx.core.storage.MediaStoreWriter
import ir.amiraligrr.motionx.engine.three.assets.ThreeAssetCatalog
import ir.amiraligrr.motionx.engine.three.assets.ThreeCatalogItem
import ir.amiraligrr.motionx.engine.three.io.ModelAssetCache
import ir.amiraligrr.motionx.engine.three.io.ModelFileStore
import ir.amiraligrr.motionx.engine.three.io.ModelImportException
import ir.amiraligrr.motionx.engine.three.math.Mat4
import ir.amiraligrr.motionx.engine.three.math.Vec3
import ir.amiraligrr.motionx.engine.three.scene.SceneEvaluator
import ir.amiraligrr.motionx.engine.three.render.ExportOptions
import ir.amiraligrr.motionx.engine.three.render.SceneExporter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import javax.inject.Inject
import kotlin.math.max

enum class ThreeTab(val label: String) {
    LAYERS("Layers"),
    TRANSFORM("Transform"),
    MATERIAL("Material"),
    EFFECTS("Effects"),
    TIMELINE("Timeline"),
    SCENE("Scene"),
}

enum class KeyframeTargetKind { TRANSFORM, MATERIAL, EFFECT }

data class KeyframeTarget(
    val kind: KeyframeTargetKind,
    val param: String,
    val objectId: String? = null,
    val materialId: String? = null,
    val effectId: String? = null,
)

data class ThreeEditorUiState(
    val loading: Boolean = true,
    val projectId: String = "",
    val title: String = "",
    val canvasWidth: Int = 1920,
    val canvasHeight: Int = 1080,
    val scene: Scene3DDocument = Scene3DDocument(),
    val selectedIds: List<String> = emptyList(),
    val selectedMaterialId: String? = null,
    val tab: ThreeTab = ThreeTab.LAYERS,
    val playheadMs: Long = 0L,
    val playing: Boolean = false,
    val undoCount: Int = 0,
    val redoCount: Int = 0,
    val curveTarget: KeyframeTarget? = null,
    val selectedKeyframeMs: Long? = null,
    val copiedEffect: EffectInstance? = null,
    val error: String? = null,
    val savedAtMs: Long = 0L,
    val modelLoading: Boolean = false,
) {
    val primaryObjectId: String? get() = selectedIds.lastOrNull()
}

data class ExportUiState(
    val running: Boolean = false,
    val progress: Float = 0f,
    val kind: String = "",
    val message: String? = null,
    val error: String? = null,
    val outputUri: String? = null,
)

enum class DownloadStatus { DOWNLOADING, DONE, FAILED }

data class DownloadUi(
    val status: DownloadStatus,
    val progress: Float = 0f,
    val bytes: Long = 0,
    val totalBytes: Long = 0,
    val error: String? = null,
)

@Serializable
data class SavedAsset(
    val asset: ModelAsset3D,
    val materials: List<Material3D> = emptyList(),
    val categoryId: String = "props",
    val favorite: Boolean = false,
    val source: String = "download",
    val previewTransform: Transform3D? = null,
    val savedAtMs: Long = 0L,
)

@Serializable
data class ThreeLibraryFile(
    val assets: List<SavedAsset> = emptyList(),
    val favoriteCatalogIds: List<String> = emptyList(),
    val customPresets: List<Effect3DPreset> = emptyList(),
)

data class ThreeLibraryUiState(
    val assets: List<SavedAsset> = emptyList(),
    val favoriteCatalogIds: Set<String> = emptySet(),
    val customPresets: List<Effect3DPreset> = emptyList(),
    val downloads: Map<String, DownloadUi> = emptyMap(),
    val importing: Boolean = false,
    val message: String? = null,
    val error: String? = null,
)

@HiltViewModel
class ThreeEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val projectRepository: ProjectRepository,
    private val settingsRepository: SettingsRepository,
    private val mediaStoreWriter: MediaStoreWriter,
    @IoDispatcher private val io: CoroutineDispatcher,
) : ViewModel() {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false }
    private val libraryFile = File(context.filesDir, "three_library.json")
    private val downloadsDir = File(context.filesDir, "model_downloads").apply { mkdirs() }
    private val texturesDir = File(context.filesDir, "textures3d").apply { mkdirs() }
    private val modelFileStore = ModelFileStore(context)
    private val exporter = SceneExporter(context)

    private val _state = MutableStateFlow(ThreeEditorUiState())
    val state: StateFlow<ThreeEditorUiState> = _state.asStateFlow()

    private val _quality = MutableStateFlow(PreviewQualitySettings())
    val quality: StateFlow<PreviewQualitySettings> = _quality.asStateFlow()

    private val _export = MutableStateFlow(ExportUiState())
    val export: StateFlow<ExportUiState> = _export.asStateFlow()

    private val _library = MutableStateFlow(ThreeLibraryUiState())
    val library: StateFlow<ThreeLibraryUiState> = _library.asStateFlow()

    private val undoStack = ArrayDeque<Scene3DDocument>()
    private val redoStack = ArrayDeque<Scene3DDocument>()
    private var autosaveJob: Job? = null
    private var playJob: Job? = null
    private var exportJob: Job? = null
    private var playStartRealtime = 0L
    private var playStartMs = 0L
    @Volatile private var cancelExport = false
    private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var latestProject: MotionXProject? = null
    private val downloadJobs = HashMap<String, Job>()

    init {
        val projectId = savedStateHandle.get<String>("projectId").orEmpty()
        viewModelScope.launch { loadProject(projectId) }
        viewModelScope.launch {
            settingsRepository.settings.collect { _quality.value = it.previewQuality.sanitized() }
        }
        viewModelScope.launch { loadLibrary() }
    }

    private suspend fun loadProject(projectId: String) {
        val project = withContext(io) { projectRepository.get(projectId) }
        val scene = project?.scene3d
        if (project == null || scene == null) {
            _state.value = _state.value.copy(
                loading = false,
                error = "Could not open this project. It may not be a 3D project or was removed.",
            )
            return
        }
        latestProject = project
        _state.value = _state.value.copy(
            loading = false,
            projectId = project.id,
            title = project.title,
            canvasWidth = project.canvas.width,
            canvasHeight = project.canvas.height,
            scene = scene,
            selectedIds = scene.objects.firstOrNull { it.type == Object3DType.PRIMITIVE }?.let { listOf(it.id) } ?: emptyList(),
            selectedMaterialId = scene.objects.firstOrNull { it.type == Object3DType.PRIMITIVE }?.materialId,
            savedAtMs = project.updatedAt,
        )
        _state.value.selectedIds.firstOrNull()?.let { id ->
            _state.value = _state.value.copy(selectedMaterialId = materialIdForSelection(_state.value.scene, id, _state.value.selectedMaterialId))
        }
        if (scene.models.isNotEmpty()) {
            _state.value = _state.value.copy(modelLoading = true)
            withContext(io) { scene.models.forEach { ModelAssetCache.load(it) } }
            val missing = scene.models.filter { ModelAssetCache.get(it.id) == null }
            _state.value = _state.value.copy(
                modelLoading = false,
                error = if (missing.isNotEmpty()) "Missing model files: ${missing.joinToString { it.name }}. Re-import them from My Assets." else _state.value.error,
            )
        }
    }

    // ------------------------------------------------------------------ persistence

    private fun scheduleSave() {
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch {
            delay(450)
            saveLatest()
        }
    }

    private suspend fun saveLatest() {
        val project = latestProject ?: return
        val saved = withContext(io) { runCatching { projectRepository.save(project) }.getOrNull() } ?: return
        latestProject = saved
        _state.value = _state.value.copy(savedAtMs = saved.updatedAt)
    }

    fun flushSave() {
        val project = latestProject ?: return
        persistScope.launch { runCatching { projectRepository.save(project) } }
    }

    override fun onCleared() {
        super.onCleared()
        playJob?.cancel()
        val project = latestProject
        if (project != null) {
            persistScope.launch { runCatching { projectRepository.save(project) } }
        }
    }

    private fun loadLibrary() {
        val parsed = runCatching {
            if (libraryFile.exists()) json.decodeFromString<ThreeLibraryFile>(libraryFile.readText()) else ThreeLibraryFile()
        }.getOrDefault(ThreeLibraryFile())
        _library.value = _library.value.copy(
            assets = parsed.assets,
            favoriteCatalogIds = parsed.favoriteCatalogIds.toSet(),
            customPresets = parsed.customPresets,
        )
    }

    private fun saveLibrary() {
        val lib = _library.value
        val file = ThreeLibraryFile(
            assets = lib.assets,
            favoriteCatalogIds = lib.favoriteCatalogIds.toList(),
            customPresets = lib.customPresets,
        )
        persistScope.launch {
            runCatching { libraryFile.writeText(json.encodeToString(file)) }
        }
    }

    // ------------------------------------------------------------------ core mutation + undo

    private fun mutate(undo: Boolean = true, transform: (Scene3DDocument) -> Scene3DDocument) {
        val current = _state.value.scene
        val next = transform(current)
        if (next == current) return
        if (undo) {
            undoStack.addLast(current)
            while (undoStack.size > 40) undoStack.removeFirst()
            redoStack.clear()
        }
        applyScene(next)
    }

    private fun applyScene(next: Scene3DDocument) {
        val project = latestProject ?: return
        latestProject = project.copy(scene3d = next)
        _state.value = _state.value.copy(
            scene = next,
            undoCount = undoStack.size,
            redoCount = redoStack.size,
            error = null,
        )
        scheduleSave()
    }

    fun undo() {
        val previous = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(_state.value.scene)
        applyScene(previous)
        pruneSelection()
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(_state.value.scene)
        applyScene(next)
        pruneSelection()
    }

    private fun pruneSelection() {
        val s = _state.value
        val existing = s.scene.objects.map { it.id }.toSet()
        val selected = s.selectedIds.filter { it in existing }
        _state.value = s.copy(
            selectedIds = selected,
            selectedMaterialId = selected.lastOrNull()?.let { materialIdForSelection(s.scene, it, s.selectedMaterialId) }
                ?: s.selectedMaterialId?.takeIf { id -> s.scene.materials.any { it.id == id } },
            curveTarget = s.curveTarget?.takeIf { target ->
                when (target.kind) {
                    KeyframeTargetKind.TRANSFORM -> target.objectId in existing
                    KeyframeTargetKind.EFFECT -> target.objectId in existing
                    KeyframeTargetKind.MATERIAL -> s.scene.materials.any { it.id == target.materialId }
                }
            },
        )
    }

    fun setError(message: String?) {
        _state.value = _state.value.copy(error = message)
    }

    // ------------------------------------------------------------------ selection / navigation

    fun selectTab(tab: ThreeTab) {
        _state.value = _state.value.copy(tab = tab)
    }

    fun selectObject(id: String?, additive: Boolean = false) {
        val s = _state.value
        if (id == null) {
            _state.value = s.copy(selectedIds = emptyList())
            return
        }
        if (s.scene.objects.none { it.id == id }) return
        val nextSelection = when {
            !additive -> listOf(id)
            id in s.selectedIds -> s.selectedIds - id
            else -> s.selectedIds + id
        }
        _state.value = s.copy(
            selectedIds = nextSelection,
            selectedMaterialId = nextSelection.lastOrNull()?.let { materialIdForSelection(s.scene, it, s.selectedMaterialId) },
            curveTarget = null,
            selectedKeyframeMs = null,
        )
    }

    fun setSelectedMaterial(materialId: String) {
        _state.value = _state.value.copy(selectedMaterialId = materialId)
    }

    private fun materialIdForSelection(scene: Scene3DDocument, objectId: String, fallback: String?): String? {
        val obj = scene.objects.firstOrNull { it.id == objectId } ?: return fallback
        val direct = obj.materialId?.takeIf { id -> scene.materials.any { it.id == id } }
        if (direct != null) return direct
        val model = obj.modelId?.let { mid -> scene.models.firstOrNull { it.id == mid } }
        model?.materialIds?.firstOrNull { id -> scene.materials.any { it.id == id } }?.let { return it }
        return fallback?.takeIf { id -> scene.materials.any { it.id == id } } ?: scene.materials.firstOrNull()?.id
    }

    // ------------------------------------------------------------------ playback / timeline

    fun togglePlay() {
        if (_state.value.playing) pausePlayback() else startPlayback()
    }

    private fun startPlayback() {
        val s = _state.value
        if (s.scene.durationMs <= 0L) return
        val startMs = if (s.playheadMs >= s.scene.durationMs) 0L else s.playheadMs
        playStartMs = startMs
        playStartRealtime = SystemClock.elapsedRealtime()
        _state.value = s.copy(playing = true, playheadMs = startMs)
        playJob?.cancel()
        playJob = viewModelScope.launch {
            while (isActive) {
                val now = playStartMs + (SystemClock.elapsedRealtime() - playStartRealtime)
                val duration = _state.value.scene.durationMs
                if (now >= duration) {
                    _state.value = _state.value.copy(playheadMs = duration, playing = false)
                    break
                }
                _state.value = _state.value.copy(playheadMs = now)
                delay(16)
            }
        }
    }

    private fun pausePlayback() {
        playJob?.cancel()
        playJob = null
        _state.value = _state.value.copy(playing = false)
    }

    fun pause() = pausePlayback()

    fun seekTo(timeMs: Long) {
        if (_state.value.playing) pausePlayback()
        val duration = _state.value.scene.durationMs
        _state.value = _state.value.copy(playheadMs = timeMs.coerceIn(0L, duration))
    }

    fun stepFrame(direction: Int) {
        val s = _state.value
        val frameMs = 1000L / s.scene.fps.coerceIn(1, 120)
        seekTo(s.playheadMs + direction * frameMs)
    }

    fun setDuration(durationMs: Long) {
        mutate { Scene3DEngine.setDuration(it, durationMs) }
    }

    fun setFps(fps: Int) {
        mutate { Scene3DEngine.setFps(it, fps) }
    }

    fun setPlayheadFromDrag(timeMs: Long) = seekTo(timeMs)

    fun selectCurveTarget(target: KeyframeTarget?) {
        _state.value = _state.value.copy(curveTarget = target, selectedKeyframeMs = null)
    }

    fun selectKeyframe(timeMs: Long?) {
        _state.value = _state.value.copy(selectedKeyframeMs = timeMs)
    }

    // ------------------------------------------------------------------ object creation / management

    private fun selectNew(objId: String, materialId: String? = null) {
        val s = _state.value
        _state.value = s.copy(
            selectedIds = listOf(objId),
            selectedMaterialId = materialId ?: s.scene.objects.firstOrNull { it.id == objId }?.materialId,
            curveTarget = null,
        )
    }

    fun addPrimitive(kind: Primitive3DType) {
        val count = _state.value.scene.objects.count { it.type == Object3DType.PRIMITIVE && it.primitive?.type == kind } + 1
        val (obj, material) = Scene3DFactory.createPrimitive(kind, "", count)
        mutate { Scene3DEngine.addObject(it, obj, material) }
        selectNew(obj.id, material.id)
        selectTab(ThreeTab.TRANSFORM)
    }

    fun addLight(type: Light3DType) {
        val count = _state.value.scene.objects.count { it.type == Object3DType.LIGHT && it.light?.type == type } + 1
        val obj = Scene3DFactory.createLight(type, count)
        mutate { Scene3DEngine.addObject(it, obj) }
        selectNew(obj.id)
        selectTab(ThreeTab.TRANSFORM)
    }

    fun addCamera() {
        val count = _state.value.scene.objects.count { it.type == Object3DType.CAMERA } + 1
        val cam = Scene3DFactory.createCamera(count)
        mutate { Scene3DEngine.addCamera(it, cam) }
        selectNew(cam.id)
        selectTab(ThreeTab.TRANSFORM)
    }

    fun addText() {
        val material = Scene3DFactory.defaultMaterial(Scene3DFactory.newId("mat"), "Text Material").copy(baseColor = "#FFFFFFFF", emission = 0.35f, emissionColor = "#FFFFFFFF", metallic = 0f, roughness = 0.4f)
        val obj = Scene3DFactory.createText(material.id)
        mutate { Scene3DEngine.addObject(it, obj, material) }
        selectNew(obj.id, material.id)
        selectTab(ThreeTab.TRANSFORM)
    }

    fun deleteSelected() {
        val ids = _state.value.selectedIds
        if (ids.isEmpty()) return
        mutate { scene -> ids.fold(scene) { acc, id -> Scene3DEngine.removeObject(acc, id) } }
        _state.value = _state.value.copy(selectedIds = emptyList(), selectedMaterialId = null, curveTarget = null)
    }

    fun duplicateSelected() {
        val id = _state.value.primaryObjectId ?: return
        var newId: String? = null
        mutate { scene ->
            val (next, copyId) = Scene3DEngine.duplicateObject(scene, id)
            newId = copyId
            next
        }
        newId?.let { selectNew(it) }
    }

    fun renameObject(id: String, name: String) {
        mutate { Scene3DEngine.renameObject(it, id, name) }
    }

    fun setObjectVisible(id: String, visible: Boolean) {
        mutate { Scene3DEngine.setVisible(it, id, visible) }
    }

    fun setObjectLocked(id: String, locked: Boolean) {
        mutate { Scene3DEngine.setLocked(it, id, locked) }
    }

    fun moveObjectOrder(id: String, delta: Int) {
        mutate { Scene3DEngine.moveObject(it, id, delta) }
    }

    fun groupSelected() {
        val ids = Scene3DEngine.groupableIds(_state.value.scene, _state.value.selectedIds)
        if (ids.size < 2) {
            _state.value = _state.value.copy(error = "Select at least two objects to group.")
            return
        }
        var groupId: String? = null
        mutate { scene ->
            val (next, id) = Scene3DEngine.groupObjects(scene, ids, "Group ${scene.objects.count { it.type == Object3DType.GROUP } + 1}")
            groupId = id
            next
        }
        groupId?.let { selectNew(it) }
    }

    fun ungroupSelected() {
        val id = _state.value.primaryObjectId ?: return
        val obj = _state.value.scene.objects.firstOrNull { it.id == id } ?: return
        if (obj.type != Object3DType.GROUP) {
            _state.value = _state.value.copy(error = "Select a group to ungroup.")
            return
        }
        mutate { Scene3DEngine.ungroup(it, id) }
        _state.value = _state.value.copy(selectedIds = emptyList())
    }

    fun setParentForSelected(parentId: String?) {
        val id = _state.value.primaryObjectId ?: return
        mutate { Scene3DEngine.setParent(it, id, parentId) }
    }

    // ------------------------------------------------------------------ transforms & properties

    fun setTransformChannel(channel: String, value: Float) {
        val id = _state.value.primaryObjectId ?: return
        val time = _state.value.playheadMs
        mutate { Scene3DEngine.setTransformValue(it, id, channel, value, time) }
    }

    fun setUniformScale(value: Float) {
        val id = _state.value.primaryObjectId ?: return
        val time = _state.value.playheadMs
        mutate { Scene3DEngine.setScaleUniform(it, id, value, time) }
    }

    fun toggleObjectKeyframe(channel: String) {
        val id = _state.value.primaryObjectId ?: return
        val time = _state.value.playheadMs
        mutate { Scene3DEngine.toggleKeyframe(it, id, channel, time) }
        selectCurveTarget(KeyframeTarget(KeyframeTargetKind.TRANSFORM, channel, objectId = id))
    }

    fun resetTransformChannel(channel: String) {
        val id = _state.value.primaryObjectId ?: return
        mutate { Scene3DEngine.resetTransformChannel(it, id, channel) }
    }

    fun resetSelectedTransform() {
        val id = _state.value.primaryObjectId ?: return
        mutate { Scene3DEngine.resetTransform(it, id) }
    }

    fun resetTransformChannels(channels: List<String>) {
        val id = _state.value.primaryObjectId ?: return
        mutate { scene -> channels.fold(scene) { acc, channel -> Scene3DEngine.resetTransformChannel(acc, id, channel) } }
    }

    /** Viewport drag: adds a world-space translation delta to the primary selected object. */
    fun moveSelectedByWorld(dx: Float, dy: Float, dz: Float) {
        if (dx == 0f && dy == 0f && dz == 0f) return
        val id = _state.value.primaryObjectId ?: return
        val time = _state.value.playheadMs
        mutate { scene ->
            val obj = scene.objects.firstOrNull { it.id == id } ?: return@mutate scene
            if (obj.locked) return@mutate scene
            val worlds = SceneEvaluator.worldMatrices(scene, time)
            val parentWorld = obj.parentId?.let { worlds[it] } ?: Mat4.identity()
            val invParent = parentWorld.invert() ?: Mat4.identity()
            val deltaLocal = invParent.transformDirection(Vec3(dx, dy, dz))
            val t = Scene3DEngine.transformAt(obj, time)
            var next = Scene3DEngine.setTransformValue(scene, id, TransformChannels.POS_X, t.posX + deltaLocal.x, time)
            next = Scene3DEngine.setTransformValue(next, id, TransformChannels.POS_Y, t.posY + deltaLocal.y, time)
            next = Scene3DEngine.setTransformValue(next, id, TransformChannels.POS_Z, t.posZ + deltaLocal.z, time)
            next
        }
    }

    /** Viewport rotate drag: absolute Euler rotation at the current playhead (keyframes if animated). */
    fun setSelectedRotationAbsolute(rotX: Float, rotY: Float) {
        val id = _state.value.primaryObjectId ?: return
        val time = _state.value.playheadMs
        mutate { scene ->
            val obj = scene.objects.firstOrNull { it.id == id } ?: return@mutate scene
            if (obj.locked) return@mutate scene
            var next = Scene3DEngine.setTransformValue(scene, id, TransformChannels.ROT_X, rotX, time)
            next = Scene3DEngine.setTransformValue(next, id, TransformChannels.ROT_Y, rotY, time)
            next
        }
    }

    /** Viewport/UI uniform scale at the current playhead (keyframes if animated). */
    fun setSelectedUniformScale(scale: Float) {
        val id = _state.value.primaryObjectId ?: return
        val time = _state.value.playheadMs
        val clamped = scale.coerceIn(0.02f, 25f)
        mutate { scene ->
            val obj = scene.objects.firstOrNull { it.id == id } ?: return@mutate scene
            if (obj.locked) return@mutate scene
            Scene3DEngine.setScaleUniform(scene, id, clamped, time)
        }
    }

    fun updatePrimitive(transform: (Primitive3D) -> Primitive3D) {
        val id = _state.value.primaryObjectId ?: return
        mutate { scene ->
            Scene3DEngine.updateObject(scene, id) { obj ->
                val prim = obj.primitive ?: return@updateObject obj
                obj.copy(primitive = transform(prim))
            }
        }
    }

    fun updateText(transform: (Text3D) -> Text3D) {
        val id = _state.value.primaryObjectId ?: return
        mutate { scene ->
            Scene3DEngine.updateObject(scene, id) { obj ->
                val text = obj.text ?: return@updateObject obj
                obj.copy(text = transform(text))
            }
        }
    }

    fun updateLight(transform: (Light3D) -> Light3D) {
        val id = _state.value.primaryObjectId ?: return
        mutate { scene ->
            Scene3DEngine.updateObject(scene, id) { obj ->
                val light = obj.light ?: return@updateObject obj
                obj.copy(light = transform(light))
            }
        }
    }

    fun updateCamera(transform: (Camera3D) -> Camera3D) {
        val id = _state.value.primaryObjectId ?: return
        mutate { scene ->
            Scene3DEngine.updateObject(scene, id) { obj ->
                val camera = obj.camera ?: return@updateObject obj
                obj.copy(camera = transform(camera))
            }
        }
    }

    fun updateObjectMotionBlur(transform: (ir.amiraligrr.motionx.core.model.ObjectMotionBlur3D) -> ir.amiraligrr.motionx.core.model.ObjectMotionBlur3D) {
        val id = _state.value.primaryObjectId ?: return
        mutate { scene -> Scene3DEngine.updateObject(scene, id) { it.copy(motionBlur = transform(it.motionBlur)) } }
    }

    fun setActiveCamera(cameraId: String) {
        mutate { Scene3DEngine.setActiveCamera(it, cameraId) }
    }

    // ------------------------------------------------------------------ materials

    fun setMaterialValue(field: String, value: Float) {
        val materialId = _state.value.selectedMaterialId ?: return
        val time = _state.value.playheadMs
        mutate { Scene3DEngine.setMaterialValue(it, materialId, field, value, time) }
    }

    fun toggleMaterialKeyframe(field: String) {
        val materialId = _state.value.selectedMaterialId ?: return
        val time = _state.value.playheadMs
        mutate { Scene3DEngine.toggleMaterialKeyframe(it, materialId, field, time) }
        selectCurveTarget(KeyframeTarget(KeyframeTargetKind.MATERIAL, field, materialId = materialId))
    }

    fun setMaterialColor(kind: String, colorHex: String) {
        val materialId = _state.value.selectedMaterialId ?: return
        mutate { scene ->
            Scene3DEngine.updateMaterial(scene, materialId) { mat ->
                when (kind) {
                    "baseColor" -> mat.copy(baseColor = colorHex)
                    "emissionColor" -> mat.copy(emissionColor = colorHex)
                    else -> mat
                }
            }
        }
    }

    fun applyMaterialPreset(presetId: String) {
        val preset = Material3DPresets.presets.firstOrNull { it.id == presetId } ?: return
        val materialId = _state.value.selectedMaterialId ?: return
        mutate { scene ->
            Scene3DEngine.updateMaterial(scene, materialId) { mat ->
                mat.copy(
                    baseColor = preset.baseColor,
                    metallic = preset.metallic,
                    roughness = preset.roughness,
                    emission = preset.emission,
                    emissionColor = preset.emissionColor,
                    opacity = preset.opacity,
                    name = preset.name,
                )
            }
        }
    }

    fun createMaterialForSelected() {
        val id = _state.value.primaryObjectId ?: return
        val material = Scene3DFactory.defaultMaterial(Scene3DFactory.newId("mat"), "Material ${_state.value.scene.materials.size + 1}")
        mutate { scene ->
            Scene3DEngine.addMaterialAndAssign(scene, id, material)
        }
        _state.value = _state.value.copy(selectedMaterialId = material.id)
    }

    fun assignMaterialToSelected(materialId: String) {
        val id = _state.value.primaryObjectId ?: return
        mutate { scene ->
            Scene3DEngine.updateObject(scene, id) { it.copy(materialId = materialId) }
        }
        _state.value = _state.value.copy(selectedMaterialId = materialId)
    }

    fun importTexture(kind: String, uri: Uri?) {
        val materialId = _state.value.selectedMaterialId ?: return
        if (uri == null) {
            applyTexturePath(materialId, kind, null)
            return
        }
        viewModelScope.launch {
            val path = withContext(io) {
                runCatching {
                    val mime = context.contentResolver.getType(uri) ?: "image/png"
                    val ext = when {
                        mime.contains("jpeg") || mime.contains("jpg") -> "jpg"
                        mime.contains("webp") -> "webp"
                        else -> "png"
                    }
                    val target = File(texturesDir, "tex_${UUID.randomUUID().toString().take(8)}.$ext")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(target).use { output -> input.copyTo(output) }
                    } ?: error("Could not open texture")
                    target.absolutePath
                }
            }
            path.onSuccess { applyTexturePath(materialId, kind, it) }
                .onFailure { _state.value = _state.value.copy(error = "Texture import failed: ${it.message}") }
        }
    }

    private fun applyTexturePath(materialId: String, kind: String, path: String?) {
        mutate { scene ->
            Scene3DEngine.updateMaterial(scene, materialId) { mat ->
                when (kind) {
                    "baseColor" -> mat.copy(baseColorMapUri = path)
                    "normal" -> mat.copy(normalMapUri = path)
                    "roughness" -> mat.copy(roughnessMapUri = path)
                    "metallic" -> mat.copy(metallicMapUri = path)
                    "emissive" -> mat.copy(emissiveMapUri = path)
                    else -> mat
                }
            }
        }
    }

    // ------------------------------------------------------------------ effects

    fun addEffect(typeId: String) {
        val objectId = _state.value.primaryObjectId ?: return
        var effectId: String? = null
        mutate { scene ->
            val (next, id) = Scene3DEngine.addEffect(scene, objectId, typeId)
            effectId = id
            next
        }
        _state.value = _state.value.copy(selectedIds = listOf(objectId))
        if (effectId != null) {
            selectTab(ThreeTab.EFFECTS)
        }
    }

    fun applyEffectPreset(preset: Effect3DPreset) {
        val objectId = _state.value.primaryObjectId ?: return
        var effectId: String? = null
        mutate { scene ->
            val (withFx, id) = Scene3DEngine.addEffect(scene, objectId, preset.effectTypeId, preset.name)
            if (id == null) return@mutate scene
            effectId = id
            val defaults = Effect3DCatalog.defaults(preset.effectTypeId)
            Scene3DEngine.updateEffect(withFx, objectId, id) { fx ->
                fx.copy(
                    params = defaults + preset.params,
                    colors = preset.color?.let { mapOf("color" to it) } ?: fx.colors,
                    label = preset.name,
                )
            }
        }
        if (effectId != null) selectTab(ThreeTab.EFFECTS)
    }

    fun saveCustomPreset(name: String, effectId: String) {
        val objectId = _state.value.primaryObjectId ?: return
        val effect = _state.value.scene.objects.firstOrNull { it.id == objectId }?.effects?.firstOrNull { it.id == effectId } ?: return
        val cleanName = name.trim().take(48).ifBlank { "My Preset" }
        val preset = Effect3DPreset(
            id = "custom-${UUID.randomUUID().toString().take(8)}",
            name = cleanName,
            effectTypeId = effect.typeId,
            params = effect.params,
            color = effect.colors["color"],
        )
        _library.value = _library.value.copy(customPresets = _library.value.customPresets + preset, message = "Preset saved: $cleanName")
        saveLibrary()
    }

    fun deleteCustomPreset(id: String) {
        _library.value = _library.value.copy(customPresets = _library.value.customPresets.filterNot { it.id == id })
        saveLibrary()
    }

    fun removeEffect(effectId: String) {
        val objectId = _state.value.primaryObjectId ?: return
        mutate { Scene3DEngine.removeEffect(it, objectId, effectId) }
    }

    fun toggleEffectEnabled(effectId: String, enabled: Boolean) {
        val objectId = _state.value.primaryObjectId ?: return
        mutate { Scene3DEngine.setEffectEnabled(it, objectId, effectId, enabled) }
    }

    fun moveEffectOrder(effectId: String, delta: Int) {
        val objectId = _state.value.primaryObjectId ?: return
        mutate { Scene3DEngine.moveEffect(it, objectId, effectId, delta) }
    }

    fun duplicateEffect(effectId: String) {
        val objectId = _state.value.primaryObjectId ?: return
        mutate { Scene3DEngine.duplicateEffect(it, objectId, effectId) }
    }

    fun resetEffect(effectId: String) {
        val objectId = _state.value.primaryObjectId ?: return
        mutate { Scene3DEngine.resetEffect(it, objectId, effectId) }
    }

    fun copyEffect(effectId: String) {
        val objectId = _state.value.primaryObjectId ?: return
        val fx = _state.value.scene.objects.firstOrNull { it.id == objectId }?.effects?.firstOrNull { it.id == effectId } ?: return
        _state.value = _state.value.copy(copiedEffect = fx)
    }

    fun pasteEffect() {
        val objectId = _state.value.primaryObjectId ?: return
        val fx = _state.value.copiedEffect ?: return
        val copy = fx.copy(id = Scene3DFactory.newId("fx"))
        mutate { scene -> Scene3DEngine.updateObject(scene, objectId) { it.copy(effects = it.effects + copy) } }
    }

    fun setEffectParam(effectId: String, param: String, value: Float) {
        val objectId = _state.value.primaryObjectId ?: return
        val time = _state.value.playheadMs
        mutate { Scene3DEngine.setEffectParam(it, objectId, effectId, param, value, time) }
    }

    fun setEffectColor(effectId: String, colorHex: String) {
        val objectId = _state.value.primaryObjectId ?: return
        mutate { Scene3DEngine.setEffectColor(it, objectId, effectId, colorHex) }
    }

    fun toggleEffectKeyframe(effectId: String, param: String) {
        val objectId = _state.value.primaryObjectId ?: return
        val time = _state.value.playheadMs
        mutate { Scene3DEngine.toggleEffectKeyframe(it, objectId, effectId, param, time) }
        selectCurveTarget(KeyframeTarget(KeyframeTargetKind.EFFECT, param, objectId = objectId, effectId = effectId))
    }

    // ------------------------------------------------------------------ universal curve/keyframe editing

    fun keyframesFor(scene: Scene3DDocument, target: KeyframeTarget): List<Keyframe> = when (target.kind) {
        KeyframeTargetKind.TRANSFORM -> scene.objects.firstOrNull { it.id == target.objectId }?.animation?.get(target.param).orEmpty()
        KeyframeTargetKind.MATERIAL -> scene.materials.firstOrNull { it.id == target.materialId }?.tracks?.get(target.param).orEmpty()
        KeyframeTargetKind.EFFECT -> scene.objects.firstOrNull { it.id == target.objectId }
            ?.effects?.firstOrNull { it.id == target.effectId }?.keyframes?.get(target.param).orEmpty()
    }

    private fun updateTrack(
        scene: Scene3DDocument,
        target: KeyframeTarget,
        block: (List<Keyframe>) -> List<Keyframe>,
    ): Scene3DDocument {
        fun mapUpdate(map: Map<String, List<Keyframe>>): Map<String, List<Keyframe>> {
            val updated = block(map[target.param].orEmpty()).sortedBy { it.timeMs }
            return if (updated.isEmpty()) map - target.param else map + (target.param to updated)
        }
        return when (target.kind) {
            KeyframeTargetKind.TRANSFORM -> Scene3DEngine.updateObject(scene, target.objectId ?: return scene) { obj ->
                obj.copy(animation = mapUpdate(obj.animation))
            }
            KeyframeTargetKind.MATERIAL -> Scene3DEngine.updateMaterial(scene, target.materialId ?: return scene) { mat ->
                mat.copy(tracks = mapUpdate(mat.tracks))
            }
            KeyframeTargetKind.EFFECT -> Scene3DEngine.updateEffect(scene, target.objectId ?: return scene, target.effectId ?: return scene) { fx ->
                fx.copy(keyframes = mapUpdate(fx.keyframes))
            }
        }
    }

    fun toggleCurveKeyframe(target: KeyframeTarget) {
        val time = _state.value.playheadMs
        mutate { scene ->
            val existing = keyframesFor(scene, target)
            if (existing.any { it.timeMs == time }) {
                updateTrack(scene, target) { keys -> keys.filterNot { it.timeMs == time } }
            } else {
                val currentValue = when (target.kind) {
                    KeyframeTargetKind.TRANSFORM -> {
                        val obj = scene.objects.firstOrNull { it.id == target.objectId } ?: return@mutate scene
                        Scene3DEngine.channelValueAt(obj, target.param, time)
                    }
                    KeyframeTargetKind.MATERIAL -> {
                        val mat = scene.materials.firstOrNull { it.id == target.materialId } ?: return@mutate scene
                        Scene3DEngine.materialChannel(
                            mat, target.param, time,
                            when (target.param) {
                                MaterialChannels.METALLIC -> mat.metallic
                                MaterialChannels.ROUGHNESS -> mat.roughness
                                MaterialChannels.EMISSION -> mat.emission
                                MaterialChannels.OPACITY -> mat.opacity
                                else -> 0f
                            },
                        )
                    }
                    KeyframeTargetKind.EFFECT -> {
                        val fx = scene.objects.firstOrNull { it.id == target.objectId }?.effects?.firstOrNull { it.id == target.effectId } ?: return@mutate scene
                        fx.valueAt(target.param, time, Effect3DCatalog.defaults(fx.typeId)[target.param] ?: 0f)
                    }
                }
                updateTrack(scene, target) { keys ->
                    keys.filterNot { it.timeMs == time } + Keyframe(time, currentValue)
                }
            }
        }
    }

    fun updateCurveKeyframe(
        target: KeyframeTarget,
        oldTimeMs: Long,
        newTimeMs: Long,
        newValue: Float,
        interpolation: Interpolation,
        bezier: List<Float>? = null,
    ) {
        val clampedTime = newTimeMs.coerceIn(0L, _state.value.scene.durationMs.coerceAtLeast(0L))
        mutate { scene ->
            updateTrack(scene, target) { keys ->
                val moving = keys.firstOrNull { it.timeMs == oldTimeMs } ?: return@updateTrack keys
                val rest = keys.filter { it.timeMs != oldTimeMs && it.timeMs != clampedTime }
                rest + moving.copy(
                    timeMs = clampedTime,
                    value = newValue,
                    interpolation = interpolation,
                    bezier = bezier ?: if (interpolation == Interpolation.CUBIC_BEZIER) moving.bezier ?: listOf(0.42f, 0f, 0.58f, 1f) else null,
                )
            }
        }
        _state.value = _state.value.copy(selectedKeyframeMs = clampedTime)
    }

    fun removeCurveKeyframe(target: KeyframeTarget, timeMs: Long) {
        mutate { scene ->
            updateTrack(scene, target) { keys -> keys.filterNot { it.timeMs == timeMs } }
        }
        if (_state.value.selectedKeyframeMs == timeMs) {
            _state.value = _state.value.copy(selectedKeyframeMs = null)
        }
    }

    // ------------------------------------------------------------------ scene settings

    fun updateEnvironment(transform: (SceneEnvironment3D) -> SceneEnvironment3D) {
        mutate { Scene3DEngine.setEnvironment(it, transform) }
    }

    fun updateBackground(transform: (SceneBackground3D) -> SceneBackground3D) {
        mutate { Scene3DEngine.setBackground(it, transform) }
    }

    fun updateMotionBlur(transform: (MotionBlurSettings3D) -> MotionBlurSettings3D) {
        mutate { Scene3DEngine.setMotionBlur(it, transform) }
    }

    fun setShadowSoftness(value: Float) {
        mutate { it.copy(shadowSoftness = value.coerceIn(0.2f, 3f)) }
    }

    // ------------------------------------------------------------------ quality

    fun setQuality(settings: PreviewQualitySettings) {
        viewModelScope.launch { settingsRepository.setPreviewQuality(settings.sanitized()) }
    }

    // ------------------------------------------------------------------ asset library

    fun setLibraryMessage(message: String?, error: String? = null) {
        _library.value = _library.value.copy(message = message, error = error)
    }

    fun toggleCatalogFavorite(itemId: String) {
        val favorites = _library.value.favoriteCatalogIds.toMutableSet()
        if (!favorites.add(itemId)) favorites.remove(itemId)
        _library.value = _library.value.copy(favoriteCatalogIds = favorites)
        saveLibrary()
    }

    fun toggleAssetFavorite(assetId: String) {
        val assets = _library.value.assets.map { if (it.asset.id == assetId) it.copy(favorite = !it.favorite) else it }
        _library.value = _library.value.copy(assets = assets)
        saveLibrary()
    }

    fun removeSavedAsset(assetId: String) {
        downloadJobs[assetId]?.cancel()
        _library.value = _library.value.copy(
            assets = _library.value.assets.filterNot { it.asset.id == assetId },
            downloads = _library.value.downloads - assetId,
        )
        saveLibrary()
    }

    fun downloadCatalogItem(item: ThreeCatalogItem) {
        if (downloadJobs[item.id]?.isActive == true) return
        _library.value = _library.value.copy(
            downloads = _library.value.downloads + (item.id to DownloadUi(status = DownloadStatus.DOWNLOADING)),
            error = null,
        )
        downloadJobs[item.id] = viewModelScope.launch {
            val tmp = File(downloadsDir, "${item.id}.glb.part")
            val target = File(downloadsDir, "${item.id}.glb")
            try {
                val imported = withContext(io) {
                    val conn = (URL(item.downloadUrl).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 20_000
                        readTimeout = 45_000
                        instanceFollowRedirects = true
                        setRequestProperty("User-Agent", "MotionX-Android/0.2")
                    }
                    conn.connect()
                    if (conn.responseCode !in 200..299) {
                        val code = conn.responseCode
                        conn.disconnect()
                        throw ModelImportException("Download failed (HTTP $code)")
                    }
                    val total = conn.contentLengthLong.coerceAtLeast(0L)
                    var downloaded = 0L
                    conn.inputStream.use { input ->
                        FileOutputStream(tmp).use { output ->
                            val buffer = ByteArray(32 * 1024)
                            while (true) {
                                if (!isActive) throw CancellationException("Download cancelled")
                                val read = input.read(buffer)
                                if (read < 0) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                if (downloaded > 200L * 1024 * 1024) throw ModelImportException("File is larger than 200 MB")
                                _library.value = _library.value.copy(
                                    downloads = _library.value.downloads + (
                                        item.id to DownloadUi(
                                            status = DownloadStatus.DOWNLOADING,
                                            progress = if (total > 0) (downloaded.toFloat() / total).coerceIn(0f, 1f) else 0f,
                                            bytes = downloaded,
                                            totalBytes = total,
                                        )
                                        ),
                                )
                            }
                        }
                    }
                    conn.disconnect()
                    if (tmp.length() == 0L) throw ModelImportException("Downloaded file is empty")
                    if (target.exists()) target.delete()
                    if (!tmp.renameTo(target)) throw ModelImportException("Could not store downloaded model")
                    val importedFile = modelFileStore.importFromFile(
                        target, "${item.name.replace(' ', '_')}.glb", sourceId = item.id,
                    )
                    val (asset, materials) = modelFileStore.buildAssetAndMaterials(
                        importedFile, license = item.license, attribution = item.attribution, sourceUrl = item.pageUrl,
                    )
                    ModelAssetCache.put(asset.id, importedFile.parsed)
                    val previewTransform = modelFileStore.suggestedTransform(importedFile.parsed)
                    SavedAsset(
                        asset = asset,
                        materials = materials,
                        categoryId = item.category.id,
                        favorite = item.id in _library.value.favoriteCatalogIds,
                        source = "download",
                        previewTransform = previewTransform,
                        savedAtMs = System.currentTimeMillis(),
                    )
                }
                _library.value = _library.value.copy(
                    assets = _library.value.assets.filterNot { it.asset.id == imported.asset.id } + imported,
                    downloads = _library.value.downloads + (
                        item.id to DownloadUi(
                            status = DownloadStatus.DONE, progress = 1f,
                            bytes = imported.asset.byteSize, totalBytes = imported.asset.byteSize,
                        )
                        ),
                    message = "${item.name} downloaded · ${imported.asset.triangleCount} triangles · ${item.license}",
                )
                saveLibrary()
            } catch (c: CancellationException) {
                tmp.delete()
                _library.value = _library.value.copy(
                    downloads = _library.value.downloads - item.id,
                    message = "Download cancelled",
                )
            } catch (t: Throwable) {
                tmp.delete()
                _library.value = _library.value.copy(
                    downloads = _library.value.downloads + (
                        item.id to DownloadUi(status = DownloadStatus.FAILED, error = t.message ?: "Download failed")
                        ),
                    error = "Could not download ${item.name}: ${t.message ?: "unknown error"}",
                )
            }
        }
    }

    fun cancelDownload(itemId: String) {
        downloadJobs[itemId]?.cancel()
        downloadJobs.remove(itemId)
    }

    fun importLocalModel(uri: Uri) {
        if (_library.value.importing) return
        viewModelScope.launch {
            _library.value = _library.value.copy(importing = true, error = null)
            try {
                val imported = withContext(io) {
                    val displayName = queryDisplayName(uri) ?: "imported_model.glb"
                    // Validate extension early so unsupported formats give a clear message.
                    val importedFile = modelFileStore.importFromUri(uri, displayName)
                    val (asset, materials) = modelFileStore.buildAssetAndMaterials(
                        importedFile,
                        license = "User-provided file — verify you have rights to use it",
                        attribution = "Imported by user",
                    )
                    ModelAssetCache.put(asset.id, importedFile.parsed)
                    val transform = modelFileStore.suggestedTransform(importedFile.parsed)
                    SavedAsset(
                        asset = asset,
                        materials = materials,
                        categoryId = "props",
                        favorite = false,
                        source = "import",
                        previewTransform = transform,
                        savedAtMs = System.currentTimeMillis(),
                    )
                }
                _library.value = _library.value.copy(
                    assets = _library.value.assets.filterNot { it.asset.id == imported.asset.id } + imported,
                    importing = false,
                    message = "Imported ${imported.asset.name} · ${imported.asset.triangleCount} triangles",
                )
                saveLibrary()
                addSavedAssetToScene(imported.asset.id)
            } catch (t: Throwable) {
                _library.value = _library.value.copy(
                    importing = false,
                    error = t.message ?: "Model import failed",
                )
            }
        }
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()

    fun addSavedAssetToScene(assetId: String) {
        val saved = _library.value.assets.firstOrNull { it.asset.id == assetId } ?: return
        if (ModelAssetCache.get(saved.asset.id) == null) {
            viewModelScope.launch {
                withContext(io) { ModelAssetCache.load(saved.asset) }
                if (ModelAssetCache.get(saved.asset.id) == null) {
                    _library.value = _library.value.copy(error = "Model geometry is missing on disk. Delete it and import again.")
                } else {
                    insertSavedAsset(saved)
                }
            }
            return
        }
        insertSavedAsset(saved)
    }

    private fun insertSavedAsset(saved: SavedAsset) {
        var newObjectId: String? = null
        mutate { scene ->
            // Reuse existing materials/asset if this model is already part of the scene.
            val existingMaterials = scene.materials.map { it.id }.toSet()
            val existingModel = scene.models.firstOrNull { it.id == saved.asset.id }
            val materialsToAdd = saved.materials.filterNot { it.id in existingMaterials }
            val modelToUse = existingModel ?: saved.asset
            val baseScene = scene.copy(
                materials = scene.materials + materialsToAdd,
                models = if (existingModel == null) scene.models + modelToUse else scene.models,
            )
            val obj = SceneObject3D(
                id = Scene3DFactory.newId("model"),
                name = modelToUse.name,
                type = Object3DType.MODEL,
                transform = saved.previewTransform ?: Transform3D(posY = 0.6f),
                modelId = modelToUse.id,
                materialId = modelToUse.materialIds.firstOrNull(),
            )
            newObjectId = obj.id
            baseScene.copy(objects = baseScene.objects + obj)
        }
        newObjectId?.let { selectNew(it, saved.materials.firstOrNull()?.id) }
        _state.value = _state.value.copy(tab = ThreeTab.TRANSFORM, error = null)
    }

    fun openSavedAsset(assetId: String) {
        addSavedAssetToScene(assetId)
    }

    /** Builds a self-contained preview scene for a saved/imported model. */
    fun previewDocumentFor(saved: SavedAsset): Scene3DDocument {
        val model = saved.asset
        val materials = saved.materials
        val materialId = materials.firstOrNull()?.id
        val obj = SceneObject3D(
            id = "preview-${model.id}",
            name = model.name,
            type = Object3DType.MODEL,
            transform = saved.previewTransform ?: Transform3D(posY = 0.6f),
            modelId = model.id,
            materialId = materialId,
        )
        val camera = Scene3DFactory.defaultCamera("preview-camera", "Preview Camera").let {
            it.copy(transform = Transform3D(posX = 2.2f, posY = 2.0f, posZ = 4.8f, rotX = -18f, rotY = 22f), animation = emptyMap())
        }
        val key = Scene3DFactory.createLight(Light3DType.DIRECTIONAL, 1).let {
            it.copy(transform = Transform3D(posX = 3f, posY = 4f, posZ = 3f, rotX = -48f, rotY = 35f))
        }
        val fill = Scene3DFactory.createLight(Light3DType.POINT, 2).let {
            it.copy(transform = Transform3D(posX = -2.5f, posY = 2f, posZ = -2f), light = it.light?.copy(color = "#FF22D3EE", intensity = 4f))
        }
        val floorMaterial = Material3D(id = "preview-floor-mat", name = "Stage", baseColor = "#FF20263A", metallic = 0.05f, roughness = 0.8f)
        val floor = SceneObject3D(
            id = "preview-floor",
            name = "Floor",
            type = Object3DType.PRIMITIVE,
            transform = Transform3D(posY = -0.05f),
            primitive = Primitive3D(type = Primitive3DType.CUBE, width = 14f, height = 0.1f, depth = 14f),
            materialId = floorMaterial.id,
        )
        return Scene3DDocument(
            fps = 30,
            durationMs = 5000L,
            objects = listOf(obj, floor, key, fill, camera),
            materials = materials + floorMaterial,
            models = listOf(model),
            activeCameraId = camera.id,
        )
    }

    // ------------------------------------------------------------------ export

    fun exportFrame(jpeg: Boolean) {
        if (_export.value.running) return
        val s = _state.value
        if (s.scene.models.isNotEmpty() && s.scene.models.any { ModelAssetCache.get(it.id) == null }) {
            _export.value = ExportUiState(error = "Some imported models are not loaded yet. Wait for models to load or re-import them.")
            return
        }
        cancelExport = false
        _export.value = ExportUiState(running = true, kind = if (jpeg) "JPEG frame" else "PNG frame")
        exportJob = viewModelScope.launch {
            try {
                val file = exporter.exportFrame(
                    document = s.scene,
                    timeMs = s.playheadMs,
                    width = s.canvasWidth,
                    height = s.canvasHeight,
                    jpeg = jpeg,
                    onProgress = { p -> _export.value = _export.value.copy(progress = p) },
                )
                val uri = mediaStoreWriter.publishImage(file, if (jpeg) "image/jpeg" else "image/png")
                _export.value = ExportUiState(
                    running = false, progress = 1f, kind = if (jpeg) "JPEG frame" else "PNG frame",
                    message = "Rendered ${s.canvasWidth}×${s.canvasHeight} at export quality" +
                        (uri?.let { " and saved to gallery" } ?: " to ${file.absolutePath}"),
                    outputUri = uri?.toString(),
                )
            } catch (c: CancellationException) {
                _export.value = ExportUiState(message = "Frame export cancelled")
                throw c
            } catch (t: Throwable) {
                _export.value = ExportUiState(error = "Frame export failed: ${t.message ?: "unknown error"}")
            }
        }
    }

    fun exportVideo(width: Int, height: Int) {
        if (_export.value.running) return
        val s = _state.value
        if (s.scene.durationMs <= 0L) {
            _export.value = ExportUiState(error = "Scene duration must be positive before video export.")
            return
        }
        if (s.scene.models.isNotEmpty() && s.scene.models.any { ModelAssetCache.get(it.id) == null }) {
            _export.value = ExportUiState(error = "Some imported models are not loaded yet. Wait for models to load or re-import them.")
            return
        }
        cancelExport = false
        _export.value = ExportUiState(running = true, kind = "MP4 ${width}×${height}")
        exportJob = viewModelScope.launch {
            try {
                val file = exporter.exportVideo(
                    document = s.scene,
                    options = ExportOptions(
                        width = width, height = height, fps = s.scene.fps,
                        startMs = 0L, durationMs = s.scene.durationMs,
                    ),
                    onProgress = { p -> _export.value = _export.value.copy(progress = p) },
                    isCancelled = { cancelExport || !isActive },
                )
                val uri = mediaStoreWriter.publishVideo(file, "video/mp4")
                _export.value = ExportUiState(
                    running = false, progress = 1f, kind = "MP4 $width×${height}",
                    message = "Rendered ${s.scene.durationMs / 1000f}s at ${s.scene.fps} fps, export quality (independent of preview settings)" +
                        (uri?.let { " and saved to gallery" } ?: " to ${file.absolutePath}"),
                    outputUri = uri?.toString(),
                )
            } catch (c: CancellationException) {
                _export.value = ExportUiState(message = "Video export cancelled")
                throw c
            } catch (t: Throwable) {
                _export.value = ExportUiState(error = "Video export failed: ${t.message ?: "unknown error"}")
            }
        }
    }

    fun cancelExport() {
        cancelExport = true
        exportJob?.cancel()
    }

    fun dismissExportMessage() {
        if (!_export.value.running) _export.value = ExportUiState()
    }
}
