package ir.amiraligrr.motionx.engine.video

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

/**
 * Small, memory-bounded filmstrip cache. Frames are scaled to a timeline height and
 * only decoded for clips that are visible; source media is never modified.
 */
class TimelineThumbnailLoader(private val context: Context) {

    private val cache = object : LruCache<String, List<Bitmap>>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: List<Bitmap>): Int =
            value.sumOf { it.allocationByteCount }.coerceAtLeast(1)
    }

    suspend fun load(
        uri: String,
        trimStartMs: Long,
        trimEndMs: Long,
        isImage: Boolean,
        heightPx: Int = 72,
        count: Int = 3,
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        val key = "$uri|$trimStartMs|$trimEndMs|$heightPx|$count|$isImage"
        cache.get(key)?.let { return@withContext it }
        val frames = runCatching {
            if (isImage) loadImage(uri, heightPx) else loadVideo(uri, trimStartMs, trimEndMs, heightPx, count)
        }.getOrDefault(emptyList())
        if (frames.isNotEmpty()) cache.put(key, frames)
        frames
    }

    private fun loadVideo(
        uri: String,
        trimStartMs: Long,
        trimEndMs: Long,
        heightPx: Int,
        count: Int,
    ): List<Bitmap> {
        val retriever = MediaMetadataRetriever()
        val frames = mutableListOf<Bitmap>()
        try {
            retriever.setDataSource(context, Uri.parse(uri))
            val span = max(1L, trimEndMs - trimStartMs)
            for (i in 0 until count) {
                val fraction = if (count == 1) 0.5f else (i + 0.5f) / count
                val timeUs = ((trimStartMs + (span * fraction).toLong()) * 1000L).coerceAtLeast(0L)
                val frame = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                val bitmap = frame?.let { source ->
                    val width = (heightPx.toFloat() * source.width / source.height).toInt().coerceAtLeast(1)
                    val scaled = Bitmap.createScaledBitmap(source, width, heightPx, true)
                    if (scaled !== source) source.recycle()
                    scaled
                }
                if (bitmap != null) frames += bitmap
            }
        } finally {
            retriever.release()
        }
        return frames
    }

    private fun loadImage(uri: String, heightPx: Int): List<Bitmap> {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(Uri.parse(uri))?.use {
            BitmapFactory.decodeStream(it, null, options)
        }
        if (options.outWidth <= 0 || options.outHeight <= 0) return emptyList()
        val sample = max(1, options.outHeight / (heightPx * 2))
        val decode = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val source = context.contentResolver.openInputStream(Uri.parse(uri))?.use {
            BitmapFactory.decodeStream(it, null, decode)
        } ?: return emptyList()
        val width = (heightPx.toFloat() * source.width / source.height).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(source, width, heightPx, true)
        if (scaled !== source) source.recycle()
        return listOf(scaled)
    }
}
