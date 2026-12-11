package ir.amiraligrr.motionx.engine.effects

import androidx.media3.common.Effect
import androidx.media3.effect.GaussianBlur
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Effects
import ir.amiraligrr.motionx.core.model.EffectInstance
import ir.amiraligrr.motionx.core.model.MotionXProject
import ir.amiraligrr.motionx.core.model.TimelineClip
import ir.amiraligrr.motionx.core.model.WatermarkCorner
import java.util.UUID

object Media3Effects {

    /** Converts the effect stack of one clip to an ordered Media3 effect list. */
    fun clipEffects(clip: TimelineClip): List<Effect> = forInstances(clip.effects)

    /** Composition-wide effects: text, watermark and adjustment-layer style grades. */
    fun compositionEffects(
        project: MotionXProject,
        showWatermark: Boolean,
        watermarkCorner: WatermarkCorner,
        includeText: Boolean = true,
    ): Effects {
        val effects = mutableListOf<Effect>()
        val overlays = mutableListOf<TextureOverlay>()
        if (includeText) {
            overlays += CompositionOverlays.textOverlays(project)
        }
        if (showWatermark) {
            overlays += CompositionOverlays.watermarkOverlay(
                width = project.canvas.width,
                height = project.canvas.height,
                corner = watermarkCorner,
            )
        }
        if (overlays.isNotEmpty()) {
            effects += OverlayEffect(overlays)
        }
        effects += forInstances(project.globalEffects)
        return Effects(emptyList(), effects)
    }

    fun forInstances(instances: List<EffectInstance>): List<Effect> {
        val result = mutableListOf<Effect>()
        instances.forEach { instance ->
            if (!instance.enabled) return@forEach
            val definition = EffectCatalog.find(instance.typeId)

            if (instance.typeId.startsWith("motionx.filter.")) {
                result += MotionXColorMatrixEffect(instance)
                val preset = EffectCatalog.filtersList.firstOrNull {
                    "motionx.filter.${it.id}" == instance.typeId
                } ?: return@forEach
                val amount = instance.params["amount"] ?: 1f
                val vignette = preset.values["vignette"] ?: 0f
                val grain = preset.values["grain"] ?: 0f
                if (vignette > 0f) {
                    result += MotionXShaderEffect(
                        instance.copy(
                            id = "${instance.id}-vignette",
                            typeId = "motionx.color.vignette",
                            params = mapOf("value" to vignette * amount),
                            colors = mapOf("color" to "#FF000000"),
                            keyframes = emptyMap(),
                        ),
                        RenderKind.TEXTURE,
                    )
                }
                if (grain > 0f) {
                    result += MotionXShaderEffect(
                        instance.copy(
                            id = "${instance.id}-grain",
                            typeId = "motionx.color.grain",
                            params = mapOf("value" to grain * amount, "scale" to 1f, "speed" to 1f),
                            keyframes = emptyMap(),
                        ),
                        RenderKind.TEXTURE,
                    )
                }
                return@forEach
            }

            if (definition == null) return@forEach

            when (definition.renderKind) {
                RenderKind.COLOR_MATRIX -> result += MotionXColorMatrixEffect(instance)
                RenderKind.GAUSSIAN_BLUR -> {
                    val amount = instance.valueAt("value", 0L, instance.params["value"] ?: 0f)
                    if (amount > 0.01f) {
                        result += GaussianBlur((amount * 24f).coerceIn(0.5f, 24f))
                    }
                }
                RenderKind.GLOW -> {
                    if (instance.typeId == "motionx.glow.deep") {
                        result += MotionXShaderEffect(instance, RenderKind.GLOW, passScale = 0.55f, passIntensity = 0.55f)
                        result += MotionXShaderEffect(instance, RenderKind.GLOW, passScale = 1.1f, passIntensity = 0.4f)
                        result += MotionXShaderEffect(instance, RenderKind.GLOW, passScale = 1.8f, passIntensity = 0.25f)
                    } else {
                        result += MotionXShaderEffect(instance, RenderKind.GLOW)
                    }
                }
                RenderKind.LIGHT -> result += MotionXShaderEffect(instance, RenderKind.LIGHT)
                RenderKind.TEXTURE -> result += MotionXShaderEffect(instance, RenderKind.TEXTURE)
                RenderKind.WARP -> result += MotionXShaderEffect(instance, RenderKind.WARP)
                RenderKind.SPECTRAL -> result += MotionXShaderEffect(instance, RenderKind.SPECTRAL)
                RenderKind.TRANSFORM -> result += MotionXTransformEffect(instance)
                RenderKind.TRANSITION,
                RenderKind.THREE_D,
                RenderKind.ROTO,
                RenderKind.ADJUSTMENT -> Unit
            }
        }
        return result
    }

    fun adjustmentLayerEffect(
        effects: List<EffectInstance>,
        startMs: Long,
        endMs: Long,
    ): List<Effect> {
        // Adjustment layers are rendered as composition-wide effects gated by time.
        return forInstances(
            effects.map { effect ->
                effect.copy(
                    id = if (effect.id.isBlank()) UUID.randomUUID().toString() else effect.id,
                    startMs = startMs,
                    endMs = endMs,
                )
            }
        )
    }
}
