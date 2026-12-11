package ir.amiraligrr.motionx.core.data

import android.net.Uri
import ir.amiraligrr.motionx.core.model.AssetKind
import ir.amiraligrr.motionx.core.model.CanvasSpec
import ir.amiraligrr.motionx.core.model.MotionXProject
import ir.amiraligrr.motionx.core.model.ProjectType
import ir.amiraligrr.motionx.core.model.TimelineEngine
import ir.amiraligrr.motionx.core.storage.MediaProbe
import javax.inject.Inject
import javax.inject.Singleton

/** Builds real, persisted projects from user-selected media. */
@Singleton
class ProjectCreator @Inject constructor(
    private val mediaProbe: MediaProbe,
    private val projectRepository: ProjectRepository,
) {
    suspend fun createVideoProject(title: String, uris: List<Uri>): MotionXProject? {
        val assets = uris.mapNotNull { uri ->
            mediaProbe.takePersistablePermission(uri)
            mediaProbe.probe(uri)
        }.filter { it.kind == AssetKind.VIDEO || it.kind == AssetKind.IMAGE }
        if (assets.isEmpty()) return null
        val first = assets.first()
        val rotated = first.width > 0 && first.height > 0
        val canvas = when {
            !rotated -> CanvasSpec()
            first.height > first.width -> CanvasSpec(1080, 1920, 30)
            else -> CanvasSpec(1920, 1080, 30)
        }
        var project = TimelineEngine.newProject(title = title, type = ProjectType.VIDEO, canvas = canvas)
        assets.forEach { asset ->
            if (asset.kind == AssetKind.IMAGE) {
                // Images become video clips with a default on-screen duration.
                project = TimelineEngine.appendVideoClip(project, asset.copy(durationMs = asset.durationMs.takeIf { it > 0 } ?: 4_000L))
            } else {
                project = TimelineEngine.appendVideoClip(project, asset)
            }
        }
        project = project.copy(thumbnailPath = null)
        return projectRepository.save(project)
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
        val saved = projectRepository.save(project)
        return saved to asset.id
    }
}
