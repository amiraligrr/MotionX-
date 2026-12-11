package ir.amiraligrr.motionx.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineEngineTest {

    private val asset = MediaAsset(
        id = "asset-1",
        uri = "content://video/1",
        kind = AssetKind.VIDEO,
        durationMs = 10_000,
        width = 1920,
        height = 1080,
        displayName = "clip",
    )

    private fun projectWithClip(): MotionXProject {
        val base = TimelineEngine.newProject("Test", ProjectType.VIDEO)
        return TimelineEngine.appendVideoClip(base, asset)
    }

    @Test
    fun `append clip computes duration`() {
        val project = projectWithClip()
        val clip = TimelineEngine.videoClips(project).single()
        assertEquals(10_000, clip.durationMs)
        assertEquals(10_000, TimelineEngine.durationMs(project))
    }

    @Test
    fun `split creates two non-overlapping clips`() {
        val project = projectWithClip()
        val clip = TimelineEngine.videoClips(project).single()
        val split = TimelineEngine.splitClip(project, clip.id, 4_000)
        val clips = TimelineEngine.videoClips(split)
        assertEquals(2, clips.size)
        assertEquals(4_000, clips[0].durationMs)
        assertEquals(6_000, clips[1].durationMs)
        assertEquals(4_000, clips[1].startMs)
        assertEquals(clips[0].trimEndMs, clips[1].trimStartMs)
    }

    @Test
    fun `split outside bounds is rejected`() {
        val project = projectWithClip()
        val clip = TimelineEngine.videoClips(project).single()
        assertEquals(project, TimelineEngine.splitClip(project, clip.id, 20))
        assertEquals(project, TimelineEngine.splitClip(project, clip.id, 9_980))
    }

    @Test
    fun `trim clamps to source duration`() {
        val project = projectWithClip()
        val clip = TimelineEngine.videoClips(project).single()
        val trimmed = TimelineEngine.trimClip(project, clip.id, 2_000, 20_000)
        val result = TimelineEngine.videoClips(trimmed).single()
        assertEquals(2_000, result.trimStartMs)
        assertEquals(10_000, result.trimEndMs)
        assertEquals(8_000, result.durationMs)
    }

    @Test
    fun `duplicate ripples existing clips`() {
        val project = projectWithClip()
        val clip = TimelineEngine.videoClips(project).single()
        val duplicated = TimelineEngine.duplicateClip(project, clip.id)
        val clips = TimelineEngine.videoClips(duplicated)
        assertEquals(2, clips.size)
        assertEquals(10_000, clips[0].durationMs)
        assertEquals(10_000, clips[1].startMs)
        assertEquals(20_000, TimelineEngine.durationMs(duplicated))
    }

    @Test
    fun `delete removes only the selected clip`() {
        val project = projectWithClip()
        val clip = TimelineEngine.videoClips(project).single()
        val deleted = TimelineEngine.deleteClip(project, clip.id)
        assertTrue(TimelineEngine.videoClips(deleted).isEmpty())
        assertNull(TimelineEngine.findClip(deleted, clip.id))
    }

    @Test
    fun `move clip clamps between neighbours`() {
        var project = projectWithClip()
        val first = TimelineEngine.videoClips(project).single()
        project = TimelineEngine.duplicateClip(project, first.id)
        val clips = TimelineEngine.videoClips(project)
        val second = clips[1]
        val moved = TimelineEngine.moveClip(project, second.id, 5_000)
        val movedClip = TimelineEngine.videoClips(moved).first { it.id == second.id }
        assertEquals(10_000, movedClip.startMs)
        val movedLater = TimelineEngine.moveClip(project, second.id, 15_000)
        assertEquals(15_000, TimelineEngine.videoClips(movedLater).first { it.id == second.id }.startMs)
        assertNotNull(TimelineEngine.findClip(moved, second.id))
    }

    @Test
    fun `text clips can be added and edited`() {
        val base = TimelineEngine.newProject("Titles", ProjectType.VIDEO)
        val withText = TimelineEngine.addTextClip(base, TextSpec("سلام MotionX"), 1_000, 2_000)
        val text = TimelineEngine.textClips(withText).single()
        assertEquals(1_000, text.startMs)
        assertEquals(2_000, text.durationMs)
        val updated = TimelineEngine.updateText(withText, text.id, text.text!!.copy(text = "edited"))
        assertEquals("edited", TimelineEngine.textClips(updated).single().text!!.text)
    }

    @Test
    fun `project json roundtrip preserves animation`() {
        val project = projectWithClip()
        val clip = TimelineEngine.videoClips(project).single()
        val effect = EffectInstance(
            id = "glow",
            typeId = "motionx.glow.soft",
            keyframes = mapOf("intensity" to listOf(Keyframe(0, 0f), Keyframe(1000, 1f, Interpolation.EASE_OUT))),
            colors = mapOf("color" to "#66FFD166"),
        )
        val withEffect = TimelineEngine.updateClip(project, clip.copy(effects = listOf(effect)))
        val decoded = ProjectCodec.decode(ProjectCodec.encode(withEffect))
        assertEquals(withEffect, decoded)
        assertEquals(1f, decoded.tracks.first().clips.first().effects.first().valueAt("intensity", 1000), 0.001f)
    }

    @Test
    fun `bounded history drops oldest entries`() {
        val history = EditHistory(0, limit = 3)
        repeat(10) { history.push(it + 1) }
        assertEquals(10, history.current)
        history.undo()
        history.undo()
        history.undo()
        assertEquals(7, history.current)
        assertTrue(!history.canUndo)
        history.redo()
        assertEquals(8, history.current)
    }
}
