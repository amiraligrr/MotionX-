package ir.amiraligrr.motionx.engine.video

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import androidx.media3.common.MimeTypes
import ir.amiraligrr.motionx.core.model.ExportResolution
import ir.amiraligrr.motionx.core.model.VideoCodec

/** Queries real encoder support before advertising export options. */
object DeviceCapabilities {

    data class CodecSupport(
        val h264: Boolean,
        val hevc: Boolean,
        val maxWidth: Int,
        val maxHeight: Int,
        val maxFrameRate: Float,
    )

    fun query(): CodecSupport {
        var h264 = false
        var hevc = false
        var maxWidth = 1920
        var maxHeight = 1080
        var maxFps = 30f
        val codecList = MediaCodecList(MediaCodecList.REGULAR_CODECS)
        codecList.codecInfos
            .filter { it.isEncoder }
            .forEach { info ->
                info.supportedTypes.forEach { type ->
                    val video = info.getCapabilitiesForType(type).videoCapabilities ?: return@forEach
                    when (type) {
                        MimeTypes.VIDEO_H264 -> h264 = true
                        MimeTypes.VIDEO_H265 -> hevc = true
                    }
                    if (type == MimeTypes.VIDEO_H264) {
                        if (video.supportedWidths.upper > maxWidth) maxWidth = video.supportedWidths.upper
                        if (video.supportedHeights.upper > maxHeight) maxHeight = video.supportedHeights.upper
                        val fps = video.supportedFrameRates?.upper?.toFloat() ?: 30f
                        if (fps > maxFps) maxFps = fps
                    }
                }
            }
        return CodecSupport(h264, hevc, maxWidth, maxHeight, maxFps)
    }

    fun isSupported(codec: VideoCodec, width: Int, height: Int, fps: Int): Boolean {
        val support = query()
        val mime = when (codec) {
            VideoCodec.H264 -> MimeTypes.VIDEO_H264
            VideoCodec.HEVC -> MimeTypes.VIDEO_H265
        }
        if (codec == VideoCodec.H264 && !support.h264) return false
        if (codec == VideoCodec.HEVC && !support.hevc) return false
        if (width > support.maxWidth || height > support.maxHeight) return false
        val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
        val encoder = list.codecInfos.firstOrNull { info ->
            info.isEncoder && info.supportedTypes.any { it.equals(mime, ignoreCase = true) }
        } ?: return false
        val caps = encoder.getCapabilitiesForType(mime)
        val videoCaps: MediaCodecInfo.VideoCapabilities = caps.videoCapabilities ?: return false
        return videoCaps.isSizeSupported(width, height) &&
            videoCaps.areSizeAndRateSupported(width, height, fps.toDouble())
    }

    fun outputSize(canvasWidth: Int, canvasHeight: Int, resolution: ExportResolution): Pair<Int, Int> {
        if (canvasWidth <= 0 || canvasHeight <= 0) return 1920 to 1080
        val aspect = canvasWidth.toFloat() / canvasHeight.toFloat()
        val shortSide = resolution.shortSide
        val (w, h) = if (aspect >= 1f) {
            (shortSide * aspect).toInt() to shortSide
        } else {
            shortSide to (shortSide / aspect).toInt()
        }
        val evenW = (w / 2) * 2
        val evenH = (h / 2) * 2
        return evenW.coerceAtLeast(2) to evenH.coerceAtLeast(2)
    }
}
