package ir.amiraligrr.motionx.engine.three.assets

import ir.amiraligrr.motionx.core.model.SceneObject3D
import ir.amiraligrr.motionx.core.model.Transform3D

enum class ThreeAssetCategory(val id: String, val label: String) {
    CHARACTERS("characters", "Characters"),
    VEHICLES("vehicles", "Vehicles"),
    ARCHITECTURE("architecture", "Architecture"),
    FURNITURE("furniture", "Furniture"),
    ELECTRONICS("electronics", "Electronics"),
    ANIMALS("animals", "Animals"),
    NATURE("nature", "Nature"),
    ABSTRACT("abstract", "Abstract objects"),
    DECORATIVE("decorative", "Decorative objects"),
    TYPOGRAPHY("typography", "3D typography"),
    ICONS("icons", "Icons"),
    PROPS("props", "Props"),
}

data class ThreeCatalogItem(
    val id: String,
    val name: String,
    val category: ThreeAssetCategory,
    val description: String,
    val author: String,
    val license: String,
    val licenseUrl: String,
    val attribution: String,
    val pageUrl: String,
    val thumbnailUrl: String,
    val downloadUrl: String,
    val format: String = "GLB",
    val approxBytes: Long = 0L,
    val featured: Boolean = false,
    val trending: Boolean = false,
    val popularity: Int = 0,
    val addedOrder: Int = 0,
    val tags: List<String> = emptyList(),
)

/**
 * Explore 3D online catalog. Every entry is a real, publicly hosted glTF 2.0 sample
 * from the KhronosGroup/glTF-Sample-Assets repository (official GitHub distribution)
 * with explicit license and attribution metadata. Downloads are cached locally and
 * work offline afterwards. No access restrictions are bypassed.
 */
object ThreeAssetCatalog {

    private const val BASE = "https://raw.githubusercontent.com/KhronosGroup/glTF-Sample-Assets/main/Models"
    private const val CC0 = "CC0-1.0"
    private const val CC0_URL = "https://creativecommons.org/publicdomain/zero/1.0/"
    private const val CCBY = "CC-BY-4.0"
    private const val CCBY_URL = "https://creativecommons.org/licenses/by/4.0/"

    private fun model(
        name: String,
        title: String,
        category: ThreeAssetCategory,
        description: String,
        license: String,
        licenseUrl: String,
        attribution: String,
        approxBytes: Long,
        screenshot: String = "screenshot/screenshot.png",
        featured: Boolean = false,
        trending: Boolean = false,
        popularity: Int = 0,
        addedOrder: Int = 0,
        tags: List<String> = emptyList(),
    ) = ThreeCatalogItem(
        id = name.lowercase(),
        name = title,
        category = category,
        description = description,
        author = attribution.substringBefore(" (").substringBefore(" —"),
        license = license,
        licenseUrl = licenseUrl,
        attribution = attribution,
        pageUrl = "https://github.com/KhronosGroup/glTF-Sample-Assets/tree/main/Models/$name",
        thumbnailUrl = "$BASE/$name/$screenshot",
        downloadUrl = "$BASE/$name/glTF-Binary/$name.glb",
        approxBytes = approxBytes,
        featured = featured,
        trending = trending,
        popularity = popularity,
        addedOrder = addedOrder,
        tags = tags,
    )

    val items: List<ThreeCatalogItem> = listOf(
        model(
            "Fox", "Fox", ThreeAssetCategory.ANIMALS,
            "Low-poly stylised fox with multiple animation cycles and rich material shading.",
            CC0, CC0_URL, "PixelMannen (CC0-1.0), tomkranis (CC-BY-4.0), AsoboStudio & scurest (CC-BY-4.0) — Khronos glTF Sample Assets",
            162_852L, "screenshot/screenshot.jpg", featured = true, trending = true, popularity = 96, addedOrder = 1,
            tags = listOf("animal", "low-poly", "character"),
        ),
        model(
            "CesiumMan", "Cesium Man", ThreeAssetCategory.CHARACTERS,
            "Rigged human figure with a walking animation and PBR material — great for scale reference.",
            CCBY, CCBY_URL, "Cesium (CC-BY-4.0) — Khronos glTF Sample Assets",
            438_044L, "screenshot/screenshot.png", featured = true, trending = true, popularity = 88, addedOrder = 2,
            tags = listOf("character", "rigged", "human"),
        ),
        model(
            "ToyCar", "Toy Car", ThreeAssetCategory.VEHICLES,
            "Detailed toy car with glossy paint, clear glass and metal accents.",
            CC0, CC0_URL, "Khronos glTF Sample Assets contributors (CC0-1.0)",
            5_422_412L, "screenshot/screenshot.png", featured = true, trending = true, popularity = 92, addedOrder = 3,
            tags = listOf("vehicle", "car", "toy"),
        ),
        model(
            "BoomBox", "Boom Box", ThreeAssetCategory.ELECTRONICS,
            "Retro boombox with speaker grille, buttons and glossy PBR surfaces.",
            CC0, CC0_URL, "Khronos glTF Sample Assets contributors (CC0-1.0)",
            10_614_184L, "screenshot/screenshot.png", trending = true, popularity = 84, addedOrder = 4,
            tags = listOf("electronics", "audio", "retro"),
        ),
        model(
            "AntiqueCamera", "Antique Camera", ThreeAssetCategory.ELECTRONICS,
            "Vintage bellows camera with leather, brass and glass materials.",
            CC0, CC0_URL, "Khronos glTF Sample Assets contributors (CC0-1.0)",
            17_540_348L, "screenshot/screenshot.png", featured = true, popularity = 80, addedOrder = 5,
            tags = listOf("camera", "vintage", "electronics"),
        ),
        model(
            "WaterBottle", "Water Bottle", ThreeAssetCategory.PROPS,
            "Refractive water bottle with cap and label textures, ideal for product shots.",
            CC0, CC0_URL, "Khronos glTF Sample Assets contributors (CC0-1.0)",
            8_966_700L, "screenshot/screenshot.png", popularity = 78, addedOrder = 6,
            tags = listOf("prop", "product", "bottle"),
        ),
        model(
            "Lantern", "Lantern", ThreeAssetCategory.DECORATIVE,
            "Ornate sci-fi lantern with emissive glowing core — pairs beautifully with Glow and Bloom.",
            CC0, CC0_URL, "Khronos glTF Sample Assets contributors (CC0-1.0)",
            9_564_264L, "screenshot/screenshot.png", featured = true, trending = true, popularity = 90, addedOrder = 7,
            tags = listOf("lantern", "decorative", "emissive"),
        ),
        model(
            "Avocado", "Avocado", ThreeAssetCategory.NATURE,
            "Sliced avocado with detailed skin and flesh textures.",
            CC0, CC0_URL, "Khronos glTF Sample Assets contributors (CC0-1.0)",
            8_110_040L, "screenshot/screenshot.png", popularity = 72, addedOrder = 8,
            tags = listOf("nature", "food", "organic"),
        ),
        model(
            "BarramundiFish", "Barramundi Fish", ThreeAssetCategory.ANIMALS,
            "Highly detailed fish scan with realistic scales and PBR textures.",
            CC0, CC0_URL, "Khronos glTF Sample Assets contributors (CC0-1.0)",
            12_488_144L, "screenshot/screenshot.png", popularity = 70, addedOrder = 9,
            tags = listOf("animal", "fish", "scan"),
        ),
    )

    fun item(id: String): ThreeCatalogItem? = items.firstOrNull { it.id == id }

    fun categories(): List<ThreeAssetCategory> = ThreeAssetCategory.entries
}
