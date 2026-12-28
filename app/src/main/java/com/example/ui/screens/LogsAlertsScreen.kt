package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.InvoiceWithItems
import com.example.data.model.Medicine
import com.example.ui.screens.reports.AnalyticsReportTab
import com.example.ui.screens.reports.InvoicesReportTab
import com.example.ui.screens.reports.LogsAlertsReportTab
import com.example.ui.screens.reports.WarehouseReportTab
import com.example.ui.state.MovementFilter
import com.example.ui.state.PharmacyUiState

@Composable
fun LogsAlertsScreen(
    uiState: PharmacyUiState,
    initialTab: Int = 0,
    onMovementFilterSelected: (MovementFilter) -> Unit,
    onInvoiceSearchChanged: (String) -> Unit,
    onInvoiceClick: (InvoiceWithItems) -> Unit,
    onMedicineClick: (Medicine) -> Unit,
    onExportInventoryCsv: () -> Unit,
    onExportSalesCsv: () -> Unit,
    onBackupExport: () -> Unit,
    onBackupRestore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by rememberSaveable(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 3)) }

    val tabs = listOf(
        "الإحصاء",
        "الفواتير (${uiState.allInvoices.size})",
        "الجرد والمستودع",
        if (uiState.alertMedicines.isNotEmpty()) "السجل (${uiState.alertMedicines.size})" else "السجل",
    )

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "مركز البيانات والتقارير",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "تحليل المبيعات، الفواتير، تقييم المستودع وسجل التدقيق",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        PrimaryScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 16.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp),
        ) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label, maxLines = 1) },
                    modifier = Modifier.testTag("reports_tab_$idx"),
                )
            }
        }

        when (selectedTab) {
            0 -> AnalyticsReportTab(
                uiState = uiState,
                onExportSalesCsv = onExportSalesCsv,
                onExportInventoryCsv = onExportInventoryCsv,
                onBackupExport = onBackupExport,
                onBackupRestore = onBackupRestore,
            )
            1 -> InvoicesReportTab(
                uiState = uiState,
                onInvoiceSearchChanged = onInvoiceSearchChanged,
                onInvoiceClick = onInvoiceClick,
                onExportSalesCsv = onExportSalesCsv,
            )
            2 -> WarehouseReportTab(
                uiState = uiState,
                onExportInventoryCsv = onExportInventoryCsv,
            )
            else -> LogsAlertsReportTab(
                uiState = uiState,
                onMovementFilterSelected = onMovementFilterSelected,
                onMedicineClick = onMedicineClick,
            )
        }
    }
}
