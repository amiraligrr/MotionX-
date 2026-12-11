package ir.amiraligrr.motionx.feature.video

import android.graphics.Paint
import android.text.TextUtils
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.amiraligrr.motionx.core.common.Format
import ir.amiraligrr.motionx.core.model.MotionXProject
import ir.amiraligrr.motionx.core.model.TimelineClip
import ir.amiraligrr.motionx.core.model.Track
import ir.amiraligrr.motionx.core.model.TrackType
import kotlin.math.max
import kotlin.math.min

@Composable
fun EditorTimeline(
    project: MotionXProject,
    selectedClipId: String?,
    positionMs: Long,
    zoom: Float,
    onZoomChange: (Float) -> Unit,
    onSeek: (Long) -> Unit,
    onSelectClip: (String?) -> Unit,
    onMoveClip: (String, Long) -> Unit,
    onToggleHidden: (String, Boolean) -> Unit,
    onToggleMuted: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val tracks = remember(project) { buildTrackList(project) }
    val totalMs = max(10_000L, project.tracks.flatMap { it.clips }.maxOfOrNull { it.endMs } ?: 0L)
    val pxPerMs = 0.055f * zoom
    val trackHeight = 46.dp
    val rulerHeight = 20.dp
    val width = (totalMs * pxPerMs + 120f).toInt().dp
    val height = rulerHeight + trackHeight * tracks.size
    val scroll = rememberScrollState()
    var draggingClipId by remember { mutableStateOf<String?>(null) }
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }

    val videoColor = MaterialTheme.colorScheme.primary
    val audioColor = MaterialTheme.colorScheme.secondary
    val textColor = MaterialTheme.colorScheme.tertiary
    val surfaceColor = MaterialTheme.colorScheme.surface
    val laneColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f)
    val playheadColor = MaterialTheme.colorScheme.onSurface
    val rulerColor = MaterialTheme.colorScheme.onSurfaceVariant
    val selectedColor = MaterialTheme.colorScheme.onSurface

    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                "TIMELINE",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 1.2.sp,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "−",
                    modifier = Modifier
                        .padding(horizontal = 8.dp)
                        .size(20.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                androidx.compose.material3.Slider(
                    value = zoom,
                    onValueChange = onZoomChange,
                    valueRange = 0.5f..6f,
                    modifier = Modifier.width(120.dp).height(28.dp),
                )
                Text(
                    "+",
                    modifier = Modifier.padding(horizontal = 8.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth().height(height)) {
            Column(modifier = Modifier.width(68.dp).fillMaxHeight()) {
                Spacer(Modifier.height(rulerHeight))
                tracks.forEach { track ->
                    TrackHeader(
                        track = track,
                        modifier = Modifier.height(trackHeight),
                        onToggleHidden = onToggleHidden,
                        onToggleMuted = onToggleMuted,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .horizontalScroll(scroll)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.35f)),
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
                    val rulerTop = 0f
                    val laneTop = rulerHeight.toPx()
                    tracks.forEachIndexed { index, _ ->
                        if (index % 2 == 0) {
                            drawRect(
                                color = laneColor,
                                topLeft = Offset(0f, laneTop + index * trackHeight.toPx()),
                                size = Size(size.width, trackHeight.toPx()),
                            )
                        }
                    }

                    // Ruler ticks and labels.
                    val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = rulerColor.copy(alpha = 0.75f).toArgb()
                        textSize = 9.sp.toPx()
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
                            color = rulerColor.copy(alpha = 0.28f),
                            start = Offset(x, 0f),
                            end = Offset(x, size.height),
                            strokeWidth = 1f,
                        )
                        drawContext.canvas.nativeCanvas.drawText(
                            Format.duration(tick),
                            x + 4f,
                            13.sp.toPx(),
                            labelPaint,
                        )
                        tick += tickMs
                    }

                    // Clips.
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
                            drawRoundRect(
                                color = clipColor.copy(alpha = if (track.hidden) 0.22f else 0.72f),
                                topLeft = Offset(x + 1f, laneY + 5.dp.toPx()),
                                size = Size(w - 2f, trackHeight.toPx() - 10.dp.toPx()),
                                cornerRadius = CornerRadius(7.dp.toPx()),
                            )
                            if (selected) {
                                drawRoundRect(
                                    color = selectedColor,
                                    topLeft = Offset(x + 1f, laneY + 5.dp.toPx()),
                                    size = Size(w - 2f, trackHeight.toPx() - 10.dp.toPx()),
                                    cornerRadius = CornerRadius(7.dp.toPx()),
                                    style = Stroke(width = 2.dp.toPx()),
                                )
                            }
                            // Effect indicator.
                            if (clip.effects.isNotEmpty()) {
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.9f),
                                    radius = 3.dp.toPx(),
                                    center = Offset(x + w - 8.dp.toPx(), laneY + 12.dp.toPx()),
                                )
                            }
                            val clipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = android.graphics.Color.WHITE
                                textSize = 10.sp.toPx()
                                isFakeBoldText = true
                            }
                            val label = clip.text?.text?.take(40)
                                ?: clip.label.take(40)
                                .ifBlank { trackName(track) }
                            drawContext.canvas.save()
                            drawContext.canvas.clipRect(x + 5.dp.toPx(), laneY, x + w, laneY + trackHeight.toPx())
                            drawContext.canvas.nativeCanvas.drawText(
                                TextUtils.ellipsize(label, android.text.TextPaint(clipPaint), w - 12.dp.toPx(), TextUtils.TruncateAt.END).toString(),
                                x + 8.dp.toPx(),
                                laneY + trackHeight.toPx() / 2 + 3.sp.toPx(),
                                clipPaint,
                            )
                            drawContext.canvas.restore()
                        }
                    }

                    // Playhead.
                    val playheadX = (positionMs.coerceIn(0L, totalMs)) * pxPerMs
                    drawLine(
                        color = playheadColor,
                        start = Offset(playheadX, 0f),
                        end = Offset(playheadX, size.height),
                        strokeWidth = 1.6.dp.toPx(),
                    )
                    drawCircle(
                        color = playheadColor,
                        radius = 4.dp.toPx(),
                        center = Offset(playheadX, 2.dp.toPx()),
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackHeader(
    track: Track,
    modifier: Modifier = Modifier,
    onToggleHidden: (String, Boolean) -> Unit,
    onToggleMuted: (String, Boolean) -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                trackName(track),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Row {
                if (track.type == TrackType.AUDIO) {
                    IconButton(onClick = { onToggleMuted(track.id, !track.muted) }, modifier = Modifier.size(22.dp)) {
                        Icon(
                            if (track.muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    IconButton(onClick = { onToggleHidden(track.id, !track.hidden) }, modifier = Modifier.size(22.dp)) {
                        Icon(
                            if (track.hidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Icon(
                    if (track.locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                    contentDescription = null,
                    modifier = Modifier.size(11.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (track.locked) 0.9f else 0.3f),
                )
            }
        }
    }
}

private fun buildTrackList(project: MotionXProject): List<Track> {
    val order = listOf(TrackType.VIDEO, TrackType.AUDIO, TrackType.TEXT)
    return order.mapNotNull { type -> project.tracks.firstOrNull { it.type == type && it.clips.isNotEmpty() } }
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
