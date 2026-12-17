package ir.amiraligrr.motionx.feature.projects

import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import ir.amiraligrr.motionx.core.designsystem.components.MotionXAttribution
import ir.amiraligrr.motionx.core.designsystem.components.MotionXBackdrop
import ir.amiraligrr.motionx.core.designsystem.components.MotionXChip
import ir.amiraligrr.motionx.core.designsystem.components.NewProjectSheetContent
import ir.amiraligrr.motionx.core.designsystem.theme.MotionXCtaGradient
import ir.amiraligrr.motionx.core.designsystem.theme.SpaceGrotesk
import ir.amiraligrr.motionx.core.model.AspectPreset
import ir.amiraligrr.motionx.core.model.CanvasSpec
import ir.amiraligrr.motionx.core.model.ProjectSummary
import ir.amiraligrr.motionx.core.model.ProjectType

private enum class SortMode { UPDATED, CREATED, NAME, DURATION }

private data class PendingVideo(
    val title: String,
    val canvas: CanvasSpec,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectsRoute(
    initialType: ProjectType?,
    onOpenProject: (String, ProjectType) -> Unit,
    viewModel: ProjectsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var renaming by remember { mutableStateOf<ProjectSummary?>(null) }
    var deleting by remember { mutableStateOf<ProjectSummary?>(null) }
    var showNewProject by rememberSaveable { mutableStateOf(false) }
    var pendingVideo by remember { mutableStateOf<PendingVideo?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val defaultName = remember {
        "MotionX " + java.text.SimpleDateFormat("MMM d", java.util.Locale.getDefault()).format(java.util.Date())
    }

    LaunchedEffect(initialType) {
        if (initialType != null) viewModel.setFilter(initialType)
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(12),
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.createVideo(
                uris = uris,
                title = pendingVideo?.title,
                canvas = pendingVideo?.canvas,
            ) { projectId -> onOpenProject(projectId, ProjectType.VIDEO) }
        }
        pendingVideo = null
    }
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) viewModel.createPhoto(uri) { projectId -> onOpenProject(projectId, ProjectType.PHOTO) }
    }

    ProjectsScreen(
        state = state,
        onFilter = viewModel::setFilter,
        onNewVideo = { showNewProject = true },
        onNewPhoto = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        onOpen = onOpenProject,
        onRename = { renaming = it },
        onDuplicate = viewModel::duplicate,
        onDelete = { deleting = it },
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
                title = stringResource(R.string.projects_new_project_title),
                initialName = defaultName,
                onDismiss = { showNewProject = false },
                onConfirm = { name, aspect, fps ->
                    pendingVideo = PendingVideo(name, aspect.canvas.copy(fps = fps))
                    showNewProject = false
                    videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                },
            )
        }
    }

    renaming?.let { project ->
        var title by remember(project.id) { mutableStateOf(project.title) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text(stringResource(R.string.projects_rename)) },
            text = {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.rename(project.id, title)
                    renaming = null
                }) { Text(stringResource(R.string.projects_save)) }
            },
            dismissButton = {
                TextButton(onClick = { renaming = null }) { Text(stringResource(R.string.projects_cancel)) }
            },
        )
    }

    deleting?.let { project ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.projects_delete_title)) },
            text = { Text(stringResource(R.string.projects_delete_message)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(project.id)
                    deleting = null
                }) { Text(stringResource(R.string.projects_confirm), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.projects_cancel)) }
            },
        )
    }
}

@Composable
fun ProjectsScreen(
    state: ProjectsUiState,
    onFilter: (ProjectType?) -> Unit,
    onNewVideo: () -> Unit,
    onNewPhoto: () -> Unit,
    onOpen: (String, ProjectType) -> Unit,
    onRename: (ProjectSummary) -> Unit,
    onDuplicate: (String) -> Unit,
    onDelete: (ProjectSummary) -> Unit,
    onDismissError: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var sortMode by rememberSaveable { mutableStateOf(SortMode.UPDATED) }
    var gridMode by rememberSaveable { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    var newMenu by remember { mutableStateOf(false) }

    val shown = remember(state.projects, query, sortMode) {
        state.projects
            .filter { it.title.contains(query, ignoreCase = true) }
            .let { list ->
                when (sortMode) {
                    SortMode.UPDATED -> list.sortedByDescending { it.updatedAt }
                    SortMode.CREATED -> list.sortedByDescending { it.createdAt }
                    SortMode.NAME -> list.sortedBy { it.title.lowercase() }
                    SortMode.DURATION -> list.sortedByDescending { it.durationMs }
                }
            }
    }

    MotionXBackdrop(modifier = Modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.projects_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    if (query.isBlank()) stringResource(R.string.projects_item_count, state.projects.size)
                    else "${shown.size} / ${state.projects.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = { gridMode = !gridMode }) {
                Icon(
                    if (gridMode) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
                    contentDescription = stringResource(if (gridMode) R.string.projects_list else R.string.projects_grid),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(21.dp),
                )
            }
            Box {
                IconButton(onClick = { sortMenu = true }) {
                    Icon(
                        Icons.Rounded.Sort,
                        contentDescription = stringResource(R.string.projects_sort),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(21.dp),
                    )
                }
                SortMenu(
                    expanded = sortMenu,
                    selected = sortMode,
                    onSelect = { sortMode = it; sortMenu = false },
                    onDismiss = { sortMenu = false },
                )
            }
            Box {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.linearGradient(MotionXCtaGradient))
                        .clickable { newMenu = true }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.projects_new), style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }
                }
                DropdownMenu(expanded = newMenu, onDismissRequest = { newMenu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.projects_new_video)) },
                        leadingIcon = { Icon(Icons.Rounded.Movie, contentDescription = null) },
                        onClick = { newMenu = false; onNewVideo() },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.projects_new_photo)) },
                        leadingIcon = { Icon(Icons.Rounded.PhotoCamera, contentDescription = null) },
                        onClick = { newMenu = false; onNewPhoto() },
                    )
                }
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            placeholder = { Text(stringResource(R.string.projects_search), style = MaterialTheme.typography.bodySmall) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodySmall,
            shape = RoundedCornerShape(13.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
            ),
        )
        Spacer(Modifier.height(8.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item {
                MotionXChip(
                    text = stringResource(R.string.projects_all),
                    selected = state.filter == null,
                    onClick = { onFilter(null) },
                )
            }
            items(listOf(ProjectType.VIDEO, ProjectType.PHOTO, ProjectType.DESIGN, ProjectType.THREE_D)) { type ->
                MotionXChip(
                    text = stringResource(
                        when (type) {
                            ProjectType.VIDEO -> R.string.projects_video
                            ProjectType.PHOTO -> R.string.projects_photo
                            ProjectType.DESIGN -> R.string.projects_design
                            ProjectType.THREE_D -> R.string.projects_3d
                        }
                    ),
                    selected = state.filter == type,
                    onClick = { onFilter(type) },
                )
            }
        }

        if (state.creating) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 1.5.dp)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.projects_importing), style = MaterialTheme.typography.labelSmall)
            }
        }
        if (state.error != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.projects_import_error),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
                TextButton(onClick = onDismissError) {
                    Text(stringResource(R.string.projects_cancel), style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        when {
            state.loading && state.projects.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                }
            }
            state.projects.isEmpty() -> {
                ProjectLibraryEmpty(
                    onNewVideo = onNewVideo,
                    onNewPhoto = onNewPhoto,
                )
            }
            shown.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        stringResource(R.string.projects_no_results),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            gridMode -> {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    gridItems(shown, key = { it.id }) { project ->
                        ProjectGridCard(
                            project = project,
                            onClick = { onOpen(project.id, project.type) },
                            onRename = { onRename(project) },
                            onDuplicate = { onDuplicate(project.id) },
                            onDelete = { onDelete(project) },
                        )
                    }
                }
            }
            else -> {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    items(shown, key = { it.id }) { project ->
                        ProjectListCard(
                            project = project,
                            onClick = { onOpen(project.id, project.type) },
                            onRename = { onRename(project) },
                            onDuplicate = { onDuplicate(project.id) },
                            onDelete = { onDelete(project) },
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
    }
}

@Composable
private fun SortMenu(
    expanded: Boolean,
    selected: SortMode,
    onSelect: (SortMode) -> Unit,
    onDismiss: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        listOf(
            SortMode.UPDATED to R.string.projects_sort_updated,
            SortMode.CREATED to R.string.projects_sort_created,
            SortMode.NAME to R.string.projects_sort_name,
            SortMode.DURATION to R.string.projects_sort_duration,
        ).forEach { (mode, label) ->
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(label),
                        color = if (selected == mode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                },
                onClick = { onSelect(mode) },
            )
        }
    }
}

@Composable
private fun ProjectListCard(
    project: ProjectSummary,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.padding(9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProjectThumbnail(project = project, modifier = Modifier.width(92.dp).height(52.dp))
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    project.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                )
            }
            ProjectMenu(
                onOpen = onClick,
                onRename = onRename,
                onDuplicate = onDuplicate,
                onDelete = onDelete,
            )
        }
    }
}

@Composable
private fun ProjectGridCard(
    project: ProjectSummary,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 1.dp,
    ) {
        Column {
            Box {
                ProjectThumbnail(
                    project = project,
                    modifier = Modifier.fillMaxWidth().height(96.dp),
                )
                val typeAccent = when (project.type) {
                    ProjectType.VIDEO -> MaterialTheme.colorScheme.primary
                    ProjectType.PHOTO -> MaterialTheme.colorScheme.secondary
                    ProjectType.DESIGN -> MaterialTheme.colorScheme.tertiary
                    ProjectType.THREE_D -> Color(0xFF22D3EE)
                }
                Surface(
                    modifier = Modifier.align(Alignment.TopStart).padding(5.dp),
                    shape = RoundedCornerShape(5.dp),
                    color = Color.Black.copy(alpha = 0.52f),
                ) {
                    Text(
                        stringResource(
                            when (project.type) {
                                ProjectType.VIDEO -> R.string.projects_video
                                ProjectType.PHOTO -> R.string.projects_photo
                                ProjectType.DESIGN -> R.string.projects_design
                                ProjectType.THREE_D -> R.string.projects_3d
                            }
                        ),
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                        color = typeAccent,
                    )
                }
                if (project.durationMs > 0 && project.type == ProjectType.VIDEO) {
                    Surface(
                        modifier = Modifier.align(Alignment.BottomEnd).padding(5.dp),
                        shape = RoundedCornerShape(4.dp),
                        color = Color.Black.copy(alpha = 0.6f),
                    ) {
                        Text(
                            Format.duration(project.durationMs),
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = Color.White,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.padding(start = 9.dp, top = 6.dp, bottom = 6.dp, end = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        project.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        if (project.type == ProjectType.PHOTO) "${project.canvasWidth}×${project.canvasHeight}"
                        else "${project.canvasWidth}×${project.canvasHeight} · ${project.fps}fps",
                        style = MaterialTheme.typography.labelSmall.copy(
                            textDirection = TextDirection.Ltr,
                            fontFamily = SpaceGrotesk,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                ProjectMenu(
                    onOpen = onClick,
                    onRename = onRename,
                    onDuplicate = onDuplicate,
                    onDelete = onDelete,
                    compact = true,
                )
            }
        }
    }
}

@Composable
private fun ProjectThumbnail(project: ProjectSummary, modifier: Modifier = Modifier) {
    val accent = when (project.type) {
        ProjectType.VIDEO -> MaterialTheme.colorScheme.primary
        ProjectType.PHOTO -> MaterialTheme.colorScheme.secondary
        ProjectType.DESIGN -> MaterialTheme.colorScheme.tertiary
        ProjectType.THREE_D -> Color(0xFF22D3EE)
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.52f), Color(0xFF151821)))),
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
                tint = Color.White.copy(alpha = 0.86f),
                modifier = Modifier.size(21.dp),
            )
        }
    }
}

@Composable
private fun ProjectMenu(
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    compact: Boolean = false,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }, modifier = if (compact) Modifier.size(30.dp) else Modifier) {
            Icon(
                Icons.Rounded.MoreVert,
                contentDescription = null,
                modifier = Modifier.size(if (compact) 16.dp else 20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.projects_open)) },
                onClick = { expanded = false; onOpen() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.projects_rename)) },
                onClick = { expanded = false; onRename() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.projects_duplicate)) },
                onClick = { expanded = false; onDuplicate() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.projects_delete), color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
                onClick = { expanded = false; onDelete() },
            )
        }
    }
}

@Composable
private fun ProjectLibraryEmpty(onNewVideo: () -> Unit, onNewPhoto: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.projects_empty_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(3.dp))
        Text(
            stringResource(R.string.projects_empty_message),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                onClick = onNewVideo,
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.projects_new_video), style = MaterialTheme.typography.labelMedium)
                }
            }
            Surface(
                onClick = onNewPhoto,
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            ) {
                Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.projects_new_photo), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun projectMeta(project: ProjectSummary): String {
    return if (project.type == ProjectType.PHOTO) {
        "${project.canvasWidth}×${project.canvasHeight}"
    } else {
        "${project.canvasWidth}×${project.canvasHeight} · ${project.fps}fps · ${Format.duration(project.durationMs)}"
    }
}

private fun iconFor(type: ProjectType): ImageVector = when (type) {
    ProjectType.VIDEO -> Icons.Rounded.Movie
    ProjectType.PHOTO -> Icons.Rounded.PhotoCamera
    ProjectType.DESIGN -> Icons.Rounded.DashboardCustomize
    ProjectType.THREE_D -> Icons.Rounded.ViewInAr
}
