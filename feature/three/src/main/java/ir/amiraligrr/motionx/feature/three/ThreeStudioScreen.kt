package ir.amiraligrr.motionx.feature.three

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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import dagger.hilt.android.lifecycle.HiltViewModel
import ir.amiraligrr.motionx.core.common.Format
import ir.amiraligrr.motionx.core.data.ProjectCreator
import ir.amiraligrr.motionx.core.data.ProjectRepository
import ir.amiraligrr.motionx.core.designsystem.components.MotionXBackdrop
import ir.amiraligrr.motionx.core.model.AspectPreset
import ir.amiraligrr.motionx.core.model.ProjectSummary
import ir.amiraligrr.motionx.core.model.ProjectType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import kotlin.math.max

@HiltViewModel
class ThreeProjectsViewModel @Inject constructor(
    private val repository: ProjectRepository,
    private val creator: ProjectCreator,
) : ViewModel() {

    val projects: StateFlow<List<ProjectSummary>> = repository.observeAll()
        .map { list -> list.filter { it.type == ProjectType.THREE_D } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _creating = MutableStateFlow(false)
    val creating: StateFlow<Boolean> = _creating.asStateFlow()

    fun create(title: String, aspect: AspectPreset, fps: Int, onCreated: (String) -> Unit) {
        if (_creating.value) return
        viewModelScope.launch {
            _creating.value = true
            val project = runCatching {
                creator.createThreeDProject(title, aspect.canvas.copy(fps = fps))
            }.getOrNull()
            _creating.value = false
            if (project != null) onCreated(project.id)
        }
    }

    fun duplicate(id: String) {
        viewModelScope.launch { repository.duplicate(id) }
    }

    fun delete(id: String) {
        viewModelScope.launch { repository.delete(id) }
    }
}

@Composable
fun ThreeStudioRoute(
    onBack: () -> Unit,
    onOpenProject: (String) -> Unit,
    viewModel: ThreeProjectsViewModel = hiltViewModel(),
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        ThreeStudioContent(onBack, onOpenProject, viewModel)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThreeStudioContent(
    onBack: () -> Unit,
    onOpenProject: (String) -> Unit,
    viewModel: ThreeProjectsViewModel,
) {
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val creating by viewModel.creating.collectAsStateWithLifecycle()
    var showNew by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<ProjectSummary?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val defaultName = remember { "3D Scene " + SimpleDateFormat("MMM d", Locale.getDefault()).format(Date()) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("3D Studio", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Real-time PBR viewport · GLB/glTF/OBJ/STL · keyframes · motion blur",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    MiniActionButton("+ New 3D Project", onClick = { showNew = true }, active = true)
                    Spacer(Modifier.width(6.dp))
                }
            }
        },
    ) { padding ->
        MotionXBackdrop(modifier = Modifier.fillMaxSize().padding(padding)) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Brush.linearGradient(listOf(Color(0xFF1B1435), Color(0xFF0C1222), Color(0xFF071C24))))
                                .padding(18.dp),
                        ) {
                            Column {
                                Text(
                                    "PRO 3D MOTION STUDIO",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF22D3EE),
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.2.sp,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "Build · Animate · Blur · Render",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Hierarchy, PBR materials, lights, cameras, per-parameter keyframes, effect stacks and physically sampled positional + rotational motion blur — with preview quality decoupled from final rendering.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.7f),
                                )
                                Spacer(Modifier.height(12.dp))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MiniActionButton(if (creating) "Creating…" else "+ Create 3D Project", onClick = { showNew = true }, active = true, enabled = !creating)
                                    if (creating) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                }
                            }
                        }
                    }
                }
                if (projects.isEmpty() && !creating) {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("◈", fontSize = 42.sp, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(8.dp))
                            Text("No 3D projects yet", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Create a scene and start with a lit, animated demonstration setup or an empty stage.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 20.dp),
                            )
                        }
                    }
                }
                items(projects, key = { it.id }) { project ->
                    Surface(
                        onClick = { onOpenProject(project.id) },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(width = 104.dp, height = 62.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Brush.linearGradient(listOf(Color(0xFF1A1435), Color(0xFF0B1220)))),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (!project.thumbnailPath.isNullOrBlank()) {
                                    AsyncImage(
                                        model = java.io.File(project.thumbnailPath!!),
                                        contentDescription = project.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Text("◈", fontSize = 26.sp, color = Color(0xFF22D3EE))
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    project.title.ifBlank { "Untitled 3D" },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "${project.canvasWidth}×${project.canvasHeight} · ${project.fps} fps · ${Format.duration(max(project.durationMs, 1L))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                                Text(
                                    "Edited " + SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(project.updatedAt)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    MiniActionButton("Open", onClick = { onOpenProject(project.id) }, active = true)
                                    MiniActionButton("Duplicate", onClick = { viewModel.duplicate(project.id) })
                                    MiniActionButton("Delete", onClick = { deleteTarget = project })
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }

    if (showNew) {
        ModalBottomSheet(
            onDismissRequest = { showNew = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            ThreeNewProjectSheet(
                initialName = defaultName,
                creating = creating,
                onDismiss = { showNew = false },
                onConfirm = { name, aspect, fps ->
                    showNew = false
                    viewModel.create(name, aspect, fps) { projectId -> onOpenProject(projectId) }
                },
            )
        }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete 3D project?") },
            text = { Text("This removes \"${target.title}\" and all of its objects, materials, animations and effects from this device. Original imported model files are kept.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(target.id)
                    deleteTarget = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } },
        )
    }
}


@Composable
private fun ThreeNewProjectSheet(
    initialName: String,
    creating: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, AspectPreset, Int) -> Unit,
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    var aspect by remember { mutableStateOf(AspectPreset.LANDSCAPE_16_9) }
    var fps by remember { mutableStateOf(30) }
    val frameRates = listOf(24, 25, 30, 50, 60)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("New 3D Project", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(
            "Starts with a lit, animated demo scene (hero cube, ring, sphere, lights and camera) that you can edit, or delete objects to build from scratch.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text("Project name", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        BasicTextField(
            value = name,
            onValueChange = { name = it.take(60) },
            singleLine = true,
            textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .padding(horizontal = 12.dp, vertical = 11.dp),
        )
        Text("Canvas aspect ratio", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AspectPreset.entries.forEach { preset ->
                MiniActionButton(
                    text = "${preset.label} · ${preset.width}×${preset.height}",
                    active = aspect == preset,
                    onClick = { aspect = preset },
                )
            }
        }
        Text("Frame rate", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            frameRates.forEach { rate ->
                MiniActionButton("$rate fps", active = fps == rate, onClick = { fps = rate })
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            MiniActionButton("Cancel", onClick = onDismiss)
            Spacer(Modifier.weight(1f))
            MiniActionButton(
                text = if (creating) "Creating…" else "Create 3D Project",
                active = true,
                enabled = !creating && name.isNotBlank(),
                onClick = { onConfirm(name.trim(), aspect, fps) },
            )
        }
    }
}
