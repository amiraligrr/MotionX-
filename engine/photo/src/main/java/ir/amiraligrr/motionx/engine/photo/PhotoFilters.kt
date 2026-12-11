package ir.amiraligrr.motionx.engine.photo

import ir.amiraligrr.motionx.core.model.PhotoAdjustments

data class PhotoFilterPreset(
    val id: String,
    val name: String,
    val premium: Boolean,
    val adjustments: PhotoAdjustments,
    val accent: Long,
)

/**
 * Filters are stored as adjustment values, never baked into the source image. The
 * same values are applied to the preview and to the full-resolution export.
 */
object PhotoFilters {
    val presets = listOf(
        PhotoFilterPreset("none", "Original", false, PhotoAdjustments(), 0xFF9AA3B2),
        PhotoFilterPreset(
            "cinematic", "Cinematic", false,
            PhotoAdjustments(contrast = 0.16f, temperature = 0.16f, saturation = -0.06f, shadows = -0.04f, vignette = 0.18f),
            0xFF1B2A4A,
        ),
        PhotoFilterPreset(
            "warm", "Golden hour", false,
            PhotoAdjustments(temperature = 0.34f, saturation = 0.12f, highlights = 0.1f, exposure = 0.05f),
            0xFFD98745,
        ),
        PhotoFilterPreset(
            "cool", "Arctic", false,
            PhotoAdjustments(temperature = -0.3f, tint = -0.04f, contrast = 0.1f, saturation = -0.04f),
            0xFF2E5C8A,
        ),
        PhotoFilterPreset(
            "noir", "Noir", false,
            PhotoAdjustments(saturation = -1f, contrast = 0.28f, vignette = 0.3f, grain = 0.12f),
            0xFF2A2A2A,
        ),
        PhotoFilterPreset(
            "vintage", "Vintage", true,
            PhotoAdjustments(contrast = -0.12f, saturation = -0.24f, temperature = 0.2f, vignette = 0.35f, grain = 0.2f),
            0xFF9C7C52,
        ),
        PhotoFilterPreset(
            "fade", "Faded film", true,
            PhotoAdjustments(contrast = -0.2f, blacks = 0.26f, saturation = -0.08f, grain = 0.12f),
            0xFF7B7D86,
        ),
        PhotoFilterPreset(
            "moody", "Moody", true,
            PhotoAdjustments(exposure = -0.12f, contrast = 0.3f, saturation = -0.18f, temperature = -0.1f, vignette = 0.28f),
            0xFF1D2433,
        ),
        PhotoFilterPreset(
            "pastel", "Pastel", true,
            PhotoAdjustments(contrast = -0.14f, saturation = -0.06f, whites = 0.15f, temperature = 0.07f, glow = 0.12f),
            0xFFF0B8C8,
        ),
        PhotoFilterPreset(
            "teal-orange", "Teal & Orange", true,
            PhotoAdjustments(contrast = 0.16f, saturation = 0.16f, temperature = 0.2f, tint = -0.06f),
            0xFF0E7C86,
        ),
        PhotoFilterPreset(
            "film", "35mm", true,
            PhotoAdjustments(contrast = 0.08f, saturation = -0.05f, temperature = 0.08f, grain = 0.18f, vignette = 0.2f),
            0xFF4B3B2A,
        ),
        PhotoFilterPreset(
            "neon", "Neon", true,
            PhotoAdjustments(saturation = 0.3f, vibrance = 0.25f, contrast = 0.18f, temperature = -0.12f, glow = 0.2f),
            0xFF5B2A86,
        ),
    )

    fun find(id: String?): PhotoFilterPreset? = presets.firstOrNull { it.id == id }

    fun merge(base: PhotoAdjustments, filterId: String?): PhotoAdjustments {
        val filter = find(filterId)?.adjustments ?: return base
        return PhotoAdjustments(
            exposure = base.exposure + filter.exposure,
            brightness = base.brightness + filter.brightness,
            contrast = base.contrast + filter.contrast,
            highlights = base.highlights + filter.highlights,
            shadows = base.shadows + filter.shadows,
            whites = base.whites + filter.whites,
            blacks = base.blacks + filter.blacks,
            saturation = base.saturation + filter.saturation,
            vibrance = base.vibrance + filter.vibrance,
            temperature = base.temperature + filter.temperature,
            tint = base.tint + filter.tint,
            vignette = (base.vignette + filter.vignette).coerceIn(0f, 1f),
            grain = (base.grain + filter.grain).coerceIn(0f, 1f),
            sharpen = base.sharpen + filter.sharpen,
            blur = base.blur + filter.blur,
            glow = (base.glow + filter.glow).coerceIn(0f, 1f),
        )
    }
}
