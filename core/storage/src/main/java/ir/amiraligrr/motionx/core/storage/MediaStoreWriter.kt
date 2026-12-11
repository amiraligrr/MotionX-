package ir.amiraligrr.motionx.core.storage

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import javax.inject.Inject
import javax.inject.Singleton
import ir.amiraligrr.motionx.core.common.IoDispatcher

/**
 * Publishes rendered files to the device gallery. On Android 10+ the app writes
 * through MediaStore without broad storage permission; on older devices the file is
 * written to the app's external directory and published by the media scanner.
 */
@Singleton
class MediaStoreWriter @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val io: CoroutineDispatcher,
) {
    suspend fun publishVideo(file: File, mime: String = "video/mp4"): Uri? = withContext(io) {
        publish(file, mime, isImage = false)
    }

    suspend fun publishImage(file: File, mime: String = "image/jpeg"): Uri? = withContext(io) {
        publish(file, mime, isImage = true)
    }

    private fun publish(file: File, mime: String, isImage: Boolean): Uri? {
        val collection = if (isImage) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(
                    MediaStore.MediaColumns.RELATIVE_PATH,
                    if (isImage) "${Environment.DIRECTORY_PICTURES}/MotionX"
                    else "${Environment.DIRECTORY_MOVIES}/MotionX",
                )
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = context.contentResolver.insert(collection, values) ?: return null
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { output ->
                    FileInputStream(file).use { input -> input.copyTo(output) }
                }
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                context.contentResolver.update(uri, values, null, null)
            }.onFailure {
                context.contentResolver.delete(uri, null, null)
                return null
            }
            return uri
        }

        val directory = if (isImage) {
            File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "exports")
        } else {
            File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES), "exports")
        }.apply { mkdirs() }
        val destination = File(directory, file.name)
        file.copyTo(destination, overwrite = true)
        MediaScannerConnection.scanFile(context, arrayOf(destination.absolutePath), arrayOf(mime), null)
        return Uri.fromFile(destination)
    }
}
