package ir.amiraligrr.motionx.feature.settings

import android.app.Activity
import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.amiraligrr.motionx.core.data.AppLanguage
import ir.amiraligrr.motionx.core.data.ThemeMode
import ir.amiraligrr.motionx.core.data.isActive
import ir.amiraligrr.motionx.core.designsystem.components.MotionXAttribution
import ir.amiraligrr.motionx.core.designsystem.components.MotionXBackdrop
import ir.amiraligrr.motionx.core.designsystem.components.MotionXChip
import ir.amiraligrr.motionx.core.designsystem.components.PremiumBadge
import ir.amiraligrr.motionx.core.model.ExportResolution
import ir.amiraligrr.motionx.core.model.VideoCodec
import ir.amiraligrr.motionx.core.model.WatermarkCorner

@Composable
fun SettingsRoute(
    onOpenPremium: () -> Unit,
    onOpenAbout: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    SettingsScreen(
        state = state,
        onTheme = viewModel::setTheme,
        onLanguage = { language ->
            viewModel.setLanguage(language)
            applyLanguage(context, language)
        },
        onWatermarkCorner = viewModel::setWatermarkCorner,
        onAutoSave = viewModel::setAutoSave,
        onExportDefaults = viewModel::setExportDefaults,
        onAiConsent = viewModel::setAiConsent,
        onAnalytics = viewModel::setAnalytics,
        onOpenPremium = onOpenPremium,
        onOpenAbout = onOpenAbout,
    )
}

private fun applyLanguage(context: Context, language: AppLanguage) {
    val locales = if (language == AppLanguage.SYSTEM) {
        LocaleListCompat.getEmptyLocaleList()
    } else {
        LocaleListCompat.forLanguageTags(language.tag)
    }
    AppCompatDelegate.setApplicationLocales(locales)
    (context as? Activity)?.recreate()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onTheme: (ThemeMode) -> Unit,
    onLanguage: (AppLanguage) -> Unit,
    onWatermarkCorner: (WatermarkCorner) -> Unit,
    onAutoSave: (Boolean) -> Unit,
    onExportDefaults: (ExportResolution, Int, VideoCodec) -> Unit,
    onAiConsent: (Boolean) -> Unit,
    onAnalytics: (Boolean) -> Unit,
    onOpenPremium: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val context = LocalContext.current
    val version = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0.1.0"
        }.getOrDefault("0.1.0")
    }
    var showPrivacy by remember { mutableStateOf(false) }
    var showAi by remember { mutableStateOf(false) }
    val premium = state.premium.isActive()

    if (showPrivacy) {
        AlertDialog(
            onDismissRequest = { showPrivacy = false },
            title = { Text(stringResource(R.string.settings_privacy_policy)) },
            text = { Text(stringResource(R.string.settings_privacy_body), style = MaterialTheme.typography.bodySmall) },
            confirmButton = {
                TextButton(onClick = { showPrivacy = false }) { Text(stringResource(R.string.settings_close)) }
            },
        )
    }
    if (showAi) {
        AlertDialog(
            onDismissRequest = { showAi = false },
            title = { Text(stringResource(R.string.settings_ai_disclosure)) },
            text = { Text(stringResource(R.string.settings_ai_body), style = MaterialTheme.typography.bodySmall) },
            confirmButton = {
                TextButton(onClick = { showAi = false }) { Text(stringResource(R.string.settings_close)) }
            },
        )
    }

    MotionXBackdrop(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineMedium)
            }
        }
        item {
            SettingsCard(stringResource(R.string.settings_appearance)) {
                SettingLabel(stringResource(R.string.settings_theme))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        MotionXChip(
                            text = stringResource(
                                when (mode) {
                                    ThemeMode.SYSTEM -> R.string.settings_theme_system
                                    ThemeMode.DARK -> R.string.settings_theme_dark
                                    ThemeMode.LIGHT -> R.string.settings_theme_light
                                }
                            ),
                            selected = state.settings.themeMode == mode,
                            onClick = { onTheme(mode) },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                SettingLabel(stringResource(R.string.settings_language))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppLanguage.entries.forEach { language ->
                        MotionXChip(
                            text = stringResource(
                                when (language) {
                                    AppLanguage.SYSTEM -> R.string.settings_language_system
                                    AppLanguage.PERSIAN -> R.string.settings_language_fa
                                    AppLanguage.ENGLISH -> R.string.settings_language_en
                                }
                            ),
                            selected = state.settings.language == language,
                            onClick = { onLanguage(language) },
                        )
                    }
                }
            }
        }
        item {
            SettingsCard(stringResource(R.string.settings_editing)) {
                SettingLabel(stringResource(R.string.settings_watermark))
                Text(
                    stringResource(R.string.settings_watermark_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    WatermarkCorner.entries.forEach { corner ->
                        MotionXChip(
                            text = stringResource(
                                when (corner) {
                                    WatermarkCorner.TOP_START -> R.string.settings_corner_top_start
                                    WatermarkCorner.TOP_END -> R.string.settings_corner_top_end
                                    WatermarkCorner.BOTTOM_START -> R.string.settings_corner_bottom_start
                                    WatermarkCorner.BOTTOM_END -> R.string.settings_corner_bottom_end
                                }
                            ),
                            selected = state.settings.watermarkCorner == corner,
                            onClick = { onWatermarkCorner(corner) },
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                SettingToggle(
                    title = stringResource(R.string.settings_autosave),
                    description = stringResource(R.string.settings_autosave_desc),
                    checked = state.settings.autoSave,
                    onChange = onAutoSave,
                )
            }
        }
        item {
            SettingsCard(stringResource(R.string.settings_export_defaults)) {
                SettingLabel(stringResource(R.string.settings_resolution))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExportResolution.entries.forEach { resolution ->
                        val locked = resolution != ExportResolution.P1080 && !premium
                        MotionXChip(
                            text = if (locked) "${resolution.label} 🔒" else resolution.label,
                            selected = state.settings.defaultResolution == resolution,
                            onClick = {
                                if (!locked) {
                                    onExportDefaults(resolution, state.settings.defaultFps, state.settings.defaultCodec)
                                }
                            },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                SettingLabel(stringResource(R.string.settings_fps))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(24, 25, 30, 50, 60).forEach { fps ->
                        MotionXChip(
                            text = "$fps",
                            selected = state.settings.defaultFps == fps,
                            onClick = {
                                onExportDefaults(state.settings.defaultResolution, fps, state.settings.defaultCodec)
                            },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                SettingLabel(stringResource(R.string.settings_codec))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MotionXChip(
                        text = "H.264",
                        selected = state.settings.defaultCodec == VideoCodec.H264,
                        onClick = {
                            onExportDefaults(state.settings.defaultResolution, state.settings.defaultFps, VideoCodec.H264)
                        },
                    )
                    MotionXChip(
                        text = "H.265",
                        selected = state.settings.defaultCodec == VideoCodec.HEVC,
                        onClick = {
                            onExportDefaults(state.settings.defaultResolution, state.settings.defaultFps, VideoCodec.HEVC)
                        },
                    )
                }
            }
        }
        item {
            SettingsCard(stringResource(R.string.settings_privacy)) {
                SettingToggle(
                    title = stringResource(R.string.settings_remote_ai),
                    description = stringResource(R.string.settings_remote_ai_desc),
                    checked = state.settings.remoteAiConsent,
                    onChange = onAiConsent,
                )
                Spacer(Modifier.height(8.dp))
                SettingToggle(
                    title = stringResource(R.string.settings_analytics),
                    description = stringResource(R.string.settings_analytics_desc),
                    checked = state.settings.analyticsEnabled,
                    onChange = onAnalytics,
                )
                Spacer(Modifier.height(8.dp))
                LinkRow(Icons.Rounded.PrivacyTip, stringResource(R.string.settings_privacy_policy)) { showPrivacy = true }
                LinkRow(Icons.Rounded.Info, stringResource(R.string.settings_ai_disclosure)) { showAi = true }
            }
        }
        item {
            Surface(
                onClick = onOpenPremium,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.3f)),
            ) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.15f),
                    ) {
                        Icon(
                            Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.padding(9.dp).size(20.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.settings_premium), style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.width(6.dp))
                            PremiumBadge()
                        }
                        Text(
                            stringResource(if (premium) R.string.settings_premium_active else R.string.settings_premium_inactive),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (premium) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            stringResource(R.string.settings_premium_notice),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                }
            }
        }
        item {
            SettingsCard(stringResource(R.string.settings_about)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_about_desc), style = MaterialTheme.typography.bodySmall)
                        Text(
                            stringResource(R.string.settings_version, version),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                }
                Spacer(Modifier.height(8.dp))
                LinkRow(Icons.Rounded.Language, stringResource(R.string.settings_about)) { onOpenAbout() }
            }
        }
        item {
            MotionXAttribution(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp),
            )
        }
    }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 10.dp),
            )
            content()
        }
    }
}

@Composable
private fun SettingLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 5.dp),
    )
}

@Composable
private fun SettingToggle(
    title: String,
    description: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(description, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(10.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun LinkRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(8.dp))
            Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
