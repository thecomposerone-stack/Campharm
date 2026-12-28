package com.example.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.repo.RepoResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PharmacyDatabaseMigrationTest {

    private val dbName = "migration_v3_to_v4_test.db"

    @After
    fun tearDown() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `upgrade from installed v3 database to v4 preserves all existing data and adds auth tables`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(dbName)
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        // Create a real v3 SQLite database mirroring the previously installed app
        val sqlite = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        sqlite.execSQL(
            """
            CREATE TABLE `medicines` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `scientificName` TEXT NOT NULL,
                `barcode` TEXT NOT NULL,
                `category` TEXT NOT NULL,
                `dosageForm` TEXT NOT NULL,
                `manufacturer` TEXT NOT NULL,
                `supplier` TEXT NOT NULL,
                `costPrice` REAL NOT NULL,
                `salePrice` REAL NOT NULL,
                `quantity` INTEGER NOT NULL,
                `minThreshold` INTEGER NOT NULL,
                `unitLabel` TEXT NOT NULL,
                `warehouseSection` TEXT NOT NULL,
                `shelfLocation` TEXT NOT NULL,
                `batchNumber` TEXT NOT NULL,
                `expiryDateMillis` INTEGER,
                `lastAuditMillis` INTEGER,
                `notes` TEXT NOT NULL,
                `createdAtMillis` INTEGER NOT NULL,
                `updatedAtMillis` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        sqlite.execSQL("CREATE UNIQUE INDEX `index_medicines_barcode` ON `medicines` (`barcode`)")
        sqlite.execSQL("CREATE INDEX `index_medicines_name` ON `medicines` (`name`)")
        sqlite.execSQL("CREATE INDEX `index_medicines_expiryDateMillis` ON `medicines` (`expiryDateMillis`)")

        sqlite.execSQL(
            """
            CREATE TABLE `stock_movements` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `medicineId` INTEGER NOT NULL,
                `medicineName` TEXT NOT NULL,
                `barcode` TEXT NOT NULL,
                `type` TEXT NOT NULL,
                `quantityDelta` INTEGER NOT NULL,
                `quantityBefore` INTEGER NOT NULL,
                `quantityAfter` INTEGER NOT NULL,
                `unitPrice` REAL NOT NULL,
                `totalValue` REAL NOT NULL,
                `invoiceNumber` TEXT NOT NULL,
                `note` TEXT NOT NULL,
                `timestampMillis` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        sqlite.execSQL("CREATE INDEX `index_stock_movements_medicineId` ON `stock_movements` (`medicineId`)")
        sqlite.execSQL("CREATE INDEX `index_stock_movements_timestampMillis` ON `stock_movements` (`timestampMillis`)")

        sqlite.execSQL(
            """
            CREATE TABLE `invoices` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `invoiceNumber` TEXT NOT NULL,
                `customerName` TEXT NOT NULL,
                `paymentMethod` TEXT NOT NULL,
                `totalUnits` INTEGER NOT NULL,
                `subtotal` REAL NOT NULL,
                `discountAmount` REAL NOT NULL,
                `netTotal` REAL NOT NULL,
                `totalCost` REAL NOT NULL,
                `totalProfit` REAL NOT NULL,
                `note` TEXT NOT NULL,
                `status` TEXT NOT NULL,
                `voidedAtMillis` INTEGER,
                `voidReason` TEXT NOT NULL,
                `createdAtMillis` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        sqlite.execSQL("CREATE UNIQUE INDEX `index_invoices_invoiceNumber` ON `invoices` (`invoiceNumber`)")
        sqlite.execSQL("CREATE INDEX `index_invoices_createdAtMillis` ON `invoices` (`createdAtMillis`)")

        sqlite.execSQL(
            """
            CREATE TABLE `invoice_items` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `invoiceId` INTEGER NOT NULL,
                `medicineId` INTEGER NOT NULL,
                `medicineName` TEXT NOT NULL,
                `barcode` TEXT NOT NULL,
                `unitLabel` TEXT NOT NULL,
                `warehouseSection` TEXT NOT NULL,
                `quantity` INTEGER NOT NULL,
                `unitCostPrice` REAL NOT NULL,
                `unitSalePrice` REAL NOT NULL,
                `lineTotal` REAL NOT NULL,
                `lineProfit` REAL NOT NULL,
                FOREIGN KEY(`invoiceId`) REFERENCES `invoices`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        sqlite.execSQL("CREATE INDEX `index_invoice_items_invoiceId` ON `invoice_items` (`invoiceId`)")
        sqlite.execSQL("CREATE INDEX `index_invoice_items_medicineId` ON `invoice_items` (`medicineId`)")

        // Seed realistic installed v3 user records
        sqlite.execSQL(
            """
            INSERT INTO `medicines` VALUES (
                1, 'باراسيتامول 500', 'Paracetamol', '6281001001', 'مسكنات', 'أقراص',
                'الدوائية', 'مورد الشفاء', 7.5, 12.0, 40, 10, 'علبة',
                'الرفوف الأمامية', 'A-01', 'B-101', 1800000000000, NULL, '', 1700000000000, 1700000000000
            )
            """.trimIndent(),
        )
        sqlite.execSQL(
            """
            INSERT INTO `invoices` VALUES (
                1, 'INV-20261201-001', 'عميل سابق', 'نقدي', 2, 24.0, 0.0, 24.0, 15.0, 9.0,
                'فاتورة قديمة', 'COMPLETED', NULL, '', 1700000000000
            )
            """.trimIndent(),
        )
        sqlite.execSQL(
            """
            INSERT INTO `invoice_items` VALUES (
                1, 1, 1, 'باراسيتامول 500', '6281001001', 'علبة', 'الرفوف الأمامية',
                2, 7.5, 12.0, 24.0, 9.0
            )
            """.trimIndent(),
        )
        sqlite.execSQL(
            """
            INSERT INTO `stock_movements` VALUES (
                1, 1, 'باراسيتامول 500', '6281001001', 'DISPENSE', -2, 42, 40,
                12.0, 24.0, 'INV-20261201-001', 'بيع قديم', 1700000000000
            )
            """.trimIndent(),
        )
        sqlite.version = 3
        sqlite.close()

        // Open with Room v4 + MIGRATION_3_4
        val roomDb = Room.databaseBuilder(context, PharmacyDatabase::class.java, dbName)
            .addMigrations(PharmacyDatabase.MIGRATION_3_4)
            .allowMainThreadQueries()
            .build()

        try {
            val repo = PharmacyRepository(roomDb)

            // Existing records must survive untouched
            val meds = roomDb.medicineDao().getAllMedicinesSnapshot()
            assertEquals(1, meds.size)
            assertEquals("باراسيتامول 500", meds.first().name)
            assertEquals(40, meds.first().quantity)

            val invoices = roomDb.invoiceDao().getAllInvoicesSnapshot()
            assertEquals(1, invoices.size)
            assertEquals("INV-20261201-001", invoices.first().invoice.invoiceNumber)
            assertEquals("", invoices.first().invoice.createdByName)
            assertEquals(1, invoices.first().items.size)

            val movements = roomDb.stockMovementDao().getAllMovementsSnapshot()
            assertEquals(1, movements.size)
            assertEquals("", movements.first().createdByName)

            // New auth tables must be ready on the upgraded DB
            assertFalse(repo.hasAdminAccount.first())
            val adminRes = repo.auth.bootstrapAdminAccount(
                displayName = "المدير",
                username = "admin",
                password = "UpgradePass123",
                pharmacyName = "صيدليتي بعد التحديث",
            )
            assertTrue(adminRes is RepoResult.Success)
            assertTrue(repo.hasAdminAccount.first())
        } finally {
            roomDb.close()
        }
    }

    @Test
    fun `upgrade from installed v1 database through v2 and v3 to v4 succeeds without schema crash`() = runBlocking {
        val v1DbName = "migration_v1_to_v4_test.db"
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(v1DbName)
        val dbFile = context.getDatabasePath(v1DbName)
        dbFile.parentFile?.mkdirs()

        val sqlite = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        sqlite.execSQL(
            """
            CREATE TABLE `medicines` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `scientificName` TEXT NOT NULL,
                `barcode` TEXT NOT NULL,
                `category` TEXT NOT NULL,
                `dosageForm` TEXT NOT NULL,
                `manufacturer` TEXT NOT NULL,
                `supplier` TEXT NOT NULL,
                `quantity` INTEGER NOT NULL,
                `minThreshold` INTEGER NOT NULL,
                `unitLabel` TEXT NOT NULL,
                `shelfLocation` TEXT NOT NULL,
                `batchNumber` TEXT NOT NULL,
                `expiryDateMillis` INTEGER,
                `notes` TEXT NOT NULL,
                `createdAtMillis` INTEGER NOT NULL,
                `updatedAtMillis` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        sqlite.execSQL("CREATE UNIQUE INDEX `index_medicines_barcode` ON `medicines` (`barcode`)")
        sqlite.execSQL("CREATE INDEX `index_medicines_name` ON `medicines` (`name`)")
        sqlite.execSQL("CREATE INDEX `index_medicines_expiryDateMillis` ON `medicines` (`expiryDateMillis`)")
        sqlite.execSQL(
            """
            CREATE TABLE `stock_movements` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `medicineId` INTEGER NOT NULL,
                `medicineName` TEXT NOT NULL,
                `barcode` TEXT NOT NULL,
                `type` TEXT NOT NULL,
                `quantityDelta` INTEGER NOT NULL,
                `quantityBefore` INTEGER NOT NULL,
                `quantityAfter` INTEGER NOT NULL,
                `note` TEXT NOT NULL,
                `timestampMillis` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        sqlite.execSQL("CREATE INDEX `index_stock_movements_medicineId` ON `stock_movements` (`medicineId`)")
        sqlite.execSQL("CREATE INDEX `index_stock_movements_timestampMillis` ON `stock_movements` (`timestampMillis`)")
        sqlite.execSQL(
            """
            INSERT INTO `medicines` VALUES (
                1, 'أموكسيسيلين', 'Amoxicillin', '6281001099', 'مضادات', 'كبسولات',
                'الحكمة', 'مورد', 12, 5, 'علبة', 'B-02', 'X-1', NULL, '', 1700000000000, 1700000000000
            )
            """.trimIndent(),
        )
        sqlite.version = 1
        sqlite.close()

        val roomDb = Room.databaseBuilder(context, PharmacyDatabase::class.java, v1DbName)
            .addMigrations(
                PharmacyDatabase.MIGRATION_1_2,
                PharmacyDatabase.MIGRATION_2_3,
                PharmacyDatabase.MIGRATION_3_4,
            )
            .allowMainThreadQueries()
            .build()

        try {
            val meds = roomDb.medicineDao().getAllMedicinesSnapshot()
            assertEquals(1, meds.size)
            assertEquals("أموكسيسيلين", meds.first().name)
            assertEquals(0.0, meds.first().salePrice, 0.001)
            assertEquals("المستودع الرئيسي", meds.first().warehouseSection)
            assertEquals(0, roomDb.invoiceDao().getAllInvoicesSnapshot().size)
        } finally {
            roomDb.close()
            context.deleteDatabase(v1DbName)
        }
    }
}

