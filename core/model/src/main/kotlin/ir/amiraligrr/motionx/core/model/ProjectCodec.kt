package ir.amiraligrr.motionx.core.model

import kotlinx.serialization.json.Json

/**
 * Versioned JSON codec for project documents. Room stores project metadata for fast
 * listing, while the full document lives in this format so new features can extend
 * the schema without rewriting database columns.
 */
object ProjectCodec {

    val json: Json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
        prettyPrint = false
        isLenient = false
        explicitNulls = false
    }

    fun encode(project: MotionXProject): String = json.encodeToString(MotionXProject.serializer(), project)

    fun decode(raw: String): MotionXProject {
        val decoded = json.decodeFromString(MotionXProject.serializer(), raw)
        return migrate(decoded)
    }

    fun decodeOrNull(raw: String?): MotionXProject? {
        if (raw.isNullOrBlank()) return null
        return runCatching { decode(raw) }.getOrNull()
    }

    private fun migrate(project: MotionXProject): MotionXProject {
        // Schema v1 is the initial public format. Future migrations append here and
        // upgrade the version after applying each step.
        return project
    }

    fun encodeEffect(effect: EffectInstance): String =
        json.encodeToString(EffectInstance.serializer(), effect)

    fun decodeEffect(raw: String): EffectInstance =
        json.decodeFromString(EffectInstance.serializer(), raw)
}
