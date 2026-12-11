package ir.amiraligrr.motionx.core.common

import java.util.Locale
import java.util.concurrent.TimeUnit

object Format {
    fun duration(milliseconds: Long): String {
        val ms = milliseconds.coerceAtLeast(0)
        val totalSeconds = TimeUnit.MILLISECONDS.toSeconds(ms)
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun timecode(milliseconds: Long, fps: Int): String {
        val ms = milliseconds.coerceAtLeast(0)
        val totalSeconds = ms / 1000
        val frames = ((ms % 1000) * fps / 1000).coerceIn(0, (fps - 1).toLong())
        return String.format(
            Locale.US,
            "%02d:%02d:%02d:%02d",
            totalSeconds / 3600,
            (totalSeconds % 3600) / 60,
            totalSeconds % 60,
            frames,
        )
    }

    fun fileSize(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return String.format(Locale.US, "%.0f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024) return String.format(Locale.US, "%.1f MB", mb)
        return String.format(Locale.US, "%.2f GB", mb / 1024.0)
    }
}
