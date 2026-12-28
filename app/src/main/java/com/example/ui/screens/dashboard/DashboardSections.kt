package com.example.ui.screens.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.InvoiceWithItems
import com.example.data.model.PharmacySettings
import com.example.data.model.UserSummary
import com.example.domain.Permission
import com.example.ui.screens.PharmacyLogoAvatar
import com.example.ui.state.formatMoney
import com.example.ui.theme.semanticColors
import com.example.ui.theme.tabularMono
import java.util.Calendar

private val supportedCurrencies = listOf(
    "ر.س" to "ريال سعودي",
    "د.إ" to "درهم إماراتي",
    "د.أ" to "دينار أردني",
    "ج.م" to "جنيه مصري",
    "ج.س" to "جنيه سوداني",
    "د.ك" to "دينار كويتي",
    "د.ع" to "دينار عراقي",
    "$" to "دولار أمريكي",
)

@Composable
fun DashboardHeader(
    currency: String,
    pharmacySettings: PharmacySettings,
    currentUser: UserSummary?,
    onCurrencyChanged: (String) -> Unit,
    onOpenStaffManagement: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = MaterialTheme.semanticColors
    var currencyMenuExpanded by remember { mutableStateOf(false) }
    var accountMenuExpanded by remember { mutableStateOf(false) }
    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when (hour) {
            in 4..11 -> "صباح الخير"
            in 12..17 -> "طاب يومك"
            else -> "مساء الخير"
        }
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
        ) {
            PharmacyLogoAvatar(
                logoPath = pharmacySettings.logoPath,
                sizeDp = 42,
            )
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = currentUser?.let { "$greeting، ${it.displayName.substringBefore(" ")}" } ?: greeting,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = pharmacySettings.pharmacyName.ifBlank { "CamPharma • صيدليتي" } +
                        (currentUser?.let { " • ${it.role.labelAr}" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = RoundedCornerShape(50.dp),
                    border = BorderStroke(1.dp, semantic.border),
                    modifier = Modifier
                        .clickable { currencyMenuExpanded = true }
                        .testTag("currency_selector_button"),
                ) {
                    Text(
                        text = currency,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
                DropdownMenu(
                    expanded = currencyMenuExpanded,
                    onDismissRequest = { currencyMenuExpanded = false },
                ) {
                    supportedCurrencies.forEach { (sym, name) ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "$sym  •  $name",
                                    fontWeight = if (sym == currency) FontWeight.Bold else FontWeight.Normal,
                                )
                            },
                            onClick = {
                                onCurrencyChanged(sym)
                                currencyMenuExpanded = false
                            },
                        )
                    }
                }
            }

            Box {
                IconButton(
                    onClick = { accountMenuExpanded = true },
                    modifier = Modifier.testTag("dashboard_account_menu_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ManageAccounts,
                        contentDescription = "الحساب والإدارة",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                DropdownMenu(
                    expanded = accountMenuExpanded,
                    onDismissRequest = { accountMenuExpanded = false },
                ) {
                    currentUser?.let { user ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(user.displayName, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "@${user.username} • ${user.role.labelAr}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                            onClick = { accountMenuExpanded = false },
                            enabled = false,
                        )
                        HorizontalDivider()
                        if (user.hasPermission(Permission.MANAGE_STAFF)) {
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(Icons.Outlined.ManageAccounts, contentDescription = null)
                                },
                                text = { Text("إدارة العاملين والشعار") },
                                onClick = {
                                    accountMenuExpanded = false
                                    onOpenStaffManagement()
                                },
                            )
                        }
                    }
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.Logout,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        },
                        text = {
                            Text("تسجيل الخروج", color = MaterialTheme.colorScheme.error)
                        },
                        onClick = {
                            accountMenuExpanded = false
                            onLogout()
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun UnifiedDashboardSearchBar(
    onSearchSubmit: (String) -> Unit,
    onScanClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = MaterialTheme.semanticColors
    var query by remember { mutableStateOf("") }

    OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        placeholder = {
            Text(
                text = "ابحث بالاسم، المادة الفعالة، أو الباركود",
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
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
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(
                            imageVector = Icons.Rounded.Clear,
                            contentDescription = "مسح البحث",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(
                    onClick = onScanClick,
                    modifier = Modifier.testTag("hero_scan_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCodeScanner,
                        contentDescription = stringResource(R.string.cd_scan_barcode),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearchSubmit(query) }),
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = semantic.border,
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("dashboard_search_input"),
    )
}

@Composable
fun QuickActionTile(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = MaterialTheme.semanticColors
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, semantic.border),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(19.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
fun RecentInvoiceRowCard(
    invoiceWithItems: InvoiceWithItems,
    currency: String,
    showProfit: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = MaterialTheme.semanticColors
    val inv = invoiceWithItems.invoice
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        ),
        border = BorderStroke(1.dp, semantic.border),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = inv.invoiceNumber,
                        style = MaterialTheme.typography.titleSmall.tabularMono(FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (inv.isVoided) {
                        Surface(
                            color = semantic.dangerContainer,
                            shape = RoundedCornerShape(50.dp),
                        ) {
                            Text(
                                text = "ملغاة",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.onDangerContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
                Text(
                    text = "${inv.customerName.ifBlank { "عميل مباشر" }} • ${inv.totalUnits} وحدة • ${inv.paymentMethod}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatMoney(inv.netTotal, currency),
                    style = MaterialTheme.typography.titleSmall.tabularMono(FontWeight.Bold),
                    color = if (inv.isVoided) semantic.danger else MaterialTheme.colorScheme.primary,
                )
                if (showProfit) {
                    Text(
                        text = if (inv.isVoided) "مرتجعة" else "ربح ${formatMoney(inv.totalProfit, currency)}",
                        style = MaterialTheme.typography.labelSmall.tabularMono(FontWeight.Normal),
                        color = if (inv.isVoided) MaterialTheme.colorScheme.outline else semantic.info,
                    )
                }
            }
        }
    }
}
