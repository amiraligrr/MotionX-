package ir.amiraligrr.motionx.core.data

import androidx.room.withTransaction
import ir.amiraligrr.motionx.core.common.IoDispatcher
import ir.amiraligrr.motionx.core.database.MotionXDatabase
import ir.amiraligrr.motionx.core.database.ProjectDao
import ir.amiraligrr.motionx.core.database.ProjectEntity
import ir.amiraligrr.motionx.core.model.MotionXProject
import ir.amiraligrr.motionx.core.model.ProjectCodec
import ir.amiraligrr.motionx.core.model.ProjectSummary
import ir.amiraligrr.motionx.core.model.ProjectType
import ir.amiraligrr.motionx.core.model.TimelineEngine
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

interface ProjectRepository {
    fun observeRecent(limit: Int = 10): Flow<List<ProjectSummary>>
    fun observeAll(): Flow<List<ProjectSummary>>
    suspend fun get(id: String): MotionXProject?
    suspend fun save(project: MotionXProject): MotionXProject
    suspend fun rename(id: String, title: String)
    suspend fun delete(id: String)
    suspend fun duplicate(id: String): MotionXProject?
    suspend fun setThumbnail(id: String, path: String)
    suspend fun count(): Int
}

@Singleton
class DefaultProjectRepository @Inject constructor(
    private val dao: ProjectDao,
    private val database: MotionXDatabase,
    @IoDispatcher private val io: CoroutineDispatcher,
) : ProjectRepository {

    override fun observeRecent(limit: Int): Flow<List<ProjectSummary>> =
        dao.observeRecent(limit).map { rows -> rows.map { it.toSummary() } }

    override fun observeAll(): Flow<List<ProjectSummary>> =
        dao.observeAll().map { rows -> rows.map { it.toSummary() } }

    override suspend fun get(id: String): MotionXProject? = withContext(io) {
        val entity = dao.getById(id) ?: return@withContext null
        ProjectCodec.decodeOrNull(entity.documentJson)
    }

    override suspend fun save(project: MotionXProject): MotionXProject = withContext(io) {
        val now = System.currentTimeMillis()
        val updated = project.copy(updatedAt = now)
        dao.upsert(updated.toEntity())
        updated
    }

    override suspend fun rename(id: String, title: String) = withContext(io) {
        val trimmed = title.trim().take(120).ifBlank { "Untitled" }
        dao.rename(id, trimmed, System.currentTimeMillis())
        dao.getById(id)?.let { entity ->
            ProjectCodec.decodeOrNull(entity.documentJson)?.let { project ->
                dao.upsert(project.copy(title = trimmed, updatedAt = System.currentTimeMillis()).toEntity())
            }
        }
        Unit
    }

    override suspend fun delete(id: String) = withContext(io) {
        dao.deleteById(id)
    }

    override suspend fun duplicate(id: String): MotionXProject? = withContext(io) {
        database.withTransaction {
            val entity = dao.getById(id) ?: return@withTransaction null
            val project = ProjectCodec.decodeOrNull(entity.documentJson) ?: return@withTransaction null
            val now = System.currentTimeMillis()
            val copy = project.copy(
                id = UUID.randomUUID().toString(),
                title = "${project.title} copy",
                createdAt = now,
                updatedAt = now,
                thumbnailPath = null,
            )
            dao.upsert(copy.toEntity())
            copy
        }
    }

    override suspend fun setThumbnail(id: String, path: String) = withContext(io) {
        val entity = dao.getById(id) ?: return@withContext
        dao.upsert(entity.copy(thumbnailPath = path, updatedAt = System.currentTimeMillis()))
    }

    override suspend fun count(): Int = withContext(io) { dao.count() }
}

private fun ProjectEntity.toSummary(): ProjectSummary = ProjectSummary(
    id = id,
    title = title,
    type = runCatching { ProjectType.valueOf(type) }.getOrDefault(ProjectType.VIDEO),
    createdAt = createdAt,
    updatedAt = updatedAt,
    durationMs = durationMs,
    canvasWidth = canvasWidth,
    canvasHeight = canvasHeight,
    fps = fps,
    thumbnailPath = thumbnailPath,
    assetCount = assetCount,
    clipCount = clipCount,
)

private fun MotionXProject.toEntity(): ProjectEntity = ProjectEntity(
    id = id,
    title = title,
    type = type.name,
    schemaVersion = schemaVersion,
    createdAt = createdAt,
    updatedAt = updatedAt,
    durationMs = TimelineEngine.durationMs(this),
    canvasWidth = canvas.width,
    canvasHeight = canvas.height,
    fps = canvas.fps,
    thumbnailPath = thumbnailPath,
    documentJson = ProjectCodec.encode(this),
    assetCount = assets.size,
    clipCount = tracks.sumOf { it.clips.size },
)
