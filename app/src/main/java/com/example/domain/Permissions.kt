package com.example.domain

enum class UserRole(val labelAr: String) {
    ADMIN("مدير النظام"),
    PHARMACIST("صيدلي"),
    CASHIER("كاشير / صرف"),
    INVENTORY_CLERK("أمين مخزن"),
}

enum class Permission(val labelAr: String, val descriptionAr: String) {
    SELL("البيع والصرف", "مسح الباركود، إدارة سلة الصرف، وإصدار الفواتير"),
    APPLY_DISCOUNT("منح الخصومات", "تطبيق خصم على الفاتورة ضمن الحد المسموح"),
    MANAGE_INVENTORY("إدارة المخزون", "إضافة الأدوية، التوريد، الجرد، وتعديل البيانات"),
    ADJUST_PRICES("تعديل الأسعار والحذف", "تغيير أسعار البيع والتكلفة أو حذف الأصناف"),
    VOID_INVOICES("إلغاء / إرجاع الفواتير", "إلغاء الفواتير وإرجاع الكميات للمستودع"),
    VIEW_REPORTS("التقارير والإحصائيات", "الاطلاع على الأرباح والتقارير المالية والتحليلات"),
    EXPORT_BACKUP("التصدير والنسخ الاحتياطي", "تصدير CSV وحفظ أو استعادة النسخ الاحتياطية"),
    MANAGE_STAFF("إدارة العاملين والشعار", "إضافة وتعديل حسابات الموظفين وشعار الصيدلية"),
}

object PermissionsHelper {
    val allPermissions: Set<Permission> = Permission.entries.toSet()

    fun parseRole(raw: String): UserRole =
        UserRole.entries.firstOrNull { it.name == raw } ?: UserRole.CASHIER

    fun defaultPermissionsFor(role: UserRole): Set<Permission> = when (role) {
        UserRole.ADMIN -> allPermissions
        UserRole.PHARMACIST -> setOf(
            Permission.SELL,
            Permission.APPLY_DISCOUNT,
            Permission.MANAGE_INVENTORY,
            Permission.VOID_INVOICES,
            Permission.VIEW_REPORTS,
        )
        UserRole.CASHIER -> setOf(
            Permission.SELL,
        )
        UserRole.INVENTORY_CLERK -> setOf(
            Permission.MANAGE_INVENTORY,
            Permission.VIEW_REPORTS,
        )
    }

    fun serialize(permissions: Set<Permission>): String =
        permissions.sortedBy { it.ordinal }.joinToString(",") { it.name }

    fun deserialize(csv: String): Set<Permission> {
        if (csv.isBlank()) return emptySet()
        return csv.split(',')
            .mapNotNull { token ->
                val clean = token.trim()
                Permission.entries.firstOrNull { it.name == clean }
            }
            .toSet()
    }

    fun effectivePermissions(role: UserRole, permissionsCsv: String): Set<Permission> {
        return if (role == UserRole.ADMIN) {
            allPermissions
        } else {
            // Non-admin staff can NEVER hold MANAGE_STAFF even if CSV were tampered with.
            deserialize(permissionsCsv) - Permission.MANAGE_STAFF
        }
    }

    fun hasPermission(role: UserRole, permissionsCsv: String, permission: Permission): Boolean {
        if (role == UserRole.ADMIN) return true
        if (permission == Permission.MANAGE_STAFF) return false
        return permission in effectivePermissions(role, permissionsCsv)
    }
}
