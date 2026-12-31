package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ExpiryStatus
import com.example.data.model.Medicine
import com.example.data.model.PaymentMethod
import com.example.domain.ArabicSearch
import com.example.domain.InventoryRules
import com.example.domain.Permission
import com.example.ui.components.EmptyInventoryIllustration
import com.example.ui.components.ExpiryBadge
import com.example.ui.components.PharmacyMotion
import com.example.ui.components.QuantityStepper
import com.example.ui.components.ScaleFadeDialog
import com.example.ui.components.StockStatusBadge
import com.example.ui.state.PharmacyUiState
import com.example.ui.state.formatMoney
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.example.ui.theme.cairoTabular
import com.example.ui.theme.semanticColors
import com.example.ui.theme.tabularMono

/**
 * Fast Dispense Screen:
 * - Top: Always-active search + barcode camera button
 * - Middle: Clean cart rows (name, nearest expiry, large 48.dp -/+ steppers, tabular price)
 * - Bottom (Sticky): Large JetBrains Mono total + clear wide checkout button
 */
@Composable
fun DispenseScreen(
    uiState: PharmacyUiState,
    onOpenScannerForDispense: () -> Unit,
    onAddMedicineToCart: (Medicine) -> Unit,
    onUpdateCartQuantity: (Medicine, Int) -> Unit,
    onClearCart: () -> Unit,
    onCustomerNameChanged: (String) -> Unit,
    onPaymentMethodSelected: (PaymentMethod) -> Unit,
    onDiscountChanged: (String) -> Unit,
    onNoteChanged: (String) -> Unit,
    onConfirmSale: () -> Unit,
    isSoundMuted: Boolean = false,
    onToggleSoundMute: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val semantic = MaterialTheme.semanticColors
    var manualSearch by remember { mutableStateOf("") }
    var showMetaExpanded by remember { mutableStateOf(false) }
    var showCheckoutConfirm by remember { mutableStateOf(false) }
    val currency = uiState.currencySymbol
    val canApplyDiscount = uiState.can(Permission.APPLY_DISCOUNT)
    val now = remember { System.currentTimeMillis() }

    val matchingMedicines = remember(manualSearch, uiState.allMedicines) {
        val q = ArabicSearch.normalize(manualSearch)
        if (q.isEmpty()) {
            emptyList()
        } else {
            uiState.allMedicines
                .filter {
                    ArabicSearch.matches(it.name, q) ||
                        ArabicSearch.matches(it.scientificName, q) ||
                        ArabicSearch.matches(it.barcode, q)
                }
                .take(5)
        }
    }

    fun tryAutoAddExactBarcode(raw: String): Boolean {
        val clean = raw.trim()
        if (clean.isEmpty()) return false
        val exact = uiState.allMedicines.firstOrNull { it.barcode.equals(clean, ignoreCase = true) }
            ?: matchingMedicines.singleOrNull()
            ?: return false
        onAddMedicineToCart(exact)
        manualSearch = ""
        return true
    }

    if (showCheckoutConfirm && uiState.dispenseCart.isNotEmpty()) {
        ScaleFadeDialog(
            onDismissRequest = { showCheckoutConfirm = false },
            title = { Text("تأكيد إصدار الفاتورة") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "سيتم خصم الكميات من المخزون وإصدار الفاتورة التالية:",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text("• عدد الأصناف: ${uiState.cartTotalItems} (${uiState.cartTotalUnits} وحدة)", style = MaterialTheme.typography.bodySmall)
                    Text("• المجموع الفرعي: ${formatMoney(uiState.cartSubtotal, currency)}", style = MaterialTheme.typography.bodySmall.tabularMono())
                    if (uiState.cartDiscount > 0.0) {
                        Text("• الخصم: ${formatMoney(uiState.cartDiscount, currency)}", style = MaterialTheme.typography.bodySmall.tabularMono(), color = semantic.warning)
                    }
                    Text(
                        text = "• الصافي المطلوب: ${formatMoney(uiState.cartNetTotal, currency)}",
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
                        onConfirmSale()
                    },
                    modifier = Modifier.testTag("confirm_checkout_dialog_button"),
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

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Top header + always-active unified search & scan bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "الصرف السريع",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "امسح أو ابحث لإضافة الأصناف وإصدار الإيصال",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = onToggleSoundMute,
                        modifier = Modifier.testTag("dispense_sound_mute_toggle"),
                    ) {
                        Icon(
                            imageVector = if (isSoundMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                            contentDescription = if (isSoundMuted) "تشغيل أصوات الكاشير" else "كتم أصوات الكاشير",
                            tint = if (isSoundMuted) semantic.danger else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (uiState.dispenseCart.isNotEmpty()) {
                        TextButton(
                            onClick = onClearCart,
                            modifier = Modifier.testTag("dispense_clear_cart"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = semantic.danger,
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("إفراغ", color = semantic.danger)
                        }
                    }
                }
            }

            OutlinedTextField(
                value = manualSearch,
                onValueChange = { incoming ->
                    // External USB/Bluetooth HID barcode scanners usually end input with Enter (\n or \r).
                    if (incoming.contains('\n') || incoming.contains('\r')) {
                        val cleaned = incoming.replace("\r", "").replace("\n", "")
                        if (!tryAutoAddExactBarcode(cleaned)) {
                            manualSearch = cleaned
                        }
                    } else {
                        manualSearch = incoming
                    }
                },
                placeholder = {
                    Text(
                        text = "ابحث بالاسم أو امسح الباركود…",
                        style = MaterialTheme.typography.bodyMedium,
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (manualSearch.isNotEmpty()) {
                            IconButton(onClick = { manualSearch = "" }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "مسح")
                            }
                        }
                        IconButton(
                            onClick = onOpenScannerForDispense,
                            modifier = Modifier.testTag("dispense_scan_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCodeScanner,
                                contentDescription = stringResource(R.string.cd_scan_barcode),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(
                    onDone = { tryAutoAddExactBarcode(manualSearch) },
                ),
                singleLine = true,
                shape = RoundedCornerShape(50.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    focusedBorderColor = semantic.coral,
                    unfocusedBorderColor = semantic.border.copy(alpha = 0.7f),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dispense_manual_search"),
            )

            AnimatedVisibility(
                visible = matchingMedicines.isNotEmpty(),
                enter = PharmacyMotion.panelEnter(),
                exit = PharmacyMotion.panelExit(),
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    ),
                    border = BorderStroke(1.dp, semantic.border),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                ) {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        matchingMedicines.forEach { med ->
                            val isExpired = InventoryRules.classifyExpiryStatus(med.expiryDateMillis, now) == ExpiryStatus.EXPIRED
                            val canAdd = med.quantity > 0 && !isExpired
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = canAdd) {
                                        onAddMedicineToCart(med)
                                        manualSearch = ""
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = med.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${formatMoney(med.salePrice, currency)} • المتاح: ${med.quantity} ${med.unitLabel}",
                                        style = MaterialTheme.typography.labelSmall.tabularMono(FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                when {
                                    isExpired -> ExpiryBadge(medicine = med)
                                    med.quantity <= 0 -> StockStatusBadge(status = med.stockStatus)
                                    else -> Icon(
                                        imageVector = Icons.Rounded.AddShoppingCart,
                                        contentDescription = "إضافة للفاتورة",
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Middle: Clean Cart Rows
        if (uiState.dispenseCart.isEmpty()) {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                item {
                    EmptyInventoryIllustration(
                        title = "سلة الصرف فارغة",
                        description = "اضغط على أيقونة الكاميرا أو ابحث بالأعلى لإضافة الأدوية وإصدار الإيصال.",
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                items(
                    items = uiState.dispenseCart,
                    key = { it.medicine.id },
                ) { item ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 720.dp)
                            .animateContentSize(
                                animationSpec = tween(PharmacyMotion.SCREEN_FADE_MS, easing = PharmacyMotion.Easing),
                            )
                            .testTag("dispense_cart_item_${item.medicine.id}"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        ),
                        border = BorderStroke(1.dp, semantic.border),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        Text(
                                            text = item.medicine.name,
                                            style = MaterialTheme.typography.bodyLarge.copy(
                                                fontSize = 15.sp,
                                                lineHeight = 22.sp,
                                                fontWeight = FontWeight.Medium,
                                            ),
                                            textAlign = TextAlign.Left,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    val expText = if (item.medicine.expiryDateMillis != null) {
                                        "انتهاء: ${item.medicine.formattedExpiryDate()}"
                                    } else {
                                        item.medicine.warehouseSection
                                    }
                                    Text(
                                        text = expText,
                                        style = MaterialTheme.typography.labelSmall.tabularMono(FontWeight.Normal),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = formatMoney(item.lineTotal, currency),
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
                                    text = "${formatMoney(item.medicine.salePrice, currency)} / ${item.medicine.unitLabel}",
                                    style = MaterialTheme.typography.bodySmall.tabularMono(FontWeight.Normal),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                QuantityStepper(
                                    quantity = item.quantity,
                                    maxQuantity = item.medicine.quantity,
                                    onDecrement = { onUpdateCartQuantity(item.medicine, item.quantity - 1) },
                                    onIncrement = { onUpdateCartQuantity(item.medicine, item.quantity + 1) },
                                )
                            }
                        }
                    }
                }

                // Collapsible invoice metadata card to keep cart airy
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 720.dp)
                            .animateContentSize(
                                animationSpec = tween(PharmacyMotion.SCREEN_FADE_MS, easing = PharmacyMotion.Easing),
                            ),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        ),
                        border = BorderStroke(1.dp, semantic.border),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showMetaExpanded = !showMetaExpanded }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(
                                        text = "تفاصيل الفاتورة (اختياري)",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    val summary = buildList {
                                        if (uiState.customerName.isNotBlank()) add(uiState.customerName)
                                        if (uiState.cartDiscount > 0.0) add("خصم ${formatMoney(uiState.cartDiscount, currency)}")
                                        add(uiState.paymentMethod.labelAr)
                                    }.joinToString(" • ")
                                    Text(
                                        text = summary,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Icon(
                                    imageVector = if (showMetaExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = if (showMetaExpanded) "إخفاء التفاصيل" else "عرض التفاصيل",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            AnimatedVisibility(
                                visible = showMetaExpanded,
                                enter = PharmacyMotion.panelEnter(),
                                exit = PharmacyMotion.panelExit(),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    HorizontalDivider(color = semantic.border)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        OutlinedTextField(
                                            value = uiState.customerName,
                                            onValueChange = onCustomerNameChanged,
                                            label = { Text("اسم العميل") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1.3f)
                                                .testTag("invoice_customer_input"),
                                        )
                                        if (canApplyDiscount) {
                                            OutlinedTextField(
                                                value = uiState.discountText,
                                                onValueChange = onDiscountChanged,
                                                label = { Text("خصم ($currency)") },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                singleLine = true,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("invoice_discount_input"),
                                            )
                                        }
                                    }
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(PaymentMethod.entries) { method ->
                                            FilterChip(
                                                selected = uiState.paymentMethod == method,
                                                onClick = { onPaymentMethodSelected(method) },
                                                label = { Text(method.labelAr) },
                                                shape = RoundedCornerShape(50.dp),
                                            )
                                        }
                                    }
                                    OutlinedTextField(
                                        value = uiState.dispenseNote,
                                        onValueChange = onNoteChanged,
                                        label = { Text("ملاحظة أو رقم وصفة") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("dispense_note_input"),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Sticky Bottom Checkout Bar
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shadowElevation = 0.dp,
                tonalElevation = 0.dp,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    HorizontalDivider(thickness = 1.dp, color = semantic.border)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 720.dp)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = "الإجمالي (${uiState.cartTotalUnits} وحدة)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (uiState.cartDiscount > 0.0) {
                                    Text(
                                        text = "شامل خصم ${formatMoney(uiState.cartDiscount, currency)}",
                                        style = MaterialTheme.typography.labelSmall.tabularMono(FontWeight.Medium),
                                        color = semantic.warning,
                                    )
                                }
                            }
                            Text(
                                text = formatMoney(uiState.cartNetTotal, currency),
                                style = MaterialTheme.typography.headlineMedium.cairoTabular(FontWeight.Bold).copy(
                                    fontSize = 22.sp,
                                    lineHeight = 28.sp,
                                ),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Button(
                            onClick = { showCheckoutConfirm = true },
                            enabled = !uiState.isCheckingOut,
                            shape = RoundedCornerShape(50.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("confirm_dispense_button"),
                        ) {
                            if (uiState.isCheckingOut) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(20.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.ReceiptLong,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(
                                    text = "إتمام الصرف وإصدار الإيصال",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
