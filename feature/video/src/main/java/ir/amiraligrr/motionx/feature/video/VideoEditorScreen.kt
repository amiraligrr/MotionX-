package ir.amiraligrr.motionx.feature.video

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.amiraligrr.motionx.core.common.Format
import ir.amiraligrr.motionx.core.designsystem.components.MotionXChip
import ir.amiraligrr.motionx.core.designsystem.components.MotionXPrimaryButton
import ir.amiraligrr.motionx.core.designsystem.components.PremiumBadge
import ir.amiraligrr.motionx.core.designsystem.theme.MotionXCtaGradient
import ir.amiraligrr.motionx.core.designsystem.theme.SpaceGrotesk
import ir.amiraligrr.motionx.core.model.AspectPreset
import ir.amiraligrr.motionx.core.model.ExportResolution
import ir.amiraligrr.motionx.core.model.SupportedFrameRates
import ir.amiraligrr.motionx.core.model.MediaAsset
import ir.amiraligrr.motionx.core.model.TextAnimation
import ir.amiraligrr.motionx.core.model.TextSpec
import ir.amiraligrr.motionx.core.model.TimelineClip
import ir.amiraligrr.motionx.core.model.TimelineEngine
import ir.amiraligrr.motionx.core.model.TrackType
import ir.amiraligrr.motionx.core.model.VideoCodec
import ir.amiraligrr.motionx.core.model.VideoExportOptions
import ir.amiraligrr.motionx.engine.video.DeviceCapabilities
import kotlin.math.max

private sealed interface EditorSheet {
    data object AddContent : EditorSheet
    data object More : EditorSheet
    data object Text : EditorSheet
    data object Trim : EditorSheet
    data object Audio : EditorSheet
    data object Effects : EditorSheet
    data object Settings : EditorSheet
    data object Export : EditorSheet
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoEditorRoute(
    projectId: String,
    onBack: () -> Unit,
    onOpenPremium: () -> Unit,
    viewModel: VideoEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var sheet by remember { mutableStateOf<EditorSheet?>(null) }
    var timelineZoom by rememberSaveable { mutableFloatStateOf(1.2f) }
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(projectId) { viewModel.load(projectId) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) viewModel.saveNow()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler(enabled = sheet != null) { sheet = null }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(12),
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.addMedia(uris)
    }
    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.addAudio(uri)
    }

    val project = state.project
    val selectedClip = project?.let { p ->
        state.selectedClipId?.let { TimelineEngine.findClip(p, it)?.second }
    }
    val videoLabel = stringResource(R.string.video_track_main)
    val audioLabel = stringResource(R.string.video_track_audio)
    val textLabel = stringResource(R.string.video_track_text)
    val trackNames = mapOf(TrackType.VIDEO to videoLabel, TrackType.AUDIO to audioLabel, TrackType.TEXT to textLabel)
    val videoClips = project?.let { TimelineEngine.videoClips(it) }.orEmpty()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        if (state.loading) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.video_loading), style = MaterialTheme.typography.bodySmall)
            }
        } else if (project == null) {
            Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(state.error ?: "Project not found", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                MotionXPrimaryButton(text = stringResource(R.string.video_back), onClick = onBack)
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                EditorTopBar(
                    title = project.title,
                    meta = "${project.canvas.width} × ${project.canvas.height} · ${project.canvas.fps} FPS",
                    saving = state.saving,
                    canUndo = state.canUndo,
                    canRedo = state.canRedo,
                    onBack = {
                        viewModel.saveNow()
                        onBack()
                    },
                    onUndo = viewModel::undo,
                    onRedo = viewModel::redo,
                    onSettings = { sheet = EditorSheet.Settings },
                    onExport = { sheet = EditorSheet.Export },
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (videoClips.isEmpty()) {
                        EmptyVideoPreview(
                            onAddMedia = {
                                mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                            },
                        )
                    } else {
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.Black)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                        ) {
                            val aspect = project.canvas.width.toFloat() / project.canvas.height.toFloat()
                            val available = maxWidth.value / maxHeight.value
                            val videoModifier = if (aspect >= available) {
                                Modifier.fillMaxWidth().aspectRatio(aspect)
                            } else {
                                Modifier.fillMaxHeight().aspectRatio(aspect)
                            }
                            Box(modifier = videoModifier) {
                                VideoSurfaceView(
                                    onSurface = { surface, width, height -> viewModel.attachSurface(surface, width, height) },
                                    onSurfaceDestroyed = { viewModel.detachSurface() },
                                )
                                CanvasTextLayers(
                                    project = project,
                                    positionMs = state.positionMs,
                                    selectedClipId = state.selectedClipId,
                                    onSelectClip = viewModel::selectClip,
                                    onUpdateText = viewModel::updateText,
                                    onEditText = { clipId ->
                                        viewModel.selectClip(clipId)
                                        sheet = EditorSheet.Text
                                    },
                                    modifier = Modifier.fillMaxSize(),
                                )
                                PreviewControls(
                                    isPlaying = state.isPlaying,
                                    positionMs = state.positionMs,
                                    durationMs = max(state.durationMs, TimelineEngine.durationMs(project)),
                                    fps = project.canvas.fps,
                                    frameMs = (1000L / project.canvas.fps.coerceAtLeast(1)).coerceAtLeast(1L),
                                    onTogglePlayback = viewModel::togglePlayback,
                                    onStepBack = { viewModel.seekTo((state.positionMs - 1000L / project.canvas.fps).coerceAtLeast(0L)) },
                                    onStepForward = { viewModel.seekTo(state.positionMs + 1000L / project.canvas.fps) },
                                )
                            }
                        }
                    }
                }
                if (state.importing) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .padding(horizontal = 14.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 1.5.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.video_importing), style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (selectedClip != null) {
                    SelectedClipBar(
                        clip = selectedClip,
                        assetName = selectedClip.assetId?.let { assetId -> project.assets.firstOrNull { it.id == assetId }?.displayName }.orEmpty(),
                        onTrim = { sheet = EditorSheet.Trim },
                        onSplit = viewModel::splitAtPlayhead,
                        onEffects = { sheet = EditorSheet.Effects },
                        onEditText = if (selectedClip.text != null) ({ sheet = EditorSheet.Text }) else null,
                    )
                }
                EditorTimeline(
                    project = project,
                    selectedClipId = state.selectedClipId,
                    positionMs = state.positionMs,
                    zoom = timelineZoom,
                    trackNames = trackNames,
                    clipFrames = state.timelineFrames,
                    onZoomChange = { timelineZoom = it },
                    onSeek = viewModel::seekTo,
                    onSelectClip = viewModel::selectClip,
                    onMoveClip = viewModel::moveClip,
                    onToggleHidden = viewModel::setTrackHidden,
                    onToggleMuted = viewModel::setTrackMuted,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(186.dp)
                        .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)),
                )
                EditorDock(
                    onAdd = { sheet = EditorSheet.AddContent },
                    onText = { sheet = EditorSheet.Text },
                    onAudio = { sheet = EditorSheet.Audio },
                    onEffects = { sheet = EditorSheet.Effects },
                    onMore = { sheet = EditorSheet.More },
                )
            }
        }

        if (state.error != null) {
            val error = state.error
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(14.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                shape = MaterialTheme.shapes.medium,
            ) {
                Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = errorText(error),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    if (error == "PREMIUM_REQUIRED") {
                        TextButton(onClick = { viewModel.clearError(); onOpenPremium() }) {
                            Text(stringResource(R.string.premium_open))
                        }
                    } else {
                        TextButton(onClick = viewModel::clearError) {
                            Text(stringResource(R.string.export_close))
                        }
                    }
                }
            }
        }
    }

    if (sheet != null) {
        ModalBottomSheet(
            onDismissRequest = { sheet = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            dragHandle = { androidx.compose.material3.BottomSheetDefaults.DragHandle() },
        ) {
            when (sheet) {
                EditorSheet.AddContent -> AddContentSheet(
                    onDismiss = { sheet = null },
                    onMedia = {
                        sheet = null
                        mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                    },
                    onText = { sheet = EditorSheet.Text },
                    onAudio = { sheet = EditorSheet.Audio },
                    onEffects = { sheet = EditorSheet.Effects },
                )
                EditorSheet.More -> MoreSheet(
                    onDismiss = { sheet = null },
                    onTrim = { sheet = EditorSheet.Trim },
                    onSplit = { viewModel.splitAtPlayhead(); sheet = null },
                    onDuplicate = { viewModel.duplicateSelected(); sheet = null },
                    onDelete = { viewModel.deleteSelected(); sheet = null },
                )
                EditorSheet.Text -> TextEditorSheet(
                    existing = selectedClip?.takeIf { it.text != null },
                    onDismiss = { sheet = null },
                    onApply = { spec ->
                        val clip = selectedClip
                        if (clip != null && clip.text != null) viewModel.updateText(clip.id, spec)
                        else viewModel.addText(spec)
                        sheet = null
                    },
                )
                EditorSheet.Trim -> TrimSheet(
                    clip = selectedClip,
                    asset = selectedClip?.assetId?.let { assetId -> project?.assets?.firstOrNull { it.id == assetId } },
                    onDismiss = { sheet = null },
                    onApply = { start, end ->
                        viewModel.trimSelected(start, end)
                        sheet = null
                    },
                )
                EditorSheet.Audio -> AudioSheet(
                    clip = selectedClip,
                    project = project,
                    onDismiss = { sheet = null },
                    onImportMusic = {
                        sheet = null
                        audioPicker.launch(arrayOf("audio/*"))
                    },
                    onVolume = viewModel::setClipVolume,
                )
                EditorSheet.Effects -> project?.let { currentProject ->
                    EffectsStudioSheet(
                        selectedClip = selectedClip?.takeIf { it.text == null },
                        positionMs = state.positionMs,
                        isPremium = state.isPremium,
                        onDismiss = { sheet = null },
                        onAddEffect = viewModel::addEffect,
                        onApplyFilter = viewModel::applyFilter,
                        onUpdateEffect = viewModel::updateEffect,
                        onRemoveEffect = viewModel::removeEffect,
                        onAddKeyframe = viewModel::addKeyframe,
                        onRemoveKeyframe = viewModel::removeKeyframe,
                        onDuplicateEffect = viewModel::duplicateEffect,
                        onOpenPremium = {
                            sheet = null
                            onOpenPremium()
                        },
                    )
                }
                EditorSheet.Settings -> project?.let { currentProject ->
                    ProjectSettingsSheet(
                        project = currentProject,
                        onDismiss = { sheet = null },
                        onApply = { title, canvas ->
                            viewModel.updateProjectSettings(title, canvas)
                            sheet = null
                        },
                    )
                }
                EditorSheet.Export -> ExportSheet(
                    export = state.export,
                    isPremium = state.isPremium,
                    codecSupport = state.codecSupport,
                    project = project,
                    onDismiss = {
                        if (state.export is ExportUiState.Exporting || state.export is ExportUiState.Preparing) {
                            viewModel.cancelExport()
                        } else {
                            viewModel.dismissExport()
                            sheet = null
                        }
                    },
                    onExport = viewModel::export,
                    onCancel = viewModel::cancelExport,
                    onOpenPremium = {
                        sheet = null
                        onOpenPremium()
                    },
                )
                null -> Unit
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun EditorTopBar(
    title: String,
    meta: String,
    saving: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    onBack: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSettings: () -> Unit,
    onExport: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.video_back))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title.ifBlank { stringResource(R.string.video_editor_title) },
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    meta,
                    style = MaterialTheme.typography.labelSmall.copy(
                        textDirection = androidx.compose.ui.text.style.TextDirection.Ltr,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (saving) {
                    Spacer(Modifier.width(6.dp))
                    CircularProgressIndicator(modifier = Modifier.size(9.dp), strokeWidth = 1.2.dp)
                }
            }
        }
        IconButton(onClick = onUndo, enabled = canUndo) {
            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = stringResource(R.string.video_undo))
        }
        IconButton(onClick = onRedo, enabled = canRedo) {
            Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = stringResource(R.string.video_redo))
        }
        IconButton(onClick = onSettings) {
            Icon(Icons.Rounded.Tune, contentDescription = stringResource(R.string.video_project_settings), modifier = Modifier.size(19.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box(
            modifier = Modifier
                .padding(end = 6.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.linearGradient(MotionXCtaGradient))
                .clickable(onClick = onExport)
                .padding(horizontal = 13.dp, vertical = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color.White)
                Spacer(Modifier.width(5.dp))
                Text(stringResource(R.string.video_export), style = MaterialTheme.typography.labelMedium, color = Color.White)
            }
        }
    }
}

@Composable
private fun SelectedClipBar(
    clip: ir.amiraligrr.motionx.core.model.TimelineClip,
    assetName: String,
    onTrim: () -> Unit,
    onSplit: () -> Unit,
    onEffects: () -> Unit,
    onEditText: (() -> Unit)? = null,
) {
    val isText = clip.text != null
    val icon = when {
        isText -> Icons.Rounded.TextFields
        clip.assetId != null && assetName.isNotBlank() -> Icons.Rounded.Movie
        else -> Icons.Rounded.Movie
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 12.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            (clip.text?.text?.take(24) ?: assetName.ifBlank { stringResource(R.string.video_no_clip) }),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            Format.duration(clip.durationMs),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(4.dp))
        if (onEditText != null) {
            IconButton(onClick = onEditText, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Rounded.TextFields, contentDescription = stringResource(R.string.text_title_edit), modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
            }
        } else {
            IconButton(onClick = onTrim, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Rounded.Crop, contentDescription = stringResource(R.string.video_tool_trim), modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        IconButton(onClick = onSplit, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Rounded.ContentCut, contentDescription = stringResource(R.string.video_tool_split), modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onEffects, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = stringResource(R.string.video_tool_effects), modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun VideoSurfaceView(
    onSurface: (android.view.Surface, Int, Int) -> Unit,
    onSurfaceDestroyed: () -> Unit,
) {
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context ->
            SurfaceView(context).apply {
                holder.addCallback(object : SurfaceHolder.Callback {
                    override fun surfaceCreated(holder: SurfaceHolder) {
                        post {
                            if (width > 0 && height > 0) onSurface(holder.surface, width, height)
                        }
                    }

                    override fun surfaceChanged(holder: SurfaceHolder, format: Int, w: Int, h: Int) {
                        if (w > 0 && h > 0) onSurface(holder.surface, w, h)
                    }

                    override fun surfaceDestroyed(holder: SurfaceHolder) {
                        onSurfaceDestroyed()
                    }
                })
            }
        },
        onRelease = { onSurfaceDestroyed() },
    )
}

@Composable
private fun PreviewControls(
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    fps: Int,
    frameMs: Long,
    onTogglePlayback: () -> Unit,
    onStepBack: () -> Unit,
    onStepForward: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr
        ) {
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.62f))))
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onStepBack, modifier = Modifier.size(27.dp)) {
                Icon(
                    Icons.Rounded.SkipPrevious,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.size(17.dp),
                )
            }
            IconButton(onClick = onTogglePlayback, modifier = Modifier.size(30.dp)) {
                Icon(
                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(if (isPlaying) R.string.video_preview_pause else R.string.video_preview_play),
                    tint = Color.White,
                    modifier = Modifier.size(19.dp),
                )
            }
            IconButton(onClick = onStepForward, modifier = Modifier.size(27.dp)) {
                Icon(
                    Icons.Rounded.SkipNext,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.size(17.dp),
                )
            }
            Text(
                Format.timecode(positionMs, fps),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.9f),
                fontFamily = SpaceGrotesk,
            )
            Text(
                " / ${Format.timecode(durationMs, fps)}",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.5f),
                fontFamily = SpaceGrotesk,
            )
        }
        }
    }
}

@Composable
private fun EmptyVideoPreview(onAddMedia: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Rounded.Movie, contentDescription = null, tint = Color.White.copy(alpha = 0.2f), modifier = Modifier.size(46.dp))
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.video_empty_title), color = Color.White, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.video_empty_message),
            color = Color.White.copy(alpha = 0.55f),
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.height(14.dp))
        MotionXPrimaryButton(text = stringResource(R.string.video_add_media), onClick = onAddMedia)
    }
}

@Composable
private fun EditorDock(
    onAdd: () -> Unit,
    onText: () -> Unit,
    onAudio: () -> Unit,
    onEffects: () -> Unit,
    onMore: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            DockButton(Icons.Rounded.Add, stringResource(R.string.video_tool_add), primary = true, onClick = onAdd)
            DockButton(Icons.Rounded.TextFields, stringResource(R.string.video_tool_text), onClick = onText)
            DockButton(Icons.Rounded.Audiotrack, stringResource(R.string.video_tool_audio), onClick = onAudio)
            DockButton(Icons.Rounded.AutoAwesome, stringResource(R.string.video_tool_effects), onClick = onEffects)
            DockButton(Icons.Rounded.MoreHoriz, stringResource(R.string.video_tool_more), onClick = onMore)
        }
    }
}

@Composable
private fun DockButton(
    icon: ImageVector,
    label: String,
    primary: Boolean = false,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(62.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(if (primary) 30.dp else 26.dp)
                .clip(if (primary) CircleShape else RoundedCornerShape(7.dp))
                .background(
                    if (primary) Brush.linearGradient(MotionXCtaGradient)
                    else Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(if (primary) 19.dp else 18.dp),
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AddContentSheet(
    onDismiss: () -> Unit,
    onMedia: () -> Unit,
    onText: () -> Unit,
    onAudio: () -> Unit,
    onEffects: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 18.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(stringResource(R.string.video_add_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(R.string.video_add_subtitle),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.export_close))
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AddContentCard(Icons.Rounded.Movie, stringResource(R.string.video_tool_media), stringResource(R.string.video_add_media_desc), Modifier.weight(1f), onMedia)
            AddContentCard(Icons.Rounded.TextFields, stringResource(R.string.video_tool_text), stringResource(R.string.video_add_text_desc), Modifier.weight(1f), onText)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AddContentCard(Icons.Rounded.Audiotrack, stringResource(R.string.video_tool_audio), stringResource(R.string.video_add_audio_desc), Modifier.weight(1f), onAudio)
            AddContentCard(Icons.Rounded.AutoAwesome, stringResource(R.string.video_tool_effects), stringResource(R.string.video_add_effects_desc), Modifier.weight(1f), onEffects)
        }
    }
}

@Composable
private fun AddContentCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MoreSheet(
    onDismiss: () -> Unit,
    onTrim: () -> Unit,
    onSplit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(stringResource(R.string.video_more_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(R.string.video_more_subtitle),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.export_close))
            }
        }
        Spacer(Modifier.height(8.dp))
        MoreAction(Icons.Rounded.Crop, stringResource(R.string.video_tool_trim), onTrim)
        MoreAction(Icons.Rounded.ContentCut, stringResource(R.string.video_tool_split), onSplit)
        MoreAction(Icons.Rounded.ContentCopy, stringResource(R.string.video_tool_duplicate), onDuplicate)
        MoreAction(Icons.Rounded.DeleteOutline, stringResource(R.string.video_tool_delete), onDelete, destructive = true)
    }
}

@Composable
private fun MoreAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    destructive: Boolean = false,
) {
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(19.dp),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProjectSettingsSheet(
    project: ir.amiraligrr.motionx.core.model.MotionXProject,
    onDismiss: () -> Unit,
    onApply: (String, ir.amiraligrr.motionx.core.model.CanvasSpec) -> Unit,
) {
    var name by remember(project.id) { mutableStateOf(project.title) }
    var aspect by remember(project.id) {
        mutableStateOf(AspectPreset.entries.firstOrNull { it.width == project.canvas.width && it.height == project.canvas.height } ?: AspectPreset.LANDSCAPE_16_9)
    }
    var fps by remember(project.id) { mutableIntStateOf(project.canvas.fps) }
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 18.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(stringResource(R.string.video_project_settings), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    "${aspect.width} × ${aspect.height} · $fps FPS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.export_close))
            }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(80) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.project_name)) },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
        )
        Spacer(Modifier.height(14.dp))
        Text(stringResource(R.string.aspect_ratio), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AspectPreset.entries.forEach { preset ->
                MotionXChip(
                    text = preset.label,
                    selected = aspect == preset,
                    onClick = { aspect = preset },
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.frame_rate), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SupportedFrameRates.forEach { value ->
                MotionXChip(text = "$value", selected = fps == value, onClick = { fps = value })
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(R.string.video_canvas_warning),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(14.dp))
        MotionXPrimaryButton(
            text = stringResource(R.string.text_update),
            modifier = Modifier.fillMaxWidth(),
            onClick = { onApply(name, aspect.canvas.copy(fps = fps)) },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TextEditorSheet(
    existing: TimelineClip?,
    onDismiss: () -> Unit,
    onApply: (TextSpec) -> Unit,
) {
    val initial = existing?.text
    var text by remember { mutableStateOf(initial?.text ?: "") }
    var fontSize by remember { mutableFloatStateOf(initial?.fontSize ?: 64f) }
    var color by remember { mutableStateOf(initial?.color ?: "#FFFFFFFF") }
    var background by remember { mutableStateOf(initial?.backgroundColor ?: "#00000000") }
    var outline by remember { mutableStateOf(initial?.outlineColor ?: "#00000000") }
    var animation by remember { mutableStateOf(initial?.animation ?: TextAnimation.FADE) }
    var bold by remember { mutableStateOf(initial?.bold ?: true) }
    var shadow by remember { mutableStateOf(initial?.shadow ?: true) }
    var positionX by remember { mutableFloatStateOf(initial?.positionX ?: 0f) }
    var positionY by remember { mutableFloatStateOf(initial?.positionY ?: 0f) }
    var showEmptyError by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 680.dp)
            .padding(horizontal = 18.dp)
            .padding(bottom = 16.dp),
    ) {
        Text(
            stringResource(if (existing == null) R.string.text_title_new else R.string.text_title_edit),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(bottom = 10.dp),
        )
        OutlinedTextField(
            value = text,
            onValueChange = { text = it; showEmptyError = false },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.text_hint)) },
            minLines = 2,
            maxLines = 4,
            shape = MaterialTheme.shapes.medium,
        )
        if (showEmptyError) {
            Text(stringResource(R.string.text_empty_error), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
        }
        Spacer(Modifier.height(10.dp))
        Text(stringResource(R.string.text_size), style = MaterialTheme.typography.labelSmall)
        Slider(value = fontSize, onValueChange = { fontSize = it }, valueRange = 20f..180f)
        Text(stringResource(R.string.text_color), style = MaterialTheme.typography.labelSmall)
        ColorRow(selected = color, onSelected = { color = it })
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            ToggleLabel(stringResource(R.string.text_bold), bold) { bold = it }
            ToggleLabel(stringResource(R.string.text_shadow), shadow) { shadow = it }
        }
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.text_background), style = MaterialTheme.typography.labelSmall)
        ColorRow(
            selected = background,
            onSelected = { background = it },
            includeTransparent = true,
        )
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.text_position), style = MaterialTheme.typography.labelSmall)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("X", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(16.dp))
            Slider(value = positionX, onValueChange = { positionX = it }, valueRange = -1f..1f, modifier = Modifier.weight(1f))
            Text("Y", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(16.dp))
            Slider(value = positionY, onValueChange = { positionY = it }, valueRange = -1f..1f, modifier = Modifier.weight(1f))
        }
        Text(stringResource(R.string.text_animation), style = MaterialTheme.typography.labelSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MotionXChip(stringResource(R.string.text_animation_none), selected = animation == TextAnimation.NONE, onClick = { animation = TextAnimation.NONE })
            MotionXChip(stringResource(R.string.text_animation_fade), selected = animation == TextAnimation.FADE, onClick = { animation = TextAnimation.FADE })
            MotionXChip(stringResource(R.string.text_animation_slide), selected = animation == TextAnimation.SLIDE_UP, onClick = { animation = TextAnimation.SLIDE_UP })
            MotionXChip(stringResource(R.string.text_animation_pop), selected = animation == TextAnimation.POP, onClick = { animation = TextAnimation.POP })
        }
        Spacer(Modifier.height(14.dp))
        MotionXPrimaryButton(
            text = stringResource(if (existing == null) R.string.text_add else R.string.text_update),
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                if (text.isBlank()) {
                    showEmptyError = true
                } else {
                    onApply(
                        TextSpec(
                            text = text.trim(),
                            fontSize = fontSize,
                            color = color,
                            backgroundColor = background,
                            outlineColor = outline,
                            bold = bold,
                            shadow = shadow,
                            positionX = positionX,
                            positionY = positionY,
                            animation = animation,
                        )
                    )
                }
            },
        )
    }
}

@Composable
private fun ColorRow(
    selected: String,
    onSelected: (String) -> Unit,
    includeTransparent: Boolean = false,
) {
    val colors = remember {
        buildList {
            if (includeTransparent) add("#00000000")
            addAll(listOf("#FFFFFFFF", "#FFFFD166", "#FFFF6B6B", "#FF34D399", "#FF22D3EE", "#FF8B5CF6", "#FFFFB547", "#FF000000"))
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.padding(vertical = 4.dp)) {
        colors.forEach { hex ->
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(parseColor(hex))
                    .clickable { onSelected(hex) },
            ) {
                if (selected.equals(hex, ignoreCase = true)) {
                    Box(Modifier.fillMaxSize().padding(3.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.28f)))
                }
            }
        }
    }
}

@Composable
private fun ToggleLabel(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.width(6.dp))
        Switch(checked = checked, onCheckedChange = onChange, modifier = Modifier.height(26.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrimSheet(
    clip: TimelineClip?,
    asset: MediaAsset?,
    onDismiss: () -> Unit,
    onApply: (Long, Long) -> Unit,
) {
    val maxMs = asset?.durationMs?.takeIf { it > 0 } ?: clip?.trimEndMs ?: 1000L
    var range by remember(clip?.id) {
        mutableStateOf((clip?.trimStartMs ?: 0L).toFloat()..((clip?.trimEndMs ?: maxMs).toFloat()))
    }
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 18.dp)) {
        Text(stringResource(R.string.trim_title), style = MaterialTheme.typography.titleLarge)
        if (clip == null || clip.text != null || asset == null) {
            Text(
                stringResource(R.string.trim_text_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 18.dp),
            )
            return@Column
        }
        Text(
            stringResource(R.string.trim_range, Format.timecode(range.start.toLong(), 30), Format.timecode(range.endInclusive.toLong(), 30)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 10.dp),
        )
        RangeSlider(
            value = range,
            onValueChange = { range = it },
            valueRange = 0f..maxMs.toFloat(),
            modifier = Modifier.fillMaxWidth(),
        )
        MotionXPrimaryButton(
            text = stringResource(R.string.trim_apply),
            modifier = Modifier.fillMaxWidth(),
            onClick = { onApply(range.start.toLong(), range.endInclusive.toLong()) },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AudioSheet(
    clip: TimelineClip?,
    project: ir.amiraligrr.motionx.core.model.MotionXProject?,
    onDismiss: () -> Unit,
    onImportMusic: () -> Unit,
    onVolume: (Float) -> Unit,
) {
    var volume by remember(clip?.id) { mutableFloatStateOf(clip?.volume ?: 1f) }
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 18.dp)) {
        Text(stringResource(R.string.audio_title), style = MaterialTheme.typography.titleLarge)
        val isMedia = clip != null && clip.text == null
        if (isMedia) {
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.audio_volume), style = MaterialTheme.typography.labelSmall)
            Slider(
                value = volume,
                onValueChange = { volume = it },
                onValueChangeFinished = { onVolume(volume) },
                valueRange = 0f..2f,
            )
        }
        Spacer(Modifier.height(12.dp))
        MotionXPrimaryButton(
            text = stringResource(R.string.audio_pick),
            icon = Icons.Rounded.GraphicEq,
            modifier = Modifier.fillMaxWidth(),
            onClick = onImportMusic,
        )
        Spacer(Modifier.height(8.dp))
        if (project != null) {
            val audioClips = TimelineEngine.audioClips(project)
            if (audioClips.isNotEmpty()) {
                Text(
                    stringResource(R.string.audio_music_count, audioClips.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExportSheet(
    export: ExportUiState,
    isPremium: Boolean,
    codecSupport: DeviceCapabilities.CodecSupport?,
    project: ir.amiraligrr.motionx.core.model.MotionXProject?,
    onDismiss: () -> Unit,
    onExport: (VideoExportOptions) -> Unit,
    onCancel: () -> Unit,
    onOpenPremium: () -> Unit,
) {
    val context = LocalContext.current
    var resolution by rememberSaveable { mutableStateOf(ExportResolution.P1080) }
    var fps by rememberSaveable { mutableStateOf(if ((project?.canvas?.fps ?: 30) >= 50) 50 else 30) }
    var codec by rememberSaveable { mutableStateOf(VideoCodec.H264) }

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 18.dp)) {
        Text(stringResource(R.string.export_title), style = MaterialTheme.typography.titleLarge)
        when (export) {
            is ExportUiState.Preparing, is ExportUiState.Exporting -> {
                val progress = (export as? ExportUiState.Exporting)?.progress ?: 0f
                Spacer(Modifier.height(22.dp))
                androidx.compose.material3.LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    if (export is ExportUiState.Exporting) stringResource(R.string.export_progress, (progress * 100).toInt())
                    else stringResource(R.string.export_preparing),
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(14.dp))
                MotionXPrimaryButton(
                    text = stringResource(R.string.export_cancel),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onCancel,
                )
            }
            is ExportUiState.Success -> {
                val summary = export.summary
                val uri = export.publishedUri ?: fileUri(context, summary.file.toURI().toString())
                Spacer(Modifier.height(14.dp))
                Text(stringResource(R.string.export_done), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary)
                Text(
                    stringResource(
                        R.string.export_details,
                        Format.duration(summary.durationMs),
                        Format.fileSize(summary.sizeBytes),
                        "${summary.width}×${summary.height}",
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(R.string.export_hardware, summary.encoderName),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MotionXChip(
                        text = stringResource(R.string.export_open),
                        onClick = { openVideo(context, uri) },
                    )
                    MotionXChip(
                        text = stringResource(R.string.export_share),
                        onClick = { shareVideo(context, uri) },
                    )
                    MotionXChip(text = stringResource(R.string.export_close), onClick = onDismiss)
                }
            }
            is ExportUiState.Error -> {
                Spacer(Modifier.height(14.dp))
                Text(stringResource(R.string.export_failed), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                Text(errorText(export.message), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MotionXChip(text = stringResource(R.string.retry), onClick = { onExport(VideoExportOptions(resolution, fps, 0, codec, !isPremium)) })
                    MotionXChip(text = stringResource(R.string.export_close), onClick = onDismiss)
                }
            }
            ExportUiState.Idle -> {
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.export_resolution), style = MaterialTheme.typography.labelSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExportResolution.entries.forEach { entry ->
                        val locked = entry != ExportResolution.P1080 && !isPremium
                        MotionXChip(
                            text = if (locked) "${entry.label} 🔒" else entry.label,
                            selected = resolution == entry,
                            onClick = {
                                if (locked) onOpenPremium() else resolution = entry
                            },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.export_fps), style = MaterialTheme.typography.labelSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(24, 25, 30, 50, 60).forEach { value ->
                        MotionXChip(text = "$value", selected = fps == value, onClick = { fps = value })
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.export_codec), style = MaterialTheme.typography.labelSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MotionXChip(
                        text = "H.264",
                        selected = codec == VideoCodec.H264,
                        onClick = { codec = VideoCodec.H264 },
                    )
                    val hevcSupported = codecSupport?.hevc == true
                    MotionXChip(
                        text = if (hevcSupported) "H.265" else "H.265 (unsupported)",
                        selected = codec == VideoCodec.HEVC,
                        onClick = { if (hevcSupported) codec = VideoCodec.HEVC },
                    )
                }
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = if (isPremium) MaterialTheme.colorScheme.secondary.copy(alpha = 0.1f)
                    else MaterialTheme.colorScheme.tertiary.copy(alpha = 0.1f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        stringResource(
                            if (isPremium) R.string.export_watermark_removed
                            else R.string.export_watermark_added
                        ),
                        modifier = Modifier.padding(10.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isPremium) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary,
                    )
                }
                val durationMs = project?.let { TimelineEngine.durationMs(it) } ?: 0L
                if (durationMs > 0) {
                    val mbps = when (resolution) {
                        ExportResolution.P480 -> 2.5
                        ExportResolution.P720 -> 5.0
                        ExportResolution.P1080 -> 8.0
                        ExportResolution.P1440 -> 16.0
                        ExportResolution.P2160 -> 35.0
                    }
                    val estimated = (durationMs / 1000.0 * mbps * 1_000_000 / 8).toLong()
                    Text(
                        stringResource(R.string.export_estimated, Format.fileSize(estimated)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
                MotionXPrimaryButton(
                    text = stringResource(R.string.export_button),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        onExport(
                            VideoExportOptions(
                                resolution = resolution,
                                fps = fps,
                                bitrate = 0,
                                codec = codec,
                                includeWatermark = !isPremium,
                            )
                        )
                    },
                )
            }
        }
    }
}

private fun fileUri(context: Context, path: String): Uri {
    val file = java.io.File(java.net.URI(path))
    return FileProvider.getUriForFile(context, "${context.packageName}.files", file)
}

private fun openVideo(context: Context, uri: Uri) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "video/mp4")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        )
    }
}

private fun shareVideo(context: Context, uri: Uri) {
    runCatching {
        val intent = Intent(Intent.ACTION_SEND)
            .setType("video/mp4")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(intent, context.getString(R.string.share_video_title)))
    }
}

@Composable
private fun errorText(code: String?): String = when (code) {
    null -> ""
    "PREMIUM_REQUIRED" -> stringResource(R.string.export_premium_required)
    "STORAGE_LOW" -> stringResource(R.string.export_storage_low)
    "UNSUPPORTED_CODEC" -> stringResource(R.string.export_unsupported)
    else -> code
}

private fun parseColor(hex: String): Color = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color.White)
