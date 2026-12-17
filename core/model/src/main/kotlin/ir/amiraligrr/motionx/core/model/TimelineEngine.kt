package ir.amiraligrr.motionx.core.model

import java.util.UUID
import kotlin.math.max
import kotlin.math.min

/**
 * Pure, deterministic timeline editing operations. All operations return a new
 * project; the original is never mutated. This makes undo/redo and autosave cheap.
 */
object TimelineEngine {

    fun newProject(
        title: String,
        type: ProjectType,
        canvas: CanvasSpec = CanvasSpec(),
        nowMs: Long = System.currentTimeMillis(),
        id: String = UUID.randomUUID().toString(),
    ): MotionXProject {
        val mainTrack = Track(
            id = UUID.randomUUID().toString(),
            type = if (type == ProjectType.VIDEO) TrackType.VIDEO else TrackType.VIDEO,
            name = "Main",
        )
        val audioTrack = Track(
            id = UUID.randomUUID().toString(),
            type = TrackType.AUDIO,
            name = "Audio",
        )
        val textTrack = Track(
            id = UUID.randomUUID().toString(),
            type = TrackType.TEXT,
            name = "Text",
        )
        return MotionXProject(
            id = id,
            title = title,
            type = type,
            canvas = canvas,
            tracks = if (type == ProjectType.VIDEO) listOf(mainTrack, audioTrack, textTrack) else emptyList(),
            createdAt = nowMs,
            updatedAt = nowMs,
        )
    }

    fun addAsset(project: MotionXProject, asset: MediaAsset): MotionXProject =
        project.copy(assets = project.assets + asset, updatedAt = System.currentTimeMillis())

    fun track(project: MotionXProject, type: TrackType): Track? =
        project.tracks.firstOrNull { it.type == type }

    fun trackById(project: MotionXProject, trackId: String): Track? =
        project.tracks.firstOrNull { it.id == trackId }

    fun findClip(project: MotionXProject, clipId: String): Pair<Track, TimelineClip>? {
        project.tracks.forEach { track ->
            track.clips.firstOrNull { it.id == clipId }?.let { return track to it }
        }
        return null
    }

    /** Adds a media clip at the end of the first video track. */
    fun appendVideoClip(
        project: MotionXProject,
        asset: MediaAsset,
        atEnd: Boolean = true,
    ): MotionXProject {
        val existingAsset = project.assets.firstOrNull { it.id == asset.id }
        val withAsset = if (existingAsset == null) addAsset(project, asset) else project
        val main = track(withAsset, TrackType.VIDEO) ?: return withAsset
        val duration = if (asset.durationMs > 0) asset.durationMs else 5_000L
        val start = if (atEnd) (main.clips.maxOfOrNull { it.endMs } ?: 0L) else 0L
        val clip = TimelineClip(
            id = UUID.randomUUID().toString(),
            assetId = asset.id,
            startMs = start,
            durationMs = duration,
            trimStartMs = 0L,
            trimEndMs = duration,
            label = asset.displayName,
        )
        return withAsset.copy(
            tracks = withAsset.tracks.map { if (it.id == main.id) it.copy(clips = it.clips + clip) else it },
            updatedAt = System.currentTimeMillis(),
        )
    }

    /** Adds an audio clip to the first audio track. */
    fun appendAudioClip(project: MotionXProject, asset: MediaAsset, startMs: Long = 0L): MotionXProject {
        val withAsset = if (project.assets.none { it.id == asset.id }) addAsset(project, asset) else project
        val audio = track(withAsset, TrackType.AUDIO) ?: return withAsset
        val duration = if (asset.durationMs > 0) asset.durationMs else 5_000L
        val clip = TimelineClip(
            id = UUID.randomUUID().toString(),
            assetId = asset.id,
            startMs = startMs,
            durationMs = duration,
            trimStartMs = 0L,
            trimEndMs = duration,
            label = asset.displayName,
        )
        return withAsset.copy(
            tracks = withAsset.tracks.map {
                if (it.id == audio.id) it.copy(clips = (it.clips + clip).sortedBy(TimelineClip::startMs))
                else it
            },
            updatedAt = System.currentTimeMillis(),
        )
    }

    fun addTextClip(
        project: MotionXProject,
        text: TextSpec,
        startMs: Long = 0L,
        durationMs: Long = 3_000L,
    ): MotionXProject {
        val textTrack = track(project, TrackType.TEXT) ?: return project
        val clip = TimelineClip(
            id = UUID.randomUUID().toString(),
            startMs = startMs.coerceAtLeast(0L),
            durationMs = durationMs.coerceAtLeast(100L),
            text = text,
            label = text.text.take(28),
        )
        return project.copy(
            tracks = project.tracks.map {
                if (it.id == textTrack.id) it.copy(clips = (it.clips + clip).sortedBy(TimelineClip::startMs))
                else it
            },
            updatedAt = System.currentTimeMillis(),
        )
    }

    fun updateClip(project: MotionXProject, updated: TimelineClip): MotionXProject {
        val located = findClip(project, updated.id) ?: return project
        return project.copy(
            tracks = project.tracks.map { track ->
                if (track.id != located.first.id) track
                else track.copy(clips = track.clips.map { if (it.id == updated.id) updated else it }.sortedBy(TimelineClip::startMs))
            },
            updatedAt = System.currentTimeMillis(),
        )
    }

    fun updateText(project: MotionXProject, clipId: String, text: TextSpec): MotionXProject {
        val located = findClip(project, clipId) ?: return project
        return updateClip(project, located.second.copy(text = text))
    }

    fun splitClip(project: MotionXProject, clipId: String, atProjectMs: Long, minSegmentMs: Long = 80L): MotionXProject {
        val located = findClip(project, clipId) ?: return project
        val (track, clip) = located
        val local = atProjectMs - clip.startMs
        if (local < minSegmentMs || local > clip.durationMs - minSegmentMs) return project

        val first: TimelineClip
        val second: TimelineClip
        if (clip.text != null) {
            first = clip.copy(id = UUID.randomUUID().toString(), durationMs = local)
            second = clip.copy(
                id = UUID.randomUUID().toString(),
                startMs = clip.startMs + local,
                durationMs = clip.durationMs - local,
            )
        } else {
            val splitAtSource = clip.trimStartMs + local
            first = clip.copy(
                id = UUID.randomUUID().toString(),
                durationMs = local,
                trimEndMs = splitAtSource,
                effects = clip.effects.map { clampEffect(it, local) },
            )
            second = clip.copy(
                id = UUID.randomUUID().toString(),
                startMs = clip.startMs + local,
                durationMs = clip.durationMs - local,
                trimStartMs = splitAtSource,
                effects = clip.effects.map { e ->
                    val shifted = if (e.endMs == null) e else e.copy(
                        startMs = (e.startMs - local).coerceAtLeast(0L),
                        endMs = (e.endMs - local).coerceAtLeast(0L),
                    )
                    clampEffect(shifted, clip.durationMs - local)
                },
            )
        }
        val clips = track.clips.flatMap { if (it.id == clip.id) listOf(first, second) else listOf(it) }
            .sortedBy(TimelineClip::startMs)
        return project.copy(
            tracks = project.tracks.map { if (it.id == track.id) it.copy(clips = clips) else it },
            updatedAt = System.currentTimeMillis(),
        )
    }

    fun trimClip(
        project: MotionXProject,
        clipId: String,
        trimStartMs: Long,
        trimEndMs: Long,
    ): MotionXProject {
        val located = findClip(project, clipId) ?: return project
        val (_, clip) = located
        val asset = project.assets.firstOrNull { it.id == clip.assetId }
        val maxEnd = asset?.durationMs?.takeIf { it > 0 } ?: Long.MAX_VALUE
        val inPoint = trimStartMs.coerceIn(0L, maxEnd)
        val outPoint = trimEndMs.coerceIn(inPoint + 50L, maxEnd)
        val newDuration = ((outPoint - inPoint).toFloat() / clip.speed.coerceAtLeast(0.1f)).toLong()
        return updateClip(
            project,
            clip.copy(
                trimStartMs = inPoint,
                trimEndMs = outPoint,
                durationMs = newDuration,
                effects = clip.effects.map { clampEffect(it, newDuration) },
            ),
        )
    }

    fun moveClip(project: MotionXProject, clipId: String, newStartMs: Long): MotionXProject {
        val located = findClip(project, clipId) ?: return project
        val (track, clip) = located
        val previousEnd = track.clips.filter { it.id != clip.id && it.endMs <= clip.startMs }.maxOfOrNull { it.endMs } ?: 0L
        val nextStart = track.clips.filter { it.id != clip.id && it.startMs >= clip.endMs }.minOfOrNull { it.startMs } ?: Long.MAX_VALUE
        val maxStart = if (nextStart == Long.MAX_VALUE) Long.MAX_VALUE else (nextStart - clip.durationMs).coerceAtLeast(previousEnd)
        val start = newStartMs.coerceIn(previousEnd, maxStart)
        return updateClip(project, clip.copy(startMs = start))
    }

    fun deleteClip(project: MotionXProject, clipId: String): MotionXProject {
        return project.copy(
            tracks = project.tracks.map { track -> track.copy(clips = track.clips.filterNot { it.id == clipId }) },
            updatedAt = System.currentTimeMillis(),
        )
    }

    fun duplicateClip(project: MotionXProject, clipId: String): MotionXProject {
        val located = findClip(project, clipId) ?: return project
        val (track, clip) = located
        val copy = clip.copy(
            id = UUID.randomUUID().toString(),
            startMs = clip.endMs,
            effects = clip.effects.map { it.copy(id = UUID.randomUUID().toString()) },
        )
        // Ripple subsequent clips so that the duplicate never overlaps them.
        val shifted = track.clips.map {
            if (it.id != clip.id && it.startMs >= clip.endMs) it.copy(startMs = it.startMs + clip.durationMs) else it
        }
        return project.copy(
            tracks = project.tracks.map {
                if (it.id == track.id) it.copy(clips = (shifted + copy).sortedBy(TimelineClip::startMs)) else it
            },
            updatedAt = System.currentTimeMillis(),
        )
    }

    fun addEffect(project: MotionXProject, clipId: String?, effect: EffectInstance): MotionXProject {
        return if (clipId == null) {
            project.copy(globalEffects = project.globalEffects + effect, updatedAt = System.currentTimeMillis())
        } else {
            val located = findClip(project, clipId) ?: return project
            updateClip(project, located.second.copy(effects = located.second.effects + effect))
        }
    }

    fun updateEffect(
        project: MotionXProject,
        clipId: String?,
        effect: EffectInstance,
    ): MotionXProject {
        return if (clipId == null) {
            project.copy(
                globalEffects = project.globalEffects.map { if (it.id == effect.id) effect else it },
                updatedAt = System.currentTimeMillis(),
            )
        } else {
            val located = findClip(project, clipId) ?: return project
            updateClip(
                project,
                located.second.copy(effects = located.second.effects.map { if (it.id == effect.id) effect else it }),
            )
        }
    }

    fun removeEffect(project: MotionXProject, clipId: String?, effectId: String): MotionXProject {
        return if (clipId == null) {
            project.copy(
                globalEffects = project.globalEffects.filterNot { it.id == effectId },
                updatedAt = System.currentTimeMillis(),
            )
        } else {
            val located = findClip(project, clipId) ?: return project
            updateClip(project, located.second.copy(effects = located.second.effects.filterNot { it.id == effectId }))
        }
    }

    fun setTrackMuted(project: MotionXProject, trackId: String, muted: Boolean): MotionXProject =
        project.copy(tracks = project.tracks.map { if (it.id == trackId) it.copy(muted = muted) else it })

    fun setTrackHidden(project: MotionXProject, trackId: String, hidden: Boolean): MotionXProject =
        project.copy(tracks = project.tracks.map { if (it.id == trackId) it.copy(hidden = hidden) else it })

    fun setTrackLocked(project: MotionXProject, trackId: String, locked: Boolean): MotionXProject =
        project.copy(tracks = project.tracks.map { if (it.id == trackId) it.copy(locked = locked) else it })

    fun removeAsset(project: MotionXProject, assetId: String): MotionXProject =
        project.copy(
            assets = project.assets.filterNot { it.id == assetId },
            tracks = project.tracks.map { t -> t.copy(clips = t.clips.filterNot { it.assetId == assetId }) },
        )

    fun durationMs(project: MotionXProject): Long {
        val sceneDuration = project.scene3d?.durationMs ?: 0L
        return max(project.tracks.flatMap { it.clips }.maxOfOrNull { it.endMs } ?: 0L, sceneDuration)
    }

    fun videoClips(project: MotionXProject): List<TimelineClip> =
        project.tracks.firstOrNull { it.type == TrackType.VIDEO }?.clips?.sortedBy { it.startMs } ?: emptyList()

    fun textClips(project: MotionXProject): List<TimelineClip> =
        project.tracks.firstOrNull { it.type == TrackType.TEXT }?.clips?.sortedBy { it.startMs } ?: emptyList()

    fun audioClips(project: MotionXProject): List<TimelineClip> =
        project.tracks.firstOrNull { it.type == TrackType.AUDIO }?.clips?.sortedBy { it.startMs } ?: emptyList()

    fun clipAt(project: MotionXProject, trackType: TrackType, timeMs: Long): TimelineClip? =
        project.tracks.firstOrNull { it.type == trackType }?.clips?.firstOrNull { timeMs in it.startMs until it.endMs }

    fun updateCanvas(project: MotionXProject, canvas: CanvasSpec): MotionXProject =
        project.copy(canvas = canvas, updatedAt = System.currentTimeMillis())

    private fun clampEffect(effect: EffectInstance, durationMs: Long): EffectInstance {
        val end = effect.endMs?.let { min(it, durationMs) } ?: durationMs
        return effect.copy(startMs = max(0L, min(effect.startMs, durationMs)), endMs = end)
    }
}
