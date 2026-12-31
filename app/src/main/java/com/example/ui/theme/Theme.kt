package com.example.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = BrandCoralPrimary,
    onPrimary = BrandCoralOnPrimary,
    primaryContainer = BrandCoralPrimaryContainer,
    onPrimaryContainer = BrandCoralOnPrimaryContainer,
    secondary = BrandLimeSecondary,
    onSecondary = BrandLimeOnSecondary,
    secondaryContainer = BrandLimeContainer,
    onSecondaryContainer = BrandLimeOnSecondaryContainer,
    tertiary = BrandObsidianTertiary,
    onTertiary = BrandObsidianOnTertiary,
    tertiaryContainer = BrandObsidianContainer,
    onTertiaryContainer = BrandObsidianOnContainer,
    error = BrandDangerRed,
    onError = BrandDangerRedOn,
    errorContainer = BrandDangerRedContainer,
    onErrorContainer = BrandDangerRedOnContainer,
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
    primary = DarkCoralPrimary,
    onPrimary = DarkCoralOnPrimary,
    primaryContainer = DarkCoralContainer,
    onPrimaryContainer = DarkCoralOnContainer,
    secondary = DarkLimeSecondary,
    onSecondary = DarkLimeOnSecondary,
    secondaryContainer = DarkLimeContainer,
    onSecondaryContainer = DarkLimeOnSecondaryContainer,
    tertiary = DarkObsidianTertiary,
    onTertiary = DarkObsidianOnTertiary,
    tertiaryContainer = DarkObsidianContainer,
    onTertiaryContainer = DarkObsidianOnContainer,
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
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp),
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

/**
 * Radiant ambient backdrop that brings frosted glass cards to life in Day Glass Mode
 * while preserving the calm obsidian atmosphere in Dark Mode.
 */
@Composable
fun GlassAmbientBackdrop(
    modifier: Modifier = Modifier,
) {
    val semantic = MaterialTheme.semanticColors
    val baseBg = MaterialTheme.colorScheme.background

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBg)
            .drawBehind {
                val w = size.width
                val h = size.height
                val isDay = !semantic.isDark
                val strength = if (isDay) 0.92f else 0.55f

                // Top-start radiant peach glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(semantic.heroGlowPeach.copy(alpha = strength), Color.Transparent),
                        center = Offset(w * 0.14f, h * 0.08f),
                        radius = w * 0.72f,
                    ),
                    radius = w * 0.72f,
                    center = Offset(w * 0.14f, h * 0.08f),
                )
                // Top-end crystalline sky-aqua glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(semantic.heroGlowAqua.copy(alpha = strength), Color.Transparent),
                        center = Offset(w * 0.92f, h * 0.14f),
                        radius = w * 0.68f,
                    ),
                    radius = w * 0.68f,
                    center = Offset(w * 0.92f, h * 0.14f),
                )
                // Mid lavender prism wash
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(semantic.heroGlowLavender.copy(alpha = if (isDay) 0.78f else 0.42f), Color.Transparent),
                        center = Offset(w * 0.78f, h * 0.52f),
                        radius = w * 0.74f,
                    ),
                    radius = w * 0.74f,
                    center = Offset(w * 0.78f, h * 0.52f),
                )
                // Bottom sunlit lime-mint reflection
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(semantic.heroGlowLime.copy(alpha = if (isDay) 0.70f else 0.30f), Color.Transparent),
                        center = Offset(w * 0.18f, h * 0.88f),
                        radius = w * 0.75f,
                    ),
                    radius = w * 0.75f,
                    center = Offset(w * 0.18f, h * 0.88f),
                )
            },
    )
}
