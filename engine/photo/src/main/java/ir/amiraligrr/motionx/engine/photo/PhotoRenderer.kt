package ir.amiraligrr.motionx.engine.photo

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import ir.amiraligrr.motionx.core.model.PhotoAdjustments
import ir.amiraligrr.motionx.core.model.PhotoDocument
import ir.amiraligrr.motionx.core.model.PhotoLayer
import ir.amiraligrr.motionx.core.model.PhotoLayerType
import java.io.InputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * CPU image pipeline used by preview and export. It keeps the document
 * non-destructive: decode, transform, grade, composite and return a new bitmap.
 */
object PhotoRenderer {

    fun decode(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1600,
        applyOrientation: Boolean = true,
    ): Bitmap? {
        val resolver: ContentResolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
        }
        val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null
        if (!applyOrientation) return decoded
        val orientation = runCatching {
            resolver.openInputStream(uri)?.use { input: InputStream ->
                ExifInterface(input).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
        }
        if (matrix.isIdentity) return decoded
        val corrected = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        if (corrected !== decoded) decoded.recycle()
        return corrected
    }

    fun render(
        source: Bitmap,
        document: PhotoDocument,
        maxDimension: Int? = null,
        includeLayers: Boolean = true,
    ): Bitmap {
        var bitmap = source
        if (maxDimension != null && max(bitmap.width, bitmap.height) > maxDimension) {
            val scale = maxDimension.toFloat() / max(bitmap.width, bitmap.height)
            bitmap = Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true,
            )
        }
        bitmap = applyGeometry(bitmap, document)
        bitmap = applyCrop(bitmap, document)
        bitmap = applyColor(bitmap, PhotoFilters.merge(document.adjustments, document.filterId))
        if (document.adjustments.blur > 0.01f) {
            bitmap = stackBlur(bitmap, (document.adjustments.blur * 24f).toInt().coerceIn(1, 24))
        }
        if (document.adjustments.sharpen > 0.01f) {
            bitmap = sharpen(bitmap, document.adjustments.sharpen)
        }
        if (document.adjustments.glow > 0.01f) {
            bitmap = addGlow(bitmap, document.adjustments.glow)
        }
        if (document.adjustments.vignette > 0.01f || document.adjustments.grain > 0.01f) {
            bitmap = applyTexture(bitmap, document.adjustments)
        }
        if (includeLayers && document.layers.isNotEmpty()) {
            bitmap = applyLayers(bitmap, document.layers)
        }
        return bitmap
    }

    private fun applyGeometry(source: Bitmap, document: PhotoDocument): Bitmap {
        val matrix = Matrix()
        var width = source.width
        var height = source.height
        if (document.rotationDegrees % 360 != 0) {
            matrix.postRotate(document.rotationDegrees.toFloat(), width / 2f, height / 2f)
            if (document.rotationDegrees == 90 || document.rotationDegrees == 270) {
                val tmp = width
                width = height
                height = tmp
            }
        }
        if (document.flipHorizontal) matrix.postScale(-1f, 1f, width / 2f, height / 2f)
        if (document.flipVertical) matrix.postScale(1f, -1f, width / 2f, height / 2f)
        if (abs(document.straighten) > 0.01f) {
            matrix.postRotate(document.straighten, width / 2f, height / 2f)
        }
        if (matrix.isIdentity) return source
        return try {
            Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        } catch (_: Throwable) {
            source
        }
    }

    private fun applyCrop(source: Bitmap, document: PhotoDocument): Bitmap {
        val crop = document.crop
        val left = (crop.left * source.width).toInt().coerceIn(0, source.width - 1)
        val top = (crop.top * source.height).toInt().coerceIn(0, source.height - 1)
        val width = (crop.width * source.width).toInt().coerceIn(1, source.width - left)
        val height = (crop.height * source.height).toInt().coerceIn(1, source.height - top)
        if (left == 0 && top == 0 && width == source.width && height == source.height) return source
        return Bitmap.createBitmap(source, left, top, width, height)
    }

    private fun applyColor(source: Bitmap, a: PhotoAdjustments): Bitmap {
        val saturation = (1f + a.saturation + a.vibrance * 0.5f).coerceIn(0f, 2.6f)
        val contrast = ((1f + a.contrast.coerceIn(-1f, 1f)) / (1.0001f - a.contrast.coerceIn(-1f, 1f))).coerceIn(0.1f, 3f)
        val exposure = 2f.pow(a.exposure.coerceIn(-2f, 2f))
        val temperature = a.temperature.coerceIn(-1f, 1f)
        val tint = a.tint.coerceIn(-1f, 1f)
        val offset = (
            a.brightness * 0.35f +
                a.whites * 0.1f +
                a.highlights * 0.08f -
                a.blacks * 0.08f +
                a.shadows * 0.05f
            ) * 255f
        val red = (exposure * contrast * (1f + temperature * 0.22f + tint * 0.06f)).coerceAtLeast(0f)
        val green = (exposure * contrast * (1f - tint * 0.16f)).coerceAtLeast(0f)
        val blue = (exposure * contrast * (1f - temperature * 0.22f + tint * 0.06f)).coerceAtLeast(0f)
        val matrix = ColorMatrix()
        matrix.setSaturation(saturation)
        val channel = ColorMatrix(
            floatArrayOf(
                red, 0f, 0f, 0f, offset,
                0f, green, 0f, 0f, offset * 0.9f,
                0f, 0f, blue, 0f, offset * 0.9f,
                0f, 0f, 0f, 1f, 0f,
            )
        )
        matrix.postConcat(channel)
        val result = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(matrix)
        }
        canvas.drawBitmap(source, 0f, 0f, paint)
        return result
    }

    private fun applyTexture(source: Bitmap, adjustments: PhotoAdjustments): Bitmap {
        val result = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(result)
        if (adjustments.vignette > 0.01f) {
            val radius = max(result.width, result.height) * 0.75f
            val shader = RadialGradient(
                result.width / 2f,
                result.height / 2f,
                radius,
                intArrayOf(Color.TRANSPARENT, Color.argb((adjustments.vignette * 170).toInt().coerceIn(0, 255), 0, 0, 0)),
                floatArrayOf(0.45f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawRect(
                0f, 0f, result.width.toFloat(), result.height.toFloat(),
                Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader },
            )
        }
        if (adjustments.grain > 0.01f) {
            val noise = createNoiseBitmap(max(1, result.width / 3), max(1, result.height / 3))
            val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
                alpha = (adjustments.grain * 90).toInt().coerceIn(0, 255)
            }
            canvas.drawBitmap(noise, null, android.graphics.Rect(0, 0, result.width, result.height), paint)
            noise.recycle()
        }
        return result
    }

    private fun createNoiseBitmap(width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(width * height)
        var seed = 0x9E3779B9L
        for (i in pixels.indices) {
            seed = seed * 1664525 + 1013904223
            val value = ((seed shr 24) and 0xFF).toInt()
            pixels[i] = Color.argb(255, value, value, value)
        }
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
        return bitmap
    }

    private fun addGlow(source: Bitmap, amount: Float): Bitmap {
        val blurRadius = (8 + amount * 30).toInt().coerceIn(1, 40)
        val blurred = stackBlur(source, blurRadius)
        val result = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        canvas.drawBitmap(source, 0f, 0f, null)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
            alpha = (amount * 190).toInt().coerceIn(0, 255)
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
        }
        canvas.drawBitmap(blurred, 0f, 0f, paint)
        blurred.recycle()
        return result
    }

    private fun applyLayers(source: Bitmap, layers: List<PhotoLayer>): Bitmap {
        val result = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(result)
        layers.forEach { layer ->
            if (layer.type != PhotoLayerType.TEXT && layer.type != PhotoLayerType.STICKER) return@forEach
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = runCatching { Color.parseColor(layer.color) }.getOrDefault(Color.WHITE)
                textSize = layer.fontSize * source.width / 1080f * layer.scale
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                alpha = (layer.opacity * 255).toInt().coerceIn(0, 255)
                setShadowLayer(6f, 0f, 3f, 0xAA000000.toInt())
            }
            val text = if (layer.type == PhotoLayerType.STICKER) layer.text else layer.text
            val x = layer.x * source.width
            val y = layer.y * source.height
            canvas.save()
            canvas.rotate(layer.rotation, x, y)
            val width = paint.measureText(text)
            canvas.drawText(text, x - width / 2f, y, paint)
            canvas.restore()
        }
        return result
    }

    private fun sharpen(source: Bitmap, amount: Float): Bitmap {
        val width = source.width
        val height = source.height
        val input = IntArray(width * height)
        source.getPixels(input, 0, width, 0, 0, width, height)
        val output = IntArray(width * height)
        val center = 1f + 4f * amount
        val edge = -amount
        for (y in 0 until height) {
            for (x in 0 until width) {
                val index = y * width + x
                val c = input[index]
                val left = input[y * width + (x - 1).coerceAtLeast(0)]
                val right = input[y * width + (x + 1).coerceAtMost(width - 1)]
                val top = input[(y - 1).coerceAtLeast(0) * width + x]
                val bottom = input[(y + 1).coerceAtMost(height - 1) * width + x]
                fun channel(component: Int): Int {
                    val centerValue = when (component) {
                        0 -> Color.red(c); 1 -> Color.green(c); else -> Color.blue(c)
                    }
                    val leftValue = when (component) {
                        0 -> Color.red(left); 1 -> Color.green(left); else -> Color.blue(left)
                    }
                    val rightValue = when (component) {
                        0 -> Color.red(right); 1 -> Color.green(right); else -> Color.blue(right)
                    }
                    val topValue = when (component) {
                        0 -> Color.red(top); 1 -> Color.green(top); else -> Color.blue(top)
                    }
                    val bottomValue = when (component) {
                        0 -> Color.red(bottom); 1 -> Color.green(bottom); else -> Color.blue(bottom)
                    }
                    val value = centerValue * center + (leftValue + rightValue + topValue + bottomValue) * edge
                    return value.toInt().coerceIn(0, 255)
                }
                output[index] = Color.argb(Color.alpha(c), channel(0), channel(1), channel(2))
            }
        }
        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        result.setPixels(output, 0, width, 0, 0, width, height)
        return result
    }

    private fun stackBlur(source: Bitmap, radius: Int): Bitmap {
        if (radius < 1) return source
        // Downscale before blur to keep mid-range devices responsive; the preview and
        // export both use the same algorithm, only the working resolution differs.
        val scale = (32f / max(1, radius)).coerceIn(0.08f, 1f)
        val small = if (scale < 1f) {
            Bitmap.createScaledBitmap(source, max(1, (source.width * scale).toInt()), max(1, (source.height * scale).toInt()), true)
        } else source
        val width = small.width
        val height = small.height
        val pixels = IntArray(width * height)
        small.getPixels(pixels, 0, width, 0, 0, width, height)
        val blurred = IntArray(width * height)
        val r = radius.coerceAtLeast(1)
        // Separable box blur, two passes.
        repeat(2) {
            val temp = IntArray(width * height)
            for (y in 0 until height) {
                var sumR = 0; var sumG = 0; var sumB = 0
                for (x in -r..r) {
                    val xx = x.coerceIn(0, width - 1)
                    val c = pixels[y * width + xx]
                    sumR += Color.red(c); sumG += Color.green(c); sumB += Color.blue(c)
                }
                for (x in 0 until width) {
                    temp[y * width + x] = Color.rgb(
                        (sumR / (2 * r + 1)).coerceIn(0, 255),
                        (sumG / (2 * r + 1)).coerceIn(0, 255),
                        (sumB / (2 * r + 1)).coerceIn(0, 255),
                    )
                    val removeX = (x - r).coerceIn(0, width - 1)
                    val addX = (x + r + 1).coerceIn(0, width - 1)
                    val remove = pixels[y * width + removeX]
                    val add = pixels[y * width + addX]
                    sumR += Color.red(add) - Color.red(remove)
                    sumG += Color.green(add) - Color.green(remove)
                    sumB += Color.blue(add) - Color.blue(remove)
                }
            }
            for (x in 0 until width) {
                var sumR = 0; var sumG = 0; var sumB = 0
                for (y in -r..r) {
                    val yy = y.coerceIn(0, height - 1)
                    val c = temp[yy * width + x]
                    sumR += Color.red(c); sumG += Color.green(c); sumB += Color.blue(c)
                }
                for (y in 0 until height) {
                    blurred[y * width + x] = Color.rgb(
                        (sumR / (2 * r + 1)).coerceIn(0, 255),
                        (sumG / (2 * r + 1)).coerceIn(0, 255),
                        (sumB / (2 * r + 1)).coerceIn(0, 255),
                    )
                    val removeY = (y - r).coerceIn(0, height - 1)
                    val addY = (y + r + 1).coerceIn(0, height - 1)
                    val remove = temp[removeY * width + x]
                    val add = temp[addY * width + x]
                    sumR += Color.red(add) - Color.red(remove)
                    sumG += Color.green(add) - Color.green(remove)
                    sumB += Color.blue(add) - Color.blue(remove)
                }
            }
        }
        val resultSmall = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        resultSmall.setPixels(blurred, 0, width, 0, 0, width, height)
        if (small !== source) {
            val result = Bitmap.createScaledBitmap(resultSmall, source.width, source.height, true)
            small.recycle()
            resultSmall.recycle()
            return result
        }
        return resultSmall
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDimension: Int): Int {
        var sample = 1
        while (width / sample > maxDimension * 2 || height / sample > maxDimension * 2) {
            sample *= 2
        }
        return sample.coerceAtLeast(1)
    }
}
