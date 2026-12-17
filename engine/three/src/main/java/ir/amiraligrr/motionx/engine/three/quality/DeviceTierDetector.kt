package ir.amiraligrr.motionx.engine.three.quality

import android.app.ActivityManager
import android.content.Context
import android.opengl.GLES20
import ir.amiraligrr.motionx.core.model.DevicePerformanceTier
import ir.amiraligrr.motionx.core.model.PreviewQualityPreset

/** Heuristic starting tier for Auto preview quality, based on real device properties. */
object DeviceTierDetector {

    fun detect(context: Context): DevicePerformanceTier {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memClassMb = am?.memoryClass ?: 128
        val cores = Runtime.getRuntime().availableProcessors()
        val gles = runCatching { GLES20.glGetString(GLES20.GL_VERSION) ?: "" }.getOrDefault("")
        return when {
            memClassMb >= 384 && cores >= 8 -> DevicePerformanceTier.HIGH
            memClassMb >= 256 && cores >= 6 -> DevicePerformanceTier.HIGH
            memClassMb >= 192 && cores >= 4 -> DevicePerformanceTier.MID
            cores <= 4 && memClassMb < 192 -> DevicePerformanceTier.LOW
            else -> DevicePerformanceTier.MID
        }.also {
            // Keep the detected GL version accessible for diagnostics in logs if needed.
            @Suppress("UNUSED_VARIABLE") val ignored = gles
        }
    }

    fun initialPreset(tier: DevicePerformanceTier): PreviewQualityPreset = when (tier) {
        DevicePerformanceTier.LOW -> PreviewQualityPreset.ULTRA_LOW
        DevicePerformanceTier.MID -> PreviewQualityPreset.MEDIUM
        DevicePerformanceTier.HIGH -> PreviewQualityPreset.HIGH
    }
}
