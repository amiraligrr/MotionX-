package ir.amiraligrr.motionx.feature.three

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.amiraligrr.motionx.core.model.Effect3DCatalog
import ir.amiraligrr.motionx.core.model.Effect3DCategory
import ir.amiraligrr.motionx.core.model.Effect3DDef
import ir.amiraligrr.motionx.core.model.Effect3DPreset
import ir.amiraligrr.motionx.core.model.EffectInstance
import kotlin.math.roundToInt

private fun categoryLabel(category: Effect3DCategory): String = when (category) {
    Effect3DCategory.BLUR -> "Blur"
    Effect3DCategory.COLOR -> "Color"
    Effect3DCategory.LIGHTING -> "Lighting"
    Effect3DCategory.DISTORTION -> "Distortion"
    Effect3DCategory.STYLIZATION -> "Stylize"
    Effect3DCategory.TEXTURE -> "Texture"
}

private fun decimalsForStep(step: Float): Int = when {
    step >= 1f -> 0
    step >= 0.1f -> 1
    step >= 0.01f -> 2
    else -> 3
}

@Composable
fun EffectsPanel(
    state: ThreeEditorUiState,
    library: ThreeLibraryUiState,
    vm: ThreeEditorViewModel,
    modifier: Modifier = Modifier,
) {
    val obj = state.scene.objects.firstOrNull { it.id == state.primaryObjectId }
    val playhead = state.playheadMs
    var showAddSheet by remember { mutableStateOf(false) }
    var savePresetFor by remember { mutableStateOf<String?>(null) }
    val collapsed = remember { mutableStateOf(setOf<String>()) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Effect Stack${obj?.let { " · ${it.effects.size}" } ?: ""}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    obj?.let { "${it.name} · effects apply in top-to-bottom order on this layer" } ?: "Select a layer first",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            MiniActionButton("+ Add", onClick = { showAddSheet = true }, enabled = obj != null)
            Spacer(Modifier.width(6.dp))
            MiniActionButton(
                "Paste",
                onClick = vm::pasteEffect,
                enabled = obj != null && state.copiedEffect != null,
            )
        }

        if (obj == null) {
            Text("Select an object in the Layers tab to edit its effects.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@Column
        }
        val effects = obj.effects
        if (effects.isEmpty()) {
            Text(
                "No effects on this layer yet. Add an effect or a preset — every effect exposes real parameters with independent keyframe tracks. The stack is non-destructive and reorderable.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                    .padding(12.dp),
            )
        }

        effects.forEachIndexed { index, effect ->
            val def = Effect3DCatalog.definition(effect.typeId)
            val isCollapsed = effect.id in collapsed.value
            SectionCard(
                title = "${index + 1}. ${effect.label.ifBlank { def?.name ?: effect.typeId }}",
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (def != null) {
                            Text(
                                categoryLabel(def.category),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                        MiniActionButton(
                            text = if (isCollapsed) "Expand" else "Collapse",
                            onClick = {
                                collapsed.value = if (isCollapsed) collapsed.value - effect.id else collapsed.value + effect.id
                            },
                        )
                    }
                },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MiniActionButton(
                        text = if (effect.enabled) "Enabled" else "Disabled",
                        active = effect.enabled,
                        onClick = { vm.toggleEffectEnabled(effect.id, !effect.enabled) },
                    )
                    MiniActionButton("↑", onClick = { vm.moveEffectOrder(effect.id, -1) }, enabled = index > 0)
                    MiniActionButton("↓", onClick = { vm.moveEffectOrder(effect.id, +1) }, enabled = index < effects.lastIndex)
                    MiniActionButton("Dup", onClick = { vm.duplicateEffect(effect.id) })
                    MiniActionButton("Copy", onClick = { vm.copyEffect(effect.id) })
                    MiniActionButton("Reset", onClick = { vm.resetEffect(effect.id) })
                    MiniActionButton("Save Preset", onClick = { savePresetFor = effect.id })
                    MiniActionButton("Delete", onClick = { vm.removeEffect(effect.id) })
                }
                if (effect.keyframes.isNotEmpty()) {
                    Text(
                        "Keyframed: " + effect.keyframes.entries.joinToString { "${it.key} (${it.value.size})" },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                if (!isCollapsed && def != null) {
                    Spacer(Modifier.height(4.dp))
                    def.params.forEach { paramDef ->
                        val current = effect.valueAt(
                            paramDef.key, playhead, effect.params[paramDef.key] ?: paramDef.default,
                        )
                        val keys = effect.keyframes[paramDef.key].orEmpty()
                        ValueSliderRow(
                            label = paramDef.label,
                            value = current,
                            range = paramDef.min..paramDef.max,
                            decimals = decimalsForStep(paramDef.step),
                            keyframe = KeyframeUiState(
                                animated = keys.isNotEmpty(),
                                atPlayhead = keys.any { it.timeMs == playhead },
                            ),
                            onChange = { v -> vm.setEffectParam(effect.id, paramDef.key, v) },
                            onKeyframeClick = { vm.toggleEffectKeyframe(effect.id, paramDef.key) },
                        )
                    }
                    if (def.supportsColor) {
                        Spacer(Modifier.height(4.dp))
                        HexColorField(
                            label = "Effect color",
                            hex = effect.colors["color"] ?: def.defaultColor,
                            onChange = { hex -> vm.setEffectColor(effect.id, hex) },
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        def.description,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (def == null) {
                    Text(
                        "This effect type is not available in the current renderer and is preserved as data only.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        Text(
            "Diamond = keyframe at the playhead for that individual parameter. Changing one parameter never touches another parameter's animation. Multiple effects on a layer run in stack order on an isolated layer render before compositing, so reordering visibly changes the result.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 4.dp),
        )
        Spacer(Modifier.height(12.dp))
    }

    if (showAddSheet) {
        AddEffectSheet(
            library = library,
            onDismiss = { showAddSheet = false },
            onAddEffect = { typeId ->
                vm.addEffect(typeId)
                showAddSheet = false
            },
            onApplyPreset = { preset ->
                vm.applyEffectPreset(preset)
                showAddSheet = false
            },
            onDeleteCustomPreset = vm::deleteCustomPreset,
        )
    }

    savePresetFor?.let { effectId ->
        val defaultName = obj?.effects?.firstOrNull { it.id == effectId }?.let { fx ->
            fx.label.ifBlank { Effect3DCatalog.definition(fx.typeId)?.name ?: "My Preset" }
        } ?: "My Preset"
        SavePresetDialog(
            defaultName = defaultName,
            onDismiss = { savePresetFor = null },
            onConfirm = { name ->
                vm.saveCustomPreset(name, effectId)
                savePresetFor = null
            },
        )
    }
}

@Composable
private fun SavePresetDialog(defaultName: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by remember(defaultName) { mutableStateOf(defaultName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save Effect Preset") },
        text = {
            Column {
                Text(
                    "Stores the current effect type, parameter values, colour and keyframes as an editable preset.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                BasicTextField(
                    value = name,
                    onValueChange = { name = it.take(48) },
                    singleLine = true,
                    textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(name) }) { Text("Save Preset") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddEffectSheet(
    library: ThreeLibraryUiState,
    onDismiss: () -> Unit,
    onAddEffect: (String) -> Unit,
    onApplyPreset: (Effect3DPreset) -> Unit,
    onDeleteCustomPreset: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var categoryIndex by remember { mutableStateOf(0) }
    val categories = listOf<Effect3DCategory?>(null) + Effect3DCategory.entries
    val filtered = Effect3DCatalog.definitions.filter { def ->
        (categoryIndex == 0 || def.category == categories[categoryIndex]) &&
            (query.isBlank() || def.name.contains(query, true) || def.description.contains(query, true))
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .padding(horizontal = 16.dp),
        ) {
            Text("Add Effect", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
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
                        if (query.isEmpty()) {
                            Text("Search effects…", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        }
                        inner()
                    }
                },
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Text(
                        "Presets",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Effect3DCatalog.builtInPresets.forEach { preset ->
                            MiniActionButton(text = preset.name, onClick = { onApplyPreset(preset) })
                        }
                        library.customPresets.forEach { preset ->
                            MiniActionButton(
                                text = "★ ${preset.name}",
                                onClick = { onApplyPreset(preset) },
                            )
                        }
                    }
                    if (library.customPresets.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Delete custom:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            library.customPresets.forEach { preset ->
                                MiniActionButton(text = "✕ ${preset.name}", onClick = { onDeleteCustomPreset(preset.id) })
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("All Effects · ${filtered.size}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        categories.forEachIndexed { index, category ->
                            MiniActionButton(
                                text = category?.let { categoryLabel(it) } ?: "All",
                                active = categoryIndex == index,
                                onClick = { categoryIndex = index },
                            )
                        }
                    }
                }
                items(filtered, key = { it.id }) { def ->
                    EffectDefRow(def, onAdd = { onAddEffect(def.id) })
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun EffectDefRow(def: Effect3DDef, onAdd: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(def.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(6.dp))
                Text(categoryLabel(def.category), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            }
            Text(
                def.description,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                def.params.joinToString(" · ") { it.label },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        MiniActionButton("Add", onClick = onAdd)
    }
}
