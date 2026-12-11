package ir.amiraligrr.motionx.engine.effects

import android.opengl.Matrix
import androidx.media3.effect.RgbMatrix
import ir.amiraligrr.motionx.core.model.EffectInstance
import kotlin.math.pow
import kotlin.math.pow

/**
 * Maps MotionX color tools to a real per-frame 4x4 RGBA matrix. The same matrix is
 * used by the preview and by Transformer during export.
 */
class MotionXColorMatrixEffect(
    private val effect: EffectInstance,
) : RgbMatrix {

    override fun getMatrix(presentationTimeUs: Long, useHdr: Boolean): FloatArray {
        if (useHdr) return identity()
        val timeMs = presentationTimeUs / 1000L
        if (!effect.isActiveAt(timeMs)) return identity()
        return ColorMatrixMath.matrixFor(effect, timeMs)
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean = false

    private fun identity(): FloatArray = ColorMatrixMath.identity()
}

object ColorMatrixMath {

    private val LUMINANCE_R = 0.2126f
    private val LUMINANCE_G = 0.7152f
    private val LUMINANCE_B = 0.0722f

    fun identity(): FloatArray = FloatArray(16).also { Matrix.setIdentityM(it, 0) }

    fun matrixFor(effect: EffectInstance, timeMs: Long): FloatArray {
        val type = effect.typeId
        if (type.startsWith("motionx.filter.")) {
            val preset = EffectCatalog.filtersList.firstOrNull { "motionx.filter.${it.id}" == type }
                ?: return identity()
            val amount = effect.valueAt("amount", timeMs, 1f).coerceIn(0f, 1f)
            return fromValues(
                ColorValues(
                    contrast = (preset.values["contrast"] ?: 0f) * amount,
                    saturation = (preset.values["saturation"] ?: 0f) * amount,
                    temperature = (preset.values["temperature"] ?: 0f) * amount,
                    tint = (preset.values["tint"] ?: 0f) * amount,
                    exposure = (preset.values["exposure"] ?: 0f) * amount,
                    brightness = (preset.values["brightness"] ?: 0f) * amount,
                    highlights = (preset.values["highlights"] ?: 0f) * amount,
                    shadows = (preset.values["shadows"] ?: 0f) * amount,
                    whites = (preset.values["whites"] ?: 0f) * amount,
                    blacks = (preset.values["blacks"] ?: 0f) * amount,
                    vibrance = (preset.values["vibrance"] ?: 0f) * amount,
                )
            )
        }

        val value = effect.valueAt("value", timeMs, 0f)
        val values = when (type) {
            "motionx.color.brightness" -> ColorValues(brightness = value * 0.25f)
            "motionx.color.contrast" -> ColorValues(contrast = value)
            "motionx.color.exposure" -> ColorValues(exposure = value)
            "motionx.color.saturation" -> ColorValues(saturation = value)
            "motionx.color.vibrance" -> ColorValues(vibrance = value)
            "motionx.color.temperature" -> ColorValues(temperature = value)
            "motionx.color.tint" -> ColorValues(tint = value)
            "motionx.color.highlights" -> ColorValues(highlights = value)
            "motionx.color.shadows" -> ColorValues(shadows = value)
            "motionx.color.whites" -> ColorValues(whites = value)
            "motionx.color.blacks" -> ColorValues(blacks = value)
            else -> ColorValues()
        }
        return fromValues(values)
    }

    /**
     * Builds a column-major 4x4 matrix usable by Media3's RgbMatrix effect.
     * Saturation uses Rec.709 luma weights, exposure is measured in stops.
     */
    fun fromValues(values: ColorValues): FloatArray {
        val result = identity()
        val saturation = (1f + values.saturation + values.vibrance * 0.55f).coerceIn(0f, 2.5f)
        val saturationMatrix = FloatArray(16).also { m ->
            val lr = LUMINANCE_R
            val lg = LUMINANCE_G
            val lb = LUMINANCE_B
            // Column-major layout: index = column * 4 + row.
            m[0] = lr + (1f - lr) * saturation
            m[1] = lr - lr * saturation
            m[2] = lr - lr * saturation
            m[4] = lg - lg * saturation
            m[5] = lg + (1f - lg) * saturation
            m[6] = lg - lg * saturation
            m[8] = lb - lb * saturation
            m[9] = lb - lb * saturation
            m[10] = lb + (1f - lb) * saturation
            m[15] = 1f
        }
        Matrix.multiplyMM(result, 0, saturationMatrix, 0, result, 0)

        val temperature = values.temperature.coerceIn(-1f, 1f)
        val tint = values.tint.coerceIn(-1f, 1f)
        val redScale = (1f + temperature * 0.22f + tint * 0.06f).coerceAtLeast(0f)
        val greenScale = (1f - tint * 0.16f + values.highlights * 0.04f + values.shadows * 0.02f).coerceAtLeast(0f)
        val blueScale = (1f - temperature * 0.22f + tint * 0.06f).coerceAtLeast(0f)
        val channel = FloatArray(16).also { m ->
            m[0] = redScale
            m[5] = greenScale
            m[10] = blueScale
            m[15] = 1f
        }
        Matrix.multiplyMM(result, 0, channel, 0, result, 0)

        val exposureScale = 2f.pow(values.exposure.coerceIn(-2f, 2f))
        val contrastScale = ((1f + values.contrast.coerceIn(-1f, 1f)) / (1.0001f - values.contrast.coerceIn(-1f, 1f)))
            .coerceIn(0f, 3f)
        val scale = FloatArray(16).also { m ->
            m[0] = exposureScale * contrastScale
            m[5] = exposureScale * contrastScale
            m[10] = exposureScale * contrastScale
            m[15] = 1f
        }
        Matrix.multiplyMM(result, 0, scale, 0, result, 0)

        // Approximate tonal controls as offsets. They are deliberately subtle; the
        // professional CC engine adds curves and wheels on top of this base.
        val offset = (values.brightness +
            values.whites * 0.08f +
            values.highlights * 0.05f -
            values.blacks * 0.05f +
            values.shadows * 0.03f).coerceIn(-0.4f, 0.4f)
        result[12] = (result[12] + offset).coerceIn(-1f, 1f)
        result[13] = (result[13] + offset).coerceIn(-1f, 1f)
        result[14] = (result[14] + offset).coerceIn(-1f, 1f)
        return result
    }

    data class ColorValues(
        val brightness: Float = 0f,
        val contrast: Float = 0f,
        val exposure: Float = 0f,
        val saturation: Float = 0f,
        val vibrance: Float = 0f,
        val temperature: Float = 0f,
        val tint: Float = 0f,
        val highlights: Float = 0f,
        val shadows: Float = 0f,
        val whites: Float = 0f,
        val blacks: Float = 0f,
    )
}
