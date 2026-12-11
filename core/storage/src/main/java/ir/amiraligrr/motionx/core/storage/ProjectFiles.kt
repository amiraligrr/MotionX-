package ir.amiraligrr.motionx.core.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import ir.amiraligrr.motionx.core.common.IoDispatcher

@Singleton
class ProjectFiles @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val io: CoroutineDispatcher,
) {
    val projectsRoot: File get() = File(context.filesDir, "projects").apply { mkdirs() }
    val thumbnails: File get() = File(context.filesDir, "thumbnails").apply { mkdirs() }
    val exports: File get() = File(context.cacheDir, "exports").apply { mkdirs() }
    val recordings: File get() = File(context.filesDir, "recordings").apply { mkdirs() }
    val aiCache: File get() = File(context.cacheDir, "ai").apply { mkdirs() }

    suspend fun saveThumbnail(projectId: String, bitmap: Bitmap): String? = withContext(io) {
        runCatching {
            val file = File(thumbnails, "$projectId.jpg")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 84, out)
            }
            file.absolutePath
        }.getOrNull()
    }

    fun loadThumbnail(path: String?): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        return runCatching {
            val options = BitmapFactory.Options().apply { inSampleSize = 2 }
            BitmapFactory.decodeFile(file.absolutePath, options)
        }.getOrNull()
    }

    fun newExportFile(extension: String = "mp4"): File {
        val stamp = System.currentTimeMillis()
        return File(exports, "MotionX_$stamp.$extension")
    }

    fun freeSpaceBytes(): Long = exports.usableSpace
}
