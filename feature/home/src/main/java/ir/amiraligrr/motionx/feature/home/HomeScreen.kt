package ir.amiraligrr.motionx.feature.home

import android.net.Uri
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoCall
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.clickable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import ir.amiraligrr.motionx.core.common.Format
import ir.amiraligrr.motionx.core.designsystem.components.ActionTile
import ir.amiraligrr.motionx.core.designsystem.components.EmptyState
import ir.amiraligrr.motionx.core.designsystem.components.MotionXAttribution
import ir.amiraligrr.motionx.core.designsystem.components.MotionXChip
import ir.amiraligrr.motionx.core.designsystem.components.MotionXLogo
import ir.amiraligrr.motionx.core.designsystem.components.PremiumBadge
import ir.amiraligrr.motionx.core.designsystem.components.SectionHeader
import ir.amiraligrr.motionx.core.designsystem.theme.MotionXAccentGradient
import ir.amiraligrr.motionx.core.model.ProjectSummary
import ir.amiraligrr.motionx.core.model.ProjectType
import ir.amiraligrr.motionx.core.designsystem.R as DsR

data class HomeTemplate(
    val id: String,
    val nameRes: Int,
    val ratio: Float,
    val colors: List<Color>,
)

private val builtInTemplates = listOf(
    HomeTemplate("ig_post", R.string.home_template_post, 1f, listOf(Color(0xFF8B5CF6), Color(0xFF22D3EE))),
    HomeTemplate("story", R.string.home_template_story, 9f / 16f, listOf(Color(0xFFFFB547), Color(0xFFFF6B6B))),
    HomeTemplate("yt_thumb", R.string.home_template_thumb, 16f / 9f, listOf(Color(0xFF22D3EE), Color(0xFF34D399))),
    HomeTemplate("poster", R.string.home_template_poster, 4f / 5f, listOf(Color(0xFFF472B6), Color(0xFF8B5CF6))),
)

@Composable
fun HomeRoute(
    onOpenProject: (String, ProjectType) -> Unit,
    onOpenEditor: (String) -> Unit,
    onOpenPhotoEditor: (projectId: String, assetId: String) -> Unit,
    onOpenAi: (() -> Unit)? = null,
    onOpenDesign: ((String?) -> Unit)? = null,
    onOpenPremium: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProjects: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(10),
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.createVideoProject(uris) { projectId -> onOpenEditor(projectId) }
        }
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
        onCreateVideo = {
            videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
        },
        onCreatePhoto = {
            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        onOpenProject = onOpenProject,
        onOpenAi = onOpenAi,
        onOpenDesign = onOpenDesign?.let { callback -> { callback(null) } },
        onOpenTemplate = onOpenDesign,
        onOpenPremium = onOpenPremium,
        onOpenSettings = onOpenSettings,
        onOpenProjects = onOpenProjects,
        onDismissError = viewModel::clearError,
    )
}

@Composable
fun HomeScreen(
    state: HomeUiState,
    onCreateVideo: () -> Unit,
    onCreatePhoto: () -> Unit,
    onOpenProject: (String, ProjectType) -> Unit,
    onOpenAi: (() -> Unit)?,
    onOpenDesign: (() -> Unit)?,
    onOpenTemplate: ((String) -> Unit)?,
    onOpenPremium: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProjects: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.primary
    val cyan = MaterialTheme.colorScheme.secondary
    val amber = MaterialTheme.colorScheme.tertiary

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.10f), Color.Transparent),
                    radius = 1200f,
                )
            ),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp),
        ) {
            item {
                HomeTopBar(
                    isPremium = state.isPremium,
                    onOpenSettings = onOpenSettings,
                    onOpenPremium = onOpenPremium,
                )
            }
            if (state.error != null) {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 10.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                stringResource(R.string.home_import_failed),
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                            Text(
                                stringResource(DsR.string.close),
                                modifier = Modifier.clickable { onDismissError() }.padding(start = 10.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            item {
                HeroPanel(
                    isCreating = state.creatingProject,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ActionTile(
                        title = stringResource(R.string.home_new_video),
                        subtitle = stringResource(R.string.home_new_video_sub),
                        icon = Icons.Rounded.VideoCall,
                        accent = accent,
                        modifier = Modifier.weight(1f),
                        onClick = onCreateVideo,
                    )
                    ActionTile(
                        title = stringResource(R.string.home_new_photo),
                        subtitle = stringResource(R.string.home_new_photo_sub),
                        icon = Icons.Rounded.PhotoCamera,
                        accent = cyan,
                        modifier = Modifier.weight(1f),
                        onClick = onCreatePhoto,
                    )
                }
            }
            if (onOpenAi != null || onOpenDesign != null) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 22.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (onOpenAi != null) {
                            ActionTile(
                                title = stringResource(R.string.home_ai),
                                subtitle = stringResource(R.string.home_ai_sub),
                                icon = Icons.Rounded.AutoAwesome,
                                accent = amber,
                                modifier = Modifier.weight(1f),
                                onClick = onOpenAi,
                            )
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                        if (onOpenDesign != null) {
                            ActionTile(
                                title = stringResource(R.string.home_design),
                                subtitle = stringResource(R.string.home_design_sub),
                                icon = Icons.Rounded.DashboardCustomize,
                                accent = Color(0xFF34D399),
                                modifier = Modifier.weight(1f),
                                onClick = onOpenDesign,
                            )
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            item {
                SectionHeader(
                    title = stringResource(R.string.home_recent),
                    actionLabel = stringResource(R.string.home_see_all),
                    onAction = onOpenProjects,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
            if (state.recentProjects.isEmpty()) {
                item {
                    EmptyState(
                        title = stringResource(R.string.home_no_projects_title),
                        message = stringResource(R.string.home_no_projects_message),
                        icon = Icons.Rounded.FolderOpen,
                        modifier = Modifier.padding(horizontal = 12.dp),
                        action = {
                            MotionXChip(
                                text = stringResource(R.string.home_new_video),
                                leadingIcon = Icons.Rounded.Add,
                                onClick = onCreateVideo,
                            )
                        },
                    )
                }
            } else {
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(state.recentProjects, key = { it.id }) { project ->
                            ProjectCard(project = project, onClick = { onOpenProject(project.id, project.type) })
                        }
                    }
                }
            }

            if (onOpenTemplate != null) {
                item {
                    SectionHeader(
                        title = stringResource(R.string.home_templates),
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .padding(top = 18.dp, bottom = 10.dp),
                    )
                }
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(builtInTemplates, key = { it.id }) { template ->
                            TemplateCard(template = template, onClick = { onOpenTemplate(template.id) })
                        }
                    }
                }
            }

            item {
                PremiumPanel(
                    isPremium = state.isPremium,
                    onOpenPremium = onOpenPremium,
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .padding(top = 22.dp),
                )
            }
            item {
                Spacer(Modifier.height(22.dp))
                MotionXAttribution(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                )
            }
        }
    }
}

@Composable
private fun HomeTopBar(
    isPremium: Boolean,
    onOpenSettings: () -> Unit,
    onOpenPremium: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 14.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MotionXLogo(fontSize = 26.dp.value.sp)
            Spacer(Modifier.width(8.dp))
            if (isPremium) PremiumBadge()
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onOpenPremium) {
                Icon(
                    Icons.Rounded.Bolt,
                    contentDescription = stringResource(R.string.home_open_premium),
                    tint = MaterialTheme.colorScheme.tertiary,
                )
            }
            IconButton(onClick = onOpenSettings) {
                Icon(
                    Icons.Rounded.Settings,
                    contentDescription = stringResource(R.string.home_settings),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun HeroPanel(
    isCreating: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.20f),
                            Color.Transparent,
                        ),
                        radius = 700f,
                    )
                )
                .padding(22.dp),
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.home_studio_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = androidx.compose.ui.unit.TextUnit.Unspecified,
                    )
                    if (isCreating) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 1.6.dp)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                stringResource(R.string.home_importing),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        MotionXChip(text = "V0.1", onClick = null)
                    }
                }
                Spacer(Modifier.height(22.dp))
                MotionXLogo(fontSize = 46.dp.value.sp)
                Spacer(Modifier.height(2.dp))
                MotionXAttribution()
                Spacer(Modifier.height(18.dp))
                Text(
                    stringResource(R.string.home_headline),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.home_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(0.9f),
                )
            }
        }
    }
}

@Composable
private fun ProjectCard(project: ProjectSummary, onClick: () -> Unit) {
    val accent = when (project.type) {
        ProjectType.VIDEO -> MaterialTheme.colorScheme.primary
        ProjectType.PHOTO -> MaterialTheme.colorScheme.secondary
        ProjectType.DESIGN -> MaterialTheme.colorScheme.tertiary
    }
    Surface(
        onClick = onClick,
        modifier = Modifier.width(212.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(
                        Brush.linearGradient(
                            listOf(accent.copy(alpha = 0.55f), Color(0xFF11141B)),
                        )
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (project.thumbnailPath != null) {
                    AsyncImage(
                        model = project.thumbnailPath?.let { java.io.File(it) },
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Icon(
                        imageVector = when (project.type) {
                            ProjectType.VIDEO -> Icons.Rounded.Movie
                            ProjectType.PHOTO -> Icons.Rounded.PhotoCamera
                            ProjectType.DESIGN -> Icons.Rounded.DashboardCustomize
                        },
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(30.dp),
                    )
                }
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(7.dp),
                    color = Color.Black.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(6.dp),
                ) {
                    Text(
                        text = if (project.type == ProjectType.PHOTO) stringResource(R.string.home_photo_project)
                        else Format.duration(project.durationMs),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                    )
                }
            }
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    project.title.ifBlank { stringResource(R.string.home_untitled) },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        stringResource(
                            when (project.type) {
                                ProjectType.VIDEO -> R.string.home_video_project
                                ProjectType.PHOTO -> R.string.home_photo_project
                                ProjectType.DESIGN -> R.string.home_design_project
                            }
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                    )
                    Text(
                        "·",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        DateUtils.getRelativeTimeSpanString(project.updatedAt).toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun TemplateCard(template: HomeTemplate, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.width(132.dp),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(96.dp)
                    .background(Brush.linearGradient(template.colors)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.DashboardCustomize,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(26.dp),
                )
            }
            Text(
                text = stringResource(template.nameRes),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PremiumPanel(
    isPremium: Boolean,
    onOpenPremium: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        onClick = onOpenPremium,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.09f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.home_premium_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    stringResource(if (isPremium) R.string.home_premium_active else R.string.home_premium_message),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                stringResource(if (isPremium) R.string.home_manage else R.string.home_upgrade),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }
    }
}
