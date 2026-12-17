package ir.amiraligrr.motionx.engine.three.math

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

data class Vec3(val x: Float = 0f, val y: Float = 0f, val z: Float = 0f) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
    operator fun unaryMinus() = Vec3(-x, -y, -z)
    fun dot(o: Vec3): Float = x * o.x + y * o.y + z * o.z
    fun cross(o: Vec3) = Vec3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    fun length(): Float = sqrt(x * x + y * y + z * z)
    fun normalized(): Vec3 {
        val l = length()
        return if (l > 1e-7f) Vec3(x / l, y / l, z / l) else Vec3(0f, 0f, 0f)
    }
    fun lerp(o: Vec3, t: Float) = Vec3(x + (o.x - x) * t, y + (o.y - y) * t, z + (o.z - z) * t)
}

/** Column-major 4x4 matrix matching OpenGL memory layout. */
class Mat4(val m: FloatArray = floatArrayOf(1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f)) {

    operator fun times(o: Mat4): Mat4 {
        val r = FloatArray(16)
        for (c in 0 until 4) {
            for (row in 0 until 4) {
                var sum = 0f
                for (k in 0 until 4) sum += m[k * 4 + row] * o.m[c * 4 + k]
                r[c * 4 + row] = sum
            }
        }
        return Mat4(r)
    }

    fun transformPoint(v: Vec3, w: Float = 1f): Vec3 {
        val x = m[0] * v.x + m[4] * v.y + m[8] * v.z + m[12] * w
        val y = m[1] * v.x + m[5] * v.y + m[9] * v.z + m[13] * w
        val z = m[2] * v.x + m[6] * v.y + m[10] * v.z + m[14] * w
        val ww = m[3] * v.x + m[7] * v.y + m[11] * v.z + m[15] * w
        return if (abs(ww) > 1e-7f && ww != 1f) Vec3(x / ww, y / ww, z / ww) else Vec3(x, y, z)
    }

    fun transformDirection(v: Vec3): Vec3 = Vec3(
        m[0] * v.x + m[4] * v.y + m[8] * v.z,
        m[1] * v.x + m[5] * v.y + m[9] * v.z,
        m[2] * v.x + m[6] * v.y + m[10] * v.z,
    )

    fun translation(): Vec3 = Vec3(m[12], m[13], m[14])

    fun upper3x3(): FloatArray = floatArrayOf(
        m[0], m[1], m[2],
        m[4], m[5], m[6],
        m[8], m[9], m[10],
    )

    fun normalMatrix3(): FloatArray {
        // Inverse-transpose of upper 3x3. For TRS matrices with positive scale this is
        // proportional to the rotation columns divided by their squared scale.
        val a = m[0]; val b = m[4]; val c = m[8]
        val d = m[1]; val e = m[5]; val f = m[9]
        val g = m[2]; val h = m[6]; val i = m[10]
        val det = a * (e * i - f * h) - b * (d * i - f * g) + c * (d * h - e * g)
        if (abs(det) < 1e-9f) return floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)
        val invDet = 1f / det
        // Cofactor matrix transposed => inverse-transpose; return column-major.
        val c00 = (e * i - f * h) * invDet
        val c01 = -(b * i - c * h) * invDet
        val c02 = (b * f - c * e) * invDet
        val c10 = -(d * i - f * g) * invDet
        val c11 = (a * i - c * g) * invDet
        val c12 = -(a * f - c * d) * invDet
        val c20 = (d * h - e * g) * invDet
        val c21 = -(a * h - b * g) * invDet
        val c22 = (a * e - b * d) * invDet
        // cXY is cofactor(row Y, col X). N = cofactor / det, stored column-major:
        // column 0 = (C00, C10, C20), column 1 = (C01, C11, C21), column 2 = (C02, C12, C22).
        return floatArrayOf(
            c00, c01, c02,
            c10, c11, c12,
            c20, c21, c22,
        )
    }

    fun invert(): Mat4? {
        val inv = FloatArray(16)
        val a = m
        inv[0] = a[5] * a[10] * a[15] - a[5] * a[11] * a[14] - a[9] * a[6] * a[15] + a[9] * a[7] * a[14] + a[13] * a[6] * a[11] - a[13] * a[7] * a[10]
        inv[4] = -a[4] * a[10] * a[15] + a[4] * a[11] * a[14] + a[8] * a[6] * a[15] - a[8] * a[7] * a[14] - a[12] * a[6] * a[11] + a[12] * a[7] * a[10]
        inv[8] = a[4] * a[9] * a[15] - a[4] * a[11] * a[13] - a[8] * a[5] * a[15] + a[8] * a[7] * a[13] + a[12] * a[5] * a[11] - a[12] * a[7] * a[9]
        inv[12] = -a[4] * a[9] * a[14] + a[4] * a[10] * a[13] + a[8] * a[5] * a[14] - a[8] * a[6] * a[13] - a[12] * a[5] * a[10] + a[12] * a[6] * a[9]
        inv[1] = -a[1] * a[10] * a[15] + a[1] * a[11] * a[14] + a[9] * a[2] * a[15] - a[9] * a[3] * a[14] - a[13] * a[2] * a[11] + a[13] * a[3] * a[10]
        inv[5] = a[0] * a[10] * a[15] - a[0] * a[11] * a[14] - a[8] * a[2] * a[15] + a[8] * a[3] * a[14] + a[12] * a[2] * a[11] - a[12] * a[3] * a[10]
        inv[9] = -a[0] * a[9] * a[15] + a[0] * a[11] * a[13] + a[8] * a[1] * a[15] - a[8] * a[3] * a[13] - a[12] * a[1] * a[11] + a[12] * a[3] * a[9]
        inv[13] = a[0] * a[9] * a[14] - a[0] * a[10] * a[13] - a[8] * a[1] * a[14] + a[8] * a[2] * a[13] + a[12] * a[1] * a[10] - a[12] * a[2] * a[9]
        inv[2] = a[1] * a[6] * a[15] - a[1] * a[7] * a[14] - a[5] * a[2] * a[15] + a[5] * a[3] * a[14] + a[13] * a[2] * a[7] - a[13] * a[3] * a[6]
        inv[6] = -a[0] * a[6] * a[15] + a[0] * a[7] * a[14] + a[4] * a[2] * a[15] - a[4] * a[3] * a[14] - a[12] * a[2] * a[7] + a[12] * a[3] * a[6]
        inv[10] = a[0] * a[5] * a[15] - a[0] * a[7] * a[13] - a[4] * a[1] * a[15] + a[4] * a[3] * a[13] + a[12] * a[1] * a[7] - a[12] * a[3] * a[5]
        inv[14] = -a[0] * a[5] * a[14] + a[0] * a[6] * a[13] + a[4] * a[1] * a[14] - a[4] * a[2] * a[13] - a[12] * a[1] * a[6] + a[12] * a[2] * a[5]
        inv[3] = -a[1] * a[6] * a[11] + a[1] * a[7] * a[10] + a[5] * a[2] * a[11] - a[5] * a[3] * a[10] - a[9] * a[2] * a[7] + a[9] * a[3] * a[6]
        inv[7] = a[0] * a[6] * a[11] - a[0] * a[7] * a[10] - a[4] * a[2] * a[11] + a[4] * a[3] * a[10] + a[8] * a[2] * a[7] - a[8] * a[3] * a[6]
        inv[11] = -a[0] * a[5] * a[11] + a[0] * a[7] * a[9] + a[4] * a[1] * a[11] - a[4] * a[3] * a[9] - a[8] * a[1] * a[7] + a[8] * a[3] * a[5]
        inv[15] = a[0] * a[5] * a[10] - a[0] * a[6] * a[9] - a[4] * a[1] * a[10] + a[4] * a[2] * a[9] + a[8] * a[1] * a[6] - a[8] * a[2] * a[5]
        var det = a[0] * inv[0] + a[1] * inv[4] + a[2] * inv[8] + a[3] * inv[12]
        if (abs(det) < 1e-9f) return null
        det = 1f / det
        for (i in 0 until 16) inv[i] *= det
        return Mat4(inv)
    }

    companion object {
        fun identity() = Mat4()

        fun translation(x: Float, y: Float, z: Float) = Mat4(
            floatArrayOf(1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f, 0f, x, y, z, 1f)
        )

        fun scale(x: Float, y: Float, z: Float) = Mat4(
            floatArrayOf(x, 0f, 0f, 0f, 0f, y, 0f, 0f, 0f, 0f, z, 0f, 0f, 0f, 0f, 1f)
        )

        fun rotationX(deg: Float): Mat4 {
            val r = Math.toRadians(deg.toDouble())
            val c = cos(r).toFloat(); val s = sin(r).toFloat()
            return Mat4(floatArrayOf(1f, 0f, 0f, 0f, 0f, c, s, 0f, 0f, -s, c, 0f, 0f, 0f, 0f, 1f))
        }

        fun rotationY(deg: Float): Mat4 {
            val r = Math.toRadians(deg.toDouble())
            val c = cos(r).toFloat(); val s = sin(r).toFloat()
            return Mat4(floatArrayOf(c, 0f, -s, 0f, 0f, 1f, 0f, 0f, s, 0f, c, 0f, 0f, 0f, 0f, 1f))
        }

        fun rotationZ(deg: Float): Mat4 {
            val r = Math.toRadians(deg.toDouble())
            val c = cos(r).toFloat(); val s = sin(r).toFloat()
            return Mat4(floatArrayOf(c, s, 0f, 0f, -s, c, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f))
        }

        fun fromTRS(
            pos: Vec3,
            rotDeg: Vec3,
            scale: Vec3,
            order: EulerOrder = EulerOrder.YXZ,
        ): Mat4 {
            return when (order) {
                EulerOrder.XYZ -> translation(pos.x, pos.y, pos.z) * rotationX(rotDeg.x) * rotationY(rotDeg.y) * rotationZ(rotDeg.z) * Mat4.scale(scale.x, scale.y, scale.z)
                EulerOrder.YXZ -> translation(pos.x, pos.y, pos.z) * rotationY(rotDeg.y) * rotationX(rotDeg.x) * rotationZ(rotDeg.z) * Mat4.scale(scale.x, scale.y, scale.z)
                EulerOrder.ZXY -> translation(pos.x, pos.y, pos.z) * rotationZ(rotDeg.z) * rotationX(rotDeg.x) * rotationY(rotDeg.y) * Mat4.scale(scale.x, scale.y, scale.z)
            }
        }

        fun perspective(fovYDeg: Float, aspect: Float, near: Float, far: Float): Mat4 {
            val f = 1f / tan(Math.toRadians(fovYDeg.toDouble() / 2.0)).toFloat()
            val a = aspect.coerceAtLeast(0.0001f)
            return Mat4(
                floatArrayOf(
                    f / a, 0f, 0f, 0f,
                    0f, f, 0f, 0f,
                    0f, 0f, (far + near) / (near - far), -1f,
                    0f, 0f, (2f * far * near) / (near - far), 0f,
                )
            )
        }

        fun orthographic(left: Float, right: Float, bottom: Float, top: Float, near: Float, far: Float): Mat4 {
            val rl = (right - left).coerceAtLeast(1e-5f)
            val tb = (top - bottom).coerceAtLeast(1e-5f)
            val fn = (far - near).coerceAtLeast(1e-5f)
            return Mat4(
                floatArrayOf(
                    2f / rl, 0f, 0f, 0f,
                    0f, 2f / tb, 0f, 0f,
                    0f, 0f, -2f / fn, 0f,
                    -(right + left) / rl, -(top + bottom) / tb, -(far + near) / fn, 1f,
                )
            )
        }

        fun lookAt(eye: Vec3, target: Vec3, up: Vec3): Mat4 {
            val f = (target - eye).normalized().let { if (it.length() < 1e-5f) Vec3(0f, 0f, -1f) else it }
            var s = f.cross(up).normalized()
            if (s.length() < 1e-5f) {
                val altUp = if (abs(f.y) > 0.99f) Vec3(0f, 0f, 1f) else Vec3(0f, 1f, 0f)
                s = f.cross(altUp).normalized()
            }
            val u = s.cross(f)
            return Mat4(
                floatArrayOf(
                    s.x, u.x, -f.x, 0f,
                    s.y, u.y, -f.y, 0f,
                    s.z, u.z, -f.z, 0f,
                    -s.dot(eye), -u.dot(eye), f.dot(eye), 1f,
                )
            )
        }
    }
}

enum class EulerOrder { XYZ, YXZ, ZXY }

/** Orbit camera used by the interactive viewport (independent from scene cameras). */
data class OrbitCamera(
    val target: Vec3 = Vec3(0f, 1f, 0f),
    val yawDeg: Float = 28f,
    val pitchDeg: Float = 20f,
    val distance: Float = 8.5f,
    val orthographic: Boolean = false,
) {
    fun eyePosition(): Vec3 {
        val yaw = Math.toRadians(yawDeg.toDouble())
        val pitch = Math.toRadians(pitchDeg.toDouble())
        val cp = cos(pitch).toFloat()
        return Vec3(
            target.x + distance * cp * sin(yaw).toFloat(),
            target.y + distance * sin(pitch).toFloat(),
            target.z + distance * cp * cos(yaw).toFloat(),
        )
    }

    fun viewMatrix(): Mat4 = Mat4.lookAt(eyePosition(), target, Vec3(0f, 1f, 0f))

    fun projectionMatrix(aspect: Float): Mat4 =
        if (orthographic) {
            val h = distance * 0.28f
            Mat4.orthographic(-h * aspect, h * aspect, -h, h, -200f, 400f)
        } else {
            Mat4.perspective(45f, aspect, 0.05f, 300f)
        }

    fun withOrbit(deltaYawDeg: Float, deltaPitchDeg: Float): OrbitCamera =
        copy(
            yawDeg = yawDeg + deltaYawDeg,
            pitchDeg = (pitchDeg + deltaPitchDeg).coerceIn(-89f, 89f),
        )

    fun withZoom(scale: Float): OrbitCamera =
        copy(distance = (distance * scale).coerceIn(0.25f, 120f))

    fun withPan(dx: Float, dy: Float): OrbitCamera {
        val view = viewMatrix()
        val right = Vec3(view.m[0], view.m[4], view.m[8])
        val up = Vec3(view.m[1], view.m[5], view.m[9])
        val k = distance * 0.0016f
        return copy(target = target + right * (dx * k) + up * (-dy * k))
    }
}

object Picking {
    /** Builds a world-space ray from a tap in normalized viewport coordinates (-1..1, y up). */
    fun screenRay(ndcX: Float, ndcY: Float, viewProj: Mat4): Pair<Vec3, Vec3>? {
        val inv = viewProj.invert() ?: return null
        val near = inv.transformPoint(Vec3(ndcX, ndcY, -1f), 1f)
        val far = inv.transformPoint(Vec3(ndcX, ndcY, 1f), 1f)
        return near to (far - near).normalized()
    }

    /** Ray/sphere test used for object selection. Returns distance or null. */
    fun raySphere(origin: Vec3, dir: Vec3, center: Vec3, radius: Float): Float? {
        val oc = origin - center
        val b = oc.dot(dir)
        val c = oc.dot(oc) - radius * radius
        val disc = b * b - c
        if (disc < 0f) return null
        val sqrtD = sqrt(disc)
        val t1 = -b - sqrtD
        val t2 = -b + sqrtD
        return when {
            t1 > 0f -> t1
            t2 > 0f -> t2
            else -> null
        }
    }

    /**
     * Parameter t on line (lineOrigin + t * lineDir) closest to the given ray.
     * Used for dragging transform gizmo axes in world space.
     */
    fun closestTOnLine(lineOrigin: Vec3, lineDir: Vec3, rayOrigin: Vec3, rayDir: Vec3): Float? {
        val u = lineDir.normalized()
        val v = rayDir.normalized()
        val w0 = lineOrigin - rayOrigin
        val a = u.dot(u)
        val b = u.dot(v)
        val c = v.dot(v)
        val d = u.dot(w0)
        val e = v.dot(w0)
        val denom = a * c - b * b
        if (abs(denom) < 1e-6f) return null
        return (b * e - c * d) / denom
    }

    fun rayPlane(origin: Vec3, dir: Vec3, planePoint: Vec3, planeNormal: Vec3): Vec3? {
        val denom = dir.dot(planeNormal)
        if (abs(denom) < 1e-6f) return null
        val t = (planePoint - origin).dot(planeNormal) / denom
        if (t < 0f) return null
        return origin + dir * t
    }

    fun rayPlaneXZ(origin: Vec3, dir: Vec3, planeY: Float = 0f): Vec3? {
        if (abs(dir.y) < 1e-5f) return null
        val t = (planeY - origin.y) / dir.y
        if (t < 0f) return null
        return origin + dir * t
    }
}
