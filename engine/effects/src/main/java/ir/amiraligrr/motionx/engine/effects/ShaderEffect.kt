package ir.amiraligrr.motionx.engine.effects

import android.content.Context
import android.graphics.Color
import android.opengl.GLES20
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import ir.amiraligrr.motionx.core.model.EffectInstance
import kotlin.math.abs
import kotlin.math.sin

/**
 * GPU implementation of the procedural MotionX effect families. One shader program
 * covers glow, texture, lighting, warp and spectral mapping; the mode uniform selects
 * the branch. Parameters are resolved from keyframes on every frame so preview and
 * export always agree.
 */
class MotionXShaderEffect(
    private val effect: EffectInstance,
    private val renderKind: RenderKind,
    private val passScale: Float = 1f,
    private val passIntensity: Float = 1f,
) : GlEffect {

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        if (useHdr) throw VideoFrameProcessingException("HDR is not supported by MotionX shader effects.")
        return MotionXShaderProgram(context, effect, renderKind, passScale, passIntensity)
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean = false
}

internal class MotionXShaderProgram(
    context: Context,
    private val effect: EffectInstance,
    private val renderKind: RenderKind,
    private val passScale: Float,
    private val passIntensity: Float,
) : BaseGlShaderProgram(false, 1) {

    private val program: GlProgram
    private var frameWidth = 1920
    private var frameHeight = 1080

    init {
        try {
            program = GlProgram(
                context,
                "shaders/motionx_vertex.glsl",
                "shaders/motionx_fragment.glsl",
            )
            program.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                4,
            )
            val identity = GlUtil.create4x4IdentityMatrix()
            program.setFloatsUniform("uTransformationMatrix", identity)
            program.setFloatsUniform("uTexTransformationMatrix", identity)
        } catch (error: Exception) {
            throw VideoFrameProcessingException(error)
        }
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        frameWidth = inputWidth.coerceAtLeast(1)
        frameHeight = inputHeight.coerceAtLeast(1)
        return Size(inputWidth, inputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            val timeMs = presentationTimeUs / 1000L
            val active = effect.isActiveAt(timeMs)
            val typeId = effect.typeId
            val timeSeconds = presentationTimeUs / 1_000_000f

            fun value(key: String, fallback: Float): Float =
                effect.valueAt(key, timeMs, effect.params[key] ?: fallback)

            val intensity = (value("intensity", value("value", 0.4f)) * passIntensity * 1.35f)
                .coerceIn(0f, 3f)
            val radius = (value("radius", 0.4f) * passScale).coerceIn(0f, 2.5f)
            val threshold = value("threshold", 0.55f).coerceIn(0f, 1f)
            val spread = value("spread", 0.5f).coerceIn(0f, 1f)
            val opacity = if (typeId.startsWith("motionx.color.")) intensity.coerceIn(0f, 1f)
            else value("opacity", 0.8f).coerceIn(0f, 1f)

            val color1 = colorFloats(effect.colors["color"] ?: "#FFFFD8A8")
            val color2 = colorFloats(effect.colors["color2"] ?: "#FF6EE7FF")
            val color3 = colorFloats(effect.colors["color3"] ?: "#FFFF7AC8")

            val shaderType = when (renderKind) {
                RenderKind.GLOW -> 1
                RenderKind.TEXTURE -> 2
                RenderKind.LIGHT -> 3
                RenderKind.WARP -> 4
                RenderKind.SPECTRAL -> 6
                else -> 0
            }

            program.use()
            program.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            program.setIntUniform("uEffectType", shaderType)
            program.setIntUniform("uMode", modeFor(typeId, renderKind))
            program.setIntUniform("uEnabled", if (active && opacity > 0.001f) 1 else 0)
            program.setFloatUniform("uIntensity", intensity)
            program.setFloatUniform("uRadius", radius)
            program.setFloatUniform("uThreshold", threshold)
            program.setFloatUniform("uSpread", spread)
            program.setFloatUniform("uOpacity", opacity)
            program.setFloatUniform("uTime", timeSeconds)
            program.setFloatUniform("uSeed", value("seed", 7f))
            program.setFloatUniform("uScale", value("scale", 1f).coerceIn(0.05f, 8f))
            program.setFloatUniform("uSpeed", value("speed", 1f))
            program.setFloatUniform("uPositionX", value("positionX", 0f).coerceIn(-1f, 1f))
            program.setFloatUniform("uPositionY", value("positionY", 0f).coerceIn(-1f, 1f))
            program.setFloatUniform("uDirection", Math.toRadians(value("direction", 0f).toDouble()).toFloat())
            program.setFloatUniform("uFrequency", value("frequency", 2f))
            program.setFloatUniform("uAmplitude", value("amplitude", 0.25f))
            program.setFloatUniform("uPhase", value("phase", 0f))
            program.setFloatUniform("uComplexity", value("complexity", value("iterations", 2f)))
            program.setFloatUniform("uTexelX", 1f / frameWidth)
            program.setFloatUniform("uTexelY", 1f / frameHeight)
            program.setFloatUniform("uResX", frameWidth.toFloat())
            program.setFloatUniform("uResY", frameHeight.toFloat())
            program.setFloatsUniform("uColor", color1)
            program.setFloatsUniform("uColor2", color2)
            program.setFloatsUniform("uColor3", color3)
            program.bindAttributesAndUniforms()

            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GlUtil.checkGlError()
        } catch (error: Exception) {
            throw VideoFrameProcessingException(error, presentationTimeUs)
        }
    }

    override fun release() {
        try {
            super.release()
            program.delete()
        } catch (error: Exception) {
            throw VideoFrameProcessingException(error)
        }
    }

    private fun colorFloats(hex: String): FloatArray {
        return try {
            val color = Color.parseColor(hex)
            floatArrayOf(
                Color.red(color) / 255f,
                Color.green(color) / 255f,
                Color.blue(color) / 255f,
            )
        } catch (_: Throwable) {
            floatArrayOf(1f, 1f, 1f)
        }
    }

    private fun modeFor(typeId: String, kind: RenderKind): Int {
        val suffix = typeId.substringAfterLast('.')
        return when (kind) {
            RenderKind.GLOW -> when (suffix) {
                "anamorphic" -> 1
                "pulse" -> 2
                "edge" -> 3
                "rgb" -> 4
                "neon" -> 5
                "lens" -> 6
                else -> 0
            }
            RenderKind.TEXTURE -> when (typeId) {
                "motionx.color.vignette", "motionx.color.vignette_soft" -> 50
                "motionx.color.grain" -> 0
                "motionx.texture.fine_grain" -> 1
                "motionx.texture.heavy_grain" -> 2
                "motionx.texture.dust" -> 3
                "motionx.texture.scratches" -> 4
                "motionx.texture.paper" -> 5
                "motionx.texture.canvas" -> 6
                "motionx.texture.grunge" -> 7
                "motionx.texture.noise" -> 8
                "motionx.texture.vhs" -> 9
                "motionx.texture.crt" -> 10
                "motionx.texture.halftone" -> 11
                "motionx.texture.pixel" -> 12
                "motionx.texture.fabric" -> 13
                "motionx.texture.concrete" -> 14
                "motionx.texture.chromatic" -> 15
                "motionx.texture.film_damage" -> 16
                "motionx.texture.old_film" -> 17
                "motionx.texture.scanlines" -> 18
                "motionx.texture.digital_noise" -> 19
                else -> 0
            }
            RenderKind.LIGHT -> LIGHT_MODES.indexOf(suffix).let { if (it < 0) 0 else it }
            RenderKind.WARP -> if (suffix == "fractal") 1 else 0
            RenderKind.SPECTRAL -> 0
            else -> 0
        }
    }

    companion object {
        private val LIGHT_MODES = listOf(
            "lens_flare", "anamorphic_flare", "light_leak", "bloom", "soft_light",
            "hard_light", "flash", "strobe", "bokeh", "sun_flare",
            "sunset_glow", "light_rays", "glare", "halation", "exposure_flash",
            "spotlight", "volumetric", "god_rays", "light_streaks", "neon",
            "light_sweep", "light_pulse", "prism", "rainbow_flare", "edge_lighting",
            "backlight", "rim_light", "color_wash", "flicker", "cinematic_light",
        )
    }
}

/** Deterministic, keyframed 2D transform used by shake and pan presets. */
class MotionXTransformEffect(
    private val effect: EffectInstance,
) : androidx.media3.effect.MatrixTransformation {

    override fun getMatrix(presentationTimeUs: Long): android.graphics.Matrix {
        val matrix = android.graphics.Matrix()
        val timeMs = presentationTimeUs / 1000L
        if (!effect.isActiveAt(timeMs)) return matrix
        val type = effect.typeId
        fun value(key: String, fallback: Float): Float =
            effect.valueAt(key, timeMs, effect.params[key] ?: fallback)

        if (type.startsWith("motionx.shake.")) {
            val intensity = value("intensity", 0.4f)
            val frequency = value("frequency", 5f)
            val seed = value("seed", 7f)
            val seconds = presentationTimeUs / 1_000_000.0
            val phase = seconds * frequency * 2.0 * Math.PI
            val direction = Math.toRadians(value("direction", 0f).toDouble())
            val verticalSeed = seed * 1.37
            val n1 = (sin(phase + seed) * 0.6 + sin(phase * 1.7 + seed * 0.31) * 0.4).toFloat()
            val n2 = (sin(phase * 0.87 + verticalSeed) * 0.6 + sin(phase * 2.3 + seed * 0.77) * 0.4).toFloat()
            val dx = (kotlin.math.cos(direction).toFloat() * n1 - kotlin.math.sin(direction).toFloat() * n2) * intensity * 0.035f
            val dy = (kotlin.math.sin(direction).toFloat() * n1 + kotlin.math.cos(direction).toFloat() * n2) * intensity * 0.035f
            val rotation = value("rotationAmount", 0f) * n1 * 0.35f
            val zoom = 1f + value("zoomAmount", 0f) * (0.5f + 0.5f * n2)
            matrix.postScale(zoom, zoom)
            matrix.postRotate(rotation)
            matrix.postTranslate(dx, dy)
        } else if (type.startsWith("motionx.pan.")) {
            val end = effect.endMs
            val start = effect.startMs
            val progress = if (end != null && end > start) {
                ((timeMs - start).toFloat() / (end - start).toFloat()).coerceIn(0f, 1f)
            } else 0.5f
            val eased = when (value("easing", 2f).toInt()) {
                0 -> progress
                1 -> progress * progress
                3 -> 1f - (1f - progress) * (1f - progress)
                else -> progress * progress * (3f - 2f * progress)
            }
            val startX = value("startX", 0f)
            val endX = value("endX", 0f)
            val startY = value("startY", 0f)
            val endY = value("endY", 0f)
            val startScale = value("startScale", 1f).coerceAtLeast(1f)
            val endScale = value("endScale", 1f).coerceAtLeast(1f)
            val x = startX + (endX - startX) * eased
            val y = startY + (endY - startY) * eased
            val scale = startScale + (endScale - startScale) * eased
            matrix.postScale(scale, scale)
            matrix.postTranslate(x, y)
        }
        return matrix
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean = false
}
