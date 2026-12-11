package ir.amiraligrr.motionx.feature.video

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.amiraligrr.motionx.core.designsystem.components.MotionXChip
import ir.amiraligrr.motionx.core.designsystem.components.PremiumBadge
import ir.amiraligrr.motionx.core.model.EffectInstance
import ir.amiraligrr.motionx.core.model.Keyframe
import ir.amiraligrr.motionx.core.model.KeyframeEngine
import ir.amiraligrr.motionx.core.model.TimelineClip
import ir.amiraligrr.motionx.core.model.TimelineEngine
import ir.amiraligrr.motionx.engine.effects.EffectCatalog
import ir.amiraligrr.motionx.engine.effects.EffectCategory
import ir.amiraligrr.motionx.engine.effects.EffectDefinition
import ir.amiraligrr.motionx.engine.effects.FilterPreset
import ir.amiraligrr.motionx.engine.effects.ReleaseState
import kotlin.math.roundToInt

private val colorPalette = listOf(
    "#FFFFFFFF", "#FF000000", "#FFFF6B6B", "#FFFFB547", "#FFFFD166",
    "#FF34D399", "#FF22D3EE", "#FF8B5CF6", "#FFF472B6", "#FF94A3B8",
)

@Composable
fun EffectsStudioSheet(
    selectedClip: TimelineClip?,
    positionMs: Long,
    isPremium: Boolean,
    onDismiss: () -> Unit,
    onAddEffect: (String) -> Unit,
    onApplyFilter: (String) -> Unit,
    onUpdateEffect: (EffectInstance) -> Unit,
    onRemoveEffect: (String) -> Unit,
    onAddKeyframe: (String, String) -> Unit,
    onRemoveKeyframe: (String, String, Long) -> Unit,
    onDuplicateEffect: (String) -> Unit,
    onOpenPremium: () -> Unit,
) {
    var selectedCategory by remember { mutableStateOf<EffectCategory?>(EffectCategory.COLOR) }
    var query by remember { mutableStateOf("") }
    var editingEffectId by remember { mutableStateOf<String?>(null) }
    val applied = selectedClip?.effects.orEmpty()
    val editing = editedEffect(selectedClip, editingEffectId)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.9f)
            .padding(horizontal = 18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (editing != null) {
                    IconButton(onClick = { editingEffectId = null }) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = stringResource(R.string.effects_back))
                    }
                }
                Text(
                    stringResource(if (editing != null) R.string.effects_parameters else R.string.effects_title),
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.export_close))
            }
        }

        if (selectedClip == null) {
            Text(
                stringResource(R.string.effects_select_clip),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 28.dp),
            )
            return@Column
        }

        if (editing != null) {
            EffectParameterEditor(
                effect = editing,
                clip = selectedClip,
                positionMs = positionMs,
                isPremium = isPremium,
                onUpdateEffect = onUpdateEffect,
                onAddKeyframe = onAddKeyframe,
                onRemoveKeyframe = onRemoveKeyframe,
                onDuplicateEffect = { onDuplicateEffect(editing.id) },
                onRemoveEffect = {
                    onRemoveEffect(editing.id)
                    editingEffectId = null
                },
                onOpenPremium = onOpenPremium,
            )
            return@Column
        }

        if (applied.isNotEmpty()) {
            Text(
                stringResource(R.string.effects_applied),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
            )
            applied.take(3).forEach { effect ->
                AppliedEffectRow(
                    effect = effect,
                    onClick = { editingEffectId = effect.id },
                    onToggle = { enabled -> onUpdateEffect(effect.copy(enabled = enabled)) },
                    onDelete = { onRemoveEffect(effect.id) },
                )
            }
            Spacer(Modifier.height(8.dp))
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.effects_search), style = MaterialTheme.typography.bodySmall) },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodySmall,
            shape = MaterialTheme.shapes.medium,
        )
        Spacer(Modifier.height(8.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                MotionXChip(
                    text = stringResource(R.string.effects_filters),
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null; query = "" },
                )
            }
            items(EffectCatalog.categories()) { category ->
                MotionXChip(
                    text = category.displayName,
                    selected = selectedCategory == category,
                    onClick = { selectedCategory = category; query = "" },
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        if (selectedCategory == null && query.isBlank()) {
            FilterGallery(
                isPremium = isPremium,
                appliedTypeId = applied.firstOrNull { it.typeId.startsWith("motionx.filter.") }?.typeId,
                onApply = onApplyFilter,
                onOpenPremium = onOpenPremium,
            )
        } else {
            val definitions = if (query.isNotBlank()) {
                EffectCatalog.available().filter { it.name.contains(query, ignoreCase = true) }
            } else {
                EffectCatalog.available(selectedCategory)
            }
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.fillMaxWidth().fillMaxHeight(),
            ) {
                items(definitions.chunked(2)) { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        row.forEach { definition ->
                            EffectTile(
                                definition = definition,
                                isPremium = isPremium,
                                modifier = Modifier.weight(1f),
                                onAdd = {
                                    if (definition.premium && !isPremium) onOpenPremium()
                                    else {
                                        onAddEffect(definition.typeId)
                                    }
                                },
                            )
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                item {
                    Text(
                        stringResource(R.string.effects_roadmap),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }
        }
    }
}

private fun editedEffect(clip: TimelineClip?, id: String?): EffectInstance? =
    clip?.effects?.firstOrNull { it.id == id }

@Composable
private fun EffectTile(
    definition: EffectDefinition,
    isPremium: Boolean,
    modifier: Modifier = Modifier,
    onAdd: () -> Unit,
) {
    Surface(
        modifier = modifier.clickable(onClick = onAdd),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    definition.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (definition.premium && !isPremium) {
                    Icon(
                        Icons.Rounded.Lock,
                        contentDescription = stringResource(R.string.effects_premium_lock),
                        modifier = Modifier.size(13.dp),
                        tint = MaterialTheme.colorScheme.tertiary,
                    )
                } else {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.effects_add),
                        modifier = Modifier.size(15.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                categoryLabel(definition.category),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FilterGallery(
    isPremium: Boolean,
    appliedTypeId: String?,
    onApply: (String) -> Unit,
    onOpenPremium: () -> Unit,
) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
        modifier = Modifier.fillMaxWidth().fillMaxHeight(),
    ) {
        items(EffectCatalog.filtersList) { preset ->
            FilterRow(
                preset = preset,
                isPremium = isPremium,
                selected = appliedTypeId == "motionx.filter.${preset.id}",
                onClick = {
                    if (preset.premium && !isPremium) onOpenPremium() else onApply(preset.id)
                },
            )
        }
    }
}

@Composable
private fun FilterRow(
    preset: FilterPreset,
    isPremium: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val gradient = filterGradient(preset.id)
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(width = 54.dp, height = 36.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Brush.linearGradient(gradient)),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                preset.name,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            if (preset.premium && !isPremium) {
                PremiumBadge()
            } else if (selected) {
                Text(
                    stringResource(R.string.effects_enabled),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun AppliedEffectRow(
    effect: EffectInstance,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    val definition = EffectCatalog.find(effect.typeId)
    val filter = if (effect.typeId.startsWith("motionx.filter.")) {
        EffectCatalog.filtersList.firstOrNull { "motionx.filter.${it.id}" == effect.typeId }
    } else null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(8.dp))
        Text(
            definition?.name ?: filter?.name ?: effect.label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (effect.keyframes.isNotEmpty()) {
            Text(
                stringResource(R.string.effects_keyframes_count, effect.keyframes.values.sumOf { it.size }),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
        Switch(checked = effect.enabled, onCheckedChange = onToggle, modifier = Modifier.height(28.dp))
        IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.effects_remove), modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun EffectParameterEditor(
    effect: EffectInstance,
    clip: TimelineClip,
    positionMs: Long,
    isPremium: Boolean,
    onUpdateEffect: (EffectInstance) -> Unit,
    onAddKeyframe: (String, String) -> Unit,
    onRemoveKeyframe: (String, String, Long) -> Unit,
    onDuplicateEffect: () -> Unit,
    onRemoveEffect: () -> Unit,
    onOpenPremium: () -> Unit,
) {
    val definition = EffectCatalog.find(effect.typeId)
    if (definition == null) {
        Text(
            stringResource(R.string.effects_preset_note),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(vertical = 24.dp),
        )
        return
    }
    if (definition.premium && !isPremium) {
        Column(modifier = Modifier.padding(vertical = 24.dp)) {
            Text(stringResource(R.string.premium_required), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            MotionXChip(text = stringResource(R.string.premium_open), onClick = onOpenPremium)
        }
        return
    }
    val localTimeMs = (positionMs - clip.startMs).coerceAtLeast(0L)
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 28.dp),
        modifier = Modifier.fillMaxWidth().fillMaxHeight(),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(definition.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        definition.category.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = effect.enabled, onCheckedChange = { onUpdateEffect(effect.copy(enabled = it)) })
            }
        }
        items(definition.parameters) { spec ->
            if (spec.colorParameter) {
                val current = effect.colors[spec.key] ?: "#FFFFFFFF"
                Text(spec.label, style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    items(colorPalette) { hex ->
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(parseComposeColor(hex))
                                .clickable { onUpdateEffect(effect.copy(colors = effect.colors + (spec.key to hex))) },
                        ) {
                            if (current.equals(hex, ignoreCase = true)) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(Color.Transparent),
                                )
                                Canvas(modifier = Modifier.size(30.dp)) {
                                    drawCircle(
                                        color = Color.White,
                                        radius = size.minDimension / 2 - 2.dp.toPx(),
                                        style = Stroke(width = 2.dp.toPx()),
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                val value = effect.params[spec.key] ?: spec.default
                val frames = effect.keyframes[spec.key].orEmpty()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(spec.label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(98.dp))
                    Slider(
                        value = value,
                        onValueChange = { updated ->
                            onUpdateEffect(effect.copy(params = effect.params + (spec.key to updated)))
                        },
                        valueRange = spec.min..spec.max,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        if (spec.max <= 1f) "${(value * 100).roundToInt()}%" else "${(value * 10).roundToInt() / 10f}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(42.dp),
                    )
                    IconButton(
                        onClick = { onAddKeyframe(effect.id, spec.key) },
                        modifier = Modifier.size(30.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Diamond,
                            contentDescription = stringResource(R.string.effects_keyframe_add),
                            modifier = Modifier.size(15.dp),
                            tint = if (frames.isNotEmpty()) MaterialTheme.colorScheme.secondary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (frames.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        KeyframeCurve(
                            frames = frames,
                            durationMs = clip.durationMs,
                            modifier = Modifier.weight(1f).height(30.dp),
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            items(frames, key = { it.timeMs }) { frame ->
                                MotionXChip(
                                    text = "${frame.timeMs / 1000f}s ×",
                                    onClick = { onRemoveKeyframe(effect.id, spec.key, frame.timeMs) },
                                )
                            }
                        }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MotionXChip(
                    text = stringResource(R.string.effects_duplicate),
                    onClick = onDuplicateEffect,
                )
                MotionXChip(
                    text = stringResource(R.string.effects_remove),
                    onClick = onRemoveEffect,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(R.string.effects_keyframe_help),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            )
        }
    }
}

@Composable
private fun KeyframeCurve(
    frames: List<Keyframe>,
    durationMs: Long,
    modifier: Modifier = Modifier,
) {
    val samples = remember(frames, durationMs) { KeyframeEngine.sample(frames, durationMs, 48) }
    val curveColor = MaterialTheme.colorScheme.secondary
    Canvas(modifier = modifier) {
        if (samples.isEmpty()) return@Canvas
        val min = samples.min()
        val max = samples.max()
        val range = (max - min).coerceAtLeast(0.0001f)
        val path = Path()
        samples.forEachIndexed { index, value ->
            val x = size.width * index / (samples.size - 1)
            val y = size.height - (value - min) / range * size.height
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = curveColor,
            style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
        )
        frames.forEach { frame ->
            val x = size.width * (frame.timeMs.toFloat() / durationMs.coerceAtLeast(1)).coerceIn(0f, 1f)
            drawCircle(color = curveColor, radius = 2.5.dp.toPx(), center = Offset(x, size.height / 2))
        }
    }
}

private fun categoryLabel(category: EffectCategory): String = category.displayName

private fun filterGradient(id: String): List<Color> = when (id) {
    "cinematic" -> listOf(Color(0xFF1B2A4A), Color(0xFFE0A45C))
    "teal-orange" -> listOf(Color(0xFF0E7C86), Color(0xFFF08A4B))
    "vintage" -> listOf(Color(0xFF9C7C52), Color(0xFFE6D3AE))
    "noir" -> listOf(Color(0xFF2A2A2A), Color(0xFFBFBFBF))
    "warm" -> listOf(Color(0xFFD98745), Color(0xFFFFE3B0))
    "cool" -> listOf(Color(0xFF2E5C8A), Color(0xFFA7D8F0))
    "fade" -> listOf(Color(0xFF7B7D86), Color(0xFFD8D2C4))
    "moody" -> listOf(Color(0xFF1D2433), Color(0xFF5A6A82))
    "pastel" -> listOf(Color(0xFFF0B8C8), Color(0xFFB6DDE8))
    "vhs" -> listOf(Color(0xFF5B2A86), Color(0xFF25B6A6))
    "film" -> listOf(Color(0xFF4B3B2A), Color(0xFFD9B68C))
    else -> listOf(Color(0xFF555B66), Color(0xFFAAB2BF))
}

private fun parseComposeColor(hex: String): Color = runCatching {
    Color(android.graphics.Color.parseColor(hex))
}.getOrDefault(Color.White)
