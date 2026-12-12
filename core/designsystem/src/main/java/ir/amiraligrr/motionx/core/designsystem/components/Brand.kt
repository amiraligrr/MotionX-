package ir.amiraligrr.motionx.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.amiraligrr.motionx.core.designsystem.Brand
import ir.amiraligrr.motionx.core.designsystem.theme.MotionXAccentGradient
import ir.amiraligrr.motionx.core.designsystem.theme.SpaceGrotesk
import ir.amiraligrr.motionx.core.designsystem.theme.Vazirmatn

/**
 * MotionX wordmark. The final X uses the product accent so the mark remains
 * recognisable at small sizes and inside the rendered video watermark.
 */
@Composable
fun MotionXLogo(
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 40.sp,
    monochrome: Color? = null,
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(modifier = modifier, verticalAlignment = Alignment.Bottom) {
        Text(
            text = "MOTION",
            fontFamily = SpaceGrotesk,
            fontWeight = FontWeight.Bold,
            fontSize = fontSize,
            letterSpacing = (-fontSize.value * 0.035f).sp,
            color = monochrome ?: MaterialTheme.colorScheme.onBackground,
            lineHeight = fontSize,
        )
        Text(
            text = "X",
            style = TextStyle(
                fontFamily = SpaceGrotesk,
                fontWeight = FontWeight.Bold,
                fontSize = fontSize,
                letterSpacing = (-fontSize.value * 0.035f).sp,
                lineHeight = fontSize,
                brush = if (monochrome == null) {
                    Brush.linearGradient(MotionXAccentGradient)
                } else {
                    SolidColor(monochrome)
                },
            ),
        )
        }
    }
}

@Composable
fun MotionXAttribution(
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Center,
    fontSize: TextUnit = 12.sp,
) {
    val uriHandler = LocalUriHandler.current
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val accent = MaterialTheme.colorScheme.primary
    val linkColor = MaterialTheme.colorScheme.secondary
    val annotated = buildAnnotatedString {
        withStyle(SpanStyle(fontFamily = Vazirmatn, fontSize = fontSize, color = muted)) {
            append("founded by ")
            withLink(
                link = androidx.compose.ui.text.LinkAnnotation.Url(
                    url = Brand.GITHUB_URL,
                    styles = TextLinkStyles(
                        style = SpanStyle(
                            fontFamily = SpaceGrotesk,
                            fontWeight = FontWeight.Bold,
                            color = linkColor,
                        ),
                    ),
                    linkInteractionListener = { uriHandler.openUri(Brand.GITHUB_URL) },
                ),
            ) {
                append("Amiraligrr")
            }
            append(", for everyone, everywhere")
        }
    }
    Text(
        text = annotated,
        modifier = modifier,
        textAlign = textAlign,
        color = accent,
        style = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr),
        lineHeight = fontSize * 1.6f,
    )
}

@Composable
fun MotionXBrandLockup(
    modifier: Modifier = Modifier,
    logoSize: TextUnit = 44.sp,
    showAttribution: Boolean = true,
    alignment: Alignment.Horizontal = Alignment.CenterHorizontally,
) {
    Column(modifier = modifier, horizontalAlignment = alignment) {
        MotionXLogo(fontSize = logoSize)
        if (showAttribution) {
            Spacer(Modifier.height(2.dp))
            MotionXAttribution()
        }
    }
}
