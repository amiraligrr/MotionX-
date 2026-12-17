package ir.amiraligrr.motionx.feature.three

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.roundToInt

fun formatTimecode(ms: Long): String {
    val clamped = ms.coerceAtLeast(0L)
    val totalSeconds = clamped / 1000L
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    val centis = (clamped % 1000L) / 10L
    return String.format(Locale.US, "%02d:%02d.%02d", minutes, seconds, centis)
}

fun parseHexColor(hex: String?): Long {
    val raw = hex?.trim()?.removePrefix("#")?.uppercase(Locale.US) ?: return 0xFFFFFFFFL
    val normalized = when (raw.length) {
        6 -> "FF$raw"
        8 -> raw
        else -> return 0xFFFFFFFFL
    }
    return normalized.toLongOrNull(16) ?: 0xFFFFFFFFL
}

fun colorHexToCompose(hex: String): Color {
    val argb = parseHexColor(hex)
    return Color(
        red = ((argb shr 16) and 0xFF) / 255f,
        green = ((argb shr 8) and 0xFF) / 255f,
        blue = (argb and 0xFF) / 255f,
        alpha = ((argb ushr 24) and 0xFF) / 255f,
    )
}

fun composeColorToHex(color: Color): String {
    fun c(v: Float) = (v.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
    return String.format(Locale.US, "#%02X%02X%02X%02X", c(color.alpha), c(color.red), c(color.green), c(color.blue))
}

@Composable
fun SectionCard(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                trailing?.invoke()
            }
            Spacer(Modifier.height(6.dp))
            content()
        }
    }
}

@Composable
fun KeyframeDiamond(
    animated: Boolean,
    keyframeAtPlayhead: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val color = when {
        keyframeAtPlayhead -> MaterialTheme.colorScheme.primary
        animated -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    }
    Box(
        modifier = modifier
            .size(28.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(if (keyframeAtPlayhead) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (keyframeAtPlayhead) "◆" else if (animated) "◇" else "◇",
            color = color,
            fontSize = 17.sp,
            fontWeight = if (keyframeAtPlayhead) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

@Composable
fun CompactNumberField(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    decimals: Int = 2,
    min: Float = -100000f,
    max: Float = 100000f,
    enabled: Boolean = true,
) {
    fun format(v: Float): String = if (decimals <= 0) v.roundToInt().toString() else String.format(Locale.US, "%.${decimals}f", v)
    var focused by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf(format(value)) }
    LaunchedEffect(value, focused) {
        if (!focused) text = format(value)
    }
    fun commit() {
        val parsed = text.trim().replace(',', '.').toFloatOrNull()
        if (parsed != null) {
            val clamped = parsed.coerceIn(min, max)
            onValueChange(clamped)
            text = format(clamped)
        } else {
            text = format(value)
        }
    }
    BasicTextField(
        value = text,
        onValueChange = { newText ->
            text = newText
            val parsed = newText.trim().replace(',', '.').toFloatOrNull()
            if (parsed != null) onValueChange(parsed.coerceIn(min, max))
        },
        enabled = enabled,
        singleLine = true,
        textStyle = TextStyle(
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            textAlign = TextAlign.End,
        ),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { commit() }),
        modifier = modifier
            .width(72.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .onFocusChanged { state ->
                if (focused && !state.isFocused) commit()
                focused = state.isFocused
            }
            .padding(horizontal = 8.dp, vertical = 6.dp),
    )
}

/**
 * Slider + numeric field + optional keyframe diamond. [animated]/[keyframeAtPlayhead]
 * describe the channel so the diamond reflects real keyframe state.
 */
@Composable
fun ValueSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    decimals: Int = 2,
    unit: String = "",
    enabled: Boolean = true,
    showSlider: Boolean = true,
    keyframe: KeyframeUiState? = null,
    onKeyframeClick: (() -> Unit)? = null,
) {
    val display = if (decimals <= 0) value.roundToInt().toString() else String.format(Locale.US, "%.${decimals}f", value)
    Column(modifier = modifier.fillMaxWidth().padding(vertical = 1.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (unit.isNotEmpty()) {
                Text(unit, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(4.dp))
            }
            CompactNumberField(
                value = value,
                onValueChange = onChange,
                decimals = decimals,
                min = range.start - (range.endInclusive - range.start) * 4f,
                max = range.endInclusive + (range.endInclusive - range.start) * 4f,
                enabled = enabled,
            )
            if (keyframe != null && onKeyframeClick != null) {
                KeyframeDiamond(
                    animated = keyframe.animated,
                    keyframeAtPlayhead = keyframe.atPlayhead,
                    onClick = onKeyframeClick,
                )
            } else {
                Spacer(Modifier.width(4.dp))
            }
        }
        if (showSlider) {
            Slider(
                value = value.coerceIn(range.start, range.endInclusive),
                onValueChange = onChange,
                valueRange = range,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth().height(28.dp),
            )
        }
    }
}

data class KeyframeUiState(val animated: Boolean, val atPlayhead: Boolean)

@Composable
fun SwitchRow(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
            if (description != null) {
                Text(description, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun ChipRow(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        options.forEachIndexed { index, label ->
            FilterChip(
                selected = index == selectedIndex,
                onClick = { onSelect(index) },
                label = { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
            )
        }
    }
}

@Composable
fun KeyedChipRow(
    options: List<Pair<String, String>>,
    selectedKey: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        options.forEach { (key, label) ->
            FilterChip(
                selected = key == selectedKey,
                onClick = { onSelect(key) },
                label = { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
            )
        }
    }
}

private val SwatchColors = listOf(
    "#FFFFFFFF", "#FF0B0D14", "#FF8B5CF6", "#FF22D3EE", "#FFFFB547", "#FFD946EF",
    "#FFFF6577", "#FF5CE39B", "#FF54A7FF", "#FFF97316", "#FFF472B6", "#FF94A3B8",
)

@Composable
fun HexColorField(
    label: String,
    hex: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    showSwatches: Boolean = true,
) {
    var focused by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf(hex.uppercase(Locale.US)) }
    LaunchedEffect(hex, focused) {
        if (!focused) text = hex.uppercase(Locale.US)
    }
    fun commit() {
        val raw = text.trim().removePrefix("#").uppercase(Locale.US)
        val normalized = when (raw.length) {
            6 -> "#FF$raw"
            8 -> "#$raw"
            else -> null
        }
        if (normalized != null && normalized.all { it.isDigit() || it in 'A'..'F' || it == '#' }) {
            onChange(normalized)
            text = normalized
        } else {
            text = hex.uppercase(Locale.US)
        }
    }
    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(colorHexToCompose(hex)),
            )
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
            BasicTextField(
                value = text,
                onValueChange = { text = it.uppercase(Locale.US) },
                singleLine = true,
                textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, textAlign = TextAlign.End),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { commit() }),
                modifier = Modifier
                    .width(108.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                    .onFocusChanged { state ->
                        if (focused && !state.isFocused) commit()
                        focused = state.isFocused
                    }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
        if (showSwatches) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SwatchColors.forEach { swatch ->
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(RoundedCornerShape(50))
                            .background(colorHexToCompose(swatch))
                            .clickable { onChange(swatch) },
                    )
                }
            }
        }
    }
}

@Composable
fun MiniActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    active: Boolean = false,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(9.dp),
        color = if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        contentColor = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
        )
    }
}
