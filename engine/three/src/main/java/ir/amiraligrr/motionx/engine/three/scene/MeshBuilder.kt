package ir.amiraligrr.motionx.engine.three.scene

import ir.amiraligrr.motionx.core.model.Primitive3D
import ir.amiraligrr.motionx.core.model.Primitive3DType
import ir.amiraligrr.motionx.engine.three.math.Mat4
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Indexed triangle mesh with positions, normals and UVs. All primitives are
 * generated procedurally; imported models are baked into the same representation.
 */
class MeshData(
    val positions: FloatArray,
    val normals: FloatArray,
    val uvs: FloatArray,
    val indices: IntArray,
) {
    val vertexCount: Int get() = positions.size / 3
    val triangleCount: Int get() = indices.size / 3

    /** Interleaved [px,py,pz,nx,ny,nz,u,v] buffer ready for a single VBO. */
    fun interleaved(): FloatArray {
        val out = FloatArray(vertexCount * 8)
        for (i in 0 until vertexCount) {
            out[i * 8] = positions[i * 3]
            out[i * 8 + 1] = positions[i * 3 + 1]
            out[i * 8 + 2] = positions[i * 3 + 2]
            out[i * 8 + 3] = normals[i * 3]
            out[i * 8 + 4] = normals[i * 3 + 1]
            out[i * 8 + 5] = normals[i * 3 + 2]
            out[i * 8 + 6] = uvs[i * 2]
            out[i * 8 + 7] = uvs[i * 2 + 1]
        }
        return out
    }

    fun bounds(): Bounds {
        var minX = Float.MAX_VALUE; var minY = Float.MAX_VALUE; var minZ = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE; var maxY = -Float.MAX_VALUE; var maxZ = -Float.MAX_VALUE
        for (i in 0 until vertexCount) {
            val x = positions[i * 3]; val y = positions[i * 3 + 1]; val z = positions[i * 3 + 2]
            if (x < minX) minX = x; if (y < minY) minY = y; if (z < minZ) minZ = z
            if (x > maxX) maxX = x; if (y > maxY) maxY = y; if (z > maxZ) maxZ = z
        }
        if (minX > maxX) return Bounds(0f, 0f, 0f, 0f, 0f, 0f)
        return Bounds(minX, minY, minZ, maxX, maxY, maxZ)
    }

    data class Bounds(val minX: Float, val minY: Float, val minZ: Float, val maxX: Float, val maxY: Float, val maxZ: Float)

    /**
     * Loop-style smooth subdivision. Interior vertices and edges follow the Loop
     * weights; edges with a single adjacent face use midpoint rule. The result is a
     * real refined triangle mesh (used by the non-destructive subdivision property).
     */
    fun subdivided(levels: Int): MeshData {
        // Weld coincident vertices (UV/normal seams) so Loop subdivision never tears
        // open cube faces or sphere seams.
        var mesh = welded()
        val maxVertices = 180_000
        repeat(levels.coerceIn(0, 4)) {
            if (mesh.vertexCount * 4 > maxVertices) return mesh
            mesh = mesh.subdivideOnce()
        }
        return mesh
    }

    /** Merges vertices sharing a quantized position; indices stay valid and normals are recomputed. */
    private fun welded(): MeshData {
        val map = HashMap<Triple<Int, Int, Int>, Int>()
        val newPos = ArrayList<Float>()
        val remap = IntArray(vertexCount)
        val uvSums = ArrayList<FloatArray>()
        for (i in 0 until vertexCount) {
            val x = positions[i * 3]; val y = positions[i * 3 + 1]; val z = positions[i * 3 + 2]
            val key = Triple(
                Math.round(x * 20000f), Math.round(y * 20000f), Math.round(z * 20000f),
            )
            val existing = map[key]
            if (existing != null) {
                remap[i] = existing
                uvSums[existing][0] += uvs[i * 2]
                uvSums[existing][1] += uvs[i * 2 + 1]
                uvSums[existing][2] += 1f
            } else {
                val newIndex = newPos.size / 3
                map[key] = newIndex
                remap[i] = newIndex
                newPos.add(x); newPos.add(y); newPos.add(z)
                uvSums.add(floatArrayOf(uvs[i * 2], uvs[i * 2 + 1], 1f))
            }
        }
        val newUvs = FloatArray(newPos.size / 3 * 2)
        uvSums.forEachIndexed { idx, sum ->
            newUvs[idx * 2] = sum[0] / sum[2]
            newUvs[idx * 2 + 1] = sum[1] / sum[2]
        }
        val newIndices = ArrayList<Int>(indices.size)
        var i = 0
        while (i + 2 < indices.size) {
            val a = remap[indices[i]]; val b = remap[indices[i + 1]]; val c = remap[indices[i + 2]]
            if (a != b && b != c && a != c) {
                newIndices.add(a); newIndices.add(b); newIndices.add(c)
            }
            i += 3
        }
        val posArr = newPos.toFloatArray()
        val idxArr = newIndices.toIntArray()
        return MeshData(posArr, MeshBuilder.computeSmoothNormals(posArr, idxArr), newUvs, idxArr)
    }

    private fun subdivideOnce(): MeshData {
        val oldV = vertexCount
        val oldF = indices.size / 3
        if (oldV == 0 || oldF == 0) return this
        data class FaceInfo(val vertices: IntArray)
        val edges = HashMap<Long, EdgeInfo>()
        val neighborSum = FloatArray(oldV * 3)
        val neighborUvSum = FloatArray(oldV * 2)
        val neighborCount = IntArray(oldV)
        val boundaryEdges = ArrayList<Pair<Int, Int>>()
        val boundaryNeighborCount = IntArray(oldV)
        val boundaryNeighborSum = FloatArray(oldV * 3)

        val edgeFaces = HashMap<Long, MutableList<Int>>()
        fun edgeKey(a: Int, b: Int): Long = (minOf(a, b).toLong() shl 32) or maxOf(a, b).toLong()

        for (f in 0 until oldF) {
            val a = indices[f * 3]; val b = indices[f * 3 + 1]; val c = indices[f * 3 + 2]
            for ((u, v) in listOf(a to b, b to c, c to a)) {
                edgeFaces.getOrPut(edgeKey(u, v)) { mutableListOf() }.add(f)
            }
        }

        for ((key, faces) in edgeFaces) {
            val a = (key shr 32).toInt()
            val b = (key and 0xFFFFFFFFL).toInt()
            val info = EdgeInfo(a, b, faces)
            edges[key] = info
            neighborCount[a] += 1; neighborCount[b] += 1
            for (k in 0..2) {
                neighborSum[a * 3 + k] += positions[b * 3 + k]
                neighborSum[b * 3 + k] += positions[a * 3 + k]
            }
            for (k in 0..1) {
                neighborUvSum[a * 2 + k] += uvs[b * 2 + k]
                neighborUvSum[b * 2 + k] += uvs[a * 2 + k]
            }
            if (faces.size == 1) {
                boundaryNeighborCount[a] += 1; boundaryNeighborCount[b] += 1
                for (k in 0..2) {
                    boundaryNeighborSum[a * 3 + k] += positions[b * 3 + k]
                    boundaryNeighborSum[b * 3 + k] += positions[a * 3 + k]
                }
            }
        }

        val totalVertices = oldV + edges.size
        val outPoints = FloatArray(totalVertices * 3)
        val outUvs = FloatArray(totalVertices * 2)

        // Updated original vertex positions.
        for (i in 0 until oldV) {
            val n = neighborCount[i]
            if (boundaryNeighborCount[i] >= 2 || n < 3) {
                if (boundaryNeighborCount[i] == 2) {
                    for (k in 0..2) {
                        outPoints[i * 3 + k] = 0.75f * positions[i * 3 + k] + 0.125f * boundaryNeighborSum[i * 3 + k]
                    }
                } else {
                    for (k in 0..2) outPoints[i * 3 + k] = positions[i * 3 + k]
                }
            } else {
                val beta = loopBeta(n)
                for (k in 0..2) {
                    outPoints[i * 3 + k] = (1f - n * beta) * positions[i * 3 + k] + beta * neighborSum[i * 3 + k]
                }
            }
            outUvs[i * 2] = uvs[i * 2]
            outUvs[i * 2 + 1] = uvs[i * 2 + 1]
        }

        // Edge midpoints.
        val edgeVertexIndex = HashMap<Long, Int>()
        var cursor = oldV
        for ((key, info) in edges) {
            val a = info.a; val b = info.b
            val idx = cursor++
            edgeVertexIndex[key] = idx
            val faces = info.faces
            if (faces.size >= 2) {
                val f1 = faces[0]; val f2 = faces[1]
                val c = opposite(f1, a, b)
                val d = opposite(f2, a, b)
                for (k in 0..2) {
                    outPoints[idx * 3 + k] = 0.375f * (positions[a * 3 + k] + positions[b * 3 + k]) +
                        0.125f * (positions[c * 3 + k] + positions[d * 3 + k])
                }
            } else {
                for (k in 0..2) {
                    outPoints[idx * 3 + k] = 0.5f * (positions[a * 3 + k] + positions[b * 3 + k])
                }
            }
            outUvs[idx * 2] = 0.5f * (uvs[a * 2] + uvs[b * 2])
            outUvs[idx * 2 + 1] = 0.5f * (uvs[a * 2 + 1] + uvs[b * 2 + 1])
        }

        val outIndices = IntArray(oldF * 12)
        var ic = 0
        for (f in 0 until oldF) {
            val a = indices[f * 3]; val b = indices[f * 3 + 1]; val c = indices[f * 3 + 2]
            val ab = edgeVertexIndex.getValue(edgeKey(a, b))
            val bc = edgeVertexIndex.getValue(edgeKey(b, c))
            val ca = edgeVertexIndex.getValue(edgeKey(c, a))
            outIndices[ic++] = a; outIndices[ic++] = ab; outIndices[ic++] = ca
            outIndices[ic++] = b; outIndices[ic++] = bc; outIndices[ic++] = ab
            outIndices[ic++] = c; outIndices[ic++] = ca; outIndices[ic++] = bc
            outIndices[ic++] = ab; outIndices[ic++] = bc; outIndices[ic++] = ca
        }
        val normals = MeshBuilder.computeSmoothNormals(outPoints, outIndices)
        return MeshData(outPoints, normals, outUvs, outIndices)
    }

    private fun opposite(face: Int, a: Int, b: Int): Int {
        val v0 = indices[face * 3]; val v1 = indices[face * 3 + 1]; val v2 = indices[face * 3 + 2]
        return when {
            v0 != a && v0 != b -> v0
            v1 != a && v1 != b -> v1
            else -> v2
        }
    }

    private fun loopBeta(n: Int): Float {
        val inner = 0.375f + 0.25f * cos(2f * PI.toFloat() / n)
        return (0.625f - inner * inner) / n
    }

    private data class EdgeInfo(val a: Int, val b: Int, val faces: List<Int>)

    /** Bakes a model transform into positions and normals (used by model import). */
    fun transformed(mat: Mat4): MeshData {
        val p = FloatArray(positions.size)
        val n = FloatArray(normals.size)
        val normalMat = mat.normalMatrix3()
        for (i in 0 until vertexCount) {
            val x = positions[i * 3]; val y = positions[i * 3 + 1]; val z = positions[i * 3 + 2]
            p[i * 3] = mat.m[0] * x + mat.m[4] * y + mat.m[8] * z + mat.m[12]
            p[i * 3 + 1] = mat.m[1] * x + mat.m[5] * y + mat.m[9] * z + mat.m[13]
            p[i * 3 + 2] = mat.m[2] * x + mat.m[6] * y + mat.m[10] * z + mat.m[14]
            val nx = normals[i * 3]; val ny = normals[i * 3 + 1]; val nz = normals[i * 3 + 2]
            var ox = normalMat[0] * nx + normalMat[3] * ny + normalMat[6] * nz
            var oy = normalMat[1] * nx + normalMat[4] * ny + normalMat[7] * nz
            var oz = normalMat[2] * nx + normalMat[5] * ny + normalMat[8] * nz
            val len = sqrt(ox * ox + oy * oy + oz * oz)
            if (len > 1e-6f) { ox /= len; oy /= len; oz /= len } else { ox = 0f; oy = 1f; oz = 0f }
            n[i * 3] = ox; n[i * 3 + 1] = oy; n[i * 3 + 2] = oz
        }
        return MeshData(p, n, uvs.copyOf(), indices.copyOf())
    }
}

object MeshBuilder {

    fun build(primitive: Primitive3D): MeshData {
        val base = when (primitive.type) {
            Primitive3DType.CUBE -> cube(primitive.width, primitive.height, primitive.depth)
            Primitive3DType.SPHERE -> sphere(primitive.radius, primitive.segments, primitive.rings)
            Primitive3DType.CYLINDER -> cylinder(primitive.radius, primitive.height, primitive.sides)
            Primitive3DType.CONE -> cone(primitive.radius, primitive.height, primitive.sides)
            Primitive3DType.TORUS -> torus(primitive.radius, primitive.tubeRadius, primitive.segments, primitive.rings)
            Primitive3DType.PLANE -> plane(primitive.width, primitive.height)
            Primitive3DType.CUSTOM -> superellipsoid(primitive.radius, primitive.customExponent, primitive.segments, primitive.rings)
        }
        return if (primitive.subdivision > 0) base.subdivided(primitive.subdivision) else base
    }

    /** Unit quad in the XY plane facing +Z, used for 3D text layers. */
    fun unitQuad(): MeshData = MeshData(
        positions = floatArrayOf(-0.5f, -0.5f, 0f, 0.5f, -0.5f, 0f, 0.5f, 0.5f, 0f, -0.5f, 0.5f, 0f),
        normals = floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f),
        uvs = floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f),
        indices = intArrayOf(0, 1, 2, 0, 2, 3),
    )

    fun textQuad(width: Float, height: Float): MeshData {
        val hw = width * 0.5f; val hh = height * 0.5f
        return MeshData(
            positions = floatArrayOf(-hw, -hh, 0f, hw, -hh, 0f, hw, hh, 0f, -hw, hh, 0f),
            normals = floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f),
            uvs = floatArrayOf(0f, 1f, 1f, 1f, 1f, 0f, 0f, 0f),
            indices = intArrayOf(0, 1, 2, 0, 2, 3),
        )
    }

    private class Builder {
        val positions = ArrayList<Float>(256)
        val normals = ArrayList<Float>(256)
        val uvs = ArrayList<Float>(256)
        val indices = ArrayList<Int>(512)

        fun vertex(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, u: Float, v: Float): Int {
            val index = positions.size / 3
            positions.add(x); positions.add(y); positions.add(z)
            normals.add(nx); normals.add(ny); normals.add(nz)
            uvs.add(u); uvs.add(v)
            return index
        }

        fun quad(
            a: FloatArray, b: FloatArray, c: FloatArray, d: FloatArray,
            normal: FloatArray,
        ) {
            val nx = normal[0]; val ny = normal[1]; val nz = normal[2]
            val i0 = vertex(a[0], a[1], a[2], nx, ny, nz, 0f, 0f)
            val i1 = vertex(b[0], b[1], b[2], nx, ny, nz, 1f, 0f)
            val i2 = vertex(c[0], c[1], c[2], nx, ny, nz, 1f, 1f)
            val i3 = vertex(d[0], d[1], d[2], nx, ny, nz, 0f, 1f)
            indices.add(i0); indices.add(i1); indices.add(i2)
            indices.add(i0); indices.add(i2); indices.add(i3)
        }

        fun build(): MeshData = MeshData(
            positions.toFloatArray(), normals.toFloatArray(), uvs.toFloatArray(), indices.toIntArray(),
        )
    }

    fun cube(width: Float, height: Float, depth: Float): MeshData {
        val x = (width.coerceAtLeast(0.001f)) * 0.5f
        val y = (height.coerceAtLeast(0.001f)) * 0.5f
        val z = (depth.coerceAtLeast(0.001f)) * 0.5f
        val b = Builder()
        b.quad(floatArrayOf(-x, -y, z), floatArrayOf(x, -y, z), floatArrayOf(x, y, z), floatArrayOf(-x, y, z), floatArrayOf(0f, 0f, 1f))
        b.quad(floatArrayOf(x, -y, -z), floatArrayOf(-x, -y, -z), floatArrayOf(-x, y, -z), floatArrayOf(x, y, -z), floatArrayOf(0f, 0f, -1f))
        b.quad(floatArrayOf(x, -y, z), floatArrayOf(x, -y, -z), floatArrayOf(x, y, -z), floatArrayOf(x, y, z), floatArrayOf(1f, 0f, 0f))
        b.quad(floatArrayOf(-x, -y, -z), floatArrayOf(-x, -y, z), floatArrayOf(-x, y, z), floatArrayOf(-x, y, -z), floatArrayOf(-1f, 0f, 0f))
        b.quad(floatArrayOf(-x, y, z), floatArrayOf(x, y, z), floatArrayOf(x, y, -z), floatArrayOf(-x, y, -z), floatArrayOf(0f, 1f, 0f))
        b.quad(floatArrayOf(-x, -y, -z), floatArrayOf(x, -y, -z), floatArrayOf(x, -y, z), floatArrayOf(-x, -y, z), floatArrayOf(0f, -1f, 0f))
        return b.build()
    }

    fun plane(width: Float, height: Float): MeshData {
        val x = width.coerceAtLeast(0.001f) * 0.5f
        val z = height.coerceAtLeast(0.001f) * 0.5f
        val b = Builder()
        b.quad(floatArrayOf(-x, 0f, z), floatArrayOf(x, 0f, z), floatArrayOf(x, 0f, -z), floatArrayOf(-x, 0f, -z), floatArrayOf(0f, 1f, 0f))
        return b.build()
    }

    fun sphere(radius: Float, segments: Int = 32, rings: Int = 16): MeshData {
        val r = radius.coerceAtLeast(0.001f)
        val seg = segments.coerceIn(3, 160)
        val ring = rings.coerceIn(2, 120)
        val b = Builder()
        for (i in 0..ring) {
            val phi = -PI.toFloat() / 2f + PI.toFloat() * i / ring
            val cp = cos(phi); val sp = sin(phi)
            for (j in 0..seg) {
                val theta = 2f * PI.toFloat() * j / seg
                val ct = cos(theta); val st = sin(theta)
                val nx = cp * ct; val ny = sp; val nz = cp * st
                b.vertex(nx * r, ny * r, nz * r, nx, ny, nz, j.toFloat() / seg, i.toFloat() / ring)
            }
        }
        for (i in 0 until ring) {
            for (j in 0 until seg) {
                val a = i * (seg + 1) + j
                val bb = (i + 1) * (seg + 1) + j
                val c = (i + 1) * (seg + 1) + j + 1
                val d = i * (seg + 1) + j + 1
                b.indices.add(a); b.indices.add(bb); b.indices.add(d)
                b.indices.add(bb); b.indices.add(c); b.indices.add(d)
            }
        }
        return b.build()
    }

    fun cylinder(radius: Float, height: Float, sides: Int = 28): MeshData {
        val r = radius.coerceAtLeast(0.001f)
        val h = height.coerceAtLeast(0.001f) * 0.5f
        val n = sides.coerceIn(3, 160)
        val b = Builder()
        // Side surface.
        val baseIndex = b.positions.size / 3
        for (j in 0..n) {
            val theta = 2f * PI.toFloat() * j / n
            val ct = cos(theta); val st = sin(theta)
            b.vertex(r * ct, -h, r * st, ct, 0f, st, j.toFloat() / n, 0f)
            b.vertex(r * ct, h, r * st, ct, 0f, st, j.toFloat() / n, 1f)
        }
        for (j in 0 until n) {
            val bottom = baseIndex + j * 2
            val top = bottom + 1
            val nextBottom = bottom + 2
            val nextTop = bottom + 3
            b.indices.add(bottom); b.indices.add(top); b.indices.add(nextTop)
            b.indices.add(bottom); b.indices.add(nextTop); b.indices.add(nextBottom)
        }
        // Top cap (+Y).
        val topCenter = b.vertex(0f, h, 0f, 0f, 1f, 0f, 0.5f, 0.5f)
        val topStart = b.positions.size / 3
        for (j in 0 until n) {
            val theta = 2f * PI.toFloat() * j / n
            b.vertex(r * cos(theta), h, r * sin(theta), 0f, 1f, 0f, 0.5f + 0.5f * cos(theta), 0.5f + 0.5f * sin(theta))
        }
        for (j in 0 until n) {
            val j1 = (j + 1) % n
            b.indices.add(topCenter); b.indices.add(topStart + j1); b.indices.add(topStart + j)
        }
        // Bottom cap (-Y).
        val bottomCenter = b.vertex(0f, -h, 0f, 0f, -1f, 0f, 0.5f, 0.5f)
        val bottomStart = b.positions.size / 3
        for (j in 0 until n) {
            val theta = 2f * PI.toFloat() * j / n
            b.vertex(r * cos(theta), -h, r * sin(theta), 0f, -1f, 0f, 0.5f + 0.5f * cos(theta), 0.5f - 0.5f * sin(theta))
        }
        for (j in 0 until n) {
            val j1 = (j + 1) % n
            b.indices.add(bottomCenter); b.indices.add(bottomStart + j); b.indices.add(bottomStart + j1)
        }
        return b.build()
    }

    fun cone(radius: Float, height: Float, sides: Int = 28): MeshData {
        val r = radius.coerceAtLeast(0.001f)
        val h = height.coerceAtLeast(0.001f) * 0.5f
        val n = sides.coerceIn(3, 160)
        val b = Builder()
        val slopeLen = sqrt(r * r + (2f * h) * (2f * h))
        val ny = r / slopeLen
        val nr = (2f * h) / slopeLen
        val apex = b.vertex(0f, h, 0f, 0f, 1f, 0f, 0.5f, 1f)
        val baseStart = b.positions.size / 3
        for (j in 0 until n) {
            val theta = 2f * PI.toFloat() * j / n
            val ct = cos(theta); val st = sin(theta)
            b.vertex(r * ct, -h, r * st, nr * ct, ny, nr * st, j.toFloat() / n, 0f)
        }
        for (j in 0 until n) {
            val j1 = (j + 1) % n
            b.indices.add(baseStart + j); b.indices.add(apex); b.indices.add(baseStart + j1)
        }
        val capCenter = b.vertex(0f, -h, 0f, 0f, -1f, 0f, 0.5f, 0.5f)
        val capStart = b.positions.size / 3
        for (j in 0 until n) {
            val theta = 2f * PI.toFloat() * j / n
            b.vertex(r * cos(theta), -h, r * sin(theta), 0f, -1f, 0f, 0.5f + 0.5f * cos(theta), 0.5f - 0.5f * sin(theta))
        }
        for (j in 0 until n) {
            val j1 = (j + 1) % n
            b.indices.add(capCenter); b.indices.add(capStart + j); b.indices.add(capStart + j1)
        }
        return b.build()
    }

    fun torus(majorRadius: Float, tubeRadius: Float, segments: Int = 40, rings: Int = 18): MeshData {
        val R = majorRadius.coerceAtLeast(0.001f)
        val r = tubeRadius.coerceIn(0.001f, R * 0.98f)
        val seg = segments.coerceIn(3, 200)
        val ring = rings.coerceIn(3, 160)
        val b = Builder()
        for (i in 0..seg) {
            val u = 2f * PI.toFloat() * i / seg
            val cu = cos(u); val su = sin(u)
            for (j in 0..ring) {
                val v = 2f * PI.toFloat() * j / ring
                val cv = cos(v); val sv = sin(v)
                val nx = cv * cu; val ny = sv; val nz = cv * su
                val x = (R + r * cv) * cu
                val y = r * sv
                val z = (R + r * cv) * su
                b.vertex(x, y, z, nx, ny, nz, i.toFloat() / seg, j.toFloat() / ring)
            }
        }
        for (i in 0 until seg) {
            for (j in 0 until ring) {
                val a = i * (ring + 1) + j
                val bb = (i + 1) * (ring + 1) + j
                val c = (i + 1) * (ring + 1) + j + 1
                val d = i * (ring + 1) + j + 1
                b.indices.add(a); b.indices.add(d); b.indices.add(c)
                b.indices.add(a); b.indices.add(c); b.indices.add(bb)
            }
        }
        return b.build()
    }

    fun superellipsoid(radius: Float, exponent: Float, segments: Int = 32, rings: Int = 18): MeshData {
        val r = radius.coerceAtLeast(0.001f)
        val e = exponent.coerceIn(0.08f, 2f)
        val seg = segments.coerceIn(4, 120)
        val ring = rings.coerceIn(3, 80)
        fun spow(v: Float, p: Float): Float = sign(v) * abs(v).pow(p)
        val b = Builder()
        for (i in 0..ring) {
            val v = -PI.toFloat() / 2f + PI.toFloat() * i / ring
            val cv = cos(v); val sv = sin(v)
            for (j in 0..seg) {
                val u = -PI.toFloat() + 2f * PI.toFloat() * j / seg
                val cu = cos(u); val su = sin(u)
                val x = r * spow(cv, e) * spow(cu, e)
                val y = r * spow(sv, e)
                val z = r * spow(cv, e) * spow(su, e)
                b.vertex(x, y, z, 0f, 1f, 0f, j.toFloat() / seg, i.toFloat() / ring)
            }
        }
        for (i in 0 until ring) {
            for (j in 0 until seg) {
                val a = i * (seg + 1) + j
                val bb = (i + 1) * (seg + 1) + j
                val c = (i + 1) * (seg + 1) + j + 1
                val d = i * (seg + 1) + j + 1
                b.indices.add(a); b.indices.add(bb); b.indices.add(d)
                b.indices.add(bb); b.indices.add(c); b.indices.add(d)
            }
        }
        val base = b.build()
        return MeshData(base.positions, computeSmoothNormals(base.positions, base.indices), base.uvs, base.indices)
    }

    /** Builds a mesh from arbitrary triangle soup (used by OBJ/STL importers). */
    fun fromIndexed(positions: FloatArray, normals: FloatArray?, uvs: FloatArray?, indices: IntArray): MeshData {
        val normalsOut = if (normals != null && normals.size == positions.size) normals else computeSmoothNormals(positions, indices)
        val uvsOut = if (uvs != null && uvs.size == (positions.size / 3) * 2) uvs else FloatArray(positions.size / 3 * 2)
        return MeshData(positions, normalsOut, uvsOut, indices)
    }

    fun computeSmoothNormals(positions: FloatArray, indices: IntArray): FloatArray {
        val normals = FloatArray(positions.size)
        var i = 0
        while (i + 2 < indices.size) {
            val a = indices[i] * 3
            val b = indices[i + 1] * 3
            val c = indices[i + 2] * 3
            if (a < 0 || b < 0 || c < 0 || a + 2 >= positions.size || b + 2 >= positions.size || c + 2 >= positions.size) {
                i += 3
                continue
            }
            val ax = positions[a]; val ay = positions[a + 1]; val az = positions[a + 2]
            val bx = positions[b]; val by = positions[b + 1]; val bz = positions[b + 2]
            val cx = positions[c]; val cy = positions[c + 1]; val cz = positions[c + 2]
            val e1x = bx - ax; val e1y = by - ay; val e1z = bz - az
            val e2x = cx - ax; val e2y = cy - ay; val e2z = cz - az
            val nx = e1y * e2z - e1z * e2y
            val ny = e1z * e2x - e1x * e2z
            val nz = e1x * e2y - e1y * e2x
            normals[a] += nx; normals[a + 1] += ny; normals[a + 2] += nz
            normals[b] += nx; normals[b + 1] += ny; normals[b + 2] += nz
            normals[c] += nx; normals[c + 1] += ny; normals[c + 2] += nz
            i += 3
        }
        for (v in 0 until positions.size / 3) {
            val nx = normals[v * 3]; val ny = normals[v * 3 + 1]; val nz = normals[v * 3 + 2]
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len > 1e-7f) {
                normals[v * 3] = nx / len; normals[v * 3 + 1] = ny / len; normals[v * 3 + 2] = nz / len
            } else {
                normals[v * 3] = 0f; normals[v * 3 + 1] = 1f; normals[v * 3 + 2] = 0f
            }
        }
        return normals
    }
}
