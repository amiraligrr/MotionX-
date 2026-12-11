package ir.amiraligrr.motionx.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import ir.amiraligrr.motionx.core.model.ExportResolution
import ir.amiraligrr.motionx.core.model.VideoCodec
import ir.amiraligrr.motionx.core.model.WatermarkCorner
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

enum class ThemeMode { SYSTEM, DARK, LIGHT }

enum class AppLanguage(val tag: String) {
    SYSTEM(""),
    PERSIAN("fa"),
    ENGLISH("en"),
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val watermarkCorner: WatermarkCorner = WatermarkCorner.BOTTOM_END,
    val defaultResolution: ExportResolution = ExportResolution.P1080,
    val defaultFps: Int = 30,
    val defaultCodec: VideoCodec = VideoCodec.H264,
    val autoSave: Boolean = true,
    val remoteAiConsent: Boolean = false,
    val analyticsEnabled: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val hapticsEnabled: Boolean = true,
)

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setLanguage(language: AppLanguage)
    suspend fun setWatermarkCorner(corner: WatermarkCorner)
    suspend fun setExportDefaults(resolution: ExportResolution, fps: Int, codec: VideoCodec)
    suspend fun setAutoSave(enabled: Boolean)
    suspend fun setRemoteAiConsent(enabled: Boolean)
    suspend fun setAnalyticsEnabled(enabled: Boolean)
    suspend fun setOnboardingCompleted(enabled: Boolean)
}

@Singleton
class DefaultSettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) : SettingsRepository {

    override val settings: Flow<AppSettings> = context.settingsStore.data
        .catch { error -> if (error is IOException) emit(androidx.datastore.preferences.core.emptyPreferences()) else throw error }
        .map { prefs ->
            AppSettings(
                themeMode = prefs[Keys.THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.DARK,
                language = prefs[Keys.LANGUAGE]?.let { tag ->
                    AppLanguage.entries.firstOrNull { it.tag == tag }
                } ?: AppLanguage.SYSTEM,
                watermarkCorner = prefs[Keys.WATERMARK]?.let {
                    runCatching { WatermarkCorner.valueOf(it) }.getOrNull()
                } ?: WatermarkCorner.BOTTOM_END,
                defaultResolution = prefs[Keys.RESOLUTION]?.let {
                    runCatching { ExportResolution.valueOf(it) }.getOrNull()
                } ?: ExportResolution.P1080,
                defaultFps = prefs[Keys.FPS] ?: 30,
                defaultCodec = prefs[Keys.CODEC]?.let {
                    runCatching { VideoCodec.valueOf(it) }.getOrNull()
                } ?: VideoCodec.H264,
                autoSave = prefs[Keys.AUTOSAVE] ?: true,
                remoteAiConsent = prefs[Keys.AI_CONSENT] ?: false,
                analyticsEnabled = prefs[Keys.ANALYTICS] ?: false,
                onboardingCompleted = prefs[Keys.ONBOARDING] ?: false,
                hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            )
        }

    override suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsStore.edit { it[Keys.THEME] = mode.name }
    }

    override suspend fun setLanguage(language: AppLanguage) {
        context.settingsStore.edit { it[Keys.LANGUAGE] = language.tag }
    }

    override suspend fun setWatermarkCorner(corner: WatermarkCorner) {
        context.settingsStore.edit { it[Keys.WATERMARK] = corner.name }
    }

    override suspend fun setExportDefaults(resolution: ExportResolution, fps: Int, codec: VideoCodec) {
        context.settingsStore.edit {
            it[Keys.RESOLUTION] = resolution.name
            it[Keys.FPS] = fps
            it[Keys.CODEC] = codec.name
        }
    }

    override suspend fun setAutoSave(enabled: Boolean) {
        context.settingsStore.edit { it[Keys.AUTOSAVE] = enabled }
    }

    override suspend fun setRemoteAiConsent(enabled: Boolean) {
        context.settingsStore.edit { it[Keys.AI_CONSENT] = enabled }
    }

    override suspend fun setAnalyticsEnabled(enabled: Boolean) {
        context.settingsStore.edit { it[Keys.ANALYTICS] = enabled }
    }

    override suspend fun setOnboardingCompleted(enabled: Boolean) {
        context.settingsStore.edit { it[Keys.ONBOARDING] = enabled }
    }

    private object Keys {
        val THEME = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language_tag")
        val WATERMARK = stringPreferencesKey("watermark_corner")
        val RESOLUTION = stringPreferencesKey("export_resolution")
        val FPS = intPreferencesKey("export_fps")
        val CODEC = stringPreferencesKey("export_codec")
        val AUTOSAVE = booleanPreferencesKey("autosave")
        val AI_CONSENT = booleanPreferencesKey("ai_remote_consent")
        val ANALYTICS = booleanPreferencesKey("analytics_enabled")
        val ONBOARDING = booleanPreferencesKey("onboarding_completed")
        val HAPTICS = booleanPreferencesKey("haptics")
    }
}
