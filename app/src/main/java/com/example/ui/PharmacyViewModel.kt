package com.example.ui

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.PharmacyRepository
import com.example.data.model.ExpiryStatus
import com.example.data.model.InvoiceWithItems
import com.example.data.model.Medicine
import com.example.data.model.MovementType
import com.example.data.model.PaymentMethod
import com.example.data.model.PharmacySettings
import com.example.data.model.StockStatus
import com.example.data.model.UserSummary
import com.example.data.repo.BackupPreview
import com.example.data.repo.DispenseRequestItem
import com.example.data.repo.RepoResult
import com.example.domain.ArabicSearch
import com.example.domain.InventoryRules
import com.example.domain.Permission
import com.example.domain.UserRole
import com.example.ui.state.AppThemeMode
import com.example.ui.state.DispenseCartItem
import com.example.ui.state.InventoryFilter
import com.example.ui.state.InventorySort
import com.example.ui.state.MovementFilter
import com.example.ui.state.PharmacyUiState
import com.example.ui.state.ScannedFlash
import com.example.ui.state.ScannerLookupResult
import com.example.ui.state.ScannerMode
import com.example.ui.state.computeMetricsAndAnalytics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File

import com.example.util.PharmacySound

sealed interface PharmacyUiEvent {
    data class ShowMessage(val message: String, val isError: Boolean = false) : PharmacyUiEvent
    data class OpenAddMedicineWithBarcode(val barcode: String) : PharmacyUiEvent
    data class ShareCsvFile(val file: File, val title: String) : PharmacyUiEvent
    data class ShareInvoiceText(val text: String, val invoiceNumber: String) : PharmacyUiEvent
    data class SaveBackupJson(val suggestedName: String, val jsonContent: String) : PharmacyUiEvent
    data class PlaySound(val sound: PharmacySound) : PharmacyUiEvent
    data object InvoiceCompletedHaptic : PharmacyUiEvent
    data object ScanSuccessHaptic : PharmacyUiEvent
}

private data class DomainBundle(
    val medicines: List<Medicine>,
    val movements: List<com.example.data.model.StockMovement>,
    val invoices: List<InvoiceWithItems>,
)

private data class AuthBundle(
    val hasAdmin: Boolean,
    val users: List<UserSummary>,
    val settings: PharmacySettings,
)

private data class LocalControlsState(
    val currencySymbol: String = "ر.س",
    val currentUser: UserSummary? = null,
    val authErrorMessage: String? = null,
    val authBusy: Boolean = false,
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
    val scannerMode: ScannerMode = ScannerMode.DISPENSE,
    val scannerResult: ScannerLookupResult? = null,
    val lastScannedFlash: ScannedFlash? = null,
    val generatedInvoice: InvoiceWithItems? = null,
    val isCheckingOut: Boolean = false,
    val pendingRestoreBackup: BackupPreview? = null,
    val lastAutoBackupMillis: Long = 0L,
    val rememberedUsername: String = "",
    val themeMode: AppThemeMode = AppThemeMode.DAY_GLASS,
)

class PharmacyViewModel(
    private val repository: PharmacyRepository,
    private val prefs: SharedPreferences? = null,
) : ViewModel() {

    private val controls = MutableStateFlow(loadInitialControls(prefs))

    private val _events = MutableSharedFlow<PharmacyUiEvent>(extraBufferCapacity = 24)
    val events: SharedFlow<PharmacyUiEvent> = _events.asSharedFlow()

    // Tracks low-stock medicine IDs that already played their subtle ping in the current cart session
    // so the warning never repeats on every box scanned of the same item.
    private val alertedLowStockIds = mutableSetOf<Long>()

    private fun playSound(sound: PharmacySound) {
        _events.tryEmit(PharmacyUiEvent.PlaySound(sound))
    }

    private fun maybePlayLowStockPingOnce(medicine: Medicine, newQtyInCart: Int) {
        val remainingAfterSale = medicine.quantity - newQtyInCart
        val isLow = medicine.stockStatus == StockStatus.LOW_STOCK ||
            (medicine.minThreshold > 0 && remainingAfterSale in 1..medicine.minThreshold)
        if (isLow && alertedLowStockIds.add(medicine.id)) {
            viewModelScope.launch {
                // Short gap after the 60ms scan beep so both cues stay crisp and non-overlapping.
                delay(75L)
                playSound(PharmacySound.LOW_STOCK_PING)
            }
        }
    }

    private val domainFlow = combine(
        repository.allMedicines,
        repository.allMovements,
        repository.allInvoices,
    ) { medicines, movements, invoices ->
        DomainBundle(medicines, movements, invoices)
    }

    private val authFlow = combine(
        repository.hasAdminAccount,
        repository.allUsers,
        repository.pharmacySettings,
    ) { hasAdmin, users, settings ->
        AuthBundle(hasAdmin, users, settings)
    }

    val uiState: StateFlow<PharmacyUiState> = combine(
        domainFlow,
        authFlow,
        controls,
    ) { domain, auth, ctrl ->
        val medicines = domain.medicines
        val movements = domain.movements
        val invoices = domain.invoices
        val now = System.currentTimeMillis()
        val (metrics, analytics) = computeMetricsAndAnalytics(medicines, invoices, now)

        // Keep active session synced with DB (e.g., if admin deactivated or updated permissions)
        val syncedUser = ctrl.currentUser?.let { active ->
            val fresh = auth.users.firstOrNull { it.id == active.id }
            if (fresh != null && fresh.isActive) fresh else null
        }

        val query = ArabicSearch.normalize(ctrl.searchQuery)
        val filtered = medicines
            .filter { med ->
                val matchesQuery = query.isEmpty() ||
                    ArabicSearch.matches(med.name, query) ||
                    ArabicSearch.matches(med.scientificName, query) ||
                    ArabicSearch.matches(med.barcode, query) ||
                    ArabicSearch.matches(med.batchNumber, query) ||
                    ArabicSearch.matches(med.shelfLocation, query) ||
                    ArabicSearch.matches(med.warehouseSection, query) ||
                    ArabicSearch.matches(med.category, query)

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
                    InventorySort.NAME_ASC -> list.sortedBy { ArabicSearch.normalize(it.name) }
                    InventorySort.QTY_ASC -> list.sortedBy { it.quantity }
                    InventorySort.PRICE_DESC -> list.sortedByDescending { it.salePrice }
                }
            }

        val invQuery = ArabicSearch.normalize(ctrl.invoiceSearchQuery)
        val filteredInvoices = invoices.filter { iw ->
            invQuery.isEmpty() ||
                ArabicSearch.matches(iw.invoice.invoiceNumber, invQuery) ||
                ArabicSearch.matches(iw.invoice.customerName, invQuery) ||
                ArabicSearch.matches(iw.invoice.paymentMethod, invQuery) ||
                ArabicSearch.matches(iw.invoice.createdByName, invQuery) ||
                iw.items.any { ArabicSearch.matches(it.medicineName, invQuery) }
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
            isAuthChecked = true,
            hasAdminAccount = auth.hasAdmin,
            currentUser = syncedUser,
            allUsers = auth.users,
            pharmacySettings = auth.settings,
            authErrorMessage = ctrl.authErrorMessage,
            authBusy = ctrl.authBusy,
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
            lastScannedFlash = ctrl.lastScannedFlash,
            generatedInvoice = ctrl.generatedInvoice,
            isCheckingOut = ctrl.isCheckingOut,
            pendingRestoreBackup = ctrl.pendingRestoreBackup,
            lastAutoBackupMillis = ctrl.lastAutoBackupMillis,
            rememberedUsername = ctrl.rememberedUsername,
            themeMode = ctrl.themeMode,
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = PharmacyUiState(),
        )

    fun observeMovementsForMedicine(medicineId: Long) =
        repository.observeMovementsForMedicine(medicineId)

    // --- Authentication, Admin Setup & Staff RBAC ---

    fun clearAuthError() {
        controls.update { it.copy(authErrorMessage = null) }
    }

    fun bootstrapAdmin(
        displayName: String,
        username: String,
        password: String,
        pharmacyName: String,
        logoPath: String,
    ) {
        viewModelScope.launch {
            controls.update { it.copy(authBusy = true, authErrorMessage = null) }
            when (
                val res = repository.auth.bootstrapAdminAccount(
                    displayName = displayName,
                    username = username,
                    password = password,
                    pharmacyName = pharmacyName,
                    logoPath = logoPath,
                )
            ) {
                is RepoResult.Success -> {
                    prefs?.edit()?.putString(KEY_LAST_USERNAME, res.value.username)?.apply()
                    controls.update {
                        it.copy(
                            currentUser = res.value,
                            rememberedUsername = res.value.username,
                            authBusy = false,
                            authErrorMessage = null,
                        )
                    }
                    emitMessage("مرحباً ${res.value.displayName} • تم إعداد حساب المدير بنجاح")
                }
                is RepoResult.Error -> {
                    controls.update { it.copy(authBusy = false, authErrorMessage = res.message) }
                }
            }
        }
    }

    fun login(username: String, password: String) {
        viewModelScope.launch {
            controls.update { it.copy(authBusy = true, authErrorMessage = null) }
            when (val res = repository.auth.login(username, password)) {
                is RepoResult.Success -> {
                    prefs?.edit()?.putString(KEY_LAST_USERNAME, res.value.username)?.apply()
                    controls.update {
                        it.copy(
                            currentUser = res.value,
                            rememberedUsername = res.value.username,
                            authBusy = false,
                            authErrorMessage = null,
                            scannerMode = if (res.value.hasPermission(Permission.SELL)) ScannerMode.DISPENSE else ScannerMode.CHECK,
                        )
                    }
                    emitMessage("تم تسجيل الدخول: ${res.value.displayName} (${res.value.role.labelAr})")
                }
                is RepoResult.Error -> {
                    controls.update { it.copy(authBusy = false, authErrorMessage = res.message) }
                }
            }
        }
    }

    fun logout(lockReason: String? = null) {
        // Keep persisted cart only when auto-locking for inactivity; clear on explicit sign-out.
        val isAutoLock = lockReason != null
        if (!isAutoLock) {
            clearPersistedCart()
        }
        controls.update {
            if (isAutoLock) {
                it.copy(
                    currentUser = null,
                    authErrorMessage = lockReason,
                    scannerResult = null,
                    lastScannedFlash = null,
                    generatedInvoice = null,
                    pendingRestoreBackup = null,
                )
            } else {
                LocalControlsState(
                    currencySymbol = it.currencySymbol,
                    rememberedUsername = it.rememberedUsername,
                    lastAutoBackupMillis = it.lastAutoBackupMillis,
                    currentUser = null,
                    authErrorMessage = null,
                )
            }
        }
    }

    fun createStaffAccount(
        displayName: String,
        username: String,
        password: String,
        role: UserRole,
        permissions: Set<Permission>,
        onSuccess: () -> Unit = {},
    ) {
        val actor = currentActiveActor() ?: return
        viewModelScope.launch {
            when (
                val res = repository.auth.createStaffAccount(
                    actor = actor,
                    displayName = displayName,
                    username = username,
                    password = password,
                    role = role,
                    permissions = permissions,
                )
            ) {
                is RepoResult.Success -> {
                    emitMessage("تمت إضافة الحساب: ${res.value.displayName} (${res.value.role.labelAr})")
                    onSuccess()
                }
                is RepoResult.Error -> emitMessage(res.message, isError = true)
            }
        }
    }

    fun updateStaffPermissions(
        userId: Long,
        displayName: String,
        role: UserRole,
        permissions: Set<Permission>,
        onSuccess: () -> Unit = {},
    ) {
        val actor = currentActiveActor() ?: return
        viewModelScope.launch {
            when (
                val res = repository.auth.updateStaffPermissions(
                    actor = actor,
                    userId = userId,
                    displayName = displayName,
                    role = role,
                    permissions = permissions,
                )
            ) {
                is RepoResult.Success -> {
                    emitMessage("تم تحديث صلاحيات الحساب بنجاح")
                    onSuccess()
                }
                is RepoResult.Error -> emitMessage(res.message, isError = true)
            }
        }
    }

    fun toggleStaffActive(userId: Long, isActive: Boolean) {
        val actor = currentActiveActor() ?: return
        viewModelScope.launch {
            when (val res = repository.auth.toggleStaffActive(actor, userId, isActive)) {
                is RepoResult.Success -> emitMessage(if (isActive) "تم تفعيل الحساب" else "تم إيقاف الحساب")
                is RepoResult.Error -> emitMessage(res.message, isError = true)
            }
        }
    }

    fun unlockAccount(userId: Long) {
        val actor = currentActiveActor() ?: return
        viewModelScope.launch {
            when (val res = repository.auth.unlockAccount(actor, userId)) {
                is RepoResult.Success -> emitMessage("تم فك قفل الحساب بنجاح")
                is RepoResult.Error -> emitMessage(res.message, isError = true)
            }
        }
    }

    fun resetStaffPassword(userId: Long, newPassword: String, onSuccess: () -> Unit = {}) {
        val actor = currentActiveActor() ?: return
        viewModelScope.launch {
            when (val res = repository.auth.resetStaffPassword(actor, userId, newPassword)) {
                is RepoResult.Success -> {
                    emitMessage("تم تحديث كلمة المرور بنجاح")
                    onSuccess()
                }
                is RepoResult.Error -> emitMessage(res.message, isError = true)
            }
        }
    }

    fun deleteStaffAccount(userId: Long, onSuccess: () -> Unit = {}) {
        val actor = currentActiveActor() ?: return
        viewModelScope.launch {
            when (val res = repository.auth.deleteStaffAccount(actor, userId)) {
                is RepoResult.Success -> {
                    emitMessage("تم حذف الحساب")
                    onSuccess()
                }
                is RepoResult.Error -> emitMessage(res.message, isError = true)
            }
        }
    }

    fun updatePharmacyBranding(pharmacyName: String, logoPath: String?, onSuccess: () -> Unit = {}) {
        val actor = currentActiveActor() ?: return
        viewModelScope.launch {
            when (val res = repository.auth.updatePharmacyBranding(actor, pharmacyName, logoPath)) {
                is RepoResult.Success -> {
                    emitMessage("تم تحديث بيانات وشعار الصيدلية")
                    onSuccess()
                }
                is RepoResult.Error -> emitMessage(res.message, isError = true)
            }
        }
    }

    fun importLogoFromUri(context: Context, uri: Uri, onResult: (String) -> Unit) {
        viewModelScope.launch {
            when (val res = repository.auth.saveLogoFromUri(context, uri)) {
                is RepoResult.Success -> {
                    emitMessage("تم حفظ شعار الصيدلية بنجاح")
                    onResult(res.value)
                }
                is RepoResult.Error -> emitMessage(res.message, isError = true)
            }
        }
    }

    // --- Navigation & Filters ---

    fun onCurrencyChanged(symbol: String) {
        prefs?.edit()?.putString(KEY_CURRENCY, symbol)?.apply()
        controls.update { it.copy(currencySymbol = symbol) }
    }

    fun onThemeModeChanged(mode: AppThemeMode) {
        prefs?.edit()?.putString(KEY_THEME_MODE, mode.storageKey)?.apply()
        controls.update { it.copy(themeMode = mode) }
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
        controls.update { it.copy(scannerMode = mode, scannerResult = null, lastScannedFlash = null) }
    }

    fun dismissScannerResult() {
        controls.update { it.copy(scannerResult = null) }
    }

    fun onCustomerNameChanged(value: String) {
        controls.update { it.copy(customerName = value) }
        persistCurrentCart()
    }

    fun onPaymentMethodSelected(method: PaymentMethod) {
        controls.update { it.copy(paymentMethod = method) }
        persistCurrentCart()
    }

    fun onDiscountChanged(value: String) {
        if (value.isNotEmpty() && !value.matches(Regex("^\\d*\\.?\\d{0,2}$"))) return
        val amount = value.toDoubleOrNull() ?: 0.0
        if (amount > 0.0 && !ensurePermission(Permission.APPLY_DISCOUNT, "ليس لديك صلاحية منح خصم على الفاتورة")) {
            return
        }
        controls.update { it.copy(discountText = value) }
        persistCurrentCart()
    }

    fun onDispenseNoteChanged(note: String) {
        controls.update { it.copy(dispenseNote = note) }
        persistCurrentCart()
    }

    fun openInvoiceViewer(invoiceWithItems: InvoiceWithItems) {
        controls.update { it.copy(generatedInvoice = invoiceWithItems) }
    }

    fun dismissGeneratedInvoice() {
        controls.update { it.copy(generatedInvoice = null) }
    }

    // --- Continuous Multi-Product Barcode Scanning ---

    fun onBarcodeScanned(rawBarcode: String) {
        val code = rawBarcode.trim()
        if (code.isEmpty()) return

        viewModelScope.launch {
            val found = repository.findByBarcode(code)
            val mode = controls.value.scannerMode
            if (found == null) {
                if (mode == ScannerMode.ADD_RESTOCK) {
                    if (!ensurePermission(Permission.MANAGE_INVENTORY, "إضافة أصناف جديدة تتطلب صلاحية إدارة المخزون")) {
                        return@launch
                    }
                    controls.update { it.copy(scannerResult = null) }
                    _events.emit(PharmacyUiEvent.OpenAddMedicineWithBarcode(code))
                } else if (mode == ScannerMode.DISPENSE) {
                    playSound(PharmacySound.SCAN_ERROR)
                    showFlash(
                        title = "باركود غير مسجل",
                        subtitle = code,
                        isError = true,
                    )
                    controls.update { it.copy(scannerResult = ScannerLookupResult.NotFound(code)) }
                } else {
                    playSound(PharmacySound.SCAN_ERROR)
                    controls.update { it.copy(scannerResult = ScannerLookupResult.NotFound(code)) }
                }
            } else {
                when (mode) {
                    ScannerMode.CHECK, ScannerMode.ADD_RESTOCK -> {
                        controls.update { it.copy(scannerResult = ScannerLookupResult.Found(found)) }
                        playSound(PharmacySound.SCAN_SUCCESS)
                        _events.emit(PharmacyUiEvent.ScanSuccessHaptic)
                    }
                    ScannerMode.DISPENSE -> {
                        if (!ensurePermission(Permission.SELL, "ليس لديك صلاحية الصرف أو البيع")) {
                            playSound(PharmacySound.SCAN_ERROR)
                            return@launch
                        }
                        if (InventoryRules.classifyExpiryStatus(found.expiryDateMillis, System.currentTimeMillis()) == ExpiryStatus.EXPIRED) {
                            playSound(PharmacySound.CRITICAL_ALERT)
                            showFlash(
                                title = "دواء منتهي الصلاحية",
                                subtitle = "${found.name} — محظور صرفه",
                                isError = true,
                            )
                            return@launch
                        }
                        if (found.quantity <= 0) {
                            playSound(PharmacySound.CRITICAL_ALERT)
                            showFlash(
                                title = "نفد من المخزون",
                                subtitle = found.name,
                                isError = true,
                            )
                            return@launch
                        }
                        val currentQty = controls.value.dispenseQuantities[found.id] ?: 0
                        if (currentQty >= found.quantity) {
                            playSound(PharmacySound.SCAN_ERROR)
                            showFlash(
                                title = "وصلت للحد المتاح (${found.quantity})",
                                subtitle = found.name,
                                isError = true,
                            )
                            return@launch
                        }
                        val newQty = currentQty + 1
                        controls.update {
                            it.copy(
                                dispenseQuantities = it.dispenseQuantities + (found.id to newQty),
                                scannerResult = null, // Keep camera completely live & unblocked!
                            )
                        }
                        persistCurrentCart()
                        playSound(PharmacySound.SCAN_SUCCESS)
                        maybePlayLowStockPingOnce(found, newQty)
                        _events.emit(PharmacyUiEvent.ScanSuccessHaptic)
                        showFlash(
                            title = "تمت الإضافة • ${found.name}",
                            subtitle = "العدد الآن: $newQty × ${found.salePrice}",
                            isError = false,
                        )
                    }
                }
            }
        }
    }

    private fun showFlash(title: String, subtitle: String, isError: Boolean) {
        val flashId = System.nanoTime()
        controls.update {
            it.copy(
                lastScannedFlash = ScannedFlash(
                    id = flashId,
                    title = title,
                    subtitle = subtitle,
                    isError = isError,
                ),
            )
        }
        viewModelScope.launch {
            delay(2_200L)
            controls.update { state ->
                if (state.lastScannedFlash?.id == flashId) {
                    state.copy(lastScannedFlash = null)
                } else {
                    state
                }
            }
        }
    }

    fun addToDispenseCart(medicine: Medicine, showFeedback: Boolean = false) {
        if (!ensurePermission(Permission.SELL, "ليس لديك صلاحية إضافة أصناف للبيع")) {
            playSound(PharmacySound.SCAN_ERROR)
            return
        }
        if (InventoryRules.classifyExpiryStatus(medicine.expiryDateMillis, System.currentTimeMillis()) == ExpiryStatus.EXPIRED) {
            playSound(PharmacySound.CRITICAL_ALERT)
            emitMessage("لا يمكن صرف ${medicine.name} لأنه منتهي الصلاحية", isError = true)
            return
        }
        if (medicine.quantity <= 0) {
            playSound(PharmacySound.CRITICAL_ALERT)
            emitMessage("الدواء ${medicine.name} نفد من المخزون", isError = true)
            return
        }
        val currentMap = controls.value.dispenseQuantities
        val existingQty = currentMap[medicine.id] ?: 0
        if (existingQty >= medicine.quantity) {
            playSound(PharmacySound.SCAN_ERROR)
            emitMessage("لا توجد كمية إضافية متوفرة من ${medicine.name}", isError = true)
            return
        }
        val newQty = existingQty + 1
        controls.update {
            it.copy(dispenseQuantities = currentMap + (medicine.id to newQty))
        }
        persistCurrentCart()
        playSound(PharmacySound.SCAN_SUCCESS)
        maybePlayLowStockPingOnce(medicine, newQty)
        if (showFeedback) {
            emitMessage("أضيف ${medicine.name} للفاتورة ($newQty)")
        }
    }

    fun updateCartItemQuantity(medicine: Medicine, newQty: Int) {
        var cappedToMax = false
        val oldQty = controls.value.dispenseQuantities[medicine.id] ?: 0
        controls.update { state ->
            val updated = state.dispenseQuantities.toMutableMap()
            when {
                newQty <= 0 -> updated.remove(medicine.id)
                newQty > medicine.quantity -> {
                    updated[medicine.id] = medicine.quantity
                    cappedToMax = true
                }
                else -> updated[medicine.id] = newQty
            }
            state.copy(dispenseQuantities = updated)
        }
        when {
            newQty <= 0 && oldQty > 0 -> playSound(PharmacySound.ITEM_DELETE)
            cappedToMax -> {
                playSound(PharmacySound.SCAN_ERROR)
                emitMessage("الحد الأقصى المتوفر هو ${medicine.quantity}", isError = true)
            }
            newQty != oldQty -> playSound(PharmacySound.QTY_TICK)
        }
        persistCurrentCart()
    }

    fun clearDispenseCart() {
        val hadItems = controls.value.dispenseQuantities.isNotEmpty()
        alertedLowStockIds.clear()
        clearPersistedCart()
        controls.update {
            it.copy(
                dispenseQuantities = emptyMap(),
                customerName = "",
                discountText = "",
                dispenseNote = "",
                lastScannedFlash = null,
            )
        }
        if (hadItems) {
            playSound(PharmacySound.ITEM_DELETE)
        }
    }

    fun confirmSaleAndCreateInvoice() {
        if (controls.value.isCheckingOut) return
        val actor = requirePermission(Permission.SELL, "ليس لديك صلاحية تنفيذ البيع وإصدار الفواتير") ?: return
        val snapshot = uiState.value.dispenseCart
        if (snapshot.isEmpty()) {
            emitMessage("أضف دواءً واحداً على الأقل لإصدار الفاتورة", isError = true)
            return
        }
        val ctrl = controls.value
        val discount = ctrl.discountText.toDoubleOrNull() ?: 0.0
        if (discount > 0.0 && !actor.hasPermission(Permission.APPLY_DISCOUNT)) {
            emitMessage("ليس لديك صلاحية منح خصم على الفاتورة", isError = true)
            return
        }
        controls.update { it.copy(isCheckingOut = true) }
        viewModelScope.launch {
            try {
                val request = snapshot.map {
                    DispenseRequestItem(
                        medicineId = it.medicine.id,
                        quantity = it.quantity,
                        expectedUnitSalePrice = it.medicine.salePrice,
                    )
                }
                when (
                    val res = repository.confirmSaleAndCreateInvoice(
                        items = request,
                        customerName = ctrl.customerName,
                        paymentMethod = ctrl.paymentMethod,
                        discountAmount = discount,
                        note = ctrl.dispenseNote,
                        allowExpiredSale = false,
                        actor = actor,
                    )
                ) {
                    is RepoResult.Success -> {
                        alertedLowStockIds.clear()
                        clearPersistedCart()
                        controls.update {
                            it.copy(
                                dispenseQuantities = emptyMap(),
                                customerName = "",
                                discountText = "",
                                dispenseNote = "",
                                scannerResult = null,
                                lastScannedFlash = null,
                                generatedInvoice = res.value,
                                isCheckingOut = false,
                            )
                        }
                        playSound(PharmacySound.CHECKOUT_SUCCESS)
                        _events.emit(PharmacyUiEvent.InvoiceCompletedHaptic)
                        emitMessage("تم إصدار الفاتورة ${res.value.invoice.invoiceNumber} وخصم المخزون")
                    }
                    is RepoResult.Error -> {
                        controls.update { it.copy(isCheckingOut = false) }
                        playSound(PharmacySound.SCAN_ERROR)
                        emitMessage(res.message, isError = true)
                    }
                }
            } finally {
                if (controls.value.isCheckingOut) {
                    controls.update { it.copy(isCheckingOut = false) }
                }
            }
        }
    }

    fun voidInvoice(invoiceId: Long, reason: String = "") {
        val actor = requirePermission(Permission.VOID_INVOICES, "ليس لديك صلاحية إلغاء أو إرجاع الفواتير") ?: return
        viewModelScope.launch {
            when (val res = repository.voidInvoice(invoiceId, reason, actor = actor)) {
                is RepoResult.Success -> {
                    controls.update { it.copy(generatedInvoice = res.value) }
                    emitMessage("تم إلغاء الفاتورة ${res.value.invoice.invoiceNumber} وإرجاع الكميات للمستودع")
                }
                is RepoResult.Error -> emitMessage(res.message, isError = true)
            }
        }
    }

    fun addMedicine(medicine: Medicine, onSuccess: () -> Unit = {}) {
        val actor = requirePermission(Permission.MANAGE_INVENTORY, "ليس لديك صلاحية إضافة أصناف جديدة") ?: return
        viewModelScope.launch {
            when (val res = repository.addMedicine(medicine, actor = actor)) {
                is RepoResult.Success -> {
                    emitMessage("تمت إضافة ${medicine.name} وتسعيره بنجاح")
                    onSuccess()
                }
                is RepoResult.Error -> emitMessage(res.message, isError = true)
            }
        }
    }

    fun updateMedicine(medicine: Medicine, onSuccess: () -> Unit = {}) {
        val actor = requirePermission(Permission.MANAGE_INVENTORY, "ليس لديك صلاحية تعديل بيانات الأدوية") ?: return
        viewModelScope.launch {
            when (val res = repository.updateMedicine(medicine, actor = actor)) {
                is RepoResult.Success -> {
                    emitMessage("تم تحديث بطاقة ${medicine.name}")
                    onSuccess()
                }
                is RepoResult.Error -> emitMessage(res.message, isError = true)
            }
        }
    }

    fun restockMedicine(medicineId: Long, amount: Int, note: String = "") {
        val actor = requirePermission(Permission.MANAGE_INVENTORY, "ليس لديك صلاحية توريد المخزون") ?: return
        viewModelScope.launch {
            when (val res = repository.restockMedicine(medicineId, amount, note, actor = actor)) {
                is RepoResult.Success -> emitMessage("تم التوريد للمستودع • الرصيد الحالي: ${res.value}")
                is RepoResult.Error -> emitMessage(res.message, isError = true)
            }
        }
    }

    fun adjustStock(medicineId: Long, newQuantity: Int, note: String = "") {
        val actor = requirePermission(Permission.MANAGE_INVENTORY, "ليس لديك صلاحية تعديل الجرد") ?: return
        viewModelScope.launch {
            when (val res = repository.adjustStock(medicineId, newQuantity, note, actor = actor)) {
                is RepoResult.Success -> emitMessage("تم اعتماد الجرد وتحديث الرصيد إلى ${res.value}")
                is RepoResult.Error -> emitMessage(res.message, isError = true)
            }
        }
    }

    fun sellSingleWithInvoice(medicineId: Long, amount: Int, note: String = "بيع سريع") {
        val actor = requirePermission(Permission.SELL, "ليس لديك صلاحية تنفيذ البيع وإصدار الفواتير") ?: return
        viewModelScope.launch {
            when (val res = repository.sellSingleWithInvoice(medicineId, amount, note, actor = actor)) {
                is RepoResult.Success -> {
                    controls.update { it.copy(generatedInvoice = res.value) }
                    playSound(PharmacySound.CHECKOUT_SUCCESS)
                    _events.emit(PharmacyUiEvent.InvoiceCompletedHaptic)
                    emitMessage("تم البيع وإصدار الفاتورة ${res.value.invoice.invoiceNumber}")
                }
                is RepoResult.Error -> {
                    playSound(PharmacySound.CRITICAL_ALERT)
                    emitMessage(res.message, isError = true)
                }
            }
        }
    }

    fun deleteMedicine(medicine: Medicine, onSuccess: () -> Unit = {}) {
        val actor = requirePermission(Permission.ADJUST_PRICES, "حذف الأصناف يتطلب صلاحية تعديل الأسعار والحذف") ?: return
        viewModelScope.launch {
            when (val res = repository.deleteMedicine(medicine, actor = actor)) {
                is RepoResult.Success -> {
                    alertedLowStockIds.remove(medicine.id)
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
                    playSound(PharmacySound.ITEM_DELETE)
                    emitMessage("تم حذف ${medicine.name}")
                    onSuccess()
                }
                is RepoResult.Error -> {
                    playSound(PharmacySound.SCAN_ERROR)
                    emitMessage(res.message, isError = true)
                }
            }
        }
    }

    fun loadDemoData() {
        val actor = requirePermission(Permission.MANAGE_INVENTORY, "تحميل البيانات يتطلب صلاحية إدارة المخزون") ?: return
        if (!actor.isAdmin && !actor.hasPermission(Permission.MANAGE_INVENTORY)) return
        viewModelScope.launch {
            when (val res = repository.loadSamplePharmacyData()) {
                is RepoResult.Success -> emitMessage("تم تحميل ${res.value} أدوية مسعرة و3 فواتير تجريبية")
                is RepoResult.Error -> emitMessage(res.message, isError = true)
            }
        }
    }

    fun exportInventoryCsv(context: Context) {
        val actor = requirePermission(Permission.EXPORT_BACKUP, "ليس لديك صلاحية التصدير") ?: return
        viewModelScope.launch {
            when (val res = repository.exportInventoryCsv(context, actor = actor)) {
                is RepoResult.Success -> _events.emit(
                    PharmacyUiEvent.ShareCsvFile(res.value, "تقرير جرد المستودع والأسعار"),
                )
                is RepoResult.Error -> emitMessage(res.message, isError = true)
            }
        }
    }

    fun exportSalesCsv(context: Context) {
        val actor = requirePermission(Permission.EXPORT_BACKUP, "ليس لديك صلاحية التصدير") ?: return
        viewModelScope.launch {
            when (val res = repository.exportSalesReportCsv(context, actor = actor)) {
                is RepoResult.Success -> _events.emit(
                    PharmacyUiEvent.ShareCsvFile(res.value, "تقرير المبيعات والفواتير"),
                )
                is RepoResult.Error -> emitMessage(res.message, isError = true)
            }
        }
    }

    fun prepareBackupExport() {
        val actor = requirePermission(Permission.EXPORT_BACKUP, "ليس لديك صلاحية إنشاء نسخة احتياطية") ?: return
        viewModelScope.launch {
            when (val res = repository.createBackupJsonString(actor = actor)) {
                is RepoResult.Success -> {
                    val fileName = "pharmacy_backup_${System.currentTimeMillis() / 1000}.json"
                    _events.emit(PharmacyUiEvent.SaveBackupJson(fileName, res.value))
                }
                is RepoResult.Error -> emitMessage(res.message, isError = true)
            }
        }
    }

    fun runDailyAutoBackupIfDue(context: Context) {
        viewModelScope.launch {
            val latest = repository.reports.getLatestAutoBackupMillis(context)
            controls.update { it.copy(lastAutoBackupMillis = latest) }
            when (val res = repository.reports.saveAutoBackupIfDue(context)) {
                is RepoResult.Success -> {
                    val refreshed = repository.reports.getLatestAutoBackupMillis(context)
                    controls.update { it.copy(lastAutoBackupMillis = refreshed) }
                }
                is RepoResult.Error -> {
                    // Auto-backup failures are surfaced gently without blocking work.
                    emitMessage(res.message, isError = true)
                }
            }
        }
    }

    fun notifyBackupFileSaved(success: Boolean, errorDetail: String? = null) {
        if (success) {
            emitMessage("تم حفظ ملف النسخة الاحتياطية بنجاح")
        } else {
            emitMessage("فشل حفظ النسخة الاحتياطية${if (!errorDetail.isNullOrBlank()) ": $errorDetail" else ""}", isError = true)
        }
    }

    fun notifyBackupFileReadError(errorDetail: String? = null) {
        emitMessage("تعذر فتح ملف النسخة الاحتياطية${if (!errorDetail.isNullOrBlank()) ": $errorDetail" else ""}", isError = true)
    }

    fun previewBackupRestore(jsonText: String) {
        val actor = requirePermission(Permission.EXPORT_BACKUP, "ليس لديك صلاحية استعادة النسخ الاحتياطية") ?: return
        viewModelScope.launch {
            when (val res = repository.inspectBackupJson(jsonText, actor = actor)) {
                is RepoResult.Success -> {
                    controls.update { it.copy(pendingRestoreBackup = res.value) }
                }
                is RepoResult.Error -> emitMessage(res.message, isError = true)
            }
        }
    }

    fun dismissPendingBackupRestore() {
        controls.update { it.copy(pendingRestoreBackup = null) }
    }

    fun confirmPendingBackupRestore() {
        val preview = controls.value.pendingRestoreBackup ?: return
        controls.update { it.copy(pendingRestoreBackup = null) }
        restoreBackupFromJson(preview.jsonText)
    }

    fun restoreBackupFromJson(jsonText: String) {
        val actor = requirePermission(Permission.EXPORT_BACKUP, "ليس لديك صلاحية استعادة النسخ الاحتياطية") ?: return
        viewModelScope.launch {
            when (val res = repository.restoreFromBackupJson(jsonText, actor = actor)) {
                is RepoResult.Success -> {
                    val s = res.value
                    clearPersistedCart()
                    controls.update {
                        it.copy(
                            dispenseQuantities = emptyMap(),
                            customerName = "",
                            discountText = "",
                            dispenseNote = "",
                        )
                    }
                    emitMessage("تمت الاستعادة بنجاح: ${s.medicinesCount} دواء • ${s.invoicesCount} فاتورة")
                }
                is RepoResult.Error -> emitMessage(res.message, isError = true)
            }
        }
    }

    fun shareInvoice(invoiceWithItems: InvoiceWithItems, paidAmount: Double? = null) {
        val currency = controls.value.currencySymbol
        val pharmacyName = uiState.value.pharmacySettings.pharmacyName.ifBlank { "صيدليتي" }
        val text = com.example.util.InvoicePrinter.buildPlainTextReceipt(
            invoiceWithItems = invoiceWithItems,
            currency = currency,
            pharmacyName = pharmacyName,
            paidAmount = paidAmount,
        )
        viewModelScope.launch {
            _events.emit(PharmacyUiEvent.ShareInvoiceText(text, invoiceWithItems.invoice.invoiceNumber))
        }
    }

    private fun currentActiveActor(): UserSummary? {
        val user = uiState.value.currentUser ?: controls.value.currentUser
        if (user == null || !user.isActive) {
            emitMessage("يجب تسجيل الدخول بحساب نشط أولاً", isError = true)
            return null
        }
        return user
    }

    private fun ensurePermission(permission: Permission, errorMessage: String): Boolean {
        val actor = currentActiveActor() ?: return false
        if (!actor.hasPermission(permission)) {
            emitMessage(errorMessage, isError = true)
            return false
        }
        return true
    }

    private fun requirePermission(permission: Permission, errorMessage: String): UserSummary? {
        val actor = currentActiveActor() ?: return null
        if (!actor.hasPermission(permission)) {
            emitMessage(errorMessage, isError = true)
            return null
        }
        return actor
    }

    private fun emitMessage(message: String, isError: Boolean = false) {
        viewModelScope.launch {
            _events.emit(PharmacyUiEvent.ShowMessage(message, isError))
        }
    }

    private fun persistCurrentCart() {
        val p = prefs ?: return
        val ctrl = controls.value
        val obj = JSONObject().apply {
            put("items", JSONObject().apply {
                ctrl.dispenseQuantities.forEach { (id, qty) ->
                    if (qty > 0) put(id.toString(), qty)
                }
            })
            put("customerName", ctrl.customerName)
            put("paymentMethod", ctrl.paymentMethod.name)
            put("discountText", ctrl.discountText)
            put("dispenseNote", ctrl.dispenseNote)
        }
        p.edit().putString(KEY_SAVED_CART, obj.toString()).apply()
    }

    private fun clearPersistedCart() {
        prefs?.edit()?.remove(KEY_SAVED_CART)?.apply()
    }

    companion object {
        private const val KEY_CURRENCY = "currency_symbol"
        private const val KEY_LAST_USERNAME = "last_username"
        private const val KEY_SAVED_CART = "saved_dispense_cart"
        private const val KEY_THEME_MODE = "theme_mode"

        private fun loadInitialControls(prefs: SharedPreferences?): LocalControlsState {
            val currency = prefs?.getString(KEY_CURRENCY, "ر.س") ?: "ر.س"
            val lastUser = prefs?.getString(KEY_LAST_USERNAME, "").orEmpty()
            val themeMode = AppThemeMode.fromStorageKey(prefs?.getString(KEY_THEME_MODE, null))
            val savedCartJson = prefs?.getString(KEY_SAVED_CART, null)
            if (savedCartJson.isNullOrBlank()) {
                return LocalControlsState(
                    currencySymbol = currency,
                    rememberedUsername = lastUser,
                    themeMode = themeMode,
                )
            }
            return runCatching {
                val obj = JSONObject(savedCartJson)
                val itemsObj = obj.optJSONObject("items")
                val qtyMap = mutableMapOf<Long, Int>()
                if (itemsObj != null) {
                    val keys = itemsObj.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val id = key.toLongOrNull() ?: continue
                        val qty = itemsObj.optInt(key, 0)
                        if (qty > 0) qtyMap[id] = qty
                    }
                }
                val pmName = obj.optString("paymentMethod", PaymentMethod.CASH.name)
                val pm = PaymentMethod.entries.firstOrNull { it.name == pmName } ?: PaymentMethod.CASH
                LocalControlsState(
                    currencySymbol = currency,
                    rememberedUsername = lastUser,
                    themeMode = themeMode,
                    dispenseQuantities = qtyMap,
                    customerName = obj.optString("customerName", ""),
                    paymentMethod = pm,
                    discountText = obj.optString("discountText", ""),
                    dispenseNote = obj.optString("dispenseNote", ""),
                )
            }.getOrDefault(
                LocalControlsState(
                    currencySymbol = currency,
                    rememberedUsername = lastUser,
                    themeMode = themeMode,
                ),
            )
        }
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
