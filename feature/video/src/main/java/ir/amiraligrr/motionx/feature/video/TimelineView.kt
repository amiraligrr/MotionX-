package ir.amiraligrr.motionx.feature.video

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.amiraligrr.motionx.core.common.Format
import ir.amiraligrr.motionx.core.designsystem.theme.SpaceGrotesk
import ir.amiraligrr.motionx.core.model.MotionXProject
import ir.amiraligrr.motionx.core.model.Track
import ir.amiraligrr.motionx.core.model.TrackType
import kotlin.math.max

@Composable
fun EditorTimeline(
    project: MotionXProject,
    selectedClipId: String?,
    positionMs: Long,
    zoom: Float,
    trackNames: Map<TrackType, String>,
    clipFrames: Map<String, List<ImageBitmap>> = emptyMap(),
    onZoomChange: (Float) -> Unit,
    onSeek: (Long) -> Unit,
    onSelectClip: (String?) -> Unit,
    onMoveClip: (String, Long) -> Unit,
    onToggleHidden: (String, Boolean) -> Unit,
    onToggleMuted: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val tracks = remember(project.tracks) { buildTrackList(project) }
    val totalMs = max(10_000L, project.tracks.flatMap { it.clips }.maxOfOrNull { it.endMs } ?: 0L)
    val pxPerMs = 0.055f * zoom
    val trackHeight = 48.dp
    val rulerHeight = 22.dp
    // Canvas coordinates are physical pixels; convert the timeline length to dp so
    // the scroll viewport points at the real start of the content in both LTR and RTL.
    val width = (totalMs * pxPerMs / density.density).dp + 120.dp
    val height = rulerHeight + trackHeight * tracks.size
    val scroll = rememberScrollState()
    var draggingClipId by remember { mutableStateOf<String?>(null) }
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }

    val videoColor = MaterialTheme.colorScheme.primary
    val audioColor = MaterialTheme.colorScheme.secondary
    val textColor = MaterialTheme.colorScheme.tertiary
    val laneColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
    val playheadColor = MaterialTheme.colorScheme.secondary
    val rulerColor = MaterialTheme.colorScheme.onSurfaceVariant
    val selectedColor = MaterialTheme.colorScheme.onSurface

    val rulerPaint = remember(rulerColor, density) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = rulerColor.copy(alpha = 0.8f).toArgb()
            textSize = with(density) { 9.sp.toPx() }
        }
    }
    val clipPaint = remember(density) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = with(density) { 10.sp.toPx() }
            isFakeBoldText = true
        }
    }

    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.video_timeline),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.1.sp,
            )
            Spacer(Modifier.weight(1f))
            Text(
                Format.timecode(positionMs, project.canvas.fps),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontFamily = SpaceGrotesk,
            )
            Spacer(Modifier.width(10.dp))
            IconButton(
                onClick = { onZoomChange((zoom - 0.25f).coerceAtLeast(0.5f)) },
                modifier = Modifier.size(26.dp),
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                "${(zoom * 100).toInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(34.dp),
            )
            IconButton(
                onClick = { onZoomChange((zoom + 0.25f).coerceAtMost(6f)) },
                modifier = Modifier.size(26.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(modifier = Modifier.fillMaxWidth().height(height)) {
            Column(modifier = Modifier.width(76.dp).fillMaxHeight()) {
                Spacer(Modifier.height(rulerHeight))
                tracks.forEach { track ->
                    TrackHeader(
                        track = track,
                        label = trackNames[track.type] ?: trackName(track),
                        modifier = Modifier.height(trackHeight),
                        onToggleHidden = onToggleHidden,
                        onToggleMuted = onToggleMuted,
                    )
                }
            }
            // Time always flows left-to-right inside the timeline, even in RTL UI, so
            // the initial scroll position is the project start and clips are visible.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .horizontalScroll(scroll)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.3f)),
            ) {
                Canvas(
                    modifier = Modifier
                        .width(width)
                        .height(height)
                        .pointerInput(project.id, pxPerMs) {
                            detectTapGestures { offset ->
                                val time = (offset.x / pxPerMs).toLong().coerceAtLeast(0L)
                                val row = ((offset.y - rulerHeight.toPx()) / trackHeight.toPx()).toInt()
                                val track = tracks.getOrNull(row)
                                val clip = track?.clips?.firstOrNull { time in it.startMs until it.endMs }
                                if (clip != null) onSelectClip(clip.id) else onSelectClip(null)
                                onSeek(time.coerceAtMost(totalMs))
                            }
                        }
                        .pointerInput(project.id, pxPerMs) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { offset ->
                                    val time = (offset.x / pxPerMs).toLong()
                                    val row = ((offset.y - rulerHeight.toPx()) / trackHeight.toPx()).toInt()
                                    val clip = tracks.getOrNull(row)?.clips?.firstOrNull { time in it.startMs until it.endMs }
                                    if (clip != null) {
                                        draggingClipId = clip.id
                                        dragOffsetPx = 0f
                                        onSelectClip(clip.id)
                                    }
                                },
                                onDragEnd = {
                                    val id = draggingClipId
                                    val actual = id?.let { clipId -> project.tracks.flatMap { it.clips }.firstOrNull { it.id == clipId } }
                                    if (actual != null) {
                                        val newStart = (actual.startMs + dragOffsetPx / pxPerMs).toLong().coerceAtLeast(0L)
                                        onMoveClip(actual.id, newStart)
                                    }
                                    draggingClipId = null
                                    dragOffsetPx = 0f
                                },
                                onDragCancel = {
                                    draggingClipId = null
                                    dragOffsetPx = 0f
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragOffsetPx += dragAmount.x
                                },
                            )
                        },
                ) {
                    val laneTop = rulerHeight.toPx()
                    tracks.forEachIndexed { index, _ ->
                        if (index % 2 == 0) {
                            drawRect(
                                color = laneColor,
                                topLeft = Offset(0f, laneTop + index * trackHeight.toPx()),
                                size = Size(size.width, trackHeight.toPx()),
                            )
                        }
                        drawLine(
                            color = rulerColor.copy(alpha = 0.10f),
                            start = Offset(0f, laneTop + index * trackHeight.toPx()),
                            end = Offset(size.width, laneTop + index * trackHeight.toPx()),
                            strokeWidth = 1f,
                        )
                    }

                    val tickMs = when {
                        zoom >= 3.5f -> 500L
                        zoom >= 1.5f -> 1_000L
                        zoom >= 0.8f -> 2_000L
                        else -> 5_000L
                    }
                    var tick = 0L
                    while (tick <= totalMs) {
                        val x = tick * pxPerMs
                        drawLine(
                            color = rulerColor.copy(alpha = 0.24f),
                            start = Offset(x, 0f),
                            end = Offset(x, size.height),
                            strokeWidth = 1f,
                        )
                        drawContext.canvas.nativeCanvas.drawText(
                            Format.duration(tick),
                            x + 4f,
                            13.sp.toPx(),
                            rulerPaint,
                        )
                        tick += tickMs
                    }

                    tracks.forEachIndexed { trackIndex, track ->
                        val laneY = laneTop + trackIndex * trackHeight.toPx()
                        track.clips.forEach { clip ->
                            val isDragging = clip.id == draggingClipId
                            val offsetPx = if (isDragging) dragOffsetPx else 0f
                            val x = clip.startMs * pxPerMs + offsetPx
                            val w = max(3f, clip.durationMs * pxPerMs)
                            val clipColor = when (track.type) {
                                TrackType.VIDEO -> videoColor
                                TrackType.AUDIO -> audioColor
                                else -> textColor
                            }
                            val selected = clip.id == selectedClipId
                            val clipTop = laneY + 5.dp.toPx()
                            val clipHeight = trackHeight.toPx() - 10.dp.toPx()
                            drawRoundRect(
                                color = clipColor.copy(alpha = if (track.hidden) 0.2f else 0.7f),
                                topLeft = Offset(x + 1f, clipTop),
                                size = Size(w - 2f, clipHeight),
                                cornerRadius = CornerRadius(6.dp.toPx()),
                            )
                            val frames = clipFrames[clip.id]
                            if (!track.hidden && !frames.isNullOrEmpty() && w > 10f && clipHeight > 4f) {
                                val srcWidth = w - 2f
                                val sliceWidth = srcWidth / frames.size
                                val rounded = Path().apply {
                                    addRoundRect(
                                        RoundRect(
                                            left = x + 1f,
                                            top = clipTop,
                                            right = x + 1f + srcWidth,
                                            bottom = clipTop + clipHeight,
                                            topLeftCornerRadius = CornerRadius(6.dp.toPx()),
                                            topRightCornerRadius = CornerRadius(6.dp.toPx()),
                                            bottomRightCornerRadius = CornerRadius(6.dp.toPx()),
                                            bottomLeftCornerRadius = CornerRadius(6.dp.toPx()),
                                        )
                                    )
                                }
                                drawContext.canvas.save()
                                drawContext.canvas.clipPath(rounded)
                                frames.forEachIndexed { index, frame ->
                                    drawImage(
                                        image = frame,
                                        srcOffset = IntOffset.Zero,
                                        srcSize = IntSize(frame.width, frame.height),
                                        dstOffset = IntOffset((x + 1f + index * sliceWidth).toInt(), clipTop.toInt()),
                                        dstSize = IntSize(sliceWidth.toInt().coerceAtLeast(1), clipHeight.toInt().coerceAtLeast(1)),
                                    )
                                }
                                drawRect(
                                    color = Color.Black.copy(alpha = 0.22f),
                                    topLeft = Offset(x + 1f, clipTop),
                                    size = Size(srcWidth, clipHeight),
                                )
                                drawContext.canvas.restore()
                            }
                            // Readable label plate, independent of the thumbnail brightness.
                            val plateHeight = minOf(16.dp.toPx(), clipHeight)
                            drawRoundRect(
                                color = Color.Black.copy(alpha = 0.46f),
                                topLeft = Offset(x + 1f, clipTop + clipHeight - plateHeight),
                                size = Size(w - 2f, plateHeight),
                                cornerRadius = CornerRadius(0f),
                            )
                            if (selected) {
                                drawRoundRect(
                                    color = selectedColor,
                                    topLeft = Offset(x + 1f, laneY + 5.dp.toPx()),
                                    size = Size(w - 2f, trackHeight.toPx() - 10.dp.toPx()),
                                    cornerRadius = CornerRadius(6.dp.toPx()),
                                    style = Stroke(width = 1.5.dp.toPx()),
                                )
                            }
                            if (clip.effects.isNotEmpty()) {
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.85f),
                                    radius = 2.5.dp.toPx(),
                                    center = Offset(x + w - 7.dp.toPx(), laneY + 11.dp.toPx()),
                                )
                            }
                            val label = (clip.text?.text ?: clip.label).take(28).ifBlank { trackNames[track.type] ?: "" }
                            drawContext.canvas.save()
                            drawContext.canvas.clipRect(x + 4.dp.toPx(), laneY, x + w, laneY + trackHeight.toPx())
                            drawContext.canvas.nativeCanvas.drawText(
                                label,
                                x + 8.dp.toPx(),
                                laneY + trackHeight.toPx() / 2 + 3.sp.toPx(),
                                clipPaint,
                            )
                            drawContext.canvas.restore()
                        }
                    }

                    val playheadX = (positionMs.coerceIn(0L, totalMs)) * pxPerMs
                    drawLine(
                        color = playheadColor.copy(alpha = 0.16f),
                        start = Offset(playheadX, 0f),
                        end = Offset(playheadX, size.height),
                        strokeWidth = 6.dp.toPx(),
                    )
                    drawLine(
                        color = playheadColor,
                        start = Offset(playheadX, 0f),
                        end = Offset(playheadX, size.height),
                        strokeWidth = 1.4.dp.toPx(),
                    )
                    drawRoundRect(
                        color = playheadColor,
                        topLeft = Offset(playheadX - 4.dp.toPx(), 0f),
                        size = Size(8.dp.toPx(), 5.dp.toPx()),
                        cornerRadius = CornerRadius(2.dp.toPx()),
                    )
                }
            }
            }
        }
    }
}

@Composable
private fun TrackHeader(
    track: Track,
    label: String,
    modifier: Modifier = Modifier,
    onToggleHidden: (String, Boolean) -> Unit,
    onToggleMuted: (String, Boolean) -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val dotColor = when (track.type) {
                    TrackType.VIDEO -> MaterialTheme.colorScheme.primary
                    TrackType.AUDIO -> MaterialTheme.colorScheme.secondary
                    else -> MaterialTheme.colorScheme.tertiary
                }
                Box(modifier = Modifier.size(5.dp).background(dotColor, CircleShape))
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Row {
                if (track.type == TrackType.AUDIO) {
                    IconButton(onClick = { onToggleMuted(track.id, !track.muted) }, modifier = Modifier.size(22.dp)) {
                        Icon(
                            if (track.muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    IconButton(onClick = { onToggleHidden(track.id, !track.hidden) }, modifier = Modifier.size(22.dp)) {
                        Icon(
                            if (track.hidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Icon(
                    if (track.locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                    contentDescription = null,
                    modifier = Modifier.size(10.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (track.locked) 0.9f else 0.25f),
                )
            }
        }
    }
}

private fun buildTrackList(project: MotionXProject): List<Track> {
    val order = listOf(TrackType.VIDEO, TrackType.AUDIO, TrackType.TEXT)
    return order.mapNotNull { type -> project.tracks.firstOrNull { it.type == type } }
}

private fun trackName(track: Track): String = when (track.type) {
    TrackType.VIDEO -> "Video"
    TrackType.AUDIO -> "Audio"
    TrackType.TEXT -> "Text"
    TrackType.OVERLAY -> "Overlay"
    TrackType.ADJUSTMENT -> "Adjust"
}

private fun Color.toArgb(): Int = android.graphics.Color.argb(
    (alpha * 255).toInt().coerceIn(0, 255),
    (red * 255).toInt().coerceIn(0, 255),
    (green * 255).toInt().coerceIn(0, 255),
    (blue * 255).toInt().coerceIn(0, 255),
)
