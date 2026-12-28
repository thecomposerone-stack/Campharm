package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = CalmEmeraldPrimary,
    onPrimary = CalmEmeraldOnPrimary,
    primaryContainer = CalmEmeraldPrimaryContainer,
    onPrimaryContainer = CalmEmeraldOnPrimaryContainer,
    secondary = CalmSkySecondary,
    onSecondary = CalmSkyOnSecondary,
    secondaryContainer = CalmSkyContainer,
    onSecondaryContainer = CalmSkyOnSecondaryContainer,
    tertiary = CalmAmberTertiary,
    onTertiary = CalmAmberOnTertiary,
    tertiaryContainer = CalmAmberContainer,
    onTertiaryContainer = CalmAmberOnContainer,
    error = CalmDangerRed,
    onError = CalmDangerRedOn,
    errorContainer = CalmDangerRedContainer,
    onErrorContainer = CalmDangerRedOnContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    surfaceContainerLowest = LightSurfaceContainerLowest,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest,
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkEmeraldPrimary,
    onPrimary = DarkEmeraldOnPrimary,
    primaryContainer = DarkEmeraldContainer,
    onPrimaryContainer = DarkEmeraldOnContainer,
    secondary = DarkSkySecondary,
    onSecondary = DarkSkyOnSecondary,
    secondaryContainer = DarkSkyContainer,
    onSecondaryContainer = DarkSkyOnSecondaryContainer,
    tertiary = DarkAmberTertiary,
    onTertiary = DarkAmberOnTertiary,
    tertiaryContainer = DarkAmberContainer,
    onTertiaryContainer = DarkAmberOnContainer,
    error = DarkDangerRed,
    onError = DarkDangerRedOn,
    errorContainer = DarkDangerRedContainer,
    onErrorContainer = DarkDangerRedOnContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    surfaceContainerLowest = DarkSurfaceContainerLowest,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,
)

val PharmacyShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

val MaterialTheme.semanticColors: PharmacySemanticColors
    @Composable
    @ReadOnlyComposable
    get() = LocalPharmacySemanticColors.current

@Composable
fun PharmacyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semantic = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalPharmacySemanticColors provides semantic) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PharmacyTypography,
            shapes = PharmacyShapes,
            content = content,
        )
    }
}
