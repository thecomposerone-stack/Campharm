package com.example.ui.screens.reports

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.InvoiceWithItems
import com.example.data.model.Medicine
import com.example.ui.components.CategoryDistributionCard
import com.example.ui.components.EmptyInventoryIllustration
import com.example.ui.components.MedicineInventoryCard
import com.example.ui.components.MovementHistoryRow
import com.example.ui.components.SalesBarChartCard
import com.example.ui.components.TopSellingMedicinesCard
import com.example.ui.components.WarehouseSummaryCard
import com.example.ui.screens.dashboard.RecentInvoiceRowCard
import com.example.ui.state.MovementFilter
import com.example.ui.state.PharmacyUiState
import com.example.ui.state.formatMoney
import com.example.ui.theme.semanticColors
import com.example.ui.theme.tabularMono

@Composable
fun AnalyticsReportTab(
    uiState: PharmacyUiState,
    onExportSalesCsv: () -> Unit,
    onExportInventoryCsv: () -> Unit,
    onBackupExport: () -> Unit,
    onBackupRestore: () -> Unit,
) {
    val currency = uiState.currencySymbol
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "مؤشرات الأداء الرئيسية",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatBox("إجمالي المبيعات", formatMoney(uiState.metrics.totalSalesRevenue, currency), Modifier.weight(1f))
                        StatBox("صافي الربح المحقق", formatMoney(uiState.metrics.totalSalesProfit, currency), Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatBox("مبيعات اليوم", formatMoney(uiState.metrics.todaySalesRevenue, currency), Modifier.weight(1f))
                        StatBox("الربح المتوقع بالمخزن", formatMoney(uiState.metrics.expectedInventoryProfit, currency), Modifier.weight(1f))
                    }
                }
            }
        }

        item {
            SalesBarChartCard(
                points = uiState.analytics.last7DaysSales,
                currency = currency,
                modifier = Modifier.widthIn(max = 720.dp),
            )
        }

        item {
            CategoryDistributionCard(
                categories = uiState.analytics.categoryBreakdown,
                currency = currency,
                modifier = Modifier.widthIn(max = 720.dp),
            )
        }

        item {
            TopSellingMedicinesCard(
                items = uiState.analytics.topSellingMedicines,
                currency = currency,
                modifier = Modifier.widthIn(max = 720.dp),
            )
        }

        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(1.dp, MaterialTheme.semanticColors.border),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "التصدير والنسخ الاحتياطي المحلي",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onExportSalesCsv,
                            enabled = uiState.allInvoices.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_sales_csv_button"),
                        ) {
                            Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("CSV المبيعات")
                        }
                        OutlinedButton(
                            onClick = onExportInventoryCsv,
                            enabled = uiState.allMedicines.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_inventory_csv_button"),
                        ) {
                            Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("CSV الجرد")
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onBackupExport,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("backup_export_button"),
                        ) {
                            Icon(Icons.Outlined.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("نسخة احتياطية")
                        }
                        OutlinedButton(
                            onClick = onBackupRestore,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("backup_restore_button"),
                        ) {
                            Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("استعادة نسخة")
                        }
                    }
                    if (uiState.lastAutoBackupMillis > 0L) {
                        val lastAutoText = java.text.SimpleDateFormat("yyyy/MM/dd HH:mm", java.util.Locale.ENGLISH)
                            .format(java.util.Date(uiState.lastAutoBackupMillis))
                        Text(
                            text = "آخر نسخة تلقائية محلية: $lastAutoText (يُحتفظ بآخر 7 أيام — دون كلمات المرور)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
fun InvoicesReportTab(
    uiState: PharmacyUiState,
    onInvoiceSearchChanged: (String) -> Unit,
    onInvoiceClick: (InvoiceWithItems) -> Unit,
    onExportSalesCsv: () -> Unit,
) {
    val currency = uiState.currencySymbol
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = uiState.invoiceSearchQuery,
                onValueChange = onInvoiceSearchChanged,
                placeholder = { Text("بحث برقم الفاتورة أو العميل أو الدواء…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (uiState.invoiceSearchQuery.isNotEmpty()) {
                        IconButton(onClick = { onInvoiceSearchChanged("") }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "مسح")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("invoices_search_input"),
            )
            IconButton(
                onClick = onExportSalesCsv,
                enabled = uiState.allInvoices.isNotEmpty(),
            ) {
                Icon(
                    imageVector = Icons.Outlined.FileDownload,
                    contentDescription = "تصدير الفواتير",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }

        if (uiState.filteredInvoices.isEmpty()) {
            EmptyInventoryIllustration(
                title = "لا توجد فواتير مسجلة",
                description = "كل عملية بيع ستنشئ فاتورة مرقمة تلقائياً وتظهر هنا مع تفاصيل الأرباح والأصناف.",
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                items(items = uiState.filteredInvoices, key = { it.invoice.id }) { invWithItems ->
                    RecentInvoiceRowCard(
                        invoiceWithItems = invWithItems,
                        currency = currency,
                        onClick = { onInvoiceClick(invWithItems) },
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .testTag("invoice_row_${invWithItems.invoice.id}"),
                    )
                }
            }
        }
    }
}

@Composable
fun WarehouseReportTab(
    uiState: PharmacyUiState,
    onExportInventoryCsv: () -> Unit,
) {
    val currency = uiState.currencySymbol
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(1.dp, MaterialTheme.semanticColors.border),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("تقييم جرد المستودع", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedButton(
                            onClick = onExportInventoryCsv,
                            enabled = uiState.allMedicines.isNotEmpty(),
                        ) {
                            Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("CSV")
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    ValuationRow("إجمالي التكلفة الدفترية", formatMoney(uiState.metrics.inventoryCostValue, currency))
                    ValuationRow("القيمة البيعية المتوقعة", formatMoney(uiState.metrics.inventorySaleValue, currency), highlight = true)
                    ValuationRow("الربح المتوقع من المخزون", formatMoney(uiState.metrics.expectedInventoryProfit, currency))
                    if (uiState.metrics.expiredStockValue > 0.0) {
                        ValuationRow("قيمة أصناف منتهية الصلاحية", formatMoney(uiState.metrics.expiredStockValue, currency), isError = true)
                    }
                }
            }
        }

        if (uiState.analytics.warehouseSummaries.isEmpty()) {
            item {
                EmptyInventoryIllustration(
                    title = "لا توجد أقسام مستودع بعد",
                    description = "أضف أدوية مع تحديد القسم والتكلفة وسعر البيع لتوليد تقرير الجرد.",
                )
            }
        } else {
            items(items = uiState.analytics.warehouseSummaries, key = { it.sectionName }) { summary ->
                WarehouseSummaryCard(
                    item = summary,
                    currency = currency,
                    modifier = Modifier.widthIn(max = 720.dp),
                )
            }
        }
        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
fun LogsAlertsReportTab(
    uiState: PharmacyUiState,
    onMovementFilterSelected: (MovementFilter) -> Unit,
    onMedicineClick: (Medicine) -> Unit,
) {
    val currency = uiState.currencySymbol
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (uiState.alertMedicines.isNotEmpty()) {
            item {
                Text(
                    text = "تنبيهات المخزون والصلاحية (${uiState.alertMedicines.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp),
                )
            }
            items(items = uiState.alertMedicines, key = { "rep_alert_${it.id}" }) { med ->
                MedicineInventoryCard(
                    medicine = med,
                    currencySymbol = currency,
                    onClick = { onMedicineClick(med) },
                    modifier = Modifier.widthIn(max = 720.dp),
                )
            }
            item { Spacer(modifier = Modifier.height(6.dp)) }
        }

        item {
            Text(
                text = "سجل حركات المخزون والتدقيق",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
            )
        }

        item {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(MovementFilter.entries) { filter ->
                    FilterChip(
                        selected = uiState.movementFilter == filter,
                        onClick = { onMovementFilterSelected(filter) },
                        label = { Text(filter.labelAr) },
                    )
                }
            }
        }

        if (uiState.filteredMovements.isEmpty()) {
            item {
                EmptyInventoryIllustration(
                    title = "لا توجد حركات مسجلة",
                    description = "تُسجَّل كل حركة إضافة وتوريد وبيع وتعديل سعر وإرجاع فاتورة هنا تلقائياً.",
                )
            }
        } else {
            items(items = uiState.filteredMovements, key = { "rep_move_${it.id}" }) { movement ->
                MovementHistoryRow(
                    movement = movement,
                    modifier = Modifier.widthIn(max = 720.dp),
                )
            }
        }
        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun StatBox(title: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.semanticColors.border),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(
                value,
                style = MaterialTheme.typography.titleMedium.tabularMono(FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ValuationRow(label: String, value: String, highlight: Boolean = false, isError: Boolean = false) {
    val semantic = MaterialTheme.semanticColors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = if (isError) semantic.danger else MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.titleMedium.tabularMono(FontWeight.Bold),
            color = when {
                isError -> semantic.danger
                highlight -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurface
            },
        )
    }
}
