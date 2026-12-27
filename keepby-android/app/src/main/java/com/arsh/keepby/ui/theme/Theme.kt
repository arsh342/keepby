package com.arsh.keepby.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.arsh.keepby.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Samsung One UI colour tokens (same fixed schemes as Pods/GameVault) matching
 * docs/07_DESIGN_LANGUAGE.md. No component outside ui/theme/ may hardcode raw
 * hex color literals.
 */
object KeepByColors {
    // Week card colors stay bright against both canvas tones.
    val InkBlue = Color(0xFF183FA9)
    val Paper = Color(0xFFFFFFFF)
    val SwitchThumb = Color(0xFFFAFAFA)
    val SwitchOffLight = Color(0xFFC4C4C8)
    val SliderInactiveLight = Color(0xFFD8D8DC)
    val InactiveTrackDark = Color(0xFF848487)

    // One UI primary (same blue in both modes)
    val PrimaryLight = Color(0xFF225FDB)
    val PrimaryDark = Color(0xFF3168DF)
    val OnPrimaryLight = Color(0xFFFFFFFF)
    val OnPrimaryDark = Color(0xFFFFFFFF)
    val PrimaryContainerLight = Color(0xFFDCEBFF)
    val PrimaryContainerDark = Color(0xFF073B77)
    val OnPrimaryContainerLight = Color(0xFF00264D)
    val OnPrimaryContainerDark = Color(0xFFDCEBFF)
    val SecondaryLight = Color(0xFF4C6F96)
    val SecondaryDark = Color(0xFF8DBBFF)
    val SecondaryContainerLight = Color(0xFFDCEBFF)
    val SecondaryContainerDark = Color(0xFF073B77)
    val OnSecondaryLight = Color(0xFFFFFFFF)
    val OnSecondaryDark = Color(0xFF00264D)
    val OnSecondaryContainerLight = Color(0xFF00264D)
    val OnSecondaryContainerDark = Color(0xFFDCEBFF)
    val ErrorLight = Color(0xFFBA1A1A)
    val ErrorDark = Color(0xFFFFB4AB)
    val ErrorContainerLight = Color(0xFFFFDAD6)
    val ErrorContainerDark = Color(0xFF93000A)

    // One UI neutrals: grey page, near-white blocks, flat tone separation
    val CanvasLight = Color(0xFFF1F1F3)
    val SurfaceLight = Color(0xFFFCFCFF)
    val SurfaceContainerLight = Color(0xFFF1F1F3)
    val SurfaceContainerLowLight = Color(0xFFFCFCFF)
    val SurfaceContainerHighLight = Color(0xFFECECEE)
    val SurfaceContainerHighestLight = Color(0xFFEAEAEA)
    val OnSurfaceLight = Color(0xFF1C1C1E)
    val OnSurfaceVariantLight = Color(0xFF606069)
    val OutlineLight = Color(0xFF79747E)
    val OutlineVariantLight = Color(0xFFCAC4D0)

    val CanvasDark = Color(0xFF010102)
    val DialogDark = Color(0xFF393939)
    val SurfaceDark = Color(0xFF17171A)
    val SurfaceContainerDark = Color(0xFF010102)
    val SurfaceContainerLowDark = Color(0xFF17171A)
    val SurfaceContainerHighDark = Color(0xFF17171A)
    val SurfaceContainerHighestDark = Color(0xFF252528)
    val OnSurfaceDark = Color(0xFFF5F5F5)
    val OnSurfaceVariantDark = Color(0xFF98989C)
    val OutlineDark = Color(0xFF8F8F8F)
    val OutlineVariantDark = Color(0xFF48484A)

    // Floating navbar glass colour (Pods/GameVault FloatingTabBar barColor)
    val NavBarLight = Color(0xFFFFFFFF)
    val NavBarDark = Color(0xFF252527)

}

@Immutable
data class SemanticPair(val container: Color, val content: Color)

@Immutable
data class KeepBySemanticColors(
    val neutral: SemanticPair,
    val accent: SemanticPair,
    val danger: SemanticPair,
)

private val LightSemanticColors = with(KeepByColors) {
    KeepBySemanticColors(
        neutral = SemanticPair(SurfaceContainerHighLight, OnSurfaceVariantLight),
        accent = SemanticPair(PrimaryContainerLight, OnPrimaryContainerLight),
        danger = SemanticPair(ErrorContainerLight, ErrorLight),
    )
}

private val DarkSemanticColors = with(KeepByColors) {
    KeepBySemanticColors(
        neutral = SemanticPair(SurfaceContainerHighestDark, Color(0xFFC5C5CB)),
        accent = SemanticPair(PrimaryContainerDark, OnPrimaryContainerDark),
        danger = SemanticPair(Color(0xFF3D1714), ErrorDark),
    )
}

val LocalKeepBySemanticColors = staticCompositionLocalOf { LightSemanticColors }

private val LightScheme = lightColorScheme(
    primary = KeepByColors.PrimaryLight,
    onPrimary = KeepByColors.OnPrimaryLight,
    primaryContainer = KeepByColors.PrimaryContainerLight,
    onPrimaryContainer = KeepByColors.OnPrimaryContainerLight,
    secondary = KeepByColors.SecondaryLight,
    onSecondary = KeepByColors.OnSecondaryLight,
    secondaryContainer = KeepByColors.SecondaryContainerLight,
    onSecondaryContainer = KeepByColors.OnSecondaryContainerLight,
    background = KeepByColors.CanvasLight,
    onBackground = KeepByColors.OnSurfaceLight,
    surface = KeepByColors.SurfaceLight,
    surfaceContainer = KeepByColors.SurfaceContainerLight,
    surfaceContainerLow = KeepByColors.SurfaceContainerLowLight,
    surfaceContainerHigh = KeepByColors.SurfaceContainerHighLight,
    surfaceContainerHighest = KeepByColors.SurfaceContainerHighestLight,
    onSurface = KeepByColors.OnSurfaceLight,
    onSurfaceVariant = KeepByColors.OnSurfaceVariantLight,
    outline = KeepByColors.OutlineLight,
    outlineVariant = KeepByColors.OutlineVariantLight,
    error = KeepByColors.ErrorLight,
    errorContainer = KeepByColors.ErrorContainerLight,
    onErrorContainer = KeepByColors.OnSurfaceLight,
)

private val DarkScheme = darkColorScheme(
    primary = KeepByColors.PrimaryDark,
    onPrimary = KeepByColors.OnPrimaryDark,
    primaryContainer = KeepByColors.PrimaryContainerDark,
    onPrimaryContainer = KeepByColors.OnPrimaryContainerDark,
    secondary = KeepByColors.SecondaryDark,
    onSecondary = KeepByColors.OnSecondaryDark,
    secondaryContainer = KeepByColors.SecondaryContainerDark,
    onSecondaryContainer = KeepByColors.OnSecondaryContainerDark,
    background = KeepByColors.CanvasDark,
    onBackground = KeepByColors.OnSurfaceDark,
    surface = KeepByColors.SurfaceDark,
    surfaceContainer = KeepByColors.SurfaceContainerDark,
    surfaceContainerLow = KeepByColors.SurfaceContainerLowDark,
    surfaceContainerHigh = KeepByColors.SurfaceContainerHighDark,
    surfaceContainerHighest = KeepByColors.SurfaceContainerHighestDark,
    onSurface = KeepByColors.OnSurfaceDark,
    onSurfaceVariant = KeepByColors.OnSurfaceVariantDark,
    outline = KeepByColors.OutlineDark,
    outlineVariant = KeepByColors.OutlineVariantDark,
    error = KeepByColors.ErrorDark,
    errorContainer = KeepByColors.ErrorContainerDark,
    onErrorContainer = KeepByColors.OnSurfaceDark,
)

// Reserve semibold for headline emphasis. Supporting roles use regular or medium.
private val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

private val defaults = Typography()
val KeepByTypography = Typography(
    displayLarge = defaults.displayLarge.copy(fontFamily = Inter),
    displayMedium = defaults.displayMedium.copy(fontFamily = Inter),
    bodySmall = defaults.bodySmall.copy(fontFamily = Inter),
    displaySmall = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.SemiBold,
        fontSize = 38.sp,
        lineHeight = 46.sp,
        letterSpacing = (-1).sp,
        fontFeatureSettings = "tnum",
    ),
    headlineLarge = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.SemiBold,
        fontSize = 32.sp,
        lineHeight = 40.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.SemiBold,
        fontSize = 31.sp,
        lineHeight = 39.sp,
        letterSpacing = (-0.8).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.Medium,
        fontSize = 22.sp,
        lineHeight = 28.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.Normal,
        fontSize = 17.sp,
        lineHeight = 23.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontFeatureSettings = "tnum",
    ),
    labelLarge = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 13.sp,
        letterSpacing = 0.5.sp,
        fontFeatureSettings = "tnum",
    ),
)

// Scale only the larger type roles between 320 and 400 dp. Android still applies
// the user's font preferences to every sp value, including nonlinear scaling.
internal fun typographyForWidth(width: Dp): Typography = with(KeepByTypography) {
    if (width >= 400.dp || width <= 0.dp) return KeepByTypography
    val reduction = ((400.dp - width) / 40.dp).coerceAtMost(2f)
    fun TextStyle.adjust(units: Float = 1f): TextStyle = copy(
        fontSize = (fontSize.value - units * reduction).sp,
        lineHeight = (lineHeight.value - units * reduction).sp,
    )
    copy(
        displaySmall = displaySmall.adjust(2f),
        headlineLarge = headlineLarge.adjust(2f),
        headlineMedium = headlineMedium.adjust(2f),
        headlineSmall = headlineSmall.adjust(),
        titleLarge = titleLarge.adjust(),
        titleMedium = titleMedium.adjust(),
        bodyLarge = bodyLarge.adjust(),
    )
}

// One UI shapes: M3 scale 4/8/12/20/24 becomes blocks at the signature 28dp.
val KeepByShapes = Shapes(
    extraSmall = RoundedCornerShape(28.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun KeepByTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val width = LocalWindowInfo.current.containerDpSize.width
    val colorScheme = if (darkTheme) DarkScheme else LightScheme
    val semantics = if (darkTheme) DarkSemanticColors else LightSemanticColors
    CompositionLocalProvider(LocalKeepBySemanticColors provides semantics) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = remember(width) { typographyForWidth(width) },
            shapes = KeepByShapes,
            content = content,
        )
    }
}

object KeepByThemeTokens {
    val dialogSurface: Color
        @Composable get() = if (MaterialTheme.colorScheme.surface == KeepByColors.SurfaceDark)
            KeepByColors.DialogDark else KeepByColors.Paper

    val switchOff: Color
        @Composable get() = if (MaterialTheme.colorScheme.surface == KeepByColors.SurfaceDark)
            KeepByColors.InactiveTrackDark else KeepByColors.SwitchOffLight
    val sliderInactive: Color
        @Composable get() = if (MaterialTheme.colorScheme.surface == KeepByColors.SurfaceDark)
            KeepByColors.InactiveTrackDark else KeepByColors.SliderInactiveLight

    val touchTarget = 48.dp
    val sectionGap = 12.dp
    val pageMargin = 12.dp
    val link: Color
        @Composable get() = if (MaterialTheme.colorScheme.surface == KeepByColors.SurfaceDark)
            KeepByColors.SecondaryDark else KeepByColors.PrimaryLight

    val semantics: KeepBySemanticColors
        @Composable get() = LocalKeepBySemanticColors.current
}
