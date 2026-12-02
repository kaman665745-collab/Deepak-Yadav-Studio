package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class StudioThemeMode(val key: String, val label: String) {
    DARK_STUDIO("DARK_STUDIO", "Dark Studio"),
    MIDNIGHT_OLED("MIDNIGHT_OLED", "Midnight OLED"),
    SLATE_CONTRAST("SLATE_CONTRAST", "Slate Contrast");

    companion object {
        fun fromKey(key: String): StudioThemeMode =
            entries.firstOrNull { it.key == key } ?: DARK_STUDIO
    }
}

private val DarkStudioScheme = darkColorScheme(
    primary = ElectricViolet,
    onPrimary = Color.White,
    primaryContainer = ElectricVioletContainer,
    onPrimaryContainer = ElectricVioletBright,
    secondary = ElectricBlue,
    onSecondary = StudioObsidian,
    secondaryContainer = ElectricBlueContainer,
    onSecondaryContainer = ElectricBlue,
    tertiary = PlayheadAmber,
    onTertiary = StudioObsidian,
    background = StudioObsidian,
    onBackground = TextPrimary,
    surface = StudioCharcoal,
    onSurface = TextPrimary,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = StudioObsidian,
    surfaceContainerLow = StudioCharcoal,
    surfaceContainer = StudioSurfaceElevated,
    surfaceContainerHigh = StudioSurfaceHigh,
    outline = StudioBorder,
    outlineVariant = Color(0xFF222234),
    error = RecordRose,
    onError = Color.White
)

private val MidnightOledScheme = DarkStudioScheme.copy(
    background = OledBlack,
    surface = OledSurface,
    surfaceVariant = OledSurfaceElevated,
    surfaceContainerLowest = OledBlack,
    surfaceContainerLow = OledSurface,
    surfaceContainer = OledSurfaceElevated,
    surfaceContainerHigh = StudioSurfaceElevated
)

private val SlateContrastScheme = DarkStudioScheme.copy(
    background = SlateBg,
    surface = SlateSurface,
    surfaceVariant = SlateSurfaceElevated,
    surfaceContainerLowest = SlateBg,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateSurfaceElevated,
    surfaceContainerHigh = Color(0xFF28334A)
)

val MayaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MayaStudioTheme(
    themeMode: StudioThemeMode = StudioThemeMode.DARK_STUDIO,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        StudioThemeMode.DARK_STUDIO -> DarkStudioScheme
        StudioThemeMode.MIDNIGHT_OLED -> MidnightOledScheme
        StudioThemeMode.SLATE_CONTRAST -> SlateContrastScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MayaTypography,
        shapes = MayaShapes,
        content = content
    )
}
