package ir.amiraligrr.motionx.feature.video

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.amiraligrr.motionx.core.model.MotionXProject
import ir.amiraligrr.motionx.core.model.TextAlignment
import ir.amiraligrr.motionx.core.model.TextAnimation
import ir.amiraligrr.motionx.core.model.TextSpec
import ir.amiraligrr.motionx.core.model.TimelineClip
import ir.amiraligrr.motionx.core.model.TimelineEngine
import kotlinx.coroutines.delay
import kotlin.math.max
import kotlin.math.min

/**
 * Direct-manipulation text layer drawn above the video preview. The export burns the
 * same TextSpec into the render; the preview excludes burned-in text from the Media3
 * composition so dragging/pinching is immediate and never renders twice.
 */
@Composable
fun CanvasTextLayers(
    project: MotionXProject,
    positionMs: Long,
    selectedClipId: String?,
    onSelectClip: (String) -> Unit,
    onUpdateText: (String, TextSpec) -> Unit,
    onEditText: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val active = TimelineEngine.textClips(project).filter { positionMs in it.startMs..it.endMs }
    if (active.isEmpty()) return
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        active.forEach { clip ->
            val spec = clip.text ?: return@forEach
            EditableTextLayer(
                clip = clip,
                spec = spec,
                positionMs = positionMs,
                widthPx = widthPx,
                heightPx = heightPx,
                selected = clip.id == selectedClipId,
                onSelect = { onSelectClip(clip.id) },
                onUpdateText = { updated -> onUpdateText(clip.id, updated) },
                onEditRequested = { onEditText(clip.id) },
            )
        }
    }
}

@Composable
private fun EditableTextLayer(
    clip: TimelineClip,
    spec: TextSpec,
    positionMs: Long,
    widthPx: Float,
    heightPx: Float,
    selected: Boolean,
    onSelect: () -> Unit,
    onUpdateText: (TextSpec) -> Unit,
    onEditRequested: () -> Unit,
) {
    if (widthPx <= 0f || heightPx <= 0f) return
    val density = LocalDensity.current
    var drag by remember(clip.id) { mutableStateOf(Offset.Zero) }
    var pinch by remember(clip.id) { mutableFloatStateOf(1f) }

    val progress = if (spec.animation == TextAnimation.NONE) 1f else {
        ((positionMs - clip.startMs).toFloat() / max(1f, spec.animationDurationMs.toFloat())).coerceIn(0f, 1f)
    }
    val eased = 1f - (1f - progress) * (1f - progress)
    val animationAlpha = if (spec.animation == TextAnimation.FADE) eased else 1f
    val animationScale = if (spec.animation == TextAnimation.POP) 0.9f + 0.1f * eased else 1f
    val animationY = if (spec.animation == TextAnimation.SLIDE_UP) (1f - eased) * 0.05f * heightPx else 0f
    val visibleText = if (spec.animation == TextAnimation.TYPEWRITER) {
        spec.text.substring(0, (spec.text.length * progress).toInt().coerceIn(0, spec.text.length))
    } else spec.text

    val baseFontPx = spec.fontSize * widthPx / 1080f
    val fontSize = (baseFontPx / density.density / density.fontScale).coerceAtLeast(6f).sp
    val color = parseColor(spec.color, Color.White)
    val background = parseColor(spec.backgroundColor, Color.Transparent)
    val outline = parseColor(spec.outlineColor, Color.Transparent)
    val alignment = when (spec.alignment) {
        TextAlignment.LEFT -> TextAlign.Start
        TextAlignment.CENTER -> TextAlign.Center
        TextAlignment.RIGHT -> TextAlign.End
    }
    val baseStyle = TextStyle(
        color = color,
        fontSize = fontSize,
        fontFamily = FontFamily.SansSerif,
        fontWeight = if (spec.bold) FontWeight.Bold else FontWeight.Normal,
        fontStyle = if (spec.italic) FontStyle.Italic else FontStyle.Normal,
        textAlign = alignment,
        textDirection = TextDirection.Content,
        shadow = if (spec.shadow && spec.animation != TextAnimation.NONE) {
            Shadow(Color.Black.copy(alpha = 0.7f), Offset(0f, baseFontPx * 0.06f), baseFontPx * 0.12f)
        } else null,
    )
    val strokeStyle = baseStyle.copy(
        drawStyle = Stroke(width = max(1f, spec.outlineWidth * widthPx / 1080f)),
        color = outline,
    )

    LaunchedEffect(drag, pinch, selected, spec) {
        if (!selected) {
            drag = Offset.Zero
            pinch = 1f
            return@LaunchedEffect
        }
        if (drag == Offset.Zero && pinch == 1f) return@LaunchedEffect
        delay(320)
        val nextX = (spec.positionX + (drag.x / widthPx) * 2f).coerceIn(-1.2f, 1.2f)
        val nextY = (spec.positionY - (drag.y / heightPx) * 2f).coerceIn(-1.2f, 1.2f)
        val nextSize = (spec.fontSize * pinch).coerceIn(12f, 400f)
        onUpdateText(spec.copy(positionX = nextX, positionY = nextY, fontSize = nextSize))
        drag = Offset.Zero
        pinch = 1f
    }

    Box(
        modifier = Modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .graphicsLayer {
                    translationX = spec.positionX * 0.5f * widthPx + drag.x
                    translationY = -spec.positionY * 0.5f * heightPx + drag.y + animationY
                    scaleX = animationScale * pinch
                    scaleY = animationScale * pinch
                    alpha = animationAlpha
                    transformOrigin = TransformOrigin.Center
                }
                .then(
                    if (selected) {
                        Modifier
                            .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(5.dp))
                            .padding(3.dp)
                    } else Modifier
                )
                .pointerInput(clip.id) {
                    detectTapGestures(
                        onTap = { onSelect() },
                        onDoubleTap = { onEditRequested() },
                    )
                }
                .pointerInput(clip.id, selected) {
                    if (selected) {
                        detectTransformGestures(
                            panZoomLock = false,
                        ) { _, pan, zoom, _ ->
                            drag += pan
                            pinch = (pinch * zoom).coerceIn(0.35f, 6f)
                        }
                    }
                },
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = with(density) { (widthPx * 0.84f).toDp() })
                    .then(
                        if (background.alpha > 0.01f) {
                            Modifier.background(background, RoundedCornerShape(6.dp)).padding(
                                horizontal = with(density) { (baseFontPx * 0.22f).toDp() },
                                vertical = with(density) { (baseFontPx * 0.1f).toDp() },
                            )
                        } else Modifier
                    ),
            ) {
                if (visibleText.isNotEmpty()) {
                    if (outline.alpha > 0.01f && spec.outlineWidth > 0f) {
                        Text(
                            text = visibleText,
                            style = strokeStyle,
                        )
                    }
                    Text(
                        text = visibleText,
                        style = baseStyle,
                    )
                }
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 5.dp, y = 5.dp)
                        .size(16.dp)
                        .background(MaterialTheme.colorScheme.background, CircleShape)
                        .padding(2.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                        .pointerInput(clip.id) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                pinch = (pinch * (1f + (dragAmount.x + dragAmount.y) / 180f))
                                    .coerceIn(0.35f, 6f)
                            }
                        }
                )
            }
        }
    }
}

private fun parseColor(hex: String, fallback: Color): Color = runCatching {
    Color(AndroidColor.parseColor(hex))
}.getOrDefault(fallback)
