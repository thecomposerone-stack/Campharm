package com.example.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.data.model.Invoice
import com.example.data.model.InvoiceItem
import com.example.data.model.InvoiceWithItems
import kotlinx.coroutines.flow.Flow

@Dao
interface InvoiceDao {
    @Transaction
    @Query("SELECT * FROM invoices ORDER BY createdAtMillis DESC")
    fun observeAllInvoicesWithItems(): Flow<List<InvoiceWithItems>>

    @Transaction
    @Query("SELECT * FROM invoices WHERE id = :id LIMIT 1")
    suspend fun getInvoiceWithItemsById(id: Long): InvoiceWithItems?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertInvoice(invoice: Invoice): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInvoiceItems(items: List<InvoiceItem>)

    @Query(
        "UPDATE invoices SET status = :status, voidedAtMillis = :voidedAt, voidReason = :reason WHERE id = :invoiceId",
    )
    suspend fun markInvoiceVoided(
        invoiceId: Long,
        status: String,
        voidedAt: Long,
        reason: String,
    )

    @Query("SELECT COUNT(*) FROM invoices")
    suspend fun getInvoiceCount(): Int

    @Query("SELECT invoiceNumber FROM invoices WHERE invoiceNumber LIKE :prefix || '%' ORDER BY LENGTH(invoiceNumber) DESC, invoiceNumber DESC LIMIT 1")
    suspend fun getLatestInvoiceNumberWithPrefix(prefix: String): String?

    @Transaction
    @Query("SELECT * FROM invoices ORDER BY createdAtMillis DESC")
    suspend fun getAllInvoicesSnapshot(): List<InvoiceWithItems>

    @Query("DELETE FROM invoices")
    suspend fun deleteAllInvoices()
}
