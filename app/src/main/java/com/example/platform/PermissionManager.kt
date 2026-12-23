package com.example.platform

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat

data class PermissionItemStatus(
    val id: String,
    val title: String,
    val description: String,
    val isGranted: Boolean,
    val isSpecialSetting: Boolean,
    val isRequired: Boolean
)

class PermissionManager(private val context: Context) {

    fun hasMicrophonePermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    fun hasContactsPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    fun hasCalendarPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    fun hasDndAccess(): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return nm.isNotificationPolicyAccessGranted
    }

    fun hasWriteSettingsAccess(): Boolean = Settings.System.canWrite(context)

    fun isIgnoringBatteryOptimizations(): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun getAllStatuses(): List<PermissionItemStatus> = listOf(
        PermissionItemStatus(
            id = "mic",
            title = "Mikrofon (Zorunlu)",
            description = "Türkçe sesli komutları algılamak ve 'Hey Lycus' dinlemesi için gereklidir. Ham ses kaydedilmez.",
            isGranted = hasMicrophonePermission(),
            isSpecialSetting = false,
            isRequired = true
        ),
        PermissionItemStatus(
            id = "notif",
            title = "Bildirimler",
            description = "Ön plan dinleme bildirimi ve zamanlayıcı bitiş uyarıları için kullanılır.",
            isGranted = hasNotificationPermission(),
            isSpecialSetting = false,
            isRequired = false
        ),
        PermissionItemStatus(
            id = "contacts",
            title = "Rehber (İsteğe Bağlı)",
            description = "'Ahmet'i ara' gibi komutlarda kişi numarasını bulup arama ekranını açmak için kullanılır.",
            isGranted = hasContactsPermission(),
            isSpecialSetting = false,
            isRequired = false
        ),
        PermissionItemStatus(
            id = "calendar",
            title = "Takvim (İsteğe Bağlı)",
            description = "Sabah rutininde bugünkü etkinlik sayısını söyleyebilmek için kullanılır.",
            isGranted = hasCalendarPermission(),
            isSpecialSetting = false,
            isRequired = false
        ),
        PermissionItemStatus(
            id = "dnd",
            title = "Rahatsız Etmeyin Erişimi",
            description = "Ders çalışma modunda veya sesli komutla Rahatsız Etmeyin modunu açıp kapatmak için gerekir.",
            isGranted = hasDndAccess(),
            isSpecialSetting = true,
            isRequired = false
        ),
        PermissionItemStatus(
            id = "write_settings",
            title = "Ekran Parlaklığı Ayarı",
            description = "Sesli komutla doğrudan ekran parlaklığını değiştirmek için sistem izni gerekir.",
            isGranted = hasWriteSettingsAccess(),
            isSpecialSetting = true,
            isRequired = false
        ),
        PermissionItemStatus(
            id = "battery",
            title = "Pil Optimizasyonu Muafiyeti",
            description = "Ön plan uyandırma dinlemesinin sistem tarafından kapatılmasını önlemek için isteğe bağlıdır.",
            isGranted = isIgnoringBatteryOptimizations(),
            isSpecialSetting = true,
            isRequired = false
        )
    )

    fun openSpecialSetting(id: String) {
        val intent = when (id) {
            "dnd" -> Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            "write_settings" -> Intent(
                Settings.ACTION_MANAGE_WRITE_SETTINGS,
                Uri.parse("package:${context.packageName}")
            )
            "battery" -> Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            else -> Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}")
            )
        }
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }
}
