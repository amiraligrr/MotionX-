package ir.amiraligrr.motionx.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkScheme = darkColorScheme(
    primary = Violet,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2B2053),
    onPrimaryContainer = Color(0xFFEDE6FF),
    secondary = Cyan,
    onSecondary = Color(0xFF04252B),
    secondaryContainer = Color(0xFF0B3038),
    onSecondaryContainer = Color(0xFFC9F8FF),
    tertiary = Amber,
    onTertiary = Color(0xFF2B1B00),
    background = Ink,
    onBackground = Color(0xFFF3F5F9),
    surface = InkElevated,
    onSurface = Color(0xFFF3F5F9),
    surfaceVariant = InkSurface,
    onSurfaceVariant = InkMuted,
    surfaceContainer = Color(0xFF11141B),
    surfaceContainerHigh = Color(0xFF171B24),
    surfaceContainerHighest = Color(0xFF1D222D),
    outline = InkOutline,
    outlineVariant = Color(0xFF1C202A),
    error = Coral,
    onError = Color.White,
    scrim = Color(0xCC000000),
)

private val LightScheme = lightColorScheme(
    primary = VioletDeep,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE7FF),
    onPrimaryContainer = Color(0xFF240E63),
    secondary = Color(0xFF0E7490),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD7F3FA),
    onSecondaryContainer = Color(0xFF073B45),
    tertiary = Color(0xFF9A5B00),
    onTertiary = Color.White,
    background = Mist,
    onBackground = Graphite,
    surface = Paper,
    onSurface = Graphite,
    surfaceVariant = Color(0xFFEEF0F6),
    onSurfaceVariant = MutedLight,
    surfaceContainer = Color(0xFFF2F4F9),
    surfaceContainerHigh = Color(0xFFEBEEF5),
    surfaceContainerHighest = Color(0xFFE3E7F0),
    outline = Color(0xFFD5DAE5),
    outlineVariant = Color(0xFFE7EAF1),
    error = Color(0xFFC93B3B),
    onError = Color.White,
)

val MotionXShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

val MotionXAccentGradient = listOf(Violet, Cyan)
val MotionXWarmGradient = listOf(Amber, Coral)

data class MotionXExtraColors(
    val positive: Color,
    val accent: Color,
    val muted: Color,
    val glass: Color,
    val heroGlow: Color,
)

val LocalMotionXColors = staticCompositionLocalOf {
    MotionXExtraColors(
        positive = Mint,
        accent = Cyan,
        muted = InkMuted,
        glass = Color(0x14FFFFFF),
        heroGlow = Violet,
    )
}

@Composable
fun MotionXTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val scheme = if (darkTheme) DarkScheme else LightScheme
    val extras = if (darkTheme) {
        MotionXExtraColors(Mint, Cyan, InkMuted, Color(0x12FFFFFF), Violet)
    } else {
        MotionXExtraColors(Color(0xFF0F8F5F), Color(0xFF0E7490), MutedLight, Color(0x0A000000), Color(0xFF8055FF))
    }
    CompositionLocalProvider(LocalMotionXColors provides extras) {
        MaterialTheme(
            colorScheme = scheme,
            typography = MotionXTypography,
            shapes = MotionXShapes,
            content = content,
        )
    }
}
