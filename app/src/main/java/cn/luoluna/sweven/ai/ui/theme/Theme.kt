package cn.luoluna.sweven.ai.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val LightColors = lightColorScheme(
    primary = Color(0xFF2855C7),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE4EBFF),
    onPrimaryContainer = Color(0xFF16347E),
    inversePrimary = Color(0xFFADC2FF),
    secondary = Color(0xFF555E72),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDF0F6),
    onSecondaryContainer = Color(0xFF3D465B),
    tertiary = Color(0xFF416375),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE3EFF5),
    onTertiaryContainer = Color(0xFF264656),
    background = Color(0xFFF3F4F8),
    onBackground = Color(0xFF191C23),
    surface = Color.White,
    onSurface = Color(0xFF191C23),
    surfaceVariant = Color(0xFFEDF0F5),
    onSurfaceVariant = Color(0xFF545B69),
    surfaceTint = Color(0xFF2855C7),
    surfaceBright = Color.White,
    surfaceDim = Color(0xFFE1E4EC),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF7F8FA),
    surfaceContainer = Color(0xFFF3F4F8),
    surfaceContainerHigh = Color(0xFFEDF0F5),
    surfaceContainerHighest = Color(0xFFE6E9F0),
    inverseSurface = Color(0xFF272C37),
    inverseOnSurface = Color(0xFFF4F5F9),
    outline = Color(0xFF777F90),
    outlineVariant = Color(0xFFDDE1E9),
    error = Color(0xFFB32634),
    onError = Color.White,
    errorContainer = Color(0xFFFFE9EC),
    onErrorContainer = Color(0xFF811627),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFADC2FF),
    onPrimary = Color(0xFF14295A),
    primaryContainer = Color(0xFF263A6C),
    onPrimaryContainer = Color(0xFFDFE8FF),
    inversePrimary = Color(0xFF2855C7),
    secondary = Color(0xFFBFC8DC),
    onSecondary = Color(0xFF273044),
    secondaryContainer = Color(0xFF2B3240),
    onSecondaryContainer = Color(0xFFDCE2F0),
    tertiary = Color(0xFFA8CBDF),
    onTertiary = Color(0xFF153747),
    tertiaryContainer = Color(0xFF253C49),
    onTertiaryContainer = Color(0xFFD3EAF7),
    background = Color(0xFF111319),
    onBackground = Color(0xFFF1F2F6),
    surface = Color(0xFF1C2029),
    onSurface = Color(0xFFF1F2F6),
    surfaceVariant = Color(0xFF2D3340),
    onSurfaceVariant = Color(0xFFBCC3D1),
    surfaceTint = Color(0xFFADC2FF),
    surfaceBright = Color(0xFF343B4A),
    surfaceDim = Color(0xFF111319),
    surfaceContainerLowest = Color(0xFF111319),
    surfaceContainerLow = Color(0xFF181B22),
    surfaceContainer = Color(0xFF1C2029),
    surfaceContainerHigh = Color(0xFF252A35),
    surfaceContainerHighest = Color(0xFF303644),
    inverseSurface = Color(0xFFE9ECF4),
    inverseOnSurface = Color(0xFF282C36),
    outline = Color(0xFF929BAD),
    outlineVariant = Color(0xFF3C4555),
    error = Color(0xFFFFA9B7),
    onError = Color(0xFF641325),
    errorContainer = Color(0xFF4C2530),
    onErrorContainer = Color(0xFFFFD9DF),
)

private fun type(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontSize = size.sp,
    lineHeight = line.sp,
    fontWeight = weight,
)

private val AppTypography = Typography(
    displayLarge = type(48, 54, FontWeight.Bold),
    displayMedium = type(40, 46, FontWeight.Bold),
    displaySmall = type(36, 42, FontWeight.Bold),
    headlineLarge = type(32, 39, FontWeight.Bold),
    headlineMedium = type(26, 33, FontWeight.Bold),
    headlineSmall = type(24, 30, FontWeight.SemiBold),
    titleLarge = type(22, 28, FontWeight.SemiBold),
    titleMedium = type(17, 23, FontWeight.SemiBold),
    titleSmall = type(15, 20, FontWeight.SemiBold),
    bodyLarge = type(17, 24),
    bodyMedium = type(15, 21),
    bodySmall = type(13, 18),
    labelLarge = type(15, 20, FontWeight.SemiBold),
    labelMedium = type(13, 18, FontWeight.Medium),
    labelSmall = type(12, 16, FontWeight.Medium),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun PhoneRouterTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
