package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.InvoiceWithItems
import com.example.ui.components.ScaleFadeDialog
import com.example.ui.state.formatAmountOnly
import com.example.ui.state.formatMoney
import com.example.ui.theme.CairoFamily
import com.example.ui.theme.cairoTabular
import com.example.ui.theme.semanticColors
import com.example.ui.theme.tabularMono
import com.example.util.InvoicePrinter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceReceiptSheet(
    invoiceWithItems: InvoiceWithItems,
    currency: String,
    pharmacyName: String = "صيدليتي",
    pharmacyLogoPath: String = "",
    canVoidInvoice: Boolean = true,
    canViewProfit: Boolean = true,
    onDismiss: () -> Unit,
    onShare: (paidAmount: Double?) -> Unit,
    onVoidInvoice: (reason: String) -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val semantic = MaterialTheme.semanticColors
    val inv = invoiceWithItems.invoice

    var showVoidDialog by remember { mutableStateOf(false) }
    var voidReason by remember { mutableStateOf("") }
    var paidText by remember(inv.id) {
        mutableStateOf(
            if (inv.netTotal % 1.0 == 0.0) inv.netTotal.toLong().toString() else inv.netTotal.toString(),
        )
    }
    val paidAmount = paidText.toDoubleOrNull()?.takeIf { it >= 0.0 }
    val changeAmount = ((paidAmount ?: inv.netTotal) - inv.netTotal).coerceAtLeast(0.0)
    val isCash = inv.paymentMethod == "نقدي"
    val discountPct = remember(inv.subtotal, inv.discountAmount) {
        InvoicePrinter.discountPercentLabel(inv.subtotal, inv.discountAmount)
    }

    if (showVoidDialog) {
        ScaleFadeDialog(
            onDismissRequest = { showVoidDialog = false },
            title = { Text("إلغاء / إرجاع الفاتورة؟") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "سيتم إرجاع جميع الكميات تلقائياً إلى المستودع وتسجيل حركة تدقيق «إرجاع» وإخراج الفاتورة من صافي المبيعات.",
                    )
                    OutlinedTextField(
                        value = voidReason,
                        onValueChange = { voidReason = it },
                        label = { Text("سبب الإلغاء / الإرجاع (اختياري)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("void_invoice_reason_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showVoidDialog = false
                        onVoidInvoice(voidReason)
                        voidReason = ""
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.testTag("void_invoice_confirm_button"),
                ) {
                    Text("تأكيد الإلغاء")
                }
            },
            dismissButton = {
                TextButton(onClick = { showVoidDialog = false }) {
                    Text("تراجع")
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "إيصال الفاتورة الحراري",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق")
                }
            }

            // Thermal Paper Receipt Card (always crisp high-contrast ink on white paper)
            val paperInk = Color(0xFF141414)
            val paperMuted = Color(0xFF5A5650)
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color.White,
                border = BorderStroke(1.dp, semantic.border),
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ThermalDoubleDivider(color = paperInk)

                    // Logo + Pharmacy Name (Cairo Bold 20sp)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PharmacyLogoAvatar(
                            logoPath = pharmacyLogoPath,
                            sizeDp = 58,
                            modifier = Modifier.testTag("invoice_header_logo"),
                        )
                        Text(
                            text = pharmacyName.ifBlank { "صيدليتي" },
                            fontFamily = CairoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            lineHeight = 26.sp,
                            color = paperInk,
                            textAlign = TextAlign.Center,
                        )
                        if (inv.isVoided) {
                            Surface(
                                color = semantic.dangerContainer,
                                shape = RoundedCornerShape(50.dp),
                            ) {
                                Text(
                                    text = "فاتورة ملغاة / مرتجعة",
                                    fontFamily = CairoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = semantic.onDangerContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }

                    ThermalDashedDivider(color = paperMuted)

                    // 2-Column Metadata Header matching thermal receipt template
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        ReceiptMetaInline(label = "رقم الفاتورة: ", value = "#${inv.invoiceNumber}", color = paperInk, muted = paperMuted, isLtr = true)
                        ReceiptMetaInline(label = "التاريخ: ", value = inv.formattedDate(), color = paperInk, muted = paperMuted, isLtr = true)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        ReceiptMetaInline(label = "الكاشير: ", value = inv.createdByName.ifBlank { "-" }, color = paperInk, muted = paperMuted)
                        ReceiptMetaInline(label = "الوقت: ", value = inv.formattedTimeAr(), color = paperInk, muted = paperMuted)
                    }
                    if (inv.customerName.isNotBlank()) {
                        ReceiptMetaInline(label = "العميل: ", value = inv.customerName, color = paperInk, muted = paperMuted)
                    }
                    if (inv.isVoided && inv.voidReason.isNotBlank()) {
                        ReceiptMetaInline(label = "سبب الإلغاء: ", value = inv.voidReason, color = semantic.danger, muted = paperMuted)
                    }

                    ThermalDoubleDivider(color = paperInk)

                    // 4-Column Table Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "الصنف",
                            fontFamily = CairoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = paperInk,
                            modifier = Modifier.weight(1.85f),
                        )
                        Text(
                            text = "الكمية",
                            fontFamily = CairoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = paperInk,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(46.dp),
                        )
                        Text(
                            text = "السعر",
                            fontFamily = CairoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = paperInk,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(0.85f),
                        )
                        Text(
                            text = "الإجمالي",
                            fontFamily = CairoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = paperInk,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(0.95f),
                        )
                    }

                    ThermalDashedDivider(color = paperMuted)

                    // Items List: LTR medicine names in Cairo Regular 15-16sp for crisp readability
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        invoiceWithItems.items.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Text(
                                        text = item.medicineName,
                                        fontFamily = CairoFamily,
                                        fontWeight = FontWeight.Normal,
                                        fontSize = 15.5.sp,
                                        lineHeight = 21.sp,
                                        color = paperInk,
                                        textAlign = TextAlign.Left,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .weight(1.85f)
                                            .padding(end = 6.dp),
                                    )
                                }
                                Text(
                                    text = "${item.quantity}",
                                    style = MaterialTheme.typography.bodyMedium.cairoTabular(FontWeight.Medium).copy(
                                        fontSize = 15.sp,
                                    ),
                                    color = paperInk,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.width(46.dp),
                                )
                                Text(
                                    text = formatAmountOnly(item.unitSalePrice),
                                    style = MaterialTheme.typography.bodySmall.cairoTabular(FontWeight.Normal).copy(
                                        fontSize = 13.5.sp,
                                    ),
                                    color = paperMuted,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(0.85f),
                                )
                                Text(
                                    text = formatAmountOnly(item.lineTotal),
                                    style = MaterialTheme.typography.bodyMedium.cairoTabular(FontWeight.Medium).copy(
                                        fontSize = 14.5.sp,
                                    ),
                                    color = paperInk,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(0.95f),
                                )
                            }
                        }
                    }

                    ThermalDoubleDivider(color = paperInk)

                    // Subtotal & Discount %
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "المجموع الفرعي:",
                            fontFamily = CairoFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            color = paperMuted,
                        )
                        Text(
                            text = formatAmountOnly(inv.subtotal),
                            style = MaterialTheme.typography.bodyMedium.cairoTabular(FontWeight.Medium).copy(fontSize = 14.5.sp),
                            color = paperInk,
                        )
                    }

                    if (inv.discountAmount > 0.0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (discountPct.isNotEmpty()) "الخصم ($discountPct):" else "الخصم:",
                                fontFamily = CairoFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp,
                                color = paperMuted,
                            )
                            Text(
                                text = "-${formatAmountOnly(inv.discountAmount)}",
                                style = MaterialTheme.typography.bodyMedium.cairoTabular(FontWeight.Medium).copy(fontSize = 14.5.sp),
                                color = semantic.danger,
                            )
                        }
                    }

                    ThermalDashedDivider(color = paperMuted)

                    // Final Total — Cairo Bold 22sp prominent highlight
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (inv.isVoided) "الإجمالي (ملغاة):" else "الإجمالي المطلوب:",
                            fontFamily = CairoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            lineHeight = 26.sp,
                            color = paperInk,
                        )
                        Text(
                            text = formatMoney(inv.netTotal, currency),
                            style = MaterialTheme.typography.headlineMedium.cairoTabular(FontWeight.Bold).copy(
                                fontSize = 22.sp,
                                lineHeight = 28.sp,
                            ),
                            color = if (inv.isVoided) semantic.danger else paperInk,
                        )
                    }

                    ThermalDashedDivider(color = paperMuted)

                    // Payment Method + Cash Paid & Change Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "طريقة الدفع:",
                            fontFamily = CairoFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.5.sp,
                            color = paperMuted,
                        )
                        Text(
                            text = InvoicePrinter.paymentMethodWithEnglish(inv.paymentMethod),
                            fontFamily = CairoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                            color = paperInk,
                        )
                    }

                    if (isCash && !inv.isVoided) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = paidText,
                                onValueChange = { incoming ->
                                    if (incoming.isEmpty() || incoming.matches(Regex("""^\d*\.?\d{0,2}$"""))) {
                                        paidText = incoming
                                    }
                                },
                                label = { Text("المدفوع ($currency)", fontSize = 11.sp) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = paperInk,
                                    unfocusedTextColor = paperInk,
                                    focusedBorderColor = semantic.coral,
                                    unfocusedBorderColor = Color(0xFFD6D1C8),
                                ),
                                modifier = Modifier.width(150.dp),
                            )
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "الباقي للعميل",
                                    fontFamily = CairoFamily,
                                    fontSize = 12.sp,
                                    color = paperMuted,
                                )
                                Text(
                                    text = formatAmountOnly(changeAmount),
                                    style = MaterialTheme.typography.titleLarge.cairoTabular(FontWeight.Bold).copy(
                                        fontSize = 20.sp,
                                    ),
                                    color = if (changeAmount > 0.0) semantic.success else paperInk,
                                )
                            }
                        }
                    }

                    if (canViewProfit) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "التكلفة: ${formatMoney(inv.totalCost, currency)}",
                                style = MaterialTheme.typography.labelSmall.tabularMono(),
                                color = paperMuted,
                            )
                            Text(
                                text = "الربح: ${formatMoney(inv.totalProfit, currency)}",
                                style = MaterialTheme.typography.labelSmall.tabularMono(FontWeight.Bold),
                                color = semantic.info,
                            )
                        }
                    }

                    ThermalDoubleDivider(color = paperInk)

                    // Scannable Visual Invoice Barcode
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        InvoiceBarcodeCanvas(
                            code = inv.invoiceNumber,
                            barColor = paperInk,
                            modifier = Modifier
                                .fillMaxWidth(0.72f)
                                .height(42.dp),
                        )
                        Text(
                            text = inv.invoiceNumber,
                            style = MaterialTheme.typography.labelSmall.tabularMono(FontWeight.Medium),
                            color = paperMuted,
                            letterSpacing = 1.sp,
                        )
                    }

                    Text(
                        text = "نتمنى لكم دوام الصحة والعافية - شكراً لزيارتكم",
                        fontFamily = CairoFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.5.sp,
                        color = paperInk,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                    )

                    ThermalDoubleDivider(color = paperInk)
                }
            }

            // Primary Actions: Print + Share
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = {
                        InvoicePrinter.printInvoice(
                            context = context,
                            invoiceWithItems = invoiceWithItems,
                            currency = currency,
                            pharmacyName = pharmacyName,
                            pharmacyLogoPath = pharmacyLogoPath,
                            paidAmount = if (isCash && !inv.isVoided) paidAmount else null,
                        ).onFailure {
                            Toast.makeText(context, "تعذر فتح خدمة الطباعة على هذا الجهاز", Toast.LENGTH_SHORT).show()
                        }
                    },
                    shape = RoundedCornerShape(50.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = semantic.obsidian,
                        contentColor = semantic.onObsidian,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("invoice_print_button"),
                ) {
                    Icon(Icons.Rounded.Print, contentDescription = null, tint = semantic.lime, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("طباعة")
                }
                Button(
                    onClick = { onShare(if (isCash && !inv.isVoided) paidAmount else null) },
                    shape = RoundedCornerShape(50.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("invoice_share_button"),
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("مشاركة")
                }
            }

            // Secondary Actions: Void / Close
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!inv.isVoided && canVoidInvoice) {
                    OutlinedButton(
                        onClick = { showVoidDialog = true },
                        shape = RoundedCornerShape(50.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("invoice_void_button"),
                    ) {
                        Icon(Icons.Rounded.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("إلغاء / إرجاع")
                    }
                }
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(50.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("invoice_close_button"),
                ) {
                    Text("إغلاق")
                }
            }
        }
    }
}

@Composable
private fun ReceiptMetaInline(
    label: String,
    value: String,
    color: Color,
    muted: Color,
    isLtr: Boolean = false,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            fontFamily = CairoFamily,
            fontSize = 12.sp,
            color = muted,
        )
        if (isLtr) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelMedium.cairoTabular(FontWeight.SemiBold),
                    color = color,
                    maxLines = 1,
                )
            }
        } else {
            Text(
                text = value,
                fontFamily = CairoFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.5.sp,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ThermalDoubleDivider(color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.fillMaxWidth()) {
        Canvas(modifier = Modifier.fillMaxWidth().height(1.5.dp)) {
            drawLine(color, Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), strokeWidth = 1.5.dp.toPx())
        }
        Canvas(modifier = Modifier.fillMaxWidth().height(1.dp)) {
            drawLine(color, Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), strokeWidth = 1.dp.toPx())
        }
    }
}

@Composable
private fun ThermalDashedDivider(color: Color) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(2.dp)
            .padding(vertical = 0.5.dp),
    ) {
        drawLine(
            color = color,
            start = Offset(0f, size.height / 2f),
            end = Offset(size.width, size.height / 2f),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
        )
    }
}

@Composable
private fun InvoiceBarcodeCanvas(
    code: String,
    barColor: Color,
    modifier: Modifier = Modifier,
) {
    val modules = remember(code) { InvoicePrinter.barcodeModules(code) }
    val totalUnits = remember(modules) { modules.sum().coerceAtLeast(1) }
    Canvas(modifier = modifier) {
        val unitWidth = size.width / totalUnits.toFloat()
        var x = 0f
        modules.forEachIndexed { idx, w ->
            val widthPx = w * unitWidth
            if (idx % 2 == 0) {
                drawRect(
                    color = barColor,
                    topLeft = Offset(x, 0f),
                    size = Size(widthPx, size.height),
                )
            }
            x += widthPx
        }
    }
}
