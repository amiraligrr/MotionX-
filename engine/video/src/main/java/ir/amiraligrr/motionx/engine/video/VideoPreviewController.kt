package ir.amiraligrr.motionx.engine.video

import android.content.Context
import android.view.Surface
import androidx.media3.common.Player
import androidx.media3.common.util.Size
import androidx.media3.transformer.Composition
import androidx.media3.transformer.CompositionPlayer
import ir.amiraligrr.motionx.core.model.MotionXProject

/**
 * Thin, lifecycle-aware wrapper around Media3's CompositionPlayer. The same
 * Composition used by export is set here, so effects, text and watermark preview
 * exactly as they will be encoded.
 */
class VideoPreviewController(context: Context) {

    private val appContext = context.applicationContext
    private var player: CompositionPlayer? = null
    private var surface: Surface? = null
    private var surfaceSize: Size = Size(1920, 1080)

    fun isPlaying(): Boolean = player?.isPlaying == true

    private fun player(): CompositionPlayer {
        return player ?: CompositionPlayer.Builder(appContext).build().also {
            player = it
            surface?.let { currentSurface -> it.setVideoSurface(currentSurface, surfaceSize) }
        }
    }

    fun setProject(project: MotionXProject, includeWatermark: Boolean) {
        val composition = CompositionFactory.build(
            context = appContext,
            project = project,
            includeWatermark = includeWatermark,
            includeText = false,
        )
        setComposition(composition, autoPlay = false)
    }

    fun setComposition(composition: Composition, autoPlay: Boolean = false) {
        val current = player()
        runCatching {
            current.stop()
            current.setComposition(composition)
            current.prepare()
            current.playWhenReady = autoPlay
        }
    }

    fun attachSurface(newSurface: Surface, width: Int, height: Int) {
        surface = newSurface
        surfaceSize = Size(width.coerceAtLeast(1), height.coerceAtLeast(1))
        player()?.setVideoSurface(newSurface, surfaceSize)
    }

    fun detachSurface() {
        surface = null
        player()?.clearVideoSurface()
    }

    fun playPause() {
        val current = player()
        if (current.isPlaying) current.pause() else current.play()
    }

    fun play() {
        player()?.play()
    }

    fun pause() {
        player()?.pause()
    }

    fun seekTo(positionMs: Long) {
        player()?.seekTo(positionMs)
    }

    fun seekToPrevious() {
        player()?.seekToPrevious()
    }

    fun currentPositionMs(): Long = player()?.currentPosition ?: 0L

    fun durationMs(): Long = player()?.duration?.takeIf { it > 0L } ?: 0L

    fun addListener(listener: Player.Listener) {
        player().addListener(listener)
    }

    fun removeListener(listener: Player.Listener) {
        player()?.removeListener(listener)
    }

    fun release() {
        player?.release()
        player = null
        surface = null
    }
}
