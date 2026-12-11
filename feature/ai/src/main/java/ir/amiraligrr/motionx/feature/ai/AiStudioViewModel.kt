package ir.amiraligrr.motionx.feature.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.Segmenter
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import ir.amiraligrr.motionx.core.common.IoDispatcher
import ir.amiraligrr.motionx.core.model.PhotoAdjustments
import ir.amiraligrr.motionx.core.model.PhotoDocument
import ir.amiraligrr.motionx.core.storage.MediaStoreWriter
import ir.amiraligrr.motionx.core.storage.ProjectFiles
import ir.amiraligrr.motionx.engine.photo.PhotoRenderer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import javax.inject.Inject

enum class AiTool { ENHANCE, BACKGROUND_REMOVAL, REFRAME }

data class AiStudioUiState(
    val processing: Boolean = false,
    val activeTool: AiTool? = null,
    val source: Bitmap? = null,
    val result: Bitmap? = null,
    val savedUri: Uri? = null,
    val savedFile: File? = null,
    val error: String? = null,
    val consentAccepted: Boolean = false,
)

@HiltViewModel
class AiStudioViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val projectFiles: ProjectFiles,
    private val mediaStoreWriter: MediaStoreWriter,
    @IoDispatcher private val io: CoroutineDispatcher,
) : ViewModel() {

    private val _state = MutableStateFlow(AiStudioUiState())
    val state: StateFlow<AiStudioUiState> = _state.asStateFlow()

    private val segmenter: Segmenter by lazy {
        Segmentation.getClient(
            SelfieSegmenterOptions.Builder()
                .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
                .build()
        )
    }
    private val faceDetector by lazy {
        FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_NONE)
                .setContourMode(FaceDetectorOptions.CONTOUR_MODE_NONE)
                .build()
        )
    }

    fun setConsent(accepted: Boolean) {
        _state.update { it.copy(consentAccepted = accepted) }
    }

    fun run(tool: AiTool, uri: Uri) {
        if (_state.value.processing) return
        viewModelScope.launch {
            _state.update { it.copy(processing = true, activeTool = tool, error = null, result = null, savedUri = null, savedFile = null) }
            runCatching {
                val source = withContext(io) {
                    PhotoRenderer.decode(context, uri, maxDimension = 2048, applyOrientation = true)
                } ?: error("Could not decode the image.")
                _state.update { it.copy(source = source) }
                when (tool) {
                    AiTool.ENHANCE -> enhance(source)
                    AiTool.BACKGROUND_REMOVAL -> removeBackground(source)
                    AiTool.REFRAME -> reframe(source)
                }
            }.onFailure { error ->
                _state.update { it.copy(processing = false, error = error.message ?: "AI processing failed") }
            }
        }
    }

    private suspend fun enhance(source: Bitmap): Bitmap = withContext(io) {
        val analysis = analyze(source)
        val adjustments = PhotoAdjustments(
            exposure = analysis.exposure,
            contrast = analysis.contrast,
            saturation = analysis.saturation,
            vibrance = analysis.vibrance,
            shadows = analysis.shadows,
            highlights = analysis.highlights,
        )
        val rendered = PhotoRenderer.render(
            source = source,
            document = PhotoDocument(assetId = "ai-enhance", adjustments = adjustments),
            maxDimension = 2048,
        )
        finish(rendered, "jpg", "image/jpeg")
        rendered
    }

    private suspend fun removeBackground(source: Bitmap): Bitmap = withContext(io) {
        val input = InputImage.fromBitmap(source, 0)
        val segmentation = segmenter.process(input).awaitResult()
        val maskWidth = segmentation.width
        val maskHeight = segmentation.height
        val confidenceBuffer = segmentation.buffer.asFloatBuffer()
        val mask = Bitmap.createBitmap(maskWidth, maskHeight, Bitmap.Config.ARGB_8888)
        val maskConfidencePixels = IntArray(maskWidth * maskHeight)
        for (i in maskConfidencePixels.indices) {
            val confidence = if (i < confidenceBuffer.limit()) confidenceBuffer.get(i).coerceIn(0f, 1f) else 0f
            val value = (confidence * 255f).toInt().coerceIn(0, 255)
            maskConfidencePixels[i] = Color.argb(255, value, value, value)
        }
        mask.setPixels(maskConfidencePixels, 0, maskWidth, 0, 0, maskWidth, maskHeight)
        val scaledMask = if (mask.width != source.width || mask.height != source.height) {
            Bitmap.createScaledBitmap(mask, source.width, source.height, true)
        } else mask
        val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val sourcePixels = IntArray(source.width * source.height)
        val maskPixels = IntArray(source.width * source.height)
        source.getPixels(sourcePixels, 0, source.width, 0, 0, source.width, source.height)
        scaledMask.getPixels(maskPixels, 0, source.width, 0, 0, source.width, source.height)
        for (i in sourcePixels.indices) {
            val maskValue = Color.red(maskPixels[i])
            val confidence = (maskValue / 255f).coerceIn(0f, 1f)
            val alpha = ((confidence - 0.25f) / 0.5f).coerceIn(0f, 1f)
            sourcePixels[i] = (sourcePixels[i] and 0x00FFFFFF) or ((alpha * 255).toInt() shl 24)
        }
        output.setPixels(sourcePixels, 0, source.width, 0, 0, source.width, source.height)
        if (scaledMask !== mask) scaledMask.recycle()
        finish(output, "png", "image/png")
        output
    }

    private suspend fun reframe(source: Bitmap): Bitmap = withContext(io) {
        val faces = faceDetector.process(InputImage.fromBitmap(source, 0)).awaitResult()
        val face = faces.maxByOrNull { it.boundingBox.width() * it.boundingBox.height() }
        val targetWidth = min(source.width, (source.height * 9f / 16f).toInt()).coerceAtLeast(9)
        val targetHeight = (targetWidth * 16f / 9f).toInt().coerceAtMost(source.height)
        val centerX = face?.boundingBox?.centerX() ?: (source.width / 2)
        val centerY = face?.boundingBox?.centerY() ?: (source.height / 2)
        val cropWidth = (source.width / 2).coerceAtMost(targetWidth)
        val cropHeight = (cropWidth * 16f / 9f).toInt().coerceAtMost(source.height)
        val cropLeft = (centerX - cropWidth / 2).coerceIn(0, source.width - cropWidth)
        val cropTop = (centerY - cropHeight / 2).coerceIn(0, source.height - cropHeight)
        val cropped = Bitmap.createBitmap(source, cropLeft, cropTop, cropWidth, cropHeight)
        finish(cropped, "jpg", "image/jpeg")
        cropped
    }

    private suspend fun finish(bitmap: Bitmap, extension: String, mime: String) {
        val file = projectFiles.newExportFile(extension)
        withContext(io) {
            FileOutputStream(file).use { output ->
                bitmap.compress(
                    if (extension == "png") Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG,
                    94,
                    output,
                )
            }
        }
        val uri = mediaStoreWriter.publishImage(file, mime)
        _state.update { it.copy(processing = false, result = bitmap, savedUri = uri, savedFile = file) }
    }

    private fun analyze(source: Bitmap): Analysis {
        val sample = Bitmap.createScaledBitmap(source, 256, (256f * source.height / source.width).toInt().coerceAtLeast(1), true)
        val pixels = IntArray(sample.width * sample.height)
        sample.getPixels(pixels, 0, sample.width, 0, 0, sample.width, sample.height)
        val luminance = FloatArray(pixels.size)
        var saturationSum = 0f
        var lumaSum = 0f
        pixels.forEachIndexed { index, color ->
            val r = Color.red(color) / 255f
            val g = Color.green(color) / 255f
            val b = Color.blue(color) / 255f
            val luma = r * 0.2126f + g * 0.7152f + b * 0.0722f
            luminance[index] = luma
            lumaSum += luma
            val maxC = max(r, max(g, b))
            val minC = min(r, min(g, b))
            saturationSum += if (maxC > 0f) (maxC - minC) / maxC else 0f
        }
        sample.recycle()
        luminance.sort()
        val mean = (lumaSum / luminance.size).coerceIn(0.01f, 0.99f)
        val low = luminance[(luminance.size * 0.02f).toInt().coerceIn(0, luminance.lastIndex)]
        val high = luminance[(luminance.size * 0.98f).toInt().coerceIn(0, luminance.lastIndex)]
        val span = (high - low).coerceAtLeast(0.05f)
        val averageSaturation = saturationSum / max(1, pixels.size)
        return Analysis(
            exposure = log2(0.5f / mean).coerceIn(-1.2f, 1.2f),
            contrast = ((0.86f - span) * 1.6f).coerceIn(-0.1f, 0.35f),
            saturation = if (averageSaturation < 0.28f) 0.12f else 0f,
            vibrance = if (averageSaturation < 0.4f) 0.16f else 0.06f,
            shadows = if (low < 0.05f) 0.15f else 0f,
            highlights = if (high > 0.97f) -0.12f else 0f,
        )
    }

    data class Analysis(
        val exposure: Float,
        val contrast: Float,
        val saturation: Float,
        val vibrance: Float,
        val shadows: Float,
        val highlights: Float,
    )

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    fun reset() {
        _state.update { AiStudioUiState(consentAccepted = it.consentAccepted) }
    }

    override fun onCleared() {
        segmenter.close()
        faceDetector.close()
        super.onCleared()
    }
}

private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { value ->
        if (continuation.isActive) continuation.resume(value)
    }
    addOnFailureListener { error ->
        if (continuation.isActive) continuation.resumeWithException(error)
    }
    addOnCanceledListener {
        if (continuation.isActive) continuation.cancel()
    }
}
