package ir.amiraligrr.motionx.engine.three

import ir.amiraligrr.motionx.core.model.EffectInstance
import ir.amiraligrr.motionx.core.model.Interpolation
import ir.amiraligrr.motionx.core.model.Keyframe
import ir.amiraligrr.motionx.core.model.Object3DType
import ir.amiraligrr.motionx.core.model.Primitive3D
import ir.amiraligrr.motionx.core.model.Primitive3DType
import ir.amiraligrr.motionx.core.model.Scene3DFactory
import ir.amiraligrr.motionx.core.model.Scene3DEngine
import ir.amiraligrr.motionx.core.model.TransformChannels
import ir.amiraligrr.motionx.engine.three.io.ModelImportException
import ir.amiraligrr.motionx.engine.three.io.ModelParsers
import ir.amiraligrr.motionx.engine.three.math.Mat4
import ir.amiraligrr.motionx.engine.three.math.OrbitCamera
import ir.amiraligrr.motionx.engine.three.math.Picking
import ir.amiraligrr.motionx.engine.three.math.Vec3
import ir.amiraligrr.motionx.engine.three.scene.MeshBuilder
import ir.amiraligrr.motionx.engine.three.scene.MotionSampleParams
import ir.amiraligrr.motionx.engine.three.scene.SceneEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Base64

class ThreeEngineTest {

    @Test
    fun `matrix inverse and normal matrix are correct`() {
        val m = Mat4.fromTRS(Vec3(1f, 2f, 3f), Vec3(30f, 45f, 60f), Vec3(2f, 3f, 0.5f))
        val inv = m.invert()
        assertNotNull(inv)
        val identity = m * inv!!
        for (i in 0 until 16) {
            val expected = if (i % 5 == 0) 1f else 0f
            assertEquals(expected, identity.m[i], 0.001f)
        }
        val n = m.normalMatrix3()
        // A normal transformed by normal matrix is perpendicular to a transformed tangent.
        val tangent = Vec3(1f, 0.5f, 0f)
        val normal = Vec3(0f, 0f, 1f)
        val tWorld = m.transformDirection(tangent).normalized()
        val nWorld = Vec3(
            n[0] * normal.x + n[3] * normal.y + n[6] * normal.z,
            n[1] * normal.x + n[4] * normal.y + n[7] * normal.z,
            n[2] * normal.x + n[5] * normal.y + n[8] * normal.z,
        ).normalized()
        assertEquals(0f, tWorld.dot(nWorld), 0.001f)
    }

    @Test
    fun `orbit camera and picking produce sensible rays`() {
        val orbit = OrbitCamera()
        val proj = orbit.projectionMatrix(16f / 9f)
        val view = orbit.viewMatrix()
        val vp = proj * view
        val ray = Picking.screenRay(0f, 0f, vp)
        assertNotNull(ray)
        val (origin, dir) = ray!!
        // Center ray should point roughly toward the orbit target.
        val toTarget = (orbit.target - origin).normalized()
        assertTrue(toTarget.dot(dir) > 0.95f)
        val hit = Picking.raySphere(origin, dir, orbit.target, 1.2f)
        assertNotNull(hit)
        assertNull(Picking.raySphere(origin, -dir, orbit.target, 0.5f))
        val zoomed = orbit.withZoom(0.5f)
        assertTrue(zoomed.distance < orbit.distance)
    }

    @Test
    fun `all primitives generate valid geometry and subdivision refines mesh`() {
        Primitive3DType.entries.forEach { type ->
            val prim = Primitive3D(
                type = type,
                width = 1f, height = 1f, depth = 1f, radius = 0.5f, tubeRadius = 0.12f,
                segments = 16, rings = 10, sides = 16, subdivision = 0, customExponent = 0.5f,
            )
            val mesh = MeshBuilder.build(prim)
            assertTrue("$type has vertices", mesh.vertexCount > 0)
            assertTrue("$type has triangles", mesh.triangleCount > 0)
            assertTrue(mesh.indices.all { it in 0 until mesh.vertexCount })
            assertTrue(mesh.positions.all { it.isFinite() })
            assertTrue(mesh.normals.all { it.isFinite() })
            val lengthsOk = (0 until mesh.vertexCount).all { v ->
                val len = kotlin.math.sqrt(
                    mesh.normals[v * 3] * mesh.normals[v * 3] + mesh.normals[v * 3 + 1] * mesh.normals[v * 3 + 1] +
                        mesh.normals[v * 3 + 2] * mesh.normals[v * 3 + 2]
                )
                len > 0.5f
            }
            if (!lengthsOk) {
                val bad = (0 until mesh.vertexCount).first { v ->
                    val n = mesh.normals
                    kotlin.math.sqrt(n[v * 3] * n[v * 3] + n[v * 3 + 1] * n[v * 3 + 1] + n[v * 3 + 2] * n[v * 3 + 2]) <= 0.5f
                }
                throw AssertionError("$type has unnormalized normals at vertex $bad")
            }
        }
        val base = MeshBuilder.build(Primitive3D(type = Primitive3DType.CUBE))
        val once = base.subdivided(1)
        assertEquals(base.triangleCount * 4, once.triangleCount)
        assertEquals(26, once.vertexCount)
        val twice = base.subdivided(2)
        assertTrue(twice.triangleCount > once.triangleCount)
        assertTrue(twice.positions.all { it.isFinite() })
    }

    @Test
    fun `obj parser triangulates faces and reads materials`() {
        val obj = """
            # simple quad
            v -1 -1 0
            v 1 -1 0
            v 1 1 0
            v -1 1 0
            vt 0 0
            vt 1 0
            vt 1 1
            vt 0 1
            usemtl Paint
            f 1/1 2/2 3/3 4/4
        """.trimIndent()
        val parsed = ModelParsers.parse("quad.obj", obj.toByteArray())
        assertEquals(1, parsed.materials.size)
        assertEquals("Paint", parsed.materials[0].name)
        assertEquals(1, parsed.subMeshes.size)
        assertEquals(2, parsed.triangleCount)
        assertEquals(6, parsed.vertexCount)
        assertTrue(parsed.subMeshes[0].mesh.positions.isNotEmpty())
    }

    @Test
    fun `binary and ascii stl parse triangle counts`() {
        val binary = ByteArray(84 + 50)
        val bb = ByteBuffer.wrap(binary).order(ByteOrder.LITTLE_ENDIAN)
        bb.position(80)
        bb.putInt(1)
        bb.putFloat(0f); bb.putFloat(0f); bb.putFloat(1f)
        val verts = floatArrayOf(0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f, 0f)
        verts.forEach { bb.putFloat(it) }
        bb.putShort(0)
        val parsedBinary = ModelParsers.parse("tri.stl", binary)
        assertEquals(1, parsedBinary.triangleCount)
        val ascii = """
            solid tri
            facet normal 0 0 1
            outer loop
            vertex 0 0 0
            vertex 1 0 0
            vertex 0 1 0
            endloop
            endfacet
            endsolid
        """.trimIndent()
        val parsedAscii = ModelParsers.parse("tri_ascii.stl", ascii.toByteArray())
        assertEquals(1, parsedAscii.triangleCount)
        assertTrue(parsedAscii.subMeshes[0].mesh.normals[2] > 0.9f)
    }

    @Test
    fun `glb parser reads embedded geometry materials and texture bytes`() {
        val glb = buildMinimalGlb()
        val parsed = ModelParsers.parse("triangle.glb", glb)
        assertEquals("GLB", parsed.format)
        assertEquals(1, parsed.triangleCount)
        assertEquals(3, parsed.vertexCount)
        assertEquals(1, parsed.subMeshes.size)
        assertEquals(1, parsed.materials.size)
        assertEquals("TestMat", parsed.materials[0].name)
        assertTrue(parsed.materials[0].metallic in 0.5f..0.51f)
        assertEquals(1, parsed.images.size)
        assertTrue(parsed.images[0].bytes.isNotEmpty())
        // Node translation (2, 3, 4) must be baked into vertex positions.
        val px = parsed.subMeshes[0].mesh.positions[0]
        assertTrue(kotlin.math.abs(px - 2f) < 0.001f)
    }

    @Test(expected = ModelImportException::class)
    fun `fbx import is rejected with explicit message`() {
        ModelParsers.parse("model.fbx", ByteArray(16))
    }

    @Test
    fun `motion blur sampling produces distinct rotated transforms`() {
        val scene = Scene3DFactory.defaultScene()
        val hero = scene.objects.first { it.id == "obj-hero" }
        val base = SceneEvaluator.evaluate(scene, 1000L)
        val early = SceneEvaluator.evaluate(
            scene, 1000L,
            MotionSampleParams(offsetFraction = -0.5f, shutterMs = SceneEvaluator.shutterDurationMs(scene), globalIntensity = 1f),
        )
        val late = SceneEvaluator.evaluate(
            scene, 1000L,
            MotionSampleParams(offsetFraction = 0.5f, shutterMs = SceneEvaluator.shutterDurationMs(scene), globalIntensity = 1f),
        )
        val matrixBase = base.objects.first { it.source.id == hero.id }.world
        val matrixEarly = early.objects.first { it.source.id == hero.id }.world
        val matrixLate = late.objects.first { it.source.id == hero.id }.world
        assertFalse(matricesEqual(matrixEarly, matrixBase))
        assertFalse(matricesEqual(matrixLate, matrixBase))
        assertFalse(matricesEqual(matrixEarly, matrixLate))
        // Rotation blur can be disabled per object, then only position sampling remains.
        val rotationDisabled = scene.copy(
            objects = scene.objects.map { obj ->
                if (obj.id == hero.id) obj.copy(motionBlur = obj.motionBlur.copy(rotationalBlur = false, positionBlur = true)) else obj
            },
        )
        val sampled = SceneEvaluator.evaluate(
            rotationDisabled, 1000L,
            MotionSampleParams(0.5f, SceneEvaluator.shutterDurationMs(scene), 1f),
        )
        val obj = sampled.objects.first { it.source.id == hero.id }
        // Y rotation at t=1000 is 24 + 360*0.2 = 96deg; with rotation blur off it must stay at 96.
        val baseYaw = kotlin.math.atan2(obj.world.m[8], obj.world.m[0]) * 180f / kotlin.math.PI.toFloat()
        val baseObj = base.objects.first { it.source.id == hero.id }.world
        val expectedYaw = kotlin.math.atan2(baseObj.m[8], baseObj.m[0]) * 180f / kotlin.math.PI.toFloat()
        assertEquals(expectedYaw, baseYaw, 0.5f)
    }

    @Test
    fun `effects on multiple objects evaluate independently`() {
        val scene = Scene3DFactory.defaultScene()
        val ringId = "obj-ring"
        val sphereId = "obj-sphere"
        var doc = Scene3DEngine.addEffect(scene, ringId, "mx3d.gaussianBlur").first
        doc = Scene3DEngine.addEffect(doc, sphereId, "mx3d.glow").first
        val ringFx = Scene3DEngine.objectById(doc, ringId)!!.effects.first()
        val sphereFx = Scene3DEngine.objectById(doc, sphereId)!!.effects.first()
        doc = Scene3DEngine.updateEffect(doc, ringId, ringFx.id) { fx ->
            fx.copy(params = fx.params + ("radius" to 2f), keyframes = mapOf("radius" to listOf(Keyframe(0, 2f), Keyframe(1000, 10f))))
        }
        doc = Scene3DEngine.updateEffect(doc, sphereId, sphereFx.id) { fx ->
            fx.copy(params = fx.params + ("intensity" to 1f), keyframes = mapOf("intensity" to listOf(Keyframe(0, 0f), Keyframe(1000, 2f, Interpolation.EASE_IN_OUT))))
        }
        val eval = SceneEvaluator.evaluate(doc, 500L)
        val ringFxEval = eval.objects.first { it.source.id == ringId }.effects.first { it.instance.id == ringFx.id }
        val sphereFxEval = eval.objects.first { it.source.id == sphereId }.effects.first { it.instance.id == sphereFx.id }
        val radiusIndex = ringFxEval.definition.params.indexOfFirst { it.key == "radius" }
        val intensityIndex = sphereFxEval.definition.params.indexOfFirst { it.key == "intensity" }
        assertEquals(6f, ringFxEval.params[radiusIndex], 0.01f)
        assertEquals(1f, sphereFxEval.params[intensityIndex], 0.01f)
        // A third object's effect is untouched by either animation.
        val heroGlow = eval.objects.first { it.source.id == "obj-hero" }.effects.first()
        assertTrue(heroGlow.enabled)
        assertEquals(1, Scene3DEngine.objectById(doc, ringId)!!.effects.size)
    }

    @Test
    fun `parent transforms compose and camera animation evaluates`() {
        val scene = Scene3DFactory.defaultScene()
        val heroId = "obj-hero"
        val moved = Scene3DEngine.updateObject(scene, heroId) {
            it.copy(transform = it.transform.copy(posX = 0f, posY = 0f, posZ = 0f, rotX = 0f, rotY = 0f, rotZ = 0f), animation = emptyMap())
        }
        val (withGroup, groupId) = Scene3DEngine.groupObjects(moved, listOf(heroId))
        val withGroupTransform = Scene3DEngine.updateObject(withGroup, groupId!!) {
            it.copy(transform = it.transform.copy(posX = 2f, posY = 1f, posZ = -1f))
        }
        val matrices = SceneEvaluator.worldMatrices(withGroupTransform, 0)
        val world = matrices.getValue(heroId).translation()
        assertEquals(2f, world.x, 0.01f)
        assertEquals(1f, world.y, 0.01f)
        assertEquals(-1f, world.z, 0.01f)

        val cameraId = "camera-main"
        val animatedCam = Scene3DEngine.upsertKeyframe(scene, cameraId, TransformChannels.CAMERA_FOV, 0, 42f).let {
            Scene3DEngine.upsertKeyframe(it, cameraId, TransformChannels.CAMERA_FOV, 1000, 82f)
        }
        val cam0 = SceneEvaluator.cameraAt(animatedCam, cameraId, 0)!!
        val cam500 = SceneEvaluator.cameraAt(animatedCam, cameraId, 500)!!
        val cam1000 = SceneEvaluator.cameraAt(animatedCam, cameraId, 1000)!!
        assertEquals(42f, cam0.fovDeg, 0.01f)
        assertEquals(62f, cam500.fovDeg, 0.01f)
        assertEquals(82f, cam1000.fovDeg, 0.01f)
    }

    private fun matricesEqual(a: Mat4, b: Mat4): Boolean =
        (0 until 16).all { kotlin.math.abs(a.m[it] - b.m[it]) < 1e-4f }

    private fun buildMinimalGlb(): ByteArray {
        // Triangle positions + uvs + indices + tiny PNG-ish image bytes + material + node translation.
        val positions = floatArrayOf(0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f, 0f)
        val posBytes = ByteBuffer.allocate(positions.size * 4).order(ByteOrder.LITTLE_ENDIAN).also {
            positions.forEach { v -> it.putFloat(v) }
        }.array()
        val indices = intArrayOf(0, 1, 2)
        val idxBytes = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN).also {
            indices.forEach { v -> it.putInt(v) }
        }.array()
        val imageBytes = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8)
        val bin = ByteArrayOutputStream()
        bin.write(posBytes)
        while (bin.size() % 4 != 0) bin.write(0)
        val idxOffset = bin.size()
        bin.write(idxBytes)
        val imgOffset = bin.size()
        bin.write(imageBytes)
        while (bin.size() % 4 != 0) bin.write(0)
        val binBytes = bin.toByteArray()
        val b64 = Base64.getEncoder().encodeToString(byteArrayOf(1, 2, 3, 4))
        val json = """
        {
          "asset": {"version": "2.0"},
          "scene": 0,
          "scenes": [{"nodes": [0]}],
          "nodes": [{"name": "Tri", "mesh": 0, "translation": [2, 3, 4]}],
          "meshes": [{"name": "Triangle", "primitives": [{"attributes": {"POSITION": 0}, "indices": 1, "material": 0}]}],
          "accessors": [
            {"bufferView": 0, "componentType": 5126, "count": 3, "type": "VEC3"},
            {"bufferView": 1, "componentType": 5125, "count": 3, "type": "SCALAR"}
          ],
          "bufferViews": [
            {"buffer": 0, "byteOffset": 0, "byteLength": ${posBytes.size}},
            {"buffer": 0, "byteOffset": $idxOffset, "byteLength": ${idxBytes.size}},
            {"buffer": 0, "byteOffset": $imgOffset, "byteLength": ${imageBytes.size}}
          ],
          "buffers": [{"byteLength": ${binBytes.size}}],
          "materials": [{
            "name": "TestMat",
            "pbrMetallicRoughness": {
              "baseColorFactor": [0.8, 0.2, 0.1, 1.0],
              "metallicFactor": 0.5,
              "roughnessFactor": 0.4,
              "baseColorTexture": {"index": 0}
            }
          }],
          "textures": [{"source": 0}],
          "images": [{"name": "tex", "mimeType": "image/png", "bufferView": 2}]
        }
        """.trimIndent()
        val jsonBytes = json.toByteArray(Charsets.UTF_8)
        val jsonPadded = ByteArray((jsonBytes.size + 3) / 4 * 4) { i -> if (i < jsonBytes.size) jsonBytes[i] else ' '.code.toByte() }
        val total = 12 + 8 + jsonPadded.size + 8 + binBytes.size
        val out = ByteBuffer.allocate(total).order(ByteOrder.LITTLE_ENDIAN)
        out.putInt(0x46546C67)
        out.putInt(2)
        out.putInt(total)
        out.putInt(jsonPadded.size)
        out.putInt(0x4E4F534A)
        out.put(jsonPadded)
        out.putInt(binBytes.size)
        out.putInt(0x004E4942)
        out.put(binBytes)
        return out.array()
    }
}
