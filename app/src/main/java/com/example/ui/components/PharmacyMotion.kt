package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.semanticColors

/**
 * Motion tokens tuned for rapid, fatigue-free RTL pharmacy workflows:
 * - Screen transitions: fast Fade Through (150ms), zero horizontal slide.
 * - Dialogs: Fade + subtle 95% -> 100% scale (150ms).
 * - Alerts: Instant (0ms) for errors, fast top banner fade (100ms) for info.
 * - Maximum duration capped at 200ms with FastOutSlowInEasing everywhere.
 */
object PharmacyMotion {
    const val SCREEN_FADE_MS = 150
    const val SCREEN_EXIT_MS = 90
    const val DIALOG_MS = 150
    const val DIALOG_EXIT_MS = 100
    const val DIALOG_INITIAL_SCALE = 0.95f
    const val ALERT_ERROR_MS = 0
    const val ALERT_INFO_MS = 100
    const val MAX_MS = 200

    val Easing = FastOutSlowInEasing

    fun screenFadeThroughEnter(): EnterTransition =
        fadeIn(animationSpec = tween(durationMillis = SCREEN_FADE_MS, easing = Easing)) +
            scaleIn(
                initialScale = 0.98f,
                animationSpec = tween(durationMillis = SCREEN_FADE_MS, easing = Easing),
            )

    fun screenFadeThroughExit(): ExitTransition =
        fadeOut(animationSpec = tween(durationMillis = SCREEN_EXIT_MS, easing = Easing))

    fun dialogEnter(): EnterTransition =
        fadeIn(animationSpec = tween(durationMillis = DIALOG_MS, easing = Easing)) +
            scaleIn(
                initialScale = DIALOG_INITIAL_SCALE,
                animationSpec = tween(durationMillis = DIALOG_MS, easing = Easing),
            )

    fun dialogExit(): ExitTransition =
        fadeOut(animationSpec = tween(durationMillis = DIALOG_EXIT_MS, easing = Easing)) +
            scaleOut(
                targetScale = DIALOG_INITIAL_SCALE,
                animationSpec = tween(durationMillis = DIALOG_EXIT_MS, easing = Easing),
            )

    fun panelEnter(): EnterTransition =
        fadeIn(animationSpec = tween(durationMillis = SCREEN_FADE_MS, easing = Easing))

    fun panelExit(): ExitTransition =
        fadeOut(animationSpec = tween(durationMillis = ALERT_INFO_MS, easing = Easing))
}

data class TopAlertState(
    val id: Long,
    val message: String,
    val isError: Boolean,
)

/**
 * Top-anchored rapid alert banner replacing slow bottom Snackbars:
 * - Error alerts (barcode error / out of stock) appear instantly at 0ms.
 * - Regular status messages fade in over 100ms using FastOutSlowInEasing.
 */
@Composable
fun TopAlertBanner(
    alert: TopAlertState?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (alert == null) return
    val semantic = MaterialTheme.semanticColors

    key(alert.id) {
        val alphaAnim = remember(alert.id, alert.isError) {
            Animatable(if (alert.isError) 1f else 0f)
        }
        LaunchedEffect(alert.id, alert.isError) {
            if (!alert.isError) {
                alphaAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = PharmacyMotion.ALERT_INFO_MS,
                        easing = PharmacyMotion.Easing,
                    ),
                )
            }
        }

        val containerColor = if (alert.isError) semantic.danger else semantic.obsidian
        val contentColor = Color.White
        val iconTint = if (alert.isError) Color.White else semantic.lime
        val borderColor = if (alert.isError) {
            Color.White.copy(alpha = 0.22f)
        } else {
            semantic.lime.copy(alpha = 0.45f)
        }

        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .graphicsLayer { alpha = alphaAnim.value },
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                color = containerColor,
                contentColor = contentColor,
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 6.dp,
                border = BorderStroke(1.dp, borderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .testTag(if (alert.isError) "top_alert_error" else "top_alert_info"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = if (alert.isError) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = alert.message,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = contentColor,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("top_alert_dismiss"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "إغلاق التنبيه",
                            tint = contentColor.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Dialog wrapper with consistent 150ms fade + subtle 95% -> 100% scale entrance
 * using FastOutSlowInEasing and warm rounded surfaces matching the app theme.
 */
@Composable
fun ScaleFadeDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val semantic = MaterialTheme.semanticColors
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = PharmacyMotion.dialogEnter(),
            exit = PharmacyMotion.dialogExit(),
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = if (semantic.isDark) {
                    MaterialTheme.colorScheme.surfaceContainerLowest
                } else {
                    Color.White.copy(alpha = 0.90f)
                },
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.dp, semantic.glassBorder),
                shadowElevation = if (semantic.isDark) 8.dp else 12.dp,
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 420.dp),
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        androidx.compose.material3.ProvideTextStyle(
                            value = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            content = title,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                    ) {
                        androidx.compose.material3.ProvideTextStyle(
                            value = MaterialTheme.typography.bodyMedium,
                            content = text,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        dismissButton?.invoke()
                        confirmButton()
                    }
                }
            }
        }
    }
}
