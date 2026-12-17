package ir.amiraligrr.motionx.feature.three

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.amiraligrr.motionx.core.model.Effect3DCatalog
import ir.amiraligrr.motionx.core.model.Interpolation
import ir.amiraligrr.motionx.core.model.Keyframe
import ir.amiraligrr.motionx.core.model.KeyframeEngine
import ir.amiraligrr.motionx.core.model.Light3DType
import ir.amiraligrr.motionx.core.model.MaterialChannels
import ir.amiraligrr.motionx.core.model.Object3DType
import ir.amiraligrr.motionx.core.model.Scene3DDocument
import ir.amiraligrr.motionx.core.model.Scene3DEngine
import ir.amiraligrr.motionx.core.model.SceneObject3D
import ir.amiraligrr.motionx.core.model.TransformChannels
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private data class TimelineRow(
    val heightDp: Float,
    val label: String,
    val objectId: String? = null,
    val target: KeyframeTarget? = null,
    val keyTimes: List<Long> = emptyList(),
    val isObjectRow: Boolean = false,
    val selectedObject: Boolean = false,
)

private fun transformChannelLabel(channel: String): String = when (channel) {
    TransformChannels.POS_X -> "Position X"
    TransformChannels.POS_Y -> "Position Y"
    TransformChannels.POS_Z -> "Position Z"
    TransformChannels.ROT_X -> "Rotation X"
    TransformChannels.ROT_Y -> "Rotation Y"
    TransformChannels.ROT_Z -> "Rotation Z"
    TransformChannels.SCALE_X -> "Scale X"
    TransformChannels.SCALE_Y -> "Scale Y"
    TransformChannels.SCALE_Z -> "Scale Z"
    TransformChannels.LIGHT_INTENSITY -> "Light Intensity"
    TransformChannels.CAMERA_FOV -> "Camera FOV"
    TransformChannels.TEXT_SIZE -> "Text Size"
    TransformChannels.OPACITY -> "Opacity"
    else -> channel
}

private fun materialChannelLabel(channel: String): String = when (channel) {
    MaterialChannels.METALLIC -> "Metallic"
    MaterialChannels.ROUGHNESS -> "Roughness"
    MaterialChannels.EMISSION -> "Emission"
    MaterialChannels.OPACITY -> "Opacity"
    else -> channel
}

private fun buildTimelineRows(state: ThreeEditorUiState): List<TimelineRow> {
    val rows = mutableListOf<TimelineRow>()
    val selectedId = state.primaryObjectId
    val durationMs = state.scene.durationMs
    state.scene.objects.reversed().forEach { obj ->
        val aggregated = (
            obj.animation.values.flatten() +
                obj.effects.flatMap { fx -> fx.keyframes.values.flatten() }
            ).map { it.timeMs }.filter { it in 0..durationMs }.distinct().sorted()
        val glyph = when (obj.type) {
            Object3DType.PRIMITIVE -> "◈"
            Object3DType.TEXT -> "T"
            Object3DType.MODEL -> "⬢"
            Object3DType.LIGHT -> "☀"
            Object3DType.CAMERA -> "▣"
            Object3DType.GROUP -> "▤"
            Object3DType.EMPTY -> "○"
        }
        rows += TimelineRow(
            heightDp = 30f,
            label = "$glyph ${obj.name}",
            objectId = obj.id,
            keyTimes = aggregated,
            isObjectRow = true,
            selectedObject = obj.id == selectedId,
        )
        if (obj.id == selectedId) {
            fun addChannel(label: String, target: KeyframeTarget, keys: List<Keyframe>) {
                if (keys.isEmpty() && state.curveTarget != target) return
                rows += TimelineRow(
                    heightDp = 26f,
                    label = "   $label",
                    objectId = obj.id,
                    target = target,
                    keyTimes = keys.map { it.timeMs }.distinct().sorted(),
                )
            }
            channelsForObject(obj).forEach { channel ->
                addChannel(
                    transformChannelLabel(channel),
                    KeyframeTarget(KeyframeTargetKind.TRANSFORM, channel, objectId = obj.id),
                    obj.animation[channel].orEmpty(),
                )
            }
            obj.effects.forEach { fx ->
                val def = Effect3DCatalog.definition(fx.typeId)
                val fxName = fx.label.ifBlank { def?.name ?: fx.typeId }
                fx.keyframes.forEach { (paramKey, keys) ->
                    val paramLabel = def?.params?.firstOrNull { it.key == paramKey }?.label ?: paramKey
                    addChannel(
                        "$fxName · $paramLabel",
                        KeyframeTarget(KeyframeTargetKind.EFFECT, paramKey, objectId = obj.id, effectId = fx.id),
                        keys,
                    )
                }
            }
        }
    }
    val selectedMaterial = state.scene.materials.firstOrNull { it.id == state.selectedMaterialId }
    if (selectedMaterial != null) {
        selectedMaterial.tracks.forEach { (channel, keys) ->
            if (keys.isNotEmpty() || state.curveTarget == KeyframeTarget(KeyframeTargetKind.MATERIAL, channel, materialId = selectedMaterial.id)) {
                rows += TimelineRow(
                    heightDp = 26f,
                    label = "   ◐ ${selectedMaterial.name} · ${materialChannelLabel(channel)}",
                    target = KeyframeTarget(KeyframeTargetKind.MATERIAL, channel, materialId = selectedMaterial.id),
                    keyTimes = keys.map { it.timeMs }.distinct().sorted(),
                )
            }
        }
    }
    return rows
}

private fun channelsForObject(obj: SceneObject3D): List<String> {
    val list = mutableListOf<String>()
    list += TransformChannels.transformChannels
    when (obj.type) {
        Object3DType.LIGHT -> list += TransformChannels.LIGHT_INTENSITY
        Object3DType.CAMERA -> list += TransformChannels.CAMERA_FOV
        Object3DType.TEXT -> list += TransformChannels.TEXT_SIZE
        else -> Unit
    }
    return list
}

private fun describeTarget(state: ThreeEditorUiState, target: KeyframeTarget): String = when (target.kind) {
    KeyframeTargetKind.TRANSFORM -> {
        val obj = state.scene.objects.firstOrNull { it.id == target.objectId }
        "${obj?.name ?: "Object"} · ${transformChannelLabel(target.param)}"
    }
    KeyframeTargetKind.MATERIAL -> {
        val mat = state.scene.materials.firstOrNull { it.id == target.materialId }
        "${mat?.name ?: "Material"} · ${materialChannelLabel(target.param)}"
    }
    KeyframeTargetKind.EFFECT -> {
        val obj = state.scene.objects.firstOrNull { it.id == target.objectId }
        val fx = obj?.effects?.firstOrNull { it.id == target.effectId }
        val def = fx?.let { Effect3DCatalog.definition(it.typeId) }
        val fxName = fx?.label?.ifBlank { null } ?: def?.name ?: "Effect"
        val paramLabel = def?.params?.firstOrNull { it.key == target.param }?.label ?: target.param
        "${obj?.name ?: "Object"} · $fxName · $paramLabel"
    }
}

@Composable
fun TimelinePanel(
    state: ThreeEditorUiState,
    vm: ThreeEditorViewModel,
    modifier: Modifier = Modifier,
) {
    val scene = state.scene
    val playhead = state.playheadMs
    val duration = scene.durationMs.coerceAtLeast(1L)
    var zoom by remember { mutableStateOf(1f) }
    val rows = remember(scene, state.selectedIds, state.curveTarget, state.selectedMaterialId) { buildTimelineRows(state) }
    val density = LocalDensity.current
    val rulerTextPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(150, 162, 186)
            textSize = 22f
        }
    }
    val themePrimary = MaterialTheme.colorScheme.primary
    val themeSecondary = MaterialTheme.colorScheme.secondary

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Transport controls.
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MiniActionButton("⏮", onClick = { vm.stepFrame(-1) })
            MiniActionButton(if (state.playing) "⏸ Pause" else "▶ Play", active = state.playing, onClick = vm::togglePlay)
            MiniActionButton("⏭", onClick = { vm.stepFrame(1) })
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "${formatTimecode(playhead)} / ${formatTimecode(scene.durationMs)}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "${scene.fps} fps · frame ${(playhead * scene.fps / 1000L)} / ${(scene.durationMs * scene.fps / 1000L).coerceAtLeast(1)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Zoom", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Slider(
                value = zoom,
                onValueChange = { zoom = it },
                valueRange = 0.5f..3f,
                modifier = Modifier.weight(1f).height(28.dp),
            )
            Text("${(zoom * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }

        val totalHeight = (22f + rows.sumOf { it.heightDp.toDouble() }).dp
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(totalHeight)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surface),
        ) {
            val labelWidth = 112.dp
            val available = (maxWidth - labelWidth).coerceAtLeast(120.dp)
            val contentWidth = maxOf(available, ((duration / 1000f) * 70f * zoom).dp)
            Row(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .width(labelWidth)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)),
                ) {
                    Box(modifier = Modifier.height(22.dp).fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                        Text(
                            "Timeline",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp),
                        )
                    }
                    rows.forEach { row ->
                        val isTarget = row.target != null && row.target == state.curveTarget
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(row.heightDp.dp)
                                .background(
                                    when {
                                        isTarget -> MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                        row.selectedObject -> MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                                        else -> Color.Transparent
                                    },
                                )
                                .clickable {
                                    if (row.target != null) {
                                        vm.selectCurveTarget(row.target)
                                        if (row.objectId != null) vm.selectObject(row.objectId)
                                    } else if (row.objectId != null) {
                                        vm.selectObject(row.objectId)
                                    }
                                }
                                .padding(horizontal = 6.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Text(
                                row.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    isTarget -> MaterialTheme.colorScheme.primary
                                    row.selectedObject -> MaterialTheme.colorScheme.onSurface
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                fontWeight = if (isTarget || row.selectedObject) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Box(modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
                    Canvas(
                        modifier = Modifier
                            .width(contentWidth)
                            .height(totalHeight)
                            .pointerInput(rows, duration) {
                                detectTapGestures { pos ->
                                    val widthPx = size.width.coerceAtLeast(1).toFloat()
                                    val pxPerDp = density.density
                                    var y = 22f * pxPerDp
                                    var rowHit: TimelineRow? = null
                                    for (row in rows) {
                                        val h = row.heightDp * pxPerDp
                                        if (pos.y >= y && pos.y < y + h) {
                                            rowHit = row
                                            break
                                        }
                                        y += h
                                    }
                                    val time = ((pos.x / widthPx).coerceIn(0f, 1f) * duration).roundToLong()
                                    if (rowHit != null && pos.y >= 22f * pxPerDp) {
                                        val diamondHit = rowHit.keyTimes.firstOrNull { keyTime ->
                                            abs(keyTime - time) <= maxOf(60L, (duration.toFloat() * 0.035f).toLong())
                                        }
                                        if (diamondHit != null && rowHit.target != null) {
                                            vm.selectObject(rowHit.objectId)
                                            vm.selectCurveTarget(rowHit.target)
                                            vm.selectKeyframe(diamondHit)
                                            vm.seekTo(diamondHit)
                                        } else if (rowHit.isObjectRow && rowHit.objectId != null) {
                                            vm.selectObject(rowHit.objectId)
                                            vm.seekTo(time)
                                        } else if (rowHit.target != null) {
                                            vm.selectObject(rowHit.objectId)
                                            vm.selectCurveTarget(rowHit.target)
                                            vm.seekTo(time)
                                        } else {
                                            vm.seekTo(time)
                                        }
                                    } else {
                                        vm.seekTo(time)
                                    }
                                }
                            }
                            .pointerInput(duration) {
                                detectDragGestures { change, _ ->
                                    val widthPx = size.width.coerceAtLeast(1).toFloat()
                                    val time = ((change.position.x / widthPx).coerceIn(0f, 1f) * duration).roundToLong()
                                    vm.seekTo(time)
                                    change.consume()
                                }
                            },
                    ) {
                        val w = size.width
                        val h = size.height
                        val pxPerDp = density.density
                        val rulerH = 22f * pxPerDp
                        val durationSec = duration / 1000f
                        val pxPerSec = w / durationSec.coerceAtLeast(0.001f)

                        // Row backgrounds.
                        var y = rulerH
                        rows.forEachIndexed { index, row ->
                            val rh = row.heightDp * pxPerDp
                            val isTarget = row.target != null && row.target == state.curveTarget
                            if (isTarget) {
                                drawRect(themePrimary.copy(alpha = 0.10f), Offset(0f, y), androidx.compose.ui.geometry.Size(w, rh))
                            } else if (row.selectedObject) {
                                drawRect(themePrimary.copy(alpha = 0.05f), Offset(0f, y), androidx.compose.ui.geometry.Size(w, rh))
                            } else if (index % 2 == 1) {
                                drawRect(Color.White.copy(alpha = 0.025f), Offset(0f, y), androidx.compose.ui.geometry.Size(w, rh))
                            }
                            drawLine(Color.White.copy(alpha = 0.05f), Offset(0f, y + rh), Offset(w, y + rh), strokeWidth = 1f)
                            y += rh
                        }

                        // Time grid & ruler labels.
                        val stepSec = listOf(0.25f, 0.5f, 1f, 2f, 5f, 10f, 30f).firstOrNull { it * pxPerSec >= 56f * pxPerDp } ?: 60f
                        var t = 0f
                        while (t <= durationSec + 0.001f) {
                            val x = t * pxPerSec
                            drawLine(Color.White.copy(alpha = 0.08f), Offset(x, rulerH), Offset(x, h), strokeWidth = 1f)
                            drawLine(Color.White.copy(alpha = 0.35f), Offset(x, rulerH - 6f * pxPerDp), Offset(x, rulerH), strokeWidth = 1.5f)
                            rulerTextPaint.textSize = 9f * pxPerDp
                            drawContext.canvas.nativeCanvas.drawText(
                                "${"%.2f".format(t).trimEnd('0').trimEnd('.')}s",
                                x + 3f * pxPerDp, rulerH - 7f * pxPerDp, rulerTextPaint,
                            )
                            t += stepSec
                        }
                        drawLine(Color.White.copy(alpha = 0.12f), Offset(0f, rulerH), Offset(w, rulerH), strokeWidth = 1f)

                        // Keyframe diamonds.
                        var rowY = rulerH
                        rows.forEach { row ->
                            val rh = row.heightDp * pxPerDp
                            val cy = rowY + rh / 2f
                            val isTarget = row.target != null && row.target == state.curveTarget
                            row.keyTimes.forEach { keyTime ->
                                val x = (keyTime.toFloat() / duration) * w
                                val selected = isTarget && state.selectedKeyframeMs == keyTime
                                val color = when {
                                    selected -> Color(0xFFFFD166)
                                    isTarget -> themePrimary
                                    else -> Color(0xFFB9C4DA)
                                }
                                val r = (if (row.isObjectRow) 4.5f else 4f) * pxPerDp
                                val path = Path().apply {
                                    moveTo(x, cy - r); lineTo(x + r, cy); lineTo(x, cy + r); lineTo(x - r, cy); close()
                                }
                                drawPath(path, color)
                                if (selected) {
                                    drawPath(path, Color.White, style = Stroke(1.5f * pxPerDp))
                                }
                            }
                            rowY += rh
                        }

                        // Playhead.
                        val px = (playhead.toFloat() / duration).coerceIn(0f, 1f) * w
                        drawLine(Color(0xFF22D3EE), Offset(px, 0f), Offset(px, h), strokeWidth = 1.6f * pxPerDp)
                        val hw = 5f * pxPerDp
                        val head = Path().apply {
                            moveTo(px - hw, 0f); lineTo(px + hw, 0f); lineTo(px + hw, 8f * pxPerDp); lineTo(px, 13f * pxPerDp); lineTo(px - hw, 8f * pxPerDp); close()
                        }
                        drawPath(head, Color(0xFF22D3EE))
                    }
                }
            }
        }

        Text(
            "Drag on the timeline to scrub. Tap diamonds to select a keyframe parameter, tap object rows to select layers. Channels appear for the selected layer; material tracks appear for the selected material.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        CurveEditor(state, vm)
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun CurveEditor(state: ThreeEditorUiState, vm: ThreeEditorViewModel) {
    val target = state.curveTarget
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Curve Editor", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        if (target == null) {
            Text(
                "Select a parameter diamond (in Transform, Material, Effects, or the timeline) to view and edit its animation curve.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Column
        }
        val keys = vm.keyframesFor(state.scene, target)
        val selectedTime = state.selectedKeyframeMs
        val selectedKey = keys.firstOrNull { it.timeMs == selectedTime }
        val duration = state.scene.durationMs.coerceAtLeast(1L)
        val density = LocalDensity.current
        val themePrimary = MaterialTheme.colorScheme.primary
        val themeSecondary = MaterialTheme.colorScheme.secondary

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                describeTarget(state, target),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            MiniActionButton(
                if (keys.any { it.timeMs == state.playheadMs }) "◆ Remove @ playhead" else "◇ Add @ playhead",
                onClick = { vm.toggleCurveKeyframe(target) },
            )
        }

        if (keys.isEmpty()) {
            Text(
                "No keyframes for this parameter. Add one at the playhead, then move the playhead and change the value to create a second keyframe — or use the diamond buttons in the parameter panels.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Column
        }

        // Local drag preview state.
        var dragOldTime by remember(target) { mutableStateOf<Long?>(null) }
        var dragNewTime by remember(target) { mutableStateOf<Long?>(null) }
        var dragNewValue by remember(target) { mutableStateOf<Float?>(null) }
        val values = keys.map { it.value }
        var minValue = values.minOrNull() ?: 0f
        var maxValue = values.maxOrNull() ?: 1f
        if (abs(maxValue - minValue) < 1e-4f) {
            minValue -= 0.5f; maxValue += 0.5f
        } else {
            val pad = (maxValue - minValue) * 0.12f
            minValue -= pad; maxValue += pad
        }
        val sampledKeys = keys.map { key ->
            if (key.timeMs == dragOldTime && dragNewTime != null && dragNewValue != null) {
                key.copy(timeMs = dragNewTime!!, value = dragNewValue!!)
            } else key
        }.sortedBy { it.timeMs }
        val samples = remember(sampledKeys, duration) {
            FloatArray(80) { index ->
                val t = duration * index / 79f
                KeyframeEngine.evaluate(sampledKeys, t.roundToLong(), sampledKeys.firstOrNull()?.value ?: 0f)
            }
        }
        val labelPaint = remember {
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.rgb(150, 162, 186)
                textSize = 24f
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surface),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(target, keys, duration, state.playheadMs) {
                        detectTapGestures { pos ->
                            val left = 40.dp.toPx(); val right = 8.dp.toPx()
                            val graphW = size.width - left - right
                            if (graphW <= 0f) return@detectTapGestures
                            val pxPerMs = graphW / duration
                            val nearest = keys.minByOrNull { abs((it.timeMs * pxPerMs + left) - pos.x) }
                            if (nearest != null && abs((nearest.timeMs * pxPerMs + left) - pos.x) <= 20.dp.toPx()) {
                                vm.selectKeyframe(nearest.timeMs)
                            }
                        }
                    }
                    .pointerInput(target, keys, duration, minValue, maxValue) {
                        val left = 40.dp.toPx(); val right = 8.dp.toPx(); val top = 10.dp.toPx(); val bottom = 18.dp.toPx()
                        detectDragGestures(
                            onDragStart = { pos ->
                                val graphW = size.width - left - right
                                if (graphW <= 0f) return@detectDragGestures
                                val nearest = keys.minByOrNull { abs((it.timeMs.toFloat() / duration * graphW + left) - pos.x) }
                                if (nearest != null && abs((nearest.timeMs.toFloat() / duration * graphW + left) - pos.x) <= 26.dp.toPx()) {
                                    dragOldTime = nearest.timeMs
                                    dragNewTime = nearest.timeMs
                                    dragNewValue = nearest.value
                                    vm.selectKeyframe(nearest.timeMs)
                                }
                            },
                            onDrag = { change, _ ->
                                val old = dragOldTime ?: return@detectDragGestures
                                val graphW = size.width - left - right
                                val graphH = size.height - top - bottom
                                if (graphW <= 0f || graphH <= 0f) return@detectDragGestures
                                change.consume()
                                val t = (((change.position.x - left) / graphW).coerceIn(0f, 1f) * duration).roundToLong()
                                val v = minValue + ((1f - ((change.position.y - top) / graphH).coerceIn(0f, 1f)) * (maxValue - minValue))
                                dragNewTime = t
                                dragNewValue = v
                            },
                            onDragEnd = {
                                val old = dragOldTime
                                val newTime = dragNewTime
                                val newValue = dragNewValue
                                if (old != null && newTime != null && newValue != null) {
                                    val moving = keys.firstOrNull { it.timeMs == old }
                                    if (moving != null) {
                                        vm.updateCurveKeyframe(
                                            target, old, newTime, newValue, moving.interpolation, moving.bezier,
                                        )
                                    }
                                }
                                dragOldTime = null; dragNewTime = null; dragNewValue = null
                            },
                            onDragCancel = {
                                dragOldTime = null; dragNewTime = null; dragNewValue = null
                            },
                        )
                    },
            ) {
                val left = 40.dp.toPx(); val right = 8.dp.toPx(); val top = 10.dp.toPx(); val bottom = 18.dp.toPx()
                val graphW = (size.width - left - right).coerceAtLeast(1f)
                val graphH = (size.height - top - bottom).coerceAtLeast(1f)
                fun xFor(t: Long) = left + (t.toFloat() / duration).coerceIn(0f, 1f) * graphW
                fun yFor(v: Float) = top + (1f - ((v - minValue) / (maxValue - minValue)).coerceIn(0f, 1f)) * graphH

                // Grid.
                for (i in 0..3) {
                    val y = top + graphH * i / 3f
                    drawLine(Color.White.copy(alpha = 0.07f), Offset(left, y), Offset(left + graphW, y), strokeWidth = 1f)
                }
                for (i in 0..4) {
                    val x = left + graphW * i / 4f
                    drawLine(Color.White.copy(alpha = 0.05f), Offset(x, top), Offset(x, top + graphH), strokeWidth = 1f)
                }
                labelPaint.textSize = 9f * density.density
                drawContext.canvas.nativeCanvas.drawText(
                    "%.2f".format(maxValue), 2f, top + 8f * density.density, labelPaint,
                )
                drawContext.canvas.nativeCanvas.drawText(
                    "%.2f".format(minValue), 2f, top + graphH, labelPaint,
                )

                // Sampled curve.
                val path = Path()
                samples.forEachIndexed { i, v ->
                    val x = left + graphW * i / (samples.size - 1).coerceAtLeast(1)
                    val y = yFor(v)
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path, themePrimary, style = Stroke(width = 2f * density.density, cap = StrokeCap.Round))
                val fillPath = Path().apply {
                    addPath(path)
                    lineTo(left + graphW, top + graphH)
                    lineTo(left, top + graphH)
                    close()
                }
                drawPath(fillPath, themePrimary.copy(alpha = 0.10f))

                // Playhead.
                val phX = xFor(state.playheadMs)
                drawLine(Color(0xFF22D3EE), Offset(phX, top), Offset(phX, top + graphH), strokeWidth = 1.2f * density.density)

                // Keyframes.
                sampledKeys.forEach { key ->
                    val x = xFor(key.timeMs)
                    val y = yFor(key.value)
                    val r = 5f * density.density
                    val selected = selectedTime == key.timeMs
                    val c = if (selected) Color(0xFFFFD166) else themeSecondary
                    val diamond = Path().apply {
                        moveTo(x, y - r); lineTo(x + r, y); lineTo(x, y + r); lineTo(x - r, y); close()
                    }
                    drawPath(diamond, c)
                    if (selected) drawPath(diamond, Color.White, style = Stroke(1.6f * density.density))
                }
            }
        }

        if (selectedKey != null) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Time (s)", style = MaterialTheme.typography.labelSmall)
                CompactNumberField(
                    value = (selectedKey.timeMs / 1000f),
                    decimals = 2,
                    onValueChange = { seconds ->
                        val newTime = (seconds * 1000f).roundToLong().coerceIn(0L, duration)
                        vm.updateCurveKeyframe(target, selectedKey.timeMs, newTime, selectedKey.value, selectedKey.interpolation, selectedKey.bezier)
                    },
                )
                Text("Value", style = MaterialTheme.typography.labelSmall)
                CompactNumberField(
                    value = selectedKey.value,
                    decimals = 3,
                    onValueChange = { newValue ->
                        vm.updateCurveKeyframe(target, selectedKey.timeMs, selectedKey.timeMs, newValue, selectedKey.interpolation, selectedKey.bezier)
                    },
                )
                MiniActionButton("Delete Key", onClick = { vm.removeCurveKeyframe(target, selectedKey.timeMs) })
            }

            Text("Interpolation", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    Interpolation.LINEAR to "Linear",
                    Interpolation.EASE_IN to "Ease In",
                    Interpolation.EASE_OUT to "Ease Out",
                    Interpolation.EASE_IN_OUT to "Ease In-Out",
                    Interpolation.STEP to "Hold / Step",
                    Interpolation.CUBIC_BEZIER to "Custom Bézier",
                ).forEach { (interpolation, label) ->
                    MiniActionButton(
                        text = label,
                        active = selectedKey.interpolation == interpolation,
                        onClick = {
                            val bezier = if (interpolation == Interpolation.CUBIC_BEZIER) {
                                selectedKey.bezier ?: listOf(0.42f, 0f, 0.58f, 1f)
                            } else null
                            vm.updateCurveKeyframe(target, selectedKey.timeMs, selectedKey.timeMs, selectedKey.value, interpolation, bezier)
                        },
                    )
                }
            }

            if (selectedKey.interpolation == Interpolation.CUBIC_BEZIER) {
                val bezier = selectedKey.bezier ?: listOf(0.42f, 0f, 0.58f, 1f)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf("x1", "y1", "x2", "y2").forEachIndexed { index, name ->
                        Text(name, style = MaterialTheme.typography.labelSmall)
                        CompactNumberField(
                            value = bezier.getOrElse(index) { if (index == 0 || index == 2) 0.42f else 0f },
                            decimals = 2,
                            min = 0f,
                            max = 1f,
                            onValueChange = { v ->
                                val updated = bezier.toMutableList().also { it[index] = v.coerceIn(0f, 1f) }
                                vm.updateCurveKeyframe(target, selectedKey.timeMs, selectedKey.timeMs, selectedKey.value, Interpolation.CUBIC_BEZIER, updated)
                            },
                        )
                    }
                    listOf(
                        "Ease In-Out" to listOf(0.42f, 0f, 0.58f, 1f),
                        "Fast Start" to listOf(0.2f, 0f, 0.2f, 1f),
                        "Anticipate" to listOf(0.6f, 0f, 0.8f, 0.6f),
                        "Overshoot" to listOf(0.3f, 0.9f, 0.4f, 1f),
                    ).forEach { (name, points) ->
                        MiniActionButton(name, onClick = {
                            vm.updateCurveKeyframe(target, selectedKey.timeMs, selectedKey.timeMs, selectedKey.value, Interpolation.CUBIC_BEZIER, points)
                        })
                    }
                }
            }
        } else {
            Text(
                "Tap a keyframe diamond or drag it to edit time/value. Interpolation is stored per keyframe.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Key list chips for quick selection.
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            keys.forEach { key ->
                MiniActionButton(
                    text = "${formatTimecode(key.timeMs)} · ${"%.2f".format(key.value)}",
                    active = key.timeMs == selectedTime,
                    onClick = { vm.selectKeyframe(key.timeMs); vm.seekTo(key.timeMs) },
                )
            }
        }
    }
}
