package ir.amiraligrr.motionx.engine.effects

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlaySettings
import androidx.media3.effect.TextureOverlay
import ir.amiraligrr.motionx.core.model.MotionXProject
import ir.amiraligrr.motionx.core.model.TextAlignment
import ir.amiraligrr.motionx.core.model.TextAnimation
import ir.amiraligrr.motionx.core.model.TextSpec
import ir.amiraligrr.motionx.core.model.TimelineEngine
import ir.amiraligrr.motionx.core.model.WatermarkCorner
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * Text and watermark are rendered into full-composition transparent bitmaps. This
 * keeps placement identical between CompositionPlayer preview and Transformer
 * export and supports Persian shaping through Android's text stack.
 */
object CompositionOverlays {

    fun textOverlays(project: MotionXProject): List<TextureOverlay> {
        val width = project.canvas.width.coerceIn(360, 1440)
        val height = project.canvas.height.coerceIn(360, 2560)
        return TimelineEngine.textClips(project).mapNotNull { clip ->
            val spec = clip.text ?: return@mapNotNull null
            MotionXTextOverlay(
                spec = spec,
                startMs = clip.startMs,
                endMs = clip.endMs,
                width = width,
                height = height,
            )
        }
    }

    fun watermarkOverlay(
        width: Int,
        height: Int,
        corner: WatermarkCorner,
    ): TextureOverlay = MotionXWatermarkOverlay(
        width = width.coerceIn(360, 1440),
        height = height.coerceIn(360, 2560),
        corner = corner,
    )
}

internal class MotionXTextOverlay(
    private val spec: TextSpec,
    private val startMs: Long,
    private val endMs: Long,
    private val width: Int,
    private val height: Int,
) : BitmapOverlay() {

    private var cachedKey: String = ""
    private var cachedBitmap: Bitmap? = null

    override fun getBitmap(presentationTimeUs: Long): Bitmap {
        val timeMs = presentationTimeUs / 1000L
        if (timeMs < startMs || timeMs > endMs) {
            return transparentPixel
        }
        val text = when (spec.animation) {
            TextAnimation.TYPEWRITER -> {
                val duration = max(1L, spec.animationDurationMs)
                val progress = ((timeMs - startMs).toFloat() / duration).coerceIn(0f, 1f)
                val visible = (spec.text.length * progress).toInt().coerceIn(0, spec.text.length)
                spec.text.substring(0, visible)
            }
            else -> spec.text
        }
        val key = "$text|${spec.hashCode()}|$width|$height"
        if (key == cachedKey && cachedBitmap != null) return cachedBitmap!!
        val bitmap = renderText(text)
        cachedKey = key
        cachedBitmap = bitmap
        return bitmap
    }

    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
        val timeMs = presentationTimeUs / 1000L
        if (timeMs < startMs || timeMs > endMs) {
            return baseSettings(alpha = 0f)
        }
        if (spec.animation == TextAnimation.NONE) return baseSettings(alpha = 1f)
        val progress = ((timeMs - startMs).toFloat() / max(1f, spec.animationDurationMs.toFloat())).coerceIn(0f, 1f)
        val eased = 1f - (1f - progress) * (1f - progress)
        return when (spec.animation) {
            TextAnimation.FADE -> baseSettings(alpha = eased)
            TextAnimation.SLIDE_UP -> OverlaySettings.Builder()
                .setAlphaScale(eased)
                .setBackgroundFrameAnchor(0f, -0.08f * (1f - eased))
                .setOverlayFrameAnchor(0f, 0f)
                .setScale(1f, 1f)
                .build()
            TextAnimation.POP -> OverlaySettings.Builder()
                .setAlphaScale(eased)
                .setBackgroundFrameAnchor(0f, 0f)
                .setOverlayFrameAnchor(0f, 0f)
                .setScale(0.9f + 0.1f * eased, 0.9f + 0.1f * eased)
                .build()
            TextAnimation.TYPEWRITER -> baseSettings(alpha = 1f)
            TextAnimation.NONE -> baseSettings(alpha = 1f)
        }
    }

    private fun baseSettings(alpha: Float): OverlaySettings =
        OverlaySettings.Builder()
            .setAlphaScale(alpha)
            .setBackgroundFrameAnchor(0f, 0f)
            .setOverlayFrameAnchor(0f, 0f)
            .setScale(1f, 1f)
            .build()

    private fun renderText(text: String): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        if (text.isEmpty()) return bitmap
        val canvas = Canvas(bitmap)
        val scale = width / 1080f
        val fontSize = (spec.fontSize * scale).coerceAtLeast(10f)
        val fill = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.textSize = fontSize
            color = parseColor(spec.color, Color.WHITE)
            typeface = Typeface.create("sans-serif", if (spec.bold) Typeface.BOLD else Typeface.NORMAL)
            if (spec.italic) textSkewX = -0.18f
            textAlign = Paint.Align.LEFT
            if (spec.shadow) {
                setShadowLayer(fontSize * 0.12f, 0f, fontSize * 0.05f, 0xCC000000.toInt())
            }
        }
        val maxWidth = (width * 0.84f).toInt()
        val measured = spec.text.split('\n').maxOfOrNull { line ->
            fill.measureText(line)
        }?.toInt() ?: 0
        val layoutWidth = min(maxWidth, max(measured + (fontSize * 0.9f).toInt(), (fontSize * 3).toInt())).coerceAtLeast(1)
        val alignment = when (spec.alignment) {
            TextAlignment.LEFT -> Layout.Alignment.ALIGN_NORMAL
            TextAlignment.CENTER -> Layout.Alignment.ALIGN_CENTER
            TextAlignment.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
        }
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, fill, layoutWidth)
            .setAlignment(alignment)
            .setIncludePad(false)
            .setLineSpacing(0f, 1.05f)
            .build()
        val padding = (fontSize * 0.34f).toInt().coerceAtLeast(6)
        val boxWidth = layout.width + padding * 2
        val boxHeight = layout.height + padding * 2
        val centerX = width * 0.5f + spec.positionX * width * 0.5f
        val centerY = height * 0.5f - spec.positionY * height * 0.5f
        val left = (centerX - boxWidth / 2f).coerceIn(0f, (width - boxWidth).coerceAtLeast(0).toFloat())
        val top = (centerY - boxHeight / 2f).coerceIn(0f, (height - boxHeight).coerceAtLeast(0).toFloat())

        val background = parseColor(spec.backgroundColor, Color.TRANSPARENT)
        if (Color.alpha(background) > 0) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = background }
            val radius = fontSize * 0.25f
            canvas.drawRoundRect(
                RectF(left, top, left + boxWidth, top + boxHeight),
                radius,
                radius,
                paint,
            )
        }
        canvas.save()
        canvas.translate(left + padding, top + padding)
        if (spec.outlineWidth > 0f && Color.alpha(parseColor(spec.outlineColor, 0)) > 0) {
            val stroke = TextPaint(fill).apply {
                style = Paint.Style.STROKE
                strokeWidth = spec.outlineWidth * scale
                color = parseColor(spec.outlineColor, Color.BLACK)
                clearShadowLayer()
            }
            val strokeLayout = StaticLayout.Builder.obtain(text, 0, text.length, stroke, layoutWidth)
                .setAlignment(alignment)
                .setIncludePad(false)
                .setLineSpacing(0f, 1.05f)
                .build()
            strokeLayout.draw(canvas)
        }
        layout.draw(canvas)
        canvas.restore()
        return bitmap
    }
}

internal class MotionXWatermarkOverlay(
    private val width: Int,
    private val height: Int,
    private val corner: WatermarkCorner,
) : BitmapOverlay() {

    private val bitmap: Bitmap by lazy { renderWatermark() }

    override fun getBitmap(presentationTimeUs: Long): Bitmap = bitmap

    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings =
        OverlaySettings.Builder()
            .setAlphaScale(0.78f)
            .setBackgroundFrameAnchor(0f, 0f)
            .setOverlayFrameAnchor(0f, 0f)
            .setScale(1f, 1f)
            .build()

    private fun renderWatermark(): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val textSize = (width * 0.024f).coerceAtLeast(12f)
        val word = "MOTION"
        val xLetter = "X"
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.textSize = textSize
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            letterSpacing = 0.02f
        }
        val wordWidth = paint.measureText(word)
        val xWidth = paint.measureText(xLetter)
        val totalWidth = wordWidth + xWidth
        val margin = width * 0.045f
        val baseline = when (corner) {
            WatermarkCorner.TOP_START, WatermarkCorner.TOP_END -> margin + textSize
            WatermarkCorner.BOTTOM_START, WatermarkCorner.BOTTOM_END -> height - margin
        }
        val startX = when (corner) {
            WatermarkCorner.TOP_START, WatermarkCorner.BOTTOM_START -> margin
            WatermarkCorner.TOP_END, WatermarkCorner.BOTTOM_END -> width - margin - totalWidth
        }
        // Thin accent rule above the wordmark for a recognisable, restrained mark.
        val ruleY = if (corner == WatermarkCorner.TOP_START || corner == WatermarkCorner.TOP_END) {
            baseline - textSize * 1.3f
        } else {
            baseline - textSize * 1.45f
        }
        val rule = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(150, 34, 211, 238)
            strokeWidth = textSize * 0.055f
        }
        canvas.drawLine(startX, ruleY, startX + totalWidth, ruleY, rule)
        paint.color = Color.argb(210, 255, 255, 255)
        canvas.drawText(word, startX, baseline, paint)
        paint.color = Color.argb(225, 139, 92, 246)
        canvas.drawText(xLetter, startX + wordWidth, baseline, paint)
        return bitmap
    }
}

private val transparentPixel: Bitmap by lazy {
    Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
}

private fun parseColor(hex: String, fallback: Int): Int = try {
    Color.parseColor(hex)
} catch (_: Throwable) {
    fallback
}
