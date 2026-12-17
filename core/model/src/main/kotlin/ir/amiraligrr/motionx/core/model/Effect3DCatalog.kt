package ir.amiraligrr.motionx.core.model

import kotlinx.serialization.Serializable

enum class Effect3DCategory { BLUR, COLOR, LIGHTING, DISTORTION, STYLIZATION, TEXTURE }

data class EffectParamDef(
    val key: String,
    val label: String,
    val min: Float,
    val max: Float,
    val default: Float,
    val step: Float = 0.01f,
)

data class Effect3DDef(
    val id: String,
    val name: String,
    val category: Effect3DCategory,
    val description: String,
    val params: List<EffectParamDef>,
    val defaultColor: String = "#FFFFFFFF",
    val supportsColor: Boolean = false,
    val multiPass: Boolean = false,
)

@Serializable
data class Effect3DPreset(
    val id: String,
    val name: String,
    val effectTypeId: String,
    val params: Map<String, Float> = emptyMap(),
    val color: String? = null,
)

data class Material3DPreset(
    val id: String,
    val name: String,
    val baseColor: String,
    val metallic: Float,
    val roughness: Float,
    val emission: Float = 0f,
    val emissionColor: String = "#FFFFFFFF",
    val opacity: Float = 1f,
)

/**
 * Registry of every 3D post effect backed by a real GLES3 fragment shader. The
 * parameter order in each definition is the uniform layout used by the renderer.
 */
object Effect3DCatalog {

    private fun p(key: String, label: String, min: Float, max: Float, default: Float, step: Float = 0.01f) =
        EffectParamDef(key, label, min, max, default, step)

    val definitions: List<Effect3DDef> = listOf(
        // ---------------------------------------------------------------- blur
        Effect3DDef(
            id = "mx3d.gaussianBlur", name = "Gaussian Blur", category = Effect3DCategory.BLUR,
            description = "Separable high-quality Gaussian blur with independent horizontal and vertical strength.",
            params = listOf(
                p("radius", "Radius", 0f, 32f, 4f, 0.1f),
                p("horizontal", "Horizontal Strength", 0f, 1f, 1f),
                p("vertical", "Vertical Strength", 0f, 1f, 1f),
                p("quality", "Quality", 1f, 4f, 2f, 1f),
                p("blend", "Blend Amount", 0f, 1f, 1f),
            ),
            multiPass = true,
        ),
        Effect3DDef(
            id = "mx3d.motionBlur", name = "Motion Blur (2D)", category = Effect3DCategory.BLUR,
            description = "Directional post-process shutter blur. Object motion blur is controlled by the Motion Blur engine.",
            params = listOf(
                p("intensity", "Intensity", 0f, 80f, 14f, 0.5f),
                p("angle", "Direction Angle", 0f, 360f, 0f, 1f),
                p("samples", "Sample Count", 2f, 32f, 8f, 1f),
                p("sensitivity", "Motion Sensitivity", 0f, 2f, 1f),
                p("quality", "Blur Quality", 1f, 4f, 2f, 1f),
                p("blend", "Blend Amount", 0f, 1f, 1f),
            ),
        ),
        Effect3DDef(
            id = "mx3d.directionalBlur", name = "Directional Blur", category = Effect3DCategory.BLUR,
            description = "Straight streak blur along any chosen angle.",
            params = listOf(
                p("intensity", "Intensity", 0f, 80f, 12f, 0.5f),
                p("angle", "Angle", 0f, 360f, 45f, 1f),
                p("samples", "Samples", 2f, 32f, 10f, 1f),
                p("blend", "Blend Amount", 0f, 1f, 1f),
            ),
        ),
        Effect3DDef(
            id = "mx3d.radialBlur", name = "Radial Blur", category = Effect3DCategory.BLUR,
            description = "Energy radiating outward from a center point.",
            params = listOf(
                p("intensity", "Intensity", 0f, 0.15f, 0.03f, 0.001f),
                p("centerX", "Center X", 0f, 1f, 0.5f),
                p("centerY", "Center Y", 0f, 1f, 0.5f),
                p("samples", "Samples", 2f, 32f, 12f, 1f),
                p("blend", "Blend Amount", 0f, 1f, 1f),
            ),
        ),
        Effect3DDef(
            id = "mx3d.zoomBlur", name = "Zoom Blur", category = Effect3DCategory.BLUR,
            description = "Scale-driven push blur toward the center point.",
            params = listOf(
                p("intensity", "Zoom Amount", 0f, 0.4f, 0.08f, 0.002f),
                p("centerX", "Center X", 0f, 1f, 0.5f),
                p("centerY", "Center Y", 0f, 1f, 0.5f),
                p("samples", "Samples", 2f, 32f, 12f, 1f),
                p("blend", "Blend Amount", 0f, 1f, 1f),
            ),
        ),
        Effect3DDef(
            id = "mx3d.rotationalBlur", name = "Rotational Blur", category = Effect3DCategory.BLUR,
            description = "Circular spin blur around the center; curved trails follow rotation.",
            params = listOf(
                p("angle", "Spin Angle", 0f, 60f, 8f, 0.5f),
                p("centerX", "Center X", 0f, 1f, 0.5f),
                p("centerY", "Center Y", 0f, 1f, 0.5f),
                p("samples", "Samples", 2f, 32f, 14f, 1f),
                p("blend", "Blend Amount", 0f, 1f, 1f),
            ),
        ),
        Effect3DDef(
            id = "mx3d.swirlBlur", name = "Swirl Blur", category = Effect3DCategory.BLUR,
            description = "Spiral twist blur whose strength falls off with radius.",
            params = listOf(
                p("strength", "Strength", 0f, 4f, 1.2f, 0.01f),
                p("radius", "Radius", 0.05f, 1.5f, 0.55f),
                p("centerX", "Center X", 0f, 1f, 0.5f),
                p("centerY", "Center Y", 0f, 1f, 0.5f),
                p("samples", "Samples", 2f, 32f, 10f, 1f),
                p("blend", "Blend Amount", 0f, 1f, 1f),
            ),
        ),
        // ---------------------------------------------------------------- color
        Effect3DDef(
            id = "mx3d.brightness", name = "Brightness", category = Effect3DCategory.COLOR,
            description = "Additive luminance offset.",
            params = listOf(p("amount", "Amount", -1f, 1f, 0.1f), p("blend", "Blend", 0f, 1f, 1f)),
        ),
        Effect3DDef(
            id = "mx3d.contrast", name = "Contrast", category = Effect3DCategory.COLOR,
            description = "S-curve contrast around mid grey.",
            params = listOf(p("amount", "Amount", -1f, 1f, 0.2f), p("blend", "Blend", 0f, 1f, 1f)),
        ),
        Effect3DDef(
            id = "mx3d.saturation", name = "Saturation", category = Effect3DCategory.COLOR,
            description = "Chroma boost or desaturation.",
            params = listOf(p("amount", "Amount", -1f, 1f, 0.25f), p("blend", "Blend", 0f, 1f, 1f)),
        ),
        Effect3DDef(
            id = "mx3d.hue", name = "Hue Shift", category = Effect3DCategory.COLOR,
            description = "Rotate hue around the colour wheel.",
            params = listOf(p("degrees", "Degrees", -180f, 180f, 30f, 1f), p("blend", "Blend", 0f, 1f, 1f)),
        ),
        Effect3DDef(
            id = "mx3d.exposure", name = "Exposure", category = Effect3DCategory.COLOR,
            description = "Photographic exposure in stops.",
            params = listOf(p("stops", "Stops", -3f, 3f, 0.4f, 0.05f), p("blend", "Blend", 0f, 1f, 1f)),
        ),
        Effect3DDef(
            id = "mx3d.gamma", name = "Gamma", category = Effect3DCategory.COLOR,
            description = "Midtone gamma curve.",
            params = listOf(p("gamma", "Gamma", 0.2f, 3f, 1.2f), p("blend", "Blend", 0f, 1f, 1f)),
        ),
        Effect3DDef(
            id = "mx3d.temperature", name = "Temperature", category = Effect3DCategory.COLOR,
            description = "Warm-to-cool white balance shift.",
            params = listOf(p("amount", "Temperature", -1f, 1f, 0.25f), p("blend", "Blend", 0f, 1f, 1f)),
        ),
        Effect3DDef(
            id = "mx3d.colorBalance", name = "Color Balance", category = Effect3DCategory.COLOR,
            description = "Independent red, green and blue channel balance.",
            params = listOf(
                p("red", "Red", -1f, 1f, 0.08f),
                p("green", "Green", -1f, 1f, 0f),
                p("blue", "Blue", -1f, 1f, 0.12f),
                p("blend", "Blend", 0f, 1f, 1f),
            ),
        ),
        Effect3DDef(
            id = "mx3d.colorCorrection", name = "Color Correction", category = Effect3DCategory.COLOR,
            description = "Lift shadows, tint midtones and gain highlights in one pass.",
            params = listOf(
                p("lift", "Shadow Lift", -0.5f, 0.5f, 0.04f),
                p("tint", "Midtone Tint", -1f, 1f, 0.05f),
                p("gain", "Highlight Gain", 0.5f, 2f, 1.08f),
                p("blend", "Blend", 0f, 1f, 1f),
            ),
        ),
        // ---------------------------------------------------------------- lighting
        Effect3DDef(
            id = "mx3d.bloom", name = "Bloom", category = Effect3DCategory.LIGHTING,
            description = "Threshold bright areas, blur them and add a soft photographic glow.",
            params = listOf(
                p("intensity", "Intensity", 0f, 3f, 0.9f),
                p("threshold", "Threshold", 0f, 1f, 0.65f),
                p("radius", "Radius", 0f, 20f, 6f, 0.1f),
                p("spread", "Spread", 0f, 1f, 0.6f),
                p("blend", "Blend Amount", 0f, 1f, 1f),
            ),
            multiPass = true,
        ),
        Effect3DDef(
            id = "mx3d.glow", name = "Glow", category = Effect3DCategory.LIGHTING,
            description = "Coloured emissive glow around highlights with keyframeable intensity and radius.",
            params = listOf(
                p("intensity", "Intensity", 0f, 3f, 0.8f),
                p("threshold", "Threshold", 0f, 1f, 0.5f),
                p("radius", "Radius", 0f, 20f, 5f, 0.1f),
                p("spread", "Spread", 0f, 1f, 0.5f),
                p("blend", "Blend Amount", 0f, 1f, 1f),
            ),
            defaultColor = "#FFFF8ADF",
            supportsColor = true,
            multiPass = true,
        ),
        Effect3DDef(
            id = "mx3d.vignette", name = "Vignette", category = Effect3DCategory.LIGHTING,
            description = "Darken or tint the frame edges with a soft falloff.",
            params = listOf(
                p("intensity", "Intensity", 0f, 1.5f, 0.55f),
                p("radius", "Radius", 0.1f, 1.2f, 0.7f),
                p("softness", "Softness", 0.05f, 1f, 0.45f),
                p("blend", "Blend Amount", 0f, 1f, 1f),
            ),
            defaultColor = "#FF000000",
            supportsColor = true,
        ),
        Effect3DDef(
            id = "mx3d.lensEffects", name = "Lens Effects", category = Effect3DCategory.LIGHTING,
            description = "Anamorphic streak, halo ring and ghost reflections from bright pixels.",
            params = listOf(
                p("intensity", "Intensity", 0f, 2f, 0.6f),
                p("streak", "Streak Length", 0f, 1f, 0.45f),
                p("ghost", "Ghost Count", 0f, 1f, 0.5f),
                p("blend", "Blend Amount", 0f, 1f, 1f),
            ),
            defaultColor = "#FF7DD3FC",
            supportsColor = true,
        ),
        Effect3DDef(
            id = "mx3d.lightRays", name = "Light Rays", category = Effect3DCategory.LIGHTING,
            description = "Volumetric radial light shafts sampled from bright regions.",
            params = listOf(
                p("intensity", "Intensity", 0f, 2f, 0.8f),
                p("threshold", "Threshold", 0f, 1f, 0.6f),
                p("length", "Ray Length", 0.05f, 1.5f, 0.6f),
                p("decay", "Decay", 0.8f, 1f, 0.94f),
                p("centerX", "Center X", 0f, 1f, 0.5f),
                p("centerY", "Center Y", 0f, 1f, 0.45f),
                p("blend", "Blend Amount", 0f, 1f, 1f),
            ),
            supportsColor = false,
        ),
        // ---------------------------------------------------------------- distortion
        Effect3DDef(
            id = "mx3d.wave", name = "Wave", category = Effect3DCategory.DISTORTION,
            description = "Sine wave displacement with direction, scale and evolution.",
            params = listOf(
                p("strength", "Strength", 0f, 0.2f, 0.025f, 0.001f),
                p("frequency", "Frequency", 0f, 40f, 10f, 0.1f),
                p("scale", "Scale", 0.2f, 4f, 1f),
                p("direction", "Direction", 0f, 360f, 0f, 1f),
                p("evolution", "Evolution", 0f, 10f, 0f, 0.1f),
                p("blend", "Blend Amount", 0f, 1f, 1f),
            ),
        ),
        Effect3DDef(
            id = "mx3d.ripple", name = "Ripple", category = Effect3DCategory.DISTORTION,
            description = "Concentric ripple distortion emanating from a chosen center.",
            params = listOf(
                p("strength", "Strength", 0f, 0.2f, 0.02f, 0.001f),
                p("frequency", "Frequency", 0f, 80f, 28f, 0.1f),
                p("speed", "Phase", 0f, 20f, 0f, 0.1f),
                p("centerX", "Center X", 0f, 1f, 0.5f),
                p("centerY", "Center Y", 0f, 1f, 0.5f),
                p("blend", "Blend Amount", 0f, 1f, 1f),
            ),
        ),
        Effect3DDef(
            id = "mx3d.displacement", name = "Displacement", category = Effect3DCategory.DISTORTION,
            description = "Noise-driven pixel displacement for heat haze and glass refraction.",
            params = listOf(
                p("strength", "Strength", 0f, 0.2f, 0.018f, 0.001f),
                p("frequency", "Frequency", 0.2f, 24f, 5f, 0.1f),
                p("scale", "Scale", 0.2f, 4f, 1f),
                p("evolution", "Evolution", 0f, 10f, 0f, 0.1f),
                p("blend", "Blend Amount", 0f, 1f, 1f),
            ),
        ),
        Effect3DDef(
            id = "mx3d.twirl", name = "Twirl", category = Effect3DCategory.DISTORTION,
            description = "Rotate pixels around a center with radial falloff.",
            params = listOf(
                p("strength", "Strength", -6f, 6f, 1.4f),
                p("radius", "Radius", 0.05f, 1.5f, 0.55f),
                p("centerX", "Center X", 0f, 1f, 0.5f),
                p("centerY", "Center Y", 0f, 1f, 0.5f),
                p("blend", "Blend Amount", 0f, 1f, 1f),
            ),
        ),
        Effect3DDef(
            id = "mx3d.turbulence", name = "Turbulence", category = Effect3DCategory.DISTORTION,
            description = "Layered fractal warp for liquid and energy distortions.",
            params = listOf(
                p("strength", "Strength", 0f, 0.2f, 0.03f, 0.001f),
                p("frequency", "Frequency", 0.2f, 20f, 3.5f, 0.1f),
                p("scale", "Scale", 0.2f, 4f, 1.1f),
                p("evolution", "Evolution", 0f, 10f, 0f, 0.1f),
                p("blend", "Blend Amount", 0f, 1f, 1f),
            ),
        ),
        // ---------------------------------------------------------------- stylization
        Effect3DDef(
            id = "mx3d.outline", name = "Outline", category = Effect3DCategory.STYLIZATION,
            description = "Detect strong edges and draw a coloured outline around subjects.",
            params = listOf(
                p("thickness", "Thickness", 1f, 8f, 2f, 0.5f),
                p("threshold", "Threshold", 0.01f, 1f, 0.18f),
                p("intensity", "Intensity", 0f, 2f, 1f),
                p("blend", "Blend Amount", 0f, 1f, 1f),
            ),
            defaultColor = "#FF22D3EE",
            supportsColor = true,
        ),
        Effect3DDef(
            id = "mx3d.edgeDetection", name = "Edge Detection", category = Effect3DCategory.STYLIZATION,
            description = "Sobel edge extraction rendered as a stylised line image.",
            params = listOf(
                p("strength", "Strength", 0f, 3f, 1.2f),
                p("threshold", "Threshold", 0f, 1f, 0.08f),
                p("blend", "Blend Amount", 0f, 1f, 1f),
            ),
        ),
        Effect3DDef(
            id = "mx3d.pixelation", name = "Pixelation", category = Effect3DCategory.STYLIZATION,
            description = "Mosaic sampling with adjustable pixel block size.",
            params = listOf(
                p("size", "Block Size", 1f, 64f, 8f, 1f),
                p("blend", "Blend Amount", 0f, 1f, 1f),
            ),
        ),
        Effect3DDef(
            id = "mx3d.chromaticAberration", name = "Chromatic Aberration", category = Effect3DCategory.STYLIZATION,
            description = "Split red and blue channels radially away from the lens center.",
            params = listOf(
                p("strength", "Strength", 0f, 0.08f, 0.012f, 0.001f),
                p("angle", "Direction", 0f, 360f, 0f, 1f),
                p("blend", "Blend Amount", 0f, 1f, 1f),
            ),
        ),
        Effect3DDef(
            id = "mx3d.posterization", name = "Posterization", category = Effect3DCategory.STYLIZATION,
            description = "Quantize colours into a limited number of tonal bands.",
            params = listOf(
                p("levels", "Levels", 2f, 32f, 6f, 1f),
                p("blend", "Blend Amount", 0f, 1f, 1f),
            ),
        ),
        // ---------------------------------------------------------------- texture
        Effect3DDef(
            id = "mx3d.noise", name = "Noise", category = Effect3DCategory.TEXTURE,
            description = "Animated procedural film noise overlay.",
            params = listOf(
                p("intensity", "Intensity", 0f, 1f, 0.2f),
                p("scale", "Scale", 0.5f, 8f, 1.4f),
                p("evolution", "Evolution", 0f, 20f, 0f, 0.1f),
                p("monochrome", "Monochrome", 0f, 1f, 1f),
                p("blend", "Blend Amount", 0f, 1f, 1f),
            ),
        ),
        Effect3DDef(
            id = "mx3d.grain", name = "Film Grain", category = Effect3DCategory.TEXTURE,
            description = "Soft organic grain with shadow-weighted response.",
            params = listOf(
                p("intensity", "Intensity", 0f, 1f, 0.25f),
                p("size", "Grain Size", 0.5f, 6f, 1.6f),
                p("evolution", "Evolution", 0f, 20f, 0f, 0.1f),
                p("blend", "Blend Amount", 0f, 1f, 1f),
            ),
        ),
        Effect3DDef(
            id = "mx3d.proceduralTexture", name = "Procedural Texture", category = Effect3DCategory.TEXTURE,
            description = "Blend generated checker, clouds or cellular pattern into the frame.",
            params = listOf(
                p("pattern", "Pattern (0 Checker · 1 Clouds · 2 Cells)", 0f, 2f, 0f, 1f),
                p("scale", "Scale", 1f, 40f, 10f, 0.5f),
                p("intensity", "Intensity", 0f, 1f, 0.3f),
                p("contrast", "Contrast", 0.2f, 3f, 1f),
                p("evolution", "Evolution", 0f, 10f, 0f, 0.1f),
                p("blend", "Blend Amount", 0f, 1f, 1f),
            ),
            defaultColor = "#FF8B5CF6",
            supportsColor = true,
        ),
    )

    private val byId: Map<String, Effect3DDef> = definitions.associateBy { it.id }

    fun definition(typeId: String): Effect3DDef? = byId[typeId]

    fun byCategory(category: Effect3DCategory): List<Effect3DDef> = definitions.filter { it.category == category }

    fun defaults(typeId: String): Map<String, Float> =
        definition(typeId)?.params?.associate { it.key to it.default } ?: emptyMap()

    val builtInPresets: List<Effect3DPreset> = listOf(
        Effect3DPreset("dreamy", "Dreamy Soft", "mx3d.gaussianBlur", mapOf("radius" to 9f, "quality" to 3f, "blend" to 0.55f)),
        Effect3DPreset("cinematic-bloom", "Cinematic Bloom", "mx3d.bloom", mapOf("intensity" to 1.15f, "threshold" to 0.72f, "radius" to 8f, "spread" to 0.7f)),
        Effect3DPreset("neon-glow", "Neon Glow", "mx3d.glow", mapOf("intensity" to 1.3f, "threshold" to 0.42f, "radius" to 7f, "spread" to 0.65f), "#FF22D3EE"),
        Effect3DPreset("spin-blur", "Spin Blur", "mx3d.rotationalBlur", mapOf("angle" to 18f, "samples" to 20f)),
        Effect3DPreset("zoom-rush", "Zoom Rush", "mx3d.zoomBlur", mapOf("intensity" to 0.16f, "samples" to 18f)),
        Effect3DPreset("teal-orange", "Teal & Orange", "mx3d.colorBalance", mapOf("red" to 0.12f, "green" to 0.02f, "blue" to -0.08f)),
        Effect3DPreset("vhs", "Retro VHS", "mx3d.chromaticAberration", mapOf("strength" to 0.028f, "angle" to 0f)),
        Effect3DPreset("anime-pop", "Anime Pop", "mx3d.posterization", mapOf("levels" to 7f)),
        Effect3DPreset("comic-outline", "Comic Outline", "mx3d.outline", mapOf("thickness" to 3f, "threshold" to 0.16f, "intensity" to 1.15f), "#FFFFD166"),
        Effect3DPreset("liquid", "Liquid Warp", "mx3d.turbulence", mapOf("strength" to 0.05f, "frequency" to 4f, "scale" to 1.2f)),
        Effect3DPreset("light-rays", "God Rays", "mx3d.lightRays", mapOf("intensity" to 1.1f, "threshold" to 0.55f, "length" to 0.75f)),
        Effect3DPreset("lens-flare", "Anamorphic Lens", "mx3d.lensEffects", mapOf("intensity" to 0.9f, "streak" to 0.75f, "ghost" to 0.55f), "#FF7DD3FC"),
        Effect3DPreset("film-grain", "35mm Grain", "mx3d.grain", mapOf("intensity" to 0.32f, "size" to 1.8f)),
        Effect3DPreset("vignette", "Director Vignette", "mx3d.vignette", mapOf("intensity" to 0.75f, "radius" to 0.62f, "softness" to 0.55f)),
    )

    fun preset(id: String): Effect3DPreset? = builtInPresets.firstOrNull { it.id == id }
}

object Material3DPresets {
    val presets: List<Material3DPreset> = listOf(
        Material3DPreset("chrome", "Chrome", "#FFD8DEE9", 1f, 0.06f),
        Material3DPreset("gold", "Brushed Gold", "#FFFFC24B", 0.95f, 0.22f),
        Material3DPreset("steel", "Brushed Steel", "#FF9AA4B2", 0.85f, 0.38f),
        Material3DPreset("neon-violet", "Neon Violet", "#FF8B5CF6", 0.55f, 0.22f, 0.65f, "#FF9B6CFF"),
        Material3DPreset("electric-cyan", "Electric Cyan", "#FF22D3EE", 0.85f, 0.18f, 0.35f, "#FF22D3EE"),
        Material3DPreset("amber", "Amber Gloss", "#FFFFB547", 0.35f, 0.16f, 0.15f, "#FFFFB547"),
        Material3DPreset("clay", "Matte Clay", "#FFD48A78", 0f, 0.9f),
        Material3DPreset("ceramic", "Ceramic White", "#FFF3F5FA", 0.02f, 0.28f),
        Material3DPreset("rubber", "Black Rubber", "#FF14161D", 0f, 0.82f),
        Material3DPreset("obsidian", "Obsidian", "#FF0C0E14", 0.5f, 0.12f),
        Material3DPreset("hologram", "Hologram", "#FF6EE7FF", 0.2f, 0.15f, 0.85f, "#FF6EE7FF", 0.62f),
        Material3DPreset("jade", "Polished Jade", "#FF18A57A", 0.15f, 0.2f, 0.08f, "#FF18A57A"),
    )
}
