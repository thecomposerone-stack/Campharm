package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.dao.AuthDao
import com.example.data.dao.InvoiceDao
import com.example.data.dao.MedicineDao
import com.example.data.dao.StockMovementDao
import com.example.data.model.Invoice
import com.example.data.model.InvoiceItem
import com.example.data.model.Medicine
import com.example.data.model.PharmacySettings
import com.example.data.model.StockMovement
import com.example.data.model.UserAccount

@Database(
    entities = [
        Medicine::class,
        StockMovement::class,
        Invoice::class,
        InvoiceItem::class,
        UserAccount::class,
        PharmacySettings::class,
    ],
    version = 4,
    exportSchema = false,
)
abstract class PharmacyDatabase : RoomDatabase() {
    abstract fun medicineDao(): MedicineDao
    abstract fun stockMovementDao(): StockMovementDao
    abstract fun invoiceDao(): InvoiceDao
    abstract fun authDao(): AuthDao

    companion object {
        @Volatile
        private var INSTANCE: PharmacyDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE medicines ADD COLUMN costPrice REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE medicines ADD COLUMN salePrice REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE medicines ADD COLUMN warehouseSection TEXT NOT NULL DEFAULT 'المستودع الرئيسي'")
                db.execSQL("ALTER TABLE medicines ADD COLUMN lastAuditMillis INTEGER")

                db.execSQL("ALTER TABLE stock_movements ADD COLUMN unitPrice REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE stock_movements ADD COLUMN totalValue REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE stock_movements ADD COLUMN invoiceNumber TEXT NOT NULL DEFAULT ''")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `invoices` (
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
                        `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_invoices_invoiceNumber` ON `invoices` (`invoiceNumber`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_invoices_createdAtMillis` ON `invoices` (`createdAtMillis`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `invoice_items` (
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
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_invoice_items_invoiceId` ON `invoice_items` (`invoiceId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_invoice_items_medicineId` ON `invoice_items` (`medicineId`)")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE invoices ADD COLUMN status TEXT NOT NULL DEFAULT 'COMPLETED'")
                db.execSQL("ALTER TABLE invoices ADD COLUMN voidedAtMillis INTEGER")
                db.execSQL("ALTER TABLE invoices ADD COLUMN voidReason TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE invoices ADD COLUMN createdByName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE stock_movements ADD COLUMN createdByName TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `user_accounts` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `username` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `passwordHash` TEXT NOT NULL,
                        `permissionsCsv` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `failedAttempts` INTEGER NOT NULL,
                        `lockedUntilMillis` INTEGER NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        `lastLoginAtMillis` INTEGER
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_user_accounts_username` ON `user_accounts` (`username`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pharmacy_settings` (
                        `id` INTEGER NOT NULL,
                        `pharmacyName` TEXT NOT NULL,
                        `logoPath` TEXT NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
            }
        }

        fun getInstance(context: Context): PharmacyDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PharmacyDatabase::class.java,
                    "pharmacy_erp_offline.db",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
