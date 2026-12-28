package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Clinical Calm — Light Palette
val CalmEmeraldPrimary = Color(0xFF0D7A67)
val CalmEmeraldOnPrimary = Color(0xFFFFFFFF)
val CalmEmeraldPrimaryContainer = Color(0xFFE6F4F1)
val CalmEmeraldOnPrimaryContainer = Color(0xFF064036)

val CalmSkySecondary = Color(0xFF0EA5E9)
val CalmSkyOnSecondary = Color(0xFFFFFFFF)
val CalmSkyContainer = Color(0xFFF0F9FF)
val CalmSkyOnSecondaryContainer = Color(0xFF0C4A6E)

val CalmAmberTertiary = Color(0xFFF59E0B)
val CalmAmberOnTertiary = Color(0xFFFFFFFF)
val CalmAmberContainer = Color(0xFFFFFBEB)
val CalmAmberOnContainer = Color(0xFF92400E)

val CalmDangerRed = Color(0xFFEF4444)
val CalmDangerRedOn = Color(0xFFFFFFFF)
val CalmDangerRedContainer = Color(0xFFFEF2F2)
val CalmDangerRedOnContainer = Color(0xFF991B1B)

val LightBackground = Color(0xFFF7F9FB)
val LightOnBackground = Color(0xFF0F172A)
val LightSurface = Color(0xFFF7F9FB)
val LightOnSurface = Color(0xFF0F172A)
val LightSurfaceVariant = Color(0xFFEEF2F6)
val LightOnSurfaceVariant = Color(0xFF475569)
val LightOutline = Color(0xFF94A3B8)
val LightOutlineVariant = Color(0xFFE5E9F0)
val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
val LightSurfaceContainerLow = Color(0xFFF8FAFC)
val LightSurfaceContainer = Color(0xFFF1F5F9)
val LightSurfaceContainerHigh = Color(0xFFEAEFF5)
val LightSurfaceContainerHighest = Color(0xFFE2E8F0)

// Clinical Calm — Dark Palette
val DarkEmeraldPrimary = Color(0xFF34D399)
val DarkEmeraldOnPrimary = Color(0xFF052E24)
val DarkEmeraldContainer = Color(0xFF064E3B)
val DarkEmeraldOnContainer = Color(0xFFD1FAE5)

val DarkSkySecondary = Color(0xFF38BDF8)
val DarkSkyOnSecondary = Color(0xFF082F49)
val DarkSkyContainer = Color(0xFF0C4A6E)
val DarkSkyOnSecondaryContainer = Color(0xFFE0F2FE)

val DarkAmberTertiary = Color(0xFFFBBF24)
val DarkAmberOnTertiary = Color(0xFF451A03)
val DarkAmberContainer = Color(0xFF451A03)
val DarkAmberOnContainer = Color(0xFFFEF3C7)

val DarkDangerRed = Color(0xFFF87171)
val DarkDangerRedOn = Color(0xFF450A0A)
val DarkDangerRedContainer = Color(0xFF450A0A)
val DarkDangerRedOnContainer = Color(0xFFFEE2E2)

val DarkBackground = Color(0xFF0B1215)
val DarkOnBackground = Color(0xFFE2E8F0)
val DarkSurface = Color(0xFF0B1215)
val DarkOnSurface = Color(0xFFE2E8F0)
val DarkSurfaceVariant = Color(0xFF1E293B)
val DarkOnSurfaceVariant = Color(0xFF94A3B8)
val DarkOutline = Color(0xFF475569)
val DarkOutlineVariant = Color(0xFF1E293B)
val DarkSurfaceContainerLowest = Color(0xFF111A1E)
val DarkSurfaceContainerLow = Color(0xFF152026)
val DarkSurfaceContainer = Color(0xFF1B282F)
val DarkSurfaceContainerHigh = Color(0xFF22313A)
val DarkSurfaceContainerHighest = Color(0xFF2A3B46)

@Immutable
data class PharmacySemanticColors(
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val onDangerContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val onInfoContainer: Color,
    val border: Color,
    val shimmerBase: Color,
    val shimmerHighlight: Color,
)

val LightSemanticColors = PharmacySemanticColors(
    success = Color(0xFF10B981),
    successContainer = Color(0xFFECFDF5),
    onSuccessContainer = Color(0xFF065F46),
    warning = Color(0xFFF59E0B),
    warningContainer = Color(0xFFFFFBEB),
    onWarningContainer = Color(0xFF92400E),
    danger = Color(0xFFEF4444),
    dangerContainer = Color(0xFFFEF2F2),
    onDangerContainer = Color(0xFF991B1B),
    info = Color(0xFF0EA5E9),
    infoContainer = Color(0xFFF0F9FF),
    onInfoContainer = Color(0xFF0369A1),
    border = Color(0xFFE5E9F0),
    shimmerBase = Color(0xFFEDF1F5),
    shimmerHighlight = Color(0xFFF8FAFC),
)

val DarkSemanticColors = PharmacySemanticColors(
    success = Color(0xFF34D399),
    successContainer = Color(0xFF064E3B),
    onSuccessContainer = Color(0xFFD1FAE5),
    warning = Color(0xFFFBBF24),
    warningContainer = Color(0xFF451A03),
    onWarningContainer = Color(0xFFFEF3C7),
    danger = Color(0xFFF87171),
    dangerContainer = Color(0xFF450A0A),
    onDangerContainer = Color(0xFFFEE2E2),
    info = Color(0xFF38BDF8),
    infoContainer = Color(0xFF0C4A6E),
    onInfoContainer = Color(0xFFE0F2FE),
    border = Color(0xFF1E293B),
    shimmerBase = Color(0xFF152026),
    shimmerHighlight = Color(0xFF1F2F38),
)

val LocalPharmacySemanticColors = staticCompositionLocalOf { LightSemanticColors }
