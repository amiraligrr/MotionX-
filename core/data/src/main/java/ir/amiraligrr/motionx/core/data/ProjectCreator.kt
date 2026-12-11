package ir.amiraligrr.motionx.core.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import ir.amiraligrr.motionx.core.common.IoDispatcher
import ir.amiraligrr.motionx.core.model.AssetKind
import ir.amiraligrr.motionx.core.model.CanvasSpec
import ir.amiraligrr.motionx.core.model.MotionXProject
import ir.amiraligrr.motionx.core.model.ProjectType
import ir.amiraligrr.motionx.core.model.TimelineEngine
import ir.amiraligrr.motionx.core.storage.MediaProbe
import ir.amiraligrr.motionx.core.storage.ProjectFiles
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Builds real, persisted projects from user-selected media. */
@Singleton
class ProjectCreator @Inject constructor(
    @ApplicationContext private val context: Context,
    private val mediaProbe: MediaProbe,
    private val projectRepository: ProjectRepository,
    private val projectFiles: ProjectFiles,
    @IoDispatcher private val io: CoroutineDispatcher,
) {
    suspend fun createVideoProject(
        title: String,
        uris: List<Uri>,
        canvas: CanvasSpec? = null,
        fps: Int = 30,
    ): MotionXProject? {
        val assets = uris.mapNotNull { uri ->
            mediaProbe.takePersistablePermission(uri)
            mediaProbe.probe(uri)
        }.filter { it.kind == AssetKind.VIDEO || it.kind == AssetKind.IMAGE }
        if (assets.isEmpty()) return null
        val first = assets.first()
        val resolvedCanvas = canvas?.copy(fps = fps) ?: run {
            val rotated = first.width > 0 && first.height > 0
            when {
                !rotated -> CanvasSpec(1920, 1080, fps)
                first.height > first.width -> CanvasSpec(1080, 1920, fps)
                else -> CanvasSpec(1920, 1080, fps)
            }
        }
        var project = TimelineEngine.newProject(title = title, type = ProjectType.VIDEO, canvas = resolvedCanvas)
        assets.forEach { asset ->
            if (asset.kind == AssetKind.IMAGE) {
                // Images become video clips with a default on-screen duration.
                project = TimelineEngine.appendVideoClip(project, asset.copy(durationMs = asset.durationMs.takeIf { it > 0 } ?: 4_000L))
            } else {
                project = TimelineEngine.appendVideoClip(project, asset)
            }
        }
        project = project.copy(thumbnailPath = null)
        var saved = projectRepository.save(project)
        val thumbnail = withContext(io) { generateThumbnail(saved) }
        if (thumbnail != null) {
            projectRepository.setThumbnail(saved.id, thumbnail)
            saved = saved.copy(thumbnailPath = thumbnail)
        }
        return saved
    }

    suspend fun createPhotoProject(title: String, uri: Uri): Pair<MotionXProject, String>? {
        mediaProbe.takePersistablePermission(uri)
        val asset = mediaProbe.probe(uri) ?: return null
        if (asset.kind != AssetKind.IMAGE) return null
        var project = TimelineEngine.newProject(
            title = title,
            type = ProjectType.PHOTO,
            canvas = CanvasSpec(asset.width.coerceAtLeast(1080), asset.height.coerceAtLeast(1080), 1),
        )
        project = TimelineEngine.addAsset(project, asset)
        var saved = projectRepository.save(project)
        val thumbnail = withContext(io) { generateThumbnail(saved) }
        if (thumbnail != null) {
            projectRepository.setThumbnail(saved.id, thumbnail)
            saved = saved.copy(thumbnailPath = thumbnail)
        }
        return saved to asset.id
    }

    private suspend fun generateThumbnail(project: MotionXProject): String? {
        val asset = project.assets.firstOrNull() ?: return null
        return runCatching {
            val bitmap = when (asset.kind) {
                AssetKind.VIDEO -> {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(context, Uri.parse(asset.uri))
                        retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    } finally {
                        retriever.release()
                    }
                }
                AssetKind.IMAGE -> {
                    val options = BitmapFactory.Options().apply { inSampleSize = 2 }
                    context.contentResolver.openInputStream(Uri.parse(asset.uri))?.use {
                        BitmapFactory.decodeStream(it, null, options)
                    }
                }
                AssetKind.AUDIO -> null
            } ?: return null
            val width = 480
            val height = (width.toFloat() * bitmap.height / bitmap.width).toInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(bitmap, width, height, true)
            val path = projectFiles.saveThumbnail(project.id, scaled)
            if (scaled !== bitmap) scaled.recycle()
            bitmap.recycle()
            path
        }.getOrNull()
    }
}
