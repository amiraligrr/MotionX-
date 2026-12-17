package ir.amiraligrr.motionx.engine.three.io

import ir.amiraligrr.motionx.engine.three.math.Mat4
import ir.amiraligrr.motionx.engine.three.math.Vec3
import ir.amiraligrr.motionx.engine.three.scene.MeshBuilder
import ir.amiraligrr.motionx.engine.three.scene.MeshData
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Base64
import kotlin.math.sqrt

class ModelImportException(message: String) : Exception(message)

data class ParsedImage(val name: String, val mimeType: String, val bytes: ByteArray)

data class ParsedMaterial(
    val name: String,
    val baseColor: String = "#FFCCCCCC",
    val metallic: Float = 0f,
    val roughness: Float = 0.5f,
    val emission: Float = 0f,
    val emissionColor: String = "#FFFFFFFF",
    val opacity: Float = 1f,
    val baseColorImage: Int? = null,
    val normalImage: Int? = null,
    val roughnessImage: Int? = null,
    val metallicImage: Int? = null,
    val emissiveImage: Int? = null,
)

data class ParsedSubMesh(
    val name: String,
    val mesh: MeshData,
    val materialIndex: Int,
)

data class ParsedModel(
    val name: String,
    val format: String,
    val subMeshes: List<ParsedSubMesh>,
    val materials: List<ParsedMaterial>,
    val images: List<ParsedImage>,
) {
    val vertexCount: Int get() = subMeshes.sumOf { it.mesh.vertexCount }
    val triangleCount: Int get() = subMeshes.sumOf { it.mesh.triangleCount }
}

/**
 * Pure-Kotlin model parsers for GLB, glTF 2.0 (embedded data buffers), OBJ and STL.
 * They emit baked triangle meshes with normals/UVs and PBR material metadata.
 * FBX is deliberately rejected with a clear message instead of failing silently.
 */
object ModelParsers {

    const val MAX_BYTES = 200L * 1024L * 1024L

    fun parse(fileName: String, bytes: ByteArray): ParsedModel {
        if (bytes.size > MAX_BYTES) throw ModelImportException("File is larger than 200 MB")
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val baseName = fileName.substringBeforeLast('.').ifBlank { "Model" }
        return when (ext) {
            "glb" -> GltfParser.parseGlb(baseName, bytes)
            "gltf" -> GltfParser.parseGltf(baseName, bytes)
            "obj" -> ObjParser.parse(baseName, bytes)
            "stl" -> StlParser.parse(baseName, bytes)
            "fbx" -> throw ModelImportException(
                "FBX is not supported by the on-device importer yet. Convert the model to GLB or glTF 2.0 and import again."
            )
            else -> throw ModelImportException("Unsupported 3D format: .$ext (supported: GLB, glTF, OBJ, STL)")
        }
    }
}

private object GltfParser {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parseGlb(name: String, bytes: ByteArray): ParsedModel {
        if (bytes.size < 12) throw ModelImportException("Invalid GLB file")
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val magic = buf.int
        if (magic != 0x46546C67) throw ModelImportException("Not a GLB file (bad magic)")
        val version = buf.int
        if (version != 2) throw ModelImportException("Only glTF 2.0 GLB files are supported")
        val length = buf.int
        if (length <= 0 || length > bytes.size) throw ModelImportException("Corrupt GLB length")
        var jsonChunk: ByteArray? = null
        var binChunk: ByteArray? = null
        while (buf.remaining() >= 8) {
            val chunkLength = buf.int
            val chunkType = buf.int
            if (chunkLength < 0 || chunkLength > buf.remaining()) break
            val data = ByteArray(chunkLength)
            buf.get(data)
            when (chunkType) {
                0x4E4F534A -> jsonChunk = data
                0x004E4942 -> binChunk = data
            }
        }
        val jsonBytes = jsonChunk ?: throw ModelImportException("GLB is missing its JSON chunk")
        return parseDocument(name, jsonBytes, binChunk, "GLB")
    }

    fun parseGltf(name: String, bytes: ByteArray): ParsedModel = parseDocument(name, bytes, null, "glTF")

    private fun parseDocument(name: String, jsonBytes: ByteArray, binChunk: ByteArray?, format: String): ParsedModel {
        val root = runCatching { json.parseToJsonElement(String(jsonBytes, Charsets.UTF_8)).jsonObject }
            .getOrElse { throw ModelImportException("Invalid glTF JSON: ${it.message}") }

        val buffers = (root["buffers"] as? JsonArray)?.mapIndexed { index, element ->
            val obj = element.jsonObject
            val uri = obj.string("uri")
            when {
                uri == null -> {
                    if (index == 0 && binChunk != null) binChunk
                    else throw ModelImportException("Buffer $index has no data")
                }
                uri.startsWith("data:") -> decodeDataUri(uri)
                else -> throw ModelImportException("External buffer files are not supported. Export the model as .glb and import again.")
            }
        } ?: emptyList()

        val bufferViews = (root["bufferViews"] as? JsonArray)?.map { element ->
            val o = element.jsonObject
            BufferView(
                buffer = o.int("buffer") ?: 0,
                byteOffset = o.int("byteOffset") ?: 0,
                byteLength = o.int("byteLength") ?: 0,
                byteStride = o.int("byteStride"),
            )
        } ?: emptyList()

        val accessors = (root["accessors"] as? JsonArray)?.map { element ->
            val o = element.jsonObject
            Accessor(
                bufferView = o.int("bufferView"),
                byteOffset = o.int("byteOffset") ?: 0,
                componentType = o.int("componentType") ?: 5126,
                normalized = o.bool("normalized") ?: false,
                count = o.int("count") ?: 0,
                type = o.string("type") ?: "SCALAR",
            )
        } ?: emptyList()

        fun bufferViewBytes(viewIndex: Int): Pair<ByteArray, BufferView> {
            val view = bufferViews.getOrNull(viewIndex) ?: throw ModelImportException("Bad bufferView index $viewIndex")
            val buffer = buffers.getOrNull(view.buffer) ?: throw ModelImportException("Bad buffer index ${view.buffer}")
            if (view.byteOffset < 0 || view.byteLength < 0 || view.byteOffset + view.byteLength > buffer.size) {
                throw ModelImportException("bufferView $viewIndex is out of range")
            }
            val slice = buffer.copyOfRange(view.byteOffset, view.byteOffset + view.byteLength)
            return slice to view
        }

        fun readFloats(accessorIndex: Int): FloatArray {
            val acc = accessors.getOrNull(accessorIndex) ?: throw ModelImportException("Bad accessor index $accessorIndex")
            if (acc.count < 0 || acc.count > 30_000_000) throw ModelImportException("Accessor count too large")
            val comps = components(acc.type)
            val out = FloatArray(acc.count * comps)
            val viewIndex = acc.bufferView ?: return out
            val (slice, view) = bufferViewBytes(viewIndex)
            val compSize = componentSize(acc.componentType)
            val elemSize = compSize * comps
            val stride = view.byteStride ?: elemSize
            val bb = ByteBuffer.wrap(slice).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until acc.count) {
                val base = acc.byteOffset + i * stride
                if (base + elemSize > slice.size) break
                for (c in 0 until comps) {
                    val pos = base + c * compSize
                    out[i * comps + c] = when (acc.componentType) {
                        5126 -> bb.getFloat(pos)
                        5120 -> {
                            val v = bb.get(pos).toFloat()
                            if (acc.normalized) (v / 127f).coerceAtLeast(-1f) else v
                        }
                        5121 -> {
                            val v = bb.get(pos).toInt().and(0xFF).toFloat()
                            if (acc.normalized) v / 255f else v
                        }
                        5122 -> {
                            val v = bb.getShort(pos).toFloat()
                            if (acc.normalized) (v / 32767f).coerceAtLeast(-1f) else v
                        }
                        5123 -> {
                            val v = bb.getShort(pos).toInt().and(0xFFFF).toFloat()
                            if (acc.normalized) v / 65535f else v
                        }
                        5125 -> bb.getInt(pos).toLong().and(0xFFFFFFFFL).toFloat()
                        else -> 0f
                    }
                }
            }
            return out
        }

        fun readIndices(accessorIndex: Int): IntArray {
            val acc = accessors.getOrNull(accessorIndex) ?: throw ModelImportException("Bad index accessor $accessorIndex")
            if (acc.count < 0 || acc.count > 90_000_000) throw ModelImportException("Index count too large")
            val out = IntArray(acc.count)
            val viewIndex = acc.bufferView ?: return out
            val (slice, view) = bufferViewBytes(viewIndex)
            val compSize = componentSize(acc.componentType)
            val stride = view.byteStride ?: compSize
            val bb = ByteBuffer.wrap(slice).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until acc.count) {
                val pos = acc.byteOffset + i * stride
                if (pos + compSize > slice.size) break
                out[i] = when (acc.componentType) {
                    5121 -> bb.get(pos).toInt().and(0xFF)
                    5123 -> bb.getShort(pos).toInt().and(0xFFFF)
                    5125 -> bb.getInt(pos)
                    else -> 0
                }
            }
            return out
        }

        // Images + textures.
        val images = mutableListOf<ParsedImage>()
        (root["images"] as? JsonArray)?.forEachIndexed { index, element ->
            val o = element.jsonObject
            val mime = o.string("mimeType") ?: "image/png"
            val imageName = o.string("name") ?: "image_$index"
            val uri = o.string("uri")
            val bytesOut: ByteArray? = when {
                uri != null && uri.startsWith("data:") -> decodeDataUri(uri)
                uri != null -> null // external image not available in single-file import
                else -> o.int("bufferView")?.let { viewIndex ->
                    runCatching { bufferViewBytes(viewIndex).first }.getOrNull()
                }
            }
            if (bytesOut != null) {
                images += ParsedImage(imageName, mime, bytesOut)
            } else {
                // Keep index alignment with a placeholder transparent pixel marker.
                images += ParsedImage(imageName, mime, ByteArray(0))
            }
        }
        val textureToImage = (root["textures"] as? JsonArray)?.map { element ->
            element.jsonObject.int("source")
        } ?: emptyList()
        fun textureImage(ref: JsonElement?): Int? {
            val texIndex = ref?.let { (it as? JsonObject)?.int("index") } ?: return null
            return textureToImage.getOrNull(texIndex)
        }

        val materials = mutableListOf<ParsedMaterial>()
        (root["materials"] as? JsonArray)?.forEachIndexed { index, element ->
            val o = element.jsonObject
            val pbr = o["pbrMetallicRoughness"] as? JsonObject
            val base = pbr?.get("baseColorFactor")?.let { arr ->
                arr.jsonArray.mapNotNull { it.jsonPrimitive.floatOrNull }
            } ?: listOf(1f, 1f, 1f, 1f)
            val alphaMode = o.string("alphaMode") ?: "OPAQUE"
            val opacity = if (alphaMode == "BLEND") base.getOrElse(3) { 1f } else base.getOrElse(3) { 1f }
            val emissive = o["emissiveFactor"]?.jsonArray?.mapNotNull { it.jsonPrimitive.floatOrNull } ?: listOf(0f, 0f, 0f)
            val emissiveStrength = ((o["extensions"] as? JsonObject)
                ?.get("KHR_materials_emissive_strength") as? JsonObject)
                ?.get("emissiveStrength")?.jsonPrimitive?.floatOrNull ?: 1f
            val colorHex = argbHex(base.getOrElse(3) { 1f }, base.getOrElse(0) { 1f }, base.getOrElse(1) { 1f }, base.getOrElse(2) { 1f })
            val emissiveHex = argbHex(1f, emissive.getOrElse(0) { 0f }, emissive.getOrElse(1) { 0f }, emissive.getOrElse(2) { 0f })
            val mrTexIndex = textureImage(pbr?.get("metallicRoughnessTexture"))
            materials += ParsedMaterial(
                name = o.string("name") ?: "Material ${index + 1}",
                baseColor = colorHex,
                metallic = (pbr?.float("metallicFactor") ?: 1f).coerceIn(0f, 1f),
                roughness = (pbr?.float("roughnessFactor") ?: 1f).coerceIn(0f, 1f),
                emission = (emissive.maxOrNull() ?: 0f) * emissiveStrength,
                emissionColor = emissiveHex,
                opacity = opacity.coerceIn(0f, 1f),
                baseColorImage = textureImage(pbr?.get("baseColorTexture")),
                normalImage = textureImage(o["normalTexture"]),
                roughnessImage = mrTexIndex,
                metallicImage = mrTexIndex,
                emissiveImage = textureImage(o["emissiveTexture"]),
            )
        }
        if (materials.isEmpty()) {
            materials += ParsedMaterial(name = "Default", baseColor = "#FFCCCCCC", metallic = 0.1f, roughness = 0.55f)
        }

        // Meshes → primitives.
        data class PrimitiveData(val mesh: MeshData, val materialIndex: Int)
        val parsedMeshes = (root["meshes"] as? JsonArray)?.map { element ->
            val meshObj = element.jsonObject
            val primitives = (meshObj["primitives"] as? JsonArray)?.mapNotNull { primEl ->
                val prim = primEl.jsonObject
                val attrs = prim["attributes"] as? JsonObject ?: return@mapNotNull null
                val posAccessor = attrs.int("POSITION") ?: return@mapNotNull null
                val positions = readFloats(posAccessor)
                if (positions.isEmpty()) return@mapNotNull null
                val vertexCount = positions.size / 3
                val normals = attrs.int("NORMAL")?.let { idx ->
                    readFloats(idx).takeIf { it.size == positions.size }
                }
                val uvs = attrs.int("TEXCOORD_0")?.let { idx ->
                    val raw = readFloats(idx)
                    if (raw.size == vertexCount * 2) raw else null
                }
                val mode = prim.int("mode") ?: 4
                val rawIndices = prim.int("indices")?.let { readIndices(it) } ?: IntArray(vertexCount) { it }
                val indices = when (mode) {
                    4 -> rawIndices
                    5 -> stripToTriangles(rawIndices)
                    6 -> fanToTriangles(rawIndices)
                    else -> return@mapNotNull null
                }.filter { it in 0 until vertexCount }.toIntArray()
                val base = MeshData(
                    positions = positions,
                    normals = normals ?: MeshBuilder.computeSmoothNormals(positions, indices),
                    uvs = uvs ?: FloatArray(vertexCount * 2),
                    indices = indices,
                )
                PrimitiveData(base, prim.int("material") ?: 0)
            } ?: emptyList()
            (meshObj.string("name") ?: "Mesh") to primitives
        } ?: emptyList()

        // Nodes + world transforms.
        val nodes = (root["nodes"] as? JsonArray)?.map { it.jsonObject } ?: emptyList()
        val sceneIndex = root.int("scene") ?: 0
        val rootNodes = (root["scenes"] as? JsonArray)?.getOrNull(sceneIndex)?.jsonObject?.get("nodes")?.jsonArray
            ?.mapNotNull { it.jsonPrimitive.intOrNull }
            ?: nodes.indices.filter { i -> nodes.none { it["children"]?.jsonArray?.any { c -> c.jsonPrimitive.intOrNull == i } == true } }

        val subMeshes = mutableListOf<ParsedSubMesh>()
        val visited = HashSet<Int>()
        fun visitNode(nodeIndex: Int, parent: Mat4) {
            if (nodeIndex !in nodes.indices || !visited.add(nodeIndex)) return
            val node = nodes[nodeIndex]
            val local = parseNodeMatrix(node)
            val world = parent * local
            val meshIndex = node.int("mesh")
            if (meshIndex != null && meshIndex in parsedMeshes.indices) {
                val (meshName, primitives) = parsedMeshes[meshIndex]
                val nodeName = node.string("name") ?: meshName
                primitives.forEachIndexed { pi, prim ->
                    subMeshes += ParsedSubMesh(
                        name = if (primitives.size > 1) "$nodeName #${pi + 1}" else nodeName,
                        mesh = prim.mesh.transformed(world),
                        materialIndex = prim.materialIndex.coerceIn(0, materials.lastIndex),
                    )
                }
            }
            node["children"]?.jsonArray?.forEach { child ->
                child.jsonPrimitive.intOrNull?.let { visitNode(it, world) }
            }
        }
        val identity = Mat4.identity()
        if (nodes.isNotEmpty()) {
            rootNodes.forEach { visitNode(it, identity) }
            if (subMeshes.isEmpty()) nodes.indices.forEach { visitNode(it, identity) }
        } else {
            // No node hierarchy: render all mesh primitives directly.
            parsedMeshes.forEach { (meshName, primitives) ->
                primitives.forEachIndexed { pi, prim ->
                    subMeshes += ParsedSubMesh(
                        name = if (primitives.size > 1) "$meshName #${pi + 1}" else meshName,
                        mesh = prim.mesh,
                        materialIndex = prim.materialIndex.coerceIn(0, materials.lastIndex),
                    )
                }
            }
        }
        if (subMeshes.isEmpty()) throw ModelImportException("The model does not contain any triangle geometry")
        return ParsedModel(name = name, format = format, subMeshes = subMeshes, materials = materials, images = images)
    }

    private fun parseNodeMatrix(node: JsonObject): Mat4 {
        val matrix = node["matrix"] as? JsonArray
        if (matrix != null && matrix.size == 16) {
            val vals = matrix.mapNotNull { it.jsonPrimitive.floatOrNull }
            if (vals.size == 16) return Mat4(vals.toFloatArray())
        }
        val t = (node["translation"] as? JsonArray)?.mapNotNull { it.jsonPrimitive.floatOrNull } ?: listOf(0f, 0f, 0f)
        val r = (node["rotation"] as? JsonArray)?.mapNotNull { it.jsonPrimitive.floatOrNull } ?: listOf(0f, 0f, 0f, 1f)
        val s = (node["scale"] as? JsonArray)?.mapNotNull { it.jsonPrimitive.floatOrNull } ?: listOf(1f, 1f, 1f)
        val quat = Mat4.rotationQuaternion(r.getOrElse(0) { 0f }, r.getOrElse(1) { 0f }, r.getOrElse(2) { 0f }, r.getOrElse(3) { 1f })
        return Mat4.translation(t.getOrElse(0) { 0f }, t.getOrElse(1) { 0f }, t.getOrElse(2) { 0f }) *
            quat *
            Mat4.scale(s.getOrElse(0) { 1f }, s.getOrElse(1) { 1f }, s.getOrElse(2) { 1f })
    }

    private fun components(type: String): Int = when (type) {
        "SCALAR" -> 1
        "VEC2" -> 2
        "VEC3" -> 3
        "VEC4" -> 4
        "MAT2" -> 4
        "MAT3" -> 9
        "MAT4" -> 16
        else -> 1
    }

    private fun componentSize(componentType: Int): Int = when (componentType) {
        5120, 5121 -> 1
        5122, 5123 -> 2
        5125, 5126 -> 4
        else -> 4
    }

    private fun decodeDataUri(uri: String): ByteArray {
        val comma = uri.indexOf(',')
        if (comma < 0) throw ModelImportException("Invalid data URI")
        val header = uri.substring(0, comma)
        val payload = uri.substring(comma + 1)
        return if (header.contains(";base64")) {
            runCatching { Base64.getDecoder().decode(payload) }.getOrElse { throw ModelImportException("Invalid base64 data") }
        } else {
            payload.toByteArray(Charsets.UTF_8)
        }
    }

    private fun stripToTriangles(indices: IntArray): IntArray {
        val out = ArrayList<Int>()
        var i = 0
        while (i + 2 < indices.size) {
            if (i % 2 == 0) {
                out.add(indices[i]); out.add(indices[i + 1]); out.add(indices[i + 2])
            } else {
                out.add(indices[i + 1]); out.add(indices[i]); out.add(indices[i + 2])
            }
            i++
        }
        return out.toIntArray()
    }

    private fun fanToTriangles(indices: IntArray): IntArray {
        val out = ArrayList<Int>()
        for (i in 1 until indices.size - 1) {
            out.add(indices[0]); out.add(indices[i]); out.add(indices[i + 1])
        }
        return out.toIntArray()
    }

    private data class BufferView(val buffer: Int, val byteOffset: Int, val byteLength: Int, val byteStride: Int?)
    private data class Accessor(val bufferView: Int?, val byteOffset: Int, val componentType: Int, val normalized: Boolean, val count: Int, val type: String)

    private fun JsonObject.int(key: String): Int? = (this[key] as? JsonPrimitive)?.intOrNull
    private fun JsonObject.float(key: String): Float? = (this[key] as? JsonPrimitive)?.floatOrNull
    private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
    private fun JsonObject.bool(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull

    private fun argbHex(a: Float, r: Float, g: Float, b: Float): String {
        fun c(v: Float): Int = (v.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
        return "#%02X%02X%02X%02X".format(c(a), c(r), c(g), c(b))
    }
}

private fun Mat4.Companion.rotationQuaternion(x: Float, y: Float, z: Float, w: Float): Mat4 {
    val n = sqrt(x * x + y * y + z * z + w * w).coerceAtLeast(1e-6f)
    val qx = x / n; val qy = y / n; val qz = z / n; val qw = w / n
    val xx = qx * qx; val yy = qy * qy; val zz = qz * qz
    val xy = qx * qy; val xz = qx * qz; val yz = qy * qz
    val wx = qw * qx; val wy = qw * qy; val wz = qw * qz
    return Mat4(
        floatArrayOf(
            1f - 2f * (yy + zz), 2f * (xy + wz), 2f * (xz - wy), 0f,
            2f * (xy - wz), 1f - 2f * (xx + zz), 2f * (yz + wx), 0f,
            2f * (xz + wy), 2f * (yz - wx), 1f - 2f * (xx + yy), 0f,
            0f, 0f, 0f, 1f,
        )
    )
}

private object ObjParser {

    fun parse(name: String, bytes: ByteArray): ParsedModel {
        val text = String(bytes, Charsets.UTF_8)
        val positions = ArrayList<Float>()
        val texcoords = ArrayList<Float>()
        val normals = ArrayList<Float>()
        val materialNames = LinkedHashMap<String, Int>()
        val materialTriangles = HashMap<Int, MutableList<Float>>() // flat 24 floats per vertex *3? store per-vertex interleaved 8 floats

        data class Vertex(val x: Float, val y: Float, val z: Float, val u: Float, val v: Float, val nx: Float, val ny: Float, val nz: Float, val hasNormal: Boolean)

        val facesByMaterial = HashMap<Int, MutableList<List<Vertex>>>()
        var currentMaterial = -1

        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            val parts = line.split(Regex("\\s+"))
            when (parts[0]) {
                "v" -> if (parts.size >= 4) {
                    positions += parts[1].toFloatOrNull() ?: 0f
                    positions += parts[2].toFloatOrNull() ?: 0f
                    positions += parts[3].toFloatOrNull() ?: 0f
                }
                "vt" -> if (parts.size >= 3) {
                    texcoords += parts[1].toFloatOrNull() ?: 0f
                    texcoords += parts[2].toFloatOrNull() ?: 0f
                }
                "vn" -> if (parts.size >= 4) {
                    normals += parts[1].toFloatOrNull() ?: 0f
                    normals += parts[2].toFloatOrNull() ?: 0f
                    normals += parts[3].toFloatOrNull() ?: 0f
                }
                "usemtl" -> {
                    val matName = line.removePrefix("usemtl").trim().ifBlank { "Material" }
                    currentMaterial = materialNames.getOrPut(matName) { materialNames.size }
                }
                "f" -> {
                    if (parts.size < 4) continue
                    val face = ArrayList<Vertex>(parts.size - 1)
                    for (i in 1 until parts.size) {
                        val tokens = parts[i].split("/")
                        val vi = parseIndex(tokens.getOrNull(0), positions.size / 3)
                        val ti = tokens.getOrNull(1)?.takeIf { it.isNotEmpty() }?.let { parseIndex(it, texcoords.size / 2) }
                        val ni = tokens.getOrNull(2)?.takeIf { it.isNotEmpty() }?.let { parseIndex(it, normals.size / 3) }
                        if (vi == null) continue
                        val u = if (ti != null && ti * 2 + 1 < texcoords.size) texcoords[ti * 2] else 0f
                        val v = if (ti != null && ti * 2 + 1 < texcoords.size) texcoords[ti * 2 + 1] else 0f
                        val hasN = ni != null && ni * 3 + 2 < normals.size
                        face += Vertex(
                            positions[vi * 3], positions[vi * 3 + 1], positions[vi * 3 + 2],
                            u, v,
                            if (hasN) normals[ni * 3] else 0f,
                            if (hasN) normals[ni * 3 + 1] else 0f,
                            if (hasN) normals[ni * 3 + 2] else 0f,
                            hasN,
                        )
                    }
                    if (face.size >= 3) {
                        val key = if (currentMaterial >= 0) currentMaterial else 0
                        val list = facesByMaterial.getOrPut(key) { mutableListOf() }
                        for (i in 1 until face.size - 1) {
                            list += listOf(face[0], face[i], face[i + 1])
                        }
                    }
                }
            }
        }
        if (facesByMaterial.isEmpty()) throw ModelImportException("The OBJ file does not contain any faces")
        val materials = if (materialNames.isEmpty()) {
            listOf(ParsedMaterial(name = "OBJ Material"))
        } else {
            materialNames.keys.map { ParsedMaterial(name = it, baseColor = "#FFCCCCCC", metallic = 0.05f, roughness = 0.6f) }
        }
        val subMeshes = facesByMaterial.entries.sortedBy { it.key }.map { (matIndex, triangles) ->
            val vertexCount = triangles.size * 3
            val pos = FloatArray(vertexCount * 3)
            val uv = FloatArray(vertexCount * 2)
            val normalsOut = FloatArray(vertexCount * 3)
            var anyNormals = false
            triangles.forEachIndexed { tri, verts ->
                verts.forEachIndexed { k, v ->
                    val idx = tri * 3 + k
                    pos[idx * 3] = v.x; pos[idx * 3 + 1] = v.y; pos[idx * 3 + 2] = v.z
                    uv[idx * 2] = v.u; uv[idx * 2 + 1] = v.v
                    if (v.hasNormal) {
                        normalsOut[idx * 3] = v.nx; normalsOut[idx * 3 + 1] = v.ny; normalsOut[idx * 3 + 2] = v.nz
                        anyNormals = true
                    }
                }
            }
            val indices = IntArray(vertexCount) { it }
            val computed = if (anyNormals) normalsOut else MeshBuilder.computeSmoothNormals(pos, indices)
            ParsedSubMesh(
                name = materials.getOrNull(matIndex)?.name ?: "OBJ Mesh",
                mesh = MeshData(pos, computed, uv, indices),
                materialIndex = matIndex.coerceIn(0, materials.lastIndex),
            )
        }
        return ParsedModel(name = name, format = "OBJ", subMeshes = subMeshes, materials = materials, images = emptyList())
    }

    private fun parseIndex(token: String?, count: Int): Int? {
        val raw = token?.toIntOrNull() ?: return null
        if (count <= 0) return null
        val idx = if (raw < 0) count + raw else raw - 1
        return idx.takeIf { it in 0 until count }
    }
}

private object StlParser {

    fun parse(name: String, bytes: ByteArray): ParsedModel {
        if (bytes.size < 15) throw ModelImportException("Invalid STL file")
        val binaryCount = if (bytes.size >= 84) {
            ByteBuffer.wrap(bytes, 80, 4).order(ByteOrder.LITTLE_ENDIAN).int
        } else -1
        val looksBinary = binaryCount >= 0 && 84L + binaryCount.toLong() * 50L == bytes.size.toLong()
        return if (looksBinary) parseBinary(name, bytes, binaryCount) else parseAscii(name, bytes)
    }

    private fun parseBinary(name: String, bytes: ByteArray, count: Int): ParsedModel {
        if (count <= 0 || count > 8_000_000) throw ModelImportException("Invalid STL triangle count")
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val pos = FloatArray(count * 9)
        val nrm = FloatArray(count * 9)
        var cursor = 84
        for (t in 0 until count) {
            val nx = bb.getFloat(cursor); val ny = bb.getFloat(cursor + 4); val nz = bb.getFloat(cursor + 8)
            cursor += 12
            var validNormal = nx * nx + ny * ny + nz * nz > 1e-8f
            for (v in 0 until 3) {
                val x = bb.getFloat(cursor); val y = bb.getFloat(cursor + 4); val z = bb.getFloat(cursor + 8)
                cursor += 12
                pos[(t * 3 + v) * 3] = x
                pos[(t * 3 + v) * 3 + 1] = y
                pos[(t * 3 + v) * 3 + 2] = z
                nrm[(t * 3 + v) * 3] = nx
                nrm[(t * 3 + v) * 3 + 1] = ny
                nrm[(t * 3 + v) * 3 + 2] = nz
            }
            cursor += 2 // attribute byte count
            if (!validNormal) validNormal = false
        }
        val indices = IntArray(count * 3) { it }
        val finalNormals = if (hasValidNormals(nrm)) nrm else MeshBuilder.computeSmoothNormals(pos, indices)
        val mesh = MeshData(pos, finalNormals, FloatArray(count * 3 * 2), indices)
        return ParsedModel(
            name = name, format = "STL",
            subMeshes = listOf(ParsedSubMesh(name, mesh, 0)),
            materials = listOf(ParsedMaterial(name = "STL Material", baseColor = "#FFBFC6D6", metallic = 0.1f, roughness = 0.55f)),
            images = emptyList(),
        )
    }

    private fun hasValidNormals(normals: FloatArray): Boolean {
        var i = 0
        while (i < normals.size) {
            if (normals[i] * normals[i] + normals[i + 1] * normals[i + 1] + normals[i + 2] * normals[i + 2] > 1e-6f) return true
            i += 3
        }
        return false
    }

    private fun parseAscii(name: String, bytes: ByteArray): ParsedModel {
        val text = String(bytes, Charsets.UTF_8)
        val pos = ArrayList<Float>()
        val nrm = ArrayList<Float>()
        var currentNormal: Triple<Float, Float, Float>? = null
        var facetVerts = ArrayList<Float>()
        fun flushFacet() {
            if (facetVerts.size == 9) {
                val n = currentNormal
                val computed = if (n != null) n else computeTriangleNormal(facetVerts)
                for (v in 0 until 3) {
                    pos.add(facetVerts[v * 3]); pos.add(facetVerts[v * 3 + 1]); pos.add(facetVerts[v * 3 + 2])
                    nrm.add(computed.first); nrm.add(computed.second); nrm.add(computed.third)
                }
            }
            facetVerts = ArrayList()
        }
        for (rawLine in text.lineSequence()) {
            val parts = rawLine.trim().split(Regex("\\s+"))
            when (parts.getOrNull(0)) {
                "facet" -> {
                    flushFacet()
                    if (parts.getOrNull(1) == "normal" && parts.size >= 5) {
                        currentNormal = Triple(
                            parts[2].toFloatOrNull() ?: 0f,
                            parts[3].toFloatOrNull() ?: 0f,
                            parts[4].toFloatOrNull() ?: 0f,
                        )
                    }
                }
                "vertex" -> if (parts.size >= 4) {
                    facetVerts.add(parts[1].toFloatOrNull() ?: 0f)
                    facetVerts.add(parts[2].toFloatOrNull() ?: 0f)
                    facetVerts.add(parts[3].toFloatOrNull() ?: 0f)
                }
                "endfacet" -> flushFacet()
            }
        }
        flushFacet()
        if (pos.isEmpty()) throw ModelImportException("The STL file does not contain any triangles")
        val count = pos.size / 3
        val mesh = MeshData(pos.toFloatArray(), nrm.toFloatArray(), FloatArray(count * 2), IntArray(count) { it })
        return ParsedModel(
            name = name, format = "STL",
            subMeshes = listOf(ParsedSubMesh(name, mesh, 0)),
            materials = listOf(ParsedMaterial(name = "STL Material", baseColor = "#FFBFC6D6", metallic = 0.1f, roughness = 0.55f)),
            images = emptyList(),
        )
    }

    private fun computeTriangleNormal(v: List<Float>): Triple<Float, Float, Float> {
        val ax = v[3] - v[0]; val ay = v[4] - v[1]; val az = v[5] - v[2]
        val bx = v[6] - v[0]; val by = v[7] - v[1]; val bz = v[8] - v[2]
        var nx = ay * bz - az * by
        var ny = az * bx - ax * bz
        var nz = ax * by - ay * bx
        val len = sqrt(nx * nx + ny * ny + nz * nz)
        if (len > 1e-7f) { nx /= len; ny /= len; nz /= len } else { nx = 0f; ny = 1f; nz = 0f }
        return Triple(nx, ny, nz)
    }
}
