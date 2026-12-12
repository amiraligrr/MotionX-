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
    primaryContainer = Color(0xFF291D50),
    onPrimaryContainer = Color(0xFFEFE9FF),
    secondary = Cyan,
    onSecondary = Color(0xFF03252B),
    secondaryContainer = Color(0xFF0A2F37),
    onSecondaryContainer = Color(0xFFC7F8FF),
    tertiary = Amber,
    onTertiary = Color(0xFF2B1B00),
    background = Ink,
    onBackground = Color(0xFFF4F6FB),
    surface = InkElevated,
    onSurface = Color(0xFFF4F6FB),
    surfaceVariant = InkSurface,
    onSurfaceVariant = InkMuted,
    surfaceContainer = Color(0xFF0F131B),
    surfaceContainerHigh = Color(0xFF151A24),
    surfaceContainerHighest = Color(0xFF1B2130),
    outline = InkOutline,
    outlineVariant = Color(0xFF1B2130),
    error = Coral,
    onError = Color.White,
    scrim = Color(0xCC000000),
)

private val LightScheme = lightColorScheme(
    primary = VioletDeep,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFECE6FF),
    onPrimaryContainer = Color(0xFF210B5E),
    secondary = Color(0xFF087D94),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD6F3FA),
    onSecondaryContainer = Color(0xFF043A45),
    tertiary = Color(0xFF9A5B00),
    onTertiary = Color.White,
    background = Mist,
    onBackground = Graphite,
    surface = Paper,
    onSurface = Graphite,
    surfaceVariant = Color(0xFFEDF0F6),
    onSurfaceVariant = MutedLight,
    surfaceContainer = Color(0xFFF0F2F8),
    surfaceContainerHigh = Color(0xFFE9ECF4),
    surfaceContainerHighest = Color(0xFFE1E5EF),
    outline = Color(0xFFD4DAE5),
    outlineVariant = Color(0xFFE5E9F1),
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
val MotionXCtaGradient = listOf(Violet, Magenta)
val MotionXWarmGradient = listOf(Amber, Coral)

/** Fixed premium gradient used for the Home hero in both light and dark themes. */
val MotionXHeroGradient = listOf(
    Color(0xFF1A1330),
    Color(0xFF0D1220),
    Color(0xFF082028),
)

data class MotionXExtraColors(
    val positive: Color,
    val accent: Color,
    val muted: Color,
    val glass: Color,
    val heroGlow: Color,
    val magenta: Color,
)

val LocalMotionXColors = staticCompositionLocalOf {
    MotionXExtraColors(
        positive = Mint,
        accent = Cyan,
        muted = InkMuted,
        glass = Color(0x14FFFFFF),
        heroGlow = Violet,
        magenta = Magenta,
    )
}

@Composable
fun MotionXTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val scheme = if (darkTheme) DarkScheme else LightScheme
    val extras = if (darkTheme) {
        MotionXExtraColors(Mint, Cyan, InkMuted, Color(0x12FFFFFF), Violet, Magenta)
    } else {
        MotionXExtraColors(
            Color(0xFF0F8F5F),
            Color(0xFF087D94),
            MutedLight,
            Color(0x0A000000),
            Color(0xFF8055FF),
            Color(0xFFB624D4),
        )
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
