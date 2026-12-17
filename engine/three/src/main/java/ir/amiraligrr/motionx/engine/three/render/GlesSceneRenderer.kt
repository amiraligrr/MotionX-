package ir.amiraligrr.motionx.engine.three.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.opengl.GLES30
import android.opengl.GLUtils
import android.util.Log
import ir.amiraligrr.motionx.core.model.Effect3DCatalog
import ir.amiraligrr.motionx.core.model.Light3DType
import ir.amiraligrr.motionx.core.model.Material3D
import ir.amiraligrr.motionx.core.model.ModelAsset3D
import ir.amiraligrr.motionx.core.model.Object3DType
import ir.amiraligrr.motionx.core.model.PreviewQualitySettings
import ir.amiraligrr.motionx.core.model.Primitive3D
import ir.amiraligrr.motionx.core.model.RenderBudget
import ir.amiraligrr.motionx.core.model.RenderBudgetCalculator
import ir.amiraligrr.motionx.core.model.Scene3DDocument
import ir.amiraligrr.motionx.core.model.Scene3DEngine
import ir.amiraligrr.motionx.core.model.SceneObject3D
import ir.amiraligrr.motionx.core.model.Text3D
import ir.amiraligrr.motionx.core.model.TransformChannels
import ir.amiraligrr.motionx.engine.three.effects.EffectShaders
import ir.amiraligrr.motionx.engine.three.io.ModelAssetCache
import ir.amiraligrr.motionx.engine.three.math.Mat4
import ir.amiraligrr.motionx.engine.three.math.OrbitCamera
import ir.amiraligrr.motionx.engine.three.math.Vec3
import ir.amiraligrr.motionx.engine.three.scene.EvaluatedCamera
import ir.amiraligrr.motionx.engine.three.scene.EvaluatedEffect
import ir.amiraligrr.motionx.engine.three.scene.EvaluatedLight
import ir.amiraligrr.motionx.engine.three.scene.EvaluatedObject
import ir.amiraligrr.motionx.engine.three.scene.EvaluatedScene
import ir.amiraligrr.motionx.engine.three.scene.MeshBuilder
import ir.amiraligrr.motionx.engine.three.scene.MeshData
import ir.amiraligrr.motionx.engine.three.scene.MotionSampleParams
import ir.amiraligrr.motionx.engine.three.scene.SceneEvaluator
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.ceil
import kotlin.math.max

data class RenderOptions(
    val selectedObjectId: String? = null,
    val showSelectionOutline: Boolean = true,
    /** Use the scene's active camera instead of the free orbit viewport camera. */
    val useSceneCamera: Boolean = false,
    val motionBlurEnabled: Boolean = true,
)

data class RenderFrameStats(
    val internalWidth: Int,
    val internalHeight: Int,
    val outputWidth: Int,
    val outputHeight: Int,
    val budget: RenderBudget,
    val motionBlurSamples: Int,
    val drawCalls: Int,
)

private class FboDesc(val fbo: Int, val colorTex: Int, val depthTex: Int, val depthRbo: Int, val width: Int, val height: Int)

private class GlProgram(vertexSrc: String, fragmentSrc: String) {
    val id: Int = link(vertexSrc, fragmentSrc)
    private val locations = HashMap<String, Int>()

    fun loc(name: String): Int = locations.getOrPut(name) { GLES30.glGetUniformLocation(id, name) }

    fun use() {
        GLES30.glUseProgram(id)
    }

    fun setInt(name: String, value: Int) {
        val l = loc(name); if (l >= 0) GLES30.glUniform1i(l, value)
    }

    fun setFloat(name: String, value: Float) {
        val l = loc(name); if (l >= 0) GLES30.glUniform1f(l, value)
    }

    fun setVec2(name: String, x: Float, y: Float) {
        val l = loc(name); if (l >= 0) GLES30.glUniform2f(l, x, y)
    }

    fun setVec3(name: String, x: Float, y: Float, z: Float) {
        val l = loc(name); if (l >= 0) GLES30.glUniform3f(l, x, y, z)
    }

    fun setVec3(name: String, v: Vec3) {
        setVec3(name, v.x, v.y, v.z)
    }

    fun setVec4(name: String, x: Float, y: Float, z: Float, w: Float) {
        val l = loc(name); if (l >= 0) GLES30.glUniform4f(l, x, y, z, w)
    }

    fun setMat4(name: String, m: Mat4) {
        val l = loc(name); if (l >= 0) GLES30.glUniformMatrix4fv(l, 1, false, m.m, 0)
    }

    fun setMat3(name: String, m: FloatArray) {
        val l = loc(name); if (l >= 0) GLES30.glUniformMatrix3fv(l, 1, false, m, 0)
    }

    fun setFloats(name: String, values: FloatArray) {
        val l = loc(name); if (l >= 0) GLES30.glUniform1fv(l, values.size, values, 0)
    }

    fun setInts(name: String, values: IntArray) {
        val l = loc(name); if (l >= 0) GLES30.glUniform1iv(l, values.size, values, 0)
    }

    fun setVec3Array(name: String, values: FloatArray) {
        val l = loc(name); if (l >= 0) GLES30.glUniform3fv(l, values.size / 3, values, 0)
    }

    fun setVec2Array(name: String, values: FloatArray) {
        val l = loc(name); if (l >= 0) GLES30.glUniform2fv(l, values.size / 2, values, 0)
    }

    fun bindTex(name: String, unit: Int) {
        val l = loc(name); if (l >= 0) GLES30.glUniform1i(l, unit)
    }

    fun delete() {
        GLES30.glDeleteProgram(id)
    }

    companion object {
        private fun compile(type: Int, src: String): Int {
            val shader = GLES30.glCreateShader(type)
            GLES30.glShaderSource(shader, src)
            GLES30.glCompileShader(shader)
            val status = IntArray(1)
            GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
            if (status[0] == 0) {
                val log = GLES30.glGetShaderInfoLog(shader)
                GLES30.glDeleteShader(shader)
                throw RuntimeException("Shader compile failed: $log\n${src.take(600)}")
            }
            return shader
        }

        private fun link(vertexSrc: String, fragmentSrc: String): Int {
            val vs = compile(GLES30.GL_VERTEX_SHADER, vertexSrc)
            val fs = compile(GLES30.GL_FRAGMENT_SHADER, fragmentSrc)
            val program = GLES30.glCreateProgram()
            GLES30.glAttachShader(program, vs)
            GLES30.glAttachShader(program, fs)
            GLES30.glLinkProgram(program)
            val status = IntArray(1)
            GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, status, 0)
            GLES30.glDeleteShader(vs)
            GLES30.glDeleteShader(fs)
            if (status[0] == 0) {
                val log = GLES30.glGetProgramInfoLog(program)
                GLES30.glDeleteProgram(program)
                throw RuntimeException("Program link failed: $log")
            }
            return program
        }
    }
}

private class MeshGpu(val vao: Int, val vbo: Int, val ebo: Int, val indexCount: Int)

/**
 * OpenGL ES 3.0 renderer for the 3D studio. It renders the evaluated scene into
 * offscreen targets (PBR pass, per-object effect layers, motion-blur temporal
 * accumulation, SSAO, FXAA) and presents the result to a surface or an export FBO.
 * All GPU work happens on the caller's current GL thread.
 */
class GlesSceneRenderer(private val context: Context) {

    private var initialized = false
    private lateinit var backgroundProgram: GlProgram
    private lateinit var pbrProgram: GlProgram
    private lateinit var shadowProgram: GlProgram
    private lateinit var outlineProgram: GlProgram
    private lateinit var displayProgram: GlProgram
    private lateinit var copyProgram: GlProgram
    private lateinit var ssaoProgram: GlProgram
    private lateinit var blurProgram: GlProgram
    private lateinit var thresholdProgram: GlProgram
    private lateinit var bloomCombineProgram: GlProgram
    private lateinit var particlesProgram: GlProgram
    private lateinit var gaussianProgram: GlProgram
    private val singlePassPrograms = HashMap<String, GlProgram>()

    private var fullscreenVao = 0
    private var whiteTex = 0
    private var blackTex = 0
    private var flatNormalTex = 0

    private var internalWidth = 0
    private var internalHeight = 0
    private var sceneFbo: FboDesc? = null
    private var layerFbo: FboDesc? = null
    private var accumFbo: FboDesc? = null
    private val scratchFbos = ArrayList<FboDesc>()
    private var shadowFbo: FboDesc? = null
    private var shadowSize = 0

    private var textureLimit = 1024
    private val materialTextureCache = HashMap<String, Int>()
    private val textTextureCache = HashMap<String, TextTextureInfo>()
    private val primitiveCache = HashMap<String, MeshGpu>()
    private val modelCache = HashMap<String, List<ModelMeshGpu>>()
    private var unitQuadGpu: MeshGpu? = null

    private var drawCallCount = 0
    private val defaultMaterial = Material3D(
        id = "__default", name = "Default", baseColor = "#FFB9C2D6",
        metallic = 0.05f, roughness = 0.55f,
    )

    private data class TextTextureInfo(val texId: Int, val aspect: Float)
    private data class ModelMeshGpu(val mesh: MeshGpu, val materialIndex: Int, val name: String)
    private data class ShadowInfo(
        val enabled: Boolean,
        val lightIndex: Int,
        val lightViewProj: Mat4,
        val mapSize: Int,
        val texId: Int,
    )

    // ------------------------------------------------------------------ lifecycle

    private fun ensureInitialized() {
        if (initialized) return
        backgroundProgram = GlProgram(EffectShaders.VERTEX_BACKGROUND, EffectShaders.FRAG_BACKGROUND)
        pbrProgram = GlProgram(EffectShaders.VERTEX_MESH, EffectShaders.FRAG_PBR)
        shadowProgram = GlProgram(EffectShaders.VERTEX_SHADOW, EffectShaders.FRAG_SHADOW)
        outlineProgram = GlProgram(EffectShaders.VERTEX_OUTLINE, EffectShaders.FRAG_OUTLINE)
        displayProgram = GlProgram(EffectShaders.VERTEX_FULLSCREEN, EffectShaders.FRAG_DISPLAY)
        copyProgram = GlProgram(EffectShaders.VERTEX_FULLSCREEN, EffectShaders.FRAG_COPY)
        ssaoProgram = GlProgram(EffectShaders.VERTEX_FULLSCREEN, EffectShaders.FRAG_SSAO)
        blurProgram = GlProgram(EffectShaders.VERTEX_FULLSCREEN, EffectShaders.FRAG_BLUR_SEPARABLE)
        thresholdProgram = GlProgram(EffectShaders.VERTEX_FULLSCREEN, EffectShaders.FRAG_THRESHOLD)
        bloomCombineProgram = GlProgram(EffectShaders.VERTEX_FULLSCREEN, EffectShaders.FRAG_BLOOM_COMBINE)
        particlesProgram = GlProgram(EffectShaders.VERTEX_PARTICLES, EffectShaders.FRAG_PARTICLES)
        gaussianProgram = GlProgram(EffectShaders.VERTEX_EFFECT, EffectShaders.FRAG_EFFECT_GAUSSIAN)

        val vaoIds = IntArray(1)
        GLES30.glGenVertexArrays(1, vaoIds, 0)
        fullscreenVao = vaoIds[0]
        GLES30.glBindVertexArray(fullscreenVao)
        val vboIds = IntArray(1)
        GLES30.glGenBuffers(1, vboIds, 0)
        val quad = floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)
        val fb = ByteBuffer.allocateDirect(quad.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        fb.put(quad).position(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboIds[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, quad.size * 4, fb, GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 0, 0)
        GLES30.glBindVertexArray(0)

        whiteTex = createSolidTexture(255, 255, 255, 255)
        blackTex = createSolidTexture(0, 0, 0, 255)
        flatNormalTex = createSolidTexture(128, 128, 255, 255)
        initialized = true
    }

    /** Must be called on the GL thread when the surface/context is destroyed. */
    fun release() {
        if (!initialized) return
        listOf(
            backgroundProgram, pbrProgram, shadowProgram, outlineProgram, displayProgram, copyProgram,
            ssaoProgram, blurProgram, thresholdProgram, bloomCombineProgram, particlesProgram, gaussianProgram,
        ).forEach { it.delete() }
        singlePassPrograms.values.forEach { it.delete() }
        singlePassPrograms.clear()
        deleteFbo(sceneFbo); deleteFbo(layerFbo); deleteFbo(accumFbo)
        scratchFbos.forEach { deleteFbo(it) }
        deleteFbo(shadowFbo)
        primitiveCache.values.forEach { deleteMeshGpu(it) }
        primitiveCache.clear()
        modelCache.values.flatten().forEach { deleteMeshGpu(it.mesh) }
        modelCache.clear()
        unitQuadGpu?.let { deleteMeshGpu(it) }
        unitQuadGpu = null
        materialTextureCache.values.filter { it > 0 }.forEach { deleteTexture(it) }
        materialTextureCache.clear()
        textTextureCache.values.forEach { if (it.texId > 0) deleteTexture(it.texId) }
        textTextureCache.clear()
        listOf(whiteTex, blackTex, flatNormalTex).filter { it > 0 }.forEach { deleteTexture(it) }
        if (fullscreenVao != 0) GLES30.glDeleteVertexArrays(1, intArrayOf(fullscreenVao), 0)
        initialized = false
    }

    private fun createSolidTexture(r: Int, g: Int, b: Int, a: Int): Int {
        val ids = IntArray(1)
        GLES30.glGenTextures(1, ids, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, ids[0])
        val data = byteArrayOf(r.toByte(), g.toByte(), b.toByte(), a.toByte())
        val bb = ByteBuffer.allocateDirect(4).order(ByteOrder.nativeOrder())
        bb.put(data).position(0)
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA, 1, 1, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, bb)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        return ids[0]
    }

    private fun deleteTexture(id: Int) {
        if (id <= 0) return
        GLES30.glDeleteTextures(1, intArrayOf(id), 0)
    }

    private fun deleteMeshGpu(mesh: MeshGpu) {
        if (mesh.vao != 0) GLES30.glDeleteVertexArrays(1, intArrayOf(mesh.vao), 0)
        if (mesh.vbo != 0) GLES30.glDeleteBuffers(1, intArrayOf(mesh.vbo), 0)
        if (mesh.ebo != 0) GLES30.glDeleteBuffers(1, intArrayOf(mesh.ebo), 0)
    }

    private fun deleteFbo(fbo: FboDesc?) {
        if (fbo == null) return
        GLES30.glDeleteFramebuffers(1, intArrayOf(fbo.fbo), 0)
        if (fbo.colorTex != 0) deleteTexture(fbo.colorTex)
        if (fbo.depthTex != 0) deleteTexture(fbo.depthTex)
        if (fbo.depthRbo != 0) GLES30.glDeleteRenderbuffers(1, intArrayOf(fbo.depthRbo), 0)
    }

    // ------------------------------------------------------------------ render targets

    private fun createColorTexture(width: Int, height: Int): Int {
        val ids = IntArray(1)
        GLES30.glGenTextures(1, ids, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, ids[0])
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, width, height, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        return ids[0]
    }

    private fun createColorFbo(width: Int, height: Int): FboDesc {
        val fboIds = IntArray(1)
        GLES30.glGenFramebuffers(1, fboIds, 0)
        val colorTex = createColorTexture(width, height)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboIds[0])
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, colorTex, 0)
        return FboDesc(fboIds[0], colorTex, 0, 0, width, height)
    }

    private fun createSceneFbo(width: Int, height: Int): FboDesc {
        val fboIds = IntArray(1)
        GLES30.glGenFramebuffers(1, fboIds, 0)
        val colorTex = createColorTexture(width, height)
        val depthIds = IntArray(1)
        GLES30.glGenTextures(1, depthIds, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, depthIds[0])
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D, 0, GLES30.GL_DEPTH_COMPONENT24, width, height, 0,
            GLES30.GL_DEPTH_COMPONENT, GLES30.GL_UNSIGNED_INT, null,
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboIds[0])
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, colorTex, 0)
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_TEXTURE_2D, depthIds[0], 0)
        val status = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
        if (status != GLES30.GL_FRAMEBUFFER_COMPLETE) Log.w(TAG, "Scene FBO incomplete: $status")
        return FboDesc(fboIds[0], colorTex, depthIds[0], 0, width, height)
    }

    private fun createLayerFbo(width: Int, height: Int): FboDesc {
        val fboIds = IntArray(1)
        GLES30.glGenFramebuffers(1, fboIds, 0)
        val colorTex = createColorTexture(width, height)
        val rboIds = IntArray(1)
        GLES30.glGenRenderbuffers(1, rboIds, 0)
        GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, rboIds[0])
        GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, GLES30.GL_DEPTH_COMPONENT24, width, height)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboIds[0])
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, colorTex, 0)
        GLES30.glFramebufferRenderbuffer(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_RENDERBUFFER, rboIds[0])
        return FboDesc(fboIds[0], colorTex, 0, rboIds[0], width, height)
    }

    private fun ensureShadowFbo(size: Int) {
        if (size == shadowSize) return
        deleteFbo(shadowFbo)
        shadowFbo = null
        shadowSize = size
        if (size <= 0) return
        val fboIds = IntArray(1)
        GLES30.glGenFramebuffers(1, fboIds, 0)
        val depthIds = IntArray(1)
        GLES30.glGenTextures(1, depthIds, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, depthIds[0])
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D, 0, GLES30.GL_DEPTH_COMPONENT24, size, size, 0,
            GLES30.GL_DEPTH_COMPONENT, GLES30.GL_UNSIGNED_INT, null,
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboIds[0])
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_TEXTURE_2D, depthIds[0], 0)
        GLES30.glDrawBuffers(0, intArrayOf(GLES30.GL_NONE), 0)
        val status = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
        if (status != GLES30.GL_FRAMEBUFFER_COMPLETE) Log.w(TAG, "Shadow FBO incomplete: $status")
        shadowFbo = FboDesc(fboIds[0], 0, depthIds[0], 0, size, size)
    }

    private fun ensureTargets(width: Int, height: Int, shadowMapSize: Int) {
        if (width != internalWidth || height != internalHeight) {
            deleteFbo(sceneFbo); deleteFbo(layerFbo); deleteFbo(accumFbo)
            scratchFbos.forEach { deleteFbo(it) }
            scratchFbos.clear()
            internalWidth = width
            internalHeight = height
            sceneFbo = createSceneFbo(width, height)
            layerFbo = createLayerFbo(width, height)
            accumFbo = createColorFbo(width, height)
            repeat(4) { scratchFbos += createColorFbo(width, height) }
        }
        ensureShadowFbo(shadowMapSize)
    }

    private fun setTextureLimit(limit: Int) {
        if (limit == textureLimit) return
        textureLimit = limit
        materialTextureCache.values.filter { it > 0 }.forEach { deleteTexture(it) }
        materialTextureCache.clear()
        textTextureCache.values.forEach { if (it.texId > 0) deleteTexture(it.texId) }
        textTextureCache.clear()
    }

    // ------------------------------------------------------------------ textures & text

    private fun loadMaterialTexture(path: String): Int {
        materialTextureCache[path]?.let { return it }
        val file = File(path)
        if (!file.exists()) {
            materialTextureCache[path] = 7919 // marker for missing; returns 0 below
            return 0
        }
        val tex = runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            val maxDim = max(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            var sample = 1
            while (maxDim / sample > textureLimit) sample *= 2
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val bitmap = BitmapFactory.decodeFile(path, opts) ?: return@runCatching 0
            val largest = max(bitmap.width, bitmap.height)
            val scaled = if (largest > textureLimit) {
                val s = textureLimit.toFloat() / largest
                Bitmap.createScaledBitmap(
                    bitmap, (bitmap.width * s).toInt().coerceAtLeast(1), (bitmap.height * s).toInt().coerceAtLeast(1), true,
                )
            } else bitmap
            val ids = IntArray(1)
            GLES30.glGenTextures(1, ids, 0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, ids[0])
            GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, scaled, 0)
            GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_REPEAT)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_REPEAT)
            if (scaled !== bitmap) scaled.recycle()
            bitmap.recycle()
            ids[0]
        }.getOrDefault(0)
        materialTextureCache[path] = if (tex > 0) tex else 7919
        return tex
    }

    private fun textTextureFor(obj: SceneObject3D): TextTextureInfo? {
        val text: Text3D = obj.text ?: return null
        val px = if (textureLimit >= 2048) 168f else 120f
        val key = "${obj.id}|${text.text}|${text.bold}|${text.italic}|${text.letterSpacing}|$px"
        textTextureCache[key]?.let { return it }
        val display = text.text.replace('\n', ' ').ifBlank { " " }
        return runCatching {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = px
                typeface = Typeface.create(
                    Typeface.SANS_SERIF,
                    when {
                        text.bold && text.italic -> Typeface.BOLD_ITALIC
                        text.bold -> Typeface.BOLD
                        text.italic -> Typeface.ITALIC
                        else -> Typeface.NORMAL
                    },
                )
                letterSpacing = text.letterSpacing
                textAlign = Paint.Align.LEFT
            }
            val measured = paint.measureText(display).coerceAtLeast(px * 0.4f)
            val fm = paint.fontMetrics
            val measuredHeight = (fm.descent - fm.ascent + px * 0.45f).coerceAtLeast(px)
            val maxTextureWidth = 2048f
            if (measured > maxTextureWidth - px * 0.3f) {
                paint.textSize = px * ((maxTextureWidth - px * 0.3f) / measured)
            }
            val bmpW = ceil(minOf(measured + px * 0.3f, maxTextureWidth)).toInt().coerceAtLeast(2)
            val bmpH = ceil(measuredHeight).toInt().coerceAtLeast(2).coerceAtMost(1024)
            val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val scaledFm = paint.fontMetrics
            canvas.drawText(display, px * 0.15f, px * 0.15f - scaledFm.ascent, paint)
            val ids = IntArray(1)
            GLES30.glGenTextures(1, ids, 0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, ids[0])
            GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bitmap, 0)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
            bitmap.recycle()
            TextTextureInfo(ids[0], measured / measuredHeight).also { textTextureCache[key] = it }
        }.getOrNull()
    }

    // ------------------------------------------------------------------ geometry upload / cache

    private fun uploadMesh(mesh: MeshData): MeshGpu {
        val vaoIds = IntArray(1)
        GLES30.glGenVertexArrays(1, vaoIds, 0)
        GLES30.glBindVertexArray(vaoIds[0])
        val data = mesh.interleaved()
        val vboIds = IntArray(1)
        GLES30.glGenBuffers(1, vboIds, 0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboIds[0])
        val fb = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        fb.put(data).position(0)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, data.size * 4, fb, GLES30.GL_STATIC_DRAW)
        val eboIds = IntArray(1)
        GLES30.glGenBuffers(1, eboIds, 0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, eboIds[0])
        val ib = ByteBuffer.allocateDirect(mesh.indices.size * 4).order(ByteOrder.nativeOrder()).asIntBuffer()
        ib.put(mesh.indices).position(0)
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, mesh.indices.size * 4, ib, GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 32, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, 32, 12)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, 32, 24)
        GLES30.glBindVertexArray(0)
        return MeshGpu(vaoIds[0], vboIds[0], eboIds[0], mesh.indices.size)
    }

    private fun primitiveKey(p: Primitive3D): String =
        "${p.type}:${p.width}:${p.height}:${p.depth}:${p.radius}:${p.tubeRadius}:${p.segments}:${p.rings}:${p.sides}:${p.subdivision}:${p.customExponent}"

    private fun primitiveMeshGpu(p: Primitive3D): MeshGpu {
        val key = primitiveKey(p)
        primitiveCache[key]?.let { return it }
        if (primitiveCache.size > 48) {
            primitiveCache.values.forEach { deleteMeshGpu(it) }
            primitiveCache.clear()
        }
        val gpu = uploadMesh(MeshBuilder.build(p))
        primitiveCache[key] = gpu
        return gpu
    }

    private fun unitQuad(): MeshGpu {
        unitQuadGpu?.let { return it }
        val gpu = uploadMesh(MeshBuilder.textQuad(1f, 1f))
        unitQuadGpu = gpu
        return gpu
    }

    private fun modelMeshes(model: ModelAsset3D): List<ModelMeshGpu> {
        val key = "${model.id}:${model.uri}"
        modelCache[key]?.let { return it }
        val cached = ModelAssetCache.get(model.id) ?: return emptyList()
        if (modelCache.size > 12) {
            modelCache.values.flatten().forEach { deleteMeshGpu(it.mesh) }
            modelCache.clear()
        }
        val list = cached.parsed.subMeshes.map { sub ->
            ModelMeshGpu(uploadMesh(sub.mesh), sub.materialIndex, sub.name)
        }
        modelCache[key] = list
        return list
    }

    // ------------------------------------------------------------------ main render entry

    fun render(
        document: Scene3DDocument,
        timeMs: Long,
        orbit: OrbitCamera,
        settings: PreviewQualitySettings,
        outputWidth: Int,
        outputHeight: Int,
        targetFramebuffer: Int = 0,
        options: RenderOptions = RenderOptions(),
    ): RenderFrameStats {
        ensureInitialized()
        val budget = RenderBudgetCalculator.budget(settings, outputWidth, outputHeight, document.shadowSoftness)
        var width = budget.renderWidth.coerceIn(32, 4096)
        var height = budget.renderHeight.coerceIn(32, 4096)
        // Keep aspect if clamped.
        if (width != budget.renderWidth || height != budget.renderHeight) {
            val ratio = minOf(width.toFloat() / budget.renderWidth, height.toFloat() / budget.renderHeight)
            width = (budget.renderWidth * ratio).toInt().coerceAtLeast(32)
            height = (budget.renderHeight * ratio).toInt().coerceAtLeast(32)
        }
        setTextureLimit(budget.textureLimit)
        ensureTargets(width, height, budget.shadowMapSize)
        drawCallCount = 0
        qualityScale = (budget.effectSampleLimit / 14f).coerceIn(0.35f, 2f)

        val hasTransformMotion = sceneHasTransformAnimation(document)
        val motionSamples = if (
            options.motionBlurEnabled && document.motionBlur.enabled && hasTransformMotion && budget.motionBlurSamples > 1
        ) budget.motionBlurSamples else 1
        val shutterMs = SceneEvaluator.shutterDurationMs(document)
        val offsets = SceneEvaluator.sampleOffsets(motionSamples)

        val sceneFbo = sceneFbo!!
        val accumFbo = accumFbo!!
        GLES30.glDisable(GLES30.GL_SCISSOR_TEST)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glDisable(GLES30.GL_BLEND)

        var lastEvaluatedForDepth: EvaluatedScene? = null
        var lastEvent: EvaluatedScene? = null
        var lastCamera: EvaluatedCamera? = null

        for (sampleIndex in 0 until motionSamples) {
            val motionParams = if (motionSamples > 1) {
                MotionSampleParams(offsets[sampleIndex], shutterMs, document.motionBlur.intensity.coerceIn(0f, 3f))
            } else null
            val evaluatedAt = SceneEvaluator.evaluate(document, timeMs, motionParams)
            // Camera is evaluated at base time plus full shutter for smooth camera motion blur.
            val cameraEvaluated = if (options.useSceneCamera) {
                val camId = document.activeCameraId
                if (cameraEvaluatedTimeNeeded(motionParams)) {
                    val camObj = document.objects.firstOrNull { it.id == camId && it.type == Object3DType.CAMERA }
                        ?: document.objects.firstOrNull { it.type == Object3DType.CAMERA }
                    if (camObj != null) {
                        val dt = if (motionParams != null && camObj.motionBlur.enabled) {
                            motionParams.offsetFraction * motionParams.shutterMs * motionParams.globalIntensity * camObj.motionBlur.intensity
                        } else 0f
                        SceneEvaluator.cameraAt(document, camObj.id, (timeMs + dt).toLong())
                    } else null
                } else {
                    evaluatedAt.activeCamera
                }
            } else evaluatedAt.activeCamera
            lastEvent = evaluatedAt
            lastCamera = cameraEvaluated

            val aspect = width.toFloat() / height.toFloat()
            val viewProj: Mat4
            val near: Float
            val far: Float
            val camPos: Vec3
            if (options.useSceneCamera && cameraEvaluated != null) {
                viewProj = cameraEvaluated.projectionMatrix(aspect) * cameraEvaluated.view
                camPos = cameraEvaluated.eye
                near = cameraEvaluated.camera.nearPlane
                far = cameraEvaluated.camera.farPlane
            } else {
                viewProj = orbit.projectionMatrix(aspect) * orbit.viewMatrix()
                camPos = orbit.eyePosition()
                near = if (orbit.orthographic) 0.1f else 0.05f
                far = 300f
            }

            renderSceneSample(
                evaluated = evaluatedAt,
                viewProj = viewProj,
                cameraPos = camPos,
                aspect = aspect,
                sceneFbo = sceneFbo,
                layerFbo = layerFbo!!,
                budget = budget,
                document = document,
                selectedId = options.selectedObjectId,
                showOutline = options.showSelectionOutline,
                premultiplyOutlineLayer = false,
            )

            if (motionSamples > 1) {
                // Accumulate each shutter sample with weight 1/N into accumFbo.
                GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, accumFbo.fbo)
                GLES30.glViewport(0, 0, width, height)
                GLES30.glDisable(GLES30.GL_DEPTH_TEST)
                GLES30.glDisable(GLES30.GL_BLEND)
                if (sampleIndex == 0) {
                    GLES30.glClearColor(0f, 0f, 0f, 0f)
                    GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
                }
                GLES30.glEnable(GLES30.GL_BLEND)
                GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE)
                copyProgram.use()
                GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sceneFbo.colorTex)
                copyProgram.bindTex("uTex", 0)
                copyProgram.setFloat("uWeight", 1f / motionSamples)
                copyProgram.setInt("uAdditive", 1)
                drawFullscreen()
                GLES30.glDisable(GLES30.GL_BLEND)
            }
            lastEvaluatedForDepth = evaluatedAt
        }

        var currentTex = if (motionSamples > 1) accumFbo.colorTex else sceneFbo.colorTex

        // Screen-space ambient occlusion (real depth-based pass, quality driven).
        if (budget.aoSamples > 0) {
            val aoTarget = scratchFbos[0]
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, aoTarget.fbo)
            GLES30.glViewport(0, 0, width, height)
            GLES30.glDisable(GLES30.GL_DEPTH_TEST)
            GLES30.glDisable(GLES30.GL_BLEND)
            ssaoProgram.use()
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, currentTex)
            ssaoProgram.bindTex("uTex", 0)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sceneFbo.depthTex)
            ssaoProgram.bindTex("uDepthTex", 1)
            ssaoProgram.setVec2("uTexel", 1f / width, 1f / height)
            ssaoProgram.setInt("uSamples", budget.aoSamples)
            ssaoProgram.setFloat("uNear", if (options.useSceneCamera && lastCamera != null) lastCamera.camera.nearPlane else 0.05f)
            ssaoProgram.setFloat("uFar", if (options.useSceneCamera && lastCamera != null) lastCamera.camera.farPlane else 300f)
            ssaoProgram.setFloat("uStrength", 0.55f)
            drawFullscreen()
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            currentTex = aoTarget.colorTex
        }

        // Final presentation pass into the requested output target (screen, encoder or readback FBO).
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, targetFramebuffer)
        GLES30.glViewport(0, 0, outputWidth.coerceAtLeast(1), outputHeight.coerceAtLeast(1))
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        displayProgram.use()
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, currentTex)
        displayProgram.bindTex("uTex", 0)
        displayProgram.setVec2("uTexel", 1f / width, 1f / height)
        displayProgram.setInt("uFxaa", if (budget.fxaa) 1 else 0)
        displayProgram.setInt("uDisplayAlpha", 0)
        drawFullscreen()
        GLES30.glBindVertexArray(0)
        GLES30.glUseProgram(0)

        return RenderFrameStats(
            internalWidth = width,
            internalHeight = height,
            outputWidth = outputWidth,
            outputHeight = outputHeight,
            budget = budget,
            motionBlurSamples = motionSamples,
            drawCalls = drawCallCount,
        )
    }

    private fun cameraEvaluatedTimeNeeded(motion: MotionSampleParams?): Boolean = motion != null

    private fun sceneHasTransformAnimation(document: Scene3DDocument): Boolean {
        return document.objects.any { obj ->
            obj.motionBlur.enabled && obj.animation.isNotEmpty() &&
                (obj.type == Object3DType.CAMERA || obj.type == Object3DType.GROUP || obj.type == Object3DType.EMPTY ||
                    obj.type == Object3DType.PRIMITIVE || obj.type == Object3DType.TEXT || obj.type == Object3DType.MODEL)
        }
    }

    private fun drawFullscreen() {
        GLES30.glBindVertexArray(fullscreenVao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
        GLES30.glBindVertexArray(0)
    }

    // ------------------------------------------------------------------ scene sample

    private fun renderSceneSample(
        evaluated: EvaluatedScene,
        viewProj: Mat4,
        cameraPos: Vec3,
        aspect: Float,
        sceneFbo: FboDesc,
        layerFbo: FboDesc,
        budget: RenderBudget,
        document: Scene3DDocument,
        selectedId: String?,
        showOutline: Boolean,
        premultiplyOutlineLayer: Boolean,
    ) {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, sceneFbo.fbo)
        GLES30.glViewport(0, 0, sceneFbo.width, sceneFbo.height)
        GLES30.glDisable(GLES30.GL_SCISSOR_TEST)
        GLES30.glColorMask(true, true, true, true)
        GLES30.glDepthMask(true)
        GLES30.glClearColor(0f, 0f, 0f, 1f)
        GLES30.glClearDepthf(1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        lastModels = evaluated.document.models.associateBy { it.id }

        // 1. Sky / floor grid.
        drawBackground(evaluated, viewProj, cameraPos)

        // 2. Shadow map (rendered into its own depth-only FBO, then restore scene target).
        val shadow = renderShadowMap(evaluated, document, budget)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, sceneFbo.fbo)
        GLES30.glViewport(0, 0, sceneFbo.width, sceneFbo.height)
        GLES30.glDepthMask(true)

        // 3. Selection outline for RGB pass happens in the same depth pass as the object.
        val renderables = evaluated.objects.filter { it.source.visible && isRenderable(it.source) }
        val layerObjects = renderables.filter { obj -> obj.hasAnimatedEffects && obj.effects.any { fx -> fx.enabled } }
        val layerIds = layerObjects.map { it.source.id }.toSet()
        val plainObjects = renderables.filter { it.source.id !in layerIds }

        val outlineSelected = if (showOutline && selectedId != null) plainObjects.firstOrNull { it.source.id == selectedId } else null

        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)

        if (outlineSelected != null) {
            GLES30.glDisable(GLES30.GL_BLEND)
            drawOutlineObject(outlineSelected, viewProj)
        }

        // 4. Plain objects with full PBR.
        beginPbrPass(evaluated, viewProj, cameraPos, shadow, budget, premultiply = 0, near = 0.05f, far = 300f)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFuncSeparate(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA, GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthMask(true)
        plainObjects.forEach { obj ->
            drawObjectPbr(obj, evaluated, budget)
        }

        // 5. Effect layers: render object isolated, run its ordered effect stack, composite.
        layerObjects.forEach { obj ->
            renderEffectLayer(obj, evaluated, viewProj, cameraPos, shadow, budget, selectedId, showOutline)
        }

        // 6. Particle quality pass (draws into scene color additively, depth tested).
        if (budget.particleCount > 7) {
            drawParticles(evaluated, viewProj, budget)
        }

        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthMask(false)
    }

    private fun isRenderable(obj: SceneObject3D): Boolean = when (obj.type) {
        Object3DType.PRIMITIVE -> obj.primitive != null
        Object3DType.TEXT -> obj.text != null
        Object3DType.MODEL -> obj.modelId != null
        else -> false
    }

    // ------------------------------------------------------------------ background & particles

    private fun drawBackground(evaluated: EvaluatedScene, viewProj: Mat4, cameraPos: Vec3) {
        val inv = viewProj.invert() ?: return
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthMask(false)
        GLES30.glDisable(GLES30.GL_BLEND)
        backgroundProgram.use()
        backgroundProgram.setMat4("uInvViewProj", inv)
        backgroundProgram.setVec3("uCameraPos", cameraPos)
        val bg = evaluated.background
        backgroundProgram.setVec3("uTopColor", SceneEvaluator.parseColor(bg.topColor))
        backgroundProgram.setVec3("uBottomColor", SceneEvaluator.parseColor(bg.bottomColor))
        backgroundProgram.setVec3("uFloorColor", SceneEvaluator.parseColor(bg.floorColor))
        backgroundProgram.setInt("uShowGrid", if (bg.showGrid) 1 else 0)
        backgroundProgram.setInt("uShowFloor", if (bg.showFloor) 1 else 0)
        backgroundProgram.setInt("uShowAxes", if (bg.showAxes) 1 else 0)
        drawFullscreen()
    }

    private fun drawParticles(evaluated: EvaluatedScene, viewProj: Mat4, budget: RenderBudget) {
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthMask(false)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFuncSeparate(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE, GLES30.GL_ZERO, GLES30.GL_ONE)
        particlesProgram.use()
        particlesProgram.setMat4("uViewProj", viewProj)
        particlesProgram.setFloat("uTime", (evaluated.timeMs % 100000L).toFloat() / 1000f)
        particlesProgram.setInt("uCount", budget.particleCount)
        particlesProgram.setVec3("uColorA", 0.62f, 0.46f, 1.0f)
        particlesProgram.setVec3("uColorB", 0.2f, 0.85f, 1.0f)
        // Bind particle program's own FRAG_PARTICLES fragment uniforms are set on same program id.
        GLES30.glBindVertexArray(fullscreenVao)
        GLES30.glDrawArrays(GLES30.GL_POINTS, 0, budget.particleCount)
        GLES30.glBindVertexArray(0)
        drawCallCount++
    }

    // ------------------------------------------------------------------ shadow map

    private fun renderShadowMap(evaluated: EvaluatedScene, document: Scene3DDocument, budget: RenderBudget): ShadowInfo {
        val disabled = ShadowInfo(false, -1, Mat4.identity(), 0, 0)
        if (budget.shadowMapSize <= 126) return disabled
        if (budget.lightingLevel <= 1) return disabled
        val shadowLightIndex = evaluated.lights.indexOfFirst { it.castShadow && (it.type == Light3DType.DIRECTIONAL || it.type == Light3DType.SPOT) }
        if (shadowLightIndex < 0) return disabled
        val light = evaluated.lights[shadowLightIndex]
        val extent = computeSceneExtent(evaluated)
        val lightViewProj = if (light.type == Light3DType.DIRECTIONAL) {
            val center = Vec3(0f, 0.8f, 0f)
            val eye = center - light.direction * (extent * 2.2f + 8f)
            val up = if (abs(light.direction.y) > 0.95f) Vec3(0f, 0f, 1f) else Vec3(0f, 1f, 0f)
            Mat4.orthographic(-extent, extent, -extent, extent, 0.1f, extent * 4.4f + 22f) *
                Mat4.lookAt(eye, center, up)
        } else {
            val outerDeg = Math.toDegrees(acos(light.outerCos.coerceIn(-0.99f, 0.99f).toDouble()) * 2.0).toFloat()
            val fov = (outerDeg + 8f).coerceIn(12f, 140f)
            val up = if (abs(light.direction.y) > 0.95f) Vec3(0f, 0f, 1f) else Vec3(0f, 1f, 0f)
            Mat4.perspective(fov, 1f, 0.15f, light.range * 2.2f + 4f) *
                Mat4.lookAt(light.position, light.position + light.direction, up)
        }
        val fbo = shadowFbo ?: return disabled
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbo.fbo)
        GLES30.glViewport(0, 0, fbo.width, fbo.height)
        GLES30.glDepthMask(true)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glClearDepthf(1f)
        GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
        shadowProgram.use()
        shadowProgram.setMat4("uLightViewProj", lightViewProj)
        evaluated.objects.forEach { obj ->
            if (!obj.source.visible || !isRenderable(obj.source)) return@forEach
            drawShadowObject(obj, shadowProgram)
        }
        return ShadowInfo(true, shadowLightIndex, lightViewProj, fbo.width, fbo.depthTex)
    }

    private fun computeSceneExtent(evaluated: EvaluatedScene): Float {
        var extent = 5.5f
        evaluated.objects.forEach { obj ->
            if (!obj.source.visible || !isRenderable(obj.source)) return@forEach
            val pos = obj.world.translation()
            val radius = SceneEvaluator.localPickRadius(obj.source) * SceneEvaluator.maxScale(obj.world)
            val dist = max(abs(pos.x), max(abs(pos.z), abs(pos.y))) + radius
            if (dist > extent) extent = dist
        }
        return extent.coerceIn(4f, 28f)
    }

    private fun drawShadowObject(obj: EvaluatedObject, program: GlProgram) {
        val world = obj.world
        when (obj.source.type) {
            Object3DType.PRIMITIVE -> {
                val prim = obj.source.primitive ?: return
                val mesh = primitiveMeshGpu(prim)
                program.setMat4("uModel", world)
                drawMeshGpu(mesh)
            }
            Object3DType.MODEL -> {
                val asset = currentModelAsset(obj)
                if (asset != null) {
                    modelMeshes(asset).forEach { sub ->
                        program.setMat4("uModel", world)
                        drawMeshGpu(sub.mesh)
                    }
                }
            }
            else -> Unit
        }
    }

    private fun currentModelAsset(obj: EvaluatedObject): ModelAsset3D? =
        obj.source.modelId?.let { id -> lastModels[id] }

    private var lastModels: Map<String, ModelAsset3D> = emptyMap()

    private fun drawMeshGpu(mesh: MeshGpu) {
        if (mesh.indexCount <= 0) return
        GLES30.glBindVertexArray(mesh.vao)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, mesh.indexCount, GLES30.GL_UNSIGNED_INT, 0)
        GLES30.glBindVertexArray(0)
        drawCallCount++
    }

    // ------------------------------------------------------------------ outline

    private fun drawOutlineObject(obj: EvaluatedObject, viewProj: Mat4) {
        if (obj.source.type == Object3DType.TEXT) return
        outlineProgram.use()
        outlineProgram.setMat4("uViewProj", viewProj)
        outlineProgram.setVec4("uOutlineColor", 0.22f, 0.9f, 1f, 1f)
        val expandWorld = 0.055f
        val localExpand = expandWorld / SceneEvaluator.maxScale(obj.world)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_FRONT)
        when (obj.source.type) {
            Object3DType.PRIMITIVE -> {
                val prim = obj.source.primitive ?: return
                val mesh = primitiveMeshGpu(prim)
                outlineProgram.setMat4("uModel", obj.world)
                outlineProgram.setFloat("uExpand", localExpand)
                drawMeshGpu(mesh)
            }
            Object3DType.MODEL -> {
                val asset = currentModelAsset(obj) ?: return
                outlineProgram.setMat4("uModel", obj.world)
                outlineProgram.setFloat("uExpand", localExpand)
                modelMeshes(asset).forEach { sub -> drawMeshGpu(sub.mesh) }
            }
            else -> Unit
        }
        GLES30.glDisable(GLES30.GL_CULL_FACE)
    }

    // ------------------------------------------------------------------ PBR pass

    private fun beginPbrPass(
        evaluated: EvaluatedScene,
        viewProj: Mat4,
        cameraPos: Vec3,
        shadow: ShadowInfo,
        budget: RenderBudget,
        premultiply: Int,
        near: Float,
        far: Float,
    ) {
        lastModels = evaluated.document.models.associateBy { it.id }
        pbrProgram.use()
        pbrProgram.setMat4("uViewProj", viewProj)
        pbrProgram.setVec3("uCameraPos", cameraPos)
        pbrProgram.bindTex("uBaseTex", 0)
        pbrProgram.bindTex("uNormalTex", 1)
        pbrProgram.bindTex("uRoughTex", 2)
        pbrProgram.bindTex("uMetalTex", 3)
        pbrProgram.bindTex("uEmissionTex", 4)
        pbrProgram.bindTex("uShadowMap", 5)
        val env = evaluated.environment
        pbrProgram.setVec3("uAmbientSky", SceneEvaluator.parseColor(env.ambientSkyColor))
        pbrProgram.setVec3("uAmbientGround", SceneEvaluator.parseColor(env.ambientGroundColor))
        pbrProgram.setFloat("uAmbientIntensity", env.ambientIntensity)
        pbrProgram.setFloat("uExposure", env.exposure.coerceIn(0.1f, 4f))
        pbrProgram.setFloat("uReflectionIntensity", env.reflectionIntensity)
        pbrProgram.setInt("uLightingLevel", budget.lightingLevel)
        pbrProgram.setInt("uReflectionLevel", budget.reflectionLevel)
        pbrProgram.setFloat("uFogDensity", env.fogDensity.coerceAtLeast(0f))
        pbrProgram.setVec3("uFogColor", SceneEvaluator.parseColor(env.fogColor))
        pbrProgram.setFloat("uPremultiply", premultiply.toFloat())

        // Lights.
        val lightCount = evaluated.lights.size.coerceAtMost(8)
        pbrProgram.setInt("uLightCount", lightCount)
        val types = IntArray(8)
        val pos = FloatArray(24)
        val dir = FloatArray(24)
        val color = FloatArray(24)
        val range = FloatArray(8)
        val cone = FloatArray(16)
        for (i in 0 until lightCount) {
            val l = evaluated.lights[i]
            types[i] = when (l.type) {
                Light3DType.DIRECTIONAL -> 0
                Light3DType.POINT -> 1
                Light3DType.SPOT -> 2
                Light3DType.AREA -> 3
            }
            pos[i * 3] = l.position.x; pos[i * 3 + 1] = l.position.y; pos[i * 3 + 2] = l.position.z
            dir[i * 3] = l.direction.x; dir[i * 3 + 1] = l.direction.y; dir[i * 3 + 2] = l.direction.z
            val intensity = l.intensity * (if (l.type == Light3DType.AREA) 1.25f else 1f)
            color[i * 3] = l.color.x * intensity; color[i * 3 + 1] = l.color.y * intensity; color[i * 3 + 2] = l.color.z * intensity
            range[i] = l.range
            cone[i * 2] = l.innerCos; cone[i * 2 + 1] = l.outerCos
        }
        pbrProgram.setInts("uLightType", types)
        pbrProgram.setVec3Array("uLightPos", pos)
        pbrProgram.setVec3Array("uLightDir", dir)
        pbrProgram.setVec3Array("uLightColor", color)
        pbrProgram.setFloats("uLightRange", range)
        pbrProgram.setVec2Array("uLightCone", cone)

        // Shadows.
        pbrProgram.setInt("uShadowEnabled", if (shadow.enabled) 1 else 0)
        pbrProgram.setInt("uShadowLightIndex", shadow.lightIndex)
        pbrProgram.setMat4("uLightViewProj", shadow.lightViewProj)
        pbrProgram.setFloat("uShadowTexel", if (shadow.mapSize > 0) 1f / shadow.mapSize else 1f)
        pbrProgram.setInt("uPcfRadius", budget.shadowPcfRadius)
        pbrProgram.setFloat("uShadowSoftness", budget.shadowSoftness)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE5)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, if (shadow.enabled && shadow.texId > 0) shadow.texId else whiteTex)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
    }

    private fun bindTexUnit(unit: Int, texId: Int, fallback: Int) {
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0 + unit)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, if (texId > 0) texId else fallback)
    }

    private fun drawObjectPbr(obj: EvaluatedObject, evaluated: EvaluatedScene, budget: RenderBudget) {
        when (obj.source.type) {
            Object3DType.PRIMITIVE -> {
                val prim = obj.source.primitive ?: return
                val gpu = primitiveMeshGpu(prim)
                drawPbrMesh(gpu, obj.world, obj.material ?: defaultMaterial, evaluated, budget, unlit = false, textTexOverride = 0)
            }
            Object3DType.TEXT -> {
                val info = textTextureFor(obj.source) ?: return
                val text = obj.source.text ?: return
                val sizeAnim = Scene3DEngine.channelAt(obj.source, TransformChannels.TEXT_SIZE, evaluated.timeMs, text.size)
                val height = sizeAnim.coerceIn(0.05f, 20f)
                val width = height * info.aspect
                val model = obj.world * Mat4.scale(width, height, 1f)
                drawPbrMesh(unitQuad(), model, obj.material ?: defaultMaterial, evaluated, budget, unlit = true, textTexOverride = info.texId)
            }
            Object3DType.MODEL -> {
                val asset = currentModelAsset(obj) ?: return
                modelMeshes(asset).forEach { sub ->
                    val mat = asset.materialIds.getOrNull(sub.materialIndex)?.let { evaluated.materials[it] }
                        ?: obj.material ?: defaultMaterial
                    drawPbrMesh(sub.mesh, obj.world, mat, evaluated, budget, unlit = false, textTexOverride = 0)
                }
            }
            else -> Unit
        }
    }

    private fun drawPbrMesh(
        mesh: MeshGpu,
        modelMatrix: Mat4,
        material: Material3D,
        evaluated: EvaluatedScene,
        budget: RenderBudget,
        unlit: Boolean,
        textTexOverride: Int,
    ) {
        pbrProgram.setMat4("uModel", modelMatrix)
        pbrProgram.setMat3("uNormalMat", modelMatrix.normalMatrix3())
        val argb = SceneEvaluator.parseArgb(material.baseColor)
        val r = ((argb shr 16) and 0xFF) / 255f
        val g = ((argb shr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        val a = ((argb ushr 24) and 0xFF) / 255f
        pbrProgram.setVec4("uBaseColor", r, g, b, a)
        pbrProgram.setFloat("uOpacity", material.opacity.coerceIn(0f, 1f))
        pbrProgram.setFloat("uMetallic", material.metallic.coerceIn(0f, 1f))
        pbrProgram.setFloat("uRoughness", material.roughness.coerceIn(0.02f, 1f))
        pbrProgram.setFloat("uEmission", material.emission.coerceAtLeast(0f))
        pbrProgram.setVec3("uEmissionColor", SceneEvaluator.parseColor(material.emissionColor))
        pbrProgram.setInt("uUnlit", if (unlit) 1 else 0)

        val baseTex = if (textTexOverride > 0) textTexOverride else material.baseColorMapUri?.let { loadMaterialTexture(it) } ?: 0
        val normalTex = material.normalMapUri?.let { loadMaterialTexture(it) } ?: 0
        val roughTex = material.roughnessMapUri?.let { loadMaterialTexture(it) } ?: 0
        val metalTex = material.metallicMapUri?.let { loadMaterialTexture(it) } ?: 0
        val emisTex = material.emissiveMapUri?.let { loadMaterialTexture(it) } ?: 0

        bindTexUnit(0, baseTex, whiteTex)
        bindTexUnit(1, normalTex, flatNormalTex)
        bindTexUnit(2, roughTex, whiteTex)
        bindTexUnit(3, metalTex, whiteTex)
        bindTexUnit(4, emisTex, blackTex)
        pbrProgram.setInt("uHasBaseTex", if (baseTex > 0) 1 else 0)
        pbrProgram.setInt("uHasNormalTex", if (normalTex > 0) 1 else 0)
        pbrProgram.setInt("uHasRoughTex", if (roughTex > 0) 1 else 0)
        pbrProgram.setInt("uHasMetalTex", if (metalTex > 0) 1 else 0)
        pbrProgram.setInt("uHasEmissionTex", if (emisTex > 0) 1 else 0)
        drawMeshGpu(mesh)
    }

    // ------------------------------------------------------------------ effect layers

    private fun renderEffectLayer(
        obj: EvaluatedObject,
        evaluated: EvaluatedScene,
        viewProj: Mat4,
        cameraPos: Vec3,
        shadow: ShadowInfo,
        budget: RenderBudget,
        selectedId: String?,
        showOutline: Boolean,
    ) {
        val layer = layerFbo!!
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, layer.fbo)
        GLES30.glViewport(0, 0, layer.width, layer.height)
        GLES30.glColorMask(true, true, true, true)
        GLES30.glDepthMask(true)
        GLES30.glClearColor(0f, 0f, 0f, 0f)
        GLES30.glClearDepthf(1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        if (showOutline && selectedId == obj.source.id) {
            drawOutlineObject(obj, viewProj)
        }
        beginPbrPass(evaluated, viewProj, cameraPos, shadow, budget, premultiply = 1, near = 0.05f, far = 300f)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        drawObjectPbr(obj, evaluated, budget)
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthMask(false)

        val width = layer.width
        val height = layer.height
        var currentTex = layer.colorTex
        var currentOwner = -1 // -1 = layer texture, 0..3 = scratch fbo

        fun alloc(exclude: Set<Int>): Int {
            for (i in scratchFbos.indices) {
                if (i != currentOwner && i !in exclude) return i
            }
            return 0
        }

        val px = height / 1080f
        val fxList = obj.effects.filter { it.enabled && Effect3DCatalog.definition(it.instance.typeId) != null }
        for (fx in fxList) {
            val typeId = fx.instance.typeId
            when {
                typeId == "mx3d.gaussianBlur" -> {
                    val mid = alloc(emptySet())
                    val out = alloc(setOf(mid))
                    renderEffectPass(gaussianProgram, currentTex, scratchFbos[mid], width, height, px, fx, extra = { p ->
                        p.setVec2("uPassDir", 1f, 0f)
                    })
                    renderEffectPass(gaussianProgram, scratchFbos[mid].colorTex, scratchFbos[out], width, height, px, fx, extra = { p ->
                        p.setVec2("uPassDir", 0f, 1f)
                    })
                    currentOwner = out
                    currentTex = scratchFbos[out].colorTex
                }
                typeId == "mx3d.bloom" || typeId == "mx3d.glow" -> {
                    val tmp = alloc(emptySet())
                    val tmp2 = alloc(setOf(tmp))
                    val out = alloc(setOf(tmp, tmp2))
                    // Bright pass at half resolution representation via 4-tap threshold shader.
                    GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, scratchFbos[tmp].fbo)
                    GLES30.glViewport(0, 0, width, height)
                    GLES30.glDisable(GLES30.GL_BLEND)
                    GLES30.glDisable(GLES30.GL_DEPTH_TEST)
                    thresholdProgram.use()
                    GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
                    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, currentTex)
                    thresholdProgram.bindTex("uTex", 0)
                    thresholdProgram.setVec2("uTexel", 1f / width, 1f / height)
                    thresholdProgram.setFloat("uThreshold", fx.params.getOrElse(1) { 0.5f }.coerceIn(0f, 1f))
                    drawFullscreen()

                    val radius = fx.params.getOrElse(2) { 5f } * (0.5f + fx.params.getOrElse(3) { 0.5f })
                    val iterations = if (budget.effectSampleLimit >= 18) 3 else 2
                    var blurSrc = scratchFbos[tmp].colorTex
                    var blurSrcOwner = tmp
                    for (it in 0 until iterations) {
                        val dst1 = if (blurSrcOwner == tmp) tmp2 else tmp
                        val dst2 = if (dst1 == tmp2) tmp else tmp2
                        // Horizontal into dst1.
                        renderBlur(blurSrc, scratchFbos[dst1], width, height, radius, 1f, 0f, px)
                        // Vertical into dst2.
                        renderBlur(scratchFbos[dst1].colorTex, scratchFbos[dst2], width, height, radius, 0f, 1f, px)
                        blurSrc = scratchFbos[dst2].colorTex
                        blurSrcOwner = dst2
                        // Keep blitting into tmp/tmp2 ping-pong by copying result into dst1's owner for next loop.
                        if (it < iterations - 1) {
                            val copyDst = if (dst1 == tmp) tmp else tmp2
                            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, scratchFbos[copyDst].fbo)
                            GLES30.glViewport(0, 0, width, height)
                            GLES30.glDisable(GLES30.GL_BLEND)
                            GLES30.glDisable(GLES30.GL_DEPTH_TEST)
                            copyProgram.use()
                            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
                            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, blurSrc)
                            copyProgram.bindTex("uTex", 0)
                            copyProgram.setInt("uAdditive", 0)
                            drawFullscreen()
                            blurSrc = scratchFbos[copyDst].colorTex
                            blurSrcOwner = copyDst
                        }
                    }
                    // Combine blurred highlights with the original source into `out`.
                    GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, scratchFbos[out].fbo)
                    GLES30.glViewport(0, 0, width, height)
                    GLES30.glDisable(GLES30.GL_BLEND)
                    GLES30.glDisable(GLES30.GL_DEPTH_TEST)
                    bloomCombineProgram.use()
                    GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
                    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, currentTex)
                    bloomCombineProgram.bindTex("uBaseTex", 0)
                    GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
                    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, blurSrc)
                    bloomCombineProgram.bindTex("uBloomTex", 1)
                    bloomCombineProgram.setFloat("uIntensity", fx.params.getOrElse(0) { 0.8f })
                    bloomCombineProgram.setVec3("uTint", if (typeId == "mx3d.glow") fx.color else Vec3(1f, 1f, 1f))
                    bloomCombineProgram.setFloat("uBlend", fx.params.getOrElse(4) { 1f }.coerceIn(0f, 1f))
                    bloomCombineProgram.setInt("uIsGlow", if (typeId == "mx3d.glow") 1 else 0)
                    drawFullscreen()
                    GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
                    currentOwner = out
                    currentTex = scratchFbos[out].colorTex
                }
                else -> {
                    val program = singlePassPrograms.getOrPut(typeId) {
                        val src = EffectShaders.singlePassFragment(typeId)
                            ?: throw IllegalStateException("No shader for effect $typeId")
                        GlProgram(EffectShaders.VERTEX_EFFECT, src)
                    }
                    val out = alloc(emptySet())
                    renderEffectPass(program, currentTex, scratchFbos[out], width, height, px, fx)
                    currentOwner = out
                    currentTex = scratchFbos[out].colorTex
                }
            }
        }

        // Composite premultiplied layer result over the scene.
        val scene = sceneFbo!!
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, scene.fbo)
        GLES30.glViewport(0, 0, scene.width, scene.height)
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthMask(false)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        copyProgram.use()
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, currentTex)
        copyProgram.bindTex("uTex", 0)
        copyProgram.setInt("uAdditive", 0)
        drawFullscreen()
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    private fun renderBlur(
        srcTex: Int,
        dst: FboDesc,
        width: Int,
        height: Int,
        radius: Float,
        dirX: Float,
        dirY: Float,
        px: Float,
    ) {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, dst.fbo)
        GLES30.glViewport(0, 0, width, height)
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDisable(GLES30.GL_BLEND)
        blurProgram.use()
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, srcTex)
        blurProgram.bindTex("uTex", 0)
        blurProgram.setVec2("uTexel", 1f / width, 1f / height)
        blurProgram.setVec2("uPassDir", dirX, dirY)
        blurProgram.setFloat("uRadius", radius)
        blurProgram.setFloat("uPx", px)
        blurProgram.setInt("uKeepAlphaOpaque", 1)
        drawFullscreen()
    }

    private fun renderEffectPass(
        program: GlProgram,
        srcTex: Int,
        dst: FboDesc,
        width: Int,
        height: Int,
        px: Float,
        fx: EvaluatedEffect,
        extra: ((GlProgram) -> Unit)? = null,
    ) {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, dst.fbo)
        GLES30.glViewport(0, 0, width, height)
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDisable(GLES30.GL_BLEND)
        program.use()
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, srcTex)
        program.bindTex("uTex", 0)
        program.setVec2("uTexel", 1f / width, 1f / height)
        program.setVec2("uResolution", width.toFloat(), height.toFloat())
        program.setFloat("uPx", px)
        val typeId = fx.instance.typeId
        val paramCount = when (typeId) {
            "mx3d.gaussianBlur" -> minOf(5, fx.params.size)
            else -> minOf(EffectShaders.usedParamCount(typeId, fx.params.size), 12)
        }
        val paramValues = FloatArray(paramCount)
        for (i in 0 until paramCount) paramValues[i] = fx.params[i]
        program.setFloats("uP", paramValues)
        program.setVec3("uColor", fx.color)
        program.setVec2("uPassDir", 0f, 0f)
        program.setFloat("uQuality", qualityScale)
        val blendIndex = fx.definition.params.indexOfFirst { it.key == "blend" }
        val blendValue = if (blendIndex in fx.params.indices) fx.params[blendIndex] else 1f
        program.setFloat("uBlend", blendValue.coerceIn(0f, 1f))
        extra?.invoke(program)
        drawFullscreen()
    }

    private var qualityScale: Float = 1f

    /** Exposes draw stats for diagnostics/tests after the last render call. */
    fun lastDrawCalls(): Int = drawCallCount

    companion object {
        private const val TAG = "MotionX3D"
    }
}
