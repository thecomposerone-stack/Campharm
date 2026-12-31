package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.domain.LicenseVerificationResult
import com.example.ui.components.BarcodeScannerView
import com.example.ui.components.ScaleFadeDialog
import com.example.ui.theme.cairoTabular
import com.example.ui.theme.semanticColors
import kotlinx.coroutines.delay

/**
 * First-launch-only offline QR Activation Gate.
 * Uses the bundled CameraX + ML Kit scanner to read the owner's master activation QR code,
 * displays the short Device ID (for future per-device licensing), and provides an emergency
 * manual key dialog in case a device camera has difficulty focusing.
 */
@Composable
fun ActivationScreen(
    deviceId: String,
    initialLockoutSeconds: Long,
    isSoundMuted: Boolean,
    onToggleSoundMute: () -> Unit,
    onToggleThemeMode: () -> Unit,
    onAttemptActivate: (String) -> LicenseVerificationResult,
    onNotify: (message: String, isError: Boolean) -> Unit,
    onActivated: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val semantic = MaterialTheme.semanticColors

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var torchEnabled by remember { mutableStateOf(false) }
    var showEmergencyDialog by remember { mutableStateOf(false) }
    var manualCode by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var lockoutSeconds by remember { mutableLongStateOf(initialLockoutSeconds) }
    var lastRejectedAt by remember { mutableLongStateOf(0L) }
    var permissionRequestedOnce by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
        permissionRequestedOnce = true
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission && !permissionRequestedOnce) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(lockoutSeconds) {
        if (lockoutSeconds > 0L) {
            delay(1_000L)
            lockoutSeconds = (lockoutSeconds - 1L).coerceAtLeast(0L)
            if (lockoutSeconds == 0L) {
                errorMessage = null
            }
        }
    }

    fun submitCode(raw: String, fromCamera: Boolean) {
        if (lockoutSeconds > 0L) return
        val now = System.currentTimeMillis()
        if (fromCamera && now - lastRejectedAt < 1_600L) return

        when (val result = onAttemptActivate(raw)) {
            is LicenseVerificationResult.Activated -> {
                errorMessage = null
                showEmergencyDialog = false
                onNotify("تم تفعيل النسخة بنجاح على هذا الجهاز", false)
                onActivated()
            }
            is LicenseVerificationResult.InvalidCode -> {
                lastRejectedAt = now
                errorMessage = result.message
                onNotify(result.message, true)
            }
            is LicenseVerificationResult.LockedOut -> {
                lastRejectedAt = now
                lockoutSeconds = result.remainingSeconds
                val msg = "تم إيقاف المحاولات مؤقتاً — انتظر ${result.remainingSeconds} ثانية"
                errorMessage = msg
                onNotify(msg, true)
            }
        }
    }

    if (showEmergencyDialog) {
        ScaleFadeDialog(
            onDismissRequest = { showEmergencyDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Key,
                        contentDescription = null,
                        tint = semantic.coral,
                    )
                    Text("إدخال رمز التفعيل يدوياً")
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "استخدم هذا الخيار كطوارئ إذا تعذر على الكاميرا قراءة رمز الـ QR.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = manualCode,
                            onValueChange = { manualCode = it },
                            label = { Text("CP1-M-XXXX-XXXX-XXXX") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (manualCode.isNotBlank() && lockoutSeconds == 0L) {
                                        submitCode(manualCode, fromCamera = false)
                                    }
                                },
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = semantic.coral,
                                unfocusedBorderColor = semantic.border,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("activation_manual_input"),
                        )
                    }
                    errorMessage?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.danger,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = manualCode.isNotBlank() && lockoutSeconds == 0L,
                    onClick = { submitCode(manualCode, fromCamera = false) },
                    shape = RoundedCornerShape(50.dp),
                    modifier = Modifier.testTag("activation_manual_submit"),
                ) {
                    Text("تفعيل الآن")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmergencyDialog = false }) {
                    Text("إلغاء")
                }
            },
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Top bar: Brand pill + Quick Mute + Quick Theme toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(50.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, semantic.glassBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = semantic.coral,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "تفعيل النسخة",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        onClick = onToggleSoundMute,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, semantic.glassBorder),
                    ) {
                        Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isSoundMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                                contentDescription = if (isSoundMuted) "تشغيل الصوت" else "كتم الصوت",
                                tint = if (isSoundMuted) semantic.danger else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Surface(
                        onClick = onToggleThemeMode,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, semantic.glassBorder),
                    ) {
                        Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (semantic.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = "تبديل المظهر",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            // Editorial title
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "امسح رمز التفعيل",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "يُطلب هذا التفعيل مرة واحدة فقط عند أول تشغيل لربط النسخة بهذا الجهاز.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }

            // Live QR Scanner Glass Card
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = if (semantic.isDark) Color(0xFF0E141C) else Color(0xE8131A26),
                border = BorderStroke(1.5.dp, semantic.glassBorder),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f),
            ) {
                Box(modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(28.dp))) {
                    if (lockoutSeconds > 0L) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = semantic.coral,
                                modifier = Modifier.size(44.dp),
                            )
                            Text(
                                text = "تم قفل المحاولات مؤقتاً",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                            Text(
                                text = "انتظر $lockoutSeconds ثانية ثم أعد المحاولة",
                                style = MaterialTheme.typography.bodyMedium.cairoTabular(FontWeight.Medium),
                                color = Color.White.copy(alpha = 0.85f),
                                textAlign = TextAlign.Center,
                            )
                        }
                    } else if (hasCameraPermission) {
                        BarcodeScannerView(
                            torchEnabled = torchEnabled,
                            isScanningPaused = showEmergencyDialog,
                            accentColor = semantic.lime,
                            onBarcodeDetected = { code -> submitCode(code, fromCamera = true) },
                            modifier = Modifier.fillMaxSize(),
                        )
                        // Torch toggle floating button
                        Surface(
                            onClick = { torchEnabled = !torchEnabled },
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp),
                        ) {
                            Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                                    contentDescription = "الفلاش",
                                    tint = if (torchEnabled) semantic.lime else Color.White,
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(50.dp),
                            color = Color.Black.copy(alpha = 0.58f),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 14.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.QrCodeScanner,
                                    contentDescription = null,
                                    tint = semantic.lime,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "وجّه الكاميرا نحو صورة QR التفعيل",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = null,
                                tint = semantic.lime,
                                modifier = Modifier.size(42.dp),
                            )
                            Text(
                                text = "الكاميرا مطلوبة لمسح رمز التفعيل",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                textAlign = TextAlign.Center,
                            )
                            Button(
                                onClick = {
                                    if (permissionRequestedOnce) {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                                    data = Uri.fromParts("package", context.packageName, null)
                                                },
                                            )
                                        }
                                    } else {
                                        permissionLauncher.launch(Manifest.permission.CAMERA)
                                    }
                                },
                                shape = RoundedCornerShape(50.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = semantic.lime,
                                    contentColor = semantic.onLime,
                                ),
                                modifier = Modifier.height(48.dp),
                            ) {
                                Text(if (permissionRequestedOnce) "فتح الإعدادات" else "السماح بالكاميرا")
                            }
                        }
                    }
                }
            }

            // Inline error feedback
            errorMessage?.let { err ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = semantic.dangerContainer,
                    border = BorderStroke(1.dp, semantic.danger.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("activation_error_banner"),
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.onDangerContainer,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }

            // Bottom Frosted Glass Card: Device ID + Emergency Manual Entry Button
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, semantic.glassBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "معرّف الجهاز",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = deviceId,
                                    style = MaterialTheme.typography.titleMedium.cairoTabular(FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("activation_device_id"),
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                runCatching {
                                    val cm = context.getSystemService(ClipboardManager::class.java)
                                    cm?.setPrimaryClip(ClipData.newPlainText("Device ID", deviceId))
                                    onNotify("تم نسخ معرّف الجهاز", false)
                                }
                            },
                            modifier = Modifier.testTag("activation_copy_device_id"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "نسخ معرّف الجهاز",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { showEmergencyDialog = true },
                        shape = RoundedCornerShape(50.dp),
                        border = BorderStroke(1.dp, semantic.coral.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("activation_emergency_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = null,
                            tint = semantic.coral,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = "إدخال الرمز يدوياً (طوارئ)",
                            color = semantic.coral,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}
