package ir.amiraligrr.motionx

import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.opengl.GLES30
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import ir.amiraligrr.motionx.core.model.Effect3DCatalog
import ir.amiraligrr.motionx.core.model.Interpolation
import ir.amiraligrr.motionx.core.model.Keyframe
import ir.amiraligrr.motionx.core.model.Light3DType
import ir.amiraligrr.motionx.core.model.Material3D
import ir.amiraligrr.motionx.core.model.Object3DType
import ir.amiraligrr.motionx.core.model.PreviewQualityPreset
import ir.amiraligrr.motionx.core.model.PreviewQualityPresets
import ir.amiraligrr.motionx.core.model.PreviewQualitySettings
import ir.amiraligrr.motionx.core.model.Primitive3D
import ir.amiraligrr.motionx.core.model.Primitive3DType
import ir.amiraligrr.motionx.core.model.Scene3DDocument
import ir.amiraligrr.motionx.core.model.Scene3DFactory
import ir.amiraligrr.motionx.core.model.Scene3DEngine
import ir.amiraligrr.motionx.core.model.SceneObject3D
import ir.amiraligrr.motionx.core.model.Transform3D
import ir.amiraligrr.motionx.core.model.TransformChannels
import ir.amiraligrr.motionx.engine.three.math.OrbitCamera
import ir.amiraligrr.motionx.engine.three.render.ExportOptions
import ir.amiraligrr.motionx.engine.three.render.GlesSceneRenderer
import ir.amiraligrr.motionx.engine.three.render.OffscreenGles
import ir.amiraligrr.motionx.engine.three.render.RenderOptions
import ir.amiraligrr.motionx.engine.three.render.SceneExporter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

@RunWith(AndroidJUnit4::class)
class ThreeStudioExportTest {

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    private fun testQuality(motionSamples: Int = 0, effectQuality: Int = 1): PreviewQualitySettings =
        PreviewQualitySettings(
            preset = PreviewQualityPreset.HIGH,
            resolutionScale = 1f,
            textureResolution = 256,
            shadowQuality = 1,
            antiAliasing = 0,
            ambientOcclusion = 0,
            reflectionQuality = 1,
            lightingQuality = 2,
            maxPreviewFps = 120,
            particleQuality = 0,
            motionBlurQuality = motionSamples,
            effectQuality = effectQuality,
        )

    private fun cubeDocument(): Scene3DDocument {
        val material = Material3D(
            id = "mat", name = "Test", baseColor = "#FF8B5CF6",
            metallic = 0.25f, roughness = 0.35f, emission = 0.2f, emissionColor = "#FF8B5CF6",
        )
        val cube = SceneObject3D(
            id = "cube", name = "Cube", type = Object3DType.PRIMITIVE,
            transform = Transform3D(posY = 1.1f),
            primitive = Primitive3D(type = Primitive3DType.CUBE, width = 1.6f, height = 1.6f, depth = 1.6f),
            materialId = material.id,
        )
        val light = Scene3DFactory.createLight(Light3DType.DIRECTIONAL, 1).let {
            it.copy(transform = Transform3D(posX = 3f, posY = 4f, posZ = 3f, rotX = -50f, rotY = 32f))
        }
        val camera = Scene3DFactory.defaultCamera("cam", "Camera").let {
            it.copy(transform = Transform3D(posX = 0f, posY = 2.2f, posZ = 6.4f, rotX = -12f, rotY = 0f), animation = emptyMap())
        }
        return Scene3DDocument(
            fps = 30,
            durationMs = 1000L,
            objects = listOf(cube, light, camera),
            materials = listOf(material),
            activeCameraId = camera.id,
            motionBlur = ir.amiraligrr.motionx.core.model.MotionBlurSettings3D(enabled = true, intensity = 1f, shutterAngle = 180f),
        )
    }

    private class TestTarget(width: Int, height: Int) {
        val gles = OffscreenGles()
        val fbo: Int
        private val rbo: Int

        init {
            gles.makePbufferCurrent()
            val f = IntArray(1); GLES30.glGenFramebuffers(1, f, 0)
            val r = IntArray(1); GLES30.glGenRenderbuffers(1, r, 0)
            GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, r[0])
            GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, GLES30.GL_RGBA8, width, height)
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, f[0])
            GLES30.glFramebufferRenderbuffer(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_RENDERBUFFER, r[0])
            fbo = f[0]; rbo = r[0]
        }

        fun readPixels(width: Int, height: Int): ByteArray {
            val buffer = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.LITTLE_ENDIAN)
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbo)
            GLES30.glPixelStorei(GLES30.GL_PACK_ALIGNMENT, 1)
            GLES30.glReadPixels(0, 0, width, height, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, buffer)
            val out = ByteArray(width * height * 4)
            buffer.position(0)
            buffer.get(out)
            return out
        }

        fun release() {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            GLES30.glDeleteFramebuffers(1, intArrayOf(fbo), 0)
            GLES30.glDeleteRenderbuffers(1, intArrayOf(rbo), 0)
            gles.release()
        }
    }

    private fun differingPixels(a: ByteArray, b: ByteArray, threshold: Int = 3): Int {
        var count = 0
        var i = 0
        while (i + 3 < a.size) {
            val dr = kotlin.math.abs((a[i].toInt() and 0xFF) - (b[i].toInt() and 0xFF))
            val dg = kotlin.math.abs((a[i + 1].toInt() and 0xFF) - (b[i + 1].toInt() and 0xFF))
            val db = kotlin.math.abs((a[i + 2].toInt() and 0xFF) - (b[i + 2].toInt() and 0xFF))
            if (maxOf(dr, dg, db) > threshold) count++
            i += 4
        }
        return count
    }

    private fun renderPixels(
        renderer: GlesSceneRenderer,
        target: TestTarget,
        doc: Scene3DDocument,
        settings: PreviewQualitySettings,
        width: Int = 160,
        height: Int = 96,
        timeMs: Long = 500L,
    ): ByteArray {
        renderer.render(
            document = doc,
            timeMs = timeMs,
            orbit = OrbitCamera(),
            settings = settings,
            outputWidth = width,
            outputHeight = height,
            targetFramebuffer = target.fbo,
            options = RenderOptions(selectedObjectId = null, showSelectionOutline = false, useSceneCamera = true, motionBlurEnabled = true),
        )
        GLES30.glFinish()
        return target.readPixels(width, height)
    }

    @Test
    fun allEffectShadersCompileAndRenderWithoutGlErrors() {
        val target = TestTarget(160, 96)
        val renderer = GlesSceneRenderer(context)
        try {
            val base = cubeDocument()
            // Baseline with no effects.
            renderPixels(renderer, target, base, testQuality(effectQuality = 0))
            while (GLES30.glGetError() != GLES30.GL_NO_ERROR) { /* drain */ }
            var compiled = 0
            for (def in Effect3DCatalog.definitions) {
                val (withEffect, effectId) = Scene3DEngine.addEffect(base, "cube", def.id)
                assertNotNull("Effect ${def.name} must instantiate", effectId)
                val doc = withEffect.copy(
                    durationMs = 1000L,
                    objects = withEffect.objects.map { obj ->
                        if (obj.id == "cube") obj.copy(
                            animation = mapOf(
                                TransformChannels.ROT_Y to listOf(Keyframe(0, 0f), Keyframe(1000, 180f, Interpolation.LINEAR)),
                            ),
                        ) else obj
                    },
                )
                val pixels = renderPixels(renderer, target, doc, testQuality(motionSamples = 1, effectQuality = 1))
                val error = GLES30.glGetError()
                assertEquals("GL error after rendering ${def.name}: $error", GLES30.GL_NO_ERROR, error)
                assertTrue("${def.name} produced no draw calls", renderer.lastDrawCalls() > 0)
                assertTrue("${def.name} produced an empty frame", pixels.count { it.toInt() != 0 } > 100)
                compiled++
            }
            assertEquals(Effect3DCatalog.definitions.size, compiled)
            assertTrue("catalog should cover at least 30 effects", compiled >= 30)
        } finally {
            renderer.release()
            target.release()
        }
    }

    @Test
    fun rotationalMotionBlurIsCurvedTemporalSamplingNotOrdinaryLinearBlur() {
        val target = TestTarget(192, 120)
        val renderer = GlesSceneRenderer(context)
        try {
            val base = cubeDocument()
            val rotating = base.copy(
                objects = base.objects.map { obj ->
                    if (obj.id == "cube") obj.copy(
                        animation = mapOf(
                            TransformChannels.ROT_Y to listOf(Keyframe(0, 0f), Keyframe(1000, 720f, Interpolation.LINEAR)),
                        ),
                    ) else obj
                },
            )
            val baseline = renderPixels(renderer, target, rotating, testQuality(motionSamples = 0), width = 192, height = 120, timeMs = 500L)
            val blurred = renderPixels(renderer, target, rotating, testQuality(motionSamples = 2), width = 192, height = 120, timeMs = 500L)
            val diff = differingPixels(baseline, blurred, 4)
            assertTrue("rotational motion blur must change rendered geometry (diff=$diff)", diff > 30)

            // Disabling rotational blur for the object must keep translation-only sampling,
            // which with no position/scale animation equals the unblurred frame.
            val rotationDisabled = rotating.copy(
                objects = rotating.objects.map { obj ->
                    if (obj.id == "cube") obj.copy(motionBlur = obj.motionBlur.copy(rotationalBlur = false, positionBlur = true, scaleBlur = true)) else obj
                },
            )
            val noRot = renderPixels(renderer, target, rotationDisabled, testQuality(motionSamples = 2), width = 192, height = 120, timeMs = 500L)
            assertEquals("rotational blur disabled should not smear rotation", 0, differingPixels(baseline, noRot, 2))

            // Position motion blur: disabling position blur removes the smear.
            val moving = base.copy(
                objects = base.objects.map { obj ->
                    if (obj.id == "cube") obj.copy(
                        animation = mapOf(
                            TransformChannels.POS_X to listOf(Keyframe(0, -1.6f), Keyframe(1000, 1.6f, Interpolation.LINEAR)),
                        ),
                    ) else obj
                },
            )
            val moveBaseline = renderPixels(renderer, target, moving, testQuality(motionSamples = 0), width = 192, height = 120, timeMs = 500L)
            val moveBlurred = renderPixels(renderer, target, moving, testQuality(motionSamples = 2), width = 192, height = 120, timeMs = 500L)
            assertTrue("position motion blur must change rendered geometry", differingPixels(moveBaseline, moveBlurred, 4) > 30)
            val posDisabled = moving.copy(
                objects = moving.objects.map { obj ->
                    if (obj.id == "cube") obj.copy(motionBlur = obj.motionBlur.copy(positionBlur = false, rotationalBlur = true, scaleBlur = true)) else obj
                },
            )
            val noPos = renderPixels(renderer, target, posDisabled, testQuality(motionSamples = 2), width = 192, height = 120, timeMs = 500L)
            assertEquals("position blur disabled should not smear translation", 0, differingPixels(moveBaseline, noPos, 2))
        } finally {
            renderer.release()
            target.release()
        }
    }

    @Test
    fun previewQualityPresetsReduceActualDrawWorkAndExportIsIndependent() {
        val target = TestTarget(160, 96)
        val renderer = GlesSceneRenderer(context)
        try {
            val doc = Scene3DFactory.defaultScene().copy(durationMs = 1000L)
            val low = renderer.render(
                doc, 500L, OrbitCamera(), PreviewQualityPresets.settingsFor(PreviewQualityPreset.ULTRA_LOW).copy(resolutionScale = 0.35f),
                320, 192, target.fbo, RenderOptions(useSceneCamera = true),
            )
            val high = renderer.render(
                doc, 500L, OrbitCamera(), PreviewQualityPresets.settingsFor(PreviewQualityPreset.HIGH),
                320, 192, target.fbo, RenderOptions(useSceneCamera = true),
            )
            assertTrue("low preview must render fewer pixels", low.internalWidth * low.internalHeight < high.internalWidth * high.internalHeight)
            assertTrue("low preview must use fewer motion blur samples", low.motionBlurSamples < high.motionBlurSamples)
            assertTrue("low preview must compute lower workload", low.budget.workloadScore < high.budget.workloadScore)
            val exportBudget = ir.amiraligrr.motionx.core.model.RenderBudgetCalculator.budget(PreviewQualityPresets.exportQuality(), 1920, 1080)
            assertEquals(1920, exportBudget.renderWidth)
            assertEquals(1080, exportBudget.renderHeight)
            assertTrue(exportBudget.motionBlurSamples >= 8)
        } finally {
            renderer.release()
            target.release()
        }
    }

    @Test
    fun finalFrameAndVideoExportProduceValidFiles() = runBlocking {
        val exporter = SceneExporter(context)
        val doc = cubeDocument().copy(durationMs = 300L, fps = 10)
        val frame = exporter.exportFrame(
            document = doc, timeMs = 150L, width = 192, height = 108, jpeg = false,
            options = ExportOptions(width = 192, height = 108),
        )
        assertTrue("PNG frame exists", frame.exists() && frame.length() > 1000)
        val decoded = BitmapFactory.decodeFile(frame.absolutePath)
        assertNotNull(decoded)
        assertEquals(192, decoded.width)
        assertEquals(108, decoded.height)
        frame.delete()

        val video = exporter.exportVideo(
            document = doc,
            options = ExportOptions(width = 160, height = 96, fps = 10, startMs = 0L, durationMs = 300L),
        )
        assertTrue("MP4 exists", video.exists() && video.length() > 1000)
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(video.absolutePath)
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            assertEquals(160, width)
            assertEquals(96, height)
            assertTrue("Video duration should be positive", (duration ?: 0L) > 0L)
        } finally {
            retriever.release()
            video.delete()
        }
    }
}
