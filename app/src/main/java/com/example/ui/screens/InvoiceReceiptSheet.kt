package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.InvoiceWithItems
import com.example.ui.state.formatMoney
import com.example.ui.theme.semanticColors
import com.example.ui.theme.tabularMono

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
    onShare: () -> Unit,
    onVoidInvoice: (reason: String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val semantic = MaterialTheme.semanticColors
    val inv = invoiceWithItems.invoice
    var showVoidDialog by remember { mutableStateOf(false) }
    var voidReason by remember { mutableStateOf("") }

    if (showVoidDialog) {
        AlertDialog(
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top bar close action
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "إيصال الفاتورة",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق")
                }
            }

            // Branded receipt card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, semantic.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Pharmacy Logo & Name Header
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PharmacyLogoAvatar(
                            logoPath = pharmacyLogoPath,
                            sizeDp = 64,
                            modifier = Modifier.testTag("invoice_header_logo"),
                        )
                        Text(
                            text = pharmacyName.ifBlank { "صيدليتي" },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = inv.invoiceNumber,
                                style = MaterialTheme.typography.labelMedium.tabularMono(FontWeight.SemiBold),
                                color = if (inv.isVoided) semantic.danger else MaterialTheme.colorScheme.primary,
                            )
                            Surface(
                                color = if (inv.isVoided) {
                                    semantic.dangerContainer
                                } else {
                                    semantic.successContainer
                                },
                                shape = RoundedCornerShape(50.dp),
                            ) {
                                Text(
                                    text = inv.invoiceStatus.labelAr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (inv.isVoided) {
                                        semantic.onDangerContainer
                                    } else {
                                        semantic.onSuccessContainer
                                    },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = semantic.border)

                    // Meta rows
                    InvoiceMetaRow("التاريخ والوقت", inv.formattedDateTime(), isMono = true)
                    if (inv.createdByName.isNotBlank()) {
                        InvoiceMetaRow("الموظف / الكاشير", inv.createdByName)
                    }
                    InvoiceMetaRow("العميل", inv.customerName.ifBlank { "عميل مباشر" })
                    InvoiceMetaRow("طريقة الدفع", inv.paymentMethod)
                    InvoiceMetaRow("إجمالي الوحدات", "${inv.totalUnits} وحدة")
                    if (inv.isVoided && inv.voidReason.isNotBlank()) {
                        InvoiceMetaRow("سبب الإلغاء", inv.voidReason)
                    }

                    HorizontalDivider(color = semantic.border, modifier = Modifier.padding(vertical = 2.dp))

                    // Explicit 4-column table header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "المنتج",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1.45f),
                        )
                        Text(
                            text = "العدد",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(42.dp),
                        )
                        Text(
                            text = "سعر القطعة",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(0.9f),
                        )
                        Text(
                            text = "الإجمالي",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(0.95f),
                        )
                    }

                    invoiceWithItems.items.forEachIndexed { idx, item ->
                        Surface(
                            color = if (idx % 2 == 0) {
                                MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLowest
                            },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1.45f)) {
                                    Text(
                                        text = item.medicineName,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (item.unitLabel.isNotBlank()) {
                                        Text(
                                            text = item.unitLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.outline,
                                        )
                                    }
                                }
                                Text(
                                    text = "${item.quantity}",
                                    style = MaterialTheme.typography.bodySmall.tabularMono(FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.width(42.dp),
                                )
                                Text(
                                    text = formatMoney(item.unitSalePrice, currency),
                                    style = MaterialTheme.typography.labelSmall.tabularMono(FontWeight.Normal),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(0.9f),
                                )
                                Text(
                                    text = formatMoney(item.lineTotal, currency),
                                    style = MaterialTheme.typography.bodySmall.tabularMono(FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(0.95f),
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = semantic.border, modifier = Modifier.padding(vertical = 2.dp))

                    InvoiceMetaRow("المجموع الفرعي", formatMoney(inv.subtotal, currency), isMono = true)
                    if (inv.discountAmount > 0.0) {
                        InvoiceMetaRow("الخصم", "- ${formatMoney(inv.discountAmount, currency)}", isMono = true)
                    }

                    Surface(
                        color = if (inv.isVoided) {
                            semantic.dangerContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (inv.isVoided) "الإجمالي (ملغاة)" else "الإجمالي الصافي",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = formatMoney(inv.netTotal, currency),
                                style = MaterialTheme.typography.titleLarge.tabularMono(FontWeight.Bold),
                                color = if (inv.isVoided) semantic.danger else MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    if (canViewProfit) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "التكلفة: ${formatMoney(inv.totalCost, currency)}",
                                style = MaterialTheme.typography.labelSmall.tabularMono(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "الربح التقديري: ${formatMoney(inv.totalProfit, currency)}",
                                style = MaterialTheme.typography.labelSmall.tabularMono(FontWeight.Bold),
                                color = semantic.info,
                            )
                        }
                    }

                    Text(
                        text = "شكراً لتعاملكم مع ${pharmacyName.ifBlank { "صيدليتي" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onShare,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("invoice_share_button"),
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("مشاركة")
                }
                if (!inv.isVoided && canVoidInvoice) {
                    OutlinedButton(
                        onClick = { showVoidDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("invoice_void_button"),
                    ) {
                        Icon(Icons.Rounded.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("إلغاء / إرجاع")
                    }
                }
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("invoice_close_button"),
                ) {
                    Text("إغلاق")
                }
            }
        }
    }
}

@Composable
private fun InvoiceMetaRow(label: String, value: String, isMono: Boolean = false) {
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
                MaterialTheme.typography.bodySmall.tabularMono(FontWeight.SemiBold)
            } else {
                MaterialTheme.typography.bodySmall
            },
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
