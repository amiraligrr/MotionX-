package ir.amiraligrr.motionx.engine.photo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import ir.amiraligrr.motionx.core.model.PhotoDocument
import ir.amiraligrr.motionx.core.model.WatermarkCorner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

enum class PhotoExportFormat(val extension: String, val mimeType: String) {
    JPEG("jpg", "image/jpeg"),
    PNG("png", "image/png"),
    WEBP("webp", "image/webp"),
}

data class PhotoExportOptions(
    val format: PhotoExportFormat = PhotoExportFormat.JPEG,
    val quality: Int = 92,
    val targetLongSide: Int = 0,
    val includeWatermark: Boolean = true,
    val watermarkCorner: WatermarkCorner = WatermarkCorner.BOTTOM_END,
)

data class PhotoExportSummary(
    val file: File,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val format: PhotoExportFormat,
)

object PhotoExporter {

    suspend fun export(
        context: Context,
        sourceUri: Uri,
        document: PhotoDocument,
        options: PhotoExportOptions,
        outputFile: File,
    ): PhotoExportSummary = withContext(Dispatchers.Default) {
        outputFile.parentFile?.mkdirs()
        val decodeLimit = if (options.targetLongSide > 0) {
            (options.targetLongSide * 2).coerceIn(1024, 8192)
        } else 8192
        val decoded = PhotoRenderer.decode(context, sourceUri, maxDimension = decodeLimit, applyOrientation = true)
            ?: throw IllegalStateException("The source image could not be decoded.")
        var rendered = PhotoRenderer.render(
            source = decoded,
            document = document,
            maxDimension = options.targetLongSide.takeIf { it > 0 },
            includeLayers = true,
        )
        if (rendered !== decoded) decoded.recycle()
        if (options.includeWatermark) {
            val watermarked = rendered.copy(Bitmap.Config.ARGB_8888, true)
            PhotoWatermark.draw(watermarked, options.watermarkCorner)
            if (watermarked !== rendered) rendered.recycle()
            rendered = watermarked
        }
        FileOutputStream(outputFile).use { output ->
            val format = when (options.format) {
                PhotoExportFormat.JPEG -> Bitmap.CompressFormat.JPEG
                PhotoExportFormat.PNG -> Bitmap.CompressFormat.PNG
                PhotoExportFormat.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
            }
            val quality = if (options.format == PhotoExportFormat.PNG) 100 else options.quality.coerceIn(30, 100)
            rendered.compress(format, quality, output)
        }
        val summary = PhotoExportSummary(
            file = outputFile,
            width = rendered.width,
            height = rendered.height,
            sizeBytes = outputFile.length(),
            format = options.format,
        )
        rendered.recycle()
        if (!outputFile.exists() || outputFile.length() <= 0L) {
            throw IllegalStateException("The image encoder returned an empty file.")
        }
        summary
    }
}

object PhotoWatermark {
    fun draw(bitmap: Bitmap, corner: WatermarkCorner) {
        val canvas = Canvas(bitmap)
        val width = bitmap.width
        val height = bitmap.height
        val textSize = (width * 0.023f).coerceAtLeast(11f)
        val margin = (width * 0.038f).coerceAtLeast(8f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.textSize = textSize
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            alpha = 190
        }
        val word = "MOTION"
        val xLetter = "X"
        val wordWidth = paint.measureText(word)
        val totalWidth = wordWidth + paint.measureText(xLetter)
        val baseline = when (corner) {
            WatermarkCorner.TOP_START, WatermarkCorner.TOP_END -> margin + textSize
            WatermarkCorner.BOTTOM_START, WatermarkCorner.BOTTOM_END -> height - margin
        }
        val startX = when (corner) {
            WatermarkCorner.TOP_START, WatermarkCorner.BOTTOM_START -> margin
            WatermarkCorner.TOP_END, WatermarkCorner.BOTTOM_END -> width - margin - totalWidth
        }
        val ruleY = if (corner == WatermarkCorner.TOP_START || corner == WatermarkCorner.TOP_END) {
            baseline - textSize * 1.3f
        } else {
            baseline - textSize * 1.45f
        }
        paint.color = Color.argb(130, 155, 170, 190)
        paint.strokeWidth = textSize * 0.05f
        canvas.drawLine(startX, ruleY, startX + totalWidth, ruleY, paint)
        paint.color = Color.WHITE
        canvas.drawText(word, startX, baseline, paint)
        paint.color = Color.rgb(155, 125, 255)
        canvas.drawText(xLetter, startX + wordWidth, baseline, paint)
    }
}
