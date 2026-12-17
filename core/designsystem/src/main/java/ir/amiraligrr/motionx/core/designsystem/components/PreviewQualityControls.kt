package ir.amiraligrr.motionx.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.amiraligrr.motionx.core.model.PreviewQualityPreset
import ir.amiraligrr.motionx.core.model.PreviewQualityPresets
import ir.amiraligrr.motionx.core.model.PreviewQualitySettings
import ir.amiraligrr.motionx.core.model.PreviewRuntimeStats
import ir.amiraligrr.motionx.core.model.RenderBudgetCalculator
import java.util.Locale
import kotlin.math.roundToInt

val PreviewQualityPreset.label: String
    get() = when (this) {
        PreviewQualityPreset.AUTO -> "Auto"
        PreviewQualityPreset.ULTRA_LOW -> "Ultra Low"
        PreviewQualityPreset.LOW -> "Low"
        PreviewQualityPreset.MEDIUM -> "Medium"
        PreviewQualityPreset.HIGH -> "High"
        PreviewQualityPreset.ULTRA -> "Ultra"
    }

fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}

/** Preset chips shared by the main-screen quality section and the 3D editor. */
@Composable
fun PreviewQualityPresetSelector(
    selected: PreviewQualityPreset,
    onSelect: (PreviewQualityPreset) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            PreviewQualityPreset.entries.take(3).forEach { preset ->
                FilterChip(
                    selected = selected == preset,
                    onClick = { onSelect(preset) },
                    label = { Text(preset.label, maxLines = 1, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            PreviewQualityPreset.entries.drop(3).forEach { preset ->
                FilterChip(
                    selected = selected == preset,
                    onClick = { onSelect(preset) },
                    label = { Text(preset.label, maxLines = 1, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }
    }
}

@Composable
private fun QualitySliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    enabled: Boolean = true,
    onChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                valueText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            steps = steps,
            enabled = enabled,
            modifier = Modifier.height(34.dp),
        )
    }
}

/** Advanced preview-only knobs. Disabled in Auto because Auto manages them adaptively. */
@Composable
fun PreviewQualityAdvancedControls(
    settings: PreviewQualitySettings,
    enabled: Boolean = settings.preset != PreviewQualityPreset.AUTO,
    onChange: (PreviewQualitySettings) -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = settings.sanitized()
    Column(modifier = modifier.fillMaxWidth()) {
        if (!enabled) {
            Text(
                "Auto mode adapts resolution scale and quality level from real measured FPS. Choose a fixed preset to edit advanced settings.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .padding(10.dp),
            )
            Spacer(Modifier.height(8.dp))
        }
        QualitySliderRow(
            label = "Viewport resolution scale",
            valueText = "${(s.resolutionScale * 100).roundToInt()}%",
            value = s.resolutionScale,
            range = 0.25f..1f,
            enabled = enabled,
            onChange = { onChange(s.copy(resolutionScale = it)) },
        )
        QualitySliderRow(
            label = "Texture resolution",
            valueText = "${s.textureResolution} px",
            value = s.textureResolution.toFloat(),
            range = 256f..4096f,
            steps = 3,
            enabled = enabled,
            onChange = { v ->
                val choices = listOf(256, 512, 1024, 2048, 4096)
                val nearest = choices.minByOrNull { kotlin.math.abs(it - v) } ?: 1024
                onChange(s.copy(textureResolution = nearest))
            },
        )
        QualitySliderRow(
            label = "Shadow quality",
            valueText = when (s.shadowQuality) {
                0 -> "Off"
                else -> "${RenderBudgetCalculator.SHADOW_SIZES[s.shadowQuality]} px map"
            },
            value = s.shadowQuality.toFloat(),
            range = 0f..4f,
            steps = 3,
            enabled = enabled,
            onChange = { onChange(s.copy(shadowQuality = it.roundToInt())) },
        )
        QualitySliderRow(
            label = "Anti-aliasing",
            valueText = when (s.antiAliasing) {
                0 -> "Off"
                1 -> "FXAA"
                else -> "2× SSAA + FXAA"
            },
            value = s.antiAliasing.toFloat(),
            range = 0f..2f,
            steps = 1,
            enabled = enabled,
            onChange = { onChange(s.copy(antiAliasing = it.roundToInt())) },
        )
        QualitySliderRow(
            label = "Ambient occlusion",
            valueText = when (s.ambientOcclusion) {
                0 -> "Off"
                1 -> "Low (4 samples)"
                else -> "High (8 samples)"
            },
            value = s.ambientOcclusion.toFloat(),
            range = 0f..2f,
            steps = 1,
            enabled = enabled,
            onChange = { onChange(s.copy(ambientOcclusion = it.roundToInt())) },
        )
        QualitySliderRow(
            label = "Reflection quality",
            valueText = when (s.reflectionQuality) {
                0 -> "Off"
                1 -> "Basic"
                2 -> "Roughness-aware"
                else -> "Enhanced"
            },
            value = s.reflectionQuality.toFloat(),
            range = 0f..3f,
            steps = 2,
            enabled = enabled,
            onChange = { onChange(s.copy(reflectionQuality = it.roundToInt())) },
        )
        QualitySliderRow(
            label = "Lighting quality",
            valueText = when (s.lightingQuality) {
                1 -> "Fast Lambert"
                2 -> "Full PBR"
                else -> "PBR+"
            },
            value = s.lightingQuality.toFloat(),
            range = 1f..3f,
            steps = 1,
            enabled = enabled,
            onChange = { onChange(s.copy(lightingQuality = it.roundToInt())) },
        )
        QualitySliderRow(
            label = "Maximum preview FPS",
            valueText = "${s.maxPreviewFps} fps",
            value = s.maxPreviewFps.toFloat(),
            range = 15f..120f,
            enabled = enabled,
            onChange = { onChange(s.copy(maxPreviewFps = (it / 5f).roundToInt() * 5)) },
        )
        QualitySliderRow(
            label = "Particle quality",
            valueText = if (s.particleQuality == 0) "Off" else "${RenderBudgetCalculator.PARTICLE_COUNTS[s.particleQuality]} particles",
            value = s.particleQuality.toFloat(),
            range = 0f..3f,
            steps = 2,
            enabled = enabled,
            onChange = { onChange(s.copy(particleQuality = it.roundToInt())) },
        )
        QualitySliderRow(
            label = "Motion blur quality",
            valueText = if (s.motionBlurQuality == 0) "Off" else "${RenderBudgetCalculator.MOTION_BLUR_SAMPLES[s.motionBlurQuality]} temporal samples",
            value = s.motionBlurQuality.toFloat(),
            range = 0f..4f,
            steps = 3,
            enabled = enabled,
            onChange = { onChange(s.copy(motionBlurQuality = it.roundToInt())) },
        )
        QualitySliderRow(
            label = "Effect rendering quality",
            valueText = "Level ${s.effectQuality} · ${RenderBudgetCalculator.EFFECT_SAMPLES[s.effectQuality]} taps",
            value = s.effectQuality.toFloat(),
            range = 0f..4f,
            steps = 3,
            enabled = enabled,
            onChange = { onChange(s.copy(effectQuality = it.roundToInt())) },
        )
    }
}

/** Status summary using only real measured values (or explicit placeholders). */
@Composable
fun PreviewQualityStatusCard(
    settings: PreviewQualitySettings,
    stats: PreviewRuntimeStats?,
    modifier: Modifier = Modifier,
) {
    val s = settings.sanitized()
    val budget = RenderBudgetCalculator.budget(s, 1080, 800, 1f)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f))
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("Preview quality", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Text(
                s.preset.label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            if (stats == null) {
                "No 3D preview rendered yet. FPS, active resolution and memory appear here after a real preview session."
            } else {
                val statusText = when (stats.status) {
                    "smooth" -> "Smooth"
                    "stable" -> "Stable"
                    "constrained" -> "Constrained"
                    "warming" -> "Measuring…"
                    else -> stats.status
                }
                "Measured FPS: ${String.format(Locale.US, "%.1f", stats.fps)} · Frame: ${String.format(Locale.US, "%.1f", stats.frameTimeMs)} ms\n" +
                    "Rendered resolution: ${stats.renderWidth}×${stats.renderHeight}" +
                    (stats.effectivePreset?.let { " · Effective preset: ${it.label}" } ?: "") + "\n" +
                    "Status: $statusText · Used heap: ${formatBytes(stats.memoryUsedBytes)}"
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Estimated preview GPU targets ~${formatBytes(budget.estimationBytes)} at 1080×800 · FPS cap ${s.maxPreviewFps}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Final export quality is fixed and never affected by preview quality.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
        )
    }
}
