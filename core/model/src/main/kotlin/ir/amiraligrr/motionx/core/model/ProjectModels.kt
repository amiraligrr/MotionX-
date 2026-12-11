package ir.amiraligrr.motionx.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.max

/**
 * Versioned, non-destructive project document. The document is the single source of
 * truth for both preview and export; source media is never modified.
 *
 * Schema changes must be accompanied by a migration in
 * [ProjectCodec] and a new [MotionXProject.CURRENT_SCHEMA_VERSION].
 */
@Serializable
data class MotionXProject(
    val id: String,
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val title: String,
    val type: ProjectType,
    val canvas: CanvasSpec = CanvasSpec(),
    val assets: List<MediaAsset> = emptyList(),
    val tracks: List<Track> = emptyList(),
    val globalEffects: List<EffectInstance> = emptyList(),
    val photo: PhotoDocument? = null,
    val design: DesignDocument? = null,
    val watermark: WatermarkCorner = WatermarkCorner.BOTTOM_END,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val thumbnailPath: String? = null,
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

/** Lightweight row used by project lists and the home screen. */
data class ProjectSummary(
    val id: String,
    val title: String,
    val type: ProjectType,
    val createdAt: Long,
    val updatedAt: Long,
    val durationMs: Long,
    val canvasWidth: Int,
    val canvasHeight: Int,
    val fps: Int,
    val thumbnailPath: String?,
    val assetCount: Int,
    val clipCount: Int,
)

@Serializable
enum class ProjectType {
    @SerialName("video") VIDEO,
    @SerialName("photo") PHOTO,
    @SerialName("design") DESIGN,
}

@Serializable
data class CanvasSpec(
    val width: Int = 1920,
    val height: Int = 1080,
    val fps: Int = 30,
)

@Serializable
enum class AssetKind { VIDEO, IMAGE, AUDIO }

@Serializable
data class MediaAsset(
    val id: String,
    val uri: String,
    val displayName: String = "",
    val kind: AssetKind,
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val mimeType: String? = null,
    val sampleRate: Int = 0,
    val channels: Int = 0,
)

@Serializable
enum class TrackType { VIDEO, AUDIO, TEXT, OVERLAY, ADJUSTMENT }

@Serializable
data class Track(
    val id: String,
    val type: TrackType,
    val name: String = "",
    val clips: List<TimelineClip> = emptyList(),
    val muted: Boolean = false,
    val hidden: Boolean = false,
    val locked: Boolean = false,
    val volume: Float = 1f,
) {
    val isVisual: Boolean get() = type != TrackType.AUDIO
}

@Serializable
data class TimelineClip(
    val id: String,
    val assetId: String? = null,
    /** Position on the timeline, in milliseconds. */
    val startMs: Long = 0L,
    /** Visible duration on the timeline. Kept in sync by [TimelineEngine]. */
    val durationMs: Long = 0L,
    /** In-point in the source asset (ms). */
    val trimStartMs: Long = 0L,
    /** Out-point in the source asset (ms, exclusive). */
    val trimEndMs: Long = 0L,
    val speed: Float = 1f,
    val volume: Float = 1f,
    val effects: List<EffectInstance> = emptyList(),
    val text: TextSpec? = null,
    val transitionIn: TransitionSpec? = null,
    val label: String = "",
) {
    val endMs: Long get() = startMs + durationMs
    val sourceDurationMs: Long get() = max(0L, trimEndMs - trimStartMs)
}

@Serializable
data class TextSpec(
    val text: String,
    val fontSize: Float = 64f,
    val color: String = "#FFFFFFFF",
    val backgroundColor: String = "#00000000",
    val outlineColor: String = "#00000000",
    val outlineWidth: Float = 0f,
    val shadow: Boolean = true,
    val bold: Boolean = true,
    val italic: Boolean = false,
    /** Normalized device coordinates, (-1..1), center anchored. */
    val positionX: Float = 0f,
    val positionY: Float = 0f,
    val alignment: TextAlignment = TextAlignment.CENTER,
    val animation: TextAnimation = TextAnimation.NONE,
    val animationDurationMs: Long = 500L,
)

@Serializable
enum class TextAlignment { LEFT, CENTER, RIGHT }

@Serializable
enum class TextAnimation { NONE, FADE, SLIDE_UP, POP, TYPEWRITER }

@Serializable
data class TransitionSpec(
    val typeId: String = "fade",
    val durationMs: Long = 500L,
)

@Serializable
enum class BlendMode { NORMAL, SCREEN, ADD, MULTIPLY, OVERLAY, SOFT_LIGHT }

@Serializable
data class MaskConfig(
    val shape: MaskShape = MaskShape.RECTANGLE,
    val feather: Float = 0.02f,
    val expansion: Float = 0f,
    val inverted: Boolean = false,
    val centerX: Float = 0f,
    val centerY: Float = 0f,
    val width: Float = 0.5f,
    val height: Float = 0.5f,
)

@Serializable
enum class MaskShape { RECTANGLE, ELLIPSE, LINEAR, BRUSH }

/**
 * One instance of an effect applied to a clip, an adjustment layer or the whole
 * composition. Parameter values are floats; colors are #AARRGGBB strings. Any float
 * parameter may be animated through [keyframes].
 */
@Serializable
data class EffectInstance(
    val id: String,
    val typeId: String,
    val enabled: Boolean = true,
    val startMs: Long = 0L,
    val endMs: Long? = null,
    val params: Map<String, Float> = emptyMap(),
    val colors: Map<String, String> = emptyMap(),
    val keyframes: Map<String, List<Keyframe>> = emptyMap(),
    val blendMode: BlendMode = BlendMode.NORMAL,
    val mask: MaskConfig? = null,
    val presetId: String? = null,
    val label: String = "",
) {
    fun isActiveAt(timeMs: Long): Boolean {
        if (!enabled) return false
        if (timeMs < startMs) return false
        val end = endMs ?: Long.MAX_VALUE
        return timeMs <= end
    }

    fun valueAt(param: String, timeMs: Long, fallback: Float = 0f): Float {
        val animation = keyframes[param]
        if (animation.isNullOrEmpty()) return params[param] ?: fallback
        return KeyframeEngine.evaluate(animation, timeMs, params[param] ?: fallback)
    }

    fun colorAt(param: String, timeMs: Long, fallback: String = "#FFFFFFFF"): String {
        // Color keyframing is represented as packed ARGB in keyframes for advanced presets.
        return colors[param] ?: fallback
    }
}

@Serializable
data class Keyframe(
    val timeMs: Long,
    val value: Float,
    val interpolation: Interpolation = Interpolation.LINEAR,
    /** Optional cubic bezier control points (x1, y1, x2, y2). */
    val bezier: List<Float>? = null,
)

@Serializable
enum class Interpolation {
    LINEAR, EASE_IN, EASE_OUT, EASE_IN_OUT, STEP, CUBIC_BEZIER,
}

@Serializable
data class PhotoDocument(
    val assetId: String,
    val crop: NormalizedRect = NormalizedRect(),
    val rotationDegrees: Int = 0,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val straighten: Float = 0f,
    val adjustments: PhotoAdjustments = PhotoAdjustments(),
    val filterId: String? = null,
    val layers: List<PhotoLayer> = emptyList(),
)

@Serializable
data class NormalizedRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f,
) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)
}

@Serializable
data class PhotoAdjustments(
    val exposure: Float = 0f,
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val highlights: Float = 0f,
    val shadows: Float = 0f,
    val whites: Float = 0f,
    val blacks: Float = 0f,
    val saturation: Float = 0f,
    val vibrance: Float = 0f,
    val temperature: Float = 0f,
    val tint: Float = 0f,
    val vignette: Float = 0f,
    val grain: Float = 0f,
    val sharpen: Float = 0f,
    val blur: Float = 0f,
    val glow: Float = 0f,
)

@Serializable
enum class PhotoLayerType { TEXT, STICKER, IMAGE, SHAPE }

@Serializable
data class PhotoLayer(
    val id: String,
    val type: PhotoLayerType,
    val text: String = "",
    val imageUri: String? = null,
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val scale: Float = 1f,
    val rotation: Float = 0f,
    val opacity: Float = 1f,
    val color: String = "#FFFFFFFF",
    val fontSize: Float = 48f,
)

@Serializable
data class DesignDocument(
    val presetId: String = "custom",
    val width: Int = 1080,
    val height: Int = 1080,
    val background: DesignFill = DesignFill(),
    val layers: List<DesignLayer> = emptyList(),
)

@Serializable
data class DesignFill(
    val type: DesignFillType = DesignFillType.COLOR,
    val colorStart: String = "#101218",
    val colorEnd: String = "#1E2230",
    val angle: Float = 135f,
    val imageUri: String? = null,
)

@Serializable
enum class DesignFillType { COLOR, GRADIENT, IMAGE }

@Serializable
data class DesignLayer(
    val id: String,
    val type: DesignLayerType = DesignLayerType.SHAPE,
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val width: Float = 0.4f,
    val height: Float = 0.2f,
    val rotation: Float = 0f,
    val opacity: Float = 1f,
    val fillColor: String = "#7C5CFF",
    val text: String = "",
    val textColor: String = "#FFFFFFFF",
    val fontSize: Float = 48f,
    val cornerRadius: Float = 0.04f,
    val imageUri: String? = null,
)

@Serializable
enum class DesignLayerType { TEXT, SHAPE, IMAGE, STICKER }

@Serializable
enum class WatermarkCorner { TOP_START, TOP_END, BOTTOM_START, BOTTOM_END }

@Serializable
enum class VideoCodec { H264, HEVC }

@Serializable
enum class ExportResolution(val shortSide: Int, val label: String) {
    P480(480, "480p"),
    P720(720, "720p"),
    P1080(1080, "1080p"),
    P1440(1440, "1440p"),
    P2160(2160, "4K"),
}

@Serializable
data class VideoExportOptions(
    val resolution: ExportResolution = ExportResolution.P1080,
    val fps: Int = 30,
    val bitrate: Int = 0,
    val codec: VideoCodec = VideoCodec.H264,
    val includeWatermark: Boolean = true,
)

@Serializable
data class PremiumState(
    val active: Boolean = false,
    val plan: String? = null,
    val store: String = "none",
    val expiresAtMs: Long = 0L,
    val purchaseToken: String? = null,
    val lastVerifiedAtMs: Long = 0L,
    val isInGracePeriod: Boolean = false,
    val source: String = "none",
)
