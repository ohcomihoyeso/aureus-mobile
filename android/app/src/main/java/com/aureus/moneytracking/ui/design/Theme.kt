package com.aureus.moneytracking.ui.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aureus.moneytracking.contract.ThemeMode

val PageGutter = 20.dp
internal val Ink = Color(0xFF0D110E)
private val Paper = Color(0xFFF7F5EF)
private val Lime = Color(0xFFD7DF70)

private val Day = lightColorScheme(
    background = Paper, onBackground = Ink,
    surface = Paper, onSurface = Ink,
    primary = Color(0xFF35502B), onPrimary = Color.White,
    primaryContainer = Lime, onPrimaryContainer = Ink,
    secondary = Color(0xFF526052), onSecondary = Color.White,
    secondaryContainer = Color(0xFFE3E9D9), onSecondaryContainer = Color(0xFF21301D),
    tertiary = Color(0xFF236247), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD0EDDB), onTertiaryContainer = Color(0xFF103C2A),
    error = Color(0xFFA62F29), onError = Color.White,
    errorContainer = Color(0xFFFFE1DB), onErrorContainer = Color(0xFF691C19),
    surfaceVariant = Color(0xFFE9E9DE), onSurfaceVariant = Color(0xFF526052),
    surfaceBright = Color(0xFFFFFEF9), surfaceDim = Color(0xFFDCDCD3),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF3F2EA),
    surfaceContainer = Color(0xFFEEEDE4), surfaceContainerHigh = Color(0xFFE9E9DF),
    surfaceContainerHighest = Color(0xFFE4E4DA),
    outline = Color(0xFF70796C), outlineVariant = Color(0xFFD9DCD0),
    inverseSurface = Ink, inverseOnSurface = Paper, inversePrimary = Lime,
)

private val Night = darkColorScheme(
    background = Ink, onBackground = Paper,
    surface = Ink, onSurface = Paper,
    primary = Lime, onPrimary = Ink,
    primaryContainer = Lime, onPrimaryContainer = Ink,
    secondary = Color(0xFFBDC8BB), onSecondary = Ink,
    secondaryContainer = Color(0xFF303D2F), onSecondaryContainer = Color(0xFFE7EFDE),
    tertiary = Color(0xFF85CE9E), onTertiary = Ink,
    tertiaryContainer = Color(0xFF173E2E), onTertiaryContainer = Color(0xFFC7F5D5),
    error = Color(0xFFFFB4AA), onError = Color(0xFF5F1510),
    errorContainer = Color(0xFF59201D), onErrorContainer = Color(0xFFFFDAD4),
    surfaceVariant = Color(0xFF2C332B), onSurfaceVariant = Color(0xFFBDC8BB),
    surfaceBright = Color(0xFF343C34), surfaceDim = Ink,
    surfaceContainerLowest = Color(0xFF080B08), surfaceContainerLow = Color(0xFF151B16),
    surfaceContainer = Color(0xFF1B221C), surfaceContainerHigh = Color(0xFF222A23),
    surfaceContainerHighest = Color(0xFF2C342D),
    outline = Color(0xFF919C8F), outlineVariant = Color(0xFF333C33),
    inverseSurface = Paper, inverseOnSurface = Ink, inversePrimary = Color(0xFF35502B),
)

private fun type(size: Int, line: Int, weight: FontWeight, tracking: Float = 0f) = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.sp,
    localeList = LocaleList("id-ID"),
    fontFeatureSettings = "tnum",
)

private val LedgerType = Typography(
    displayLarge = type(52, 60, FontWeight.SemiBold, -1.3f),
    displayMedium = type(46, 54, FontWeight.SemiBold, -1.1f),
    displaySmall = type(40, 48, FontWeight.SemiBold, -0.9f),
    headlineLarge = type(36, 44, FontWeight.SemiBold, -0.7f),
    headlineMedium = type(30, 38, FontWeight.SemiBold, -0.5f),
    headlineSmall = type(24, 32, FontWeight.SemiBold, -0.3f),
    titleLarge = type(21, 28, FontWeight.SemiBold, -0.25f),
    titleMedium = type(16, 22, FontWeight.SemiBold, -0.1f),
    titleSmall = type(14, 20, FontWeight.SemiBold),
    bodyLarge = type(16, 24, FontWeight.Normal),
    bodyMedium = type(14, 20, FontWeight.Normal),
    bodySmall = type(13, 18, FontWeight.Normal),
    labelLarge = type(15, 20, FontWeight.SemiBold),
    labelMedium = type(13, 18, FontWeight.Medium, 0.1f),
    labelSmall = type(12, 16, FontWeight.Medium, 0.1f),
)

private val LedgerShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun AureusTheme(mode: ThemeMode = ThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    MaterialTheme(colorScheme = if (dark) Night else Day, typography = LedgerType, shapes = LedgerShapes) {
        Surface(modifier = Modifier.fillMaxSize(), content = content)
    }
}

@Composable
fun motionEnabled(): Boolean = rememberCoroutineScope().coroutineContext[MotionDurationScale]?.scaleFactor != 0f
