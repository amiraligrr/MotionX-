package ir.amiraligrr.motionx.engine.video

import android.content.Context
import android.net.Uri
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.effect.FrameDropEffect
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import ir.amiraligrr.motionx.core.model.MediaAsset
import ir.amiraligrr.motionx.core.model.MotionXProject
import ir.amiraligrr.motionx.core.model.TimelineClip
import ir.amiraligrr.motionx.core.model.TimelineEngine
import ir.amiraligrr.motionx.core.model.TrackType
import ir.amiraligrr.motionx.engine.effects.Media3Effects
import kotlin.math.max

/**
 * Builds the exact same Media3 Composition used by both preview and export.
 * This is the core guarantee that what the user sees is what gets encoded.
 */
object CompositionFactory {

    data class ExportTarget(
        val width: Int,
        val height: Int,
        val fps: Int,
        val includeWatermark: Boolean,
    )

    fun build(
        context: Context,
        project: MotionXProject,
        includeWatermark: Boolean,
        target: ExportTarget? = null,
        includeText: Boolean = true,
    ): Composition {
        val assets = project.assets.associateBy { it.id }
        val mainTrack = project.tracks.firstOrNull { it.type == TrackType.VIDEO }
        val videoClips = mainTrack?.clips?.sortedBy { it.startMs }.orEmpty()
        require(videoClips.isNotEmpty()) { "The project has no video clips." }

        val sequences = mutableListOf<EditedMediaItemSequence>()

        val videoSequenceBuilder = EditedMediaItemSequence.Builder()
        var cursorMs = 0L
        videoClips.forEach { clip ->
            val asset = assets[clip.assetId] ?: return@forEach
            if (clip.startMs > cursorMs) {
                videoSequenceBuilder.addGap((clip.startMs - cursorMs) * 1000L)
            }
            val item = buildVideoItem(context, project, clip, asset, target?.fps ?: project.canvas.fps, keepAudio = mainTrack?.muted != true)
            videoSequenceBuilder.addItem(item)
            cursorMs = max(cursorMs, clip.endMs)
        }
        sequences += videoSequenceBuilder.build()

        // Each audio clip is its own sequence so clips can overlap and mix.
        val audioTrack = project.tracks.firstOrNull { it.type == TrackType.AUDIO }
        if (audioTrack != null && !audioTrack.muted) {
            audioTrack.clips.sortedBy { it.startMs }.forEach { clip ->
                val asset = assets[clip.assetId] ?: return@forEach
                val builder = EditedMediaItemSequence.Builder()
                if (clip.startMs > 0) builder.addGap(clip.startMs * 1000L)
                val mediaItemBuilder = MediaItem.Builder().setUri(Uri.parse(asset.uri))
                applyClipping(mediaItemBuilder, clip)
                val processors = mutableListOf<AudioProcessor>()
                if (clip.volume != 1f) processors += GainAudioProcessor(clip.volume)
                val edited = EditedMediaItem.Builder(mediaItemBuilder.build())
                    .setRemoveVideo(true)
                    .setEffects(Effects(processors, emptyList()))
                    .build()
                builder.addItem(edited)
                sequences += builder.build()
            }
        }

        val compositionEffects = mutableListOf<Effect>()
        val global = Media3Effects.compositionEffects(
            project = project,
            showWatermark = includeWatermark,
            watermarkCorner = project.watermark,
            includeText = includeText,
        )
        compositionEffects += global.videoEffects
        if (target != null) {
            compositionEffects += Presentation.createForWidthAndHeight(
                target.width,
                target.height,
                Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP,
            )
            if (target.fps > 0) {
                compositionEffects += FrameDropEffect.createDefaultFrameDropEffect(target.fps.toFloat())
            }
        }

        return Composition.Builder(sequences)
            .setEffects(Effects(emptyList(), compositionEffects))
            .setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_MEDIACODEC)
            .build()
    }

    private fun buildVideoItem(
        context: Context,
        project: MotionXProject,
        clip: TimelineClip,
        asset: MediaAsset,
        fps: Int,
        keepAudio: Boolean,
    ): EditedMediaItem {
        val isImage = asset.kind == ir.amiraligrr.motionx.core.model.AssetKind.IMAGE
        val builder = MediaItem.Builder().setUri(Uri.parse(asset.uri))
        if (isImage) {
            builder.setImageDurationMs(clip.durationMs)
        } else {
            applyClipping(builder, clip)
        }
        val videoEffects = mutableListOf<Effect>()
        videoEffects += Media3Effects.clipEffects(clip)
        // Normalise every source to the composition canvas before global overlays.
        videoEffects += Presentation.createForWidthAndHeight(
            project.canvas.width,
            project.canvas.height,
            Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP,
        )
        val muted = !keepAudio || clip.volume <= 0f
        val processors = mutableListOf<AudioProcessor>()
        if (!muted && clip.volume != 1f) processors += GainAudioProcessor(clip.volume)
        val editedBuilder = EditedMediaItem.Builder(builder.build())
            .setEffects(Effects(processors, videoEffects))
        if (isImage) {
            editedBuilder.setRemoveAudio(true).setFrameRate(fps.coerceAtLeast(1))
        }
        if (muted) editedBuilder.setRemoveAudio(true)
        return editedBuilder.build()
    }

    private fun applyClipping(builder: MediaItem.Builder, clip: TimelineClip) {
        if (clip.trimEndMs > clip.trimStartMs) {
            builder.setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(clip.trimStartMs)
                    .setEndPositionMs(clip.trimEndMs)
                    .build()
            )
        }
    }
}
