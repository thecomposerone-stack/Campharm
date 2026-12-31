package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RemoveShoppingCart
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.ExpiryStatus
import com.example.data.model.Medicine
import com.example.domain.InventoryRules
import com.example.domain.Permission
import com.example.ui.components.BarcodeScannerView
import com.example.ui.components.ExpiryBadge
import com.example.ui.components.StockStatusBadge
import com.example.ui.state.DispenseCartItem
import com.example.ui.state.PharmacyUiState
import com.example.ui.state.ScannerLookupResult
import com.example.ui.state.ScannerMode
import com.example.ui.state.formatMoney
import com.example.ui.theme.semanticColors
import com.example.ui.theme.tabularMono

@Composable
fun ScannerScreen(
    uiState: PharmacyUiState,
    onModeChanged: (ScannerMode) -> Unit,
    onBarcodeDetected: (String) -> Unit,
    onDismissResult: () -> Unit,
    onQuickDispenseOne: (Medicine) -> Unit,
    onQuickRestock: (Medicine, Int) -> Unit,
    onAddNewWithBarcode: (String) -> Unit,
    onOpenMedicineDetail: (Medicine) -> Unit,
    onUpdateCartQuantity: (Medicine, Int) -> Unit,
    onClearCart: () -> Unit,
    onFinishAndCreateInvoice: () -> Unit,
    onGoToDispenseCart: () -> Unit,
    isSoundMuted: Boolean = false,
    onToggleSoundMute: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var permissionRequestedOnce by remember { mutableStateOf(false) }
    var torchEnabled by remember { mutableStateOf(false) }
    var showManualDialog by remember { mutableStateOf(false) }
    var showCheckoutConfirm by remember { mutableStateOf(false) }
    var manualBarcode by remember { mutableStateOf("") }

    val canSell = uiState.can(Permission.SELL)
    val canManageInventory = uiState.can(Permission.MANAGE_INVENTORY)

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
        permissionRequestedOnce = true
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission && !permissionRequestedOnce) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    if (showManualDialog) {
        com.example.ui.components.ScaleFadeDialog(
            onDismissRequest = { showManualDialog = false },
            title = { Text("إدخال باركود يدوياً") },
            text = {
                OutlinedTextField(
                    value = manualBarcode,
                    onValueChange = { manualBarcode = it },
                    label = { Text("رقم الباركود") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_barcode_input"),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = manualBarcode.trim()
                        if (trimmed.isNotEmpty()) {
                            onBarcodeDetected(trimmed)
                            manualBarcode = ""
                            showManualDialog = false
                        }
                    },
                    modifier = Modifier.testTag("manual_barcode_submit"),
                ) {
                    Text("بحث / إضافة")
                }
            },
            dismissButton = {
                TextButton(onClick = { showManualDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showCheckoutConfirm && uiState.dispenseCart.isNotEmpty()) {
        com.example.ui.components.ScaleFadeDialog(
            onDismissRequest = { showCheckoutConfirm = false },
            title = { Text("تأكيد إصدار الفاتورة") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "سيتم خصم الكميات من المخزون وإصدار فاتورة للأصناف الممسوحة:",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text("• عدد الأصناف: ${uiState.cartTotalItems} (${uiState.cartTotalUnits} وحدة)", style = MaterialTheme.typography.bodySmall)
                    if (uiState.cartDiscount > 0.0) {
                        Text("• الخصم: ${formatMoney(uiState.cartDiscount, uiState.currencySymbol)}", style = MaterialTheme.typography.bodySmall.tabularMono())
                    }
                    Text(
                        text = "• الصافي المطلوب: ${formatMoney(uiState.cartNetTotal, uiState.currencySymbol)}",
                        style = MaterialTheme.typography.titleSmall.tabularMono(FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text("• طريقة الدفع: ${uiState.paymentMethod.labelAr}", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(
                    enabled = !uiState.isCheckingOut,
                    onClick = {
                        showCheckoutConfirm = false
                        onFinishAndCreateInvoice()
                    },
                    modifier = Modifier.testTag("scanner_confirm_checkout_dialog_button"),
                ) {
                    Text("تأكيد وخصم المخزون")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCheckoutConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A1412)),
    ) {
        if (hasCameraPermission) {
            BarcodeScannerView(
                torchEnabled = torchEnabled,
                // In DISPENSE mode, camera NEVER pauses so multiple products can be scanned continuously!
                isScanningPaused = uiState.scannerResult != null && uiState.scannerMode != ScannerMode.DISPENSE,
                accentColor = when (uiState.scannerMode) {
                    ScannerMode.CHECK -> Color(0xFF34D399)
                    ScannerMode.DISPENSE -> Color(0xFF10B981)
                    ScannerMode.ADD_RESTOCK -> Color(0xFF0EA5E9)
                },
                onBarcodeDetected = onBarcodeDetected,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            // Permission required / denied fallback with manual entry option
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f),
                    modifier = Modifier.size(88.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = null,
                            tint = Color(0xFF72D9C2),
                            modifier = Modifier.size(42.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = stringResource(R.string.scanner_permission_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.scanner_permission_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.78f),
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(22.dp))
                Button(
                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    modifier = Modifier
                        .fillMaxWidth(0.8f)
                        .testTag("grant_camera_permission_button"),
                ) {
                    Text(stringResource(R.string.scanner_grant_permission))
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        runCatching {
                            val intent = Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null),
                            )
                            context.startActivity(intent)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(0.8f),
                ) {
                    Text(stringResource(R.string.scanner_open_settings), color = Color.White)
                }
                Spacer(modifier = Modifier.height(10.dp))
                TextButton(onClick = { showManualDialog = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Keyboard,
                        contentDescription = null,
                        tint = Color(0xFF72D9C2),
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("إدخال الباركود يدوياً", color = Color(0xFF72D9C2))
                }
            }
        }

        // Top controls overlay
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (uiState.scannerMode == ScannerMode.DISPENSE) {
                        "مسح متواصل للفاتورة"
                    } else {
                        stringResource(R.string.scanner_title)
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = onToggleSoundMute,
                        modifier = Modifier.testTag("scanner_sound_mute_toggle"),
                    ) {
                        Icon(
                            imageVector = if (isSoundMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                            contentDescription = if (isSoundMuted) "تشغيل أصوات الكاشير" else "كتم أصوات الكاشير",
                            tint = if (isSoundMuted) Color(0xFFFFB4AB) else Color.White,
                        )
                    }
                    IconButton(
                        onClick = { showManualDialog = true },
                        modifier = Modifier.testTag("scanner_manual_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Keyboard,
                            contentDescription = stringResource(R.string.scanner_manual_entry),
                            tint = Color.White,
                        )
                    }
                    if (hasCameraPermission) {
                        IconButton(
                            onClick = { torchEnabled = !torchEnabled },
                            modifier = Modifier.testTag("scanner_torch_button"),
                        ) {
                            Icon(
                                imageVector = if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                                contentDescription = stringResource(R.string.cd_toggle_flash),
                                tint = if (torchEnabled) Color(0xFFFFB963) else Color.White,
                            )
                        }
                    }
                }
            }

            // Mode selector chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                ScannerMode.entries.forEach { mode ->
                    val enabled = when (mode) {
                        ScannerMode.DISPENSE -> canSell
                        ScannerMode.ADD_RESTOCK -> canManageInventory
                        ScannerMode.CHECK -> true
                    }
                    if (enabled) {
                        val selected = uiState.scannerMode == mode
                        FilterChip(
                            selected = selected,
                            onClick = { onModeChanged(mode) },
                            label = {
                                Text(
                                    text = if (mode == ScannerMode.DISPENSE) "بيع متواصل" else mode.labelAr,
                                    maxLines = 1,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Color.Black.copy(alpha = 0.45f),
                                labelColor = Color.White,
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = Color.White,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = Color.White.copy(alpha = 0.25f),
                            ),
                            modifier = Modifier.testTag("scanner_mode_${mode.name.lowercase()}"),
                        )
                    }
                }
            }

            // Brief translucent flash banner whenever an item is scanned in continuous mode:
            // Errors appear instantly (0ms); regular scan confirmation fades in over 100ms.
            val flashIsError = uiState.lastScannedFlash?.isError == true
            AnimatedVisibility(
                visible = uiState.lastScannedFlash != null,
                enter = if (flashIsError) {
                    EnterTransition.None
                } else {
                    fadeIn(tween(com.example.ui.components.PharmacyMotion.ALERT_INFO_MS, easing = com.example.ui.components.PharmacyMotion.Easing))
                },
                exit = fadeOut(tween(com.example.ui.components.PharmacyMotion.ALERT_INFO_MS, easing = com.example.ui.components.PharmacyMotion.Easing)),
            ) {
                uiState.lastScannedFlash?.let { flash ->
                    Surface(
                        color = if (flash.isError) {
                            Color(0xFF991B1B).copy(alpha = 0.82f)
                        } else {
                            Color(0xFF065F46).copy(alpha = 0.82f)
                        },
                        shape = RoundedCornerShape(50.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                        modifier = Modifier.testTag("scanner_flash_banner"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = if (flash.isError) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                            Column {
                                Text(
                                    text = flash.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = flash.subtitle,
                                    style = MaterialTheme.typography.labelSmall.tabularMono(),
                                    color = Color.White.copy(alpha = 0.9f),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            if (hasCameraPermission && uiState.lastScannedFlash == null) {
                Surface(
                    color = Color.Black.copy(alpha = 0.42f),
                    shape = RoundedCornerShape(50.dp),
                ) {
                    Text(
                        text = if (uiState.scannerMode == ScannerMode.DISPENSE) {
                            "امسح المنتجات واحداً تلو الآخر — تُضاف تلقائياً دون توقف الكاميرا"
                        } else {
                            stringResource(R.string.scanner_hint)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.92f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
            }
        }

        // --- CONTINUOUS DISPENSE TRANSPARENT HUD OVERLAY ---
        if (uiState.scannerMode == ScannerMode.DISPENSE) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Compact translucent NotFound banner (never blocks scanning next product!)
                AnimatedVisibility(
                    visible = uiState.scannerResult is ScannerLookupResult.NotFound,
                    enter = EnterTransition.None,
                    exit = fadeOut(tween(com.example.ui.components.PharmacyMotion.ALERT_INFO_MS, easing = com.example.ui.components.PharmacyMotion.Easing)),
                ) {
                    val notFound = uiState.scannerResult as? ScannerLookupResult.NotFound
                    if (notFound != null) {
                        Surface(
                            color = Color(0xFF1F2937).copy(alpha = 0.80f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "باركود غير مسجل",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color(0xFFFCD34D),
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = notFound.barcode,
                                        style = MaterialTheme.typography.labelSmall.tabularMono(),
                                        color = Color.White.copy(alpha = 0.85f),
                                    )
                                }
                                if (canManageInventory) {
                                    TextButton(
                                        onClick = {
                                            val code = notFound.barcode
                                            onDismissResult()
                                            onAddNewWithBarcode(code)
                                        },
                                    ) {
                                        Text("إضافة الصنف", color = Color(0xFF34D399), fontWeight = FontWeight.Bold)
                                    }
                                }
                                IconButton(onClick = onDismissResult) {
                                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = Color.White)
                                }
                            }
                        }
                    }
                }

                // Translucent Live Scanned Items Cart HUD
                TransparentScannedCartHud(
                    cartItems = uiState.dispenseCart,
                    currencySymbol = uiState.currencySymbol,
                    totalUnits = uiState.cartTotalUnits,
                    netTotal = uiState.cartNetTotal,
                    isCheckingOut = uiState.isCheckingOut,
                    onUpdateQuantity = onUpdateCartQuantity,
                    onClearCart = onClearCart,
                    onOpenFullCart = onGoToDispenseCart,
                    onFinishAndCreateInvoice = { showCheckoutConfirm = true },
                )
            }
        }

        // --- Non-dispense Result Sheet (CHECK / ADD_RESTOCK) ---
        AnimatedVisibility(
            visible = uiState.scannerMode != ScannerMode.DISPENSE && uiState.scannerResult != null,
            enter = com.example.ui.components.PharmacyMotion.panelEnter(),
            exit = com.example.ui.components.PharmacyMotion.panelExit(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .padding(14.dp),
        ) {
            when (val res = uiState.scannerResult) {
                is ScannerLookupResult.Found -> {
                    val med = res.medicine
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.semanticColors.border),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.testTag("scanner_result_found"),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = med.name,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = med.barcode,
                                        style = MaterialTheme.typography.labelMedium.tabularMono(FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StockStatusBadge(status = med.stockStatus)
                                        ExpiryBadge(medicine = med)
                                    }
                                }
                                IconButton(onClick = onDismissResult) {
                                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق")
                                }
                            }

                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "سعر البيع",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = formatMoney(med.salePrice, uiState.currencySymbol),
                                            style = MaterialTheme.typography.titleMedium.tabularMono(FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = med.warehouseSection,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = "${med.quantity} ${med.unitLabel}" +
                                                if (med.shelfLocation.isNotBlank()) "  •  رف ${med.shelfLocation}" else "",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (canSell) {
                                    val isExpired = InventoryRules.classifyExpiryStatus(med.expiryDateMillis, System.currentTimeMillis()) == ExpiryStatus.EXPIRED
                                    Button(
                                        onClick = { onQuickDispenseOne(med) },
                                        enabled = med.quantity > 0 && !isExpired,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("scanner_quick_dispense_one"),
                                    ) {
                                        Icon(
                                            Icons.Rounded.RemoveShoppingCart,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.size(6.dp))
                                        Text(if (isExpired) "منتهي الصلاحية" else "بيع + فاتورة")
                                    }
                                }
                                if (canManageInventory) {
                                    FilledTonalButton(
                                        onClick = { onQuickRestock(med, 10) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("scanner_quick_restock"),
                                    ) {
                                        Icon(
                                            Icons.Rounded.LocalShipping,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.size(6.dp))
                                        Text("توريد +10")
                                    }
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    onDismissResult()
                                    onOpenMedicineDetail(med)
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("عرض التفاصيل الكاملة")
                            }
                        }
                    }
                }

                is ScannerLookupResult.NotFound -> {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.semanticColors.border),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.testTag("scanner_result_not_found"),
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.QrCode2,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary,
                                    )
                                    Text(
                                        text = "باركود غير مسجل",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                IconButton(onClick = onDismissResult) {
                                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق")
                                }
                            }
                            Text(
                                text = res.barcode,
                                style = MaterialTheme.typography.titleMedium.tabularMono(FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "هذا الدواء غير موجود في قاعدة البيانات المحلية.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (canManageInventory) {
                                Button(
                                    onClick = {
                                        val code = res.barcode
                                        onDismissResult()
                                        onAddNewWithBarcode(code)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("scanner_add_unknown_button"),
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("إضافة هذا الدواء الجديد")
                                }
                            }
                        }
                    }
                }

                null -> Unit
            }
        }
    }
}

@Composable
private fun TransparentScannedCartHud(
    cartItems: List<DispenseCartItem>,
    currencySymbol: String,
    totalUnits: Int,
    netTotal: Double,
    isCheckingOut: Boolean,
    onUpdateQuantity: (Medicine, Int) -> Unit,
    onClearCart: () -> Unit,
    onOpenFullCart: () -> Unit,
    onFinishAndCreateInvoice: () -> Unit,
) {
    Surface(
        color = Color(0xFF0A1412).copy(alpha = 0.62f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .testTag("scanner_transparent_cart_hud"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (cartItems.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ShoppingBag,
                        contentDescription = null,
                        tint = Color(0xFF6EE7B7),
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "وجّه الكاميرا نحو أول منتج لإضافته هنا بشفافية دون توقف المسح",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.88f),
                    )
                }
            } else {
                // Header row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ShoppingBag,
                            contentDescription = null,
                            tint = Color(0xFF6EE7B7),
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "المنتجات الممسوحة (${cartItems.size} صنف • $totalUnits وحدة)",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "تفاصيل السلة",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF7DD3FC),
                            modifier = Modifier
                                .clickable(onClick = onOpenFullCart)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                        IconButton(onClick = onClearCart) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "تفريغ السلة",
                                tint = Color(0xFFFCA5A5),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                // Compact scrollable transparent list of scanned products
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 164.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(items = cartItems.reversed(), key = { it.medicine.id }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    color = Color.White.copy(alpha = 0.08f),
                                    shape = RoundedCornerShape(10.dp),
                                )
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.medicine.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${formatMoney(item.medicine.salePrice, currencySymbol)} × ${item.quantity} = ${formatMoney(item.lineTotal, currencySymbol)}",
                                    style = MaterialTheme.typography.labelSmall.tabularMono(),
                                    color = Color(0xFF6EE7B7),
                                    maxLines = 1,
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onUpdateQuantity(item.medicine, item.quantity - 1) },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Remove,
                                        contentDescription = "إنقاص الكمية",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Text(
                                    text = "${item.quantity}",
                                    style = MaterialTheme.typography.labelLarge.tabularMono(FontWeight.Bold),
                                    color = Color.White,
                                )
                                IconButton(
                                    onClick = { onUpdateQuantity(item.medicine, item.quantity + 1) },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "زيادة الكمية",
                                        tint = Color(0xFF6EE7B7),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.14f))

                // Sticky live total + Issue Invoice button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "الإجمالي الحالي",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.72f),
                        )
                        Text(
                            text = formatMoney(netTotal, currencySymbol),
                            style = MaterialTheme.typography.titleMedium.tabularMono(FontWeight.Bold),
                            color = Color.White,
                        )
                    }
                    Button(
                        onClick = onFinishAndCreateInvoice,
                        enabled = !isCheckingOut,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF0D7A67),
                            contentColor = Color.White,
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("scanner_issue_invoice_button"),
                    ) {
                        if (isCheckingOut) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.ReceiptLong,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("إصدار الفاتورة")
                        }
                    }
                }
            }
        }
    }
}
