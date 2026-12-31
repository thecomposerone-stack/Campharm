package com.example.ui.screens.dashboard

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.ArrowOutward
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.ExpiryStatus
import com.example.data.model.InvoiceWithItems
import com.example.data.model.Medicine
import com.example.data.model.PharmacySettings
import com.example.data.model.UserSummary
import com.example.domain.Permission
import com.example.ui.screens.PharmacyLogoAvatar
import com.example.ui.state.DashboardMetrics
import com.example.ui.state.AppThemeMode
import com.example.ui.state.InventoryFilter
import com.example.ui.state.formatMoney
import com.example.ui.theme.semanticColors
import com.example.ui.theme.tabularMono
import java.util.Calendar

private val supportedCurrencies = listOf(
    "ر.س" to "ريال سعودي",
    "د.إ" to "درهم إماراتي",
    "د.أ" to "دينار أردني",
    "ج.م" to "جنيه مصري",
    "ج.س" to "جنيه سوداني",
    "د.ك" to "دينار كويتي",
    "د.ع" to "دينار عراقي",
    "$" to "دولار أمريكي",
)

@Composable
fun DashboardHeader(
    currency: String,
    pharmacySettings: PharmacySettings,
    currentUser: UserSummary?,
    onCurrencyChanged: (String) -> Unit,
    onOpenStaffManagement: () -> Unit,
    onOpenThemeSettings: () -> Unit = {},
    onLogout: () -> Unit,
    themeMode: AppThemeMode = AppThemeMode.DAY_GLASS,
    isSoundMuted: Boolean = false,
    onToggleSoundMute: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val semantic = MaterialTheme.semanticColors
    var currencyMenuExpanded by remember { mutableStateOf(false) }
    var accountMenuExpanded by remember { mutableStateOf(false) }
    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when (hour) {
            in 4..11 -> "صباح الخير"
            in 12..17 -> "طاب يومك"
            else -> "مساء الخير"
        }
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f),
        ) {
            Surface(
                shape = CircleShape,
                border = BorderStroke(2.dp, MaterialTheme.colorScheme.surfaceContainerLowest),
                shadowElevation = 2.dp,
            ) {
                PharmacyLogoAvatar(
                    logoPath = pharmacySettings.logoPath,
                    sizeDp = 46,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = currentUser?.let { "$greeting، ${it.displayName.substringBefore(" ")}" } ?: greeting,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = pharmacySettings.pharmacyName.ifBlank { "CamPharma • صيدليتي" } +
                        (currentUser?.let { " • ${it.role.labelAr}" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                onClick = onToggleSoundMute,
                color = if (isSoundMuted) semantic.dangerContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
                contentColor = if (isSoundMuted) semantic.onDangerContainer else MaterialTheme.colorScheme.onBackground,
                shape = CircleShape,
                border = BorderStroke(
                    1.dp,
                    if (isSoundMuted) semantic.danger.copy(alpha = 0.4f) else semantic.border,
                ),
                shadowElevation = 1.dp,
                modifier = Modifier.testTag("header_sound_mute_toggle"),
            ) {
                Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isSoundMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                        contentDescription = if (isSoundMuted) "تشغيل أصوات الكاشير" else "كتم أصوات الكاشير",
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Box {
                Surface(
                    onClick = { currencyMenuExpanded = true },
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, semantic.border),
                    shadowElevation = 1.dp,
                    modifier = Modifier.testTag("currency_selector_button"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = currency,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                DropdownMenu(
                    expanded = currencyMenuExpanded,
                    onDismissRequest = { currencyMenuExpanded = false },
                ) {
                    supportedCurrencies.forEach { (sym, name) ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "$sym  •  $name",
                                    fontWeight = if (sym == currency) FontWeight.Bold else FontWeight.Normal,
                                )
                            },
                            onClick = {
                                onCurrencyChanged(sym)
                                currencyMenuExpanded = false
                            },
                        )
                    }
                }
            }

            Box {
                Surface(
                    onClick = { accountMenuExpanded = true },
                    shape = CircleShape,
                    color = semantic.obsidian,
                    contentColor = semantic.onObsidian,
                    shadowElevation = 2.dp,
                    modifier = Modifier.testTag("dashboard_account_menu_button"),
                ) {
                    Box(
                        modifier = Modifier.size(48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ManageAccounts,
                            contentDescription = "الحساب والإدارة",
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
                DropdownMenu(
                    expanded = accountMenuExpanded,
                    onDismissRequest = { accountMenuExpanded = false },
                ) {
                    currentUser?.let { user ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(user.displayName, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "@${user.username} • ${user.role.labelAr}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                            onClick = { accountMenuExpanded = false },
                            enabled = false,
                        )
                        HorizontalDivider()
                        if (user.hasPermission(Permission.MANAGE_STAFF)) {
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(Icons.Outlined.ManageAccounts, contentDescription = null)
                                },
                                text = { Text("إدارة العاملين والشعار") },
                                onClick = {
                                    accountMenuExpanded = false
                                    onOpenStaffManagement()
                                },
                            )
                        }
                    }
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                imageVector = if (semantic.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = null,
                            )
                        },
                        text = { Text("مظهر التطبيق (${themeMode.labelAr})") },
                        onClick = {
                            accountMenuExpanded = false
                            onOpenThemeSettings()
                        },
                        modifier = Modifier.testTag("menu_theme_settings_item"),
                    )
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.Logout,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        },
                        text = {
                            Text("تسجيل الخروج", color = MaterialTheme.colorScheme.error)
                        },
                        onClick = {
                            accountMenuExpanded = false
                            onLogout()
                        },
                    )
                }
            }
        }
    }
}

/** Pill search input paired with a separate circular obsidian barcode scanner button. */
@Composable
fun UnifiedDashboardSearchBar(
    onSearchSubmit: (String) -> Unit,
    onScanClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = MaterialTheme.semanticColors
    var query by remember { mutableStateOf("") }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = {
                Text(
                    text = "ابحث عن دواء أو باركود...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(
                            imageVector = Icons.Rounded.Clear,
                            contentDescription = "مسح البحث",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearchSubmit(query) }),
            shape = RoundedCornerShape(50.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                focusedBorderColor = semantic.coral,
                unfocusedBorderColor = semantic.border.copy(alpha = 0.7f),
            ),
            modifier = Modifier
                .weight(1f)
                .testTag("dashboard_search_input"),
        )

        Surface(
            onClick = onScanClick,
            shape = RoundedCornerShape(18.dp),
            color = semantic.obsidian,
            contentColor = semantic.onObsidian,
            shadowElevation = 3.dp,
            modifier = Modifier.testTag("hero_scan_button"),
        ) {
            Box(
                modifier = Modifier.size(54.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.QrCodeScanner,
                    contentDescription = stringResource(R.string.cd_scan_barcode),
                    tint = semantic.lime,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

/** Obsidian Hero Summary Card with animated Electric Lime ring (inspired by reference right phone). */
@Composable
fun ObsidianEarningsHeroCard(
    metrics: DashboardMetrics,
    currency: String,
    onSalesClick: () -> Unit,
    onShortagesClick: () -> Unit,
    onExpiringClick: () -> Unit,
    onItemsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = MaterialTheme.semanticColors
    var animateTrigger by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animateTrigger = true }

    val targetProgress = remember(metrics.todayInvoicesCount, metrics.totalMedicines, metrics.totalAlertsCount) {
        when {
            metrics.todayInvoicesCount > 0 -> (metrics.todayInvoicesCount / 15f).coerceIn(0.28f, 0.94f)
            metrics.totalMedicines > 0 -> {
                val healthyRatio = (metrics.totalMedicines - metrics.totalAlertsCount).coerceAtLeast(1).toFloat() / metrics.totalMedicines
                healthyRatio.coerceIn(0.22f, 0.9f)
            }
            else -> 0.14f
        }
    }
    val sweepFraction by animateFloatAsState(
        targetValue = if (animateTrigger) targetProgress else 0f,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "hero_ring_sweep",
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("kpi_sales_card")
            .clickable(onClick = onSalesClick),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = semantic.obsidian),
        border = BorderStroke(
            width = 1.dp,
            color = if (semantic.isDark) semantic.glassBorder else Color.White.copy(alpha = 0.28f),
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    // Subtle diagonal sheen across obsidian surface
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.06f),
                                Color.Transparent,
                                Color.White.copy(alpha = 0.03f),
                            ),
                            start = Offset(0f, 0f),
                            end = Offset(size.width, size.height),
                        ),
                    )
                }
                .padding(18.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "ملخص اليوم",
                        style = MaterialTheme.typography.titleMedium,
                        color = semantic.onObsidian,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Surface(
                        onClick = onExpiringClick,
                        shape = RoundedCornerShape(50.dp),
                        color = semantic.obsidianElevated,
                        modifier = Modifier.testTag("kpi_expiring_card"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Schedule,
                                contentDescription = null,
                                tint = semantic.lime,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "قريب الانتهاء: ${metrics.expiringWithin30DaysCount}",
                                style = MaterialTheme.typography.labelSmall.tabularMono(FontWeight.Medium),
                                color = semantic.onObsidian,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    // Circular Electric Lime Sales Ring
                    Box(
                        modifier = Modifier.size(116.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        val trackColor = Color.White.copy(alpha = 0.14f)
                        val limeColor = semantic.lime
                        Canvas(modifier = Modifier.size(116.dp)) {
                            val strokeWidth = 10.dp.toPx()
                            val inset = strokeWidth / 2f
                            drawArc(
                                color = trackColor,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = Size(size.width - strokeWidth, size.height - strokeWidth),
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                            )
                            drawArc(
                                color = limeColor,
                                startAngle = -90f,
                                sweepAngle = 360f * sweepFraction,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = Size(size.width - strokeWidth, size.height - strokeWidth),
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                            )
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.padding(horizontal = 12.dp),
                        ) {
                            Text(
                                text = formatMoney(metrics.todaySalesRevenue, currency),
                                style = MaterialTheme.typography.titleSmall.tabularMono(FontWeight.Bold).copy(fontSize = 13.sp),
                                color = semantic.onObsidian,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "مبيعات اليوم",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = semantic.onObsidianMuted,
                                maxLines = 1,
                            )
                        }
                    }

                    // Stacked metric rows
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ObsidianMetricRow(
                            icon = Icons.Outlined.ReceiptLong,
                            value = "${metrics.todayInvoicesCount}",
                            label = "فواتير اليوم",
                            accent = semantic.lime,
                            onClick = onSalesClick,
                        )
                        val shortages = metrics.lowStockCount + metrics.outOfStockCount
                        ObsidianMetricRow(
                            icon = Icons.Outlined.WarningAmber,
                            value = "$shortages",
                            label = "نواقص المخزون",
                            accent = if (shortages > 0) semantic.coral else semantic.lime,
                            onClick = onShortagesClick,
                            testTag = "kpi_low_stock_card",
                        )
                        ObsidianMetricRow(
                            icon = Icons.Outlined.MedicalServices,
                            value = "${metrics.totalMedicines}",
                            label = "أصناف (${metrics.totalUnits} وحدة)",
                            accent = semantic.onObsidian,
                            onClick = onItemsClick,
                            testTag = "kpi_items_card",
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ObsidianMetricRow(
    icon: ImageVector,
    value: String,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    testTag: String = "",
) {
    val semantic = MaterialTheme.semanticColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(semantic.obsidianElevated),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(17.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.tabularMono(FontWeight.Bold),
                color = semantic.onObsidian,
                maxLines = 1,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = semantic.onObsidianMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Coral-Orange Ticket Hero Card with real semicircular side notches and dashed perforation line
 * (faithful recreation of the featured ticket card in the left reference phone).
 */
@Composable
fun CoralTicketHeroCard(
    badgePrimary: String,
    badgeSecondary: String,
    title: String,
    subtitle: String,
    highlightValue: String,
    highlightLabel: String,
    ctaLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "",
) {
    val semantic = MaterialTheme.semanticColors
    val canvasBg = MaterialTheme.colorScheme.background
    val coralBg = semantic.coral

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
            .clip(RoundedCornerShape(28.dp))
            .drawBehind {
                val r = 28.dp.toPx()
                val notchRadius = 11.dp.toPx()
                val dividerY = size.height * 0.58f

                drawRoundRect(
                    color = coralBg,
                    cornerRadius = CornerRadius(r, r),
                )
                // Side semicircular ticket notches matching outer canvas color
                drawCircle(
                    color = canvasBg,
                    radius = notchRadius,
                    center = Offset(0f, dividerY),
                )
                drawCircle(
                    color = canvasBg,
                    radius = notchRadius,
                    center = Offset(size.width, dividerY),
                )
                // Dashed perforation line between notches
                drawLine(
                    color = Color.White.copy(alpha = 0.42f),
                    start = Offset(notchRadius + 10.dp.toPx(), dividerY),
                    end = Offset(size.width - notchRadius - 10.dp.toPx(), dividerY),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f),
                )
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(50.dp),
                        color = semantic.obsidian,
                    ) {
                        Text(
                            text = badgePrimary,
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.onObsidian,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50.dp),
                        color = Color.White.copy(alpha = 0.24f),
                    ) {
                        Text(
                            text = badgeSecondary,
                            style = MaterialTheme.typography.labelSmall.tabularMono(FontWeight.SemiBold),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.88f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = highlightValue,
                        style = MaterialTheme.typography.headlineMedium.tabularMono(FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                    )
                    Text(
                        text = highlightLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50.dp),
                    color = semantic.obsidian,
                    contentColor = semantic.onObsidian,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = ctaLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Icon(
                            imageVector = Icons.Rounded.ArrowOutward,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

data class DashboardFilterChipData(
    val filter: InventoryFilter,
    val label: String,
    val count: Int,
)

/** Smooth animated pill filter strip matching the reference design's category chips. */
@Composable
fun DashboardFilterPillStrip(
    chips: List<DashboardFilterChipData>,
    selectedFilter: InventoryFilter,
    onSelect: (InventoryFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = MaterialTheme.semanticColors
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(items = chips, key = { it.filter.name }) { chip ->
            val selected = chip.filter == selectedFilter
            val bgColor by animateColorAsState(
                targetValue = if (selected) semantic.obsidian else MaterialTheme.colorScheme.surfaceContainerLowest,
                animationSpec = tween(150, easing = FastOutSlowInEasing),
                label = "chip_bg",
            )
            val contentColor by animateColorAsState(
                targetValue = if (selected) semantic.onObsidian else MaterialTheme.colorScheme.onSurface,
                animationSpec = tween(150, easing = FastOutSlowInEasing),
                label = "chip_fg",
            )
            val badgeBg by animateColorAsState(
                targetValue = if (selected) semantic.lime else MaterialTheme.colorScheme.surfaceContainer,
                animationSpec = tween(150, easing = FastOutSlowInEasing),
                label = "chip_badge_bg",
            )
            val badgeFg by animateColorAsState(
                targetValue = if (selected) semantic.onLime else MaterialTheme.colorScheme.onSurfaceVariant,
                animationSpec = tween(150, easing = FastOutSlowInEasing),
                label = "chip_badge_fg",
            )

            Surface(
                onClick = { onSelect(chip.filter) },
                shape = RoundedCornerShape(50.dp),
                color = bgColor,
                border = if (selected) null else BorderStroke(1.dp, semantic.border),
                modifier = Modifier.height(48.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = badgeBg,
                    ) {
                        Text(
                            text = "${chip.count}",
                            style = MaterialTheme.typography.labelSmall.tabularMono(FontWeight.Bold),
                            color = badgeFg,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                    Text(
                        text = chip.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = contentColor,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun QuickActionTile(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = MaterialTheme.semanticColors
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, semantic.border),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(19.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
fun RecentInvoiceRowCard(
    invoiceWithItems: InvoiceWithItems,
    currency: String,
    showProfit: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = MaterialTheme.semanticColors
    val inv = invoiceWithItems.invoice
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        ),
        border = BorderStroke(1.dp, semantic.border),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            if (inv.isVoided) semantic.dangerContainer else MaterialTheme.colorScheme.surfaceContainer,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ReceiptLong,
                        contentDescription = null,
                        tint = if (inv.isVoided) semantic.danger else semantic.obsidian,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = inv.invoiceNumber,
                            style = MaterialTheme.typography.titleSmall.tabularMono(FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (inv.isVoided) {
                            Surface(
                                color = semantic.dangerContainer,
                                shape = RoundedCornerShape(50.dp),
                            ) {
                                Text(
                                    text = "ملغاة",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.onDangerContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = "${inv.customerName.ifBlank { "عميل مباشر" }} • ${inv.totalUnits} وحدة • ${inv.paymentMethod}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatMoney(inv.netTotal, currency),
                    style = MaterialTheme.typography.titleSmall.tabularMono(FontWeight.Bold),
                    color = if (inv.isVoided) semantic.danger else MaterialTheme.colorScheme.primary,
                )
                if (showProfit) {
                    Text(
                        text = if (inv.isVoided) "مرتجعة" else "ربح ${formatMoney(inv.totalProfit, currency)}",
                        style = MaterialTheme.typography.labelSmall.tabularMono(FontWeight.Normal),
                        color = if (inv.isVoided) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

fun Medicine.urgentTicketBadges(): Pair<String, String> {
    val exp = expiryStatus()
    return when {
        exp == ExpiryStatus.EXPIRED -> "منتهي الصلاحية" to "المتاح: $quantity"
        quantity <= 0 -> "نفد المخزون" to "بحاجة لتوريد"
        exp == ExpiryStatus.EXPIRING_SOON -> "ينتهي خلال ${daysUntilExpiry() ?: 0} ي" to "المتاح: $quantity"
        else -> "نقص مخزون" to "المتاح: $quantity"
    }
}
