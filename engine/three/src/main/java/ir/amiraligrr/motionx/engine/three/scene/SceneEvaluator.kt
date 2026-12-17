package ir.amiraligrr.motionx.engine.three.scene

import ir.amiraligrr.motionx.core.model.Camera3D
import ir.amiraligrr.motionx.core.model.CameraProjection
import ir.amiraligrr.motionx.core.model.Effect3DCatalog
import ir.amiraligrr.motionx.core.model.Effect3DDef
import ir.amiraligrr.motionx.core.model.Effect3DCategory
import ir.amiraligrr.motionx.core.model.EffectInstance
import ir.amiraligrr.motionx.core.model.Light3D
import ir.amiraligrr.motionx.core.model.Light3DType
import ir.amiraligrr.motionx.core.model.Material3D
import ir.amiraligrr.motionx.core.model.Object3DType
import ir.amiraligrr.motionx.core.model.Scene3DDocument
import ir.amiraligrr.motionx.core.model.Scene3DEngine
import ir.amiraligrr.motionx.core.model.SceneBackground3D
import ir.amiraligrr.motionx.core.model.SceneEnvironment3D
import ir.amiraligrr.motionx.core.model.SceneObject3D
import ir.amiraligrr.motionx.core.model.TransformChannels
import ir.amiraligrr.motionx.core.model.Transform3D
import ir.amiraligrr.motionx.engine.three.math.Mat4
import ir.amiraligrr.motionx.engine.three.math.Vec3
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

data class EvaluatedEffect(
    val instance: EffectInstance,
    val definition: Effect3DDef,
    val params: FloatArray,
    val color: Vec3,
    val enabled: Boolean,
)

data class EvaluatedLight(
    val objectId: String,
    val type: Light3DType,
    val position: Vec3,
    val direction: Vec3,
    val color: Vec3,
    val intensity: Float,
    val range: Float,
    val innerCos: Float,
    val outerCos: Float,
    val castShadow: Boolean,
    val width: Float,
    val height: Float,
)

data class EvaluatedCamera(
    val objectId: String,
    val camera: Camera3D,
    val fovDeg: Float,
    val orthoHeight: Float,
    val eye: Vec3,
    val view: Mat4,
    val forward: Vec3,
    val up: Vec3,
) {
    fun projectionMatrix(aspect: Float): Mat4 {
        val a = aspect.coerceAtLeast(0.001f)
        return if (camera.projection == CameraProjection.ORTHOGRAPHIC) {
            val h = orthoHeight.coerceAtLeast(0.05f) * 0.5f
            Mat4.orthographic(-h * a, h * a, -h, h, camera.nearPlane, camera.farPlane)
        } else {
            Mat4.perspective(fovDeg.coerceIn(5f, 150f), a, camera.nearPlane, camera.farPlane)
        }
    }
}

data class EvaluatedObject(
    val source: SceneObject3D,
    val world: Mat4,
    val local: Mat4,
    val material: Material3D?,
    val effects: List<EvaluatedEffect>,
    val light: EvaluatedLight?,
    val hasAnimatedEffects: Boolean,
)

/**
 * Immutable snapshot of the scene at one point in time. The renderer consumes only
 * this structure; preview and export call the same evaluator so animation values are
 * identical.
 */
data class EvaluatedScene(
    val timeMs: Long,
    val document: Scene3DDocument,
    val objects: List<EvaluatedObject>,
    val lights: List<EvaluatedLight>,
    val activeCamera: EvaluatedCamera?,
    val environment: SceneEnvironment3D,
    val background: SceneBackground3D,
    val materials: Map<String, Material3D>,
    val cameraObject: EvaluatedCamera?,
)

data class MotionSampleParams(
    /** Fraction of the shutter window, in [-0.5, 0.5]. */
    val offsetFraction: Float,
    val shutterMs: Float,
    val globalIntensity: Float,
)

object SceneEvaluator {

    fun shutterDurationMs(scene: Scene3DDocument): Float {
        val fps = scene.fps.coerceIn(1, 120)
        val angle = scene.motionBlur.shutterAngle.coerceIn(0f, 360f)
        return (angle / 360f) * (1000f / fps)
    }

    /** Deterministic sample offsets across the open shutter interval. */
    fun sampleOffsets(sampleCount: Int): FloatArray {
        val n = sampleCount.coerceAtLeast(1)
        if (n == 1) return floatArrayOf(0f)
        return FloatArray(n) { i -> -0.5f + (i + 0.5f) / n }
    }

    fun evaluate(
        scene: Scene3DDocument,
        timeMs: Long,
        motion: MotionSampleParams? = null,
    ): EvaluatedScene {
        val baseTime = timeMs
        val byId = scene.objects.associateBy { it.id }
        val localMatrices = HashMap<String, Mat4>()
        val effectiveTransforms = HashMap<String, Transform3D>()

        // Effective (motion-sampled) transforms per object.
        for (obj in scene.objects) {
            effectiveTransforms[obj.id] = effectiveTransform(obj, scene, baseTime, motion)
        }

        fun worldMatrix(id: String, visiting: Set<String> = emptySet()): Mat4 {
            localMatrices[id]?.let { return it }
            val obj = byId[id] ?: return Mat4.identity()
            val local = matrixFrom(effectiveTransforms.getValue(id))
            var result = local
            val parentId = obj.parentId
            if (parentId != null && parentId !in visiting && byId.containsKey(parentId)) {
                result = worldMatrix(parentId, visiting + id) * local
            }
            localMatrices[id] = result
            return result
        }

        val objectWorlds = scene.objects.associate { it.id to worldMatrix(it.id) }
        val animatedMaterials = scene.materials.associate { mat ->
            mat.id to Scene3DEngine.materialAt(mat, baseTime)
        }

        val evaluatedObjects = scene.objects.map { obj ->
            val world = objectWorlds.getValue(obj.id)
            val local = matrixFrom(effectiveTransforms.getValue(obj.id))
            val material = animatedMaterials[obj.materialId]
                ?: if (obj.type == Object3DType.MODEL) null else animatedMaterials.values.firstOrNull()
            val effects = obj.effects.mapNotNull { effect -> evaluateEffect(effect, baseTime) }
            val light = if (obj.type == Object3DType.LIGHT && obj.light != null) {
                evaluateLight(obj, world, baseTime)
            } else {
                null
            }
            EvaluatedObject(
                source = obj,
                world = world,
                local = local,
                material = material,
                effects = effects,
                light = light,
                hasAnimatedEffects = obj.effects.any { it.enabled },
            )
        }

        val lights = evaluatedObjects.mapNotNull { it.light }.take(8)
        val cameraObjects = evaluatedObjects.filter { it.source.type == Object3DType.CAMERA }
        val cameraObject = scene.activeCameraId?.let { id -> cameraObjects.firstOrNull { it.source.id == id } }
            ?: cameraObjects.firstOrNull()
        val activeCamera = cameraObject?.let { evaluatedCamera(it, baseTime) }

        return EvaluatedScene(
            timeMs = baseTime,
            document = scene,
            objects = evaluatedObjects,
            lights = lights,
            activeCamera = activeCamera,
            environment = scene.environment,
            background = scene.background,
            materials = animatedMaterials,
            cameraObject = activeCamera,
        )
    }

    /** Builds only the world matrices at [timeMs] (used for picking and gizmo placement). */
    fun worldMatrices(scene: Scene3DDocument, timeMs: Long): Map<String, Mat4> {
        val byId = scene.objects.associateBy { it.id }
        val cache = HashMap<String, Mat4>()
        fun world(id: String, depth: Int): Mat4 {
            cache[id]?.let { return it }
            if (depth > 32) return Mat4.identity()
            val obj = byId[id] ?: return Mat4.identity()
            val local = matrixFrom(Scene3DEngine.transformAt(obj, timeMs))
            val parent = obj.parentId?.takeIf { byId.containsKey(it) }?.let { world(it, depth + 1) } ?: Mat4.identity()
            val result = parent * local
            cache[id] = result
            return result
        }
        return scene.objects.associate { it.id to world(it.id, 0) }
    }

    fun localTransformAt(obj: SceneObject3D, timeMs: Long): Transform3D = Scene3DEngine.transformAt(obj, timeMs)

    fun localMatrix(transform: Transform3D): Mat4 = matrixFrom(transform)

    private fun matrixFrom(t: Transform3D): Mat4 = Mat4.fromTRS(
        pos = Vec3(t.posX, t.posY, t.posZ),
        rotDeg = Vec3(t.rotX, t.rotY, t.rotZ),
        scale = Vec3(t.scaleX, t.scaleY, t.scaleZ),
        order = ir.amiraligrr.motionx.engine.three.math.EulerOrder.YXZ,
    )

    private fun effectiveTransform(
        obj: SceneObject3D,
        scene: Scene3DDocument,
        baseTime: Long,
        motion: MotionSampleParams?,
    ): Transform3D {
        if (motion == null || !scene.motionBlur.enabled) {
            return Scene3DEngine.transformAt(obj, baseTime)
        }
        val mb = obj.motionBlur
        val dt = if (mb.enabled) {
            motion.offsetFraction * motion.shutterMs * motion.globalIntensity * mb.intensity.coerceIn(0f, 4f)
        } else {
            0f
        }
        val posTime = if (mb.positionBlur) baseTime + dt else baseTime.toFloat()
        val rotTime = if (mb.rotationalBlur) baseTime + dt else baseTime.toFloat()
        val scaleTime = if (mb.scaleBlur) baseTime + dt else baseTime.toFloat()
        return Transform3D(
            posX = Scene3DEngine.channelAt(obj, TransformChannels.POS_X, posTime.toLong(), obj.transform.posX),
            posY = Scene3DEngine.channelAt(obj, TransformChannels.POS_Y, posTime.toLong(), obj.transform.posY),
            posZ = Scene3DEngine.channelAt(obj, TransformChannels.POS_Z, posTime.toLong(), obj.transform.posZ),
            rotX = Scene3DEngine.channelAt(obj, TransformChannels.ROT_X, rotTime.toLong(), obj.transform.rotX),
            rotY = Scene3DEngine.channelAt(obj, TransformChannels.ROT_Y, rotTime.toLong(), obj.transform.rotY),
            rotZ = Scene3DEngine.channelAt(obj, TransformChannels.ROT_Z, rotTime.toLong(), obj.transform.rotZ),
            scaleX = Scene3DEngine.channelAt(obj, TransformChannels.SCALE_X, scaleTime.toLong(), obj.transform.scaleX),
            scaleY = Scene3DEngine.channelAt(obj, TransformChannels.SCALE_Y, scaleTime.toLong(), obj.transform.scaleY),
            scaleZ = Scene3DEngine.channelAt(obj, TransformChannels.SCALE_Z, scaleTime.toLong(), obj.transform.scaleZ),
        )
    }

    private fun evaluateLight(obj: SceneObject3D, world: Mat4, timeMs: Long): EvaluatedLight? {
        val light: Light3D = obj.light ?: return null
        val position = world.translation()
        val direction = world.transformDirection(Vec3(0f, 0f, -1f)).normalized().let {
            if (it.length() < 1e-5f) Vec3(0f, -1f, 0f) else it
        }
        val intensity = Scene3DEngine.lightIntensityAt(obj, timeMs)
        return EvaluatedLight(
            objectId = obj.id,
            type = light.type,
            position = position,
            direction = direction,
            color = parseColor(light.color),
            intensity = intensity.coerceAtLeast(0f),
            range = light.range.coerceAtLeast(0.1f),
            innerCos = cos(Math.toRadians(light.innerConeDeg.coerceIn(0f, 89f).toDouble())).toFloat(),
            outerCos = cos(Math.toRadians(light.outerConeDeg.coerceIn(1f, 89.5f).toDouble())).toFloat(),
            castShadow = light.castShadow,
            width = light.width,
            height = light.height,
        )
    }

    private fun evaluateEffect(effect: EffectInstance, timeMs: Long): EvaluatedEffect? {
        val def = Effect3DCatalog.definition(effect.typeId) ?: return null
        val params = FloatArray(def.params.size) { i ->
            val defParam = def.params[i]
            effect.valueAt(defParam.key, timeMs, effect.params[defParam.key] ?: defParam.default)
        }
        val colorHex = effect.colors["color"] ?: def.defaultColor
        return EvaluatedEffect(
            instance = effect,
            definition = def,
            params = params,
            color = parseColor(colorHex),
            enabled = effect.enabled,
        )
    }

    private fun evaluatedCamera(obj: EvaluatedObject, timeMs: Long): EvaluatedCamera? {
        val cam = obj.source.camera ?: return null
        val world = obj.world
        val eye = world.translation()
        val forward = world.transformDirection(Vec3(0f, 0f, -1f)).normalized().let {
            if (it.length() < 1e-5f) Vec3(0f, 0f, -1f) else it
        }
        val up = world.transformDirection(Vec3(0f, 1f, 0f)).normalized().let {
            if (it.length() < 1e-5f) Vec3(0f, 1f, 0f) else it
        }
        val view = Mat4.lookAt(eye, eye + forward, up)
        return EvaluatedCamera(
            objectId = obj.source.id,
            camera = cam,
            fovDeg = Scene3DEngine.cameraFovAt(obj.source, timeMs),
            orthoHeight = cam.orthoHeight,
            eye = eye,
            view = view,
            forward = forward,
            up = up,
        )
    }

    fun parseColor(hex: String?): Vec3 {
        val argb = parseArgb(hex)
        return Vec3(
            ((argb shr 16) and 0xFF) / 255f,
            ((argb shr 8) and 0xFF) / 255f,
            (argb and 0xFF) / 255f,
        )
    }

    fun parseAlpha(hex: String?): Float = ((parseArgb(hex) ushr 24) and 0xFF) / 255f

    fun parseArgb(hex: String?): Int {
        val raw = hex?.trim()?.removePrefix("#") ?: return 0xFFFFFFFF.toInt()
        return when (raw.length) {
            6 -> (0xFF000000L or raw.toLong(16)).toInt()
            8 -> raw.toLong(16).toInt()
            else -> runCatching { raw.toLong(16).toInt() }.getOrDefault(0xFFFFFFFF.toInt())
        }
    }

    fun buildCameraFromOrbit(orbit: ir.amiraligrr.motionx.engine.three.math.OrbitCamera, aspect: Float): Pair<Mat4, Mat4> {
        return orbit.viewMatrix() to orbit.projectionMatrix(aspect)
    }

    /** Evaluates a camera object at a given time (independent from material animation). */
    fun cameraAt(scene: Scene3DDocument, cameraId: String?, timeMs: Long): EvaluatedCamera? {
        val id = cameraId ?: scene.activeCameraId ?: scene.objects.firstOrNull { it.type == Object3DType.CAMERA }?.id
        val obj = scene.objects.firstOrNull { it.id == id && it.type == Object3DType.CAMERA } ?: return null
        val world = worldMatrices(scene, timeMs)[obj.id] ?: return null
        val cam = obj.camera ?: return null
        val eye = world.translation()
        val forward = world.transformDirection(Vec3(0f, 0f, -1f)).normalized().let {
            if (it.length() < 1e-5f) Vec3(0f, 0f, -1f) else it
        }
        val up = world.transformDirection(Vec3(0f, 1f, 0f)).normalized().let {
            if (it.length() < 1e-5f) Vec3(0f, 1f, 0f) else it
        }
        val view = Mat4.lookAt(eye, eye + forward, up)
        return EvaluatedCamera(
            objectId = obj.id,
            camera = cam,
            fovDeg = Scene3DEngine.cameraFovAt(obj, timeMs),
            orthoHeight = cam.orthoHeight,
            eye = eye,
            view = view,
            forward = forward,
            up = up,
        )
    }

    // ------------------------------------------------------------ screen projection helpers

    /** Projects a world point to viewport pixels (origin top-left). Returns null when behind camera. */
    fun projectToScreen(point: Vec3, viewProj: Mat4, width: Float, height: Float): Vec3? {
        val x = viewProj.m[0] * point.x + viewProj.m[4] * point.y + viewProj.m[8] * point.z + viewProj.m[12]
        val y = viewProj.m[1] * point.x + viewProj.m[5] * point.y + viewProj.m[9] * point.z + viewProj.m[13]
        val z = viewProj.m[2] * point.x + viewProj.m[6] * point.y + viewProj.m[10] * point.z + viewProj.m[14]
        val w = viewProj.m[3] * point.x + viewProj.m[7] * point.y + viewProj.m[11] * point.z + viewProj.m[15]
        if (w <= 1e-5f) return null
        val ndcX = x / w
        val ndcY = y / w
        val ndcZ = z / w
        return Vec3((ndcX * 0.5f + 0.5f) * width, (1f - (ndcY * 0.5f + 0.5f)) * height, ndcZ)
    }

    /** Local-space bounding radius used for ray picking and gizmo hit tests. */
    fun localPickRadius(obj: SceneObject3D): Float = when (obj.type) {
        Object3DType.PRIMITIVE -> {
            val p = obj.primitive
            if (p == null) 0.7f else {
                val w2 = p.width * 0.5f; val h2 = p.height * 0.5f; val d2 = p.depth * 0.5f
                when (p.type) {
                    ir.amiraligrr.motionx.core.model.Primitive3DType.CUBE -> kotlin.math.sqrt(w2 * w2 + h2 * h2 + d2 * d2)
                    ir.amiraligrr.motionx.core.model.Primitive3DType.SPHERE -> p.radius
                    ir.amiraligrr.motionx.core.model.Primitive3DType.CYLINDER,
                    ir.amiraligrr.motionx.core.model.Primitive3DType.CONE ->
                        kotlin.math.sqrt(p.radius * p.radius + h2 * h2)
                    ir.amiraligrr.motionx.core.model.Primitive3DType.TORUS -> p.radius + p.tubeRadius
                    ir.amiraligrr.motionx.core.model.Primitive3DType.PLANE -> kotlin.math.sqrt(w2 * w2 + h2 * h2)
                    ir.amiraligrr.motionx.core.model.Primitive3DType.CUSTOM -> p.radius * 1.15f
                }
            }
        }
        Object3DType.TEXT -> (obj.text?.size ?: 0.6f) * 0.7f
        Object3DType.MODEL -> 1.1f
        Object3DType.LIGHT, Object3DType.CAMERA -> 0.35f
        else -> 0.6f
    }

    /** Maximum world-space scale factor of a world matrix (column lengths). */
    fun maxScale(world: Mat4): Float {
        fun len(x: Float, y: Float, z: Float) = kotlin.math.sqrt(x * x + y * y + z * z)
        return maxOf(
            len(world.m[0], world.m[1], world.m[2]),
            len(world.m[4], world.m[5], world.m[6]),
            len(world.m[8], world.m[9], world.m[10]),
        ).coerceAtLeast(0.0001f)
    }
}
