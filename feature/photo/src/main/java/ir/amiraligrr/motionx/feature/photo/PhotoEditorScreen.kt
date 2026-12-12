package ir.amiraligrr.motionx.feature.photo

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FilterVintage
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Rotate90DegreesCcw
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.amiraligrr.motionx.core.common.Format
import ir.amiraligrr.motionx.core.designsystem.components.MotionXChip
import ir.amiraligrr.motionx.core.designsystem.components.MotionXBackdrop
import ir.amiraligrr.motionx.core.designsystem.components.MotionXPrimaryButton
import ir.amiraligrr.motionx.core.designsystem.components.PremiumBadge
import ir.amiraligrr.motionx.core.model.NormalizedRect
import ir.amiraligrr.motionx.core.model.PhotoAdjustments
import ir.amiraligrr.motionx.core.model.PhotoLayer
import ir.amiraligrr.motionx.core.model.PhotoLayerType
import ir.amiraligrr.motionx.engine.photo.PhotoExportFormat
import ir.amiraligrr.motionx.engine.photo.PhotoExportOptions
import ir.amiraligrr.motionx.engine.photo.PhotoFilters
import ir.amiraligrr.motionx.core.designsystem.theme.MotionXCtaGradient
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private enum class PhotoTool(val labelRes: Int, val icon: ImageVector) {
    CROP(R.string.photo_tool_crop, Icons.Rounded.Crop),
    LIGHT(R.string.photo_tool_light, Icons.Rounded.LightMode),
    COLOR(R.string.photo_tool_color, Icons.Rounded.ColorLens),
    EFFECTS(R.string.photo_tool_effects, Icons.Rounded.AutoAwesome),
    FILTERS(R.string.photo_tool_filters, Icons.Rounded.FilterVintage),
    TEXT(R.string.photo_tool_text, Icons.Rounded.TextFields),
    LAYERS(R.string.photo_tool_layers, Icons.Rounded.Layers),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoEditorRoute(
    projectId: String,
    onBack: () -> Unit,
    onOpenPremium: () -> Unit,
    viewModel: PhotoEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var tool by remember { mutableStateOf<PhotoTool?>(null) }
    var cropMode by remember { mutableStateOf(false) }
    var cropRect by remember { mutableStateOf(NormalizedRect()) }
    var showTextDialog by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf(false) }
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
    BackHandler(enabled = cropMode || showExport) {
        if (showExport) showExport = false else { cropMode = false; tool = null }
    }

    MotionXBackdrop(modifier = Modifier.fillMaxSize()) {
        if (state.loading) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.photo_loading), style = MaterialTheme.typography.bodySmall)
            }
        } else if (state.document == null) {
            Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(state.error ?: stringResource(R.string.photo_error_decode), style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(12.dp))
                MotionXPrimaryButton(text = stringResource(R.string.photo_back), onClick = onBack)
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                PhotoTopBar(
                    title = state.project?.title ?: stringResource(R.string.photo_title),
                    meta = state.project?.let { "${it.canvas.width} × ${it.canvas.height}" } ?: "",
                    canUndo = state.canUndo,
                    canRedo = state.canRedo,
                    onBack = {
                        viewModel.saveNow()
                        onBack()
                    },
                    onUndo = viewModel::undo,
                    onRedo = viewModel::redo,
                    onExport = { showExport = true },
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val bitmap = if (cropMode) state.cropPreview ?: state.preview else state.preview
                    if (bitmap != null) {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val aspect = bitmap.width.toFloat() / bitmap.height.toFloat()
                            val available = maxWidth.value / maxHeight.value
                            val imageModifier = if (aspect >= available) {
                                Modifier.fillMaxWidth().aspectRatio(aspect)
                            } else {
                                Modifier.fillMaxHeight().aspectRatio(aspect)
                            }
                            Box(
                                modifier = imageModifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.Black)
                            ) {
                                Image(
                                    bitmap = bitmap.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                if (cropMode) {
                                    CropOverlay(
                                        rect = cropRect,
                                        onChange = { cropRect = it },
                                    )
                                }
                            }
                        }
                    }
                    if (state.processing) {
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.TopEnd).padding(12.dp).size(20.dp),
                            strokeWidth = 2.dp,
                        )
                    }
                }
                if (cropMode) {
                    CropPanel(
                        crop = cropRect,
                        imageAspect = (state.cropPreview ?: state.preview)?.let {
                            it.width.toFloat() / it.height
                        } ?: 1f,
                        onCropChange = { cropRect = it },
                        onRotate = { viewModel.rotate90(); viewModel.prepareCropPreview() },
                        onFlipH = { viewModel.flipHorizontal(); viewModel.prepareCropPreview() },
                        onFlipV = { viewModel.flipVertical(); viewModel.prepareCropPreview() },
                        onStraighten = viewModel::setStraighten,
                        onApply = {
                            viewModel.setCrop(cropRect)
                            cropMode = false
                            tool = null
                        },
                        onReset = {
                            viewModel.resetAdjustments()
                            cropRect = NormalizedRect()
                            viewModel.prepareCropPreview()
                        },
                    )
                } else if (tool != null) {
                    PhotoToolPanel(
                        tool = tool!!,
                        document = state.document!!,
                        isPremium = state.isPremium,
                        selectedLayerId = state.selectedLayerId,
                        onAdjustments = viewModel::updateAdjustments,
                        onFilter = viewModel::setFilter,
                        onSelectLayer = viewModel::selectLayer,
                        onUpdateLayer = viewModel::updateLayer,
                        onDeleteLayer = viewModel::deleteLayer,
                        onAddText = { showTextDialog = true },
                        onAddSticker = viewModel::addStickerLayer,
                        onOpenPremium = onOpenPremium,
                    )
                }
                PhotoToolbar(
                    selected = tool,
                    onSelect = { selected ->
                        if (selected == PhotoTool.CROP) {
                            cropRect = state.document!!.crop
                            cropMode = true
                            tool = null
                            viewModel.prepareCropPreview()
                        } else {
                            cropMode = false
                            tool = if (tool == selected) null else selected
                        }
                    },
                )
            }
        }
    }

    if (showTextDialog) {
        AddTextDialog(
            onDismiss = { showTextDialog = false },
            onAdd = { text, color, size ->
                viewModel.addTextLayer(text, color, size)
                showTextDialog = false
                tool = PhotoTool.TEXT
            },
        )
    }

    if (showExport) {
        ModalBottomSheet(
            onDismissRequest = { showExport = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            PhotoExportSheet(
                export = state.export,
                isPremium = state.isPremium,
                document = state.document,
                onExport = { viewModel.export(it) },
                onDismiss = {
                    viewModel.dismissExport()
                    showExport = false
                },
            )
        }
    }
}

@Composable
private fun PhotoTopBar(
    title: String,
    meta: String,
    canUndo: Boolean,
    canRedo: Boolean,
    onBack: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onExport: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.photo_back))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                (if (meta.isNotBlank()) "$meta · " else "") + stringResource(R.string.photo_saved),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onUndo, enabled = canUndo) {
            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = stringResource(R.string.photo_undo))
        }
        IconButton(onClick = onRedo, enabled = canRedo) {
            Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = stringResource(R.string.photo_redo))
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
                Text(stringResource(R.string.photo_export), style = MaterialTheme.typography.labelMedium, color = Color.White)
            }
        }
    }
}

@Composable
private fun PhotoToolbar(selected: PhotoTool?, onSelect: (PhotoTool) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        PhotoTool.entries.forEach { tool ->
            Column(
                modifier = Modifier
                    .width(60.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(
                        if (selected == tool) MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)
                        else Color.Transparent
                    )
                    .clickable { onSelect(tool) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    tool.icon,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp),
                    tint = if (selected == tool) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    stringResource(tool.labelRes),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected == tool) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun CropOverlay(rect: NormalizedRect, onChange: (NormalizedRect) -> Unit) {
    var activeHandle by remember { mutableStateOf(-1) }
    val borderColor = Color.White
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(rect) {
                detectDragGestures(
                    onDragStart = { offset ->
                        val left = rect.left * size.width
                        val top = rect.top * size.height
                        val right = rect.right * size.width
                        val bottom = rect.bottom * size.height
                        val threshold = 36.dp.toPx()
                        activeHandle = when {
                            abs(offset.x - left) < threshold && abs(offset.y - top) < threshold -> 0
                            abs(offset.x - right) < threshold && abs(offset.y - top) < threshold -> 1
                            abs(offset.x - right) < threshold && abs(offset.y - bottom) < threshold -> 2
                            abs(offset.x - left) < threshold && abs(offset.y - bottom) < threshold -> 3
                            offset.x in left..right && offset.y in top..bottom -> 4
                            else -> -1
                        }
                    },
                    onDragEnd = { activeHandle = -1 },
                    onDragCancel = { activeHandle = -1 },
                    onDrag = { change, drag ->
                        change.consume()
                        val dx = drag.x / size.width
                        val dy = drag.y / size.height
                        var left = rect.left
                        var top = rect.top
                        var right = rect.right
                        var bottom = rect.bottom
                        val minSize = 0.06f
                        when (activeHandle) {
                            0 -> { left = (left + dx).coerceIn(0f, right - minSize); top = (top + dy).coerceIn(0f, bottom - minSize) }
                            1 -> { right = (right + dx).coerceIn(left + minSize, 1f); top = (top + dy).coerceIn(0f, bottom - minSize) }
                            2 -> { right = (right + dx).coerceIn(left + minSize, 1f); bottom = (bottom + dy).coerceIn(top + minSize, 1f) }
                            3 -> { left = (left + dx).coerceIn(0f, right - minSize); bottom = (bottom + dy).coerceIn(top + minSize, 1f) }
                            4 -> {
                                val width = right - left
                                val height = bottom - top
                                left = (left + dx).coerceIn(0f, 1f - width)
                                top = (top + dy).coerceIn(0f, 1f - height)
                                right = left + width
                                bottom = top + height
                            }
                        }
                        onChange(NormalizedRect(left, top, right, bottom))
                    },
                )
            },
    ) {
        val left = rect.left * size.width
        val top = rect.top * size.height
        val right = rect.right * size.width
        val bottom = rect.bottom * size.height
        val dim = Color.Black.copy(alpha = 0.55f)
        drawRect(dim, Offset.Zero, Size(size.width, top))
        drawRect(dim, Offset(0f, bottom), Size(size.width, size.height - bottom))
        drawRect(dim, Offset(0f, top), Size(left, bottom - top))
        drawRect(dim, Offset(right, top), Size(size.width - right, bottom - top))
        drawRect(
            color = borderColor,
            topLeft = Offset(left, top),
            size = Size(right - left, bottom - top),
            style = Stroke(width = 1.5.dp.toPx()),
        )
        val handleRadius = 7.dp.toPx()
        listOf(
            Offset(left, top), Offset(right, top),
            Offset(right, bottom), Offset(left, bottom),
        ).forEach { center ->
            drawCircle(color = borderColor, radius = handleRadius, center = center)
            drawCircle(color = Color.Black.copy(alpha = 0.45f), radius = handleRadius, center = center, style = Stroke(width = 1.dp.toPx()))
        }
        // Rule-of-thirds guides.
        for (i in 1..2) {
            val x = left + (right - left) * i / 3f
            val y = top + (bottom - top) * i / 3f
            drawLine(Color.White.copy(alpha = 0.22f), Offset(x, top), Offset(x, bottom), strokeWidth = 1f)
            drawLine(Color.White.copy(alpha = 0.22f), Offset(left, y), Offset(right, y), strokeWidth = 1f)
        }
    }
}

@Composable
private fun CropPanel(
    crop: NormalizedRect,
    imageAspect: Float,
    onCropChange: (NormalizedRect) -> Unit,
    onRotate: () -> Unit,
    onFlipH: () -> Unit,
    onFlipV: () -> Unit,
    onStraighten: (Float) -> Unit,
    onApply: () -> Unit,
    onReset: () -> Unit,
) {
    var straighten by remember { mutableFloatStateOf(0f) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SmallIconAction(Icons.Rounded.Rotate90DegreesCcw, stringResource(R.string.photo_crop_rotate), onRotate)
            SmallIconAction(Icons.Rounded.Flip, stringResource(R.string.photo_crop_flip_h), onFlipH)
            SmallIconAction(Icons.Rounded.Flip, stringResource(R.string.photo_crop_flip_v), onFlipV)
            Spacer(Modifier.weight(1f))
            MotionXChip(text = stringResource(R.string.photo_reset), onClick = onReset)
            Spacer(Modifier.width(6.dp))
            MotionXChip(text = stringResource(R.string.photo_crop_apply), selected = true, onClick = onApply)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.photo_crop_straighten), style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(90.dp))
            Slider(
                value = straighten,
                onValueChange = { straighten = it; onStraighten(it) },
                valueRange = -30f..30f,
                modifier = Modifier.weight(1f),
            )
            Text("${straighten.toInt()}°", style = MaterialTheme.typography.labelSmall)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            MotionXChip(text = stringResource(R.string.photo_crop_free), selected = true, onClick = {})
            listOf("1:1" to 1f, "4:5" to 0.8f, "9:16" to 9f / 16f, "16:9" to 16f / 9f).forEach { (label, ratio) ->
                MotionXChip(
                    text = label,
                    onClick = {
                        val targetHeight = min(crop.height, 0.9f)
                        var targetWidth = targetHeight * (ratio / imageAspect)
                        if (targetWidth > 0.92f) {
                            targetWidth = 0.92f
                        }
                        val cx = (crop.left + crop.right) / 2f
                        val cy = (crop.top + crop.bottom) / 2f
                        val left = (cx - targetWidth / 2f).coerceIn(0f, 1f - targetWidth)
                        val top = (cy - targetHeight / 2f).coerceIn(0f, 1f - targetHeight)
                        onCropChange(NormalizedRect(left, top, left + targetWidth, top + targetHeight))
                    },
                )
            }
        }
        Text(
            stringResource(R.string.photo_crop_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
            maxLines = 1,
        )
    }
}

@Composable
private fun SmallIconAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        modifier = Modifier.padding(end = 5.dp),
    ) {
        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

@Composable
private fun PhotoToolPanel(
    tool: PhotoTool,
    document: ir.amiraligrr.motionx.core.model.PhotoDocument,
    isPremium: Boolean,
    selectedLayerId: String?,
    onAdjustments: ((PhotoAdjustments) -> PhotoAdjustments) -> Unit,
    onFilter: (String) -> Unit,
    onSelectLayer: (String?) -> Unit,
    onUpdateLayer: (PhotoLayer) -> Unit,
    onDeleteLayer: (String) -> Unit,
    onAddText: () -> Unit,
    onAddSticker: (String) -> Unit,
    onOpenPremium: () -> Unit,
) {
    val selectedLayer = document.layers.firstOrNull { it.id == selectedLayerId }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 280.dp)
            .background(MaterialTheme.colorScheme.surface)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        when (tool) {
            PhotoTool.CROP -> Unit
            PhotoTool.LIGHT -> {
                AdjustmentSlider(stringResource(R.string.photo_adjust_exposure), document.adjustments.exposure, -2f..2f) { value ->
                    onAdjustments { it.copy(exposure = value) }
                }
                AdjustmentSlider(stringResource(R.string.photo_adjust_brightness), document.adjustments.brightness, -1f..1f) { value ->
                    onAdjustments { it.copy(brightness = value) }
                }
                AdjustmentSlider(stringResource(R.string.photo_adjust_contrast), document.adjustments.contrast, -1f..1f) { value ->
                    onAdjustments { it.copy(contrast = value) }
                }
                AdjustmentSlider(stringResource(R.string.photo_adjust_highlights), document.adjustments.highlights, -1f..1f) { value ->
                    onAdjustments { it.copy(highlights = value) }
                }
                AdjustmentSlider(stringResource(R.string.photo_adjust_shadows), document.adjustments.shadows, -1f..1f) { value ->
                    onAdjustments { it.copy(shadows = value) }
                }
                AdjustmentSlider(stringResource(R.string.photo_adjust_whites), document.adjustments.whites, -1f..1f) { value ->
                    onAdjustments { it.copy(whites = value) }
                }
                AdjustmentSlider(stringResource(R.string.photo_adjust_blacks), document.adjustments.blacks, -1f..1f) { value ->
                    onAdjustments { it.copy(blacks = value) }
                }
            }
            PhotoTool.COLOR -> {
                AdjustmentSlider(stringResource(R.string.photo_adjust_saturation), document.adjustments.saturation, -1f..1f) { value ->
                    onAdjustments { it.copy(saturation = value) }
                }
                AdjustmentSlider(stringResource(R.string.photo_adjust_vibrance), document.adjustments.vibrance, -1f..1f) { value ->
                    onAdjustments { it.copy(vibrance = value) }
                }
                AdjustmentSlider(stringResource(R.string.photo_adjust_temperature), document.adjustments.temperature, -1f..1f) { value ->
                    onAdjustments { it.copy(temperature = value) }
                }
                AdjustmentSlider(stringResource(R.string.photo_adjust_tint), document.adjustments.tint, -1f..1f) { value ->
                    onAdjustments { it.copy(tint = value) }
                }
            }
            PhotoTool.EFFECTS -> {
                AdjustmentSlider(stringResource(R.string.photo_adjust_vignette), document.adjustments.vignette, 0f..1f) { value ->
                    onAdjustments { it.copy(vignette = value) }
                }
                AdjustmentSlider(stringResource(R.string.photo_adjust_grain), document.adjustments.grain, 0f..1f) { value ->
                    onAdjustments { it.copy(grain = value) }
                }
                AdjustmentSlider(stringResource(R.string.photo_adjust_blur), document.adjustments.blur, 0f..1f) { value ->
                    onAdjustments { it.copy(blur = value) }
                }
                AdjustmentSlider(stringResource(R.string.photo_adjust_sharpen), document.adjustments.sharpen, 0f..1f) { value ->
                    onAdjustments { it.copy(sharpen = value) }
                }
                AdjustmentSlider(stringResource(R.string.photo_adjust_glow), document.adjustments.glow, 0f..1f) { value ->
                    onAdjustments { it.copy(glow = value) }
                }
            }
            PhotoTool.FILTERS -> {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PhotoFilters.presets, key = { it.id }) { preset ->
                        val selected = (document.filterId ?: "none") == preset.id
                        Column(
                            modifier = Modifier
                                .width(88.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                )
                                .clickable {
                                    if (preset.premium && !isPremium) onOpenPremium() else onFilter(preset.id)
                                }
                                .padding(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(preset.accent), MaterialTheme.colorScheme.surfaceVariant)
                                        )
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (preset.premium && !isPremium) {
                                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                preset.name,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            PhotoTool.TEXT -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MotionXPrimaryButton(text = stringResource(R.string.photo_text_add), icon = Icons.Rounded.Add, onClick = onAddText)
                    MotionXChip(text = "🔥", onClick = { onAddSticker("🔥") })
                    MotionXChip(text = "✨", onClick = { onAddSticker("✨") })
                    MotionXChip(text = "💫", onClick = { onAddSticker("💫") })
                    MotionXChip(text = "❤️", onClick = { onAddSticker("❤️") })
                }
                Spacer(Modifier.height(6.dp))
                LayerControls(selectedLayer, onUpdateLayer, onDeleteLayer)
                if (document.layers.isNotEmpty()) {
                    Text(
                        stringResource(R.string.photo_layers_count, document.layers.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            PhotoTool.LAYERS -> {
                if (document.layers.isEmpty()) {
                    Text(
                        stringResource(R.string.photo_layers_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    document.layers.forEach { layer ->
                        Surface(
                            onClick = { onSelectLayer(layer.id) },
                            shape = MaterialTheme.shapes.small,
                            color = if (layer.id == selectedLayerId) MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        ) {
                            Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    if (layer.type == PhotoLayerType.TEXT) Icons.Rounded.TextFields else Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (layer.type == PhotoLayerType.STICKER) layer.text else layer.text.take(30),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                )
                                if (layer.id == selectedLayerId) PremiumBadge(label = "EDIT")
                            }
                        }
                    }
                    LayerControls(selectedLayer, onUpdateLayer, onDeleteLayer)
                }
            }
        }
    }
}

@Composable
private fun AdjustmentSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(82.dp), maxLines = 1)
        Slider(value = value, onValueChange = onChange, valueRange = range, modifier = Modifier.weight(1f))
        Text(
            if (range.endInclusive == 1f && range.start == 0f) "${(value * 100).toInt()}"
            else String.format("%.2f", value),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(38.dp),
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun LayerControls(
    layer: PhotoLayer?,
    onUpdate: (PhotoLayer) -> Unit,
    onDelete: (String) -> Unit,
) {
    if (layer == null) {
        Text(
            stringResource(R.string.photo_layer_selected),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    Text(layer.text.take(40), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    AdjustmentSlider(stringResource(R.string.photo_layer_x), layer.x, 0f..1f) { onUpdate(layer.copy(x = it)) }
    AdjustmentSlider(stringResource(R.string.photo_layer_y), layer.y, 0f..1f) { onUpdate(layer.copy(y = it)) }
    AdjustmentSlider(stringResource(R.string.photo_layer_opacity), layer.opacity, 0f..1f) { onUpdate(layer.copy(opacity = it)) }
    AdjustmentSlider(stringResource(R.string.photo_layer_rotation), layer.rotation, -180f..180f) { onUpdate(layer.copy(rotation = it)) }
    MotionXChip(text = stringResource(R.string.photo_layer_delete), onClick = { onDelete(layer.id) })
}

@Composable
private fun AddTextDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String, Float) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    var color by remember { mutableStateOf("#FFFFFFFF") }
    var size by remember { mutableFloatStateOf(72f) }
    val palette = listOf("#FFFFFFFF", "#FFFFD166", "#FFFF6B6B", "#FF34D399", "#FF22D3EE", "#FF8B5CF6", "#FF000000")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.photo_text_add)) },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text(stringResource(R.string.photo_text_hint)) },
                    singleLine = false,
                    maxLines = 3,
                )
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.photo_text_size), style = MaterialTheme.typography.labelSmall)
                Slider(value = size, onValueChange = { size = it }, valueRange = 24f..220f)
                Text(stringResource(R.string.photo_text_color), style = MaterialTheme.typography.labelSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    palette.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(parseColor(hex))
                                .clickable { color = hex },
                        ) {
                            if (color == hex) {
                                Box(Modifier.fillMaxSize().padding(3.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.3f)))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onAdd(text, color, size) }, enabled = text.isNotBlank()) {
                Text(stringResource(R.string.photo_text_add_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.photo_export_close)) }
        },
    )
}

@Composable
private fun PhotoExportSheet(
    export: PhotoExportUiState,
    isPremium: Boolean,
    document: ir.amiraligrr.motionx.core.model.PhotoDocument?,
    onExport: (PhotoExportOptions) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var format by remember { mutableStateOf(PhotoExportFormat.JPEG) }
    var quality by remember { mutableFloatStateOf(92f) }
    var size by remember { mutableStateOf(0) }

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 22.dp)) {
        Text(stringResource(R.string.photo_export_title), style = MaterialTheme.typography.titleLarge)
        when (export) {
            PhotoExportUiState.Exporting -> {
                Spacer(Modifier.height(20.dp))
                CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.dp)
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.photo_exporting), style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(12.dp))
                MotionXChip(text = stringResource(R.string.photo_export_cancel), onClick = onDismiss)
            }
            is PhotoExportUiState.Success -> {
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.photo_export_done), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary)
                Text(
                    stringResource(
                        R.string.photo_export_details,
                        "${export.width}×${export.height}",
                        Format.fileSize(export.size),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val uri = export.uri ?: fileUri(context, export.file)
                    MotionXChip(text = stringResource(R.string.photo_export_open), onClick = { openImage(context, uri) })
                    MotionXChip(text = stringResource(R.string.photo_export_share), onClick = { shareImage(context, uri, export.file.name) })
                    MotionXChip(text = stringResource(R.string.photo_export_close), onClick = onDismiss)
                }
            }
            is PhotoExportUiState.Error -> {
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.photo_export_failed), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                Text(export.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                MotionXChip(text = stringResource(R.string.photo_export_close), onClick = onDismiss)
            }
            PhotoExportUiState.Idle -> {
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.photo_export_format), style = MaterialTheme.typography.labelSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PhotoExportFormat.entries.forEach { entry ->
                        MotionXChip(
                            text = entry.name,
                            selected = format == entry,
                            onClick = { format = entry },
                        )
                    }
                }
                if (format != PhotoExportFormat.PNG) {
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.photo_export_quality), style = MaterialTheme.typography.labelSmall)
                    Slider(value = quality, onValueChange = { quality = it }, valueRange = 40f..100f)
                }
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.photo_export_size), style = MaterialTheme.typography.labelSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to stringResource(R.string.photo_export_original), 4096 to "4K", 2160 to "2160", 1080 to "1080").forEach { (value, label) ->
                        MotionXChip(text = label, selected = size == value, onClick = { size = value })
                    }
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
                            if (isPremium) R.string.photo_export_watermark_removed
                            else R.string.photo_export_watermark_added
                        ),
                        modifier = Modifier.padding(10.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isPremium) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary,
                    )
                }
                Spacer(Modifier.height(12.dp))
                MotionXPrimaryButton(
                    text = stringResource(R.string.photo_export_button),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        onExport(
                            PhotoExportOptions(
                                format = format,
                                quality = quality.toInt(),
                                targetLongSide = size,
                                includeWatermark = !isPremium,
                            )
                        )
                    },
                )
            }
        }
    }
}

private fun fileUri(context: Context, file: java.io.File): Uri =
    FileProvider.getUriForFile(context, "${context.packageName}.files", file)

private fun openImage(context: Context, uri: Uri) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "image/*")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        )
    }
}

private fun shareImage(context: Context, uri: Uri, name: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_SEND)
            .setType("image/*")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TITLE, name)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(intent, context.getString(R.string.photo_share_chooser)))
    }
}

private fun parseColor(hex: String): Color = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color.White)
