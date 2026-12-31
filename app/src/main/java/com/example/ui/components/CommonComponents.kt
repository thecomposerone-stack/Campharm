package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.PriceChange
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.ExpiryStatus
import com.example.data.model.Medicine
import com.example.data.model.MovementType
import com.example.data.model.StockMovement
import com.example.data.model.StockStatus
import com.example.ui.state.formatMoney
import com.example.ui.theme.semanticColors
import com.example.ui.theme.tabularMono

@Composable
fun OfflineStatusBadge(modifier: Modifier = Modifier) {
    val semantic = MaterialTheme.semanticColors
    Surface(
        modifier = modifier,
        color = semantic.successContainer,
        shape = RoundedCornerShape(50.dp),
        border = BorderStroke(1.dp, semantic.success.copy(alpha = 0.25f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.CloudOff,
                contentDescription = null,
                tint = semantic.success,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = "محلي",
                style = MaterialTheme.typography.labelSmall,
                color = semantic.onSuccessContainer,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
fun StockStatusBadge(
    status: StockStatus,
    modifier: Modifier = Modifier,
) {
    val semantic = MaterialTheme.semanticColors
    val (container, content) = when (status) {
        StockStatus.IN_STOCK -> semantic.successContainer to semantic.onSuccessContainer
        StockStatus.LOW_STOCK -> semantic.warningContainer to semantic.onWarningContainer
        StockStatus.OUT_OF_STOCK -> semantic.dangerContainer to semantic.onDangerContainer
    }
    Surface(
        modifier = modifier,
        color = container,
        shape = RoundedCornerShape(50.dp),
    ) {
        Text(
            text = status.labelAr,
            style = MaterialTheme.typography.labelSmall,
            color = content,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
fun ExpiryBadge(
    medicine: Medicine,
    modifier: Modifier = Modifier,
) {
    val status = medicine.expiryStatus()
    if (status == ExpiryStatus.UNKNOWN) return
    val semantic = MaterialTheme.semanticColors
    val (container, content, label) = when (status) {
        ExpiryStatus.EXPIRED -> Triple(
            semantic.dangerContainer,
            semantic.onDangerContainer,
            "منتهي • ${medicine.formattedExpiryDate()}",
        )
        ExpiryStatus.EXPIRING_SOON -> Triple(
            semantic.warningContainer,
            semantic.onWarningContainer,
            "ينتهي خلال ${medicine.daysUntilExpiry() ?: 0} ي",
        )
        ExpiryStatus.VALID -> Triple(
            MaterialTheme.colorScheme.surfaceContainer,
            MaterialTheme.colorScheme.onSurfaceVariant,
            medicine.formattedExpiryDate(),
        )
        ExpiryStatus.UNKNOWN -> return
    }
    Surface(
        modifier = modifier,
        color = container,
        shape = RoundedCornerShape(50.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Schedule,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(12.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.tabularMono(FontWeight.Medium),
                color = content,
                maxLines = 1,
            )
        }
    }
}

/** Flat Bento KPI Card (0.dp elevation, 1.dp #E5E9F0 border, 16.dp radius, tabular mono value). */
@Composable
fun KpiSummaryCard(
    title: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    accentContainerColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    testTag: String = "",
) {
    val semantic = MaterialTheme.semanticColors
    Card(
        modifier = modifier
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, semantic.border),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentContainerColor),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineSmall.tabularMono(FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Clean 3-line Medicine Card designed for fast scanning:
 * 1) Trade name + calm semantic status badge
 * 2) Active ingredient / dosage form + expiry date (tabular mono)
 * 3) Available stock balance + sale price clearly styled (tabular mono)
 */
@Composable
fun MedicineInventoryCard(
    medicine: Medicine,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    currencySymbol: String = "ر.س",
    trailingAction: (@Composable () -> Unit)? = null,
) {
    val semantic = MaterialTheme.semanticColors
    val expiryStatus = medicine.expiryStatus()
    val stockColor = when {
        medicine.stockStatus == StockStatus.OUT_OF_STOCK || expiryStatus == ExpiryStatus.EXPIRED -> semantic.danger
        medicine.stockStatus == StockStatus.LOW_STOCK || expiryStatus == ExpiryStatus.EXPIRING_SOON -> semantic.warning
        else -> semantic.success
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        ),
        border = BorderStroke(1.dp, semantic.border),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // Line 1: Commercial name + calm status pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = medicine.name,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Left,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                    )
                }
                if (expiryStatus == ExpiryStatus.EXPIRED) {
                    Surface(
                        color = semantic.dangerContainer,
                        shape = RoundedCornerShape(50.dp),
                    ) {
                        Text(
                            text = "منتهي الصلاحية",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.onDangerContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                } else {
                    StockStatusBadge(status = medicine.stockStatus)
                }
            }

            // Line 2: Active ingredient / dosage + expiry date
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val subtitle = listOf(medicine.scientificName, medicine.dosageForm)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                    .ifBlank { medicine.category }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                if (medicine.expiryDateMillis != null) {
                    val expColor = when (expiryStatus) {
                        ExpiryStatus.EXPIRED -> semantic.danger
                        ExpiryStatus.EXPIRING_SOON -> semantic.warning
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Text(
                        text = medicine.formattedExpiryDate(),
                        style = MaterialTheme.typography.labelSmall.tabularMono(FontWeight.Medium),
                        color = expColor,
                        maxLines = 1,
                    )
                }
            }

            // Line 3: Available balance + sale price
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "${medicine.quantity}",
                        style = MaterialTheme.typography.bodyMedium.tabularMono(FontWeight.Bold),
                        color = stockColor,
                    )
                    Text(
                        text = medicine.unitLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (trailingAction != null) {
                    trailingAction()
                } else {
                    Text(
                        text = if (medicine.salePrice > 0.0) {
                            formatMoney(medicine.salePrice, currencySymbol)
                        } else {
                            "بدون سعر"
                        },
                        style = MaterialTheme.typography.titleSmall.tabularMono(FontWeight.Bold),
                        color = if (medicine.salePrice > 0.0) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun QuantityStepper(
    quantity: Int,
    maxQuantity: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = MaterialTheme.semanticColors
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(50.dp),
        border = BorderStroke(1.dp, semantic.border),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            IconButton(
                onClick = onDecrement,
                modifier = Modifier.testTag("stepper_decrement"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = "إنقاص الكمية",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = "$quantity",
                style = MaterialTheme.typography.titleMedium.tabularMono(FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            IconButton(
                onClick = onIncrement,
                enabled = quantity < maxQuantity,
                modifier = Modifier.testTag("stepper_increment"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "زيادة الكمية",
                    tint = if (quantity < maxQuantity) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
fun MovementHistoryRow(
    movement: StockMovement,
    modifier: Modifier = Modifier,
) {
    val semantic = MaterialTheme.semanticColors
    val type = movement.movementType
    val (icon, tint, container) = when (type) {
        MovementType.DISPENSE -> Triple(
            Icons.Rounded.ArrowUpward,
            semantic.danger,
            semantic.dangerContainer,
        )
        MovementType.RESTOCK -> Triple(
            Icons.Rounded.ArrowDownward,
            semantic.success,
            semantic.successContainer,
        )
        MovementType.INITIAL -> Triple(
            Icons.Outlined.Inventory2,
            semantic.info,
            semantic.infoContainer,
        )
        MovementType.ADJUSTMENT -> Triple(
            Icons.Rounded.EditNote,
            semantic.warning,
            semantic.warningContainer,
        )
        MovementType.RETURN -> Triple(
            Icons.Rounded.Undo,
            semantic.success,
            semantic.successContainer,
        )
        MovementType.PRICE_CHANGE -> Triple(
            Icons.Rounded.PriceChange,
            semantic.info,
            semantic.infoContainer,
        )
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, semantic.border),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(container),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(19.dp),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = movement.medicineName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${type.labelAr} • ${movement.note.ifBlank { "بدون ملاحظة" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = movement.formattedDateTime(),
                        style = MaterialTheme.typography.labelSmall.tabularMono(FontWeight.Normal),
                        color = MaterialTheme.colorScheme.outline,
                    )
                    if (movement.invoiceNumber.isNotBlank()) {
                        Surface(
                            color = semantic.infoContainer,
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(
                                text = movement.invoiceNumber,
                                style = MaterialTheme.typography.labelSmall.tabularMono(FontWeight.Medium),
                                color = semantic.onInfoContainer,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                val sign = if (movement.quantityDelta > 0) "+" else ""
                Text(
                    text = "$sign${movement.quantityDelta}",
                    style = MaterialTheme.typography.titleMedium.tabularMono(FontWeight.Bold),
                    color = tint,
                )
                Text(
                    text = "${movement.quantityBefore} ← ${movement.quantityAfter}",
                    style = MaterialTheme.typography.labelSmall.tabularMono(FontWeight.Normal),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun EmptyInventoryIllustration(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    actionContent: (@Composable () -> Unit)? = null,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_empty_medicines)
    } else {
        null
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AsyncImage(
            model = R.drawable.img_empty_medicines,
            contentDescription = stringResource(R.string.cd_empty_illustration),
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth(0.68f)
                .aspectRatio(4f / 3f)
                .clip(RoundedCornerShape(24.dp)),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (actionContent != null) {
            Spacer(modifier = Modifier.height(4.dp))
            actionContent()
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.SemiBold,
        )
        if (actionLabel != null && onActionClick != null) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50.dp))
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
