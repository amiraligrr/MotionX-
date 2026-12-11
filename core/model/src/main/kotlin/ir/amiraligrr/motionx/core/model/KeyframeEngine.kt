package ir.amiraligrr.motionx.core.model

import kotlin.math.pow

/** Deterministic evaluation of animated effect parameters. */
object KeyframeEngine {

    fun evaluate(keyframes: List<Keyframe>, timeMs: Long, fallback: Float): Float {
        if (keyframes.isEmpty()) return fallback
        val sorted = keyframes.sortedBy { it.timeMs }
        if (timeMs <= sorted.first().timeMs) return sorted.first().value
        if (timeMs >= sorted.last().timeMs) return sorted.last().value

        var left = sorted.first()
        var right = sorted.last()
        for (i in 0 until sorted.lastIndex) {
            if (sorted[i].timeMs <= timeMs && timeMs <= sorted[i + 1].timeMs) {
                left = sorted[i]
                right = sorted[i + 1]
                break
            }
        }
        if (left.interpolation == Interpolation.STEP) return left.value
        val span = (right.timeMs - left.timeMs).toFloat().coerceAtLeast(1f)
        val fraction = ((timeMs - left.timeMs) / span).coerceIn(0f, 1f)
        val eased = ease(fraction, left.interpolation, left.bezier)
        return left.value + (right.value - left.value) * eased
    }

    fun ease(fraction: Float, interpolation: Interpolation, bezier: List<Float>? = null): Float {
        val t = fraction.coerceIn(0f, 1f)
        return when (interpolation) {
            Interpolation.LINEAR -> t
            Interpolation.EASE_IN -> t * t * t
            Interpolation.EASE_OUT -> 1f - (1f - t).pow(3)
            Interpolation.EASE_IN_OUT ->
                if (t < 0.5f) 4f * t * t * t else 1f - (-2f * t + 2f).pow(3) / 2f
            Interpolation.STEP -> 0f
            Interpolation.CUBIC_BEZIER -> {
                val p = bezier?.takeIf { it.size == 4 } ?: listOf(0.42f, 0f, 0.58f, 1f)
                solveBezier(t, p[0], p[1], p[2], p[3])
            }
        }
    }

    /**
     * Solves y(t) for a CSS-style cubic-bezier(x1, y1, x2, y2) by first solving
     * x(s) = target with Newton iteration and then evaluating y(s).
     */
    private fun solveBezier(targetX: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
        val x = targetX.coerceIn(0f, 1f)
        var s = x
        repeat(8) {
            val xEstimate = bezierValue(s, x1, x2)
            val derivative = bezierDerivative(s, x1, x2)
            if (kotlin.math.abs(derivative) < 1e-6f) return@repeat
            s = (s - (xEstimate - x) / derivative).coerceIn(0f, 1f)
        }
        return bezierValue(s, y1, y2).coerceIn(0f, 1f)
    }

    private fun bezierValue(t: Float, p1: Float, p2: Float): Float {
        val u = 1f - t
        return 3f * u * u * t * p1 + 3f * u * t * t * p2 + t * t * t
    }

    private fun bezierDerivative(t: Float, p1: Float, p2: Float): Float {
        val u = 1f - t
        return 3f * u * u * p1 + 6f * u * t * (p2 - p1) + 3f * t * t * (1f - p2)
    }

    /** Samples an animation curve for drawing a keyframe editor. */
    fun sample(keyframes: List<Keyframe>, durationMs: Long, samples: Int = 64): FloatArray {
        if (durationMs <= 0L) return FloatArray(samples)
        return FloatArray(samples) { index ->
            evaluate(keyframes, durationMs * index / (samples - 1).coerceAtLeast(1), 0f)
        }
    }
}
