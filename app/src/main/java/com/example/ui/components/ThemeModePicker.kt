package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.state.AppThemeMode
import com.example.ui.theme.semanticColors

@Composable
fun ThemeModeSelectorCard(
    currentMode: AppThemeMode,
    onSelectMode: (AppThemeMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = MaterialTheme.semanticColors
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, semantic.glassBorder),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "مظهر التطبيق",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "اختر الوضع النهاري الزجاجي الزاهي أو الليلي أو حسب إعدادات الجهاز.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ThemeOptionTile(
                    label = AppThemeMode.DAY_GLASS.labelAr,
                    icon = Icons.Rounded.LightMode,
                    selected = currentMode == AppThemeMode.DAY_GLASS,
                    onClick = { onSelectMode(AppThemeMode.DAY_GLASS) },
                    testTag = "theme_option_day_glass",
                    modifier = Modifier.weight(1f),
                )
                ThemeOptionTile(
                    label = AppThemeMode.DARK.labelAr,
                    icon = Icons.Rounded.DarkMode,
                    selected = currentMode == AppThemeMode.DARK,
                    onClick = { onSelectMode(AppThemeMode.DARK) },
                    testTag = "theme_option_dark",
                    modifier = Modifier.weight(1f),
                )
                ThemeOptionTile(
                    label = AppThemeMode.SYSTEM.labelAr,
                    icon = Icons.Rounded.BrightnessAuto,
                    selected = currentMode == AppThemeMode.SYSTEM,
                    onClick = { onSelectMode(AppThemeMode.SYSTEM) },
                    testTag = "theme_option_system",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ThemeOptionTile(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val semantic = MaterialTheme.semanticColors
    val bg by animateColorAsState(
        targetValue = if (selected) semantic.coral else MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = tween(PharmacyMotion.SCREEN_FADE_MS, easing = PharmacyMotion.Easing),
        label = "theme_tile_bg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
        animationSpec = tween(PharmacyMotion.SCREEN_FADE_MS, easing = PharmacyMotion.Easing),
        label = "theme_tile_fg",
    )
    val borderColor = if (selected) semantic.coral else semantic.border

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = bg,
        contentColor = fg,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .heightIn(min = 68.dp)
            .testTag(testTag),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fg,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = fg,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun ThemeSettingsDialog(
    currentMode: AppThemeMode,
    onSelectMode: (AppThemeMode) -> Unit,
    onDismiss: () -> Unit,
) {
    ScaleFadeDialog(
        onDismissRequest = onDismiss,
        title = { Text("إعدادات المظهر") },
        text = {
            ThemeModeSelectorCard(
                currentMode = currentMode,
                onSelectMode = onSelectMode,
            )
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("theme_settings_close_button"),
            ) {
                Text("تم")
            }
        },
    )
}
