package ir.amiraligrr.motionx.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyframeEngineTest {

    @Test
    fun `linear keyframes interpolate`() {
        val frames = listOf(
            Keyframe(0, 0f),
            Keyframe(1000, 100f),
        )
        assertEquals(50f, KeyframeEngine.evaluate(frames, 500, -1f), 0.01f)
        assertEquals(0f, KeyframeEngine.evaluate(frames, -100, -1f), 0.01f)
        assertEquals(100f, KeyframeEngine.evaluate(frames, 2000, -1f), 0.01f)
    }

    @Test
    fun `ease in out is slower at the edges`() {
        val start = KeyframeEngine.ease(0.1f, Interpolation.EASE_IN_OUT)
        val middle = KeyframeEngine.ease(0.5f, Interpolation.EASE_IN_OUT)
        val end = KeyframeEngine.ease(0.9f, Interpolation.EASE_IN_OUT)
        assertTrue(start < 0.1f)
        assertEquals(0.5f, middle, 0.0001f)
        assertTrue(end > 0.9f)
    }

    @Test
    fun `cubic bezier stays bounded`() {
        val frames = listOf(
            Keyframe(0, 0f, Interpolation.CUBIC_BEZIER, listOf(0.25f, 0.1f, 0.25f, 1f)),
            Keyframe(1000, 100f),
        )
        val value = KeyframeEngine.evaluate(frames, 250, 0f)
        assertTrue(value in 0f..100f)
        assertTrue(value > 0f)
    }

    @Test
    fun `step interpolation holds previous value`() {
        val frames = listOf(
            Keyframe(0, 10f, Interpolation.STEP),
            Keyframe(1000, 20f),
        )
        assertEquals(10f, KeyframeEngine.evaluate(frames, 999, 0f), 0.001f)
    }

    @Test
    fun `effect respects enabled and time range`() {
        val effect = EffectInstance(
            id = "e",
            typeId = "motionx.glow.soft",
            startMs = 100,
            endMs = 500,
            params = mapOf("intensity" to 0.4f),
            keyframes = mapOf("intensity" to listOf(Keyframe(100, 0f), Keyframe(500, 1f))),
        )
        assertTrue(effect.isActiveAt(200))
        assertTrue(!effect.isActiveAt(99))
        assertTrue(!effect.isActiveAt(501))
        assertEquals(0.25f, effect.valueAt("intensity", 200), 0.01f)
        assertTrue(!effect.copy(enabled = false).isActiveAt(200))
    }
}
