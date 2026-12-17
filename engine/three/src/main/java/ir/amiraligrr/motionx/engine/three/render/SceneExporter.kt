package ir.amiraligrr.motionx.engine.three.render

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.opengl.GLES30
import android.view.Surface
import ir.amiraligrr.motionx.core.model.PreviewQualityPresets
import ir.amiraligrr.motionx.core.model.PreviewQualitySettings
import ir.amiraligrr.motionx.core.model.Scene3DDocument
import ir.amiraligrr.motionx.engine.three.math.OrbitCamera
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.ceil

data class ExportOptions(
    val width: Int = 1280,
    val height: Int = 720,
    val fps: Int = 30,
    val startMs: Long = 0L,
    val durationMs: Long? = null,
    val bitrate: Int = 0,
    /** Final export quality is fixed and never reads preview quality settings. */
    val quality: PreviewQualitySettings = PreviewQualityPresets.exportQuality(),
)

/**
 * Final offline rendering for the 3D studio. It always uses [PreviewQualityPresets.exportQuality]
 * (full resolution, max shadow/texture/effect/SSAO quality, real multi-sample motion
 * blur) regardless of the preview preset selected in the editor.
 */
class SceneExporter(private val context: Context) {

    private val exportsDir: File get() = File(context.cacheDir, "exports").apply { mkdirs() }

    suspend fun exportFrame(
        document: Scene3DDocument,
        timeMs: Long,
        width: Int,
        height: Int,
        jpeg: Boolean = false,
        options: ExportOptions = ExportOptions(width = width, height = height),
        onProgress: (Float) -> Unit = {},
    ): File = withContext(Dispatchers.Default) {
        val outW = width.coerceIn(64, 4096).let { it - (it % 2) }
        val outH = height.coerceIn(64, 4096).let { it - (it % 2) }
        val file = File(exportsDir, "MotionX3D_${System.currentTimeMillis()}.${if (jpeg) "jpg" else "png"}")
        val gles = OffscreenGles()
        val renderer = GlesSceneRenderer(context)
        try {
            gles.makePbufferCurrent()
            val fboIds = IntArray(1)
            GLES30.glGenFramebuffers(1, fboIds, 0)
            val rboIds = IntArray(1)
            GLES30.glGenRenderbuffers(1, rboIds, 0)
            GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, rboIds[0])
            GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, GLES30.GL_RGBA8, outW, outH)
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboIds[0])
            GLES30.glFramebufferRenderbuffer(
                GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_RENDERBUFFER, rboIds[0],
            )
            val status = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
            if (status != GLES30.GL_FRAMEBUFFER_COMPLETE) throw IllegalStateException("Export FBO incomplete: $status")

            renderer.render(
                document = document,
                timeMs = timeMs,
                orbit = OrbitCamera(),
                settings = options.quality,
                outputWidth = outW,
                outputHeight = outH,
                targetFramebuffer = fboIds[0],
                options = RenderOptions(selectedObjectId = null, showSelectionOutline = false, useSceneCamera = true),
            )
            onProgress(0.6f)
            val pixels = ByteBuffer.allocateDirect(outW * outH * 4).order(ByteOrder.LITTLE_ENDIAN)
            GLES30.glPixelStorei(GLES30.GL_PACK_ALIGNMENT, 1)
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboIds[0])
            GLES30.glReadPixels(0, 0, outW, outH, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, pixels)
            pixels.position(0)
            val argb = IntArray(outW * outH)
            val raw = ByteArray(outW * outH * 4)
            pixels.get(raw)
            // glReadPixels is bottom-up with RGBA channel order; Bitmap wants top-down ARGB ints.
            for (row in 0 until outH) {
                val srcRow = outH - 1 - row
                for (col in 0 until outW) {
                    val i = (srcRow * outW + col) * 4
                    val r = raw[i].toInt() and 0xFF
                    val g = raw[i + 1].toInt() and 0xFF
                    val b = raw[i + 2].toInt() and 0xFF
                    val a = raw[i + 3].toInt() and 0xFF
                    argb[row * outW + col] = (a shl 24) or (r shl 16) or (g shl 8) or b
                }
            }
            val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            bitmap.setPixels(argb, 0, outW, 0, 0, outW, outH)
            FileOutputStream(file).use { out ->
                bitmap.compress(if (jpeg) Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG, if (jpeg) 95 else 100, out)
            }
            bitmap.recycle()
            GLES30.glDeleteFramebuffers(1, fboIds, 0)
            GLES30.glDeleteRenderbuffers(1, rboIds, 0)
            onProgress(1f)
            file
        } catch (t: Throwable) {
            file.delete()
            throw t
        } finally {
            renderer.release()
            gles.release()
        }
    }

    suspend fun exportVideo(
        document: Scene3DDocument,
        options: ExportOptions,
        onProgress: (Float) -> Unit = {},
        isCancelled: () -> Boolean = { false },
    ): File = withContext(Dispatchers.Default) {
        val outW = options.width.coerceIn(64, 2160).let { it - (it % 2) }
        val outH = options.height.coerceIn(64, 2160).let { it - (it % 2) }
        val fps = options.fps.coerceIn(1, 60)
        val durationMs = (options.durationMs ?: document.durationMs).coerceAtLeast(100L)
        val totalFrames = ceil(durationMs / 1000.0 * fps).toInt().coerceAtLeast(1)
        val bitrate = if (options.bitrate > 0) options.bitrate else (outW * outH * fps * 0.14).toInt().coerceAtLeast(2_000_000)
        val file = File(exportsDir, "MotionX3D_${System.currentTimeMillis()}.mp4")
        var codec: MediaCodec? = null
        var inputSurface: Surface? = null
        var muxer: MediaMuxer? = null
        var gles: OffscreenGles? = null
        var renderer: GlesSceneRenderer? = null
        var muxerStarted = false
        var trackIndex = -1
        try {
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, outW, outH).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }
            codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            inputSurface = codec.createInputSurface()
            codec.start()
            val localGles = OffscreenGles()
            gles = localGles
            val surface = localGles.createWindowSurface(inputSurface)
            localGles.makeCurrent(surface)
            val localRenderer = GlesSceneRenderer(context)
            renderer = localRenderer
            val localMuxer = MediaMuxer(file.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = localMuxer
            val info = MediaCodec.BufferInfo()

            fun drain(endOfStream: Boolean) {
                if (endOfStream) codec!!.signalEndOfInputStream()
                var draining = true
                val deadline = System.currentTimeMillis() + 15_000L
                while (draining) {
                    val outIndex = codec!!.dequeueOutputBuffer(info, if (endOfStream) 10_000L else 0L)
                    when {
                        outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream) return
                            if (System.currentTimeMillis() > deadline) return
                        }
                        outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (!muxerStarted) {
                                trackIndex = localMuxer.addTrack(codec.outputFormat)
                                localMuxer.start()
                                muxerStarted = true
                            }
                        }
                        outIndex >= 0 -> {
                            val encoded = codec.getOutputBuffer(outIndex)
                            val isConfig = info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
                            val isEos = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                            if (encoded != null && info.size > 0 && !isConfig) {
                                if (!muxerStarted) {
                                    trackIndex = localMuxer.addTrack(codec.outputFormat)
                                    localMuxer.start()
                                    muxerStarted = true
                                }
                                encoded.position(info.offset)
                                encoded.limit(info.offset + info.size)
                                localMuxer.writeSampleData(trackIndex, encoded, info)
                            }
                            codec.releaseOutputBuffer(outIndex, false)
                            if (isEos) draining = false
                        }
                    }
                }
            }

            val exportSettings = options.quality
            for (frame in 0 until totalFrames) {
                if (isCancelled()) throw CancellationException("Export cancelled")
                val timeMs = options.startMs + (frame.toLong() * 1000L / fps)
                localGles.makeCurrent(surface)
                localRenderer.render(
                    document = document,
                    timeMs = timeMs,
                    orbit = OrbitCamera(),
                    settings = exportSettings,
                    outputWidth = outW,
                    outputHeight = outH,
                    targetFramebuffer = 0,
                    options = RenderOptions(
                        selectedObjectId = null,
                        showSelectionOutline = false,
                        useSceneCamera = true,
                        motionBlurEnabled = true,
                    ),
                )
                localGles.setPresentationTime(surface, frame * 1_000_000_000L / fps)
                localGles.swapBuffers(surface)
                drain(false)
                onProgress((frame + 1).toFloat() / totalFrames * 0.98f)
            }
            drain(true)
            onProgress(1f)
            file
        } catch (c: CancellationException) {
            file.delete()
            throw c
        } catch (t: Throwable) {
            file.delete()
            throw t
        } finally {
            runCatching { renderer?.release() }
            runCatching { gles?.release() }
            runCatching { if (muxerStarted) muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { inputSurface?.release() }
        }
    }
}
