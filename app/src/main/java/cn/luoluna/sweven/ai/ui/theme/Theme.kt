package cn.luoluna.sweven.ai.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val LocalGlassDark = staticCompositionLocalOf { false }

// 固定品牌色而非系统壁纸动态色，确保所有设备上的玻璃层与文字保持一致。
private val LightColors = lightColorScheme(
    primary = Color(0xFF126978),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCCEAF0),
    onPrimaryContainer = Color(0xFF103C4B),
    secondary = Color(0xFF416778),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDEEDF3),
    onSecondaryContainer = Color(0xFF234451),
    tertiary = Color(0xFF43796E),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD7EEE6),
    onTertiaryContainer = Color(0xFF204D43),
    background = Color(0xFFEDF5F9),
    onBackground = Color(0xFF18323F),
    surface = Color(0xFFF9FCFE),
    onSurface = Color(0xFF18323F),
    surfaceVariant = Color(0xFFE0EBF2),
    onSurfaceVariant = Color(0xFF4A6270),
    surfaceTint = Color(0xFF126978),
    outline = Color(0xFF728C98),
    outlineVariant = Color(0xFFC2D7E0),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF3F9FC),
    surfaceContainer = Color(0xFFEAF3F7),
    surfaceContainerHigh = Color(0xFFE2EDF3),
    surfaceContainerHighest = Color(0xFFD9E7EF),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8DD6E1),
    onPrimary = Color(0xFF08343F),
    primaryContainer = Color(0xFF224B5B),
    onPrimaryContainer = Color(0xFFD4F2F7),
    secondary = Color(0xFFA6CBDF),
    onSecondary = Color(0xFF173442),
    secondaryContainer = Color(0xFF2A4354),
    onSecondaryContainer = Color(0xFFDCEEF8),
    tertiary = Color(0xFFA2D7C4),
    onTertiary = Color(0xFF123B30),
    tertiaryContainer = Color(0xFF2B4F47),
    onTertiaryContainer = Color(0xFFD4F1E5),
    background = Color(0xFF0C1926),
    onBackground = Color(0xFFE1EEF6),
    surface = Color(0xFF142636),
    onSurface = Color(0xFFE1EEF6),
    surfaceVariant = Color(0xFF2B4051),
    onSurfaceVariant = Color(0xFFAFC5D4),
    surfaceTint = Color(0xFF8DD6E1),
    outline = Color(0xFF7894A7),
    outlineVariant = Color(0xFF3F596B),
    surfaceContainerLowest = Color(0xFF0A1520),
    surfaceContainerLow = Color(0xFF132332),
    surfaceContainer = Color(0xFF192C3D),
    surfaceContainerHigh = Color(0xFF24394B),
    surfaceContainerHighest = Color(0xFF304657),
)

private val GlassTypography = Typography(
    headlineLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 32.sp, lineHeight = 42.sp, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 27.sp, lineHeight = 36.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 30.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 24.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 19.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
)

@Composable
fun PhoneRouterTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalGlassDark provides darkTheme) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = GlassTypography,
            shapes = Shapes(
                extraSmall = RoundedCornerShape(8.dp),
                small = RoundedCornerShape(12.dp),
                medium = RoundedCornerShape(18.dp),
                large = RoundedCornerShape(24.dp),
                extraLarge = RoundedCornerShape(30.dp),
            ),
            content = content,
        )
    }
}
