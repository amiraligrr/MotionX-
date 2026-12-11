package ir.amiraligrr.motionx.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "projects",
    indices = [Index("updatedAt"), Index("type")],
)
data class ProjectEntity(
    @PrimaryKey val id: String,
    val title: String,
    val type: String,
    val schemaVersion: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val durationMs: Long,
    val canvasWidth: Int,
    val canvasHeight: Int,
    val fps: Int,
    val thumbnailPath: String?,
    val documentJson: String,
    val assetCount: Int,
    val clipCount: Int,
)
