package ir.amiraligrr.motionx.feature.three

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.amiraligrr.motionx.core.model.CameraProjection
import ir.amiraligrr.motionx.core.model.Keyframe
import ir.amiraligrr.motionx.core.model.Light3DType
import ir.amiraligrr.motionx.core.model.Material3D
import ir.amiraligrr.motionx.core.model.Material3DPresets
import ir.amiraligrr.motionx.core.model.MaterialChannels
import ir.amiraligrr.motionx.core.model.Object3DType
import ir.amiraligrr.motionx.core.model.Primitive3DType
import ir.amiraligrr.motionx.core.model.Scene3DEngine
import ir.amiraligrr.motionx.core.model.SceneObject3D
import ir.amiraligrr.motionx.core.model.TransformChannels
import ir.amiraligrr.motionx.core.model.Transform3D
import java.io.File
import kotlin.math.roundToInt

private fun objectGlyph(type: Object3DType): String = when (type) {
    Object3DType.PRIMITIVE -> "◈"
    Object3DType.TEXT -> "T"
    Object3DType.MODEL -> "⬢"
    Object3DType.LIGHT -> "☀"
    Object3DType.CAMERA -> "▣"
    Object3DType.GROUP -> "▤"
    Object3DType.EMPTY -> "○"
}

private fun objectTypeLabel(type: Object3DType): String = when (type) {
    Object3DType.PRIMITIVE -> "Primitive"
    Object3DType.TEXT -> "3D Text"
    Object3DType.MODEL -> "Imported Model"
    Object3DType.LIGHT -> "Light"
    Object3DType.CAMERA -> "Camera"
    Object3DType.GROUP -> "Group"
    Object3DType.EMPTY -> "Empty"
}

private fun primitiveTypeLabel(type: Primitive3DType): String = when (type) {
    Primitive3DType.CUBE -> "Cube"
    Primitive3DType.SPHERE -> "Sphere"
    Primitive3DType.CYLINDER -> "Cylinder"
    Primitive3DType.CONE -> "Cone"
    Primitive3DType.TORUS -> "Torus"
    Primitive3DType.PLANE -> "Plane"
    Primitive3DType.CUSTOM -> "Custom Shape"
}

private fun List<Keyframe>.keyframeUi(playheadMs: Long): KeyframeUiState =
    KeyframeUiState(animated = isNotEmpty(), atPlayhead = any { it.timeMs == playheadMs })

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LayersPanel(
    state: ThreeEditorUiState,
    vm: ThreeEditorViewModel,
    onAddObject: () -> Unit,
    onOpenLibrary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scene = state.scene
    val selected = scene.objects.firstOrNull { it.id == state.primaryObjectId }
    var renameTarget by remember { mutableStateOf<SceneObject3D?>(null) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Scene Hierarchy · ${scene.objects.size}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            MiniActionButton("+ Add", onClick = onAddObject)
            Spacer(Modifier.width(6.dp))
            MiniActionButton("3D Assets", onClick = onOpenLibrary)
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MiniActionButton("Duplicate", onClick = vm::duplicateSelected, enabled = selected != null)
            MiniActionButton("Delete", onClick = vm::deleteSelected, enabled = selected != null)
            MiniActionButton("Group", onClick = vm::groupSelected, enabled = state.selectedIds.size >= 2)
            MiniActionButton("Ungroup", onClick = vm::ungroupSelected, enabled = selected?.type == Object3DType.GROUP)
            MiniActionButton("Rename", onClick = { selected?.let { renameTarget = it } }, enabled = selected != null)
            MiniActionButton("Edit", onClick = { selected?.let { vm.selectTab(ThreeTab.TRANSFORM) } }, enabled = selected != null)
            if (state.selectedIds.size > 1) {
                Text("${state.selectedIds.size} selected", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            }
        }
        Spacer(Modifier.height(6.dp))

        // Build visible hierarchy ordering (roots reversed so top render layers appear first).
        val childrenByParent = scene.objects.groupBy { it.parentId }
        val visited = hashSetOf<String>()
        val ordered = mutableListOf<Pair<SceneObject3D, Int>>()
        fun addChildren(parentId: String?, depth: Int) {
            val list = (childrenByParent[parentId] ?: emptyList()).reversed()
            list.forEach { obj ->
                if (!visited.add(obj.id)) return@forEach
                ordered += obj to depth
                addChildren(obj.id, depth + 1)
            }
        }
        addChildren(null, 0)
        scene.objects.forEach { obj ->
            if (visited.add(obj.id)) {
                ordered += obj to 0
                addChildren(obj.id, 1)
            }
        }

        ordered.forEach { (obj, depth) ->
            val isPrimary = state.primaryObjectId == obj.id
            val isSelected = obj.id in state.selectedIds
            val keyframeCount = obj.animation.values.sumOf { it.size } + obj.effects.sumOf { fx -> fx.keyframes.values.sumOf { it.size } }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        when {
                            isPrimary -> MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                            isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                        },
                    )
                    .combinedClickable(
                        onClick = { vm.selectObject(obj.id) },
                        onLongClick = { vm.selectObject(obj.id, additive = true) },
                    )
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.width((depth * 12).dp))
                Text(
                    objectGlyph(obj.type),
                    color = when (obj.type) {
                        Object3DType.LIGHT -> Color(0xFFFFB547)
                        Object3DType.CAMERA -> Color(0xFFB388FF)
                        Object3DType.MODEL -> Color(0xFF22D3EE)
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    fontSize = 14.sp,
                )
                Spacer(Modifier.width(7.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        obj.name,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isPrimary) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (obj.visible) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    )
                    Text(
                        buildString {
                            append(objectTypeLabel(obj.type))
                            if (obj.effects.isNotEmpty()) append(" · ${obj.effects.size} fx")
                            if (keyframeCount > 0) append(" · ◆ $keyframeCount")
                            if (obj.parentId != null) append(" · child")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.width(4.dp))
                IconButton(onClick = { vm.setObjectVisible(obj.id, !obj.visible) }, modifier = Modifier.size(28.dp)) {
                    Icon(
                        if (obj.visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                        contentDescription = if (obj.visible) "Hide" else "Show",
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { vm.setObjectLocked(obj.id, !obj.locked) }, modifier = Modifier.size(28.dp)) {
                    Icon(
                        if (obj.locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                        contentDescription = if (obj.locked) "Unlock" else "Lock",
                        modifier = Modifier.size(16.dp),
                        tint = if (obj.locked) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (scene.objects.isEmpty()) {
            Text(
                "This scene is empty. Use + Add to create objects, lights or a camera.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 16.dp),
            )
        }
        Text(
            "Long-press a layer to add it to a multi-selection. Order follows render order.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
        )
    }

    if (renameTarget != null) {
        RenameDialog(
            initial = renameTarget!!.name,
            onDismiss = { renameTarget = null },
            onConfirm = { newName ->
                renameTarget?.let { vm.renameObject(it.id, newName) }
                renameTarget = null
            },
        )
    }
}

@Composable
fun RenameDialog(initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember(initial) { mutableStateOf(initial) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename Object") },
        text = {
            BasicTextField(
                value = text,
                onValueChange = { text = it.take(60) },
                singleLine = true,
                textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(9.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .padding(horizontal = 10.dp, vertical = 10.dp),
            )
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { onConfirm(text) }) { Text("Rename") } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun TransformPanel(
    state: ThreeEditorUiState,
    vm: ThreeEditorViewModel,
    modifier: Modifier = Modifier,
) {
    val scene = state.scene
    val obj = scene.objects.firstOrNull { it.id == state.primaryObjectId }
    val playhead = state.playheadMs
    if (obj == null) {
        Box(modifier = modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
            Text("Select an object in Layers or tap it in the viewport to edit transforms.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    val transform = Scene3DEngine.transformAt(obj, playhead)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(obj.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    "${objectTypeLabel(obj.type)} · ${obj.id}" +
                        if (obj.locked) " · LOCKED" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            MiniActionButton("Reset All", onClick = vm::resetSelectedTransform, enabled = !obj.locked)
            Spacer(Modifier.width(6.dp))
            MiniActionButton("Duplicate", onClick = vm::duplicateSelected)
        }

        // ---------------------------------------------------------------- Position
        SectionCard(
            title = "Position",
            trailing = {
                MiniActionButton(
                    "Reset",
                    onClick = { vm.resetTransformChannels(listOf(TransformChannels.POS_X, TransformChannels.POS_Y, TransformChannels.POS_Z)) },
                    enabled = !obj.locked,
                )
            },
        ) {
            listOf(
                Triple(TransformChannels.POS_X, "X", transform.posX),
                Triple(TransformChannels.POS_Y, "Y", transform.posY),
                Triple(TransformChannels.POS_Z, "Z", transform.posZ),
            ).forEach { (channel, label, value) ->
                ValueSliderRow(
                    label = "Position $label",
                    value = value,
                    range = -10f..10f,
                    decimals = 2,
                    enabled = !obj.locked,
                    keyframe = obj.animation[channel].orEmpty().keyframeUi(playhead),
                    onChange = { vm.setTransformChannel(channel, it) },
                    onKeyframeClick = { vm.toggleObjectKeyframe(channel) },
                )
            }
        }

        // ---------------------------------------------------------------- Rotation
        SectionCard(
            title = "Rotation (degrees)",
            trailing = {
                MiniActionButton(
                    "Reset",
                    onClick = { vm.resetTransformChannels(listOf(TransformChannels.ROT_X, TransformChannels.ROT_Y, TransformChannels.ROT_Z)) },
                    enabled = !obj.locked,
                )
            },
        ) {
            listOf(
                Triple(TransformChannels.ROT_X, "X", transform.rotX),
                Triple(TransformChannels.ROT_Y, "Y", transform.rotY),
                Triple(TransformChannels.ROT_Z, "Z", transform.rotZ),
            ).forEach { (channel, label, value) ->
                ValueSliderRow(
                    label = "Rotation $label",
                    value = value,
                    range = -180f..180f,
                    decimals = 1,
                    unit = "°",
                    enabled = !obj.locked,
                    keyframe = obj.animation[channel].orEmpty().keyframeUi(playhead),
                    onChange = { vm.setTransformChannel(channel, it) },
                    onKeyframeClick = { vm.toggleObjectKeyframe(channel) },
                )
            }
        }

        // ---------------------------------------------------------------- Scale
        SectionCard(
            title = "Scale",
            trailing = {
                MiniActionButton(
                    "Reset",
                    onClick = {
                        vm.resetTransformChannels(listOf(TransformChannels.SCALE_X, TransformChannels.SCALE_Y, TransformChannels.SCALE_Z))
                    },
                    enabled = !obj.locked,
                )
            },
        ) {
            val avgScale = (transform.scaleX + transform.scaleY + transform.scaleZ) / 3f
            ValueSliderRow(
                label = "Uniform Scale",
                value = avgScale,
                range = 0.05f..5f,
                decimals = 2,
                enabled = !obj.locked,
                onChange = { vm.setSelectedUniformScale(it) },
            )
            listOf(
                Triple(TransformChannels.SCALE_X, "X", transform.scaleX),
                Triple(TransformChannels.SCALE_Y, "Y", transform.scaleY),
                Triple(TransformChannels.SCALE_Z, "Z", transform.scaleZ),
            ).forEach { (channel, label, value) ->
                ValueSliderRow(
                    label = "Scale $label",
                    value = value,
                    range = 0.05f..5f,
                    decimals = 2,
                    enabled = !obj.locked,
                    keyframe = obj.animation[channel].orEmpty().keyframeUi(playhead),
                    onChange = { vm.setTransformChannel(channel, it) },
                    onKeyframeClick = { vm.toggleObjectKeyframe(channel) },
                )
            }
            Text(
                "Pivot = object origin (local 0,0,0). Non-uniform and uniform scale, local/global viewport gizmo space and snapping live in the viewport toolbar.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // ---------------------------------------------------------------- Hierarchy
        SectionCard(title = "Hierarchy") {
            var expanded by remember { mutableStateOf(false) }
            val parentName = obj.parentId?.let { pid -> scene.objects.firstOrNull { it.id == pid }?.name } ?: "None (root)"
            val candidates = scene.objects.filter { candidate ->
                candidate.id != obj.id &&
                    candidate.type != Object3DType.CAMERA &&
                    candidate.type != Object3DType.LIGHT &&
                    candidate.id !in Scene3DEngine.descendants(scene, obj.id).map { it.id }.plus(obj.id)
            }
            Box {
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).clickable { expanded = true }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Parent", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                    Text(parentName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    DropdownMenuItem(text = { Text("None (root)") }, onClick = {
                        vm.setParentForSelected(null); expanded = false
                    })
                    candidates.forEach { candidate ->
                        DropdownMenuItem(
                            text = { Text("${candidate.name} (${objectTypeLabel(candidate.type)})") },
                            onClick = { vm.setParentForSelected(candidate.id); expanded = false },
                        )
                    }
                }
            }
            obj.parentId?.let {
                Spacer(Modifier.height(4.dp))
                MiniActionButton("Unparent", onClick = { vm.setParentForSelected(null) })
            }
        }

        // ---------------------------------------------------------------- Primitive geometry
        obj.primitive?.let { prim ->
            SectionCard(title = "Mesh · ${primitiveTypeLabel(prim.type)}") {
                when (prim.type) {
                    Primitive3DType.CUBE -> {
                        ValueSliderRow("Width", prim.width, 0.05f..8f, { v -> vm.updatePrimitive { it.copy(width = v) } })
                        ValueSliderRow("Height", prim.height, 0.05f..8f, { v -> vm.updatePrimitive { it.copy(height = v) } })
                        ValueSliderRow("Depth", prim.depth, 0.05f..8f, { v -> vm.updatePrimitive { it.copy(depth = v) } })
                    }
                    Primitive3DType.PLANE -> {
                        ValueSliderRow("Width", prim.width, 0.05f..8f, { v -> vm.updatePrimitive { it.copy(width = v) } })
                        ValueSliderRow("Height", prim.height, 0.05f..8f, { v -> vm.updatePrimitive { it.copy(height = v) } })
                    }
                    Primitive3DType.SPHERE -> {
                        ValueSliderRow("Radius", prim.radius, 0.05f..4f, { v -> vm.updatePrimitive { it.copy(radius = v) } })
                        ValueSliderRow("Segments", prim.segments.toFloat(), 8f..96f, { v -> vm.updatePrimitive { it.copy(segments = v.roundToInt()) } }, decimals = 0)
                        ValueSliderRow("Rings", prim.rings.toFloat(), 4f..64f, { v -> vm.updatePrimitive { it.copy(rings = v.roundToInt()) } }, decimals = 0)
                    }
                    Primitive3DType.CYLINDER, Primitive3DType.CONE -> {
                        ValueSliderRow("Radius", prim.radius, 0.05f..4f, { v -> vm.updatePrimitive { it.copy(radius = v) } })
                        ValueSliderRow("Height", prim.height, 0.05f..8f, { v -> vm.updatePrimitive { it.copy(height = v) } })
                        ValueSliderRow("Sides", prim.sides.toFloat(), 3f..96f, { v -> vm.updatePrimitive { it.copy(sides = v.roundToInt()) } }, decimals = 0)
                    }
                    Primitive3DType.TORUS -> {
                        ValueSliderRow("Major Radius", prim.radius, 0.05f..4f, { v -> vm.updatePrimitive { it.copy(radius = v) } })
                        ValueSliderRow("Tube Radius", prim.tubeRadius, 0.01f..1.5f, { v -> vm.updatePrimitive { it.copy(tubeRadius = v) } })
                        ValueSliderRow("Segments", prim.segments.toFloat(), 6f..96f, { v -> vm.updatePrimitive { it.copy(segments = v.roundToInt()) } }, decimals = 0)
                        ValueSliderRow("Rings", prim.rings.toFloat(), 4f..64f, { v -> vm.updatePrimitive { it.copy(rings = v.roundToInt()) } }, decimals = 0)
                    }
                    Primitive3DType.CUSTOM -> {
                        ValueSliderRow("Radius", prim.radius, 0.05f..4f, { v -> vm.updatePrimitive { it.copy(radius = v) } })
                        ValueSliderRow(
                            "Boxiness (superellipsoid exponent)", prim.customExponent, 0.15f..1.5f,
                            { v -> vm.updatePrimitive { it.copy(customExponent = v) } }, decimals = 2,
                        )
                        ValueSliderRow("Segments", prim.segments.toFloat(), 8f..96f, { v -> vm.updatePrimitive { it.copy(segments = v.roundToInt()) } }, decimals = 0)
                        ValueSliderRow("Rings", prim.rings.toFloat(), 4f..64f, { v -> vm.updatePrimitive { it.copy(rings = v.roundToInt()) } }, decimals = 0)
                    }
                }
                Spacer(Modifier.height(4.dp))
                ValueSliderRow(
                    label = "Subdivision surface (Loop, non-destructive)",
                    value = prim.subdivision.toFloat(),
                    range = 0f..3f,
                    decimals = 0,
                    unit = "levels",
                    onChange = { v -> vm.updatePrimitive { it.copy(subdivision = v.roundToInt()) } },
                )
                Text(
                    "Geometry regenerates live from these parameters. Loop subdivision refines the real triangle mesh at render time. Vertex/edge/face editing, extrusion, bevel and boolean operations are not supported by this parametric importer in this build.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // ---------------------------------------------------------------- Text
        obj.text?.let { text ->
            SectionCard(title = "3D Text") {
                TextContentField(value = text.text, onValueChange = { vm.updateText { t -> t.copy(text = it) } })
                Spacer(Modifier.height(4.dp))
                ValueSliderRow(
                    label = "Size",
                    value = Scene3DEngine.channelValueAt(obj, TransformChannels.TEXT_SIZE, playhead),
                    range = 0.1f..4f,
                    decimals = 2,
                    keyframe = obj.animation[TransformChannels.TEXT_SIZE].orEmpty().keyframeUi(playhead),
                    onChange = { vm.setTransformChannel(TransformChannels.TEXT_SIZE, it) },
                    onKeyframeClick = { vm.toggleObjectKeyframe(TransformChannels.TEXT_SIZE) },
                )
                ValueSliderRow(
                    label = "Letter spacing",
                    value = text.letterSpacing,
                    range = -0.05f..0.3f,
                    decimals = 3,
                    onChange = { v -> vm.updateText { it.copy(letterSpacing = v) } },
                )
                SwitchRow("Bold", text.bold, { v -> vm.updateText { it.copy(bold = v) } })
                SwitchRow("Italic", text.italic, { v -> vm.updateText { it.copy(italic = v) } })
                Text(
                    "3D text is rendered as a lit, alpha-masked 3D plane using the current material (PBR or emissive) and receives all object effects, camera motion and motion blur.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // ---------------------------------------------------------------- Light
        obj.light?.let { light ->
            SectionCard(title = "Light") {
                val lightTypes = listOf(Light3DType.DIRECTIONAL, Light3DType.POINT, Light3DType.SPOT, Light3DType.AREA)
                ChipRow(
                    options = listOf("Directional", "Point", "Spot", "Area"),
                    selectedIndex = lightTypes.indexOf(light.type),
                    onSelect = { idx -> vm.updateLight { it.copy(type = lightTypes[idx]) } },
                )
                Spacer(Modifier.height(4.dp))
                ValueSliderRow(
                    label = "Intensity",
                    value = Scene3DEngine.lightIntensityAt(obj, playhead),
                    range = 0f..15f,
                    decimals = 2,
                    keyframe = obj.animation[TransformChannels.LIGHT_INTENSITY].orEmpty().keyframeUi(playhead),
                    onChange = { vm.setTransformChannel(TransformChannels.LIGHT_INTENSITY, it) },
                    onKeyframeClick = { vm.toggleObjectKeyframe(TransformChannels.LIGHT_INTENSITY) },
                )
                HexColorField(
                    label = "Light color",
                    hex = light.color,
                    onChange = { hex -> vm.updateLight { it.copy(color = hex) } },
                )
                Spacer(Modifier.height(4.dp))
                if (light.type != Light3DType.DIRECTIONAL) {
                    ValueSliderRow("Range", light.range, 0.5f..40f, { v -> vm.updateLight { it.copy(range = v) } }, decimals = 1)
                }
                if (light.type == Light3DType.SPOT) {
                    ValueSliderRow("Inner cone", light.innerConeDeg, 1f..80f, { v -> vm.updateLight { it.copy(innerConeDeg = v) } }, decimals = 0, unit = "°")
                    ValueSliderRow("Outer cone", light.outerConeDeg, 2f..89f, { v -> vm.updateLight { it.copy(outerConeDeg = v) } }, decimals = 0, unit = "°")
                }
                if (light.type == Light3DType.AREA) {
                    ValueSliderRow("Width", light.width, 0.2f..8f, { v -> vm.updateLight { it.copy(width = v) } })
                    ValueSliderRow("Height", light.height, 0.2f..8f, { v -> vm.updateLight { it.copy(height = v) } })
                    Text(
                        "Area lights are approximated as wide soft point lights in this renderer.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                SwitchRow(
                    "Cast shadows",
                    light.castShadow,
                    { v -> vm.updateLight { it.copy(castShadow = v) } },
                    description = if (light.type == Light3DType.DIRECTIONAL || light.type == Light3DType.SPOT) {
                        "Uses the shadow map (one shadow-casting directional/spot light at a time)."
                    } else {
                        "Only directional and spot lights use the shadow map; point/area cast no shadow map."
                    },
                )
                Text(
                    "Light direction/position come from this object's Transform rotated around its local -Z axis.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // ---------------------------------------------------------------- Camera
        obj.camera?.let { camera ->
            SectionCard(title = "Camera") {
                ChipRow(
                    options = listOf("Perspective", "Orthographic"),
                    selectedIndex = if (camera.projection == CameraProjection.PERSPECTIVE) 0 else 1,
                    onSelect = { idx -> vm.updateCamera { it.copy(projection = if (idx == 0) CameraProjection.PERSPECTIVE else CameraProjection.ORTHOGRAPHIC) } },
                )
                Spacer(Modifier.height(4.dp))
                if (camera.projection == CameraProjection.PERSPECTIVE) {
                    ValueSliderRow(
                        label = "Field of view",
                        value = Scene3DEngine.cameraFovAt(obj, playhead),
                        range = 10f..120f,
                        decimals = 1,
                        unit = "°",
                        keyframe = obj.animation[TransformChannels.CAMERA_FOV].orEmpty().keyframeUi(playhead),
                        onChange = { vm.setTransformChannel(TransformChannels.CAMERA_FOV, it) },
                        onKeyframeClick = { vm.toggleObjectKeyframe(TransformChannels.CAMERA_FOV) },
                    )
                } else {
                    ValueSliderRow("Ortho height", camera.orthoHeight, 1f..30f, { v -> vm.updateCamera { it.copy(orthoHeight = v) } }, decimals = 1)
                }
                ValueSliderRow("Near plane", camera.nearPlane, 0.01f..5f, { v -> vm.updateCamera { it.copy(nearPlane = v) } }, decimals = 2)
                ValueSliderRow("Far plane", camera.farPlane, 20f..500f, { v -> vm.updateCamera { it.copy(farPlane = v) } }, decimals = 0)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniActionButton(
                        text = if (scene.activeCameraId == obj.id) "Active Scene Camera" else "Set Active Camera",
                        onClick = { vm.setActiveCamera(obj.id) },
                        active = scene.activeCameraId == obj.id,
                    )
                }
                Text(
                    "The active scene camera is used for Camera View preview and final export. Depth-of-field is not rendered in this build.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // ---------------------------------------------------------------- Per-object motion blur
        if (obj.type != Object3DType.GROUP && obj.type != Object3DType.EMPTY) {
            SectionCard(title = "Motion Blur · This Object") {
                SwitchRow(
                    "Enable object motion blur",
                    obj.motionBlur.enabled,
                    { v -> vm.updateObjectMotionBlur { it.copy(enabled = v) } },
                    description = "Temporal sub-frame accumulation accounts for position, rotation and scale velocity.",
                )
                ValueSliderRow(
                    "Motion blur intensity",
                    obj.motionBlur.intensity,
                    range = 0f..3f,
                    decimals = 2,
                    enabled = obj.motionBlur.enabled,
                    onChange = { v -> vm.updateObjectMotionBlur { it.copy(intensity = v) } },
                )
                SwitchRow("Position blur", obj.motionBlur.positionBlur, { v -> vm.updateObjectMotionBlur { it.copy(positionBlur = v) } })
                SwitchRow("Rotational blur (angular velocity)", obj.motionBlur.rotationalBlur, { v -> vm.updateObjectMotionBlur { it.copy(rotationalBlur = v) } })
                SwitchRow("Scale blur", obj.motionBlur.scaleBlur, { v -> vm.updateObjectMotionBlur { it.copy(scaleBlur = v) } })
            }
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun TextContentField(value: String, onValueChange: (String) -> Unit) {
    var focused by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf(value) }
    LaunchedEffect(value, focused) { if (!focused) text = value }
    Column {
        Text("Text", style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(3.dp))
        BasicTextField(
            value = text,
            onValueChange = { newText ->
                text = newText
                onValueChange(newText)
            },
            singleLine = true,
            textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(9.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .onFocusChanged { focused = it.isFocused }
                .padding(horizontal = 10.dp, vertical = 9.dp),
        )
    }
}

@Composable
fun MaterialPanel(
    state: ThreeEditorUiState,
    vm: ThreeEditorViewModel,
    modifier: Modifier = Modifier,
) {
    val scene = state.scene
    val obj = scene.objects.firstOrNull { it.id == state.primaryObjectId }
    val material = scene.materials.firstOrNull { it.id == state.selectedMaterialId }
    val playhead = state.playheadMs
    var pendingTextureKind by remember { mutableStateOf<String?>(null) }
    val texturePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pendingTextureKind?.let { vm.importTexture(it, uri) }
        }
        pendingTextureKind = null
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (obj == null) {
            Text("Select an object to edit or assign materials.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@Column
        }
        Text("Materials", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            scene.materials.forEach { mat ->
                MiniActionButton(
                    text = mat.name,
                    active = mat.id == material?.id,
                    onClick = { vm.setSelectedMaterial(mat.id) },
                )
            }
            MiniActionButton("+ New", onClick = vm::createMaterialForSelected)
        }
        if (material == null) {
            Text(
                "No material selected. Create one for the selected object to start editing PBR parameters.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Column
        }

        SectionCard(
            title = material.name,
            trailing = {
                if (obj.materialId != material.id) {
                    MiniActionButton("Assign to selected", onClick = { vm.assignMaterialToSelected(material.id) })
                }
            },
        ) {
            Text(
                if (obj.type == Object3DType.MODEL) {
                    "Imported model material slot · edits update the model preview live."
                } else {
                    "PBR material assigned to ${obj.name}."
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            Text("Presets", style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Material3DPresets.presets.forEach { preset ->
                    MiniActionButton(preset.name, onClick = { vm.applyMaterialPreset(preset.id) })
                }
            }
        }

        SectionCard(title = "Base Color & Emission") {
            HexColorField("Base color", material.baseColor, { hex -> vm.setMaterialColor("baseColor", hex) })
            Spacer(Modifier.height(6.dp))
            HexColorField("Emission color", material.emissionColor, { hex -> vm.setMaterialColor("emissionColor", hex) })
        }

        SectionCard(title = "PBR Surface") {
            val resolved = Scene3DEngine.materialAt(material, playhead)
            listOf(
                Triple(MaterialChannels.METALLIC, "Metallic", resolved.metallic),
                Triple(MaterialChannels.ROUGHNESS, "Roughness", resolved.roughness),
                Triple(MaterialChannels.EMISSION, "Emission Strength", resolved.emission),
                Triple(MaterialChannels.OPACITY, "Opacity", resolved.opacity),
            ).forEach { (field, label, value) ->
                ValueSliderRow(
                    label = label,
                    value = value,
                    range = if (field == MaterialChannels.EMISSION) 0f..4f else 0f..1f,
                    decimals = 2,
                    keyframe = material.tracks[field].orEmpty().keyframeUi(playhead),
                    onChange = { v -> vm.setMaterialValue(field, v) },
                    onKeyframeClick = { vm.toggleMaterialKeyframe(field) },
                )
            }
        }

        SectionCard(title = "Texture Maps") {
            fun pick(kind: String) {
                pendingTextureKind = kind
                texturePicker.launch(arrayOf("image/*"))
            }
            TextureSlotRow("Base color map", material.baseColorMapUri, { pick("baseColor") }, { vm.importTexture("baseColor", null) })
            TextureSlotRow("Normal map", material.normalMapUri, { pick("normal") }, { vm.importTexture("normal", null) })
            TextureSlotRow("Roughness map", material.roughnessMapUri, { pick("roughness") }, { vm.importTexture("roughness", null) })
            TextureSlotRow("Metallic map", material.metallicMapUri, { pick("metallic") }, { vm.importTexture("metallic", null) })
            TextureSlotRow("Emissive map", material.emissiveMapUri, { pick("emissive") }, { vm.importTexture("emissive", null) })
            Spacer(Modifier.height(4.dp))
            Text(
                "Textures are copied into app storage. Preview scales them to the Preview Quality texture limit; final export always uses up to 4096 px. Roughness/Metallic maps follow glTF channel packing (G = roughness, B = metallic).",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun TextureSlotRow(label: String, path: String?, onPick: () -> Unit, onClear: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(
                path?.let { File(it).name } ?: "None",
                style = MaterialTheme.typography.labelSmall,
                color = if (path != null) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (path != null) {
            MiniActionButton("Clear", onClick = onClear)
            Spacer(Modifier.width(6.dp))
        }
        MiniActionButton(if (path == null) "Choose" else "Replace", onClick = onPick)
    }
}

@Composable
fun ScenePanel(
    state: ThreeEditorUiState,
    vm: ThreeEditorViewModel,
    modifier: Modifier = Modifier,
) {
    val scene = state.scene
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SectionCard(title = "Scene & Timeline") {
            Text(
                "${state.title} · ${state.canvasWidth}×${state.canvasHeight} · ${scene.objects.size} objects · ${scene.models.size} models · ${scene.materials.size} materials",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            ValueSliderRow(
                label = "Duration (seconds)",
                value = scene.durationMs / 1000f,
                range = 0.5f..60f,
                decimals = 2,
                unit = "s",
                onChange = { v -> vm.setDuration((v * 1000f).roundToInt().toLong()) },
            )
            Text("Frame rate", style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(3.dp))
            val fpsChoices = listOf(24, 25, 30, 50, 60)
            ChipRow(
                options = fpsChoices.map { "$it fps" },
                selectedIndex = fpsChoices.indexOfFirst { it == scene.fps }.let { if (it < 0) -1 else it },
                onSelect = { idx -> vm.setFps(fpsChoices[idx]) },
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Current frame time = ${formatTimecode(state.playheadMs)} · ${(scene.durationMs * scene.fps / 1000L).coerceAtLeast(1)} frames total",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
        }

        SectionCard(title = "Motion Blur Engine") {
            SwitchRow(
                "Global motion blur",
                scene.motionBlur.enabled,
                { v -> vm.updateMotionBlur { it.copy(enabled = v) } },
                description = "Physically based temporal sampling: sub-frame renders are accumulated across the open shutter.",
            )
            ValueSliderRow(
                "Global intensity",
                scene.motionBlur.intensity,
                range = 0f..3f,
                decimals = 2,
                enabled = scene.motionBlur.enabled,
                onChange = { v -> vm.updateMotionBlur { it.copy(intensity = v) } },
            )
            ValueSliderRow(
                "Shutter angle",
                scene.motionBlur.shutterAngle,
                range = 0f..360f,
                decimals = 0,
                unit = "°",
                enabled = scene.motionBlur.enabled,
                onChange = { v -> vm.updateMotionBlur { it.copy(shutterAngle = v) } },
            )
            Text(
                "Each blurred frame renders the scene at shutter-offset times using real transform/rotation evaluation per sample, producing directional streaks for translation and curved trails for rotation. Rotational blur uses angular velocity around each object's local axes; position, rotation and scale can be disabled per object. Preview uses the Preview Quality sample count; final export always uses high-quality sampling.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SectionCard(title = "Environment Lighting") {
            val env = scene.environment
            ValueSliderRow("Ambient intensity", env.ambientIntensity, 0f..2f, { v -> vm.updateEnvironment { it.copy(ambientIntensity = v) } })
            ValueSliderRow("Exposure", env.exposure, 0.2f..2.5f, { v -> vm.updateEnvironment { it.copy(exposure = v) } })
            ValueSliderRow("Reflection intensity", env.reflectionIntensity, 0f..2f, { v -> vm.updateEnvironment { it.copy(reflectionIntensity = v) } })
            ValueSliderRow("Fog density", env.fogDensity, 0f..0.2f, { v -> vm.updateEnvironment { it.copy(fogDensity = v) } }, decimals = 3)
            HexColorField("Ambient sky color", env.ambientSkyColor, { hex -> vm.updateEnvironment { it.copy(ambientSkyColor = hex) } })
            Spacer(Modifier.height(4.dp))
            HexColorField("Ambient ground color", env.ambientGroundColor, { hex -> vm.updateEnvironment { it.copy(ambientGroundColor = hex) } })
            Spacer(Modifier.height(4.dp))
            HexColorField("Fog color", env.fogColor, { hex -> vm.updateEnvironment { it.copy(fogColor = hex) } })
        }

        SectionCard(title = "Background & Viewport Stage") {
            val bg = scene.background
            SwitchRow("Show grid", bg.showGrid, { v -> vm.updateBackground { it.copy(showGrid = v) } })
            SwitchRow("Show floor plane", bg.showFloor, { v -> vm.updateBackground { it.copy(showFloor = v) } })
            SwitchRow("Show world axes", bg.showAxes, { v -> vm.updateBackground { it.copy(showAxes = v) } })
            HexColorField("Sky top color", bg.topColor, { hex -> vm.updateBackground { it.copy(topColor = hex) } })
            Spacer(Modifier.height(4.dp))
            HexColorField("Sky bottom color", bg.bottomColor, { hex -> vm.updateBackground { it.copy(bottomColor = hex) } })
            Spacer(Modifier.height(4.dp))
            HexColorField("Floor grid color", bg.floorColor, { hex -> vm.updateBackground { it.copy(floorColor = hex) } })
        }

        SectionCard(title = "Shadows") {
            ValueSliderRow("Shadow softness", scene.shadowSoftness, 0.2f..3f, { v -> vm.setShadowSoftness(v) }, decimals = 2)
            Text(
                "Shadow map resolution and PCF quality are controlled by Preview Quality for preview and always use the high-quality export budget for final renders.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SectionCard(title = "Cameras") {
            val cameras = scene.objects.filter { it.type == Object3DType.CAMERA }
            if (cameras.isEmpty()) {
                Text("No cameras in the scene. Add one from the Add menu.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                ChipRow(
                    options = cameras.map { it.name },
                    selectedIndex = cameras.indexOfFirst { it.id == scene.activeCameraId },
                    onSelect = { idx -> vm.setActiveCamera(cameras[idx].id) },
                )
                Spacer(Modifier.height(6.dp))
                MiniActionButton("+ Add Camera", onClick = vm::addCamera)
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}
