package ir.amiraligrr.motionx.engine.three.io

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import ir.amiraligrr.motionx.core.model.Material3D
import ir.amiraligrr.motionx.core.model.ModelAsset3D
import ir.amiraligrr.motionx.core.model.Transform3D
import ir.amiraligrr.motionx.engine.three.scene.MeshData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class ImportedModelFile(
    val id: String,
    val displayName: String,
    val file: File,
    val parsed: ParsedModel,
    val textureFiles: List<File?>,
    val byteSize: Long,
)

/**
 * On-device model import storage. Files are copied into app-private storage so
 * projects keep working if the original SAF document is moved. Texture images
 * embedded in GLB/glTF files are extracted next to the model and referenced by
 * PBR material slots.
 */
class ModelFileStore(private val context: Context) {

    val modelsRoot: File get() = File(context.filesDir, "models").apply { mkdirs() }

    suspend fun importFromUri(uri: Uri, displayName: String): ImportedModelFile = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw ModelImportException("Could not open the selected file")
        importBytes(bytes, displayName, null)
    }

    suspend fun importFromFile(file: File, displayName: String, sourceId: String? = null): ImportedModelFile =
        withContext(Dispatchers.IO) {
            if (!file.exists()) throw ModelImportException("Downloaded file is missing")
            if (file.length() > ModelParsers.MAX_BYTES) throw ModelImportException("File is larger than 200 MB")
            importBytes(file.readBytes(), displayName, sourceId)
        }

    private fun importBytes(bytes: ByteArray, displayName: String, sourceId: String?): ImportedModelFile {
        if (bytes.isEmpty()) throw ModelImportException("The selected file is empty")
        if (bytes.size > ModelParsers.MAX_BYTES) throw ModelImportException("File is larger than 200 MB")
        val parsed = ModelParsers.parse(displayName, bytes)
        val safeName = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_").take(60).ifBlank { "model.glb" }
        val id = sourceId?.let { "dl-${it.replace(Regex("[^A-Za-z0-9_-]"), "_")}" }
            ?: "mdl-${UUID.randomUUID().toString().take(10)}"
        val dir = File(modelsRoot, id).apply { mkdirs() }
        val modelFile = File(dir, safeName)
        FileOutputStream(modelFile).use { it.write(bytes) }
        val textureFiles = parsed.images.mapIndexed { index, image ->
            if (image.bytes.isEmpty()) null else {
                val ext = when {
                    image.mimeType.contains("jpeg") || image.mimeType.contains("jpg") -> "jpg"
                    image.mimeType.contains("webp") -> "webp"
                    else -> "png"
                }
                val out = File(dir, "tex_${index}_${image.name.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24)}.$ext")
                FileOutputStream(out).use { it.write(image.bytes) }
                out
            }
        }
        return ImportedModelFile(id, displayName, modelFile, parsed, textureFiles, bytes.size.toLong())
    }

    /** Reads only image dimensions for texture diagnostics without decoding full bitmaps. */
    fun textureDimensions(file: File?): Pair<Int, Int>? {
        if (file == null || !file.exists()) return null
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, opts)
        return if (opts.outWidth > 0 && opts.outHeight > 0) opts.outWidth to opts.outHeight else null
    }

    fun buildAssetAndMaterials(
        imported: ImportedModelFile,
        license: String = "",
        attribution: String = "",
        sourceUrl: String? = null,
    ): Pair<ModelAsset3D, List<Material3D>> {
        val materials = imported.parsed.materials.mapIndexed { index, mat ->
            Material3D(
                id = "${imported.id}-m$index",
                name = mat.name,
                baseColor = mat.baseColor,
                metallic = mat.metallic,
                roughness = mat.roughness,
                emission = mat.emission.coerceIn(0f, 4f),
                emissionColor = mat.emissionColor,
                opacity = mat.opacity,
                baseColorMapUri = mat.baseColorImage?.let { imported.textureFiles.getOrNull(it)?.absolutePath },
                normalMapUri = mat.normalImage?.let { imported.textureFiles.getOrNull(it)?.absolutePath },
                roughnessMapUri = mat.roughnessImage?.let { imported.textureFiles.getOrNull(it)?.absolutePath },
                metallicMapUri = mat.metallicImage?.let { imported.textureFiles.getOrNull(it)?.absolutePath },
                emissiveMapUri = mat.emissiveImage?.let { imported.textureFiles.getOrNull(it)?.absolutePath },
            )
        }
        val asset = ModelAsset3D(
            id = imported.id,
            name = imported.displayName.substringBeforeLast('.').ifBlank { imported.displayName },
            uri = imported.file.absolutePath,
            format = imported.parsed.format,
            byteSize = imported.byteSize,
            triangleCount = imported.parsed.triangleCount,
            vertexCount = imported.parsed.vertexCount,
            materialIds = materials.map { it.id },
            license = license,
            attribution = attribution,
            sourceUrl = sourceUrl,
            importedAtMs = System.currentTimeMillis(),
        )
        return asset to materials
    }

    fun suggestedTransform(parsed: ParsedModel): Transform3D {
        var minX = Float.MAX_VALUE; var minY = Float.MAX_VALUE; var minZ = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE; var maxY = -Float.MAX_VALUE; var maxZ = -Float.MAX_VALUE
        parsed.subMeshes.forEach { sub ->
            val b = sub.mesh.bounds()
            if (b.minX < minX) minX = b.minX; if (b.minY < minY) minY = b.minY; if (b.minZ < minZ) minZ = b.minZ
            if (b.maxX > maxX) maxX = b.maxX; if (b.maxY > maxY) maxY = b.maxY; if (b.maxZ > maxZ) maxZ = b.maxZ
        }
        if (minX > maxX) return Transform3D(posY = 0.5f)
        val sizeX = maxX - minX; val sizeY = maxY - minY; val sizeZ = maxZ - minZ
        val maxDim = maxOf(sizeX, sizeY, sizeZ).coerceAtLeast(0.001f)
        val fit = 2.2f / maxDim
        val cx = (minX + maxX) * 0.5f
        val cz = (minZ + maxZ) * 0.5f
        return Transform3D(
            posX = -cx * fit,
            posY = 0.35f - minY * fit,
            posZ = -cz * fit,
            scaleX = fit,
            scaleY = fit,
            scaleZ = fit,
        )
    }

    companion object {
        fun resolveModelFile(uri: String): File {
            val path = if (uri.startsWith("file://")) Uri.parse(uri).path ?: uri.removePrefix("file://") else uri
            return File(path)
        }
    }
}

data class CachedParsedModel(
    val parsed: ParsedModel,
    val bounds: MeshData.Bounds,
)

/** In-memory parsed geometry cache shared between preview renderer and exporter. */
object ModelAssetCache {
    private val cache = ConcurrentHashMap<String, CachedParsedModel>()

    fun put(modelId: String, parsed: ParsedModel) {
        val subMeshes = parsed.subMeshes
        var minX = Float.MAX_VALUE; var minY = Float.MAX_VALUE; var minZ = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE; var maxY = -Float.MAX_VALUE; var maxZ = -Float.MAX_VALUE
        subMeshes.forEach { sub ->
            val b = sub.mesh.bounds()
            if (b.minX < minX) minX = b.minX; if (b.minY < minY) minY = b.minY; if (b.minZ < minZ) minZ = b.minZ
            if (b.maxX > maxX) maxX = b.maxX; if (b.maxY > maxY) maxY = b.maxY; if (b.maxZ > maxZ) maxZ = b.maxZ
        }
        val bounds = if (minX > maxX) MeshData.Bounds(0f, 0f, 0f, 0f, 0f, 0f)
        else MeshData.Bounds(minX, minY, minZ, maxX, maxY, maxZ)
        cache[modelId] = CachedParsedModel(parsed, bounds)
    }

    fun get(modelId: String): CachedParsedModel? = cache[modelId]

    fun remove(modelId: String) {
        cache.remove(modelId)
    }

    fun clear() = cache.clear()

    suspend fun load(model: ModelAsset3D): CachedParsedModel? = withContext(Dispatchers.IO) {
        cache[model.id]?.let { return@withContext it }
        val cached = runCatching {
            val file = ModelFileStore.resolveModelFile(model.uri)
            if (!file.exists()) return@runCatching null
            val displayName = file.name.ifBlank { model.name + "." + model.format.lowercase() }
            val parsed = ModelParsers.parse(displayName, file.readBytes())
            put(model.id, parsed)
            cache[model.id]
        }.getOrNull()
        cached
    }
}
