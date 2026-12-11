package ir.amiraligrr.motionx.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import ir.amiraligrr.motionx.core.data.AppLanguage
import ir.amiraligrr.motionx.core.data.AppSettings
import ir.amiraligrr.motionx.core.data.EntitlementRepository
import ir.amiraligrr.motionx.core.data.SettingsRepository
import ir.amiraligrr.motionx.core.data.ThemeMode
import ir.amiraligrr.motionx.core.data.isActive
import ir.amiraligrr.motionx.core.model.ExportResolution
import ir.amiraligrr.motionx.core.model.PremiumState
import ir.amiraligrr.motionx.core.model.VideoCodec
import ir.amiraligrr.motionx.core.model.WatermarkCorner
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val premium: PremiumState = PremiumState(),
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    entitlementRepository: EntitlementRepository,
) : ViewModel() {

    val state: StateFlow<SettingsUiState> = combine(
        settingsRepository.settings,
        entitlementRepository.premiumState,
    ) { settings, premium ->
        SettingsUiState(settings = settings, premium = premium)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun setTheme(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { settingsRepository.setLanguage(language) }
    }

    fun setWatermarkCorner(corner: WatermarkCorner) {
        viewModelScope.launch { settingsRepository.setWatermarkCorner(corner) }
    }

    fun setExportDefaults(resolution: ExportResolution, fps: Int, codec: VideoCodec) {
        viewModelScope.launch { settingsRepository.setExportDefaults(resolution, fps, codec) }
    }

    fun setAutoSave(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoSave(enabled) }
    }

    fun setAiConsent(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setRemoteAiConsent(enabled) }
    }

    fun setAnalytics(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAnalyticsEnabled(enabled) }
    }

    fun premiumActive(): Boolean = state.value.premium.isActive()
}
