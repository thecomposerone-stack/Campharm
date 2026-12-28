package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.InvoiceWithItems
import com.example.data.model.Medicine
import com.example.ui.components.EmptyInventoryIllustration
import com.example.ui.components.KpiGridSkeleton
import com.example.ui.components.KpiSummaryCard
import com.example.ui.components.MedicineCardSkeleton
import com.example.ui.components.MedicineInventoryCard
import com.example.ui.components.SectionHeader
import com.example.ui.screens.dashboard.DashboardHeader
import com.example.ui.screens.dashboard.RecentInvoiceRowCard
import com.example.ui.screens.dashboard.UnifiedDashboardSearchBar
import com.example.ui.state.InventoryFilter
import com.example.ui.state.PharmacyUiState
import com.example.ui.state.ScannerMode
import com.example.ui.state.formatMoney
import com.example.ui.theme.semanticColors

/**
 * 3-Second Glance Dashboard:
 * - Calm greeting header + unified search bar with embedded camera barcode icon
 * - Crisp 2×2 flat Bento KPI grid
 * - Maximum 3 urgent alert cards + "عرض الكل"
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
    onLogout: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val currency = uiState.currencySymbol
    val semantic = MaterialTheme.semanticColors

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DashboardHeader(
                    currency = currency,
                    pharmacySettings = uiState.pharmacySettings,
                    currentUser = uiState.currentUser,
                    onCurrencyChanged = onCurrencyChanged,
                    onOpenStaffManagement = onOpenStaffManagement,
                    onLogout = onLogout,
                )
                UnifiedDashboardSearchBar(
                    onSearchSubmit = onSearchSubmit,
                    onScanClick = {
                        onOpenScanner(
                            if (uiState.can(com.example.domain.Permission.SELL)) {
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
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Row 1: Today's sales / invoices + Low/out stock
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        KpiSummaryCard(
                            title = "مبيعات اليوم",
                            value = formatMoney(uiState.metrics.todaySalesRevenue, currency),
                            subtitle = "${uiState.metrics.todayInvoicesCount} فاتورة اليوم",
                            icon = Icons.Outlined.Payments,
                            accentColor = MaterialTheme.colorScheme.primary,
                            accentContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            onClick = { onOpenReports(1) },
                            modifier = Modifier.weight(1f),
                            testTag = "kpi_sales_card",
                        )
                        val shortages = uiState.metrics.lowStockCount + uiState.metrics.outOfStockCount
                        KpiSummaryCard(
                            title = "نواقص المخزون",
                            value = "$shortages",
                            subtitle = "نفد ${uiState.metrics.outOfStockCount} • منخفض ${uiState.metrics.lowStockCount}",
                            icon = Icons.Outlined.WarningAmber,
                            accentColor = if (uiState.metrics.outOfStockCount > 0) semantic.danger else semantic.warning,
                            accentContainerColor = if (uiState.metrics.outOfStockCount > 0) semantic.dangerContainer else semantic.warningContainer,
                            onClick = {
                                onOpenInventoryWithFilter(
                                    if (uiState.metrics.outOfStockCount > 0 && uiState.metrics.lowStockCount == 0) {
                                        InventoryFilter.OUT_OF_STOCK
                                    } else {
                                        InventoryFilter.LOW_STOCK
                                    },
                                )
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "kpi_low_stock_card",
                        )
                    }

                    // Row 2: Expiring within 30 days + Total items
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        KpiSummaryCard(
                            title = "قريب الانتهاء",
                            value = "${uiState.metrics.expiringWithin30DaysCount}",
                            subtitle = "خلال 30 يوماً • منتهي ${uiState.metrics.expiredCount}",
                            icon = Icons.Outlined.Schedule,
                            accentColor = semantic.warning,
                            accentContainerColor = semantic.warningContainer,
                            onClick = {
                                onOpenInventoryWithFilter(
                                    if (uiState.metrics.expiredCount > 0 && uiState.metrics.expiringSoonCount == 0) {
                                        InventoryFilter.EXPIRED
                                    } else {
                                        InventoryFilter.EXPIRING_SOON
                                    },
                                )
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "kpi_expiring_card",
                        )
                        KpiSummaryCard(
                            title = "إجمالي الأصناف",
                            value = "${uiState.metrics.totalMedicines}",
                            subtitle = "${uiState.metrics.totalUnits} وحدة متاحة",
                            icon = Icons.Outlined.MedicalServices,
                            accentColor = semantic.info,
                            accentContainerColor = semantic.infoContainer,
                            onClick = { onOpenInventoryWithFilter(InventoryFilter.ALL) },
                            modifier = Modifier.weight(1f),
                            testTag = "kpi_items_card",
                        )
                    }
                }
            }

            if (uiState.allMedicines.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 720.dp),
                        shape = RoundedCornerShape(16.dp),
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
                                FilledTonalButton(
                                    onClick = onOpenAddMedicine,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth(0.85f)
                                        .testTag("empty_add_medicine_button"),
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("إضافة أول دواء")
                                }
                                OutlinedButton(
                                    onClick = onLoadDemoData,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, semantic.border),
                                    modifier = Modifier
                                        .fillMaxWidth(0.85f)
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
                // Urgent Alerts: max 3 compact cards with "عرض الكل"
                if (uiState.alertMedicines.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = "التنبيهات العاجلة",
                            actionLabel = stringResource(R.string.view_all),
                            onActionClick = { onOpenReports(3) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 720.dp),
                        )
                    }
                    items(items = uiState.alertMedicines.take(3), key = { "alert_${it.id}" }) { med ->
                        MedicineInventoryCard(
                            medicine = med,
                            currencySymbol = currency,
                            onClick = { onMedicineClick(med) },
                            modifier = Modifier
                                .widthIn(max = 720.dp)
                                .testTag("dashboard_alert_item_${med.id}"),
                        )
                    }
                }

                // Compact recent invoices preview (max 2) for quick glance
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
                            showProfit = uiState.can(com.example.domain.Permission.VIEW_REPORTS),
                            onClick = { onInvoiceClick(invWithItems) },
                            modifier = Modifier.widthIn(max = 720.dp),
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}
