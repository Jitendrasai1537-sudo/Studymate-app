package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = RoyalViolet,
    onPrimary = Color.White,
    primaryContainer = SoftLavender,
    onPrimaryContainer = RoyalViolet,
    secondary = ElectricViolet,
    onSecondary = Color.White,
    secondaryContainer = LavenderTint,
    onSecondaryContainer = DeepIndigoText,
    tertiary = TealAccent,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = EmeraldSuccess,
    background = MistBackground,
    onBackground = DeepIndigoText,
    surface = Color.White,
    onSurface = DeepIndigoText,
    surfaceVariant = LavenderTint,
    onSurfaceVariant = MutedPlumText,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = MistBackground,
    surfaceContainer = LavenderTint,
    surfaceContainerHigh = SoftLavender,
    surfaceContainerHighest = LavenderBorder,
    outline = LavenderBorder,
    outlineVariant = Color(0xFFE9E4F7),
    error = RoseAlert,
    onError = Color.White,
    errorContainer = RoseContainer,
    onErrorContainer = RoseAlert,
)

private val DarkColorScheme = darkColorScheme(
    primary = LavenderLightOnDark,
    onPrimary = Color(0xFF2E1065),
    primaryContainer = Color(0xFF4C1D95),
    onPrimaryContainer = SoftLavender,
    secondary = ElectricViolet,
    onSecondary = Color.White,
    secondaryContainer = SurfaceVariantDark,
    onSecondaryContainer = LavenderTextDark,
    tertiary = Color(0xFF5EEAD4),
    onTertiary = Color(0xFF042F2E),
    tertiaryContainer = Color(0xFF134E4A),
    onTertiaryContainer = Color(0xFF99F6E4),
    background = DeepPlumDark,
    onBackground = LavenderTextDark,
    surface = SurfaceDark,
    onSurface = LavenderTextDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = MutedTextDark,
    surfaceContainerLowest = DeepPlumDark,
    surfaceContainerLow = SurfaceDark,
    surfaceContainer = Color(0xFF211735),
    surfaceContainerHigh = SurfaceVariantDark,
    surfaceContainerHighest = Color(0xFF332550),
    outline = OutlineDark,
    outlineVariant = Color(0xFF2D2147),
    error = Color(0xFFFB7185),
    onError = Color(0xFF4C0519),
    errorContainer = Color(0xFF881337),
    onErrorContainer = Color(0xFFFFE4E6),
)

val StudyMateShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun StudyMateTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = StudyMateShapes,
        content = content,
    )
}
