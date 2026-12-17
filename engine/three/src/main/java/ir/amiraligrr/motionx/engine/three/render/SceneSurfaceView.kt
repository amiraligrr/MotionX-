package ir.amiraligrr.motionx.engine.three.render

import android.content.Context
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.view.WindowManager
import ir.amiraligrr.motionx.core.model.AdaptivePreviewController
import ir.amiraligrr.motionx.core.model.DevicePerformanceTier
import ir.amiraligrr.motionx.core.model.PreviewQualityPreset
import ir.amiraligrr.motionx.core.model.PreviewQualityPresets
import ir.amiraligrr.motionx.core.model.PreviewQualitySettings
import ir.amiraligrr.motionx.core.model.PreviewRuntime
import ir.amiraligrr.motionx.core.model.PreviewRuntimeStats
import ir.amiraligrr.motionx.core.model.Scene3DDocument
import ir.amiraligrr.motionx.engine.three.math.OrbitCamera
import ir.amiraligrr.motionx.engine.three.quality.DeviceTierDetector
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

data class SceneSnapshot(
    val document: Scene3DDocument,
    val timeMs: Long,
    val orbit: OrbitCamera,
    val settings: PreviewQualitySettings,
    val options: RenderOptions,
)

/**
 * Live 3D preview surface. Runs the GLES3 renderer on a background GL thread, applies
 * the Preview Quality preset (or the Auto adaptive controller) and publishes real
 * measured FPS / resolution / memory statistics.
 */
class SceneSurfaceView(context: Context) : GLSurfaceView(context) {

    private var renderer: SurfaceRenderer? = null
    private var listener: ((PreviewRuntimeStats) -> Unit)? = null
    private val deviceTier: DevicePerformanceTier by lazy { DeviceTierDetector.detect(context) }

    init {
        setEGLContextClientVersion(3)
        setEGLConfigChooser(8, 8, 8, 8, 24, 8)
        preserveEGLContextOnPause = true
        val r = SurfaceRenderer()
        renderer = r
        setRenderer(r)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    fun setStatsListener(l: ((PreviewRuntimeStats) -> Unit)?) {
        listener = l
    }

    @Volatile
    private var snapshot: SceneSnapshot? = null

    fun updateSnapshot(value: SceneSnapshot) {
        snapshot = value
    }

    fun resetAutoQuality() {
        queueEvent { renderer?.resetAuto(System.nanoTime() / 1_000_000L) }
    }

    fun onHostResume() = onResume()
    fun onHostPause() = onPause()

    private inner class SurfaceRenderer : Renderer {
        private var glesRenderer: GlesSceneRenderer? = null
        private var surfaceWidth = 1
        private var surfaceHeight = 1
        private var adaptive: AdaptivePreviewController? = null
        private var lastAutoKey: String = ""
        private var lastFrameNs = 0L
        private var lastReportNs = 0L
        private var framesInReport = 0
        private var viewportW = 0
        private var viewportH = 0

        override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
            glesRenderer = GlesSceneRenderer(context)
            adaptive = AdaptivePreviewController(
                initialPreset = DeviceTierDetector.initialPreset(deviceTier),
                targetFps = 55f,
            )
            lastFrameNs = 0L
            lastReportNs = 0L
            framesInReport = 0
        }

        fun resetAuto(nowMs: Long) {
            adaptive?.reset(nowMs)
            lastActiveKey = ""
        }

        private var lastActiveKey = ""

        override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
            surfaceWidth = width.coerceAtLeast(1)
            surfaceHeight = height.coerceAtLeast(1)
            viewportW = surfaceWidth
            viewportH = surfaceHeight
            lastFrameNs = 0L
        }

        override fun onDrawFrame(gl: GL10?) {
            val renderer = glesRenderer ?: return
            val snap = snapshot
            if (snap == null) {
                GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
                GLES30.glViewport(0, 0, surfaceWidth, surfaceHeight)
                GLES30.glClearColor(0.04f, 0.05f, 0.08f, 1f)
                GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
                return
            }
            val nowNs = System.nanoTime()
            val settings = snap.settings.sanitized()
            val targetFps = if (settings.preset == PreviewQualityPreset.AUTO) 60 else settings.maxPreviewFps
            val minIntervalNs = 1_000_000_000L / targetFps.coerceIn(15, 120)
            if (lastFrameNs != 0L && nowNs - lastFrameNs < (minIntervalNs * 0.88).toLong()) {
                return
            }
            lastFrameNs = nowNs
            val nowMs = nowNs / 1_000_000L

            val effective: PreviewQualitySettings
            var effectivePreset: PreviewQualityPreset? = null
            var autoScale = 1f
            if (settings.preset == PreviewQualityPreset.AUTO) {
                val controller = adaptive ?: AdaptivePreviewController().also { adaptive = it }
                val decision = controller.onFrame(nowMs)
                val base = PreviewQualityPresets.settingsFor(decision.preset)
                effective = base.copy(
                    preset = PreviewQualityPreset.AUTO,
                    resolutionScale = (base.resolutionScale * decision.resolutionScale).coerceIn(0.25f, 1f),
                )
                effectivePreset = decision.preset
                autoScale = decision.resolutionScale
            } else {
                effective = settings
            }

            val key = "${effective.preset}|${effective.resolutionScale}|${effective.textureResolution}|${effective.shadowQuality}|" +
                "${effective.antiAliasing}|${effective.ambientOcclusion}|${effective.reflectionQuality}|${effective.lightingQuality}|" +
                "${effective.particleQuality}|${effective.motionBlurQuality}|${effective.effectQuality}|" +
                "${snap.options.selectedObjectId}|${snap.options.useSceneCamera}|${snap.options.showSelectionOutline}|" +
                "${snap.document.objects.size}|${snap.document.materials.size}|${snap.document.models.size}|" +
                "${if (settings.preset == PreviewQualityPreset.AUTO) effectivePreset else PreviewQualityPreset.ULTRA}"
            val frameStats = renderer.render(
                document = snap.document,
                timeMs = snap.timeMs,
                orbit = snap.orbit,
                settings = effective.copy(// preset field only affects max fps elsewhere, rendering reads explicit fields
                    maxPreviewFps = effective.maxPreviewFps,
                ),
                outputWidth = surfaceWidth,
                outputHeight = surfaceHeight,
                targetFramebuffer = 0,
                options = snap.options,
            )

            framesInReport++
            if (lastReportNs == 0L) lastReportNs = nowNs
            val elapsedNs = nowNs - lastReportNs
            if (elapsedNs >= 600_000_000L || lastActiveKey != key) {
                val fps = if (elapsedNs > 0) framesInReport * 1_000_000_000f / elapsedNs else 0f
                val frameTimeMs = if (framesInReport > 0) elapsedNs / 1_000_000f / framesInReport else 0f
                val target = if (settings.preset == PreviewQualityPreset.AUTO) 55f else settings.maxPreviewFps.toFloat()
                val status = when {
                    framesInReport <= 1 -> "warming"
                    fps >= target * 0.9f -> "smooth"
                    fps >= target * 0.65f -> "stable"
                    else -> "constrained"
                }
                val runtime = Runtime.getRuntime()
                val usedMem = runtime.totalMemory() - runtime.freeMemory()
                val stats = PreviewRuntimeStats(
                    fps = fps,
                    frameTimeMs = frameTimeMs,
                    renderWidth = frameStats.internalWidth,
                    renderHeight = frameStats.internalHeight,
                    activePreset = settings.preset,
                    effectivePreset = if (settings.preset == PreviewQualityPreset.AUTO) effectivePreset else settings.preset,
                    autoResolutionScale = if (settings.preset == PreviewQualityPreset.AUTO) autoScale else 1f,
                    status = status,
                    memoryEstimateBytes = frameStats.budget.estimationBytes,
                    memoryUsedBytes = usedMem,
                    updatedAtMs = System.currentTimeMillis(),
                )
                PreviewRuntime.publish(stats)
                post { listener?.invoke(stats) }
                framesInReport = 0
                lastReportNs = nowNs
                lastActiveKey = key
            }
        }
    }
}
