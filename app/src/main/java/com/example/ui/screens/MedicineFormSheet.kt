package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.DosageForm
import com.example.data.model.Medicine
import com.example.data.model.MedicineCategory
import com.example.data.model.WarehouseSection
import com.example.ui.components.BarcodeScannerView
import com.example.ui.state.formatMoney
import com.example.ui.theme.tabularMono
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedicineFormSheet(
    existingMedicine: Medicine? = null,
    prefilledBarcode: String = "",
    currencySymbol: String = "ر.س",
    onDismiss: () -> Unit,
    onSave: (Medicine) -> Unit,
) {
    val isEditing = existingMedicine != null
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember { mutableStateOf(existingMedicine?.name ?: "") }
    var scientificName by remember { mutableStateOf(existingMedicine?.scientificName ?: "") }
    var barcode by remember { mutableStateOf(existingMedicine?.barcode ?: prefilledBarcode) }
    var category by remember { mutableStateOf(existingMedicine?.category ?: MedicineCategory.GENERAL.labelAr) }
    var dosageForm by remember { mutableStateOf(existingMedicine?.dosageForm ?: DosageForm.TABLETS.labelAr) }
    var warehouseSection by remember {
        mutableStateOf(existingMedicine?.warehouseSection ?: WarehouseSection.MAIN.labelAr)
    }
    var costPriceText by remember {
        mutableStateOf(
            if (existingMedicine != null && existingMedicine.costPrice > 0.0) {
                existingMedicine.costPrice.toString().removeSuffix(".0")
            } else {
                ""
            },
        )
    }
    var salePriceText by remember {
        mutableStateOf(
            if (existingMedicine != null && existingMedicine.salePrice > 0.0) {
                existingMedicine.salePrice.toString().removeSuffix(".0")
            } else {
                ""
            },
        )
    }
    var manufacturer by remember { mutableStateOf(existingMedicine?.manufacturer ?: "") }
    var supplier by remember { mutableStateOf(existingMedicine?.supplier ?: "") }
    var quantityText by remember { mutableStateOf((existingMedicine?.quantity ?: 10).toString()) }
    var minThresholdText by remember { mutableStateOf((existingMedicine?.minThreshold ?: 5).toString()) }
    var unitLabel by remember { mutableStateOf(existingMedicine?.unitLabel ?: "علبة") }
    var shelfLocation by remember { mutableStateOf(existingMedicine?.shelfLocation ?: "") }
    var batchNumber by remember { mutableStateOf(existingMedicine?.batchNumber ?: "") }
    var expiryDateMillis by remember { mutableStateOf(existingMedicine?.expiryDateMillis) }
    var notes by remember { mutableStateOf(existingMedicine?.notes ?: "") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showInlineScanner by remember { mutableStateOf(false) }
    var categoryExpanded by remember { mutableStateOf(false) }
    var dosageExpanded by remember { mutableStateOf(false) }
    var warehouseExpanded by remember { mutableStateOf(false) }

    val parsedCost = costPriceText.toDoubleOrNull() ?: 0.0
    val parsedSale = salePriceText.toDoubleOrNull() ?: 0.0
    val unitProfit = parsedSale - parsedCost
    val marginPercent = if (parsedSale > 0.0) (unitProfit / parsedSale) * 100.0 else 0.0

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            showInlineScanner = true
        } else {
            errorMessage = "يرجى منح إذن الكاميرا لمسح الباركود"
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = expiryDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        expiryDateMillis = datePickerState.selectedDateMillis
                        showDatePicker = false
                    },
                ) {
                    Text(stringResource(R.string.confirm))
                }
            },
            dismissButton = {
                Row {
                    if (expiryDateMillis != null) {
                        TextButton(
                            onClick = {
                                expiryDateMillis = null
                                showDatePicker = false
                            },
                        ) {
                            Text("إزالة")
                        }
                    }
                    TextButton(onClick = { showDatePicker = false }) {
                        Text(stringResource(R.string.cancel))
                    }
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showInlineScanner) {
        Dialog(
            onDismissRequest = { showInlineScanner = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .height(460.dp)
                    .clip(RoundedCornerShape(24.dp)),
                color = Color.Black,
            ) {
                Box {
                    BarcodeScannerView(
                        onBarcodeDetected = { scanned ->
                            barcode = scanned
                            errorMessage = null
                            showInlineScanner = false
                        },
                        modifier = Modifier.matchParentSize(),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                            .align(Alignment.TopCenter),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "امسح باركود العبوة",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                        IconButton(onClick = { showInlineScanner = false }) {
                            Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = Color.White)
                        }
                    }
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isEditing) "تعديل بطاقة الدواء" else "إضافة دواء وتسعيره",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق")
                }
            }

            if (errorMessage != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = errorMessage.orEmpty(),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            OutlinedTextField(
                value = barcode,
                onValueChange = {
                    barcode = it
                    errorMessage = null
                },
                label = { Text("الباركود *") },
                textStyle = MaterialTheme.typography.bodyLarge.tabularMono(),
                singleLine = true,
                trailingIcon = {
                    IconButton(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) showInlineScanner = true
                            else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        },
                        modifier = Modifier.testTag("form_scan_barcode_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCodeScanner,
                            contentDescription = stringResource(R.string.cd_scan_barcode),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("form_barcode_input"),
            )

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    errorMessage = null
                },
                label = { Text("اسم الدواء التجاري *") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("form_name_input"),
            )

            OutlinedTextField(
                value = scientificName,
                onValueChange = { scientificName = it },
                label = { Text("المادة الفعالة / الاسم العلمي") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            // Pricing Section (linked to invoices & valuation reports)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = costPriceText,
                    onValueChange = {
                        if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d{0,2}$"))) costPriceText = it
                    },
                    label = { Text("سعر التكلفة ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("form_cost_price_input"),
                )
                OutlinedTextField(
                    value = salePriceText,
                    onValueChange = {
                        if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d{0,2}$"))) salePriceText = it
                    },
                    label = { Text("سعر البيع ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("form_sale_price_input"),
                )
            }

            if (parsedSale > 0.0) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "ربح الوحدة: ${formatMoney(unitProfit, currencySymbol)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "الهامش: ${String.format(Locale.ENGLISH, "%.1f", marginPercent)}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ExposedDropdownMenuBox(
                    expanded = categoryExpanded,
                    onExpandedChange = { categoryExpanded = it },
                    modifier = Modifier.weight(1f),
                ) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("التصنيف") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth(),
                    )
                    ExposedDropdownMenu(
                        expanded = categoryExpanded,
                        onDismissRequest = { categoryExpanded = false },
                    ) {
                        MedicineCategory.entries.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat.labelAr) },
                                onClick = {
                                    category = cat.labelAr
                                    categoryExpanded = false
                                },
                            )
                        }
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = dosageExpanded,
                    onExpandedChange = { dosageExpanded = it },
                    modifier = Modifier.weight(1f),
                ) {
                    OutlinedTextField(
                        value = dosageForm,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("الشكل الدوائي") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dosageExpanded) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth(),
                    )
                    ExposedDropdownMenu(
                        expanded = dosageExpanded,
                        onDismissRequest = { dosageExpanded = false },
                    ) {
                        DosageForm.entries.forEach { form ->
                            DropdownMenuItem(
                                text = { Text(form.labelAr) },
                                onClick = {
                                    dosageForm = form.labelAr
                                    dosageExpanded = false
                                },
                            )
                        }
                    }
                }
            }

            // Warehouse section dropdown
            ExposedDropdownMenuBox(
                expanded = warehouseExpanded,
                onExpandedChange = { warehouseExpanded = it },
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedTextField(
                    value = warehouseSection,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("المستودع / قسم التخزين") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = warehouseExpanded) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth(),
                )
                ExposedDropdownMenu(
                    expanded = warehouseExpanded,
                    onDismissRequest = { warehouseExpanded = false },
                ) {
                    WarehouseSection.entries.forEach { ws ->
                        DropdownMenuItem(
                            text = { Text(ws.labelAr) },
                            onClick = {
                                warehouseSection = ws.labelAr
                                warehouseExpanded = false
                            },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = quantityText,
                    onValueChange = { if (it.all { ch -> ch.isDigit() }) quantityText = it },
                    label = { Text("الكمية") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("form_quantity_input"),
                )
                OutlinedTextField(
                    value = minThresholdText,
                    onValueChange = { if (it.all { ch -> ch.isDigit() }) minThresholdText = it },
                    label = { Text("حد التنبيه") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = unitLabel,
                    onValueChange = { unitLabel = it },
                    label = { Text("الوحدة") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = shelfLocation,
                    onValueChange = { shelfLocation = it },
                    label = { Text("موقع الرف") },
                    placeholder = { Text("مثال: A-02") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = batchNumber,
                    onValueChange = { batchNumber = it },
                    label = { Text("رقم التشغيلة") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                )
            }

            val formattedDate = expiryDateMillis?.let {
                SimpleDateFormat("yyyy/MM/dd", Locale.ENGLISH).format(Date(it))
            } ?: "تحديد تاريخ الانتهاء"
            OutlinedButton(
                onClick = { showDatePicker = true },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("form_expiry_picker_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.CalendarToday,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(text = "تاريخ الصلاحية: $formattedDate")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = manufacturer,
                    onValueChange = { manufacturer = it },
                    label = { Text("الشركة المصنعة") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = supplier,
                    onValueChange = { supplier = it },
                    label = { Text("المورد / المستودع") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                )
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("ملاحظات الصرف والتخزين") },
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(6.dp))

            Button(
                onClick = {
                    val cleanName = name.trim()
                    val cleanBarcode = barcode.trim()
                    if (cleanName.isEmpty() || cleanBarcode.isEmpty()) {
                        errorMessage = "يرجى تعبئة اسم الدواء والباركود على الأقل"
                        return@Button
                    }
                    val medicine = Medicine(
                        id = existingMedicine?.id ?: 0L,
                        name = cleanName,
                        scientificName = scientificName.trim(),
                        barcode = cleanBarcode,
                        category = category,
                        dosageForm = dosageForm,
                        manufacturer = manufacturer.trim(),
                        supplier = supplier.trim(),
                        costPrice = parsedCost.coerceAtLeast(0.0),
                        salePrice = parsedSale.coerceAtLeast(0.0),
                        quantity = quantityText.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                        minThreshold = minThresholdText.toIntOrNull()?.coerceAtLeast(0) ?: 5,
                        unitLabel = unitLabel.trim().ifEmpty { "علبة" },
                        warehouseSection = warehouseSection,
                        shelfLocation = shelfLocation.trim(),
                        batchNumber = batchNumber.trim(),
                        expiryDateMillis = expiryDateMillis,
                        lastAuditMillis = existingMedicine?.lastAuditMillis,
                        notes = notes.trim(),
                        createdAtMillis = existingMedicine?.createdAtMillis ?: System.currentTimeMillis(),
                    )
                    onSave(medicine)
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("form_save_medicine_button"),
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.size(8.dp))
                Text(stringResource(R.string.save))
            }
        }
    }
}
