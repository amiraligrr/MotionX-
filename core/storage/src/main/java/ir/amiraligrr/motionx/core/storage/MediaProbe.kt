package ir.amiraligrr.motionx.core.storage

import android.content.ContentResolver
import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import dagger.hilt.android.qualifiers.ApplicationContext
import ir.amiraligrr.motionx.core.model.AssetKind
import ir.amiraligrr.motionx.core.model.MediaAsset
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import ir.amiraligrr.motionx.core.common.IoDispatcher

/**
 * Reads metadata without copying or decoding the full media file. The source Uri is
 * retained in the project and every export re-reads it; originals are never mutated.
 */
@Singleton
class MediaProbe @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val io: CoroutineDispatcher,
) {
    suspend fun probe(uri: Uri): MediaAsset? = withContext(io) {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri)
        val name = queryDisplayName(resolver, uri)
        val kind = kindForMime(mime, name)
        var duration = 0L
        var width = 0
        var height = 0
        var sampleRate = 0
        var channels = 0

        try {
            if (kind == AssetKind.IMAGE) {
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                width = options.outWidth.coerceAtLeast(0)
                height = options.outHeight.coerceAtLeast(0)
            } else {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, uri)
                    duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                    height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                    val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                    if (rotation == 90 || rotation == 270) {
                        val tmp = width
                        width = height
                        height = tmp
                    }
                    sampleRate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull() ?: 0
                } finally {
                    retriever.release()
                }
            }
        } catch (_: Throwable) {
            // Metadata failure must not prevent import; the editor can still try playback.
        }

        if (kind == AssetKind.VIDEO && duration <= 0L) duration = 0L
        MediaAsset(
            id = UUID.randomUUID().toString(),
            uri = uri.toString(),
            displayName = name,
            kind = kind,
            durationMs = duration,
            width = width,
            height = height,
            mimeType = mime,
            sampleRate = sampleRate,
            channels = channels,
        )
    }

    fun takePersistablePermission(uri: Uri): Boolean = runCatching {
        context.contentResolver.takePersistableUriPermission(
            uri,
            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
        )
        true
    }.getOrDefault(false)

    private fun queryDisplayName(resolver: ContentResolver, uri: Uri): String {
        if (uri.scheme == ContentResolver.SCHEME_FILE) return uri.lastPathSegment ?: "Media"
        return runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getString(cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME))
                } else null
            }
        }.getOrNull() ?: uri.lastPathSegment ?: "Media"
    }

    private fun kindForMime(mime: String?, name: String?): AssetKind {
        if (mime?.startsWith("image/") == true) return AssetKind.IMAGE
        if (mime?.startsWith("audio/") == true) return AssetKind.AUDIO
        if (mime?.startsWith("video/") == true) return AssetKind.VIDEO
        val lower = name?.lowercase().orEmpty()
        return when {
            lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") ||
                lower.endsWith(".webp") || lower.endsWith(".heic") -> AssetKind.IMAGE
            lower.endsWith(".mp3") || lower.endsWith(".wav") || lower.endsWith(".aac") ||
                lower.endsWith(".m4a") || lower.endsWith(".ogg") -> AssetKind.AUDIO
            else -> AssetKind.VIDEO
        }
    }
}
