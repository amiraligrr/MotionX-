package ir.amiraligrr.motionx.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class PreviewQualityPreset { AUTO, ULTRA_LOW, LOW, MEDIUM, HIGH, ULTRA }

/**
 * Preview-only rendering preferences. Final export never reads these values: it
 * always renders with its own fixed high-quality configuration. Field ranges:
 *  - resolutionScale: 0.25..1.0
 *  - textureResolution: 256..4096
 *  - shadowQuality: 0..4 (off, 512, 1024, 2048, 4096 shadow map)
 *  - antiAliasing: 0..2 (off, FXAA, 2x supersampled + FXAA)
 *  - ambientOcclusion: 0..2 (off, low, high)
 *  - reflectionQuality: 0..3
 *  - lightingQuality: 1..3
 *  - maxPreviewFps: 15..120
 *  - particleQuality: 0..3
 *  - motionBlurQuality: 0..4 (1, 2, 4, 8, 12 shutter samples)
 *  - effectQuality: 0..4 (effect sample loops)
 */
@Serializable
data class PreviewQualitySettings(
    val preset: PreviewQualityPreset = PreviewQualityPreset.AUTO,
    val resolutionScale: Float = 0.75f,
    val textureResolution: Int = 1024,
    val shadowQuality: Int = 2,
    val antiAliasing: Int = 1,
    val ambientOcclusion: Int = 1,
    val reflectionQuality: Int = 1,
    val lightingQuality: Int = 2,
    val maxPreviewFps: Int = 60,
    val particleQuality: Int = 1,
    val motionBlurQuality: Int = 1,
    val effectQuality: Int = 2,
) {
    fun sanitized(): PreviewQualitySettings = copy(
        resolutionScale = resolutionScale.coerceIn(0.25f, 1f),
        textureResolution = textureResolution.coerceIn(256, 4096),
        shadowQuality = shadowQuality.coerceIn(0, 4),
        antiAliasing = antiAliasing.coerceIn(0, 2),
        ambientOcclusion = ambientOcclusion.coerceIn(0, 2),
        reflectionQuality = reflectionQuality.coerceIn(0, 3),
        lightingQuality = lightingQuality.coerceIn(1, 3),
        maxPreviewFps = maxPreviewFps.coerceIn(15, 120),
        particleQuality = particleQuality.coerceIn(0, 3),
        motionBlurQuality = motionBlurQuality.coerceIn(0, 4),
        effectQuality = effectQuality.coerceIn(0, 4),
    )
}

object PreviewQualityPresets {

    fun settingsFor(preset: PreviewQualityPreset): PreviewQualitySettings = when (preset) {
        PreviewQualityPreset.AUTO -> PreviewQualitySettings(preset = PreviewQualityPreset.AUTO)
        PreviewQualityPreset.ULTRA_LOW -> PreviewQualitySettings(
            preset = PreviewQualityPreset.ULTRA_LOW,
            resolutionScale = 0.35f,
            textureResolution = 256,
            shadowQuality = 0,
            antiAliasing = 0,
            ambientOcclusion = 0,
            reflectionQuality = 0,
            lightingQuality = 1,
            maxPreviewFps = 30,
            particleQuality = 0,
            motionBlurQuality = 0,
            effectQuality = 0,
        )
        PreviewQualityPreset.LOW -> PreviewQualitySettings(
            preset = PreviewQualityPreset.LOW,
            resolutionScale = 0.5f,
            textureResolution = 512,
            shadowQuality = 1,
            antiAliasing = 0,
            ambientOcclusion = 0,
            reflectionQuality = 0,
            lightingQuality = 1,
            maxPreviewFps = 30,
            particleQuality = 1,
            motionBlurQuality = 1,
            effectQuality = 1,
        )
        PreviewQualityPreset.MEDIUM -> PreviewQualitySettings(
            preset = PreviewQualityPreset.MEDIUM,
            resolutionScale = 0.75f,
            textureResolution = 1024,
            shadowQuality = 2,
            antiAliasing = 1,
            ambientOcclusion = 1,
            reflectionQuality = 1,
            lightingQuality = 2,
            maxPreviewFps = 60,
            particleQuality = 1,
            motionBlurQuality = 1,
            effectQuality = 2,
        )
        PreviewQualityPreset.HIGH -> PreviewQualitySettings(
            preset = PreviewQualityPreset.HIGH,
            resolutionScale = 0.9f,
            textureResolution = 2048,
            shadowQuality = 3,
            antiAliasing = 1,
            ambientOcclusion = 1,
            reflectionQuality = 2,
            lightingQuality = 2,
            maxPreviewFps = 60,
            particleQuality = 2,
            motionBlurQuality = 2,
            effectQuality = 3,
        )
        PreviewQualityPreset.ULTRA -> PreviewQualitySettings(
            preset = PreviewQualityPreset.ULTRA,
            resolutionScale = 1f,
            textureResolution = 4096,
            shadowQuality = 4,
            antiAliasing = 2,
            ambientOcclusion = 2,
            reflectionQuality = 3,
            lightingQuality = 3,
            maxPreviewFps = 120,
            particleQuality = 3,
            motionBlurQuality = 4,
            effectQuality = 4,
        )
    }

    fun nextHigher(preset: PreviewQualityPreset): PreviewQualityPreset? = when (preset) {
        PreviewQualityPreset.AUTO -> null
        PreviewQualityPreset.ULTRA_LOW -> PreviewQualityPreset.LOW
        PreviewQualityPreset.LOW -> PreviewQualityPreset.MEDIUM
        PreviewQualityPreset.MEDIUM -> PreviewQualityPreset.HIGH
        PreviewQualityPreset.HIGH -> PreviewQualityPreset.ULTRA
        PreviewQualityPreset.ULTRA -> null
    }

    fun nextLower(preset: PreviewQualityPreset): PreviewQualityPreset? = when (preset) {
        PreviewQualityPreset.AUTO -> null
        PreviewQualityPreset.ULTRA_LOW -> null
        PreviewQualityPreset.LOW -> PreviewQualityPreset.ULTRA_LOW
        PreviewQualityPreset.MEDIUM -> PreviewQualityPreset.LOW
        PreviewQualityPreset.HIGH -> PreviewQualityPreset.MEDIUM
        PreviewQualityPreset.ULTRA -> PreviewQualityPreset.HIGH
    }

    fun ranking(preset: PreviewQualityPreset): Int = when (preset) {
        PreviewQualityPreset.ULTRA_LOW -> 0
        PreviewQualityPreset.LOW -> 1
        PreviewQualityPreset.MEDIUM -> 2
        PreviewQualityPreset.HIGH -> 3
        PreviewQualityPreset.ULTRA -> 4
        PreviewQualityPreset.AUTO -> 2
    }

    /**
     * Final export is always independent from preview quality: it keeps full
     * resolution, maximum shadow/texture/effect quality and real motion-blur
     * sampling regardless of which preview preset (or Auto reduction) is active.
     */
    fun exportQuality(): PreviewQualitySettings = PreviewQualitySettings(
        preset = PreviewQualityPreset.ULTRA,
        resolutionScale = 1f,
        textureResolution = 4096,
        shadowQuality = 4,
        antiAliasing = 1,
        ambientOcclusion = 2,
        reflectionQuality = 3,
        lightingQuality = 3,
        maxPreviewFps = 120,
        particleQuality = 3,
        motionBlurQuality = 3,
        effectQuality = 4,
    )
}

/** Device tier used to seed Auto mode before live FPS measurements arrive. */
enum class DevicePerformanceTier { LOW, MID, HIGH }

/**
 * Concrete numbers derived from [PreviewQualitySettings] for a viewport. The renderer
 * only consumes this budget, and it is also used to compute the estimated GPU memory
 * label shown on the main screen (clearly marked as an estimate).
 */
data class RenderBudget(
    val renderWidth: Int,
    val renderHeight: Int,
    val supersample: Int,
    val shadowMapSize: Int,
    val shadowPcfRadius: Int,
    val fxaa: Boolean,
    val aoSamples: Int,
    val effectSampleLimit: Int,
    val motionBlurSamples: Int,
    val particleCount: Int,
    val textureLimit: Int,
    val shadowSoftness: Float,
    val lightingLevel: Int,
    val reflectionLevel: Int,
    val maxFps: Int,
    val estimationBytes: Long,
) {
    /** A monotonic proxy for GPU work used in tests and status copy. */
    val workloadScore: Double
        get() {
            val pixels = renderWidth.toDouble() * renderHeight.toDouble()
            val shadowFactor = if (shadowMapSize > 0) 1.0 + (shadowMapSize * shadowMapSize) / (pixels.coerceAtLeast(1.0)) * 0.15 else 1.0
            val aoFactor = 1.0 + aoSamples * 0.12
            val effectFactor = 1.0 + effectSampleLimit / 64.0
            val mbFactor = 1.0 + (motionBlurSamples - 1) * 0.45
            val ssFactor = (supersample * supersample).toDouble()
            val lightsFactor = 1.0 + (lightingLevel - 1) * 0.12 + reflectionLevel * 0.05
            return pixels * ssFactor * shadowFactor * aoFactor * effectFactor * mbFactor * lightsFactor
        }
}

object RenderBudgetCalculator {

    val SHADOW_SIZES = intArrayOf(0, 512, 1024, 2048, 4096)
    val AO_SAMPLES = intArrayOf(0, 4, 8)
    val EFFECT_SAMPLES = intArrayOf(6, 10, 14, 18, 26)
    val MOTION_BLUR_SAMPLES = intArrayOf(1, 2, 4, 8, 12)
    val PARTICLE_COUNTS = intArrayOf(0, 64, 160, 320)

    fun budget(
        settings: PreviewQualitySettings,
        viewportWidth: Int,
        viewportHeight: Int,
        shadowSoftness: Float = 1f,
    ): RenderBudget {
        val s = settings.sanitized()
        val supersample = if (s.antiAliasing >= 2) 2 else 1
        val scale = s.resolutionScale * supersample
        val width = (viewportWidth.coerceAtLeast(1) * scale).toInt().coerceAtLeast(32)
        val height = (viewportHeight.coerceAtLeast(1) * scale).toInt().coerceAtLeast(32)
        val shadow = SHADOW_SIZES[s.shadowQuality]
        val particles = PARTICLE_COUNTS[s.particleQuality]
        // Estimated GPU render-target memory: scene color+depth, ping-pong+aux RGBA8,
        // AO buffer if enabled, shadow depth map and particle vertex buffer headroom.
        val pixels = width.toLong() * height.toLong()
        val targetBytesPerPixel = 4L * 4L + 4L + 4L // color(4) + depth(4) + ping(1) + pong/aux(2)
        val textureBudget = when {
            s.textureResolution <= 256 -> 2L * 1024 * 1024
            s.textureResolution <= 512 -> 6L * 1024 * 1024
            s.textureResolution <= 1024 -> 16L * 1024 * 1024
            s.textureResolution <= 2048 -> 48L * 1024 * 1024
            else -> 128L * 1024 * 1024
        }
        val estimate = pixels * targetBytesPerPixel +
            shadow.toLong() * shadow.toLong() * 4L +
            textureBudget +
            particles.toLong() * 32L
        return RenderBudget(
            renderWidth = width,
            renderHeight = height,
            supersample = supersample,
            shadowMapSize = shadow,
            shadowPcfRadius = if (s.shadowQuality >= 3) 2 else 1,
            fxaa = s.antiAliasing >= 1,
            aoSamples = AO_SAMPLES[s.ambientOcclusion],
            effectSampleLimit = EFFECT_SAMPLES[s.effectQuality],
            motionBlurSamples = MOTION_BLUR_SAMPLES[s.motionBlurQuality],
            particleCount = particles,
            textureLimit = s.textureResolution,
            shadowSoftness = shadowSoftness.coerceIn(0.2f, 3f),
            lightingLevel = s.lightingQuality,
            reflectionLevel = s.reflectionQuality,
            maxFps = s.maxPreviewFps,
            estimationBytes = estimate,
        )
    }
}

/**
 * Auto preview quality controller. Works in fixed 1-second measurement windows and
 * only changes quality when the measured FPS crosses thresholds for sustained
 * periods. Downgrades are fast (protect interactivity); upgrades require headroom
 * and a cooldown (prevents oscillation between neighbouring presets).
 */
class AdaptivePreviewController(
    initialPreset: PreviewQualityPreset = PreviewQualityPreset.MEDIUM,
    private val minPreset: PreviewQualityPreset = PreviewQualityPreset.ULTRA_LOW,
    private val maxPreset: PreviewQualityPreset = PreviewQualityPreset.ULTRA,
    private val targetFps: Float = 55f,
    private val windowMs: Long = 1_000L,
    private val downgradeCooldownMs: Long = 2_000L,
    private val upgradeCooldownMs: Long = 6_000L,
    private val upgradeHoldWindows: Int = 3,
) {
    data class Decision(
        val preset: PreviewQualityPreset,
        val resolutionScale: Float,
        val changed: Boolean,
        val reason: String,
        val measuredFps: Float,
    )

    var preset: PreviewQualityPreset = initialPreset
        private set
    var resolutionScale: Float = 1f
        private set

    private var windowStartMs: Long = -1L
    private var framesInWindow: Int = 0
    private var lastDowngradeMs: Long = Long.MIN_VALUE / 4
    private var lastChangeMs: Long = Long.MIN_VALUE / 4
    private var headroomWindows: Int = 0
    private var lastDemotedAtMs = mutableMapOf<PreviewQualityPreset, Long>()
    private var lastMeasuredFps: Float = 0f

    fun reset(nowMs: Long) {
        windowStartMs = -1L
        framesInWindow = 0
        headroomWindows = 0
        lastChangeMs = nowMs - upgradeCooldownMs
        lastDowngradeMs = nowMs - downgradeCooldownMs
        lastDemotedAtMs = mutableMapOf()
        lastMeasuredFps = 0f
    }

    fun currentDecision(): Decision =
        Decision(preset, resolutionScale, false, "steady", lastMeasuredFps)

    /** Feed one rendered frame timestamp (monotonic ms). Returns a decision when the window closes. */
    fun onFrame(nowMs: Long): Decision {
        if (windowStartMs < 0L) {
            windowStartMs = nowMs
            framesInWindow = 0
            return currentDecision()
        }
        framesInWindow++
        val elapsed = nowMs - windowStartMs
        if (elapsed < windowMs) return currentDecision()
        val fps = framesInWindow * 1000f / elapsed
        lastMeasuredFps = fps
        framesInWindow = 0
        windowStartMs = nowMs

        val current = preset
        val lowThreshold = targetFps * 0.68f
        if (fps < lowThreshold) {
            headroomWindows = 0
            if (nowMs - lastDowngradeMs >= downgradeCooldownMs) {
                val lowerPreset = PreviewQualityPresets.nextLower(current)
                if (resolutionScale > 0.51f) {
                    resolutionScale = (resolutionScale - 0.15f).coerceAtLeast(0.5f)
                    lastDowngradeMs = nowMs
                    lastChangeMs = nowMs
                    return Decision(preset, resolutionScale, true, "fps_low_scale", fps)
                }
                if (lowerPreset != null && PreviewQualityPresets.ranking(lowerPreset) >= PreviewQualityPresets.ranking(minPreset)) {
                    resolutionScale = 1f
                    preset = lowerPreset
                    lastDemotedAtMs[lowerPreset] = nowMs
                    lastDowngradeMs = nowMs
                    lastChangeMs = nowMs
                    return Decision(preset, resolutionScale, true, "fps_low", fps)
                }
            }
            return Decision(preset, resolutionScale, false, "fps_low_hold", fps)
        }

        val highThreshold = targetFps * 0.92f
        if (fps >= highThreshold) {
            headroomWindows++
        } else {
            headroomWindows = 0
        }

        if (headroomWindows >= upgradeHoldWindows && nowMs - lastChangeMs >= upgradeCooldownMs) {
            headroomWindows = 0
            if (resolutionScale < 0.999f) {
                val restored = (resolutionScale + 0.15f).coerceAtMost(1f)
                resolutionScale = restored
                lastChangeMs = nowMs
                return Decision(preset, resolutionScale, true, "fps_headroom_scale", fps)
            }
            val higher = PreviewQualityPresets.nextHigher(current)
            if (higher != null && PreviewQualityPresets.ranking(higher) <= PreviewQualityPresets.ranking(maxPreset)) {
                val demotedAt = lastDemotedAtMs[higher] ?: Long.MIN_VALUE / 4
                if (nowMs - demotedAt >= upgradeCooldownMs * 2) {
                    preset = higher
                    lastChangeMs = nowMs
                    return Decision(preset, resolutionScale, true, "fps_headroom_preset", fps)
                }
            }
        }
        return Decision(preset, resolutionScale, false, "steady", fps)
    }
}

data class PreviewRuntimeStats(
    val fps: Float = 0f,
    val frameTimeMs: Float = 0f,
    val renderWidth: Int = 0,
    val renderHeight: Int = 0,
    val activePreset: PreviewQualityPreset = PreviewQualityPreset.AUTO,
    val effectivePreset: PreviewQualityPreset? = null,
    val autoResolutionScale: Float = 1f,
    val status: String = "idle",
    val memoryEstimateBytes: Long = 0L,
    val memoryUsedBytes: Long = 0L,
    val updatedAtMs: Long = 0L,
)
