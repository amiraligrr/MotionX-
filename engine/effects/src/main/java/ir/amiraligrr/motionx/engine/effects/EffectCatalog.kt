package ir.amiraligrr.motionx.engine.effects

import ir.amiraligrr.motionx.core.model.BlendMode
import ir.amiraligrr.motionx.core.model.EffectInstance
import ir.amiraligrr.motionx.core.model.MaskConfig
import java.util.UUID

enum class EffectCategory(val id: String, val displayName: String) {
    COLOR("color", "Color"),
    FILTER("filter", "Filters"),
    GLOW("glow", "Glow"),
    LIGHTING("lighting", "Lighting"),
    TEXTURE("texture", "Texture"),
    WARP("warp", "Warp"),
    SHAKE("shake", "Shake"),
    PANNING("panning", "Panning"),
    TRANSITION("transition", "Transitions"),
    THREE_D("3d", "3D"),
    ROTO("roto", "Roto brush"),
    ADJUSTMENT("adjustment", "Adjustment layer"),
}

enum class RenderKind {
    COLOR_MATRIX,
    GAUSSIAN_BLUR,
    GLOW,
    LIGHT,
    TEXTURE,
    WARP,
    SPECTRAL,
    TRANSFORM,
    TRANSITION,
    THREE_D,
    ROTO,
    ADJUSTMENT,
}

enum class ReleaseState { AVAILABLE, BETA, PLANNED }

data class EffectParameter(
    val key: String,
    val label: String,
    val min: Float,
    val max: Float,
    val default: Float,
    val step: Float = 0.01f,
    val colorParameter: Boolean = false,
)

data class EffectDefinition(
    val typeId: String,
    val name: String,
    val category: EffectCategory,
    val renderKind: RenderKind,
    val parameters: List<EffectParameter>,
    val defaultColors: Map<String, String> = emptyMap(),
    val premium: Boolean = false,
    val releaseState: ReleaseState = ReleaseState.AVAILABLE,
    val description: String = "",
) {
    fun defaultParams(): Map<String, Float> = parameters.associate { it.key to it.default }
    fun param(key: String): EffectParameter? = parameters.firstOrNull { it.key == key }
}

data class FilterPreset(
    val id: String,
    val name: String,
    val premium: Boolean,
    val values: Map<String, Float>,
    val colors: Map<String, String> = emptyMap(),
)

object EffectCatalog {

    private fun p(
        key: String,
        label: String,
        min: Float,
        max: Float,
        default: Float,
        step: Float = 0.01f,
    ) = EffectParameter(key, label, min, max, default, step)

    private val intensity = p("intensity", "Intensity", 0f, 1f, 0.5f)
    private val opacity = p("opacity", "Opacity", 0f, 1f, 0.85f)
    private val radius = p("radius", "Radius", 0f, 1f, 0.4f)
    private val threshold = p("threshold", "Threshold", 0f, 1f, 0.55f)
    private val spread = p("spread", "Spread", 0f, 1f, 0.5f)
    private val color = EffectParameter("color", "Color", 0f, 1f, 0f, colorParameter = true)
    private val speed = p("speed", "Speed", 0f, 3f, 1f)
    private val scale = p("scale", "Scale", 0.1f, 4f, 1f)
    private val rotation = p("rotation", "Rotation", -180f, 180f, 0f, 1f)
    private val seed = p("seed", "Seed", 0f, 100f, 7f, 1f)
    private val positionX = p("positionX", "Position X", -1f, 1f, 0f)
    private val positionY = p("positionY", "Position Y", -1f, 1f, 0f)
    private val direction = p("direction", "Direction", -180f, 180f, 0f, 1f)

    private val colorTools: List<EffectDefinition> = listOf(
        EffectDefinition("motionx.color.brightness", "Brightness", EffectCategory.COLOR, RenderKind.COLOR_MATRIX, listOf(p("value", "Value", -1f, 1f, 0f))),
        EffectDefinition("motionx.color.contrast", "Contrast", EffectCategory.COLOR, RenderKind.COLOR_MATRIX, listOf(p("value", "Value", -1f, 1f, 0f))),
        EffectDefinition("motionx.color.exposure", "Exposure", EffectCategory.COLOR, RenderKind.COLOR_MATRIX, listOf(p("value", "Stops", -2f, 2f, 0f))),
        EffectDefinition("motionx.color.saturation", "Saturation", EffectCategory.COLOR, RenderKind.COLOR_MATRIX, listOf(p("value", "Value", -1f, 1f, 0f))),
        EffectDefinition("motionx.color.vibrance", "Vibrance", EffectCategory.COLOR, RenderKind.COLOR_MATRIX, listOf(p("value", "Value", -1f, 1f, 0f))),
        EffectDefinition("motionx.color.temperature", "Temperature", EffectCategory.COLOR, RenderKind.COLOR_MATRIX, listOf(p("value", "Warmth", -1f, 1f, 0f))),
        EffectDefinition("motionx.color.tint", "Tint", EffectCategory.COLOR, RenderKind.COLOR_MATRIX, listOf(p("value", "Tint", -1f, 1f, 0f))),
        EffectDefinition("motionx.color.highlights", "Highlights", EffectCategory.COLOR, RenderKind.COLOR_MATRIX, listOf(p("value", "Value", -1f, 1f, 0f))),
        EffectDefinition("motionx.color.shadows", "Shadows", EffectCategory.COLOR, RenderKind.COLOR_MATRIX, listOf(p("value", "Value", -1f, 1f, 0f))),
        EffectDefinition("motionx.color.whites", "Whites", EffectCategory.COLOR, RenderKind.COLOR_MATRIX, listOf(p("value", "Value", -1f, 1f, 0f))),
        EffectDefinition("motionx.color.blacks", "Blacks", EffectCategory.COLOR, RenderKind.COLOR_MATRIX, listOf(p("value", "Value", -1f, 1f, 0f))),
        EffectDefinition("motionx.color.vignette", "Vignette", EffectCategory.COLOR, RenderKind.TEXTURE, listOf(p("value", "Amount", 0f, 1f, 0f)), defaultColors = mapOf("color" to "#FF000000")),
        EffectDefinition("motionx.color.grain", "Film grain", EffectCategory.COLOR, RenderKind.TEXTURE, listOf(p("value", "Amount", 0f, 1f, 0f), scale, speed)),
        EffectDefinition("motionx.color.blur", "Blur", EffectCategory.COLOR, RenderKind.GAUSSIAN_BLUR, listOf(p("value", "Amount", 0f, 1f, 0f))),
        EffectDefinition("motionx.color.vignette_soft", "Soft vignette", EffectCategory.COLOR, RenderKind.TEXTURE, listOf(p("value", "Amount", 0f, 1f, 0.6f))),
    )

    private val filters = listOf(
        FilterPreset("original", "Original", false, emptyMap()),
        FilterPreset("cinematic", "Cinematic", false, mapOf("contrast" to 0.18f, "saturation" to -0.08f, "temperature" to 0.18f, "shadows" to -0.05f)),
        FilterPreset("teal-orange", "Teal & Orange", true, mapOf("contrast" to 0.15f, "saturation" to 0.18f, "temperature" to 0.22f, "tint" to -0.08f)),
        FilterPreset("vintage", "Vintage", false, mapOf("contrast" to -0.12f, "saturation" to -0.24f, "temperature" to 0.2f, "vignette" to 0.35f, "grain" to 0.18f)),
        FilterPreset("noir", "Noir", false, mapOf("saturation" to -1f, "contrast" to 0.25f, "vignette" to 0.3f)),
        FilterPreset("warm", "Warm", false, mapOf("temperature" to 0.35f, "saturation" to 0.1f)),
        FilterPreset("cool", "Cool", false, mapOf("temperature" to -0.35f, "saturation" to 0.05f)),
        FilterPreset("fade", "Faded film", true, mapOf("contrast" to -0.2f, "blacks" to 0.25f, "saturation" to -0.1f, "grain" to 0.12f)),
        FilterPreset("moody", "Moody", true, mapOf("exposure" to -0.15f, "contrast" to 0.3f, "saturation" to -0.2f, "temperature" to -0.1f, "vignette" to 0.3f)),
        FilterPreset("pastel", "Pastel", true, mapOf("contrast" to -0.15f, "saturation" to -0.05f, "whites" to 0.15f, "temperature" to 0.08f)),
        FilterPreset("vhs", "VHS", true, mapOf("contrast" to 0.1f, "saturation" to 0.2f, "grain" to 0.32f, "vignette" to 0.25f)),
        FilterPreset("film", "35mm Film", true, mapOf("contrast" to 0.08f, "saturation" to -0.05f, "grain" to 0.16f, "vignette" to 0.2f)),
    )

    private val glowNames = listOf(
        "soft" to "Soft Glow",
        "cinematic" to "Cinematic Glow",
        "neon" to "Neon Glow",
        "bloom" to "Bloom Glow",
        "dream" to "Dream Glow",
        "edge" to "Edge Glow",
        "rgb" to "RGB Glow",
        "highlight" to "Highlight Glow",
        "color" to "Color Glow",
        "pulse" to "Pulsating Glow",
        "anamorphic" to "Anamorphic Glow",
        "lens" to "Lens Glow",
        "deep" to "Deep Glow",
    )

    private val glowEffects = glowNames.mapIndexed { index, (id, name) ->
        val glowDefaults = when (id) {
            "soft" -> listOf(intensity.copy(default = 0.35f), radius.copy(default = 0.35f), threshold.copy(default = 0.6f), spread.copy(default = 0.4f), opacity, color)
            "cinematic" -> listOf(intensity.copy(default = 0.3f), radius.copy(default = 0.5f), threshold.copy(default = 0.7f), spread.copy(default = 0.5f), opacity, color)
            "neon" -> listOf(intensity.copy(default = 0.75f), radius.copy(default = 0.25f), threshold.copy(default = 0.5f), spread.copy(default = 0.2f), opacity, color)
            "bloom" -> listOf(intensity.copy(default = 0.55f), radius.copy(default = 0.7f), threshold.copy(default = 0.55f), spread.copy(default = 0.8f), opacity, color)
            "dream" -> listOf(intensity.copy(default = 0.5f), radius.copy(default = 0.9f), threshold.copy(default = 0.4f), spread.copy(default = 0.7f), opacity, color)
            "edge" -> listOf(intensity.copy(default = 0.4f), radius.copy(default = 0.2f), threshold.copy(default = 0.65f), spread.copy(default = 0.1f), opacity, color)
            "rgb" -> listOf(intensity.copy(default = 0.5f), radius.copy(default = 0.3f), threshold.copy(default = 0.5f), spread.copy(default = 0.3f), opacity, color)
            "highlight" -> listOf(intensity.copy(default = 0.5f), radius.copy(default = 0.45f), threshold.copy(default = 0.8f), spread.copy(default = 0.4f), opacity, color)
            "color" -> listOf(intensity.copy(default = 0.4f), radius.copy(default = 0.4f), threshold.copy(default = 0.5f), spread.copy(default = 0.4f), opacity, color)
            "pulse" -> listOf(intensity.copy(default = 0.45f), radius.copy(default = 0.5f), threshold.copy(default = 0.5f), spread.copy(default = 0.5f), opacity, color, speed)
            "anamorphic" -> listOf(intensity.copy(default = 0.55f), radius.copy(default = 0.7f), threshold.copy(default = 0.6f), spread.copy(default = 0.5f), opacity, color, direction)
            "lens" -> listOf(intensity.copy(default = 0.35f), radius.copy(default = 0.55f), threshold.copy(default = 0.7f), spread.copy(default = 0.3f), opacity, color)
            else -> listOf(intensity.copy(default = 0.8f), radius.copy(default = 0.8f), threshold.copy(default = 0.45f), spread.copy(default = 0.9f), opacity, color, p("passes", "Passes", 1f, 3f, 3f, 1f))
        }
        EffectDefinition(
            typeId = "motionx.glow.$id",
            name = name,
            category = EffectCategory.GLOW,
            renderKind = RenderKind.GLOW,
            parameters = glowDefaults,
            defaultColors = mapOf("color" to "#FFFFD8A8"),
            premium = index > 4,
            description = "Procedural bloom pass",
        )
    }

    private val shakeNames = listOf(
        "smooth" to "Smooth Shake",
        "impact" to "Impact Shake",
        "random" to "Random Shake",
        "cinematic" to "Cinematic Shake",
        "rotation" to "Rotation Shake",
        "position" to "Position Shake",
        "zoom" to "Zoom Shake",
        "directional" to "Directional Shake",
        "beat" to "Beat-Synced Shake",
        "micro" to "Micro Shake",
        "combined" to "Combined Shake",
    )

    private val shakeEffects = shakeNames.mapIndexed { index, (id, name) ->
        EffectDefinition(
            typeId = "motionx.shake.$id",
            name = name,
            category = EffectCategory.SHAKE,
            renderKind = RenderKind.TRANSFORM,
            parameters = listOf(
                intensity.copy(default = if (id == "micro") 0.15f else 0.4f),
                p("frequency", "Frequency", 0.1f, 12f, if (id == "impact") 3f else 5f, 0.1f),
                direction,
                p("rotationAmount", "Rotation", 0f, 10f, if (id == "rotation" || id == "combined") 2f else 0f, 0.1f),
                p("zoomAmount", "Zoom", 0f, 0.3f, if (id == "zoom") 0.04f else 0f),
                seed,
                speed,
            ),
            premium = index > 5,
        )
    }

    private val lightingNames = listOf(
        "lens_flare", "anamorphic_flare", "light_leak", "bloom", "soft_light",
        "hard_light", "flash", "strobe", "bokeh", "sun_flare",
        "sunset_glow", "light_rays", "glare", "halation", "exposure_flash",
        "spotlight", "volumetric", "god_rays", "light_streaks", "neon",
        "light_sweep", "light_pulse", "prism", "rainbow_flare", "edge_lighting",
        "backlight", "rim_light", "color_wash", "flicker", "cinematic_light",
    )

    private val lightingEffects = lightingNames.mapIndexed { index, id ->
        val display = id.replace('_', ' ').replaceFirstChar { it.uppercase() }
        EffectDefinition(
            typeId = "motionx.light.$id",
            name = display,
            category = EffectCategory.LIGHTING,
            renderKind = RenderKind.LIGHT,
            parameters = listOf(
                intensity.copy(default = if (index % 3 == 0) 0.55f else 0.4f),
                positionX.copy(default = if (id == "spotlight" || id == "bokeh") -0.3f else 0.2f),
                positionY.copy(default = 0.15f),
                radius.copy(default = if (index % 4 == 0) 0.55f else 0.35f),
                direction,
                opacity,
                speed,
                seed,
            ),
            defaultColors = mapOf(
                "color" to when {
                    index % 5 == 0 -> "#FFFFB35C"
                    index % 5 == 1 -> "#FF63E6FF"
                    index % 5 == 2 -> "#FFFF7AC8"
                    index % 5 == 3 -> "#FFB08CFF"
                    else -> "#FFFFF1CC"
                }
            ),
            premium = index >= 8,
        )
    }

    private val textureNames = listOf(
        "film_grain", "fine_grain", "heavy_grain", "dust", "scratches",
        "paper", "canvas", "grunge", "noise", "vhs",
        "crt", "halftone", "pixel", "fabric", "concrete",
        "chromatic", "film_damage", "old_film", "scanlines", "digital_noise",
    )

    private val textureEffects = textureNames.mapIndexed { index, id ->
        val display = id.replace('_', ' ').replaceFirstChar { it.uppercase() }
        EffectDefinition(
            typeId = "motionx.texture.$id",
            name = display,
            category = EffectCategory.TEXTURE,
            renderKind = RenderKind.TEXTURE,
            parameters = listOf(
                intensity.copy(default = if (id.contains("heavy")) 0.65f else 0.35f),
                scale.copy(default = if (id.contains("fine")) 2.5f else 1f),
                opacity.copy(default = 0.6f),
                rotation,
                speed,
                seed,
            ),
            premium = index >= 8,
        )
    }

    private val warpEffects = listOf(
        EffectDefinition(
            "motionx.warp.wave", "Wave Warp", EffectCategory.WARP, RenderKind.WARP,
            listOf(
                p("amplitude", "Amplitude", 0f, 1f, 0.25f),
                p("frequency", "Frequency", 0.2f, 8f, 2.5f),
                speed,
                p("phase", "Phase", 0f, 6.28f, 0f),
                direction,
                p("complexity", "Complexity", 1f, 5f, 2f, 1f),
            ),
        ),
        EffectDefinition(
            "motionx.warp.fractal", "Fractal Warp", EffectCategory.WARP, RenderKind.WARP,
            listOf(
                p("amplitude", "Distortion", 0f, 1f, 0.2f),
                p("scale", "Scale", 0.5f, 8f, 2.2f),
                p("iterations", "Iterations", 1f, 5f, 3f, 1f),
                speed,
                p("evolution", "Evolution", 0f, 1f, 0.5f),
                seed,
            ),
            premium = true,
        ),
    )

    private val spectralEffects = listOf(
        EffectDefinition(
            typeId = "motionx.spectral.map",
            name = "Spectral Map",
            category = EffectCategory.WARP,
            renderKind = RenderKind.SPECTRAL,
            parameters = listOf(
                intensity.copy(default = 0.6f),
                opacity.copy(default = 0.85f),
                spread.copy(default = 0.5f),
                p("contrast", "Contrast", 0f, 1f, 0.5f),
                color,
                EffectParameter("color2", "Shadow color", 0f, 1f, 0f, colorParameter = true),
                EffectParameter("color3", "Highlight color", 0f, 1f, 0f, colorParameter = true),
            ),
            defaultColors = mapOf(
                "color" to "#FF0B1026",
                "color2" to "#FF7C5CFF",
                "color3" to "#FFFFB547",
            ),
            premium = true,
        )
    )

    private val panEffects = listOf(
        "horizontal", "vertical", "diagonal", "smooth", "dynamic", "auto",
        "pan_zoom", "ken_burns", "motion_blur", "keyframed", "tracking", "beat",
    ).mapIndexed { index, id ->
        EffectDefinition(
            typeId = "motionx.pan.$id",
            name = id.replace('_', ' ').replaceFirstChar { it.uppercase() } + " Pan",
            category = EffectCategory.PANNING,
            renderKind = RenderKind.TRANSFORM,
            parameters = listOf(
                p("startScale", "Start scale", 1f, 2f, 1f),
                p("endScale", "End scale", 1f, 2f, if (id.contains("zoom") || id.contains("ken")) 1.25f else 1f),
                p("startX", "Start X", -1f, 1f, if (id == "horizontal") -0.3f else 0f),
                p("endX", "End X", -1f, 1f, if (id == "horizontal") 0.3f else 0f),
                p("startY", "Start Y", -1f, 1f, if (id == "vertical") -0.2f else 0f),
                p("endY", "End Y", -1f, 1f, if (id == "vertical") 0.2f else 0f),
                p("easing", "Easing", 0f, 3f, 2f, 1f),
            ),
            premium = index > 3,
        )
    }

    private val transitionEffects = listOf(
        "fade", "dissolve", "slide", "zoom", "wipe", "blur", "whip_pan",
        "spin", "push", "pull", "glitch", "rgb_split", "flash", "directional_blur",
        "mask_reveal", "light_sweep", "luma_fade", "distortion",
    ).map { id ->
        EffectDefinition(
            typeId = "motionx.transition.$id",
            name = id.replace('_', ' ').replaceFirstChar { it.uppercase() },
            category = EffectCategory.TRANSITION,
            renderKind = RenderKind.TRANSITION,
            parameters = listOf(p("duration", "Duration", 100f, 2000f, 500f, 10f)),
            releaseState = ReleaseState.PLANNED,
            premium = true,
        )
    }

    private val threeD = listOf(
        "cube" to "3D Cube",
        "pyramid" to "3D Pyramid",
        "photo" to "3D Photo",
        "layer" to "3D Layer",
    ).map { (id, name) ->
        EffectDefinition(
            typeId = "motionx.3d.$id",
            name = name,
            category = EffectCategory.THREE_D,
            renderKind = RenderKind.THREE_D,
            parameters = listOf(
                p("rotateX", "Rotate X", -180f, 180f, 0f, 1f),
                p("rotateY", "Rotate Y", -180f, 180f, 15f, 1f),
                p("rotateZ", "Rotate Z", -180f, 180f, 0f, 1f),
                p("depth", "Depth", 0f, 1f, 0.3f),
                p("perspective", "Perspective", 0f, 1f, 0.5f),
                p("scale", "Scale", 0.2f, 2f, 1f),
                speed,
                seed,
            ),
            releaseState = ReleaseState.PLANNED,
            premium = true,
        )
    }

    private val roto = listOf(
        EffectDefinition(
            "motionx.roto.brush", "Roto Brush", EffectCategory.ROTO, RenderKind.ROTO,
            listOf(p("feather", "Feather", 0f, 1f, 0.2f), p("expansion", "Expansion", -0.5f, 0.5f, 0f)),
            releaseState = ReleaseState.PLANNED, premium = true,
        )
    )

    private val adjustment = listOf(
        EffectDefinition(
            "motionx.adjustment.layer", "Adjustment Layer", EffectCategory.ADJUSTMENT, RenderKind.ADJUSTMENT,
            emptyList(), releaseState = ReleaseState.AVAILABLE, premium = false,
        )
    )

    val definitions: List<EffectDefinition> =
        colorTools + glowEffects + shakeEffects + lightingEffects + textureEffects + warpEffects +
            spectralEffects + panEffects + transitionEffects + threeD + roto + adjustment

    val filtersList: List<FilterPreset> = filters

    fun find(typeId: String): EffectDefinition? = definitions.firstOrNull { it.typeId == typeId }

    fun byCategory(category: EffectCategory): List<EffectDefinition> =
        definitions.filter { it.category == category }

    fun available(category: EffectCategory? = null): List<EffectDefinition> =
        definitions.filter {
            it.releaseState != ReleaseState.PLANNED && (category == null || it.category == category)
        }

    fun categories(): List<EffectCategory> = EffectCategory.entries.filter { category ->
        definitions.any { it.category == category && it.releaseState != ReleaseState.PLANNED }
    }

    fun create(
        typeId: String,
        label: String = "",
        startMs: Long = 0L,
        endMs: Long? = null,
        id: String = UUID.randomUUID().toString(),
    ): EffectInstance? {
        val definition = find(typeId) ?: return null
        return EffectInstance(
            id = id,
            typeId = typeId,
            startMs = startMs,
            endMs = endMs,
            params = definition.defaultParams(),
            colors = definition.defaultColors.toMutableMap().apply {
                if (definition.parameters.any { it.colorParameter } && !containsKey("color")) {
                    put("color", "#FFFFD8A8")
                }
            },
            label = label.ifBlank { definition.name },
            blendMode = BlendMode.NORMAL,
            mask = null,
        ).let { instance ->
            if (definition.renderKind == RenderKind.ADJUSTMENT) instance.copy(
                mask = MaskConfig(),
            ) else instance
        }
    }

    fun filterEffect(preset: FilterPreset): EffectInstance? {
        if (preset.id == "original") return null
        return EffectInstance(
            id = UUID.randomUUID().toString(),
            typeId = "motionx.filter.${preset.id}",
            params = preset.values,
            colors = preset.colors,
            label = preset.name,
        )
    }
}
