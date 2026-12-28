package com.example.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.InvoiceStatus
import com.example.data.model.Medicine
import com.example.data.model.MovementType
import com.example.data.model.PaymentMethod
import com.example.data.repo.DispenseRequestItem
import com.example.data.repo.RepoResult
import com.example.ui.state.computeMetricsAndAnalytics
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PharmacyDatabaseRobolectricTest {

    private lateinit var database: PharmacyDatabase
    private lateinit var repository: PharmacyRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PharmacyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = PharmacyRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `insert medicine rejects duplicate barcode and creates initial stock movement`() = runBlocking {
        val med = Medicine(
            name = "باراسيتامول 500",
            barcode = "6281000000011",
            costPrice = 7.0,
            salePrice = 12.0,
            quantity = 20,
            minThreshold = 5,
        )
        val first = repository.addMedicine(med)
        assertTrue(first is RepoResult.Success)

        val duplicate = repository.addMedicine(med.copy(name = "نسخة مكررة"))
        assertTrue(duplicate is RepoResult.Error)

        val movements = repository.allMovements.first()
        assertEquals(1, movements.size)
        assertEquals(MovementType.INITIAL, movements.first().movementType)
        assertEquals(20, movements.first().quantityAfter)
    }

    @Test
    fun `confirmSaleAndCreateInvoice rolls back atomically when any line has insufficient stock`() = runBlocking {
        val id1 = (repository.addMedicine(
            Medicine(name = "دواء أ", barcode = "BAR-A", costPrice = 10.0, salePrice = 20.0, quantity = 10),
        ) as RepoResult.Success).value
        val id2 = (repository.addMedicine(
            Medicine(name = "دواء ب", barcode = "BAR-B", costPrice = 15.0, salePrice = 25.0, quantity = 2),
        ) as RepoResult.Success).value

        val saleResult = repository.confirmSaleAndCreateInvoice(
            items = listOf(
                DispenseRequestItem(id1, 3),
                DispenseRequestItem(id2, 5), // exceeds available stock (2)
            ),
            customerName = "عميل اختبار",
            paymentMethod = PaymentMethod.CASH,
        )

        assertTrue(saleResult is RepoResult.Error)
        // Stock for item 1 must remain completely untouched
        assertEquals(10, database.medicineDao().getMedicineById(id1)?.quantity)
        assertEquals(2, database.medicineDao().getMedicineById(id2)?.quantity)
        // No invoice and no dispense movements should exist
        assertEquals(0, database.invoiceDao().getInvoiceCount())
        val dispenseMovements = database.stockMovementDao().getAllMovementsSnapshot()
            .filter { it.movementType == MovementType.DISPENSE }
        assertTrue(dispenseMovements.isEmpty())
    }

    @Test
    fun `confirmSaleAndCreateInvoice blocks expired sale when allowExpiredSale is false`() = runBlocking {
        val expiredTime = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(5)
        val medId = (repository.addMedicine(
            Medicine(
                name = "دواء منتهي",
                barcode = "BAR-EXP",
                costPrice = 5.0,
                salePrice = 10.0,
                quantity = 8,
                expiryDateMillis = expiredTime,
            ),
        ) as RepoResult.Success).value

        val result = repository.confirmSaleAndCreateInvoice(
            items = listOf(DispenseRequestItem(medId, 1)),
            allowExpiredSale = false,
        )

        assertTrue(result is RepoResult.Error)
        assertEquals(8, database.medicineDao().getMedicineById(medId)?.quantity)
        assertEquals(0, database.invoiceDao().getInvoiceCount())
    }

    @Test
    fun `confirmSaleAndCreateInvoice and voidInvoice keep stock movements and analytics consistent`() = runBlocking {
        val medId = (repository.addMedicine(
            Medicine(name = "أموكسيسيلين", barcode = "BAR-AMX", costPrice = 10.0, salePrice = 20.0, quantity = 15),
        ) as RepoResult.Success).value

        val sale = repository.confirmSaleAndCreateInvoice(
            items = listOf(DispenseRequestItem(medId, 4)),
            customerName = "أحمد",
            discountAmount = 10.0,
        )
        assertTrue(sale is RepoResult.Success)
        val created = (sale as RepoResult.Success).value

        // Verify relation query from DB
        val loaded = database.invoiceDao().getInvoiceWithItemsById(created.invoice.id)
        assertNotNull(loaded)
        assertEquals(1, loaded!!.items.size)
        assertEquals(80.0, loaded.invoice.subtotal, 0.001)
        assertEquals(70.0, loaded.invoice.netTotal, 0.001)
        assertEquals(30.0, loaded.invoice.totalProfit, 0.001)
        assertEquals(11, database.medicineDao().getMedicineById(medId)?.quantity)

        // Void/return the invoice
        val voidedRes = repository.voidInvoice(created.invoice.id, "إرجاع عميل")
        assertTrue(voidedRes is RepoResult.Success)
        val voided = (voidedRes as RepoResult.Success).value
        assertEquals(InvoiceStatus.VOIDED, voided.invoice.invoiceStatus)
        assertEquals(15, database.medicineDao().getMedicineById(medId)?.quantity)

        // Double void must be rejected
        assertTrue(repository.voidInvoice(created.invoice.id, "تكرار") is RepoResult.Error)

        // Return audit movement must be recorded
        val returnMoves = database.stockMovementDao().getAllMovementsSnapshot()
            .filter { it.movementType == MovementType.RETURN }
        assertEquals(1, returnMoves.size)
        assertEquals(4, returnMoves.first().quantityDelta)

        // Voided invoice must be excluded from revenue/profit analytics
        val meds = database.medicineDao().getAllMedicinesSnapshot()
        val invoices = database.invoiceDao().getAllInvoicesSnapshot()
        val (metrics, _) = computeMetricsAndAnalytics(meds, invoices)
        assertEquals(0.0, metrics.totalSalesRevenue, 0.001)
        assertEquals(0.0, metrics.totalSalesProfit, 0.001)
        assertEquals(0, metrics.totalInvoices)
        assertEquals(1, metrics.voidedInvoices)
    }

    @Test
    fun `updateMedicine logs PRICE_CHANGE and adjustStock logs ADJUSTMENT with lastAuditMillis`() = runBlocking {
        val medId = (repository.addMedicine(
            Medicine(name = "أوميبرازول", barcode = "BAR-OMP", costPrice = 10.0, salePrice = 18.0, quantity = 12),
        ) as RepoResult.Success).value
        val original = database.medicineDao().getMedicineById(medId)!!

        val updateRes = repository.updateMedicine(original.copy(costPrice = 12.0, salePrice = 22.0))
        assertTrue(updateRes is RepoResult.Success)

        val priceChanges = database.stockMovementDao().getAllMovementsSnapshot()
            .filter { it.movementType == MovementType.PRICE_CHANGE }
        assertEquals(1, priceChanges.size)

        val adjustRes = repository.adjustStock(medId, newQuantity = 9, note = "جرد أسبوعي")
        assertTrue(adjustRes is RepoResult.Success)
        val afterAudit = database.medicineDao().getMedicineById(medId)!!
        assertEquals(9, afterAudit.quantity)
        assertNotNull(afterAudit.lastAuditMillis)

        val adjustments = database.stockMovementDao().getAllMovementsSnapshot()
            .filter { it.movementType == MovementType.ADJUSTMENT }
        assertEquals(1, adjustments.size)
        assertEquals(-3, adjustments.first().quantityDelta)
    }

    @Test
    fun `backup and restore round-trips all records without duplication and rejects tampered files`() = runBlocking {
        val medId = (repository.addMedicine(
            Medicine(name = "فيتامين د", barcode = "BAR-VD", costPrice = 20.0, salePrice = 35.0, quantity = 10),
        ) as RepoResult.Success).value
        assertTrue(
            repository.confirmSaleAndCreateInvoice(
                items = listOf(DispenseRequestItem(medId, 2)),
                customerName = "سارة",
            ) is RepoResult.Success,
        )

        val originalMeds = database.medicineDao().getAllMedicinesSnapshot()
        val originalInvoices = database.invoiceDao().getAllInvoicesSnapshot()
        val originalMovements = database.stockMovementDao().getAllMovementsSnapshot()

        val backupRes = repository.createBackupJsonString()
        assertTrue(backupRes is RepoResult.Success)
        val backupJson = (backupRes as RepoResult.Success).value

        // Tampered backup must be rejected without touching existing database rows
        val tampered = JSONObject(backupJson).apply {
            put("payload", getString("payload").replace("فيتامين د", "بيانات مزورة"))
        }.toString()
        assertTrue(repository.restoreFromBackupJson(tampered) is RepoResult.Error)
        assertEquals(originalMeds.size, database.medicineDao().getMedicinesCount())

        // Clear DB and restore cleanly
        database.invoiceDao().deleteAllInvoices()
        database.stockMovementDao().deleteAllMovements()
        database.medicineDao().deleteAllMedicines()
        assertEquals(0, database.medicineDao().getMedicinesCount())

        val restoreRes = repository.restoreFromBackupJson(backupJson)
        assertTrue(restoreRes is RepoResult.Success)
        val summary = (restoreRes as RepoResult.Success).value
        assertEquals(originalMeds.size, summary.medicinesCount)
        assertEquals(originalInvoices.size, summary.invoicesCount)
        assertEquals(originalMovements.size, summary.movementsCount)

        // Restore again must replace atomically with zero duplication
        val secondRestore = repository.restoreFromBackupJson(backupJson)
        assertTrue(secondRestore is RepoResult.Success)
        assertEquals(originalMeds.size, database.medicineDao().getMedicinesCount())
        assertEquals(originalInvoices.size, database.invoiceDao().getInvoiceCount())
        assertEquals(originalMovements.size, database.stockMovementDao().getAllMovementsSnapshot().size)
        val restoredInvoice = database.invoiceDao().getAllInvoicesSnapshot().first()
        assertEquals(originalInvoices.first().items.size, restoredInvoice.items.size)
        assertEquals(originalInvoices.first().invoice.netTotal, restoredInvoice.invoice.netTotal, 0.001)
    }

    @Test
    fun `confirmSale blocks expired medicines by default and aborts on price snapshot mismatch`() = runBlocking {
        val expiredTime = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(3)
        val expiredId = (repository.addMedicine(
            Medicine(name = "منتهي افتراضي", barcode = "EXP-DEF", costPrice = 5.0, salePrice = 10.0, quantity = 6, expiryDateMillis = expiredTime),
        ) as RepoResult.Success).value
        assertTrue(
            repository.confirmSaleAndCreateInvoice(items = listOf(DispenseRequestItem(expiredId, 1))) is RepoResult.Error,
        )

        val validId = (repository.addMedicine(
            Medicine(name = "دواء مسعّر", barcode = "PRICE-CHK", costPrice = 10.0, salePrice = 25.0, quantity = 10),
        ) as RepoResult.Success).value
        val mismatchRes = repository.confirmSaleAndCreateInvoice(
            items = listOf(DispenseRequestItem(validId, 2, expectedUnitSalePrice = 20.0)),
        )
        assertTrue(mismatchRes is RepoResult.Error)
        assertEquals(10, database.medicineDao().getMedicineById(validId)?.quantity)
        assertEquals(0, database.invoiceDao().getInvoiceCount())
    }

    @Test
    fun `cashier without APPLY_DISCOUNT cannot apply invoice discount and invoice numbers increment`() = runBlocking {
        val admin = (repository.auth.bootstrapAdminAccount("مدير", "admin", "AdminPass123", "صيدلية الشفاء", "") as RepoResult.Success).value
        val cashier = (repository.auth.createStaffAccount(
            actor = admin,
            displayName = "كاشير",
            username = "cashier1",
            password = "CashierPass123",
            role = com.example.domain.UserRole.CASHIER,
            permissions = com.example.domain.PermissionsHelper.defaultPermissionsFor(com.example.domain.UserRole.CASHIER),
        ) as RepoResult.Success).value

        val medId = (repository.addMedicine(
            Medicine(name = "دواء اختبار", barcode = "SEQ-1", costPrice = 5.0, salePrice = 20.0, quantity = 20),
        ) as RepoResult.Success).value

        val denied = repository.confirmSaleAndCreateInvoice(
            items = listOf(DispenseRequestItem(medId, 2, expectedUnitSalePrice = 20.0)),
            discountAmount = 5.0,
            actor = cashier,
        )
        assertTrue(denied is RepoResult.Error)

        val inv1 = (repository.confirmSaleAndCreateInvoice(
            items = listOf(DispenseRequestItem(medId, 1, expectedUnitSalePrice = 20.0)),
            actor = cashier,
        ) as RepoResult.Success).value
        val inv2 = (repository.confirmSaleAndCreateInvoice(
            items = listOf(DispenseRequestItem(medId, 1, expectedUnitSalePrice = 20.0)),
            discountAmount = 2.0,
            actor = admin,
        ) as RepoResult.Success).value

        assertTrue(inv1.invoice.invoiceNumber.endsWith("-001"))
        assertTrue(inv2.invoice.invoiceNumber.endsWith("-002"))
    }

    @Test
    fun `backup preview inspects counts and pharmacyName without leaking password hashes`() = runBlocking {
        repository.auth.bootstrapAdminAccount("مدير", "admin", "AdminPass123", "صيدلية النور", "")
        repository.addMedicine(
            Medicine(name = "فيتامين ب", barcode = "VB-1", costPrice = 10.0, salePrice = 18.0, quantity = 10),
        )
        val backupJson = (repository.createBackupJsonString() as RepoResult.Success).value
        assertTrue(!backupJson.contains("passwordHash"))
        assertTrue(!backupJson.contains("AdminPass123"))

        val preview = (repository.inspectBackupJson(backupJson) as RepoResult.Success).value
        assertEquals(1, preview.medicinesCount)
        assertEquals(0, preview.invoicesCount)
        assertEquals("صيدلية النور", preview.pharmacyName)
        assertTrue(preview.exportedAtMillis > 0L)
    }
}
