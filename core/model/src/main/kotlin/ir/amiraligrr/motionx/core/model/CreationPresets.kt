package ir.amiraligrr.motionx.core.model

/** Canvas presets shown in the new-project sheet. */
enum class AspectPreset(
    val width: Int,
    val height: Int,
    val label: String,
) {
    LANDSCAPE_16_9(1920, 1080, "16:9"),
    PORTRAIT_9_16(1080, 1920, "9:16"),
    SQUARE(1080, 1080, "1:1"),
    PORTRAIT_4_5(1080, 1350, "4:5"),
    LANDSCAPE_4_3(1440, 1080, "4:3"),
    ;

    val canvas: CanvasSpec get() = CanvasSpec(width, height, 30)
    val ratio: Float get() = width.toFloat() / height.toFloat()
}

val SupportedFrameRates = listOf(24, 25, 30, 50, 60)
