package ir.amiraligrr.motionx.core.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import ir.amiraligrr.motionx.core.common.IoDispatcher
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import ir.amiraligrr.motionx.core.model.AssetKind
import ir.amiraligrr.motionx.core.model.CanvasSpec
import ir.amiraligrr.motionx.core.model.MotionXProject
import ir.amiraligrr.motionx.core.model.ProjectType
import ir.amiraligrr.motionx.core.model.Scene3DFactory
import ir.amiraligrr.motionx.core.model.TimelineEngine
import ir.amiraligrr.motionx.core.storage.MediaProbe
import ir.amiraligrr.motionx.core.storage.ProjectFiles
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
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

    /** Creates a 3D studio project with a real editable starter scene. */
    suspend fun createThreeDProject(
        title: String,
        canvas: CanvasSpec = CanvasSpec(1920, 1080, 30),
    ): MotionXProject {
        val prepared = TimelineEngine.newProject(
            title = title.trim().ifBlank { "Untitled 3D" },
            type = ProjectType.THREE_D,
            canvas = canvas.copy(fps = canvas.fps.coerceIn(1, 120)),
        ).copy(scene3d = Scene3DFactory.defaultScene())
        var saved = projectRepository.save(prepared)
        val thumbnail = withContext(io) { generateThreeDThumbnail(saved) }
        if (thumbnail != null) {
            projectRepository.setThumbnail(saved.id, thumbnail)
            saved = saved.copy(thumbnailPath = thumbnail)
        }
        return saved
    }

    private val attemptedThumbnails = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    /** Generates a missing thumbnail once for projects imported by an older build. */
    suspend fun ensureThumbnail(projectId: String): String? {
        if (!attemptedThumbnails.add(projectId)) return null
        val project = projectRepository.get(projectId) ?: return null
        if (!project.thumbnailPath.isNullOrBlank()) return project.thumbnailPath
        val path = withContext(io) { generateThumbnail(project) }
        if (path != null) projectRepository.setThumbnail(projectId, path)
        return path
    }

    private suspend fun generateThreeDThumbnail(project: MotionXProject): String? = runCatching {
        val width = 480
        val height = 270
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val bg = Paint().apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(Color.rgb(18, 20, 42), Color.rgb(12, 18, 32), Color.rgb(6, 8, 16)),
                null, Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bg)
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(60, 139, 92, 246); style = Paint.Style.FILL }
        canvas.drawCircle(width * 0.28f, height * 0.35f, 120f, glow)
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(34, 211, 238); style = Paint.Style.STROKE; strokeWidth = 4f; strokeJoin = Paint.Join.ROUND
        }
        val cx = width * 0.28f; val cy = height * 0.52f; val s = 62f
        val top = floatArrayOf(cx, cy - s)
        val right = floatArrayOf(cx + s * 0.86f, cy - s * 0.5f)
        val left = floatArrayOf(cx - s * 0.86f, cy - s * 0.5f)
        val mid = floatArrayOf(cx, cy)
        val bottom = floatArrayOf(cx, cy + s)
        val br = floatArrayOf(cx + s * 0.86f, cy + s * 0.5f)
        val bl = floatArrayOf(cx - s * 0.86f, cy + s * 0.5f)
        val path = Path().apply {
            moveTo(top[0], top[1]); lineTo(right[0], right[1]); lineTo(br[0], br[1]); lineTo(bottom[0], bottom[1])
            lineTo(bl[0], bl[1]); lineTo(left[0], left[1]); close()
            moveTo(left[0], left[1]); lineTo(mid[0], mid[1]); lineTo(right[0], right[1])
            moveTo(mid[0], mid[1]); lineTo(bottom[0], bottom[1])
        }
        canvas.drawPath(path, line)
        val violet = Paint(line).apply { color = Color.rgb(155, 108, 255) }
        canvas.drawLine(mid[0], mid[1], right[0], right[1], violet)
        canvas.drawLine(mid[0], mid[1], left[0], left[1], violet)
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 34f; typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        }
        canvas.drawText("3D STUDIO", width * 0.52f, height * 0.5f, text)
        val sub = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(146, 156, 175); textSize = 18f }
        canvas.drawText("PBR · Effects · Motion Blur", width * 0.52f, height * 0.5f + 30f, sub)
        val pathOut = projectFiles.saveThumbnail(project.id, bitmap)
        bitmap.recycle()
        pathOut
    }.getOrNull()

    private suspend fun generateThumbnail(project: MotionXProject): String? {
        if (project.type == ProjectType.THREE_D) return generateThreeDThumbnail(project)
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
