package com.example.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Summarize
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.R
import com.example.data.model.Medicine
import com.example.domain.LicenseStore
import com.example.domain.LicenseVerificationResult
import com.example.domain.Permission
import com.example.ui.screens.ActivationScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DispenseScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.InvoiceReceiptSheet
import com.example.ui.screens.LogsAlertsScreen
import com.example.ui.screens.MedicineDetailSheet
import com.example.ui.screens.MedicineFormSheet
import com.example.ui.screens.ScannerScreen
import com.example.ui.screens.StaffManagementSheet
import com.example.ui.state.AppThemeMode
import com.example.ui.state.InventoryFilter
import com.example.ui.state.ScannerMode
import com.example.ui.components.PharmacyMotion
import com.example.ui.components.ScaleFadeDialog
import com.example.ui.components.ThemeSettingsDialog
import com.example.ui.components.TopAlertBanner
import com.example.ui.components.TopAlertState
import com.example.ui.theme.GlassAmbientBackdrop
import com.example.ui.theme.semanticColors
import com.example.util.PharmacySound
import com.example.util.PharmacySoundPlayer

private object Routes {
    const val DASHBOARD = "dashboard"
    const val INVENTORY = "inventory"
    const val SCANNER = "scanner"
    const val DISPENSE = "dispense"
    const val REPORTS = "reports"
}

private data class NavItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val startNavItems = listOf(
    NavItem(Routes.DASHBOARD, R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    NavItem(Routes.INVENTORY, R.string.nav_inventory, Icons.Rounded.Inventory2, Icons.Outlined.Inventory2, "nav_inventory"),
)

private val endNavItems = listOf(
    NavItem(Routes.DISPENSE, R.string.nav_dispense, Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong, "nav_dispense"),
    NavItem(Routes.REPORTS, R.string.nav_logs, Icons.Rounded.Summarize, Icons.Outlined.Summarize, "nav_logs"),
)

private val allTabItems = startNavItems + endNavItems

@Composable
fun PharmacyApp(viewModel: PharmacyViewModel) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        val context = LocalContext.current
        val haptic = LocalHapticFeedback.current
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route ?: Routes.DASHBOARD

        val soundPlayer = remember(context) { PharmacySoundPlayer(context) }
        var isSoundMuted by remember(soundPlayer) { mutableStateOf(soundPlayer.isMuted) }
        DisposableEffect(soundPlayer) {
            onDispose { soundPlayer.release() }
        }
        fun toggleSoundMute() {
            isSoundMuted = soundPlayer.toggleMuted()
        }

        val licenseStore = remember(context) { LicenseStore(context) }
        var isAppActivated by remember(licenseStore) { mutableStateOf(licenseStore.isActivated()) }

        var activeTopAlert by remember { mutableStateOf<TopAlertState?>(null) }
        var alertSequence by remember { mutableLongStateOf(0L) }
        val lifecycleOwner = LocalLifecycleOwner.current

        fun showTopAlert(message: String, isError: Boolean = false) {
            alertSequence += 1L
            activeTopAlert = TopAlertState(
                id = alertSequence,
                message = message,
                isError = isError,
            )
        }

        LaunchedEffect(activeTopAlert?.id) {
            val current = activeTopAlert ?: return@LaunchedEffect
            delay(if (current.isError) 3600L else 2600L)
            if (activeTopAlert?.id == current.id) {
                activeTopAlert = null
            }
        }

        var showFormSheet by remember { mutableStateOf(false) }
        var showStaffSheet by remember { mutableStateOf(false) }
        var showThemeDialog by remember { mutableStateOf(false) }
        var editingMedicine by remember { mutableStateOf<Medicine?>(null) }
        var prefilledBarcode by remember { mutableStateOf("") }
        var detailMedicineId by remember { mutableStateOf<Long?>(null) }
        var reportsInitialTab by remember { mutableIntStateOf(0) }
        var pendingBackupJson by remember { mutableStateOf<String?>(null) }
        var lastBackgroundedAt by remember { mutableLongStateOf(0L) }

        val createBackupLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("application/json"),
        ) { uri ->
            val content = pendingBackupJson
            pendingBackupJson = null
            if (uri != null && content != null) {
                runCatching {
                    val out = context.contentResolver.openOutputStream(uri)
                        ?: error("تعذر فتح مسار الحفظ المحدد")
                    out.use { it.write(content.toByteArray(Charsets.UTF_8)) }
                }.onSuccess {
                    viewModel.notifyBackupFileSaved(success = true)
                }.onFailure { err ->
                    viewModel.notifyBackupFileSaved(success = false, errorDetail = err.localizedMessage)
                }
            }
        }

        val openBackupLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument(),
        ) { uri ->
            if (uri != null) {
                runCatching {
                    context.contentResolver.openInputStream(uri)
                        ?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() }
                        ?: error("تعذر قراءة الملف المختار")
                }.onSuccess { text ->
                    if (text.isBlank()) {
                        viewModel.notifyBackupFileReadError("الملف فارغ")
                    } else {
                        viewModel.previewBackupRestore(text)
                    }
                }.onFailure { err ->
                    viewModel.notifyBackupFileReadError(err.localizedMessage)
                }
            }
        }

        fun navigateTopLevel(route: String) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        // Auto-lock active session if the app stays in background for >= 5 minutes.
        DisposableEffect(lifecycleOwner, uiState.currentUser != null) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_STOP -> {
                        if (uiState.currentUser != null) {
                            lastBackgroundedAt = System.currentTimeMillis()
                        }
                    }
                    Lifecycle.Event.ON_START -> {
                        if (uiState.currentUser != null && lastBackgroundedAt > 0L) {
                            val elapsed = System.currentTimeMillis() - lastBackgroundedAt
                            if (elapsed >= 5 * 60 * 1000L) {
                                showStaffSheet = false
                                detailMedicineId = null
                                showFormSheet = false
                                viewModel.logout(lockReason = "تم قفل الجلسة تلقائياً بعد 5 دقائق من الخمول — أعد إدخال كلمة المرور")
                            }
                            lastBackgroundedAt = 0L
                        }
                    }
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        // Trigger lightweight daily local auto-backup once after authenticated start.
        LaunchedEffect(uiState.currentUser?.id) {
            if (uiState.currentUser != null) {
                viewModel.runDailyAutoBackupIfDue(context.applicationContext)
            }
        }

        LaunchedEffect(viewModel) {
            viewModel.events.collect { event ->
                when (event) {
                    is PharmacyUiEvent.ShowMessage -> {
                        // Instant top banner (0ms for errors, 100ms fade for info) — never blocks subsequent events.
                        showTopAlert(event.message, isError = event.isError)
                    }
                    is PharmacyUiEvent.PlaySound -> {
                        soundPlayer.play(event.sound)
                    }
                    is PharmacyUiEvent.InvoiceCompletedHaptic -> {
                        runCatching { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
                    }
                    is PharmacyUiEvent.ScanSuccessHaptic -> {
                        runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                    }
                    is PharmacyUiEvent.OpenAddMedicineWithBarcode -> {
                        editingMedicine = null
                        prefilledBarcode = event.barcode
                        showFormSheet = true
                    }
                    is PharmacyUiEvent.ShareCsvFile -> {
                        runCatching {
                            val uri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                event.file,
                            )
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/csv"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                putExtra(Intent.EXTRA_SUBJECT, event.title)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, event.title))
                        }.onFailure {
                            showTopAlert("تعذر فتح نافذة مشاركة الملف على هذا الجهاز", isError = true)
                        }
                    }
                    is PharmacyUiEvent.ShareInvoiceText -> {
                        runCatching {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "فاتورة ${event.invoiceNumber}")
                                putExtra(Intent.EXTRA_TEXT, event.text)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "مشاركة الفاتورة ${event.invoiceNumber}"))
                        }.onFailure {
                            showTopAlert("تعذر فتح تطبيق المشاركة على هذا الجهاز", isError = true)
                        }
                    }
                    is PharmacyUiEvent.SaveBackupJson -> {
                        pendingBackupJson = event.jsonContent
                        runCatching {
                            createBackupLauncher.launch(event.suggestedName)
                        }.onFailure {
                            pendingBackupJson = null
                            showTopAlert("لا يوجد مدير ملفات متاح لحفظ النسخة الاحتياطية", isError = true)
                        }
                    }
                }
            }
        }

        // First-launch-only offline QR activation gate (blocks auth & main app until activated)
        if (!isAppActivated) {
            Box(modifier = Modifier.fillMaxSize()) {
                GlassAmbientBackdrop()
                ActivationScreen(
                    deviceId = licenseStore.displayDeviceId,
                    initialLockoutSeconds = licenseStore.remainingLockoutSeconds(),
                    isSoundMuted = isSoundMuted,
                    onToggleSoundMute = ::toggleSoundMute,
                    onToggleThemeMode = {
                        viewModel.onThemeModeChanged(
                            if (uiState.themeMode == AppThemeMode.DARK) {
                                AppThemeMode.DAY_GLASS
                            } else {
                                AppThemeMode.DARK
                            },
                        )
                    },
                    onAttemptActivate = { raw ->
                        val res = licenseStore.activate(raw)
                        when (res) {
                            is LicenseVerificationResult.Activated -> {
                                soundPlayer.play(PharmacySound.CHECKOUT_SUCCESS)
                                runCatching { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
                            }
                            is LicenseVerificationResult.InvalidCode -> {
                                soundPlayer.play(PharmacySound.SCAN_ERROR)
                            }
                            is LicenseVerificationResult.LockedOut -> {
                                soundPlayer.play(PharmacySound.CRITICAL_ALERT)
                            }
                        }
                        res
                    },
                    onNotify = { msg, err -> showTopAlert(msg, isError = err) },
                    onActivated = { isAppActivated = true },
                )
                TopAlertBanner(
                    alert = activeTopAlert,
                    onDismiss = { activeTopAlert = null },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .windowInsetsPadding(WindowInsets.safeDrawing),
                )
            }
            return@CompositionLocalProvider
        }

        // Gate app behind initial Admin Setup or Login screen
        if (!uiState.isAuthChecked) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
            return@CompositionLocalProvider
        }

        if (showThemeDialog) {
            ThemeSettingsDialog(
                currentMode = uiState.themeMode,
                onSelectMode = { viewModel.onThemeModeChanged(it) },
                onDismiss = { showThemeDialog = false },
            )
        }

        val activeUser = uiState.currentUser
        if (!uiState.hasAdminAccount || activeUser == null) {
            Box(modifier = Modifier.fillMaxSize()) {
                GlassAmbientBackdrop()
                Scaffold(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                ) { _ ->
                    AuthScreen(
                        hasAdminAccount = uiState.hasAdminAccount,
                        pharmacySettings = uiState.pharmacySettings,
                        rememberedUsername = uiState.rememberedUsername,
                        authErrorMessage = uiState.authErrorMessage,
                        authBusy = uiState.authBusy,
                        onClearError = { viewModel.clearAuthError() },
                        onImportLogo = { uri, onSaved ->
                            viewModel.importLogoFromUri(context, uri, onSaved)
                        },
                        onBootstrapAdmin = { displayName, username, password, pharmacyName, logoPath ->
                            viewModel.bootstrapAdmin(displayName, username, password, pharmacyName, logoPath)
                        },
                        onLogin = { username, password ->
                            viewModel.login(username, password)
                        },
                    )
                }
                TopAlertBanner(
                    alert = activeTopAlert,
                    onDismiss = { activeTopAlert = null },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .windowInsetsPadding(WindowInsets.safeDrawing),
                )
            }
            return@CompositionLocalProvider
        }

        if (showStaffSheet && activeUser.hasPermission(Permission.MANAGE_STAFF)) {
            StaffManagementSheet(
                currentUser = activeUser,
                users = uiState.allUsers,
                pharmacySettings = uiState.pharmacySettings,
                themeMode = uiState.themeMode,
                onThemeModeChanged = { viewModel.onThemeModeChanged(it) },
                onDismiss = { showStaffSheet = false },
                onImportLogo = { uri, onSaved ->
                    viewModel.importLogoFromUri(context, uri, onSaved)
                },
                onUpdateBranding = { name, logoPath ->
                    viewModel.updatePharmacyBranding(name, logoPath)
                },
                onCreateStaff = { displayName, username, password, role, perms, onSuccess ->
                    viewModel.createStaffAccount(displayName, username, password, role, perms, onSuccess)
                },
                onUpdatePermissions = { userId, displayName, role, perms, onSuccess ->
                    viewModel.updateStaffPermissions(userId, displayName, role, perms, onSuccess)
                },
                onToggleActive = { userId, isActive ->
                    viewModel.toggleStaffActive(userId, isActive)
                },
                onUnlock = { userId ->
                    viewModel.unlockAccount(userId)
                },
                onResetPassword = { userId, newPassword, onSuccess ->
                    viewModel.resetStaffPassword(userId, newPassword, onSuccess)
                },
                onDeleteStaff = { userId ->
                    viewModel.deleteStaffAccount(userId)
                },
            )
        }

        if (showFormSheet) {
            MedicineFormSheet(
                existingMedicine = editingMedicine,
                prefilledBarcode = prefilledBarcode,
                currencySymbol = uiState.currencySymbol,
                onDismiss = {
                    showFormSheet = false
                    editingMedicine = null
                    prefilledBarcode = ""
                },
                onSave = { med ->
                    if (editingMedicine == null) {
                        viewModel.addMedicine(med) {
                            showFormSheet = false
                            prefilledBarcode = ""
                        }
                    } else {
                        viewModel.updateMedicine(med) {
                            showFormSheet = false
                            editingMedicine = null
                        }
                    }
                },
            )
        }

        val activeDetailMedicine = remember(detailMedicineId, uiState.allMedicines) {
            detailMedicineId?.let { id -> uiState.allMedicines.firstOrNull { it.id == id } }
        }
        if (activeDetailMedicine != null) {
            MedicineDetailSheet(
                medicine = activeDetailMedicine,
                currencySymbol = uiState.currencySymbol,
                movementsFlow = remember(activeDetailMedicine.id) {
                    viewModel.observeMovementsForMedicine(activeDetailMedicine.id)
                },
                onDismiss = { detailMedicineId = null },
                onEdit = {
                    editingMedicine = activeDetailMedicine
                    prefilledBarcode = ""
                    detailMedicineId = null
                    showFormSheet = true
                },
                onDelete = {
                    viewModel.deleteMedicine(activeDetailMedicine) {
                        detailMedicineId = null
                    }
                },
                onRestock = { qty, note ->
                    viewModel.restockMedicine(activeDetailMedicine.id, qty, note)
                },
                onSellWithInvoice = { qty, note ->
                    detailMedicineId = null
                    viewModel.sellSingleWithInvoice(activeDetailMedicine.id, qty, note)
                },
                onAdjust = { newQty, note ->
                    viewModel.adjustStock(activeDetailMedicine.id, newQty, note)
                },
                canSell = uiState.can(Permission.SELL),
                canManageInventory = uiState.can(Permission.MANAGE_INVENTORY),
                canAdjustPrices = uiState.can(Permission.ADJUST_PRICES),
            )
        }

        uiState.generatedInvoice?.let { invWithItems ->
            InvoiceReceiptSheet(
                invoiceWithItems = invWithItems,
                currency = uiState.currencySymbol,
                pharmacyName = uiState.pharmacySettings.pharmacyName.ifBlank { "صيدليتي" },
                pharmacyLogoPath = uiState.pharmacySettings.logoPath,
                canVoidInvoice = uiState.can(Permission.VOID_INVOICES),
                canViewProfit = uiState.can(Permission.VIEW_REPORTS),
                onDismiss = { viewModel.dismissGeneratedInvoice() },
                onShare = { paidAmount -> viewModel.shareInvoice(invWithItems, paidAmount) },
                onVoidInvoice = { reason -> viewModel.voidInvoice(invWithItems.invoice.id, reason) },
            )
        }

        uiState.pendingRestoreBackup?.let { preview ->
            val dateLabel = remember(preview.exportedAtMillis) {
                if (preview.exportedAtMillis > 0L) {
                    SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.ENGLISH).format(Date(preview.exportedAtMillis))
                } else {
                    "غير محدد"
                }
            }
            ScaleFadeDialog(
                onDismissRequest = { viewModel.dismissPendingBackupRestore() },
                title = { Text("تأكيد استعادة النسخة الاحتياطية") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "سيتم استبدال بيانات الأدوية والفواتير والحركات الحالية بمحتوى هذه النسخة:",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (preview.pharmacyName.isNotBlank()) {
                            Text("• الصيدلية: ${preview.pharmacyName}", style = MaterialTheme.typography.bodySmall)
                        }
                        Text("• تاريخ النسخة: $dateLabel", style = MaterialTheme.typography.bodySmall)
                        Text("• الأدوية: ${preview.medicinesCount}", style = MaterialTheme.typography.bodySmall)
                        Text("• الفواتير: ${preview.invoicesCount}", style = MaterialTheme.typography.bodySmall)
                        Text("• الحركات: ${preview.movementsCount}", style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = "ملاحظة: تبقى حسابات الموظفين وكلمات المرور محفوظة محلياً ولا تُستبدل.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { viewModel.confirmPendingBackupRestore() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.semanticColors.danger,
                            contentColor = androidx.compose.ui.graphics.Color.White,
                        ),
                        modifier = Modifier.testTag("confirm_restore_backup_button"),
                    ) {
                        Text("استبدال واستعادة")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.dismissPendingBackupRestore() }) {
                        Text(stringResource(R.string.cancel))
                    }
                },
            )
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            GlassAmbientBackdrop()

            Scaffold(
                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (!useRail) {
                        CalmBottomNavigationBar(
                            currentRoute = currentRoute,
                            cartUnits = uiState.cartTotalUnits,
                            alertsCount = uiState.metrics.totalAlertsCount,
                            onSelectRoute = ::navigateTopLevel,
                            onOpenScanner = {
                                viewModel.onScannerModeChanged(
                                    if (uiState.can(Permission.SELL)) ScannerMode.DISPENSE else ScannerMode.CHECK,
                                )
                                navigateTopLevel(Routes.SCANNER)
                            },
                        )
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            header = {
                                FloatingActionButton(
                                    onClick = {
                                        viewModel.onScannerModeChanged(
                                            if (uiState.can(Permission.SELL)) ScannerMode.DISPENSE else ScannerMode.CHECK,
                                        )
                                        navigateTopLevel(Routes.SCANNER)
                                    },
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp),
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .padding(top = 8.dp, bottom = 12.dp)
                                        .testTag("nav_scan_rail"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.QrCodeScanner,
                                        contentDescription = stringResource(R.string.cd_scan_barcode),
                                    )
                                }
                            },
                        ) {
                            allTabItems.forEach { item ->
                                val selected = currentRoute == item.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(item.route) },
                                    icon = {
                                        NavIconWithBadge(
                                            item = item,
                                            selected = selected,
                                            cartUnits = uiState.cartTotalUnits,
                                            alertsCount = uiState.metrics.totalAlertsCount,
                                        )
                                    },
                                    label = { Text(stringResource(item.labelRes), maxLines = 1) },
                                    modifier = Modifier.testTag("${item.testTag}_rail"),
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = Routes.DASHBOARD,
                        enterTransition = { PharmacyMotion.screenFadeThroughEnter() },
                        exitTransition = { PharmacyMotion.screenFadeThroughExit() },
                        popEnterTransition = { PharmacyMotion.screenFadeThroughEnter() },
                        popExitTransition = { PharmacyMotion.screenFadeThroughExit() },
                        modifier = Modifier.weight(1f),
                    ) {
                        composable(Routes.DASHBOARD) {
                            DashboardScreen(
                                uiState = uiState,
                                isSoundMuted = isSoundMuted,
                                onToggleSoundMute = ::toggleSoundMute,
                                onCurrencyChanged = { viewModel.onCurrencyChanged(it) },
                                onSearchSubmit = { query ->
                                    viewModel.onSearchQueryChanged(query)
                                    navigateTopLevel(Routes.INVENTORY)
                                },
                                onOpenScanner = { mode ->
                                    viewModel.onScannerModeChanged(mode)
                                    navigateTopLevel(Routes.SCANNER)
                                },
                                onOpenAddMedicine = {
                                    editingMedicine = null
                                    prefilledBarcode = ""
                                    showFormSheet = true
                                },
                                onOpenInventoryWithFilter = { filter: InventoryFilter ->
                                    viewModel.onFilterSelected(filter)
                                    navigateTopLevel(Routes.INVENTORY)
                                },
                                onOpenReports = { tab ->
                                    reportsInitialTab = tab
                                    navigateTopLevel(Routes.REPORTS)
                                },
                                onMedicineClick = { med -> detailMedicineId = med.id },
                                onInvoiceClick = { inv -> viewModel.openInvoiceViewer(inv) },
                                onLoadDemoData = { viewModel.loadDemoData() },
                                onOpenStaffManagement = { showStaffSheet = true },
                                onOpenThemeSettings = { showThemeDialog = true },
                                onLogout = {
                                    showStaffSheet = false
                                    detailMedicineId = null
                                    showFormSheet = false
                                    viewModel.logout()
                                },
                            )
                        }

                        composable(Routes.INVENTORY) {
                            InventoryScreen(
                                uiState = uiState,
                                onSearchChanged = { viewModel.onSearchQueryChanged(it) },
                                onFilterSelected = { viewModel.onFilterSelected(it) },
                                onSortSelected = { viewModel.onSortSelected(it) },
                                onMedicineClick = { med -> detailMedicineId = med.id },
                                onAddMedicineClick = {
                                    editingMedicine = null
                                    prefilledBarcode = ""
                                    showFormSheet = true
                                },
                                onScanBarcodeClick = {
                                    viewModel.onScannerModeChanged(ScannerMode.CHECK)
                                    navigateTopLevel(Routes.SCANNER)
                                },
                                onLoadDemoData = { viewModel.loadDemoData() },
                            )
                        }

                        composable(Routes.SCANNER) {
                            ScannerScreen(
                                uiState = uiState,
                                isSoundMuted = isSoundMuted,
                                onToggleSoundMute = ::toggleSoundMute,
                                onModeChanged = { viewModel.onScannerModeChanged(it) },
                                onBarcodeDetected = { viewModel.onBarcodeScanned(it) },
                                onDismissResult = { viewModel.dismissScannerResult() },
                                onQuickDispenseOne = { med ->
                                    viewModel.dismissScannerResult()
                                    viewModel.sellSingleWithInvoice(med.id, 1, "بيع عبر الماسح")
                                },
                                onQuickRestock = { med, qty -> viewModel.restockMedicine(med.id, qty, "توريد عبر الماسح") },
                                onAddNewWithBarcode = { barcode ->
                                    editingMedicine = null
                                    prefilledBarcode = barcode
                                    showFormSheet = true
                                },
                                onOpenMedicineDetail = { med -> detailMedicineId = med.id },
                                onUpdateCartQuantity = { med, qty -> viewModel.updateCartItemQuantity(med, qty) },
                                onClearCart = { viewModel.clearDispenseCart() },
                                onFinishAndCreateInvoice = { viewModel.confirmSaleAndCreateInvoice() },
                                onGoToDispenseCart = { navigateTopLevel(Routes.DISPENSE) },
                            )
                        }

                        composable(Routes.DISPENSE) {
                            DispenseScreen(
                                uiState = uiState,
                                isSoundMuted = isSoundMuted,
                                onToggleSoundMute = ::toggleSoundMute,
                                onOpenScannerForDispense = {
                                    viewModel.onScannerModeChanged(ScannerMode.DISPENSE)
                                    navigateTopLevel(Routes.SCANNER)
                                },
                                onAddMedicineToCart = { viewModel.addToDispenseCart(it) },
                                onUpdateCartQuantity = { med, qty -> viewModel.updateCartItemQuantity(med, qty) },
                                onClearCart = { viewModel.clearDispenseCart() },
                                onCustomerNameChanged = { viewModel.onCustomerNameChanged(it) },
                                onPaymentMethodSelected = { viewModel.onPaymentMethodSelected(it) },
                                onDiscountChanged = { viewModel.onDiscountChanged(it) },
                                onNoteChanged = { viewModel.onDispenseNoteChanged(it) },
                                onConfirmSale = { viewModel.confirmSaleAndCreateInvoice() },
                            )
                        }

                        composable(Routes.REPORTS) {
                            LogsAlertsScreen(
                                uiState = uiState,
                                initialTab = reportsInitialTab,
                                onMovementFilterSelected = { viewModel.onMovementFilterSelected(it) },
                                onInvoiceSearchChanged = { viewModel.onInvoiceSearchQueryChanged(it) },
                                onInvoiceClick = { inv -> viewModel.openInvoiceViewer(inv) },
                                onMedicineClick = { med -> detailMedicineId = med.id },
                                onExportInventoryCsv = { viewModel.exportInventoryCsv(context) },
                                onExportSalesCsv = { viewModel.exportSalesCsv(context) },
                                onBackupExport = { viewModel.prepareBackupExport() },
                                onBackupRestore = {
                                    runCatching {
                                        openBackupLauncher.launch(arrayOf("application/json", "text/*"))
                                    }.onFailure {
                                        showTopAlert("لا يوجد مدير ملفات متاح لاختيار النسخة الاحتياطية", isError = true)
                                    }
                                },
                            )
                        }
                    }
                }
            }

            TopAlertBanner(
                alert = activeTopAlert,
                onDismiss = { activeTopAlert = null },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            )
        }
    }
}

/**
 * Floating Obsidian Pill Navigation Dock inspired by the reference design.
 * Active destination expands smoothly with a spring-animated Coral-Orange pill showing icon + label.
 * Explicitly respects WindowInsets.navigationBars for gesture/3-button nav safety.
 */
@Composable
private fun CalmBottomNavigationBar(
    currentRoute: String,
    cartUnits: Int,
    alertsCount: Int,
    onSelectRoute: (String) -> Unit,
    onOpenScanner: () -> Unit,
) {
    val semantic = MaterialTheme.semanticColors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp),
            color = semantic.dockBackground,
            shape = RoundedCornerShape(50.dp),
            border = BorderStroke(1.2.dp, semantic.dockBorder),
            shadowElevation = if (semantic.isDark) 8.dp else 10.dp,
            tonalElevation = 0.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                startNavItems.forEach { item ->
                    FloatingDockTabItem(
                        item = item,
                        selected = currentRoute == item.route,
                        cartUnits = cartUnits,
                        alertsCount = alertsCount,
                        onClick = { onSelectRoute(item.route) },
                    )
                }

                // Prominent Scanner Pill / Circle inside dock
                val scanSelected = currentRoute == Routes.SCANNER
                val scanBg by animateColorAsState(
                    targetValue = when {
                        scanSelected -> semantic.lime
                        semantic.isDark -> semantic.obsidianElevated
                        else -> semantic.obsidian
                    },
                    animationSpec = tween(PharmacyMotion.SCREEN_FADE_MS, easing = PharmacyMotion.Easing),
                    label = "scan_pill_bg",
                )
                val scanFg by animateColorAsState(
                    targetValue = if (scanSelected) semantic.onLime else semantic.lime,
                    animationSpec = tween(PharmacyMotion.SCREEN_FADE_MS, easing = PharmacyMotion.Easing),
                    label = "scan_pill_fg",
                )
                Surface(
                    onClick = onOpenScanner,
                    shape = CircleShape,
                    color = scanBg,
                    contentColor = scanFg,
                    border = BorderStroke(
                        width = 1.5.dp,
                        color = if (scanSelected) semantic.lime else semantic.lime.copy(alpha = 0.55f),
                    ),
                    modifier = Modifier.testTag("nav_scan"),
                ) {
                    Box(
                        modifier = Modifier.size(48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCodeScanner,
                            contentDescription = stringResource(R.string.cd_scan_barcode),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                endNavItems.forEach { item ->
                    FloatingDockTabItem(
                        item = item,
                        selected = currentRoute == item.route,
                        cartUnits = cartUnits,
                        alertsCount = alertsCount,
                        onClick = { onSelectRoute(item.route) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingDockTabItem(
    item: NavItem,
    selected: Boolean,
    cartUnits: Int,
    alertsCount: Int,
    onClick: () -> Unit,
) {
    val semantic = MaterialTheme.semanticColors
    val bgColor by animateColorAsState(
        targetValue = if (selected) semantic.coral else androidx.compose.ui.graphics.Color.Transparent,
        animationSpec = tween(PharmacyMotion.SCREEN_FADE_MS, easing = PharmacyMotion.Easing),
        label = "dock_tab_bg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) semantic.onCoral else semantic.dockItemMuted,
        animationSpec = tween(PharmacyMotion.SCREEN_FADE_MS, easing = PharmacyMotion.Easing),
        label = "dock_tab_fg",
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50.dp),
        color = bgColor,
        modifier = Modifier
            .height(48.dp)
            .widthIn(min = 48.dp)
            .animateContentSize(
                animationSpec = tween(PharmacyMotion.SCREEN_FADE_MS, easing = PharmacyMotion.Easing),
            )
            .testTag(item.testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (selected) 12.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            NavIconWithBadge(
                item = item,
                selected = selected,
                cartUnits = cartUnits,
                alertsCount = alertsCount,
                tint = contentColor,
            )
            AnimatedVisibility(
                visible = selected,
                enter = fadeIn(tween(PharmacyMotion.SCREEN_FADE_MS, easing = PharmacyMotion.Easing)) +
                    expandHorizontally(
                        animationSpec = tween(PharmacyMotion.SCREEN_FADE_MS, easing = PharmacyMotion.Easing),
                    ),
                exit = fadeOut(tween(PharmacyMotion.SCREEN_EXIT_MS, easing = PharmacyMotion.Easing)) +
                    shrinkHorizontally(
                        animationSpec = tween(PharmacyMotion.ALERT_INFO_MS, easing = PharmacyMotion.Easing),
                    ),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(item.labelRes),
                        style = MaterialTheme.typography.labelMedium,
                        color = contentColor,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun NavIconWithBadge(
    item: NavItem,
    selected: Boolean,
    cartUnits: Int,
    alertsCount: Int,
    tint: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Unspecified,
) {
    val semantic = MaterialTheme.semanticColors
    val icon = if (selected) item.selectedIcon else item.unselectedIcon
    val badgeCount = when (item.route) {
        Routes.DISPENSE -> cartUnits
        Routes.REPORTS -> alertsCount
        else -> 0
    }
    if (badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = if (item.route == Routes.REPORTS) {
                        semantic.warning
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    contentColor = androidx.compose.ui.graphics.Color.White,
                ) {
                    Text(if (badgeCount > 99) "99+" else "$badgeCount")
                }
            },
        ) {
            Icon(
                imageVector = icon,
                contentDescription = stringResource(item.labelRes),
                tint = tint,
                modifier = Modifier.size(22.dp),
            )
        }
    } else {
        Icon(
            imageVector = icon,
            contentDescription = stringResource(item.labelRes),
            tint = tint,
            modifier = Modifier.size(22.dp),
        )
    }
}
