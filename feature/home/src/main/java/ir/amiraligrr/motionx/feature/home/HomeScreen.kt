package ir.amiraligrr.motionx.feature.home

import android.net.Uri
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoCall
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import ir.amiraligrr.motionx.core.common.Format
import ir.amiraligrr.motionx.core.designsystem.components.GradientBadge
import ir.amiraligrr.motionx.core.designsystem.components.MotionXAttribution
import ir.amiraligrr.motionx.core.designsystem.components.MotionXBackdrop
import ir.amiraligrr.motionx.core.designsystem.components.MotionXGradientButton
import ir.amiraligrr.motionx.core.designsystem.components.MotionXLogo
import ir.amiraligrr.motionx.core.designsystem.components.NewProjectSheetContent
import ir.amiraligrr.motionx.core.designsystem.components.PremiumBadge
import ir.amiraligrr.motionx.core.designsystem.components.StudioIconButton
import ir.amiraligrr.motionx.core.designsystem.components.PreviewQualityAdvancedControls
import ir.amiraligrr.motionx.core.designsystem.components.PreviewQualityPresetSelector
import ir.amiraligrr.motionx.core.designsystem.components.PreviewQualityStatusCard
import ir.amiraligrr.motionx.core.designsystem.components.formatBytes
import ir.amiraligrr.motionx.core.designsystem.theme.MotionXHeroGradient
import ir.amiraligrr.motionx.core.designsystem.theme.SpaceGrotesk
import ir.amiraligrr.motionx.core.model.AspectPreset
import ir.amiraligrr.motionx.core.model.CanvasSpec
import ir.amiraligrr.motionx.core.model.PreviewQualityPreset
import ir.amiraligrr.motionx.core.model.PreviewQualityPresets
import ir.amiraligrr.motionx.core.model.ProjectSummary
import ir.amiraligrr.motionx.core.model.ProjectType

private data class PendingVideo(
    val title: String,
    val canvas: CanvasSpec,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeRoute(
    onOpenProject: (String, ProjectType) -> Unit,
    onOpenEditor: (String) -> Unit,
    onOpenPhotoEditor: (projectId: String, assetId: String) -> Unit,
    onOpenAi: (() -> Unit)? = null,
    onOpenDesign: ((String?) -> Unit)? = null,
    onOpenThree: (() -> Unit)? = null,
    onOpenPremium: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProjects: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showNewProject by rememberSaveable { mutableStateOf(false) }
    var pendingVideo by remember { mutableStateOf<PendingVideo?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val defaultName = remember { "MotionX " + java.text.SimpleDateFormat("MMM d", java.util.Locale.getDefault()).format(java.util.Date()) }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(12),
    ) { uris ->
        if (uris.isNotEmpty()) {
            val config = pendingVideo
            viewModel.createVideoProject(
                uris = uris,
                title = config?.title,
                canvas = config?.canvas,
            ) { projectId -> onOpenEditor(projectId) }
        }
        pendingVideo = null
    }
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.createPhotoProject(uri) { projectId, assetId -> onOpenPhotoEditor(projectId, assetId) }
        }
    }

    HomeScreen(
        state = state,
        onCreateVideo = { showNewProject = true },
        onCreatePhoto = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        onOpenProject = onOpenProject,
        onOpenAi = onOpenAi,
        onOpenThree = onOpenThree,
        onOpenPremium = onOpenPremium,
        onOpenSettings = onOpenSettings,
        onOpenProjects = onOpenProjects,
        onPreviewQualityChange = viewModel::setPreviewQuality,
        onDismissError = viewModel::clearError,
    )

    if (showNewProject) {
        ModalBottomSheet(
            onDismissRequest = { showNewProject = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            dragHandle = { androidx.compose.material3.BottomSheetDefaults.DragHandle() },
        ) {
            NewProjectSheetContent(
                title = stringResource(R.string.home_new_video_project),
                initialName = defaultName,
                onDismiss = { showNewProject = false },
                onConfirm = { name, aspect, fps ->
                    pendingVideo = PendingVideo(name, aspect.canvas.copy(fps = fps))
                    showNewProject = false
                    videoPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                    )
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    onCreateVideo: () -> Unit,
    onCreatePhoto: () -> Unit,
    onOpenProject: (String, ProjectType) -> Unit,
    onOpenAi: (() -> Unit)?,
    onOpenPremium: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProjects: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenThree: (() -> Unit)? = null,
    onPreviewQualityChange: ((ir.amiraligrr.motionx.core.model.PreviewQualitySettings) -> Unit)? = null,
) {
    val accent = MaterialTheme.colorScheme.primary
    var showQuality by rememberSaveable { mutableStateOf(false) }
    MotionXBackdrop(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp),
        ) {
            item {
                HomeHeader(
                    isPremium = state.isPremium,
                    onSearch = onOpenProjects,
                    onOpenSettings = onOpenSettings,
                    onOpenPremium = onOpenPremium,
                )
            }
            if (state.error != null) {
                item {
                    ErrorStrip(onDismiss = onDismissError)
                }
            }
            item {
                StudioHero(
                    isCreating = state.creatingProject,
                    onCreateVideo = onCreateVideo,
                    onCreatePhoto = onCreatePhoto,
                    onOpenAi = onOpenAi,
                    onOpenThree = onOpenThree,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
            item {
                Spacer(Modifier.height(14.dp))
                Surface(
                    onClick = { showQuality = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    stringResource(R.string.home_preview_quality_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    stringResource(R.string.home_preview_quality_sub),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Surface(shape = RoundedCornerShape(9.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)) {
                                Text(
                                    state.previewQuality.preset.let { preset ->
                                        when (preset) {
                                            PreviewQualityPreset.AUTO -> "Auto"
                                            PreviewQualityPreset.ULTRA_LOW -> "Ultra Low"
                                            PreviewQualityPreset.LOW -> "Low"
                                            PreviewQualityPreset.MEDIUM -> "Medium"
                                            PreviewQualityPreset.HIGH -> "High"
                                            PreviewQualityPreset.ULTRA -> "Ultra"
                                        }
                                    },
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            state.previewStats?.let { stats ->
                                String.format(
                                    java.util.Locale.US,
                                    "%.1f FPS · %d×%d · %s · heap %s",
                                    stats.fps, stats.renderWidth, stats.renderHeight,
                                    stats.status, formatBytes(stats.memoryUsedBytes),
                                )
                            } ?: "No preview measured yet — open the 3D Studio to see live FPS, resolution and heap.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }

            if (state.loadingProjects) {
                item {
                    ProjectSkeleton(modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp))
                }
            } else if (state.recentProjects.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(22.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(R.string.home_continue),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            stringResource(R.string.home_see_all),
                            modifier = Modifier.clickable(onClick = onOpenProjects),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                item {
                    ContinueCard(
                        project = state.recentProjects.first(),
                        onClick = { onOpenProject(state.recentProjects.first().id, state.recentProjects.first().type) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                    )
                }
                if (state.recentProjects.size > 1) {
                    item {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            stringResource(R.string.home_recent),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                        )
                    }
                    items(
                        count = minOf(3, state.recentProjects.size - 1),
                        key = { index -> state.recentProjects[index + 1].id },
                    ) { index ->
                        ProjectRow(
                            project = state.recentProjects[index + 1],
                            onClick = {
                                val project = state.recentProjects[index + 1]
                                onOpenProject(project.id, project.type)
                            },
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                    }
                }
            } else {
                item {
                    Spacer(Modifier.height(22.dp))
                    EmptyLibrary(onCreateVideo = onCreateVideo, modifier = Modifier.padding(horizontal = 20.dp))
                }
            }

            item {
                Spacer(Modifier.height(22.dp))
                PremiumStrip(
                    isPremium = state.isPremium,
                    onClick = onOpenPremium,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
        }
    }

    if (showQuality) {
        ModalBottomSheet(
            onDismissRequest = { showQuality = false },
            containerColor = MaterialTheme.colorScheme.surface,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
            ) {
                Text(
                    stringResource(R.string.home_preview_quality_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.home_preview_quality_sub),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                PreviewQualityPresetSelector(
                    selected = state.previewQuality.preset,
                    onSelect = { preset ->
                        onPreviewQualityChange?.invoke(PreviewQualityPresets.settingsFor(preset))
                    },
                )
                Spacer(Modifier.height(10.dp))
                PreviewQualityStatusCard(settings = state.previewQuality, stats = state.previewStats)
                Spacer(Modifier.height(14.dp))
                PreviewQualityAdvancedControls(
                    settings = state.previewQuality,
                    onChange = { onPreviewQualityChange?.invoke(it) },
                )
            }
        }
    }
}

@Composable
private fun HomeHeader(
    isPremium: Boolean,
    onSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPremium: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 10.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MotionXLogo(fontSize = 25.sp)
                if (isPremium) {
                    Spacer(Modifier.width(7.dp))
                    PremiumBadge()
                }
            }
            MotionXAttribution(fontSize = 10.sp)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StudioIconButton(
                icon = Icons.Rounded.Search,
                contentDescription = stringResource(R.string.home_see_all),
                onClick = onSearch,
            )
            StudioIconButton(
                icon = Icons.Rounded.Bolt,
                contentDescription = stringResource(R.string.home_open_premium),
                tint = MaterialTheme.colorScheme.tertiary,
                onClick = onOpenPremium,
            )
            StudioIconButton(
                icon = Icons.Rounded.Settings,
                contentDescription = stringResource(R.string.home_settings),
                onClick = onOpenSettings,
            )
        }
    }
}

@Composable
private fun CreationPanel(
    isCreating: Boolean,
    onCreateVideo: () -> Unit,
    onCreatePhoto: () -> Unit,
    onOpenAi: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.home_create_label),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                if (isCreating) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 1.5.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            stringResource(R.string.home_importing),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Text(
                        stringResource(R.string.home_create_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(11.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    onClick = onCreateVideo,
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(Icons.Rounded.VideoCall, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(7.dp))
                        Text(stringResource(R.string.home_new_video), style = MaterialTheme.typography.labelLarge)
                    }
                }
                QuickAction(
                    icon = Icons.Rounded.PhotoCamera,
                    label = stringResource(R.string.home_short_photo),
                    onClick = onCreatePhoto,
                )
                if (onOpenAi != null) {
                    QuickAction(
                        icon = Icons.Rounded.AutoAwesome,
                        label = stringResource(R.string.home_short_ai),
                        onClick = onOpenAi,
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioHero(
    isCreating: Boolean,
    onCreateVideo: () -> Unit,
    onCreatePhoto: () -> Unit,
    onOpenAi: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onOpenThree: (() -> Unit)? = null,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
        color = Color.Transparent,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(MotionXHeroGradient))
                .padding(20.dp),
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF8B5CF6).copy(alpha = 0.34f), Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.05f),
                        radius = size.width * 0.65f,
                    ),
                    radius = size.width * 0.65f,
                    center = Offset(size.width * 0.88f, size.height * 0.05f),
                )
                val path = Path().apply {
                    moveTo(size.width * 0.5f, -size.height * 0.1f)
                    cubicTo(
                        size.width * 0.72f, size.height * 0.25f,
                        size.width * 0.55f, size.height * 0.6f,
                        size.width * 1.05f, size.height * 0.82f,
                    )
                }
                drawPath(path, Color(0xFF22D3EE).copy(alpha = 0.24f), style = Stroke(width = 1.4.dp.toPx()))
                val path2 = Path().apply {
                    moveTo(size.width * 0.62f, -size.height * 0.2f)
                    cubicTo(
                        size.width * 0.9f, size.height * 0.25f,
                        size.width * 0.68f, size.height * 0.7f,
                        size.width * 1.1f, size.height * 0.95f,
                    )
                }
                drawPath(path2, Color.White.copy(alpha = 0.07f), style = Stroke(width = 1.dp.toPx()))
            }
            Text(
                text = "X",
                fontFamily = androidx.compose.ui.text.font.FontFamily.SansSerif,
                fontWeight = FontWeight.Bold,
                fontSize = 148.sp,
                color = Color.White.copy(alpha = 0.035f),
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 0.dp),
            )
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GradientBadge(text = stringResource(R.string.home_studio_label))
                    if (isCreating) {
                        CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 1.5.dp, color = Color.White)
                    } else {
                        Text(
                            "V0.2",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.44f),
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    stringResource(R.string.home_headline),
                    style = MaterialTheme.typography.displaySmall,
                    color = Color.White,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    stringResource(R.string.home_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.64f),
                    modifier = Modifier.fillMaxWidth(0.9f),
                )
                Spacer(Modifier.height(16.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    MotionXGradientButton(
                        text = stringResource(R.string.home_start),
                        icon = Icons.Rounded.Add,
                        onClick = onCreateVideo,
                    )
                    HeroAction(
                        icon = Icons.Rounded.PhotoCamera,
                        label = stringResource(R.string.home_short_photo),
                        onClick = onCreatePhoto,
                    )
                    if (onOpenThree != null) {
                        HeroAction(
                            icon = Icons.Rounded.ViewInAr,
                            label = stringResource(R.string.home_short_3d),
                            onClick = onOpenThree,
                        )
                    }
                    if (onOpenAi != null) {
                        HeroAction(
                            icon = Icons.Rounded.AutoAwesome,
                            label = stringResource(R.string.home_short_ai),
                            onClick = onOpenAi,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(13.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.10f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.height(3.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.72f),
            maxLines = 1,
        )
    }
}

@Composable
private fun QuickAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

@Composable
private fun ContinueCard(
    project: ProjectSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = projectAccent(project.type)
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 132.dp)
                .height(148.dp)
                .background(
                    Brush.linearGradient(
                        listOf(accent.copy(alpha = 0.5f), Color(0xFF0D1017)),
                    )
                ),
        ) {
            if (project.thumbnailPath != null) {
                AsyncImage(
                    model = project.thumbnailPath?.let { java.io.File(it) },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)),
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(14.dp),
            ) {
                Text(
                    project.title.ifBlank { stringResource(R.string.home_untitled) },
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    projectMeta(project),
                    style = MaterialTheme.typography.labelSmall.copy(
                        textDirection = TextDirection.Ltr,
                        fontFamily = SpaceGrotesk,
                    ),
                    color = Color.White.copy(alpha = 0.72f),
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.38f))
                    .clickable(onClick = onClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.home_continue),
                    tint = Color.White,
                    modifier = Modifier.size(26.dp),
                )
            }
            if (project.type == ProjectType.VIDEO && project.durationMs > 0) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp),
                    shape = RoundedCornerShape(5.dp),
                    color = Color.Black.copy(alpha = 0.55f),
                ) {
                    Text(
                        Format.duration(project.durationMs),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProjectRow(
    project: ProjectSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = projectAccent(project.type)
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        color = Color.Transparent,
    ) {
        Row(
            modifier = Modifier.padding(vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(94.dp)
                    .height(53.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.5f), Color(0xFF151821)))),
                contentAlignment = Alignment.Center,
            ) {
                if (project.thumbnailPath != null) {
                    AsyncImage(
                        model = project.thumbnailPath?.let { java.io.File(it) },
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = iconFor(project.type),
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    project.title.ifBlank { stringResource(R.string.home_untitled) },
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    projectMeta(project),
                    style = MaterialTheme.typography.labelSmall.copy(
                        textDirection = TextDirection.Ltr,
                        fontFamily = SpaceGrotesk,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Text(
                    DateUtils.getRelativeTimeSpanString(project.updatedAt).toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                    maxLines = 1,
                )
            }
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun ProjectSkeleton(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.22f,
        targetValue = 0.44f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "skeletonAlpha",
    )
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha), RoundedCornerShape(6.dp)),
        )
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha), RoundedCornerShape(16.dp)),
        )
        Spacer(Modifier.height(14.dp))
        repeat(2) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(width = 94.dp, height = 53.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha), RoundedCornerShape(9.dp)),
                )
                Spacer(Modifier.width(11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Box(Modifier.fillMaxWidth(0.7f).height(13.dp).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha), RoundedCornerShape(4.dp)))
                    Spacer(Modifier.height(7.dp))
                    Box(Modifier.fillMaxWidth(0.45f).height(10.dp).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha), RoundedCornerShape(3.dp)))
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun EmptyLibrary(onCreateVideo: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Movie, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.home_no_projects_title), style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(3.dp))
            Text(
                stringResource(R.string.home_no_projects_message),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth(0.9f),
            )
            Spacer(Modifier.height(12.dp))
            Surface(
                onClick = onCreateVideo,
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(stringResource(R.string.home_new_video), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun PremiumStrip(isPremium: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.07f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.24f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.home_premium_title),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    stringResource(if (isPremium) R.string.home_premium_active else R.string.home_premium_message),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
            Icon(
                Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun ErrorStrip(onDismiss: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
        shape = MaterialTheme.shapes.small,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.home_import_failed),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Text(
                stringResource(R.string.home_dismiss),
                modifier = Modifier.clickable(onClick = onDismiss),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}

@Composable
private fun projectAccent(type: ProjectType): Color = when (type) {
    ProjectType.VIDEO -> MaterialTheme.colorScheme.primary
    ProjectType.PHOTO -> MaterialTheme.colorScheme.secondary
    ProjectType.DESIGN -> MaterialTheme.colorScheme.tertiary
    ProjectType.THREE_D -> Color(0xFF22D3EE)
}

private fun iconFor(type: ProjectType) = when (type) {
    ProjectType.VIDEO -> Icons.Rounded.Movie
    ProjectType.PHOTO -> Icons.Rounded.PhotoCamera
    ProjectType.DESIGN -> Icons.Rounded.FolderOpen
    ProjectType.THREE_D -> Icons.Rounded.ViewInAr
}

@Composable
private fun projectMeta(project: ProjectSummary): String {
    return if (project.type == ProjectType.PHOTO) {
        "${project.canvasWidth}×${project.canvasHeight}"
    } else {
        "${project.canvasWidth}×${project.canvasHeight} · ${project.fps} FPS · ${Format.duration(project.durationMs)}"
    }
}
