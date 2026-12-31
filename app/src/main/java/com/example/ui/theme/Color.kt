package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Vibrant Glassy Day Palette (Luminous Porcelain Sky / Frosted Glass / Coral-Orange / Electric Lime)
val BrandCoralPrimary = Color(0xFFFF5E24)
val BrandCoralOnPrimary = Color(0xFFFFFFFF)
val BrandCoralPrimaryContainer = Color(0xFFFFE7DD)
val BrandCoralOnPrimaryContainer = Color(0xFF8C2500)

val BrandLimeSecondary = Color(0xFFBDF24A)
val BrandLimeOnSecondary = Color(0xFF0F172A)
val BrandLimeContainer = Color(0xFFEAFBD0)
val BrandLimeOnSecondaryContainer = Color(0xFF233804)

val BrandObsidianTertiary = Color(0xFF131A26)
val BrandObsidianOnTertiary = Color(0xFFFFFFFF)
val BrandObsidianContainer = Color(0xFF1F2A3C)
val BrandObsidianOnContainer = Color(0xFFF4F7FC)

val BrandDangerRed = Color(0xFFE53935)
val BrandDangerRedOn = Color(0xFFFFFFFF)
val BrandDangerRedContainer = Color(0xFFFEECEC)
val BrandDangerRedOnContainer = Color(0xFF8E1B18)

val LightBackground = Color(0xFFF2F6FC)
val LightOnBackground = Color(0xFF0F172A)
val LightSurface = Color(0xFFF2F6FC)
val LightOnSurface = Color(0xFF0F172A)
val LightSurfaceVariant = Color(0xFFE2EBF7)
val LightOnSurfaceVariant = Color(0xFF475569)
val LightOutline = Color(0xFF94A3B8)
val LightOutlineVariant = Color(0xCCE2E8F0)
// Translucent frosted white glass card tiers
val LightSurfaceContainerLowest = Color(0xD6FFFFFF)
val LightSurfaceContainerLow = Color(0xC2FFFFFF)
val LightSurfaceContainer = Color(0xB8E9F1FC)
val LightSurfaceContainerHigh = Color(0xCCDDE8F7)
val LightSurfaceContainerHighest = Color(0xFFD2E0F2)

// Warm Kinetic Editorial — Dark Palette
val DarkCoralPrimary = Color(0xFFFF733E)
val DarkCoralOnPrimary = Color(0xFF2B0B00)
val DarkCoralContainer = Color(0xFF4F1A06)
val DarkCoralOnContainer = Color(0xFFFFDDD0)

val DarkLimeSecondary = Color(0xFFC9ED6A)
val DarkLimeOnSecondary = Color(0xFF151E02)
val DarkLimeContainer = Color(0xFF2D3C08)
val DarkLimeOnSecondaryContainer = Color(0xFFE4F7AD)

val DarkObsidianTertiary = Color(0xFFF5F2EC)
val DarkObsidianOnTertiary = Color(0xFF141414)
val DarkObsidianContainer = Color(0xFF252529)
val DarkObsidianOnContainer = Color(0xFFF5F2EC)

val DarkDangerRed = Color(0xFFFF6B6B)
val DarkDangerRedOn = Color(0xFF420A0A)
val DarkDangerRedContainer = Color(0xFF421010)
val DarkDangerRedOnContainer = Color(0xFFFFD6D6)

val DarkBackground = Color(0xFF0E0E10)
val DarkOnBackground = Color(0xFFF5F2EC)
val DarkSurface = Color(0xFF0E0E10)
val DarkOnSurface = Color(0xFFF5F2EC)
val DarkSurfaceVariant = Color(0xFF232327)
val DarkOnSurfaceVariant = Color(0xFFA39E95)
val DarkOutline = Color(0xFF56534D)
val DarkOutlineVariant = Color(0xFF26262A)
val DarkSurfaceContainerLowest = Color(0xFF17171A)
val DarkSurfaceContainerLow = Color(0xFF1C1C20)
val DarkSurfaceContainer = Color(0xFF232328)
val DarkSurfaceContainerHigh = Color(0xFF2B2B31)
val DarkSurfaceContainerHighest = Color(0xFF34343B)

@Immutable
data class PharmacySemanticColors(
    val isDark: Boolean,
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
    val glassSurface: Color,
    val glassBorder: Color,
    val shimmerBase: Color,
    val shimmerHighlight: Color,
    val obsidian: Color,
    val obsidianElevated: Color,
    val onObsidian: Color,
    val onObsidianMuted: Color,
    val dockBackground: Color,
    val dockBorder: Color,
    val dockItemMuted: Color,
    val lime: Color,
    val onLime: Color,
    val coral: Color,
    val onCoral: Color,
    val heroGlowPeach: Color,
    val heroGlowLavender: Color,
    val heroGlowAqua: Color,
    val heroGlowLime: Color,
)

val LightSemanticColors = PharmacySemanticColors(
    isDark = false,
    success = Color(0xFF2B8A14),
    successContainer = Color(0xDCF0FDD2),
    onSuccessContainer = Color(0xFF1B4B08),
    warning = Color(0xFFD97706),
    warningContainer = Color(0xE6FFF4D6),
    onWarningContainer = Color(0xFF7C3F00),
    danger = Color(0xFFE53935),
    dangerContainer = Color(0xE6FEE8E8),
    onDangerContainer = Color(0xFF8E1B18),
    info = Color(0xFF4F46E5),
    infoContainer = Color(0xDCEBEBFF),
    onInfoContainer = Color(0xFF2E268A),
    border = Color(0xD9FFFFFF),
    glassSurface = Color(0xCEFFFFFF),
    glassBorder = Color(0xF5FFFFFF),
    shimmerBase = Color(0xFFE2EBF7),
    shimmerHighlight = Color(0xFFFDFEFF),
    obsidian = Color(0xEB111827),
    obsidianElevated = Color(0xFF1E293B),
    onObsidian = Color(0xFFFFFFFF),
    onObsidianMuted = Color(0xFFBAC4D6),
    dockBackground = Color(0xDEFFFFFF),
    dockBorder = Color(0xF7FFFFFF),
    dockItemMuted = Color(0xFF475569),
    lime = Color(0xFFBDF24A),
    onLime = Color(0xFF0F172A),
    coral = Color(0xFFFF5E24),
    onCoral = Color(0xFFFFFFFF),
    heroGlowPeach = Color(0xFFFFCBB3),
    heroGlowLavender = Color(0xFFD7CBFF),
    heroGlowAqua = Color(0xFFBCEBFF),
    heroGlowLime = Color(0xFFD9F9B8),
)

val DarkSemanticColors = PharmacySemanticColors(
    isDark = true,
    success = Color(0xFFC9ED6A),
    successContainer = Color(0xFF273607),
    onSuccessContainer = Color(0xFFE2F7AD),
    warning = Color(0xFFFBBF24),
    warningContainer = Color(0xFF3E2605),
    onWarningContainer = Color(0xFFFEF0C7),
    danger = Color(0xFFFF6B6B),
    dangerContainer = Color(0xFF421010),
    onDangerContainer = Color(0xFFFFD6D6),
    info = Color(0xFFA79FFF),
    infoContainer = Color(0xFF241F4B),
    onInfoContainer = Color(0xFFE3DFFF),
    border = Color(0xFF26262A),
    glassSurface = Color(0xFF17171A),
    glassBorder = Color(0xFF2B2B31),
    shimmerBase = Color(0xFF1B1B1F),
    shimmerHighlight = Color(0xFF28282E),
    obsidian = Color(0xFF1D1D21),
    obsidianElevated = Color(0xFF2A2A30),
    onObsidian = Color(0xFFF5F2EC),
    onObsidianMuted = Color(0xFF9F9B93),
    dockBackground = Color(0xF01B1B20),
    dockBorder = Color(0xFF2E2E35),
    dockItemMuted = Color(0xFF9F9B93),
    lime = Color(0xFFC9ED6A),
    onLime = Color(0xFF141414),
    coral = Color(0xFFFF733E),
    onCoral = Color(0xFFFFFFFF),
    heroGlowPeach = Color(0xFF2D1912),
    heroGlowLavender = Color(0xFF1D182C),
    heroGlowAqua = Color(0xFF10222B),
    heroGlowLime = Color(0xFF1A2512),
)

val LocalPharmacySemanticColors = staticCompositionLocalOf { LightSemanticColors }
