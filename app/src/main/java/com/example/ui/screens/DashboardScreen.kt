package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.ExpiryStatus
import com.example.data.model.InvoiceWithItems
import com.example.data.model.Medicine
import com.example.data.model.StockStatus
import com.example.domain.Permission
import com.example.ui.components.EmptyInventoryIllustration
import com.example.ui.components.KpiGridSkeleton
import com.example.ui.components.MedicineCardSkeleton
import com.example.ui.components.MedicineInventoryCard
import com.example.ui.components.PharmacyMotion
import com.example.ui.components.SectionHeader
import com.example.ui.screens.dashboard.CoralTicketHeroCard
import com.example.ui.screens.dashboard.DashboardFilterChipData
import com.example.ui.screens.dashboard.DashboardFilterPillStrip
import com.example.ui.screens.dashboard.DashboardHeader
import com.example.ui.screens.dashboard.ObsidianEarningsHeroCard
import com.example.ui.screens.dashboard.RecentInvoiceRowCard
import com.example.ui.screens.dashboard.UnifiedDashboardSearchBar
import com.example.ui.screens.dashboard.urgentTicketBadges
import com.example.ui.state.InventoryFilter
import com.example.ui.state.PharmacyUiState
import com.example.ui.state.ScannerMode
import com.example.ui.state.formatMoney
import com.example.ui.theme.semanticColors

/**
 * Editorial Warm Kinetic Dashboard inspired by the reference design:
 * - Soft peach/lavender atmospheric glow fading into warm cream canvas
 * - Bold 2-line editorial headline with coral accent
 * - Pill search bar + obsidian barcode scan icon button
 * - Obsidian Hero Summary Card with animated Electric Lime sales ring
 * - Smooth animated filter pill strip
 * - Signature Coral-Orange Ticket Hero Card with side cutouts
 * - Clean rounded white alert & invoice rows
 */
@Composable
fun DashboardScreen(
    uiState: PharmacyUiState,
    onCurrencyChanged: (String) -> Unit,
    onSearchSubmit: (String) -> Unit,
    onOpenScanner: (ScannerMode) -> Unit,
    onOpenAddMedicine: () -> Unit,
    onOpenInventoryWithFilter: (InventoryFilter) -> Unit,
    onOpenReports: (initialTab: Int) -> Unit,
    onMedicineClick: (Medicine) -> Unit,
    onInvoiceClick: (InvoiceWithItems) -> Unit,
    onLoadDemoData: () -> Unit,
    onOpenStaffManagement: () -> Unit = {},
    onOpenThemeSettings: () -> Unit = {},
    onLogout: () -> Unit = {},
    isSoundMuted: Boolean = false,
    onToggleSoundMute: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val currency = uiState.currencySymbol
    val semantic = MaterialTheme.semanticColors
    var previewFilter by remember { mutableStateOf(InventoryFilter.ALL) }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val filterChips = remember(uiState.metrics) {
        val m = uiState.metrics
        listOf(
            DashboardFilterChipData(InventoryFilter.ALL, "الكل", m.totalMedicines),
            DashboardFilterChipData(InventoryFilter.LOW_STOCK, "نواقص", m.lowStockCount),
            DashboardFilterChipData(InventoryFilter.EXPIRING_SOON, "قريب الانتهاء", m.expiringSoonCount),
            DashboardFilterChipData(InventoryFilter.EXPIRED, "منتهي", m.expiredCount),
            DashboardFilterChipData(InventoryFilter.OUT_OF_STOCK, "نفد", m.outOfStockCount),
        )
    }

    val previewMedicines = remember(uiState.allMedicines, uiState.alertMedicines, previewFilter) {
        when (previewFilter) {
            InventoryFilter.ALL -> uiState.alertMedicines.ifEmpty { uiState.allMedicines }
            InventoryFilter.LOW_STOCK -> uiState.allMedicines.filter { it.stockStatus == StockStatus.LOW_STOCK }
            InventoryFilter.OUT_OF_STOCK -> uiState.allMedicines.filter { it.stockStatus == StockStatus.OUT_OF_STOCK }
            InventoryFilter.EXPIRING_SOON -> uiState.allMedicines.filter { it.expiryStatus() == ExpiryStatus.EXPIRING_SOON }
            InventoryFilter.EXPIRED -> uiState.allMedicines.filter { it.expiryStatus() == ExpiryStatus.EXPIRED }
            InventoryFilter.IN_STOCK -> uiState.allMedicines.filter { it.stockStatus == StockStatus.IN_STOCK }
        }
    }

    val topUrgent = uiState.alertMedicines.firstOrNull()

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                        DashboardHeader(
                            currency = currency,
                            pharmacySettings = uiState.pharmacySettings,
                            currentUser = uiState.currentUser,
                            themeMode = uiState.themeMode,
                            isSoundMuted = isSoundMuted,
                            onToggleSoundMute = onToggleSoundMute,
                            onCurrencyChanged = onCurrencyChanged,
                            onOpenStaffManagement = onOpenStaffManagement,
                            onOpenThemeSettings = onOpenThemeSettings,
                            onLogout = onLogout,
                        )

                        // Editorial 2-line Headline
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "أدر صيدليتك",
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontSize = 31.sp,
                                    lineHeight = 36.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = "بسرعة وثقة.",
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontSize = 31.sp,
                                    lineHeight = 36.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = semantic.coral,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${uiState.metrics.totalMedicines} صنف متاح • ${uiState.metrics.totalAlertsCount} تنبيه يحتاج مراجعة",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        UnifiedDashboardSearchBar(
                            onSearchSubmit = onSearchSubmit,
                            onScanClick = {
                                onOpenScanner(
                                    if (uiState.can(Permission.SELL)) {
                                        ScannerMode.DISPENSE
                                    } else {
                                        ScannerMode.CHECK
                                    },
                                )
                            },
                        )
                }
            }

            if (!uiState.isLoaded) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 720.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        KpiGridSkeleton()
                        repeat(3) { MedicineCardSkeleton() }
                    }
                }
            } else {
                // Obsidian Earnings Ring Hero Card
                item {
                    AnimatedVisibility(
                        visible = visible,
                        enter = fadeIn(tween(PharmacyMotion.SCREEN_FADE_MS, easing = PharmacyMotion.Easing)),
                    ) {
                        ObsidianEarningsHeroCard(
                            metrics = uiState.metrics,
                            currency = currency,
                            onSalesClick = { onOpenReports(1) },
                            onShortagesClick = {
                                onOpenInventoryWithFilter(
                                    if (uiState.metrics.outOfStockCount > 0 && uiState.metrics.lowStockCount == 0) {
                                        InventoryFilter.OUT_OF_STOCK
                                    } else {
                                        InventoryFilter.LOW_STOCK
                                    },
                                )
                            },
                            onExpiringClick = {
                                onOpenInventoryWithFilter(
                                    if (uiState.metrics.expiredCount > 0 && uiState.metrics.expiringSoonCount == 0) {
                                        InventoryFilter.EXPIRED
                                    } else {
                                        InventoryFilter.EXPIRING_SOON
                                    },
                                )
                            },
                            onItemsClick = { onOpenInventoryWithFilter(InventoryFilter.ALL) },
                            modifier = Modifier.widthIn(max = 720.dp),
                        )
                    }
                }

                if (uiState.allMedicines.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 720.dp),
                            shape = RoundedCornerShape(28.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                            border = BorderStroke(1.dp, semantic.border),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        ) {
                            EmptyInventoryIllustration(
                                title = "ابدأ بتشغيل صيدليتك",
                                description = "أضف أول دواء أو حمّل بيانات تجريبية جاهزة لاستعراض التنبيهات والفواتير.",
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Button(
                                        onClick = onOpenAddMedicine,
                                        shape = RoundedCornerShape(50.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = semantic.coral,
                                            contentColor = Color.White,
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth(0.85f)
                                            .height(50.dp)
                                            .testTag("empty_add_medicine_button"),
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.size(6.dp))
                                        Text("إضافة أول دواء")
                                    }
                                    OutlinedButton(
                                        onClick = onLoadDemoData,
                                        shape = RoundedCornerShape(50.dp),
                                        border = BorderStroke(1.dp, semantic.border),
                                        modifier = Modifier
                                            .fillMaxWidth(0.85f)
                                            .height(48.dp)
                                            .testTag("load_demo_data_button"),
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.size(6.dp))
                                        Text(stringResource(R.string.load_demo_data))
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Featured Coral-Orange Ticket Hero Card
                    item {
                        if (topUrgent != null) {
                            val (primaryBadge, secondaryBadge) = topUrgent.urgentTicketBadges()
                            CoralTicketHeroCard(
                                badgePrimary = primaryBadge,
                                badgeSecondary = secondaryBadge,
                                title = topUrgent.name,
                                subtitle = listOf(topUrgent.scientificName, topUrgent.warehouseSection)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" • ")
                                    .ifBlank { topUrgent.category },
                                highlightValue = if (topUrgent.salePrice > 0.0) {
                                    formatMoney(topUrgent.salePrice, currency)
                                } else {
                                    "${topUrgent.quantity} ${topUrgent.unitLabel}"
                                },
                                highlightLabel = if (topUrgent.salePrice > 0.0) {
                                    "سعر ${topUrgent.unitLabel} • ${topUrgent.formattedExpiryDate()}"
                                } else {
                                    "تاريخ الصلاحية: ${topUrgent.formattedExpiryDate()}"
                                },
                                ctaLabel = "مراجعة",
                                onClick = { onMedicineClick(topUrgent) },
                                modifier = Modifier.widthIn(max = 720.dp),
                                testTag = "dashboard_ticket_hero",
                            )
                        } else {
                            CoralTicketHeroCard(
                                badgePrimary = "المخزون مستقر",
                                badgeSecondary = "${uiState.metrics.totalUnits} وحدة",
                                title = "جاهز للصرف السريع",
                                subtitle = "امسح باركود الدواء لإضافته مباشرة إلى الفاتورة وإصدار الإيصال.",
                                highlightValue = formatMoney(uiState.metrics.todaySalesRevenue, currency),
                                highlightLabel = "${uiState.metrics.todayInvoicesCount} فاتورة صادرة اليوم",
                                ctaLabel = "امسح الآن",
                                onClick = {
                                    onOpenScanner(
                                        if (uiState.can(Permission.SELL)) ScannerMode.DISPENSE else ScannerMode.CHECK,
                                    )
                                },
                                modifier = Modifier.widthIn(max = 720.dp),
                                testTag = "dashboard_ticket_hero",
                            )
                        }
                    }

                    // Filter pill strip + animated preview section
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 720.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SectionHeader(
                                title = if (uiState.alertMedicines.isNotEmpty()) "التنبيهات والأصناف" else "الأصناف المتوفرة",
                                actionLabel = stringResource(R.string.view_all),
                                onActionClick = { onOpenInventoryWithFilter(previewFilter) },
                            )
                            DashboardFilterPillStrip(
                                chips = filterChips,
                                selectedFilter = previewFilter,
                                onSelect = { previewFilter = it },
                            )
                        }
                    }

                    item {
                        AnimatedContent(
                            targetState = previewFilter to previewMedicines.take(3),
                            transitionSpec = {
                                fadeIn(tween(PharmacyMotion.SCREEN_FADE_MS, easing = PharmacyMotion.Easing)) togetherWith
                                    fadeOut(tween(PharmacyMotion.SCREEN_EXIT_MS, easing = PharmacyMotion.Easing))
                            },
                            label = "dashboard_filter_preview",
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 720.dp),
                        ) { (_, meds) ->
                            if (meds.isEmpty()) {
                                Card(
                                    shape = RoundedCornerShape(24.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                                    border = BorderStroke(1.dp, semantic.border),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "لا توجد أصناف ضمن هذا التصنيف حالياً.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(18.dp),
                                    )
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    meds.forEach { med ->
                                        MedicineInventoryCard(
                                            medicine = med,
                                            currencySymbol = currency,
                                            onClick = { onMedicineClick(med) },
                                            modifier = Modifier.testTag("dashboard_alert_item_${med.id}"),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Compact recent invoices preview (max 2)
                    if (uiState.allInvoices.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = "آخر الفواتير",
                                actionLabel = stringResource(R.string.view_all),
                                onActionClick = { onOpenReports(1) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 720.dp),
                            )
                        }
                        items(items = uiState.allInvoices.take(2), key = { "dash_inv_${it.invoice.id}" }) { invWithItems ->
                            RecentInvoiceRowCard(
                                invoiceWithItems = invWithItems,
                                currency = currency,
                                showProfit = uiState.can(Permission.VIEW_REPORTS),
                                onClick = { onInvoiceClick(invWithItems) },
                                modifier = Modifier.widthIn(max = 720.dp),
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(10.dp)) }
        }
    }
}
