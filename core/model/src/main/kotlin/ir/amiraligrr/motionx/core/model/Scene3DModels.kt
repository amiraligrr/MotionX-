package ir.amiraligrr.motionx.core.model

import kotlinx.serialization.Serializable
import java.util.UUID

/**
 * 3D scene document. Stored inside [MotionXProject.scene3d] so the same project
 * pipeline (Room + JSON codec + autosave + export) persists every 3D property:
 * hierarchy, transforms, geometry, PBR materials, lights, cameras, effect stacks,
 * per-parameter keyframes and imported models.
 */
@Serializable
data class Scene3DDocument(
    val version: Int = 1,
    val fps: Int = 30,
    val durationMs: Long = 5_000L,
    val objects: List<SceneObject3D> = emptyList(),
    val materials: List<Material3D> = emptyList(),
    val models: List<ModelAsset3D> = emptyList(),
    val activeCameraId: String? = null,
    val environment: SceneEnvironment3D = SceneEnvironment3D(),
    val motionBlur: MotionBlurSettings3D = MotionBlurSettings3D(),
    val background: SceneBackground3D = SceneBackground3D(),
    val shadowSoftness: Float = 1f,
)

@Serializable
enum class Object3DType { PRIMITIVE, TEXT, MODEL, LIGHT, CAMERA, GROUP, EMPTY }

@Serializable
enum class Primitive3DType { CUBE, SPHERE, CYLINDER, CONE, TORUS, PLANE, CUSTOM }

@Serializable
enum class Light3DType { DIRECTIONAL, POINT, SPOT, AREA }

@Serializable
enum class CameraProjection { PERSPECTIVE, ORTHOGRAPHIC }

@Serializable
data class Transform3D(
    val posX: Float = 0f,
    val posY: Float = 0f,
    val posZ: Float = 0f,
    val rotX: Float = 0f,
    val rotY: Float = 0f,
    val rotZ: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val scaleZ: Float = 1f,
)

/** Animatable transform channels are keyed by name in [SceneObject3D.animation]. */
object TransformChannels {
    const val POS_X = "posX"
    const val POS_Y = "posY"
    const val POS_Z = "posZ"
    const val ROT_X = "rotX"
    const val ROT_Y = "rotY"
    const val ROT_Z = "rotZ"
    const val SCALE_X = "scaleX"
    const val SCALE_Y = "scaleY"
    const val SCALE_Z = "scaleZ"
    const val LIGHT_INTENSITY = "lightIntensity"
    const val CAMERA_FOV = "cameraFov"
    const val TEXT_SIZE = "textSize"
    const val OPACITY = "opacity"
    val transformChannels = listOf(POS_X, POS_Y, POS_Z, ROT_X, ROT_Y, ROT_Z, SCALE_X, SCALE_Y, SCALE_Z)
}

@Serializable
data class Primitive3D(
    val type: Primitive3DType = Primitive3DType.CUBE,
    val width: Float = 1f,
    val height: Float = 1f,
    val depth: Float = 1f,
    val radius: Float = 0.5f,
    val tubeRadius: Float = 0.18f,
    val segments: Int = 32,
    val rings: Int = 16,
    val sides: Int = 24,
    /** Non-destructive surface subdivision level (real geometry refinement). */
    val subdivision: Int = 0,
    /** Parameter for the CUSTOM primitive: superellipsoid exponent (1=sphere, higher=boxier). */
    val customExponent: Float = 0.5f,
)

@Serializable
data class Text3D(
    val text: String = "MotionX 3D",
    val size: Float = 0.6f,
    val depth: Float = 0.08f,
    val bold: Boolean = true,
    val italic: Boolean = false,
    val letterSpacing: Float = 0f,
    val alignment: Int = 1,
)

@Serializable
data class Light3D(
    val type: Light3DType = Light3DType.DIRECTIONAL,
    val color: String = "#FFFFFFFF",
    val intensity: Float = 2.5f,
    val range: Float = 12f,
    val innerConeDeg: Float = 20f,
    val outerConeDeg: Float = 35f,
    val castShadow: Boolean = true,
    val width: Float = 2f,
    val height: Float = 1f,
)

@Serializable
data class Camera3D(
    val projection: CameraProjection = CameraProjection.PERSPECTIVE,
    val fovDeg: Float = 45f,
    val orthoHeight: Float = 6f,
    val nearPlane: Float = 0.05f,
    val farPlane: Float = 200f,
    val focusDistance: Float = 8f,
    val aperture: Float = 0f,
)

/**
 * Per-object motion blur controls. All flags default to true; intensity scales the
 * temporal shutter duration for this object. The renderer accumulates real sub-frame
 * renders so rotational motion produces genuine curved geometry blur.
 */
@Serializable
data class ObjectMotionBlur3D(
    val enabled: Boolean = true,
    val intensity: Float = 1f,
    val positionBlur: Boolean = true,
    val rotationalBlur: Boolean = true,
    val scaleBlur: Boolean = true,
)

@Serializable
data class SceneObject3D(
    val id: String,
    val name: String,
    val type: Object3DType = Object3DType.PRIMITIVE,
    val parentId: String? = null,
    val visible: Boolean = true,
    val locked: Boolean = false,
    val transform: Transform3D = Transform3D(),
    /** Float parameter animation tracks using [KeyframeEngine] (transform, light, camera, opacity). */
    val animation: Map<String, List<Keyframe>> = emptyMap(),
    val primitive: Primitive3D? = null,
    val text: Text3D? = null,
    val materialId: String? = null,
    val modelId: String? = null,
    val light: Light3D? = null,
    val camera: Camera3D? = null,
    /** Ordered non-destructive effect stack; order changes the rendered result. */
    val effects: List<EffectInstance> = emptyList(),
    val motionBlur: ObjectMotionBlur3D = ObjectMotionBlur3D(),
)

@Serializable
data class Material3D(
    val id: String,
    val name: String = "Material",
    /** #AARRGGBB */
    val baseColor: String = "#FFB9C2D6",
    val metallic: Float = 0f,
    val roughness: Float = 0.45f,
    val emission: Float = 0f,
    val emissionColor: String = "#FFFFFFFF",
    val opacity: Float = 1f,
    val baseColorMapUri: String? = null,
    val normalMapUri: String? = null,
    val roughnessMapUri: String? = null,
    val metallicMapUri: String? = null,
    val emissiveMapUri: String? = null,
    val tracks: Map<String, List<Keyframe>> = emptyMap(),
)

object MaterialChannels {
    const val METALLIC = "metallic"
    const val ROUGHNESS = "roughness"
    const val EMISSION = "emission"
    const val OPACITY = "opacity"
    val all = listOf(METALLIC, ROUGHNESS, EMISSION, OPACITY)
}

@Serializable
data class ModelAsset3D(
    val id: String,
    val name: String,
    val uri: String,
    val format: String = "GLB",
    val byteSize: Long = 0L,
    val triangleCount: Int = 0,
    val vertexCount: Int = 0,
    /** Material ids in the same order as the parsed model material slots. */
    val materialIds: List<String> = emptyList(),
    val license: String = "",
    val attribution: String = "",
    val sourceUrl: String? = null,
    val importedAtMs: Long = 0L,
)

@Serializable
data class MotionBlurSettings3D(
    val enabled: Boolean = true,
    val intensity: Float = 1f,
    /** Shutter angle in degrees (180 = half-frame exposure). */
    val shutterAngle: Float = 180f,
)

@Serializable
data class SceneBackground3D(
    val topColor: String = "#FF12162A",
    val bottomColor: String = "#FF05060C",
    val floorColor: String = "#FF1A1E2C",
    val showGrid: Boolean = true,
    val showFloor: Boolean = true,
    val showAxes: Boolean = true,
)

@Serializable
data class SceneEnvironment3D(
    val ambientIntensity: Float = 0.35f,
    val ambientSkyColor: String = "#FF9FB6FF",
    val ambientGroundColor: String = "#FF1A1622",
    val exposure: Float = 1f,
    val reflectionIntensity: Float = 1f,
    val fogDensity: Float = 0f,
    val fogColor: String = "#FF0B1020",
)

object Scene3DFactory {

    fun defaultScene(nowMs: Long = System.currentTimeMillis()): Scene3DDocument {
        val keyMaterial = Material3D(
            id = "mat-hero",
            name = "Neon Violet",
            baseColor = "#FF8B5CF6",
            metallic = 0.55f,
            roughness = 0.22f,
            emission = 0.65f,
            emissionColor = "#FF9B6CFF",
        )
        val floorMaterial = Material3D(
            id = "mat-floor",
            name = "Matte Slate",
            baseColor = "#FF262C40",
            metallic = 0.05f,
            roughness = 0.85f,
        )
        val hero = SceneObject3D(
            id = "obj-hero",
            name = "Hero Cube",
            type = Object3DType.PRIMITIVE,
            transform = Transform3D(posY = 1.1f, rotY = 24f, rotX = -10f),
            primitive = Primitive3D(type = Primitive3DType.CUBE, width = 1.4f, height = 1.4f, depth = 1.4f),
            materialId = keyMaterial.id,
            animation = mapOf(
                TransformChannels.ROT_Y to listOf(
                    Keyframe(0, 24f, Interpolation.LINEAR),
                    Keyframe(5_000, 384f, Interpolation.LINEAR),
                ),
                TransformChannels.POS_Y to listOf(
                    Keyframe(0, 1.1f, Interpolation.EASE_IN_OUT),
                    Keyframe(2_500, 1.55f, Interpolation.EASE_IN_OUT),
                    Keyframe(5_000, 1.1f, Interpolation.EASE_IN_OUT),
                ),
            ),
            effects = listOf(
                EffectInstance(
                    id = "fx-glow",
                    typeId = "mx3d.glow",
                    params = mapOf(
                        "intensity" to 0.7f, "threshold" to 0.55f, "radius" to 0.6f,
                        "spread" to 0.5f, "blend" to 0.75f,
                    ),
                    colors = mapOf("color" to "#FF9B6CFF"),
                    keyframes = mapOf(
                        "intensity" to listOf(
                            Keyframe(0, 0.25f, Interpolation.EASE_IN_OUT),
                            Keyframe(2_500, 0.95f, Interpolation.EASE_IN_OUT),
                            Keyframe(5_000, 0.25f, Interpolation.EASE_IN_OUT),
                        ),
                    ),
                ),
            ),
        )
        val ring = SceneObject3D(
            id = "obj-ring",
            name = "Orbit Ring",
            type = Object3DType.PRIMITIVE,
            transform = Transform3D(posX = -2.1f, posY = 0.75f, rotX = 68f, rotZ = 18f),
            primitive = Primitive3D(
                type = Primitive3DType.TORUS,
                radius = 0.78f,
                tubeRadius = 248f / 1000f * 0.78f,
                segments = 48,
                rings = 20,
            ),
            materialId = "mat-ring",
            animation = mapOf(
                TransformChannels.ROT_Z to listOf(
                    Keyframe(0, 18f, Interpolation.LINEAR),
                    Keyframe(5_000, 378f, Interpolation.LINEAR),
                ),
            ),
        )
        val ringMaterial = Material3D(
            id = "mat-ring",
            name = "Electric Cyan",
            baseColor = "#FF22D3EE",
            metallic = 0.85f,
            roughness = 0.18f,
            emission = 0.35f,
            emissionColor = "#FF22D3EE",
        )
        val sphere = SceneObject3D(
            id = "obj-sphere",
            name = "Accent Sphere",
            type = Object3DType.PRIMITIVE,
            transform = Transform3D(posX = 2.15f, posY = 0.55f),
            primitive = Primitive3D(type = Primitive3DType.SPHERE, radius = 0.55f, segments = 40, rings = 24),
            materialId = "mat-sphere",
            animation = mapOf(
                TransformChannels.POS_Y to listOf(
                    Keyframe(0, 0.55f, Interpolation.EASE_IN_OUT),
                    Keyframe(1_250, 1.5f, Interpolation.EASE_IN_OUT),
                    Keyframe(2_500, 0.55f, Interpolation.EASE_IN_OUT),
                    Keyframe(3_750, 1.5f, Interpolation.EASE_IN_OUT),
                    Keyframe(5_000, 0.55f, Interpolation.EASE_IN_OUT),
                ),
            ),
        )
        val sphereMaterial = Material3D(
            id = "mat-sphere",
            name = "Amber Gloss",
            baseColor = "#FFFFB547",
            metallic = 0.35f,
            roughness = 0.16f,
            emission = 0.15f,
            emissionColor = "#FFFFB547",
        )
        val floor = SceneObject3D(
            id = "obj-floor",
            name = "Stage Floor",
            type = Object3DType.PRIMITIVE,
            transform = Transform3D(posY = 0f),
            primitive = Primitive3D(type = Primitive3DType.CUBE, width = 14f, height = 0.12f, depth = 14f),
            materialId = floorMaterial.id,
        )
        val keyLight = SceneObject3D(
            id = "light-key",
            name = "Key Light",
            type = Object3DType.LIGHT,
            transform = Transform3D(posX = 3f, posY = 4.5f, posZ = 2.5f, rotX = -52f, rotY = 32f),
            light = Light3D(
                type = Light3DType.DIRECTIONAL,
                color = "#FFFFF1E0",
                intensity = 3.2f,
                castShadow = true,
            ),
        )
        val pointLight = SceneObject3D(
            id = "light-fill",
            name = "Cyan Point",
            type = Object3DType.LIGHT,
            transform = Transform3D(posX = -2.8f, posY = 2.1f, posZ = -2.2f),
            light = Light3D(
                type = Light3DType.POINT,
                color = "#FF22D3EE",
                intensity = 5f,
                range = 12f,
                castShadow = false,
            ),
        )
        val spotLight = SceneObject3D(
            id = "light-rim",
            name = "Violet Spot",
            type = Object3DType.LIGHT,
            transform = Transform3D(posX = 0f, posY = 4.6f, posZ = -3.2f, rotX = -70f, rotY = 0f),
            light = Light3D(
                type = Light3DType.SPOT,
                color = "#FFB388FF",
                intensity = 5.5f,
                range = 16f,
                innerConeDeg = 18f,
                outerConeDeg = 34f,
                castShadow = false,
            ),
        )
        val camera = SceneObject3D(
            id = "camera-main",
            name = "Main Camera",
            type = Object3DType.CAMERA,
            transform = Transform3D(posX = 0f, posY = 2.2f, posZ = 7.2f, rotX = -16.5f, rotY = 0f),
            camera = Camera3D(projection = CameraProjection.PERSPECTIVE, fovDeg = 42f),
            // Camera looks toward the origin; rotation and FOV are animatable channels.
            animation = mapOf(
                TransformChannels.ROT_X to listOf(Keyframe(0, -16.5f), Keyframe(5_000, -16.5f)),
                TransformChannels.ROT_Y to listOf(Keyframe(0, 0f), Keyframe(5_000, 0f)),
            ),
        )
        return Scene3DDocument(
            fps = 30,
            durationMs = 5_000L,
            objects = listOf(hero, floor, ring, sphere, keyLight, pointLight, spotLight, camera),
            materials = listOf(keyMaterial, floorMaterial, ringMaterial, sphereMaterial),
            activeCameraId = camera.id,
        )
    }

    /** Empty-but-ready scene for a newly created 3D project. */
    fun newScene(nowMs: Long = System.currentTimeMillis()): Scene3DDocument {
        val mat = Material3D(id = "mat-default", name = "Default", baseColor = "#FF8B5CF6", metallic = 0.3f, roughness = 0.35f)
        val cube = SceneObject3D(
            id = newId("obj"),
            name = "Cube",
            type = Object3DType.PRIMITIVE,
            transform = Transform3D(posY = 1f),
            primitive = Primitive3D(type = Primitive3DType.CUBE),
            materialId = mat.id,
        )
        val light = SceneObject3D(
            id = newId("light"),
            name = "Key Light",
            type = Object3DType.LIGHT,
            transform = Transform3D(posX = 3f, posY = 4f, posZ = 3f, rotX = -50f, rotY = 35f),
            light = Light3D(type = Light3DType.DIRECTIONAL, intensity = 3f, color = "#FFFFF4E6"),
        )
        val camera = defaultCamera()
        return Scene3DDocument(
            objects = listOf(cube, light, camera),
            materials = listOf(mat),
            activeCameraId = camera.id,
        )
    }

    fun defaultCamera(id: String = newId("camera"), name: String = "Main Camera"): SceneObject3D =
        SceneObject3D(
            id = id,
            name = name,
            type = Object3DType.CAMERA,
            transform = Transform3D(posX = 0f, posY = 2.4f, posZ = 7.4f),
            camera = Camera3D(projection = CameraProjection.PERSPECTIVE, fovDeg = 42f),
            animation = mapOf(
                TransformChannels.ROT_X to listOf(Keyframe(0, -14f)),
                TransformChannels.ROT_Y to listOf(Keyframe(0, 0f)),
            ),
        )

    fun defaultMaterial(id: String, name: String): Material3D =
        Material3D(id = id, name = name, baseColor = "#FF8B5CF6", metallic = 0.25f, roughness = 0.35f)

    fun createPrimitive(
        kind: Primitive3DType,
        materialId: String,
        index: Int = 1,
    ): Pair<SceneObject3D, Material3D> {
        val id = newId("obj")
        val material = defaultMaterial(newId("mat"), "${kind.label()} Material")
        val primitive = when (kind) {
            Primitive3DType.CUBE -> Primitive3D(type = kind, width = 1f, height = 1f, depth = 1f)
            Primitive3DType.SPHERE -> Primitive3D(type = kind, radius = 0.55f, segments = 36, rings = 20)
            Primitive3DType.CYLINDER -> Primitive3D(type = kind, radius = 0.5f, height = 1.2f, sides = 28)
            Primitive3DType.CONE -> Primitive3D(type = kind, radius = 0.55f, height = 1.2f, sides = 28)
            Primitive3DType.TORUS -> Primitive3D(type = kind, radius = 0.6f, tubeRadius = 0.18f, segments = 40, rings = 18)
            Primitive3DType.PLANE -> Primitive3D(type = kind, width = 2f, height = 2f, depth = 0f)
            Primitive3DType.CUSTOM -> Primitive3D(type = kind, radius = 0.6f, customExponent = 0.45f, segments = 32, rings = 20)
        }
        val obj = SceneObject3D(
            id = id,
            name = "${kind.label()} $index",
            type = Object3DType.PRIMITIVE,
            transform = Transform3D(posY = if (kind == Primitive3DType.PLANE) 0.05f else 0.75f),
            primitive = primitive,
            materialId = material.id,
        )
        return obj to material
    }

    fun createLight(type: Light3DType = Light3DType.POINT, index: Int = 1): SceneObject3D {
        val id = newId("light")
        return SceneObject3D(
            id = id,
            name = when (type) {
                Light3DType.DIRECTIONAL -> "Directional Light $index"
                Light3DType.POINT -> "Point Light $index"
                Light3DType.SPOT -> "Spot Light $index"
                Light3DType.AREA -> "Area Light $index"
            },
            type = Object3DType.LIGHT,
            transform = Transform3D(posX = 2f * index, posY = 3.5f, posZ = 2f, rotX = -50f, rotY = 30f),
            light = Light3D(
                type = type,
                color = when (type) {
                    Light3DType.DIRECTIONAL -> "#FFFFF4E6"
                    Light3DType.POINT -> "#FF22D3EE"
                    Light3DType.SPOT -> "#FFB388FF"
                    Light3DType.AREA -> "#FFFFB547"
                },
                intensity = if (type == Light3DType.DIRECTIONAL) 2.8f else 4.5f,
                range = 12f,
                castShadow = type == Light3DType.DIRECTIONAL,
            ),
        )
    }

    fun createText(materialId: String): SceneObject3D =
        SceneObject3D(
            id = newId("text"),
            name = "3D Text",
            type = Object3DType.TEXT,
            transform = Transform3D(posY = 1.2f),
            text = Text3D(),
            materialId = materialId,
        )

    fun createCamera(index: Int): SceneObject3D =
        defaultCamera(newId("camera"), "Camera $index")

    fun newId(prefix: String): String = "$prefix-${UUID.randomUUID().toString().take(8)}"

    private fun Primitive3DType.label(): String = when (this) {
        Primitive3DType.CUBE -> "Cube"
        Primitive3DType.SPHERE -> "Sphere"
        Primitive3DType.CYLINDER -> "Cylinder"
        Primitive3DType.CONE -> "Cone"
        Primitive3DType.TORUS -> "Torus"
        Primitive3DType.PLANE -> "Plane"
        Primitive3DType.CUSTOM -> "Custom Shape"
    }
}
