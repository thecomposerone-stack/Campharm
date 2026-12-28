package com.example.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.Medicine
import com.example.data.model.StockMovement
import com.example.ui.components.ExpiryBadge
import com.example.ui.components.MovementHistoryRow
import com.example.ui.components.StockStatusBadge
import com.example.ui.state.formatMoney
import com.example.ui.theme.semanticColors
import com.example.ui.theme.tabularMono
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class StockDialogMode { RESTOCK, SELL, ADJUST }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedicineDetailSheet(
    medicine: Medicine,
    currencySymbol: String = "ر.س",
    movementsFlow: Flow<List<StockMovement>>,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onRestock: (amount: Int, note: String) -> Unit,
    onSellWithInvoice: (amount: Int, note: String) -> Unit,
    onAdjust: (newQuantity: Int, note: String) -> Unit,
    canSell: Boolean = true,
    canManageInventory: Boolean = true,
    canAdjustPrices: Boolean = true,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val movements by movementsFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    var activeDialog by remember { mutableStateOf<StockDialogMode?>(null) }
    var dialogQtyText by remember { mutableStateOf("") }
    var dialogNote by remember { mutableStateOf("") }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (activeDialog != null) {
        val mode = activeDialog!!
        val title = when (mode) {
            StockDialogMode.RESTOCK -> "توريد كمية للمستودع"
            StockDialogMode.SELL -> "بيع سريع وإصدار فاتورة"
            StockDialogMode.ADJUST -> "اعتماد الجرد وتسوية الرصيد"
        }
        val label = when (mode) {
            StockDialogMode.RESTOCK -> "الكمية المضافة"
            StockDialogMode.SELL -> "الكمية المباعة (المتاح: ${medicine.quantity})"
            StockDialogMode.ADJUST -> "الرصيد الفعلي بعد الجرد"
        }
        AlertDialog(
            onDismissRequest = { activeDialog = null },
            title = { Text(title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = dialogQtyText,
                        onValueChange = { if (it.all { ch -> ch.isDigit() }) dialogQtyText = it },
                        label = { Text(label) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("detail_stock_dialog_qty"),
                    )
                    if (mode == StockDialogMode.SELL) {
                        val qty = dialogQtyText.toIntOrNull() ?: 0
                        Text(
                            text = "إجمالي الفاتورة: ${formatMoney(qty * medicine.salePrice, currencySymbol)}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    OutlinedTextField(
                        value = dialogNote,
                        onValueChange = { dialogNote = it },
                        label = { Text("ملاحظة (اختياري)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val qty = dialogQtyText.toIntOrNull() ?: 0
                        when (mode) {
                            StockDialogMode.RESTOCK -> if (qty > 0) onRestock(qty, dialogNote)
                            StockDialogMode.SELL -> if (qty > 0) onSellWithInvoice(qty, dialogNote)
                            StockDialogMode.ADJUST -> onAdjust(qty.coerceAtLeast(0), dialogNote)
                        }
                        dialogQtyText = ""
                        dialogNote = ""
                        activeDialog = null
                    },
                    modifier = Modifier.testTag("detail_stock_dialog_confirm"),
                ) {
                    Text(stringResource(R.string.confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { activeDialog = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("حذف الدواء؟") },
            text = { Text("سيتم حذف «${medicine.name}» من قاعدة البيانات المحلية نهائياً.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.testTag("detail_delete_confirm"),
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = medicine.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (medicine.scientificName.isNotBlank()) {
                        Text(
                            text = medicine.scientificName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StockStatusBadge(status = medicine.stockStatus)
                        ExpiryBadge(medicine = medicine)
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق")
                }
            }

            // Medicine Price & Stock Card
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.52f),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = formatMoney(medicine.salePrice, currencySymbol),
                                style = MaterialTheme.typography.headlineSmall.tabularMono(FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "سعر البيع",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${medicine.quantity}",
                                style = MaterialTheme.typography.headlineMedium.tabularMono(FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = "الرصيد (${medicine.unitLabel})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = formatMoney(medicine.costPrice, currencySymbol),
                                style = MaterialTheme.typography.titleMedium.tabularMono(FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = "سعر التكلفة",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "قيمة المخزون: ${formatMoney(medicine.totalSaleValue, currencySymbol)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "هامش الربح: ${String.format(Locale.ENGLISH, "%.1f", medicine.profitMarginPercent)}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // Quick ERP stock operations
            if (canSell || canManageInventory) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (canSell) {
                        Button(
                            onClick = {
                                dialogQtyText = "1"
                                dialogNote = ""
                                activeDialog = StockDialogMode.SELL
                            },
                            enabled = medicine.quantity > 0,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("detail_dispense_button"),
                        ) {
                            Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("بيع وفاتورة")
                        }
                    }
                    if (canManageInventory) {
                        FilledTonalButton(
                            onClick = {
                                dialogQtyText = "10"
                                dialogNote = ""
                                activeDialog = StockDialogMode.RESTOCK
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("detail_restock_button"),
                        ) {
                            Icon(Icons.Rounded.LocalShipping, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("توريد")
                        }
                        OutlinedButton(
                            onClick = {
                                dialogQtyText = medicine.quantity.toString()
                                dialogNote = ""
                                activeDialog = StockDialogMode.ADJUST
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("detail_adjust_button"),
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("جرد")
                        }
                    }
                }
            }

            // Metadata details card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.semanticColors.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DetailRow("الباركود", medicine.barcode, isMono = true)
                    DetailRow("المستودع / القسم", medicine.warehouseSection)
                    DetailRow("التصنيف", medicine.category)
                    DetailRow("الشكل الدوائي", medicine.dosageForm)
                    if (medicine.shelfLocation.isNotBlank()) {
                        DetailRow("موقع الرف", medicine.shelfLocation, isMono = true)
                    }
                    if (medicine.batchNumber.isNotBlank()) {
                        DetailRow("رقم التشغيلة", medicine.batchNumber, isMono = true)
                    }
                    DetailRow("تاريخ الانتهاء", medicine.formattedExpiryDate(), isMono = true)
                    DetailRow("حد التنبيه الأدنى", "${medicine.minThreshold} ${medicine.unitLabel}")
                    DetailRow(
                        "آخر جرد مسجل",
                        medicine.lastAuditMillis?.let {
                            SimpleDateFormat("yyyy/MM/dd", Locale.ENGLISH).format(Date(it))
                        } ?: "لم يُجرد بعد",
                        isMono = medicine.lastAuditMillis != null,
                    )
                    if (medicine.manufacturer.isNotBlank()) {
                        DetailRow("الشركة المصنعة", medicine.manufacturer)
                    }
                    if (medicine.supplier.isNotBlank()) {
                        DetailRow("المورد", medicine.supplier)
                    }
                    if (medicine.notes.isNotBlank()) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Text(
                            text = "ملاحظات: ${medicine.notes}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (canManageInventory || canAdjustPrices) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (canManageInventory) {
                        OutlinedButton(
                            onClick = onEdit,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("detail_edit_button"),
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(if (canAdjustPrices) "تعديل البطاقة والأسعار" else "تعديل البيانات")
                        }
                    }
                    if (canAdjustPrices) {
                        OutlinedButton(
                            onClick = { showDeleteConfirm = true },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error,
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                            modifier = Modifier.testTag("detail_delete_button"),
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(stringResource(R.string.delete))
                        }
                    }
                }
            }

            if (movements.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "سجل حركات هذا الصنف (${movements.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                movements.take(8).forEach { move ->
                    MovementHistoryRow(movement = move)
                }
            }
        }
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
    isMono: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = if (isMono) {
                MaterialTheme.typography.bodyMedium.tabularMono(FontWeight.SemiBold)
            } else {
                MaterialTheme.typography.bodyMedium
            },
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
