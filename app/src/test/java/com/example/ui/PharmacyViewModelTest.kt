package com.example.ui

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.PharmacyDatabase
import com.example.data.PharmacyRepository
import com.example.data.model.InvoiceStatus
import com.example.data.model.Medicine
import com.example.data.repo.RepoResult
import com.example.ui.state.InventorySort
import com.example.ui.state.ScannerLookupResult
import com.example.ui.state.ScannerMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PharmacyViewModelTest {

    private lateinit var database: PharmacyDatabase
    private lateinit var repository: PharmacyRepository
    private lateinit var viewModel: PharmacyViewModel
    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PharmacyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = PharmacyRepository(database)
        viewModel = PharmacyViewModel(repository)
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    private suspend fun bootstrapAndWaitForAdmin() {
        viewModel.bootstrapAdmin(
            displayName = "المدير",
            username = "admin",
            password = "AdminPass123",
            pharmacyName = "صيدليتي",
            logoPath = "",
        )
        withTimeout(5_000) {
            viewModel.uiState.first { it.hasAdminAccount && it.currentUser?.isAdmin == true }
        }
    }

    @Test
    fun `search filter and FEFO sort update PharmacyUiState reactively`() = runBlocking {
        val collector = launch(Dispatchers.Main) { viewModel.uiState.collect() }
        try {
            bootstrapAndWaitForAdmin()
            val now = System.currentTimeMillis()
            val soon = now + TimeUnit.DAYS.toMillis(20)
            val later = now + TimeUnit.DAYS.toMillis(200)

            assertTrue(
                repository.addMedicine(
                    Medicine(name = "أنسولين", barcode = "111", costPrice = 50.0, salePrice = 80.0, quantity = 10, expiryDateMillis = later),
                ) is RepoResult.Success,
            )
            assertTrue(
                repository.addMedicine(
                    Medicine(name = "فيتامين سي", barcode = "222", costPrice = 10.0, salePrice = 20.0, quantity = 15, expiryDateMillis = soon),
                ) is RepoResult.Success,
            )

            withTimeout(5_000) {
                viewModel.uiState.first { it.allMedicines.size == 2 }
            }

            viewModel.onSortSelected(InventorySort.FEFO_ASC)
            val fefoState = withTimeout(5_000) {
                viewModel.uiState.first { it.selectedSort == InventorySort.FEFO_ASC && it.filteredMedicines.size == 2 }
            }
            assertEquals("فيتامين سي", fefoState.filteredMedicines.first().name)

            viewModel.onSearchQueryChanged("أنسولين")
            val searchState = withTimeout(5_000) {
                viewModel.uiState.first { it.searchQuery == "أنسولين" && it.filteredMedicines.size == 1 }
            }
            assertEquals("111", searchState.filteredMedicines.first().barcode)
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun `continuous DISPENSE scanning adds multiple products without blocking camera`() = runBlocking {
        val collector = launch(Dispatchers.Main) { viewModel.uiState.collect() }
        try {
            bootstrapAndWaitForAdmin()
            assertTrue(
                repository.addMedicine(
                    Medicine(name = "بنادول", barcode = "6281234567890", costPrice = 8.0, salePrice = 14.0, quantity = 6),
                ) is RepoResult.Success,
            )
            assertTrue(
                repository.addMedicine(
                    Medicine(name = "أموكسيسيلين", barcode = "6281234567891", costPrice = 15.0, salePrice = 25.0, quantity = 5),
                ) is RepoResult.Success,
            )
            withTimeout(5_000) {
                viewModel.uiState.first { it.allMedicines.size == 2 }
            }

            viewModel.onScannerModeChanged(ScannerMode.CHECK)
            viewModel.onBarcodeScanned("0000000000000")
            val notFound = withTimeout(5_000) {
                viewModel.uiState.first { it.scannerResult is ScannerLookupResult.NotFound }
            }
            assertEquals("0000000000000", (notFound.scannerResult as ScannerLookupResult.NotFound).barcode)

            // Switch to continuous DISPENSE mode and scan two products back-to-back
            viewModel.onScannerModeChanged(ScannerMode.DISPENSE)
            viewModel.onBarcodeScanned("6281234567890")
            val afterFirst = withTimeout(5_000) {
                viewModel.uiState.first { it.dispenseCart.size == 1 && it.lastScannedFlash != null }
            }
            // Camera must stay completely unblocked (scannerResult == null)
            assertNull(afterFirst.scannerResult)

            viewModel.onBarcodeScanned("6281234567891")
            val afterSecond = withTimeout(5_000) {
                viewModel.uiState.first { it.dispenseCart.size == 2 }
            }
            assertNull(afterSecond.scannerResult)
            assertEquals(2, afterSecond.cartTotalUnits)
            assertEquals(39.0, afterSecond.cartNetTotal, 0.001)
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun `confirmSale opens InvoiceReceiptSheet with cashier name and voidInvoice restores stock`() = runBlocking {
        val collector = launch(Dispatchers.Main) { viewModel.uiState.collect() }
        try {
            bootstrapAndWaitForAdmin()
            val medId = (repository.addMedicine(
                Medicine(name = "كريم جلدي", barcode = "999888", costPrice = 10.0, salePrice = 25.0, quantity = 8),
            ) as RepoResult.Success).value

            val loaded = withTimeout(5_000) {
                viewModel.uiState.first { it.allMedicines.size == 1 }
            }
            val med = loaded.allMedicines.first()

            viewModel.addToDispenseCart(med)
            viewModel.updateCartItemQuantity(med, 3)
            viewModel.onDiscountChanged("5")
            withTimeout(5_000) {
                viewModel.uiState.first { it.cartTotalUnits == 3 && it.cartDiscount == 5.0 }
            }

            viewModel.confirmSaleAndCreateInvoice()
            val afterSale = withTimeout(5_000) {
                viewModel.uiState.first {
                    it.generatedInvoice != null &&
                        it.dispenseCart.isEmpty() &&
                        it.allMedicines.firstOrNull { m -> m.id == medId }?.quantity == 5
                }
            }

            val receipt = afterSale.generatedInvoice!!
            assertEquals(70.0, receipt.invoice.netTotal, 0.001)
            assertEquals("المدير", receipt.invoice.createdByName)
            assertEquals(InvoiceStatus.COMPLETED, receipt.invoice.invoiceStatus)

            viewModel.voidInvoice(receipt.invoice.id, "طلب العميل")
            val afterVoid = withTimeout(5_000) {
                viewModel.uiState.first {
                    it.generatedInvoice?.invoice?.isVoided == true &&
                        it.allMedicines.firstOrNull { m -> m.id == medId }?.quantity == 8
                }
            }
            assertNotNull(afterVoid.generatedInvoice)
            assertEquals(0.0, afterVoid.metrics.totalSalesRevenue, 0.001)
            assertEquals(1, afterVoid.metrics.voidedInvoices)

            viewModel.dismissGeneratedInvoice()
            val dismissed = withTimeout(5_000) {
                viewModel.uiState.first { it.generatedInvoice == null }
            }
            assertNull(dismissed.generatedInvoice)
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun `arabic hamza-insensitive search and expired cart blocking work in ViewModel`() = runBlocking {
        val collector = launch(Dispatchers.Main) { viewModel.uiState.collect() }
        try {
            bootstrapAndWaitForAdmin()
            val expiredTime = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(5)
            repository.addMedicine(
                Medicine(name = "أنسولين", barcode = "INS-1", costPrice = 50.0, salePrice = 80.0, quantity = 10),
            )
            val expiredId = (repository.addMedicine(
                Medicine(name = "كريم منتهي", barcode = "EXP-1", costPrice = 10.0, salePrice = 18.0, quantity = 5, expiryDateMillis = expiredTime),
            ) as RepoResult.Success).value

            val loaded = withTimeout(5_000) { viewModel.uiState.first { it.allMedicines.size == 2 } }
            val expiredMed = loaded.allMedicines.first { it.id == expiredId }

            // Search without hamza must find "أنسولين"
            viewModel.onSearchQueryChanged("انسولين")
            val found = withTimeout(5_000) {
                viewModel.uiState.first { it.searchQuery == "انسولين" && it.filteredMedicines.size == 1 }
            }
            assertEquals("INS-1", found.filteredMedicines.first().barcode)

            // Expired medicine must be blocked both manually and via continuous scanner
            viewModel.addToDispenseCart(expiredMed)
            viewModel.onScannerModeChanged(ScannerMode.DISPENSE)
            viewModel.onBarcodeScanned("EXP-1")
            val afterExpired = withTimeout(5_000) {
                viewModel.uiState.first { it.lastScannedFlash?.isError == true }
            }
            assertTrue(afterExpired.dispenseCart.isEmpty())
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun `dispense cart and remembered username persist across ViewModel recreation`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("test_pharmacy_prefs", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        val vm1 = PharmacyViewModel(repository, prefs)
        val c1 = launch(Dispatchers.Main) { vm1.uiState.collect() }
        try {
            vm1.bootstrapAdmin("المدير", "admin", "AdminPass123", "صيدلية الأمل", "")
            withTimeout(5_000) { vm1.uiState.first { it.currentUser?.isAdmin == true } }

            repository.addMedicine(
                Medicine(name = "باراسيتامول", barcode = "PARA-1", costPrice = 5.0, salePrice = 10.0, quantity = 10),
            )
            val loaded = withTimeout(5_000) { vm1.uiState.first { it.allMedicines.size == 1 } }
            val med = loaded.allMedicines.first()
            vm1.addToDispenseCart(med)
            vm1.updateCartItemQuantity(med, 3)
            vm1.onCustomerNameChanged("أحمد")
            withTimeout(5_000) { vm1.uiState.first { it.cartTotalUnits == 3 && it.customerName == "أحمد" } }
        } finally {
            c1.cancel()
        }

        // Simulate process restart with a brand new ViewModel sharing the same DB & prefs
        val vm2 = PharmacyViewModel(repository, prefs)
        val c2 = launch(Dispatchers.Main) { vm2.uiState.collect() }
        try {
            val restored = withTimeout(5_000) {
                vm2.uiState.first { it.isLoaded && it.allMedicines.size == 1 && it.cartTotalUnits == 3 }
            }
            assertEquals("admin", restored.rememberedUsername)
            assertEquals("أحمد", restored.customerName)
            assertEquals(30.0, restored.cartNetTotal, 0.001)
        } finally {
            c2.cancel()
        }
    }
}
