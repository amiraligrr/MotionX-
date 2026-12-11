package ir.amiraligrr.motionx.engine.video

import android.content.Context
import android.media.MediaMetadataRetriever
import androidx.media3.common.MimeTypes
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import ir.amiraligrr.motionx.core.model.MotionXProject
import ir.amiraligrr.motionx.core.model.VideoCodec
import ir.amiraligrr.motionx.core.model.VideoExportOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class ExportSummary(
    val file: File,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val sizeBytes: Long,
    val hasAudio: Boolean,
    val encoderName: String,
    val mimeType: String,
)

class VideoExportException(
    message: String,
    val code: String = "EXPORT_FAILED",
    cause: Throwable? = null,
) : Exception(message, cause)

/**
 * Runs Media3 Transformer on the main looper (required by its API) while exposing a
 * suspending, cancellable call. The caller owns the output file lifecycle.
 */
class VideoExporter(private val context: Context) {

    private var transformer: Transformer? = null

    suspend fun export(
        project: MotionXProject,
        options: VideoExportOptions,
        includeWatermark: Boolean,
        outputFile: File,
        onProgress: (Float) -> Unit,
    ): ExportSummary = withContext(Dispatchers.Main) {
        if (outputFile.exists()) outputFile.delete()
        outputFile.parentFile?.mkdirs()

        val target = DeviceCapabilities.outputSize(project.canvas.width, project.canvas.height, options.resolution)
        if (!DeviceCapabilities.isSupported(options.codec, target.first, target.second, options.fps)) {
            throw VideoExportException(
                "This device cannot encode ${options.codec.name} at ${target.first}x${target.second}.",
                code = "UNSUPPORTED_CODEC",
            )
        }
        val composition = CompositionFactory.build(
            context = context,
            project = project,
            includeWatermark = includeWatermark,
            target = CompositionFactory.ExportTarget(
                width = target.first,
                height = target.second,
                fps = options.fps,
                includeWatermark = includeWatermark,
            ),
        )

        val encoderFactoryBuilder = DefaultEncoderFactory.Builder(context)
            .setEnableFallback(true)
        if (options.bitrate > 0) {
            encoderFactoryBuilder.setRequestedVideoEncoderSettings(
                VideoEncoderSettings.Builder()
                    .setBitrate(options.bitrate)
                    .build()
            )
        }
        val transformerInstance = Transformer.Builder(context)
            .setVideoMimeType(if (options.codec == VideoCodec.HEVC) MimeTypes.VIDEO_H265 else MimeTypes.VIDEO_H264)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .setEncoderFactory(encoderFactoryBuilder.build())
            .build()
        transformer = transformerInstance

        val result: ExportResult = suspendCancellableCoroutine { continuation ->
            val progressHolder = androidx.media3.transformer.ProgressHolder()
            transformerInstance.addListener(object : Transformer.Listener {
                override fun onCompleted(composition: androidx.media3.transformer.Composition, exportResult: ExportResult) {
                    if (continuation.isActive) continuation.resume(exportResult)
                }

                override fun onError(
                    composition: androidx.media3.transformer.Composition,
                    exportResult: ExportResult,
                    exportException: androidx.media3.transformer.ExportException,
                ) {
                    if (continuation.isActive) {
                        continuation.resumeWithException(
                            VideoExportException(
                                exportException.message ?: "Export failed",
                                code = exportException.errorCodeName ?: "EXPORT_FAILED",
                                cause = exportException,
                            )
                        )
                    }
                }
            })
            try {
                transformerInstance.start(composition, outputFile.absolutePath)
            } catch (error: Throwable) {
                if (continuation.isActive) {
                    continuation.resumeWithException(
                        VideoExportException(error.message ?: "Could not start export", cause = error)
                    )
                }
            }

            val ticker = android.os.Handler(android.os.Looper.getMainLooper())
            val runnable = object : Runnable {
                override fun run() {
                    if (!continuation.isActive) return
                    val status = transformerInstance.getProgress(progressHolder)
                    if (status == Transformer.PROGRESS_STATE_AVAILABLE) {
                        onProgress(progressHolder.progress / 100f)
                    }
                    ticker.postDelayed(this, 350L)
                }
            }
            ticker.post(runnable)
            continuation.invokeOnCancellation {
                runCatching { transformerInstance.cancel() }
                ticker.removeCallbacksAndMessages(null)
            }
        }

        transformer = null
        if (!outputFile.exists() || outputFile.length() <= 0L) {
            outputFile.delete()
            throw VideoExportException("The encoder returned an empty file.", code = "EMPTY_OUTPUT")
        }

        val verifier = MediaMetadataRetriever()
        var width = target.first
        var height = target.second
        var durationMs = result.durationMs
        var hasAudio = false
        try {
            verifier.setDataSource(outputFile.absolutePath)
            width = verifier.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: width
            height = verifier.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: height
            durationMs = verifier.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: durationMs
            hasAudio = verifier.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
        } catch (_: Throwable) {
            // The file size check already passed; metadata is best effort.
        } finally {
            verifier.release()
        }
        if (durationMs <= 0L) {
            outputFile.delete()
            throw VideoExportException("The exported file has no playable duration.", code = "INVALID_OUTPUT")
        }
        ExportSummary(
            file = outputFile,
            width = width,
            height = height,
            durationMs = durationMs,
            sizeBytes = outputFile.length(),
            hasAudio = hasAudio,
            encoderName = result.videoEncoderName ?: "unknown",
            mimeType = result.videoMimeType ?: "",
        )
    }

    fun cancel() {
        transformer?.cancel()
        transformer = null
    }
}
