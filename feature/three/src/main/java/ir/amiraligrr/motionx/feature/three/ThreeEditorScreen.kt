package ir.amiraligrr.motionx.feature.three

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.amiraligrr.motionx.core.designsystem.components.PreviewQualityAdvancedControls
import ir.amiraligrr.motionx.core.designsystem.components.PreviewQualityPresetSelector
import ir.amiraligrr.motionx.core.designsystem.components.PreviewQualityStatusCard
import ir.amiraligrr.motionx.core.designsystem.components.label
import ir.amiraligrr.motionx.core.model.Light3DType
import ir.amiraligrr.motionx.core.model.PreviewRuntime
import ir.amiraligrr.motionx.core.model.Primitive3DType
import ir.amiraligrr.motionx.engine.three.math.OrbitCamera
import ir.amiraligrr.motionx.engine.three.math.Vec3
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ThreeEditorRoute(
    projectId: String,
    onBack: () -> Unit,
    onOpenPremium: (() -> Unit)? = null,
    viewModel: ThreeEditorViewModel = hiltViewModel(),
) {
    // The 3D studio is an English-language technical workspace; keep its layout LTR.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        ThreeEditorRouteInner(projectId, onBack, onOpenPremium, viewModel)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThreeEditorRouteInner(
    projectId: String,
    onBack: () -> Unit,
    onOpenPremium: (() -> Unit)?,
    viewModel: ThreeEditorViewModel,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val quality by viewModel.quality.collectAsStateWithLifecycle()
    val export by viewModel.export.collectAsStateWithLifecycle()
    val library by viewModel.library.collectAsStateWithLifecycle()
    val runtimeStats by PreviewRuntime.stats.collectAsStateWithLifecycle()

    var orbit by remember { mutableStateOf(OrbitCamera()) }
    var useSceneCamera by remember { mutableStateOf(false) }
    var tool by remember { mutableStateOf(ViewportTool.ORBIT) }
    var showOutline by remember { mutableStateOf(true) }
    var showGuides by remember { mutableStateOf(false) }
    var axisLocal by remember { mutableStateOf(false) }
    var snapEnabled by remember { mutableStateOf(false) }
    var snapSize by remember { mutableStateOf(0.25f) }
    var showAddObjectSheet by remember { mutableStateOf(false) }
    var showLibrarySheet by remember { mutableStateOf(false) }
    var showQualitySheet by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var showViewMenu by remember { mutableStateOf(false) }
    var showSnapMenu by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { viewModel.flushSave() }
    }

    if (state.loading) {
        Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                Spacer(Modifier.height(10.dp))
                Text("Opening 3D studio…", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        return
    }

    val activeCameraAvailable = state.scene.objects.any { it.type == ir.amiraligrr.motionx.core.model.Object3DType.CAMERA }
    val scene = state.scene

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                state.title.ifBlank { "3D Project" },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                            Text(
                                buildString {
                                    append("3D Studio · ${scene.objects.size} objects")
                                    if (state.savedAtMs > 0) {
                                        append(" · saved ")
                                        append(SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(state.savedAtMs)))
                                    }
                                    if (state.modelLoading) append(" · loading models…")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        MiniActionButton("↶", onClick = viewModel::undo, enabled = state.undoCount > 0)
                        Spacer(Modifier.width(3.dp))
                        MiniActionButton("↷", onClick = viewModel::redo, enabled = state.redoCount > 0)
                        Spacer(Modifier.width(5.dp))
                        MiniActionButton("Export", onClick = { showExportSheet = true }, active = true)
                        Spacer(Modifier.width(2.dp))
                    }
                }
                if (export.running) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LinearProgressIndicator(progress = { export.progress.coerceIn(0f, 1f) }, modifier = Modifier.width(80.dp).height(4.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Rendering ${export.kind} · ${(export.progress * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.weight(1f),
                        )
                        MiniActionButton("Cancel", onClick = viewModel::cancelExport)
                    }
                }
                state.error?.let { error ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.error.copy(alpha = 0.16f))
                            .clickable { viewModel.setError(null) }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                        Text("Dismiss ✕", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            // ---------------------------------------------------------------- Viewport
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.42f)
                    .background(Color(0xFF06070D)),
            ) {
                ThreeViewport(
                    state = state,
                    quality = quality,
                    orbit = orbit,
                    onOrbitChange = { orbit = it },
                    useSceneCamera = useSceneCamera,
                    tool = tool,
                    showOutline = showOutline,
                    showGuides = showGuides,
                    axisLocal = axisLocal,
                    snapEnabled = snapEnabled,
                    snapSize = snapSize,
                    onSelectObject = { id -> viewModel.selectObject(id) },
                    onMoveBy = { delta -> viewModel.moveSelectedByWorld(delta.x, delta.y, delta.z) },
                    onSetRotation = { rx, ry -> viewModel.setSelectedRotationAbsolute(rx, ry) },
                    onSetUniformScale = { scale -> viewModel.setSelectedUniformScale(scale) },
                    modifier = Modifier.fillMaxSize(),
                )

                // Top overlay: camera/view/grid controls.
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 7.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ViewportChip(
                        label = if (useSceneCamera) "Camera View" else "Free View",
                        active = useSceneCamera,
                        onClick = {
                            if (!useSceneCamera && !activeCameraAvailable) {
                                viewModel.setError("Add a camera in the scene to use Camera View.")
                            } else {
                                useSceneCamera = !useSceneCamera
                            }
                        },
                    )
                    Box {
                        ViewportChip(
                            label = "View ▾",
                            active = false,
                            onClick = { showViewMenu = true },
                        )
                        DropdownMenu(expanded = showViewMenu, onDismissRequest = { showViewMenu = false }) {
                            fun setPreset(yaw: Float, pitch: Float, distance: Float) {
                                orbit = orbit.copy(yawDeg = yaw, pitchDeg = pitch, distance = distance)
                                showViewMenu = false
                            }
                            DropdownMenuItem(text = { Text("Perspective (3/4)") }, onClick = { orbit = OrbitCamera(); showViewMenu = false })
                            DropdownMenuItem(text = { Text("Front") }, onClick = { setPreset(0f, 0f, 8.5f) })
                            DropdownMenuItem(text = { Text("Back") }, onClick = { setPreset(180f, 0f, 8.5f) })
                            DropdownMenuItem(text = { Text("Left") }, onClick = { setPreset(-90f, 0f, 8.5f) })
                            DropdownMenuItem(text = { Text("Right") }, onClick = { setPreset(90f, 0f, 8.5f) })
                            DropdownMenuItem(text = { Text("Top") }, onClick = { setPreset(0f, 89f, 9.5f) })
                            DropdownMenuItem(text = { Text("Bottom") }, onClick = { setPreset(0f, -89f, 9.5f) })
                        }
                    }
                    ViewportChip(
                        label = if (orbit.orthographic) "Ortho" else "Perspective",
                        active = orbit.orthographic,
                        onClick = { orbit = orbit.copy(orthographic = !orbit.orthographic) },
                    )
                    ViewportChip(label = "Reset Cam", active = false, onClick = { orbit = OrbitCamera() })
                    ViewportChip(
                        label = "Grid",
                        active = scene.background.showGrid,
                        onClick = { viewModel.updateBackground { it.copy(showGrid = !it.showGrid) } },
                    )
                    ViewportChip(
                        label = "Axes",
                        active = scene.background.showAxes,
                        onClick = { viewModel.updateBackground { it.copy(showAxes = !it.showAxes) } },
                    )
                    ViewportChip(
                        label = "Guides",
                        active = showGuides,
                        onClick = { showGuides = !showGuides },
                    )
                    ViewportChip(
                        label = "Outline",
                        active = showOutline,
                        onClick = { showOutline = !showOutline },
                    )
                    ViewportChip(
                        label = "Snap",
                        active = snapEnabled,
                        onClick = { snapEnabled = !snapEnabled },
                    )
                    if (snapEnabled) {
                        Box {
                            ViewportChip(label = "%.2f".format(snapSize), active = true, onClick = { showSnapMenu = true })
                            DropdownMenu(expanded = showSnapMenu, onDismissRequest = { showSnapMenu = false }) {
                                listOf(0.1f, 0.25f, 0.5f, 1f).forEach { size ->
                                    DropdownMenuItem(text = { Text("Snap $size units") }, onClick = { snapSize = size; showSnapMenu = false })
                                }
                            }
                        }
                    }
                }

                // Bottom overlay: manipulation tools + local/global.
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 7.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ViewportTool.entries.forEach { t ->
                        ViewportChip(label = t.label, active = tool == t, onClick = { tool = t })
                    }
                    if (tool == ViewportTool.MOVE) {
                        ViewportChip(
                            label = if (axisLocal) "Gizmo: Local" else "Gizmo: Global",
                            active = axisLocal,
                            onClick = { axisLocal = !axisLocal },
                        )
                    }
                    Spacer(Modifier.width(2.dp))
                    ViewportChip(label = "Quality: ${quality.preset.label}", active = false, onClick = { showQualitySheet = true })
                    ViewportChip(label = "3D Assets", active = false, onClick = { showLibrarySheet = true })
                }
            }

            // ---------------------------------------------------------------- Transport bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                MiniActionButton("⏮", onClick = { viewModel.stepFrame(-1) })
                MiniActionButton(
                    text = if (state.playing) "⏸" else "▶",
                    active = state.playing,
                    onClick = viewModel::togglePlay,
                )
                MiniActionButton("⏭", onClick = { viewModel.stepFrame(1) })
                Text(
                    "${formatTimecode(state.playheadMs)} / ${formatTimecode(scene.durationMs)}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "${scene.fps} fps",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                MiniActionButton(
                    text = if (scene.motionBlur.enabled) "MB On" else "MB Off",
                    active = scene.motionBlur.enabled,
                    onClick = { viewModel.updateMotionBlur { it.copy(enabled = !it.enabled) } },
                )
            }

            // ---------------------------------------------------------------- Tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                ThreeTab.entries.forEach { tab ->
                    MiniActionButton(
                        text = tab.label,
                        active = state.tab == tab,
                        onClick = { viewModel.selectTab(tab) },
                    )
                }
            }

            // ---------------------------------------------------------------- Panel host
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.58f)
                    .background(MaterialTheme.colorScheme.background),
            ) {
                when (state.tab) {
                    ThreeTab.LAYERS -> LayersPanel(
                        state = state,
                        vm = viewModel,
                        onAddObject = { showAddObjectSheet = true },
                        onOpenLibrary = { showLibrarySheet = true },
                        modifier = Modifier.fillMaxSize(),
                    )
                    ThreeTab.TRANSFORM -> TransformPanel(state, viewModel, Modifier.fillMaxSize())
                    ThreeTab.MATERIAL -> MaterialPanel(state, viewModel, Modifier.fillMaxSize())
                    ThreeTab.EFFECTS -> EffectsPanel(state, library, viewModel, Modifier.fillMaxSize())
                    ThreeTab.TIMELINE -> TimelinePanel(state, viewModel, Modifier.fillMaxSize())
                    ThreeTab.SCENE -> ScenePanel(state, viewModel, Modifier.fillMaxSize())
                }
            }
        }
    }

    if (showAddObjectSheet) {
        AddObjectSheet(
            onDismiss = { showAddObjectSheet = false },
            vm = viewModel,
            onOpenLibrary = {
                showAddObjectSheet = false
                showLibrarySheet = true
            },
        )
    }
    if (showLibrarySheet) {
        AssetLibrarySheet(vm = viewModel, library = library, onDismiss = { showLibrarySheet = false })
    }
    if (showQualitySheet) {
        ModalBottomSheet(
            onDismissRequest = { showQualitySheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 28.dp),
            ) {
                Text("Preview Quality", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Preview-only rendering preferences. Final export always uses the fixed high-quality export budget.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                PreviewQualityPresetSelector(
                    selected = quality.preset,
                    onSelect = { preset ->
                        viewModel.setQuality(ir.amiraligrr.motionx.core.model.PreviewQualityPresets.settingsFor(preset))
                    },
                )
                Spacer(Modifier.height(10.dp))
                PreviewQualityStatusCard(settings = quality, stats = runtimeStats)
                Spacer(Modifier.height(12.dp))
                PreviewQualityAdvancedControls(settings = quality, onChange = viewModel::setQuality)
            }
        }
    }
    if (showExportSheet) {
        ExportSheet(state = state, export = export, vm = viewModel, onDismiss = { showExportSheet = false })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddObjectSheet(
    onDismiss: () -> Unit,
    vm: ThreeEditorViewModel,
    onOpenLibrary: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Add to Scene", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("Primitives", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Primitive3DType.entries.forEach { kind ->
                    MiniActionButton(kind.label(), onClick = {
                        vm.addPrimitive(kind)
                        onDismiss()
                    })
                }
            }
            Text("3D Text & Models", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MiniActionButton("3D Text", onClick = {
                    vm.addText()
                    onDismiss()
                })
                MiniActionButton("Import / Download Model", onClick = onOpenLibrary)
            }
            Text("Lights", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    Light3DType.DIRECTIONAL to "Directional",
                    Light3DType.POINT to "Point",
                    Light3DType.SPOT to "Spot",
                    Light3DType.AREA to "Area",
                ).forEach { (type, label) ->
                    MiniActionButton(label, onClick = {
                        vm.addLight(type)
                        onDismiss()
                    })
                }
            }
            Text("Cameras & Groups", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MiniActionButton("Camera", onClick = {
                    vm.addCamera()
                    onDismiss()
                })
                MiniActionButton("Group Selected (${vm.state.value.selectedIds.size})", onClick = {
                    vm.groupSelected()
                    onDismiss()
                })
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

private fun Primitive3DType.label(): String = when (this) {
    Primitive3DType.CUBE -> "Cube"
    Primitive3DType.SPHERE -> "Sphere"
    Primitive3DType.CYLINDER -> "Cylinder"
    Primitive3DType.CONE -> "Cone"
    Primitive3DType.TORUS -> "Torus"
    Primitive3DType.PLANE -> "Plane"
    Primitive3DType.CUSTOM -> "Custom Shape"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExportSheet(
    state: ThreeEditorUiState,
    export: ExportUiState,
    vm: ThreeEditorViewModel,
    onDismiss: () -> Unit,
) {
    var videoResIndex by remember { mutableStateOf(0) }
    val canvasAspect = state.canvasWidth.toFloat() / state.canvasHeight.coerceAtLeast(1).toFloat()
    fun fitMedia(shortSide: Int): Pair<Int, Int> {
        val landscape = state.canvasWidth >= state.canvasHeight
        val w: Int
        val h: Int
        if (landscape) {
            w = if (shortSide >= 1080) 1920 else 1280
            h = if (shortSide >= 1080) 1080 else 720
        } else {
            h = if (shortSide >= 1080) 1920 else 1280
            w = if (shortSide >= 1080) 1080 else 720
        }
        // Fit to canvas aspect (width = height * aspect for landscape, etc.)
        return if (landscape) {
            val outH = (w / canvasAspect).roundToInt().let { it - (it % 2) }.coerceAtLeast(64)
            w - (w % 2) to outH
        } else {
            val outW = (h * canvasAspect).roundToInt().let { it - (it % 2) }.coerceAtLeast(64)
            outW to h - (h % 2)
        }
    }
    val resolutions = listOf(fitMedia(720), fitMedia(1080))
    val (vw, vh) = resolutions[videoResIndex]
    val totalFrames = (state.scene.durationMs / 1000f * state.scene.fps).roundToInt().coerceAtLeast(1)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Final Render & Export", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "Final rendering always uses the fixed high-quality export budget: full resolution, 4096 px textures, maximum shadow map, SSAO, high-quality lighting/reflections, effect quality 4 and real multi-sample motion blur. Preview Quality never affects export results.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (export.running) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                        .padding(12.dp),
                ) {
                    Text("Rendering ${export.kind}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(progress = { export.progress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${(export.progress * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                        MiniActionButton("Cancel Render", onClick = vm::cancelExport)
                    }
                }
            }
            export.error?.let {
                BannerText(text = it, error = true) { vm.dismissExportMessage() }
            }
            export.message?.let {
                BannerText(text = it, error = false) { vm.dismissExportMessage() }
            }

            SectionCard(title = "Still Frame (${state.canvasWidth}×${state.canvasHeight})") {
                Text(
                    "Renders the current playhead frame at ${formatTimecode(state.playheadMs)}.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MiniActionButton("Export PNG", onClick = { vm.exportFrame(false) }, enabled = !export.running, active = true)
                    MiniActionButton("Export JPEG", onClick = { vm.exportFrame(true) }, enabled = !export.running)
                }
            }
            SectionCard(title = "MP4 Video (H.264, silent)") {
                Text("Resolution", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(4.dp))
                ChipRow(
                    options = resolutions.map { "${it.first}×${it.second}" },
                    selectedIndex = videoResIndex,
                    onSelect = { videoResIndex = it },
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "${state.scene.durationMs / 1000f}s · ${state.scene.fps} fps · $totalFrames frames · ~${(0.14f * vw * vh * state.scene.fps / 1_000_000f).roundToInt().coerceAtLeast(2)} Mbps auto bitrate",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                MiniActionButton(
                    text = if (export.running) "Rendering…" else "Render MP4 Video",
                    active = !export.running,
                    enabled = !export.running,
                    onClick = { vm.exportVideo(vw, vh) },
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Video renders every frame through the full export pipeline on the GPU with real motion blur samples, then encodes with MediaCodec and publishes to the gallery. You can keep the sheet closed; progress stays visible at the top. Cancelling stops encoding and removes the partial file.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun BannerText(text: String, error: Boolean, onDismiss: () -> Unit) {
    val color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = 0.13f))
            .clickable(onClick = onDismiss)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, color = color, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
        Text("✕", color = color, style = MaterialTheme.typography.labelSmall)
    }
}
