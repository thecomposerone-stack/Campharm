package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.PharmacySettings
import com.example.data.model.UserSummary
import com.example.domain.Permission
import com.example.domain.PermissionsHelper
import com.example.domain.UserRole
import com.example.ui.components.ThemeModeSelectorCard
import com.example.ui.state.AppThemeMode
import com.example.ui.theme.semanticColors
import com.example.ui.theme.tabularMono

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffManagementSheet(
    currentUser: UserSummary,
    users: List<UserSummary>,
    pharmacySettings: PharmacySettings,
    themeMode: AppThemeMode = AppThemeMode.DAY_GLASS,
    onThemeModeChanged: (AppThemeMode) -> Unit = {},
    onDismiss: () -> Unit,
    onImportLogo: (Uri, (String) -> Unit) -> Unit,
    onUpdateBranding: (pharmacyName: String, logoPath: String?) -> Unit,
    onCreateStaff: (
        displayName: String,
        username: String,
        password: String,
        role: UserRole,
        permissions: Set<Permission>,
        onSuccess: () -> Unit,
    ) -> Unit,
    onUpdatePermissions: (
        userId: Long,
        displayName: String,
        role: UserRole,
        permissions: Set<Permission>,
        onSuccess: () -> Unit,
    ) -> Unit,
    onToggleActive: (userId: Long, isActive: Boolean) -> Unit,
    onUnlock: (userId: Long) -> Unit,
    onResetPassword: (userId: Long, newPassword: String, onSuccess: () -> Unit) -> Unit,
    onDeleteStaff: (userId: Long) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val semantic = MaterialTheme.semanticColors

    var pharmacyNameDraft by remember(pharmacySettings.pharmacyName) {
        mutableStateOf(pharmacySettings.pharmacyName.ifBlank { "صيدليتي" })
    }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingUser by remember { mutableStateOf<UserSummary?>(null) }
    var resetTarget by remember { mutableStateOf<UserSummary?>(null) }
    var deleteTarget by remember { mutableStateOf<UserSummary?>(null) }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onImportLogo(uri) { savedPath ->
                onUpdateBranding(pharmacyNameDraft, savedPath)
            }
        }
    }

    if (showCreateDialog) {
        StaffEditorDialog(
            title = "إضافة حساب عامل جديد",
            existingUser = null,
            onDismiss = { showCreateDialog = false },
            onSave = { name, user, pass, role, perms ->
                onCreateStaff(name, user, pass, role, perms) {
                    showCreateDialog = false
                }
            },
        )
    }

    editingUser?.let { target ->
        StaffEditorDialog(
            title = "تعديل صلاحيات ${target.displayName}",
            existingUser = target,
            onDismiss = { editingUser = null },
            onSave = { name, _, _, role, perms ->
                onUpdatePermissions(target.id, name, role, perms) {
                    editingUser = null
                }
            },
        )
    }

    resetTarget?.let { target ->
        ResetPasswordDialog(
            user = target,
            onDismiss = { resetTarget = null },
            onConfirm = { newPass ->
                onResetPassword(target.id, newPass) {
                    resetTarget = null
                }
            },
        )
    }

    deleteTarget?.let { target ->
        com.example.ui.components.ScaleFadeDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("حذف حساب ${target.displayName}؟") },
            text = { Text("لن يتمكن هذا الموظف من تسجيل الدخول بعد الحذف، بينما تبقى فواتيره السابقة محفوظة في السجل.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteStaff(target.id)
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("تأكيد الحذف")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("تراجع")
                }
            },
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "إدارة العاملين وهوية الصيدلية",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "صلاحية حصرية لحساب المدير (${currentUser.displayName})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق")
                }
            }

            // Appearance & Theme Mode (Day Glass / Dark / Auto)
            ThemeModeSelectorCard(
                currentMode = themeMode,
                onSelectMode = onThemeModeChanged,
            )

            // Pharmacy branding card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, semantic.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "ترويسة الفاتورة وشعار الصيدلية",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        PharmacyLogoAvatar(
                            logoPath = pharmacySettings.logoPath,
                            sizeDp = 56,
                            clickable = true,
                            onClick = {
                                runCatching {
                                    logoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                }
                            },
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            OutlinedTextField(
                                value = pharmacyNameDraft,
                                onValueChange = { pharmacyNameDraft = it },
                                label = { Text("اسم الصيدلية على الفاتورة") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    logoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("تغيير الشعار")
                        }
                        FilledTonalButton(
                            onClick = { onUpdateBranding(pharmacyNameDraft, null) },
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text("حفظ الاسم")
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "الحسابات المسجلة (${users.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Button(
                    onClick = { showCreateDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("add_staff_button"),
                ) {
                    Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("إضافة عامل")
                }
            }

            users.forEach { user ->
                val locked = user.isCurrentlyLocked()
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, semantic.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("staff_card_${user.username}"),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = user.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(50.dp),
                                        color = if (user.isAdmin) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            semantic.infoContainer
                                        },
                                    ) {
                                        Text(
                                            text = user.role.labelAr,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (user.isAdmin) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                semantic.onInfoContainer
                                            },
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        )
                                    }
                                    if (locked) {
                                        Surface(
                                            shape = RoundedCornerShape(50.dp),
                                            color = semantic.dangerContainer,
                                        ) {
                                            Text(
                                                text = "مقفل",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = semantic.onDangerContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "@${user.username}",
                                    style = MaterialTheme.typography.labelMedium.tabularMono(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = user.isActive,
                                enabled = user.id != currentUser.id,
                                onCheckedChange = { onToggleActive(user.id, it) },
                            )
                        }

                        if (!user.isAdmin) {
                            Text(
                                text = "الصلاحيات: " + user.permissions.joinToString(" • ") { it.labelAr }.ifBlank { "بدون صلاحيات" },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        HorizontalDivider(color = semantic.border)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(onClick = { editingUser = user }) {
                                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("الصلاحيات")
                            }
                            TextButton(onClick = { resetTarget = user }) {
                                Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("كلمة المرور")
                            }
                            if (locked) {
                                TextButton(onClick = { onUnlock(user.id) }) {
                                    Icon(Icons.Outlined.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text("فك القفل")
                                }
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            if (user.id != currentUser.id) {
                                IconButton(onClick = { deleteTarget = user }) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "حذف الحساب",
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StaffEditorDialog(
    title: String,
    existingUser: UserSummary?,
    onDismiss: () -> Unit,
    onSave: (
        displayName: String,
        username: String,
        password: String,
        role: UserRole,
        permissions: Set<Permission>,
    ) -> Unit,
) {
    var displayName by remember { mutableStateOf(existingUser?.displayName.orEmpty()) }
    var username by remember { mutableStateOf(existingUser?.username.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(existingUser?.role ?: UserRole.CASHIER) }
    var selectedPermissions by remember {
        mutableStateOf(
            existingUser?.permissions ?: PermissionsHelper.defaultPermissionsFor(UserRole.CASHIER),
        )
    }

    com.example.ui.components.ScaleFadeDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("الاسم الكامل") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("staff_name_input"),
                )
                if (existingUser == null) {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("اسم المستخدم") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("staff_username_input"),
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("كلمة مرور قوية (8+ أحرف وأرقام)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("staff_password_input"),
                    )
                }

                Text(
                    text = "الدور الوظيفي",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    UserRole.entries.forEach { option ->
                        FilterChip(
                            selected = role == option,
                            onClick = {
                                role = option
                                selectedPermissions = PermissionsHelper.defaultPermissionsFor(option)
                            },
                            label = { Text(option.labelAr) },
                        )
                    }
                }

                if (role != UserRole.ADMIN) {
                    Text(
                        text = "تخصيص الصلاحيات بدقة",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Permission.entries
                        .filter { it != Permission.MANAGE_STAFF }
                        .forEach { perm ->
                            val checked = perm in selectedPermissions
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        selectedPermissions = if (isChecked) {
                                            selectedPermissions + perm
                                        } else {
                                            selectedPermissions - perm
                                        }
                                    },
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(perm.labelAr, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text(perm.descriptionAr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                } else {
                    Text(
                        text = "يمتلك حساب المدير كافة الصلاحيات بشكل كامل.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(displayName, username, password, role, selectedPermissions) },
                modifier = Modifier.testTag("staff_save_button"),
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        },
    )
}

@Composable
private fun ResetPasswordDialog(
    user: UserSummary,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var newPassword by remember { mutableStateOf("") }
    com.example.ui.components.ScaleFadeDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعيين كلمة مرور جديدة") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("الحساب: ${user.displayName} (@${user.username})", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it },
                    label = { Text("كلمة المرور الجديدة (8+ أحرف وأرقام)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(newPassword) }) {
                Text("تحديث")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        },
    )
}
