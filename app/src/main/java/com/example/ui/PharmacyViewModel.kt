package com.example.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.PharmacyRepository
import com.example.data.model.ExpiryStatus
import com.example.data.model.InvoiceWithItems
import com.example.data.model.Medicine
import com.example.data.model.MovementType
import com.example.data.model.PaymentMethod
import com.example.data.model.StockStatus
import com.example.data.repo.DispenseRequestItem
import com.example.data.repo.RepoResult
import com.example.domain.InventoryRules
import com.example.ui.state.DispenseCartItem
import com.example.ui.state.InventoryFilter
import com.example.ui.state.InventorySort
import com.example.ui.state.MovementFilter
import com.example.ui.state.PharmacyUiState
import com.example.ui.state.ScannerLookupResult
import com.example.ui.state.ScannerMode
import com.example.ui.state.computeMetricsAndAnalytics
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

sealed interface PharmacyUiEvent {
    data class ShowMessage(val message: String, val isError: Boolean = false) : PharmacyUiEvent
    data class OpenAddMedicineWithBarcode(val barcode: String) : PharmacyUiEvent
    data class ShareCsvFile(val file: File, val title: String) : PharmacyUiEvent
    data class ShareInvoiceText(val text: String, val invoiceNumber: String) : PharmacyUiEvent
    data class SaveBackupJson(val suggestedName: String, val jsonContent: String) : PharmacyUiEvent
    data object InvoiceCompletedHaptic : PharmacyUiEvent
}

private data class LocalControlsState(
    val currencySymbol: String = "ر.س",
    val searchQuery: String = "",
    val invoiceSearchQuery: String = "",
    val selectedFilter: InventoryFilter = InventoryFilter.ALL,
    val selectedSort: InventorySort = InventorySort.UPDATED_DESC,
    val movementFilter: MovementFilter = MovementFilter.ALL,
    val dispenseQuantities: Map<Long, Int> = emptyMap(),
    val customerName: String = "",
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val discountText: String = "",
    val dispenseNote: String = "",
    val scannerMode: ScannerMode = ScannerMode.CHECK,
    val scannerResult: ScannerLookupResult? = null,
    val generatedInvoice: InvoiceWithItems? = null,
)

class PharmacyViewModel(
    private val repository: PharmacyRepository,
    private val prefs: SharedPreferences? = null,
) : ViewModel() {

    private val controls = MutableStateFlow(
        LocalControlsState(
            currencySymbol = prefs?.getString(KEY_CURRENCY, "ر.س") ?: "ر.س",
        ),
    )

    private val _events = MutableSharedFlow<PharmacyUiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<PharmacyUiEvent> = _events.asSharedFlow()

    val uiState: StateFlow<PharmacyUiState> = combine(
        repository.allMedicines,
        repository.allMovements,
        repository.allInvoices,
        controls,
    ) { medicines, movements, invoices, ctrl ->
        val now = System.currentTimeMillis()
        val (metrics, analytics) = computeMetricsAndAnalytics(medicines, invoices, now)

        val query = ctrl.searchQuery.trim().lowercase()
        val filtered = medicines
            .filter { med ->
                val matchesQuery = query.isEmpty() ||
                    med.name.lowercase().contains(query) ||
                    med.scientificName.lowercase().contains(query) ||
                    med.barcode.lowercase().contains(query) ||
                    med.batchNumber.lowercase().contains(query) ||
                    med.shelfLocation.lowercase().contains(query) ||
                    med.warehouseSection.lowercase().contains(query) ||
                    med.category.lowercase().contains(query)

                val matchesFilter = when (ctrl.selectedFilter) {
                    InventoryFilter.ALL -> true
                    InventoryFilter.IN_STOCK -> InventoryRules.classifyStockStatus(med.quantity, med.minThreshold) == StockStatus.IN_STOCK
                    InventoryFilter.LOW_STOCK -> InventoryRules.classifyStockStatus(med.quantity, med.minThreshold) == StockStatus.LOW_STOCK
                    InventoryFilter.OUT_OF_STOCK -> InventoryRules.classifyStockStatus(med.quantity, med.minThreshold) == StockStatus.OUT_OF_STOCK
                    InventoryFilter.EXPIRING_SOON -> InventoryRules.classifyExpiryStatus(med.expiryDateMillis, now) == ExpiryStatus.EXPIRING_SOON
                    InventoryFilter.EXPIRED -> InventoryRules.classifyExpiryStatus(med.expiryDateMillis, now) == ExpiryStatus.EXPIRED
                }
                matchesQuery && matchesFilter
            }
            .let { list ->
                when (ctrl.selectedSort) {
                    InventorySort.UPDATED_DESC -> list.sortedByDescending { it.updatedAtMillis }
                    InventorySort.FEFO_ASC -> InventoryRules.sortByFefo(list)
                    InventorySort.NAME_ASC -> list.sortedBy { it.name.lowercase() }
                    InventorySort.QTY_ASC -> list.sortedBy { it.quantity }
                    InventorySort.PRICE_DESC -> list.sortedByDescending { it.salePrice }
                }
            }

        val invQuery = ctrl.invoiceSearchQuery.trim().lowercase()
        val filteredInvoices = invoices.filter { iw ->
            invQuery.isEmpty() ||
                iw.invoice.invoiceNumber.lowercase().contains(invQuery) ||
                iw.invoice.customerName.lowercase().contains(invQuery) ||
                iw.invoice.paymentMethod.lowercase().contains(invQuery) ||
                iw.items.any { it.medicineName.lowercase().contains(invQuery) }
        }

        val alerts = InventoryRules.buildPriorityAlerts(medicines, now)

        val filteredMovements = movements.filter { move ->
            when (ctrl.movementFilter) {
                MovementFilter.ALL -> true
                MovementFilter.DISPENSE -> move.movementType == MovementType.DISPENSE
                MovementFilter.RESTOCK -> move.movementType == MovementType.RESTOCK
                MovementFilter.RETURN -> move.movementType == MovementType.RETURN
                MovementFilter.PRICE_CHANGE -> move.movementType == MovementType.PRICE_CHANGE
                MovementFilter.ADJUSTMENT -> move.movementType == MovementType.ADJUSTMENT
                MovementFilter.INITIAL -> move.movementType == MovementType.INITIAL
            }
        }

        val medById = medicines.associateBy { it.id }
        val cartItems = ctrl.dispenseQuantities.mapNotNull { (id, qty) ->
            val med = medById[id] ?: return@mapNotNull null
            if (qty <= 0) return@mapNotNull null
            DispenseCartItem(medicine = med, quantity = qty.coerceAtMost(med.quantity.coerceAtLeast(1)))
        }.filter { it.medicine.quantity > 0 }

        val syncedScannerResult = when (val sr = ctrl.scannerResult) {
            is ScannerLookupResult.Found -> medById[sr.medicine.id]?.let { ScannerLookupResult.Found(it) }
            else -> sr
        }

        PharmacyUiState(
            isLoaded = true,
            allMedicines = medicines,
            filteredMedicines = filtered,
            allMovements = movements,
            filteredMovements = filteredMovements,
            allInvoices = invoices,
            filteredInvoices = filteredInvoices,
            alertMedicines = alerts,
            metrics = metrics,
            analytics = analytics,
            currencySymbol = ctrl.currencySymbol,
            searchQuery = ctrl.searchQuery,
            invoiceSearchQuery = ctrl.invoiceSearchQuery,
            selectedFilter = ctrl.selectedFilter,
            selectedSort = ctrl.selectedSort,
            movementFilter = ctrl.movementFilter,
            dispenseCart = cartItems,
            customerName = ctrl.customerName,
            paymentMethod = ctrl.paymentMethod,
            discountText = ctrl.discountText,
            dispenseNote = ctrl.dispenseNote,
            scannerMode = ctrl.scannerMode,
            scannerResult = syncedScannerResult,
            generatedInvoice = ctrl.generatedInvoice,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PharmacyUiState(),
    )

    fun observeMovementsForMedicine(medicineId: Long) =
        repository.observeMovementsForMedicine(medicineId)

    fun onCurrencyChanged(symbol: String) {
        prefs?.edit()?.putString(KEY_CURRENCY, symbol)?.apply()
        controls.update { it.copy(currencySymbol = symbol) }
    }

    fun onSearchQueryChanged(query: String) {
        controls.update { it.copy(searchQuery = query) }
    }

    fun onInvoiceSearchQueryChanged(query: String) {
        controls.update { it.copy(invoiceSearchQuery = query) }
    }

    fun onFilterSelected(filter: InventoryFilter) {
        controls.update { it.copy(selectedFilter = filter) }
    }

    fun onSortSelected(sort: InventorySort) {
        controls.update { it.copy(selectedSort = sort) }
    }

    fun onMovementFilterSelected(filter: MovementFilter) {
        controls.update { it.copy(movementFilter = filter) }
    }

    fun onScannerModeChanged(mode: ScannerMode) {
        controls.update { it.copy(scannerMode = mode, scannerResult = null) }
    }

    fun dismissScannerResult() {
        controls.update { it.copy(scannerResult = null) }
    }

    fun onCustomerNameChanged(value: String) {
        controls.update { it.copy(customerName = value) }
    }

    fun onPaymentMethodSelected(method: PaymentMethod) {
        controls.update { it.copy(paymentMethod = method) }
    }

    fun onDiscountChanged(value: String) {
        if (value.isEmpty() || value.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
            controls.update { it.copy(discountText = value) }
        }
    }

    fun onDispenseNoteChanged(note: String) {
        controls.update { it.copy(dispenseNote = note) }
    }

    fun openInvoiceViewer(invoiceWithItems: InvoiceWithItems) {
        controls.update { it.copy(generatedInvoice = invoiceWithItems) }
    }

    fun dismissGeneratedInvoice() {
        controls.update { it.copy(generatedInvoice = null) }
    }

    fun onBarcodeScanned(rawBarcode: String) {
        val code = rawBarcode.trim()
        if (code.isEmpty()) return

        viewModelScope.launch {
            val found = repository.findByBarcode(code)
            val mode = controls.value.scannerMode
            if (found == null) {
                if (mode == ScannerMode.ADD_RESTOCK) {
                    controls.update { it.copy(scannerResult = null) }
                    _events.emit(PharmacyUiEvent.OpenAddMedicineWithBarcode(code))
                } else {
                    controls.update { it.copy(scannerResult = ScannerLookupResult.NotFound(code)) }
                }
            } else {
                when (mode) {
                    ScannerMode.CHECK, ScannerMode.ADD_RESTOCK -> {
                        controls.update { it.copy(scannerResult = ScannerLookupResult.Found(found)) }
                    }
                    ScannerMode.DISPENSE -> {
                        addToDispenseCart(found, showFeedback = true)
                        controls.update { it.copy(scannerResult = ScannerLookupResult.Found(found)) }
                    }
                }
            }
        }
    }

    fun addToDispenseCart(medicine: Medicine, showFeedback: Boolean = false) {
        if (medicine.quantity <= 0) {
            emitMessage("الدواء ${medicine.name} نفد من المخزون", isError = true)
            return
        }
        val currentMap = controls.value.dispenseQuantities
        val existingQty = currentMap[medicine.id] ?: 0
        if (existingQty >= medicine.quantity) {
            emitMessage("لا توجد كمية إضافية متوفرة من ${medicine.name}", isError = true)
            return
        }
        controls.update {
            it.copy(dispenseQuantities = currentMap + (medicine.id to (existingQty + 1)))
        }
        if (showFeedback) {
            emitMessage("أضيف ${medicine.name} للفاتورة (${existingQty + 1})")
        }
    }

    fun updateCartItemQuantity(medicine: Medicine, newQty: Int) {
        controls.update { state ->
            val updated = state.dispenseQuantities.toMutableMap()
            when {
                newQty <= 0 -> updated.remove(medicine.id)
                newQty > medicine.quantity -> {
                    updated[medicine.id] = medicine.quantity
                    emitMessage("الحد الأقصى المتوفر هو ${medicine.quantity}", isError = true)
                }
                else -> updated[medicine.id] = newQty
            }
            state.copy(dispenseQuantities = updated)
        }
    }

    fun clearDispenseCart() {
        controls.update {
            it.copy(
                dispenseQuantities = emptyMap(),
                customerName = "",
                discountText = "",
                dispenseNote = "",
            )
        }
    }

    fun confirmSaleAndCreateInvoice() {
        val snapshot = uiState.value.dispenseCart
        if (snapshot.isEmpty()) {
            emitMessage("أضف دواءً واحداً على الأقل لإصدار الفاتورة", isError = true)
            return
        }
        val ctrl = controls.value
        val discount = ctrl.discountText.toDoubleOrNull() ?: 0.0
        viewModelScope.launch {
            val request = snapshot.map { DispenseRequestItem(it.medicine.id, it.quantity) }
            when (
                val res = repository.confirmSaleAndCreateInvoice(
                    items = request,
                    customerName = ctrl.customerName,
                    paymentMethod = ctrl.paymentMethod,
                    discountAmount = discount,
                    note = ctrl.dispenseNote,
                )
            ) {
                is RepoResult.Success -> {
                    controls.update {
                        it.copy(
                            dispenseQuantities = emptyMap(),
                            customerName = "",
                            discountText = "",
                            dispenseNote = "",
                            generatedInvoice = res.value,
                        )
                    }
                    viewModelScope.launch { _events.emit(PharmacyUiEvent.InvoiceCompletedHaptic) }
                    emitMessage("تم إصدار الفاتورة ${res.value.invoice.invoiceNumber} وخصم المخزون")
                }
                is RepoResult.Error -> emitMessage(res.message, isError = true)
            }
        }
    }

    fun voidInvoice(invoiceId: Long, reason: String = "") {
        viewModelScope.launch {
            when (val res = repository.voidInvoice(invoiceId, reason)) {
                is RepoResult.Success -> {
                    controls.update { it.copy(generatedInvoice = res.value) }
                    emitMessage("تم إلغاء الفاتورة ${res.value.invoice.invoiceNumber} وإرجاع الكميات للمستودع")
                }
                is RepoResult.Error -> emitMessage(res.message, isError = true)
            }
        }
    }

    fun addMedicine(medicine: Medicine, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            when (val res = repository.addMedicine(medicine)) {
                is RepoResult.Success -> {
                    emitMessage("تمت إضافة ${medicine.name} وتسعيره بنجاح")
                    onSuccess()
                }
                is RepoResult.Error -> emitMessage(res.message, isError = true)
            }
        }
    }

    fun updateMedicine(medicine: Medicine, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            when (val res = repository.updateMedicine(medicine)) {
                is RepoResult.Success -> {
                    emitMessage("تم تحديث بطاقة ${medicine.name}")
                    onSuccess()
                }
                is RepoResult.Error -> emitMessage(res.message, isError = true)
            }
        }
    }

    fun restockMedicine(medicineId: Long, amount: Int, note: String = "") {
        viewModelScope.launch {
            when (val res = repository.restockMedicine(medicineId, amount, note)) {
                is RepoResult.Success -> emitMessage("تم التوريد للمستودع • الرصيد الحالي: ${res.value}")
                is RepoResult.Error -> emitMessage(res.message, isError = true)
            }
        }
    }

    fun adjustStock(medicineId: Long, newQuantity: Int, note: String = "") {
        viewModelScope.launch {
            when (val res = repository.adjustStock(medicineId, newQuantity, note)) {
                is RepoResult.Success -> emitMessage("تم اعتماد الجرد وتحديث الرصيد إلى ${res.value}")
                is RepoResult.Error -> emitMessage(res.message, isError = true)
            }
        }
    }

    fun sellSingleWithInvoice(medicineId: Long, amount: Int, note: String = "بيع سريع") {
        viewModelScope.launch {
            when (val res = repository.sellSingleWithInvoice(medicineId, amount, note)) {
                is RepoResult.Success -> {
                    controls.update { it.copy(generatedInvoice = res.value) }
                    viewModelScope.launch { _events.emit(PharmacyUiEvent.InvoiceCompletedHaptic) }
                    emitMessage("تم البيع وإصدار الفاتورة ${res.value.invoice.invoiceNumber}")
                }
                is RepoResult.Error -> emitMessage(res.message, isError = true)
            }
        }
    }

    fun deleteMedicine(medicine: Medicine, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            when (val res = repository.deleteMedicine(medicine)) {
                is RepoResult.Success -> {
                    controls.update { state ->
                        state.copy(
                            dispenseQuantities = state.dispenseQuantities - medicine.id,
                            scannerResult = if ((state.scannerResult as? ScannerLookupResult.Found)?.medicine?.id == medicine.id) {
                                null
                            } else {
                                state.scannerResult
                            },
                        )
                    }
                    emitMessage("تم حذف ${medicine.name}")
                    onSuccess()
                }
                is RepoResult.Error -> emitMessage(res.message, isError = true)
            }
        }
    }

    fun loadDemoData() {
        viewModelScope.launch {
            when (val res = repository.loadSamplePharmacyData()) {
                is RepoResult.Success -> emitMessage("تم تحميل ${res.value} أدوية مسعرة و3 فواتير تجريبية")
                is RepoResult.Error -> emitMessage(res.message, isError = true)
            }
        }
    }

    fun exportInventoryCsv(context: Context) {
        viewModelScope.launch {
            when (val res = repository.exportInventoryCsv(context)) {
                is RepoResult.Success -> _events.emit(
                    PharmacyUiEvent.ShareCsvFile(res.value, "تقرير جرد المستودع والأسعار"),
                )
                is RepoResult.Error -> emitMessage(res.message, isError = true)
            }
        }
    }

    fun exportSalesCsv(context: Context) {
        viewModelScope.launch {
            when (val res = repository.exportSalesReportCsv(context)) {
                is RepoResult.Success -> _events.emit(
                    PharmacyUiEvent.ShareCsvFile(res.value, "تقرير المبيعات والفواتير"),
                )
                is RepoResult.Error -> emitMessage(res.message, isError = true)
            }
        }
    }

    fun prepareBackupExport() {
        viewModelScope.launch {
            when (val res = repository.createBackupJsonString()) {
                is RepoResult.Success -> {
                    val fileName = "pharmacy_backup_${System.currentTimeMillis() / 1000}.json"
                    _events.emit(PharmacyUiEvent.SaveBackupJson(fileName, res.value))
                }
                is RepoResult.Error -> emitMessage(res.message, isError = true)
            }
        }
    }

    fun restoreBackupFromJson(jsonText: String) {
        viewModelScope.launch {
            when (val res = repository.restoreFromBackupJson(jsonText)) {
                is RepoResult.Success -> {
                    val s = res.value
                    emitMessage("تمت الاستعادة بنجاح: ${s.medicinesCount} دواء • ${s.invoicesCount} فاتورة")
                }
                is RepoResult.Error -> emitMessage(res.message, isError = true)
            }
        }
    }

    fun shareInvoice(invoiceWithItems: InvoiceWithItems) {
        val currency = controls.value.currencySymbol
        val inv = invoiceWithItems.invoice
        val sb = StringBuilder()
        sb.appendLine("فاتورة صيدليتي (${inv.invoiceStatus.labelAr})")
        sb.appendLine("رقم الفاتورة: ${inv.invoiceNumber}")
        sb.appendLine("التاريخ: ${inv.formattedDateTime()}")
        if (inv.customerName.isNotBlank()) sb.appendLine("العميل: ${inv.customerName}")
        sb.appendLine("طريقة القيد: ${inv.paymentMethod}")
        sb.appendLine("-----------------------------")
        invoiceWithItems.items.forEach { item ->
            sb.appendLine("${item.medicineName} × ${item.quantity} = ${"%.2f".format(item.lineTotal)} $currency")
        }
        sb.appendLine("-----------------------------")
        sb.appendLine("المجموع الفرعي: ${"%.2f".format(inv.subtotal)} $currency")
        if (inv.discountAmount > 0.0) {
            sb.appendLine("الخصم: ${"%.2f".format(inv.discountAmount)} $currency")
        }
        sb.appendLine("الإجمالي الصافي: ${"%.2f".format(inv.netTotal)} $currency")
        if (inv.isVoided && inv.voidReason.isNotBlank()) {
            sb.appendLine("سبب الإلغاء: ${inv.voidReason}")
        }
        viewModelScope.launch {
            _events.emit(PharmacyUiEvent.ShareInvoiceText(sb.toString(), inv.invoiceNumber))
        }
    }

    private fun emitMessage(message: String, isError: Boolean = false) {
        viewModelScope.launch {
            _events.emit(PharmacyUiEvent.ShowMessage(message, isError))
        }
    }

    companion object {
        private const val KEY_CURRENCY = "currency_symbol"
    }

    class Factory(
        private val repository: PharmacyRepository,
        private val prefs: SharedPreferences? = null,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(PharmacyViewModel::class.java)) {
                return PharmacyViewModel(repository, prefs) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
