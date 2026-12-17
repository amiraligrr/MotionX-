package ir.amiraligrr.motionx.feature.three

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import ir.amiraligrr.motionx.core.designsystem.components.formatBytes
import ir.amiraligrr.motionx.core.model.PreviewQualityPresets
import ir.amiraligrr.motionx.core.model.Scene3DDocument
import ir.amiraligrr.motionx.engine.three.assets.ThreeAssetCatalog
import ir.amiraligrr.motionx.engine.three.assets.ThreeAssetCategory
import ir.amiraligrr.motionx.engine.three.assets.ThreeCatalogItem
import ir.amiraligrr.motionx.engine.three.io.ModelAssetCache
import ir.amiraligrr.motionx.engine.three.math.OrbitCamera
import ir.amiraligrr.motionx.engine.three.math.Vec3
import ir.amiraligrr.motionx.engine.three.render.RenderOptions
import ir.amiraligrr.motionx.engine.three.render.SceneSnapshot
import ir.amiraligrr.motionx.engine.three.render.SceneSurfaceView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.abs

private fun savedAssetForCatalog(library: ThreeLibraryUiState, item: ThreeCatalogItem): SavedAsset? =
    library.assets.firstOrNull { it.asset.sourceUrl == item.pageUrl || it.asset.id == "dl-${item.id}" || it.asset.id.startsWith("dl-${item.id}-") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssetLibrarySheet(
    vm: ThreeEditorViewModel,
    library: ThreeLibraryUiState,
    onDismiss: () -> Unit,
    initialTab: Int = 0,
) {
    var tab by remember { mutableStateOf(initialTab) }
    var query by remember { mutableStateOf("") }
    var categoryKey by remember { mutableStateOf<String?>(null) }
    var exploreFilter by remember { mutableStateOf(0) } // 0 all, 1 featured, 2 trending, 3 favorites
    var sortByPopular by remember { mutableStateOf(true) }
    var assetsFilterFavorites by remember { mutableStateOf(false) }
    var previewCatalog by remember { mutableStateOf<ThreeCatalogItem?>(null) }
    var previewSaved by remember { mutableStateOf<SavedAsset?>(null) }
    val context = LocalContext.current
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importLocalModel(uri)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
                .padding(horizontal = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("3D Asset Library", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                MiniActionButton("Import Model", onClick = { importLauncher.launch(arrayOf("*/*")) }, enabled = !library.importing)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MiniActionButton("Explore 3D", active = tab == 0, onClick = { tab = 0 })
                MiniActionButton("My Assets · ${library.assets.size}", active = tab == 1, onClick = { tab = 1 })
            }
            if (library.importing) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Importing model… parsing geometry, materials and textures on device", style = MaterialTheme.typography.labelSmall)
                }
            }
            library.error?.let { message ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.14f))
                        .clickable { vm.setLibraryMessage(null, null) }
                        .padding(8.dp),
                ) {
                    Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                    Text("✕", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }
            }
            library.message?.let { message ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f))
                        .clickable { vm.setLibraryMessage(null, null) }
                        .padding(8.dp),
                ) {
                    Text(message, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                    Text("✕", color = MaterialTheme.colorScheme.secondary, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(8.dp))

            if (tab == 0) {
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    decorationBox = { inner ->
                        Box {
                            if (query.isEmpty()) Text("Search models, tags, categories…", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                            inner()
                        }
                    },
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MiniActionButton("All", active = categoryKey == null, onClick = { categoryKey = null })
                    ThreeAssetCatalog.categories().forEach { category ->
                        MiniActionButton(
                            text = category.label,
                            active = categoryKey == category.id,
                            onClick = { categoryKey = if (categoryKey == category.id) null else category.id },
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf("All", "Featured", "Trending", "Favorites").forEachIndexed { index, label ->
                        MiniActionButton(label, active = exploreFilter == index, onClick = { exploreFilter = index })
                    }
                    MiniActionButton(if (sortByPopular) "Sort: Popular" else "Sort: Newest", onClick = { sortByPopular = !sortByPopular })
                }
                Spacer(Modifier.height(8.dp))

                val filtered = ThreeAssetCatalog.items.filter { item ->
                    val matchesQuery = query.isBlank() || item.name.contains(query, true) ||
                        item.description.contains(query, true) || item.tags.any { it.contains(query, true) }
                    val matchesCategory = categoryKey == null || item.category.id == categoryKey
                    val matchesFilter = when (exploreFilter) {
                        1 -> item.featured
                        2 -> item.trending
                        3 -> item.id in library.favoriteCatalogIds || savedAssetForCatalog(library, item)?.favorite == true
                        else -> true
                    }
                    matchesQuery && matchesCategory && matchesFilter
                }.let { list -> if (sortByPopular) list.sortedByDescending { it.popularity } else list.sortedByDescending { it.addedOrder } }

                if (filtered.isEmpty()) {
                    EmptyLibraryState(
                        title = if (categoryKey != null) "No catalog models in this category" else "No models match your filters",
                        message = "Explore 3D currently ships official CC0 / CC-BY sample models. Import a local GLB, glTF, OBJ or STL file to add your own model — it will appear in My Assets.",
                        onImport = { importLauncher.launch(arrayOf("*/*")) },
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(filtered, key = { it.id }) { item ->
                            CatalogCard(
                                item = item,
                                saved = savedAssetForCatalog(library, item),
                                download = library.downloads[item.id],
                                favorite = item.id in library.favoriteCatalogIds || savedAssetForCatalog(library, item)?.favorite == true,
                                onOpen = { previewCatalog = item },
                                onFavorite = { vm.toggleCatalogFavorite(item.id) },
                                onDownload = { vm.downloadCatalogItem(item) },
                                onCancel = { vm.cancelDownload(item.id) },
                                onAdd = {
                                    savedAssetForCatalog(library, item)?.let { vm.addSavedAssetToScene(it.asset.id); onDismiss() }
                                },
                            )
                        }
                        item { Spacer(Modifier.height(20.dp)) }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MiniActionButton("All (${library.assets.size})", active = !assetsFilterFavorites, onClick = { assetsFilterFavorites = false })
                    MiniActionButton("Favorites (${library.assets.count { it.favorite }})", active = assetsFilterFavorites, onClick = { assetsFilterFavorites = true })
                    MiniActionButton("Import GLB / glTF / OBJ / STL", onClick = { importLauncher.launch(arrayOf("*/*")) }, enabled = !library.importing)
                }
                Spacer(Modifier.height(8.dp))
                val assets = library.assets.filter { !assetsFilterFavorites || it.favorite }.sortedByDescending { it.savedAtMs }
                if (assets.isEmpty()) {
                    EmptyLibraryState(
                        title = "My Assets is empty",
                        message = "Download a model from Explore 3D or import GLB, glTF, OBJ or STL files. Assets are stored in app-private storage with offline access and license metadata. FBX is not supported by the on-device importer.",
                        onImport = { importLauncher.launch(arrayOf("*/*")) },
                    )
                } else {
                    LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(assets, key = { it.asset.id }) { saved ->
                            SavedAssetRow(
                                saved = saved,
                                onOpen = { previewSaved = saved },
                                onFavorite = { vm.toggleAssetFavorite(saved.asset.id) },
                                onAdd = { vm.addSavedAssetToScene(saved.asset.id); onDismiss() },
                                onDelete = { vm.removeSavedAsset(saved.asset.id) },
                            )
                        }
                        item { Spacer(Modifier.height(20.dp)) }
                    }
                }
            }
        }
    }

    if (previewCatalog != null || previewSaved != null) {
        AssetPreviewDialog(
            catalogItem = previewCatalog,
            saved = previewSaved ?: previewCatalog?.let { savedAssetForCatalog(library, it) },
            library = library,
            vm = vm,
            onFavoriteCatalog = { previewCatalog?.let { vm.toggleCatalogFavorite(it.id) } },
            onFavoriteSaved = { savedId -> vm.toggleAssetFavorite(savedId) },
            onDownload = { previewCatalog?.let { vm.downloadCatalogItem(it) } },
            onCancelDownload = { previewCatalog?.let { vm.cancelDownload(it.id) } },
            onAdd = { assetId ->
                vm.addSavedAssetToScene(assetId)
                previewCatalog = null; previewSaved = null
                onDismiss()
            },
            onDelete = { saved ->
                vm.removeSavedAsset(saved.asset.id)
                previewSaved = null
                previewCatalog = null
            },
            onDismiss = { previewCatalog = null; previewSaved = null },
        )
    }
}

@Composable
private fun EmptyLibraryState(title: String, message: String, onImport: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("⬢", fontSize = 40.sp, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(8.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text(
            message,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Spacer(Modifier.height(12.dp))
        MiniActionButton("Import Model File", onClick = onImport)
    }
}

@Composable
private fun CatalogCard(
    item: ThreeCatalogItem,
    saved: SavedAsset?,
    download: DownloadUi?,
    favorite: Boolean,
    onOpen: () -> Unit,
    onFavorite: () -> Unit,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onAdd: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.clickable(onClick = onOpen).padding(8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.35f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF1F2540), Color(0xFF0D1324)))),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = item.thumbnailUrl,
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Text(
                    item.category.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                )
                Text(
                    if (favorite) "♥" else "♡",
                    fontSize = 18.sp,
                    color = if (favorite) Color(0xFFFF6584) else Color.White.copy(alpha = 0.8f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(3.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable(onClick = onFavorite)
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(item.name, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${item.format} · ≈${formatBytes(item.approxBytes)} · ${item.license}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(5.dp))
            when {
                saved != null -> Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${saved.asset.triangleCount} tris", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.weight(1f))
                    MiniActionButton("Add", onClick = onAdd)
                }
                download?.status == DownloadStatus.DOWNLOADING -> Column {
                    val p = download.progress
                    if (p > 0f) {
                        LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth().height(4.dp))
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(4.dp))
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (download.totalBytes > 0) "${formatBytes(download.bytes)} / ${formatBytes(download.totalBytes)}" else formatBytes(download.bytes),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        MiniActionButton("Cancel", onClick = onCancel)
                    }
                }
                download?.status == DownloadStatus.FAILED -> Column {
                    Text(download.error ?: "Download failed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, maxLines = 1)
                    MiniActionButton("Retry", onClick = onDownload)
                }
                else -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Polycount after download", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), maxLines = 1)
                    MiniActionButton("Download", onClick = onDownload)
                }
            }
        }
    }
}

@Composable
private fun SavedAssetRow(
    saved: SavedAsset,
    onOpen: () -> Unit,
    onFavorite: () -> Unit,
    onAdd: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.clickable(onClick = onOpen).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF2B2350), Color(0xFF10202E)))),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("⬢", fontSize = 22.sp, color = Color(0xFF22D3EE))
                    Text(saved.asset.format, fontSize = 9.sp, color = Color.White)
                }
            }
            Spacer(Modifier.width(9.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(saved.asset.name, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(
                        if (saved.favorite) "♥" else "♡",
                        fontSize = 18.sp,
                        color = if (saved.favorite) Color(0xFFFF6584) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.clickable(onClick = onFavorite).padding(horizontal = 4.dp),
                    )
                }
                Text(
                    "${saved.asset.triangleCount} tris · ${saved.asset.vertexCount} verts · ${formatBytes(saved.asset.byteSize)} · ${saved.materials.size} mats",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Text(
                    "${saved.asset.license.ifBlank { "Unknown license" }} · ${saved.source}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    MiniActionButton("Preview", onClick = onOpen)
                    MiniActionButton("Add to Scene", onClick = onAdd)
                    MiniActionButton("Delete", onClick = onDelete)
                }
            }
        }
    }
}

@Composable
private fun AssetPreviewDialog(
    catalogItem: ThreeCatalogItem?,
    saved: SavedAsset?,
    library: ThreeLibraryUiState,
    vm: ThreeEditorViewModel,
    onFavoriteCatalog: () -> Unit,
    onFavoriteSaved: (String) -> Unit,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onAdd: (String) -> Unit,
    onDelete: (SavedAsset) -> Unit,
    onDismiss: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val download = catalogItem?.let { library.downloads[it.id] }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 20.dp)
                .heightIn(max = 680.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            saved?.asset?.name ?: catalogItem?.name ?: "Model",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            saved?.let { "${it.asset.format} · ${it.asset.triangleCount} triangles · ${it.asset.vertexCount} vertices" }
                                ?: catalogItem?.let { "${it.format} · ${it.category.label} · ${it.author}" }
                                ?: "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    MiniActionButton("Close", onClick = onDismiss)
                }

                // Preview: real local 3D viewport when the model is downloaded/imported, otherwise official thumbnail.
                if (saved != null) {
                    LocalModelPreview(saved = saved, vm = vm)
                    Text(
                        "Real-time preview rendered on device with the actual imported geometry, PBR materials and textures. Drag to orbit, pinch to zoom, toggle auto-rotate for a full inspection.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (catalogItem != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF0B1020)),
                        contentAlignment = Alignment.Center,
                    ) {
                        AsyncImage(
                            model = catalogItem.thumbnailUrl,
                            contentDescription = catalogItem.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Text(
                        "Download the model to inspect live 3D geometry, materials and textures from every angle.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Metadata.
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    if (catalogItem != null) {
                        Text(catalogItem.description, style = MaterialTheme.typography.bodySmall)
                    }
                    if (saved != null) {
                        val texCount = saved.materials.sumOf { mat ->
                            listOfNotNull(mat.baseColorMapUri, mat.normalMapUri, mat.roughnessMapUri, mat.metallicMapUri, mat.emissiveMapUri).size
                        }
                        Text(
                            "Geometry: ${saved.asset.triangleCount} triangles · ${saved.asset.vertexCount} vertices",
                            style = MaterialTheme.typography.labelSmall,
                        )
                        Text(
                            "Materials: ${saved.materials.size} PBR material(s) · $texCount texture map(s) embedded",
                            style = MaterialTheme.typography.labelSmall,
                        )
                        Text(
                            "File: ${saved.asset.format} · ${formatBytes(saved.asset.byteSize)}",
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                    catalogItem?.let { item ->
                        if (saved == null) {
                            Text("Format: ${item.format} · approx. ${formatBytes(item.approxBytes)} · exact size shown during download", style = MaterialTheme.typography.labelSmall)
                            Text("Polygon count: available after download", style = MaterialTheme.typography.labelSmall)
                        }
                        Text("License: ${item.license}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        Text("Attribution: ${item.attribution}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { uriHandler.openUri(item.pageUrl) }) { Text("Source & license", fontSize = 11.sp) }
                            if (item.licenseUrl.isNotBlank()) {
                                TextButton(onClick = { uriHandler.openUri(item.licenseUrl) }) { Text("License text", fontSize = 11.sp) }
                            }
                        }
                    }
                    saved?.let { s ->
                        if (s.asset.attribution.isNotBlank()) {
                            Text("Attribution: ${s.asset.attribution}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("License: ${s.asset.license.ifBlank { "Unknown" }}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        if (!s.asset.sourceUrl.isNullOrBlank()) {
                            TextButton(onClick = { uriHandler.openUri(s.asset.sourceUrl!!) }) { Text("Source & license", fontSize = 11.sp) }
                        }
                    }
                }

                // Actions.
                if (saved != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        MiniActionButton("Add to Scene", active = true, onClick = { onAdd(saved.asset.id) })
                        MiniActionButton(
                            if (saved.favorite) "♥ Remove Favorite" else "♡ Favorite",
                            onClick = { onFavoriteSaved(saved.asset.id) },
                        )
                        MiniActionButton("Delete from My Assets", onClick = { onDelete(saved) })
                    }
                } else if (catalogItem != null) {
                    when (download?.status) {
                        DownloadStatus.DOWNLOADING -> Column(modifier = Modifier.fillMaxWidth()) {
                            val p = download.progress
                            if (p > 0f) LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
                            else LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    if (download.totalBytes > 0) "${formatBytes(download.bytes)} / ${formatBytes(download.totalBytes)}" else "Connecting…",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.weight(1f),
                                )
                                MiniActionButton("Cancel Download", onClick = onCancelDownload)
                            }
                        }
                        DownloadStatus.FAILED -> Column {
                            Text(download.error ?: "Download failed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                MiniActionButton("Retry Download", onClick = onDownload, active = true)
                                MiniActionButton(if (catalogItem.id in library.favoriteCatalogIds) "♥ Favorite" else "♡ Favorite", onClick = onFavoriteCatalog)
                            }
                        }
                        else -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MiniActionButton("Download GLB", onClick = onDownload, active = true)
                            MiniActionButton(if (catalogItem.id in library.favoriteCatalogIds) "♥ Favorite" else "♡ Favorite", onClick = onFavoriteCatalog)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Live GLES3 preview of a saved model. Supports one-finger orbit, pinch zoom and
 * optional auto-rotation so every angle/material can be inspected before import.
 */
@Composable
private fun LocalModelPreview(saved: SavedAsset, vm: ThreeEditorViewModel, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val document = remember(saved.asset.id) { vm.previewDocumentFor(saved) }
    var ready by remember(saved.asset.id) { mutableStateOf(ModelAssetCache.get(saved.asset.id) != null) }
    var orbit by remember(saved.asset.id) {
        mutableStateOf(OrbitCamera(target = Vec3(0f, 1.05f, 0f), yawDeg = 24f, pitchDeg = 16f, distance = 4.6f))
    }
    var autoRotate by remember(saved.asset.id) { mutableStateOf(true) }
    val previewQuality = remember {
        PreviewQualityPresets.settingsFor(ir.amiraligrr.motionx.core.model.PreviewQualityPreset.MEDIUM).copy(
            resolutionScale = 0.7f, maxPreviewFps = 60, motionBlurQuality = 0,
        )
    }
    var surface by remember { mutableStateOf<SceneSurfaceView?>(null) }
    val latestOrbit by rememberUpdatedState(orbit)

    LaunchedEffect(saved.asset.id) {
        if (!ready) {
            withContext(Dispatchers.IO) { ModelAssetCache.load(saved.asset) }
            ready = ModelAssetCache.get(saved.asset.id) != null
        }
        while (isActive && autoRotate && ready) {
            delay(33)
            orbit = latestOrbit.withOrbit(1.1f, 0f)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(220.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF06070D)),
    ) {
        if (ready) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    SceneSurfaceView(ctx).also { view ->
                        view.onHostResume()
                        surface = view
                    }
                },
                update = { view ->
                    view.updateSnapshot(
                        SceneSnapshot(
                            document = document,
                            timeMs = 0L,
                            orbit = orbit,
                            settings = previewQuality,
                            options = RenderOptions(
                                selectedObjectId = null,
                                showSelectionOutline = false,
                                useSceneCamera = true,
                                motionBlurEnabled = false,
                            ),
                        ),
                    )
                },
                onRelease = { view -> view.onHostPause() },
            )
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center, modifier = Modifier.align(Alignment.Center)) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Spacer(Modifier.height(6.dp))
                Text("Loading model geometry…", style = MaterialTheme.typography.labelSmall)
            }
        }
        // Touch orbit / pinch zoom overlay (above the GL surface).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(saved.asset.id) {
                    detectTransformGestures { _, pan, zoom, rotation ->
                        autoRotate = false
                        orbit = orbit
                            .withOrbit(-pan.x * 0.35f - rotation, pan.y * 0.3f)
                            .withZoom(1f / zoom.coerceIn(0.5f, 2f))
                    }
                },
        )
        Row(
            modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            ViewportChip(label = if (autoRotate) "Auto-rotate: On" else "Auto-rotate: Off", active = autoRotate, onClick = { autoRotate = !autoRotate })
            ViewportChip(label = "Reset View", active = false, onClick = {
                orbit = OrbitCamera(target = Vec3(0f, 1.05f, 0f), yawDeg = 24f, pitchDeg = 16f, distance = 4.6f)
            })
        }
        Text(
            "Drag · pinch to inspect",
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 10.sp,
            modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
        )
    }
    DisposableEffect(saved.asset.id) {
        onDispose {
            surface?.onHostPause()
        }
    }
}
