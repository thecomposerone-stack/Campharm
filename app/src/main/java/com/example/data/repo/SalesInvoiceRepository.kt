package com.example.data.repo

import androidx.room.withTransaction
import com.example.data.PharmacyDatabase
import com.example.data.model.Invoice
import com.example.data.model.InvoiceItem
import com.example.data.model.InvoiceStatus
import com.example.data.model.InvoiceWithItems
import com.example.data.model.Medicine
import com.example.data.model.MovementType
import com.example.data.model.PaymentMethod
import com.example.data.model.StockMovement
import com.example.domain.DeductionResult
import com.example.domain.InventoryRules
import com.example.domain.InvoiceCalculator
import com.example.domain.InvoiceLineInput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SalesInvoiceRepository(
    private val database: PharmacyDatabase,
) {
    private val medicineDao = database.medicineDao()
    private val movementDao = database.stockMovementDao()
    private val invoiceDao = database.invoiceDao()

    val allInvoices: Flow<List<InvoiceWithItems>> = invoiceDao.observeAllInvoicesWithItems()

    suspend fun confirmSaleAndCreateInvoice(
        items: List<DispenseRequestItem>,
        customerName: String = "",
        paymentMethod: PaymentMethod = PaymentMethod.CASH,
        discountAmount: Double = 0.0,
        taxRatePercent: Double = 0.0,
        note: String = "",
        allowExpiredSale: Boolean = false,
        actorName: String = "",
    ): RepoResult<InvoiceWithItems> = withContext(Dispatchers.IO) {
        if (items.isEmpty()) {
            return@withContext RepoResult.Error("سلة البيع فارغة")
        }
        if (discountAmount < 0.0 || !discountAmount.isFinite()) {
            return@withContext RepoResult.Error("قيمة الخصم غير صالحة")
        }
        return@withContext try {
            val now = System.currentTimeMillis()
            val cleanNote = note.trim().ifEmpty { "فاتورة بيع وصرف من المخزون" }
            val resultInvoice = database.withTransaction {
                val datePart = SimpleDateFormat("yyyyMMdd", Locale.ENGLISH).format(Date(now))
                val prefix = "INV-$datePart-"
                val latestNumber = invoiceDao.getLatestInvoiceNumberWithPrefix(prefix)
                val lastSeq = latestNumber?.removePrefix(prefix)?.toIntOrNull() ?: 0
                val candidateNumber = "$prefix${(lastSeq + 1).toString().padStart(3, '0')}"

                // Step 1: validate EVERY item against InventoryRules and price snapshot before mutating anything
                val validatedMeds = mutableListOf<Pair<Medicine, Int>>()
                for (req in items) {
                    val current = medicineDao.getMedicineById(req.medicineId)
                        ?: throw IllegalStateException("أحد الأصناف غير موجود في المخزون")
                    if (req.expectedUnitSalePrice != null &&
                        kotlin.math.abs(current.salePrice - req.expectedUnitSalePrice) > 0.009
                    ) {
                        throw IllegalStateException(
                            "تغيّر سعر ${current.name} قبل الحفظ — يرجى مراجعة السلة وتأكيد الفاتورة مجدداً",
                        )
                    }
                    when (
                        val check = InventoryRules.validateDeduction(
                            medicineName = current.name,
                            availableQuantity = current.quantity,
                            requestedQuantity = req.quantity,
                            expiryDateMillis = current.expiryDateMillis,
                            nowMillis = now,
                            allowExpiredSale = allowExpiredSale,
                        )
                    ) {
                        is DeductionResult.Allowed -> validatedMeds.add(current to req.quantity)
                        is DeductionResult.Rejected -> throw IllegalStateException(check.reason)
                    }
                }

                // Step 2: calculate totals using pure domain InvoiceCalculator and verify discount bounds
                val rawSubtotal = validatedMeds.sumOf { (med, qty) ->
                    InvoiceCalculator.calculateLineTotal(med.salePrice, qty)
                }
                if (discountAmount > rawSubtotal + 0.009) {
                    throw IllegalStateException("قيمة الخصم أكبر من إجمالي الفاتورة")
                }
                val calc = InvoiceCalculator.calculateTotals(
                    lines = validatedMeds.map { (med, qty) ->
                        InvoiceLineInput(qty, med.costPrice, med.salePrice)
                    },
                    discountAmount = discountAmount,
                    taxRatePercent = taxRatePercent,
                )

                val invoice = Invoice(
                    invoiceNumber = candidateNumber,
                    customerName = customerName.trim(),
                    paymentMethod = paymentMethod.labelAr,
                    totalUnits = calc.totalUnits,
                    subtotal = calc.subtotal,
                    discountAmount = calc.discountAmount,
                    netTotal = calc.netTotal,
                    totalCost = calc.totalCost,
                    totalProfit = calc.totalProfit,
                    note = cleanNote,
                    status = InvoiceStatus.COMPLETED.name,
                    createdByName = actorName,
                    createdAtMillis = now,
                )
                val invoiceId = invoiceDao.insertInvoice(invoice)

                // Step 3: deduct stock, insert line items, and log audit movements atomically
                val invoiceItems = mutableListOf<InvoiceItem>()
                for ((med, qty) in validatedMeds) {
                    val newQty = med.quantity - qty
                    medicineDao.updateQuantity(med.id, newQty, now)

                    val lineTotal = InvoiceCalculator.calculateLineTotal(med.salePrice, qty)
                    val lineProfit = InvoiceCalculator.calculateLineProfit(med.costPrice, med.salePrice, qty)
                    invoiceItems.add(
                        InvoiceItem(
                            invoiceId = invoiceId,
                            medicineId = med.id,
                            medicineName = med.name,
                            barcode = med.barcode,
                            unitLabel = med.unitLabel,
                            warehouseSection = med.warehouseSection,
                            quantity = qty,
                            unitCostPrice = med.costPrice,
                            unitSalePrice = med.salePrice,
                            lineTotal = lineTotal,
                            lineProfit = lineProfit,
                        ),
                    )
                    movementDao.insertMovement(
                        StockMovement(
                            medicineId = med.id,
                            medicineName = med.name,
                            barcode = med.barcode,
                            type = MovementType.DISPENSE.name,
                            quantityDelta = -qty,
                            quantityBefore = med.quantity,
                            quantityAfter = newQty,
                            unitPrice = med.salePrice,
                            totalValue = lineTotal,
                            invoiceNumber = candidateNumber,
                            note = "$cleanNote • $candidateNumber",
                            createdByName = actorName,
                            timestampMillis = now,
                        ),
                    )
                }

                invoiceDao.insertInvoiceItems(invoiceItems)
                InvoiceWithItems(
                    invoice = invoice.copy(id = invoiceId),
                    items = invoiceItems,
                )
            }
            RepoResult.Success(resultInvoice)
        } catch (e: Exception) {
            RepoResult.Error(e.localizedMessage ?: "تعذر إنشاء الفاتورة")
        }
    }

    /**
     * Atomically voids/returns an invoice: restores warehouse stock for every item,
     * records RETURN audit movements, and marks the invoice VOIDED without deleting history.
     */
    suspend fun voidInvoice(
        invoiceId: Long,
        reason: String = "",
        actorName: String = "",
    ): RepoResult<InvoiceWithItems> = withContext(Dispatchers.IO) {
        return@withContext try {
            val now = System.currentTimeMillis()
            val cleanReason = reason.trim().ifEmpty { "إرجاع / إلغاء فاتورة" }
            val updated = database.withTransaction {
                val existing = invoiceDao.getInvoiceWithItemsById(invoiceId)
                    ?: throw IllegalStateException("الفاتورة غير موجودة")
                if (existing.invoice.isVoided) {
                    throw IllegalStateException("هذه الفاتورة ملغاة مسبقاً")
                }

                invoiceDao.markInvoiceVoided(
                    invoiceId = invoiceId,
                    status = InvoiceStatus.VOIDED.name,
                    voidedAt = now,
                    reason = cleanReason,
                )

                for (item in existing.items) {
                    val med = medicineDao.getMedicineById(item.medicineId)
                    if (med != null) {
                        val newQty = med.quantity + item.quantity
                        medicineDao.updateQuantity(med.id, newQty, now)
                        movementDao.insertMovement(
                            StockMovement(
                                medicineId = med.id,
                                medicineName = med.name,
                                barcode = med.barcode,
                                type = MovementType.RETURN.name,
                                quantityDelta = item.quantity,
                                quantityBefore = med.quantity,
                                quantityAfter = newQty,
                                unitPrice = item.unitSalePrice,
                                totalValue = item.lineTotal,
                                invoiceNumber = existing.invoice.invoiceNumber,
                                note = "$cleanReason • ${existing.invoice.invoiceNumber}",
                                createdByName = actorName,
                                timestampMillis = now,
                            ),
                        )
                    } else {
                        // Medicine was deleted later; still keep audit record
                        movementDao.insertMovement(
                            StockMovement(
                                medicineId = item.medicineId,
                                medicineName = item.medicineName,
                                barcode = item.barcode,
                                type = MovementType.RETURN.name,
                                quantityDelta = item.quantity,
                                quantityBefore = 0,
                                quantityAfter = 0,
                                unitPrice = item.unitSalePrice,
                                totalValue = item.lineTotal,
                                invoiceNumber = existing.invoice.invoiceNumber,
                                note = "$cleanReason (صنف محذوف مسبقاً)",
                                createdByName = actorName,
                                timestampMillis = now,
                            ),
                        )
                    }
                }

                invoiceDao.getInvoiceWithItemsById(invoiceId)
                    ?: throw IllegalStateException("تعذر تحديث حالة الفاتورة")
            }
            RepoResult.Success(updated)
        } catch (e: Exception) {
            RepoResult.Error(e.localizedMessage ?: "تعذر إلغاء الفاتورة")
        }
    }
}
