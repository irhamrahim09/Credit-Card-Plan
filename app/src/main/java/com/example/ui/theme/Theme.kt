package com.example.ui.theme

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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ThemeMode

// Bundled local Google Fonts installed via font-util
val DisplayFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal)
)

val BodyFontFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal)
)

val MonoFontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal)
)

// Obsidian Fintech Dark Palette
private val ObsidianCanvas = Color(0xFF0B0E14)
private val ObsidianSurface = Color(0xFF141A24)
private val ObsidianSurfaceVariant = Color(0xFF1C2433)
private val ObsidianOutline = Color(0xFF283244)
private val EmeraldBright = Color(0xFF10B981)
private val EmeraldDarkContainer = Color(0xFF0D3B2E)
private val EmeraldOnDarkContainer = Color(0xFF6EE7B7)
private val SkyAiDark = Color(0xFF38BDF8)
private val SkyAiDarkContainer = Color(0xFF0C2D42)
private val RoseDark = Color(0xFFF43F5E)
private val RoseDarkContainer = Color(0xFF3F1220)
private val AmberDark = Color(0xFFF59E0B)
private val AmberDarkContainer = Color(0xFF3D2A0B)
private val TextPrimaryDark = Color(0xFFF8FAFC)
private val TextSecondaryDark = Color(0xFF94A3B8)

// Alabaster Fintech Light Palette
private val AlabasterCanvas = Color(0xFFF4F7FB)
private val AlabasterSurface = Color(0xFFFFFFFF)
private val AlabasterSurfaceVariant = Color(0xFFEAF0F6)
private val AlabasterOutline = Color(0xFFD5DFEA)
private val EmeraldLight = Color(0xFF059669)
private val EmeraldLightContainer = Color(0xFFD1FAE5)
private val EmeraldOnLightContainer = Color(0xFF064E3B)
private val SkyAiLight = Color(0xFF0284C7)
private val SkyAiLightContainer = Color(0xFFE0F2FE)
private val RoseLight = Color(0xFFE11D48)
private val RoseLightContainer = Color(0xFFFFE4E6)
private val AmberLight = Color(0xFFD97706)
private val AmberLightContainer = Color(0xFFFEF3C7)
private val TextPrimaryLight = Color(0xFF0F172A)
private val TextSecondaryLight = Color(0xFF475569)

@Immutable
data class FoldCreditExtendedColors(
    val safe: Color,
    val safeContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val aiAccent: Color,
    val aiContainer: Color,
    val subtleBorder: Color,
    val elevatedCard: Color,
    val isDark: Boolean
)

private val DarkExtendedColors = FoldCreditExtendedColors(
    safe = EmeraldBright,
    safeContainer = EmeraldDarkContainer,
    danger = RoseDark,
    dangerContainer = RoseDarkContainer,
    warning = AmberDark,
    warningContainer = AmberDarkContainer,
    aiAccent = SkyAiDark,
    aiContainer = SkyAiDarkContainer,
    subtleBorder = ObsidianOutline,
    elevatedCard = ObsidianSurface,
    isDark = true
)

private val LightExtendedColors = FoldCreditExtendedColors(
    safe = EmeraldLight,
    safeContainer = EmeraldLightContainer,
    danger = RoseLight,
    dangerContainer = RoseLightContainer,
    warning = AmberLight,
    warningContainer = AmberLightContainer,
    aiAccent = SkyAiLight,
    aiContainer = SkyAiLightContainer,
    subtleBorder = AlabasterOutline,
    elevatedCard = AlabasterSurface,
    isDark = false
)

val LocalFoldCreditColors = staticCompositionLocalOf { DarkExtendedColors }

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldBright,
    onPrimary = Color(0xFF04261B),
    primaryContainer = EmeraldDarkContainer,
    onPrimaryContainer = EmeraldOnDarkContainer,
    secondary = SkyAiDark,
    onSecondary = Color(0xFF062538),
    secondaryContainer = SkyAiDarkContainer,
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = AmberDark,
    onTertiary = Color(0xFF2D1B03),
    tertiaryContainer = AmberDarkContainer,
    onTertiaryContainer = Color(0xFFFDE68A),
    error = RoseDark,
    onError = Color(0xFFFFFFFF),
    errorContainer = RoseDarkContainer,
    onErrorContainer = Color(0xFFFDA4AF),
    background = ObsidianCanvas,
    onBackground = TextPrimaryDark,
    surface = ObsidianSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    outline = ObsidianOutline,
    outlineVariant = Color(0xFF1E293B)
)

private val LightColorScheme = lightColorScheme(
    primary = EmeraldLight,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = EmeraldLightContainer,
    onPrimaryContainer = EmeraldOnLightContainer,
    secondary = SkyAiLight,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = SkyAiLightContainer,
    onSecondaryContainer = Color(0xFF0C4A6E),
    tertiary = AmberLight,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = AmberLightContainer,
    onTertiaryContainer = Color(0xFF78350F),
    error = RoseLight,
    onError = Color(0xFFFFFFFF),
    errorContainer = RoseLightContainer,
    onErrorContainer = Color(0xFF881337),
    background = AlabasterCanvas,
    onBackground = TextPrimaryLight,
    surface = AlabasterSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = AlabasterSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    outline = AlabasterOutline,
    outlineVariant = Color(0xFFE2E8F0)
)

val FoldCreditTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.3).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    titleLarge = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp
    ),
    titleMedium = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp
    ),
    bodySmall = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.3.sp
    ),
    labelSmall = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp
    )
)

val FoldCreditShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

val TabularNumberLarge = TextStyle(
    fontFamily = MonoFontFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 34.sp,
    lineHeight = 40.sp,
    fontFeatureSettings = "tnum"
)

val TabularNumberMedium = TextStyle(
    fontFamily = MonoFontFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 18.sp,
    lineHeight = 24.sp,
    fontFeatureSettings = "tnum"
)

val TabularNumberSmall = TextStyle(
    fontFamily = MonoFontFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 13.sp,
    lineHeight = 18.sp,
    fontFeatureSettings = "tnum"
)

@Composable
fun FoldCreditTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (isDark) DarkColorScheme else LightColorScheme
    val extendedColors = if (isDark) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalFoldCreditColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FoldCreditTypography,
            shapes = FoldCreditShapes,
            content = content
        )
    }
}
