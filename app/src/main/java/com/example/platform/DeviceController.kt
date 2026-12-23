package com.example.platform

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.ai.WakeWordMatcher
import com.example.domain.BatteryStatus
import com.example.domain.SettingsSection
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class DeviceController(private val context: Context) {

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private val _isTorchOn = MutableStateFlow(false)
    val isTorchOn: StateFlow<Boolean> = _isTorchOn.asStateFlow()

    private val torchCameraId: String? by lazy {
        try {
            cameraManager?.cameraIdList?.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (_: Exception) {
            null
        }
    }

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == torchCameraId) {
                _isTorchOn.value = enabled
            }
        }
    }

    init {
        try {
            cameraManager?.registerTorchCallback(torchCallback, null)
        } catch (_: Exception) {
            // Device may not expose torch callback
        }
    }

    fun release() {
        try {
            cameraManager?.unregisterTorchCallback(torchCallback)
        } catch (_: Exception) {
        }
    }

    fun setFlashlight(enabled: Boolean): Pair<Boolean, String> {
        val camId = torchCameraId ?: return false to "Bu cihazda el feneri donanımı bulunamadı."
        return try {
            cameraManager?.setTorchMode(camId, enabled)
            _isTorchOn.value = enabled
            true to if (enabled) "El feneri açıldı." else "El feneri kapatıldı."
        } catch (e: Exception) {
            false to "El feneri değiştirilemedi: ${e.localizedMessage ?: "Bilinmeyen hata"}"
        }
    }

    fun getBatteryStatus(): BatteryStatus {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 0
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val type = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> "Prizde şarj oluyor"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB ile şarj oluyor"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Kablosuz şarj oluyor"
            else -> if (isCharging) "Şarj oluyor" else "Pilde çalışıyor"
        }
        return BatteryStatus(pct, isCharging, type)
    }

    fun getCurrentTimeText(): String {
        val fmt = SimpleDateFormat("HH:mm", Locale.forLanguageTag("tr-TR"))
        return fmt.format(Date())
    }

    fun getCurrentDateText(): String {
        val fmt = SimpleDateFormat("d MMMM yyyy, EEEE", Locale.forLanguageTag("tr-TR"))
        return fmt.format(Date())
    }

    fun getDeviceInfoText(): String {
        return "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
    }

    fun setBrightnessPercent(percent: Int): Pair<Boolean, String> {
        val clamped = percent.coerceIn(5, 100)
        if (!Settings.System.canWrite(context)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_WRITE_SETTINGS,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            safeStart(intent)
            return false to "Ekran parlaklığını değiştirmek için 'Sistem ayarlarını değiştir' izni gerekiyor. İzin ekranını açtım."
        }
        return try {
            val value = ((clamped / 100f) * 255f).toInt().coerceIn(10, 255)
            Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, value)
            true to "Ekran parlaklığı yüzde $clamped olarak ayarlandı."
        } catch (_: Exception) {
            false to "Ekran parlaklığı ayarlanamadı."
        }
    }

    fun setDoNotDisturb(enabled: Boolean): Pair<Boolean, String> {
        if (!notificationManager.isNotificationPolicyAccessGranted) {
            safeStart(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            return false to "Rahatsız Etmeyin modunu yönetmek için bildirim politikası izni gerekiyor. Ayar ekranını açtım."
        }
        return try {
            notificationManager.setInterruptionFilter(
                if (enabled) NotificationManager.INTERRUPTION_FILTER_PRIORITY
                else NotificationManager.INTERRUPTION_FILTER_ALL
            )
            true to if (enabled) "Rahatsız Etmeyin modu açıldı." else "Rahatsız Etmeyin modu kapatıldı."
        } catch (_: Exception) {
            false to "Rahatsız Etmeyin modu değiştirilemedi."
        }
    }

    fun openSettings(section: SettingsSection): Pair<Boolean, String> {
        val action = when (section) {
            SettingsSection.WIFI -> Settings.ACTION_WIFI_SETTINGS
            SettingsSection.BLUETOOTH -> Settings.ACTION_BLUETOOTH_SETTINGS
            SettingsSection.DISPLAY -> Settings.ACTION_DISPLAY_SETTINGS
            SettingsSection.SOUND -> Settings.ACTION_SOUND_SETTINGS
            SettingsSection.BATTERY -> Intent.ACTION_POWER_USAGE_SUMMARY
            SettingsSection.APPS -> Settings.ACTION_APPLICATION_SETTINGS
            SettingsSection.DND -> Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS
            SettingsSection.ASSISTANT -> Settings.ACTION_VOICE_INPUT_SETTINGS
            SettingsSection.GENERAL -> Settings.ACTION_SETTINGS
        }
        return if (safeStart(Intent(action))) {
            true to "${section.labelTr} açıldı."
        } else {
            safeStart(Intent(Settings.ACTION_SETTINGS))
            true to "Ayarlar açıldı."
        }
    }

    fun setAlarm(hour: Int, minute: Int, label: String?): Pair<Boolean, String> {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
            putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
            putExtra(AlarmClock.EXTRA_MESSAGE, label ?: "Lycus Alarm")
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val timeFormatted = String.format(Locale.US, "%02d:%02d", hour, minute)
        return if (safeStart(intent)) {
            true to "Saat $timeFormatted için alarm kurma ekranı açıldı."
        } else {
            false to "Saat $timeFormatted için alarm uygulaması bulunamadı."
        }
    }

    fun startSystemTimer(seconds: Int, label: String?): Pair<Boolean, String> {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            putExtra(AlarmClock.EXTRA_MESSAGE, label ?: "Lycus Zamanlayıcı")
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (safeStart(intent)) {
            true to "${seconds / 60} dakikalık zamanlayıcı başlatıldı."
        } else {
            false to "Sistem saat uygulaması yanıt vermedi, uygulama içi zamanlayıcı başlatıldı."
        }
    }

    fun createCalendarEvent(title: String): Pair<Boolean, String> {
        val start = System.currentTimeMillis() + 3600_000L
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, title)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, start + 3600_000L)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (safeStart(intent)) true to "'$title' için takvim etkinliği ekranı açıldı."
        else false to "Takvim uygulaması bulunamadı."
    }

    fun getTodayCalendarCount(): Int? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
            return null
        }
        return try {
            val start = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
            }.timeInMillis
            val end = start + 86_400_000L
            context.contentResolver.query(
                CalendarContract.Events.CONTENT_URI,
                arrayOf(CalendarContract.Events._ID),
                "${CalendarContract.Events.DTSTART} >= ? AND ${CalendarContract.Events.DTSTART} <= ?",
                arrayOf(start.toString(), end.toString()),
                null
            )?.use { it.count } ?: 0
        } catch (_: Exception) {
            null
        }
    }

    fun openApp(targetName: String): Pair<Boolean, String> {
        val norm = WakeWordMatcher.normalize(targetName)

        // Special system intents
        if (norm.contains("kamera") || norm.contains("camera")) {
            val ok = safeStart(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
            return if (ok) true to "Kamera açıldı." else false to "Kamera uygulaması bulunamadı."
        }
        if (norm.contains("ayar") || norm.contains("settings")) {
            return openSettings(SettingsSection.GENERAL)
        }
        if (norm.contains("saat") || norm.contains("alarm") || norm.contains("clock")) {
            val ok = safeStart(Intent(AlarmClock.ACTION_SHOW_ALARMS))
            return if (ok) true to "Saat uygulaması açıldı." else false to "Saat uygulaması bulunamadı."
        }
        if (norm.contains("telefon") || norm.contains("arama")) {
            val ok = safeStart(Intent(Intent.ACTION_DIAL))
            return if (ok) true to "Telefon ekranı açıldı." else false to "Telefon uygulaması bulunamadı."
        }
        if (norm.contains("mesaj")) {
            val ok = safeStart(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING))
            return if (ok) true to "Mesajlar açıldı." else false to "Mesajlar uygulaması bulunamadı."
        }
        if (norm.contains("galeri") || norm.contains("fotograf") || norm.contains("photos")) {
            val ok = safeStart(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_GALLERY))
            return if (ok) true to "Galeri açıldı." else false to "Galeri uygulaması bulunamadı."
        }
        if (norm.contains("hesap makine") || norm.contains("calculator")) {
            val ok = safeStart(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALCULATOR)) ||
                launchPackage("com.google.android.calculator")
            return if (ok) true to "Hesap makinesi açıldı." else false to "Hesap makinesi uygulaması bulunamadı."
        }

        val knownPackages = mapOf(
            "gemini" to "com.google.android.apps.bard",
            "google gemini" to "com.google.android.apps.bard",
            "gmail" to "com.google.android.gm",
            "e-posta" to "com.google.android.gm",
            "mail" to "com.google.android.gm",
            "youtube" to "com.google.android.youtube",
            "youtube music" to "com.google.android.apps.youtube.music",
            "spotify" to "com.spotify.music",
            "whatsapp" to "com.whatsapp",
            "instagram" to "com.instagram.android",
            "haritalar" to "com.google.android.apps.maps",
            "maps" to "com.google.android.apps.maps",
            "chrome" to "com.android.chrome",
            "tarayici" to "com.android.chrome",
            "deezer" to "com.deezer.android.app",
            "fizy" to "com.turkcell.gncplay",
            "apple music" to "com.apple.android.music",
            "twitter" to "com.twitter.android",
            "x" to "com.twitter.android",
            "telegram" to "org.telegram.messenger"
        )

        knownPackages.entries.firstOrNull { norm.contains(it.key) }?.let { entry ->
            if (launchPackage(entry.value)) {
                return true to "${targetName.replaceFirstChar { it.uppercase() }} açıldı."
            }
        }

        // Dynamic search across visible launcher activities
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(mainIntent, 0)
        val match = apps.firstOrNull { info ->
            val label = WakeWordMatcher.normalize(info.loadLabel(pm).toString())
            label == norm || label.contains(norm) || norm.contains(label)
        }
        if (match != null) {
            val launch = pm.getLaunchIntentForPackage(match.activityInfo.packageName)
            if (launch != null && safeStart(launch)) {
                return true to "${match.loadLabel(pm)} açıldı."
            }
        }

        return false to "'$targetName' uygulaması cihazda yüklü değil veya görünürlük izni yok."
    }

    fun webSearch(query: String): Pair<Boolean, String> {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=${Uri.encode(query)}"))
        return if (safeStart(intent)) true to "'$query' internette aranıyor."
        else false to "Tarayıcı uygulaması açılamadı."
    }

    fun openMaps(query: String, navigate: Boolean): Pair<Boolean, String> {
        val uri = if (navigate) {
            Uri.parse("google.navigation:q=${Uri.encode(query)}")
        } else {
            Uri.parse("geo:0,0?q=${Uri.encode(query)}")
        }
        val ok = safeStart(Intent(Intent.ACTION_VIEW, uri)) ||
            safeStart(Intent(Intent.ACTION_VIEW, Uri.parse("https://maps.google.com/?q=${Uri.encode(query)}")))
        return if (ok) {
            true to if (navigate) "$query için navigasyon açıldı." else "Haritalarda $query aranıyor."
        } else {
            false to "Harita uygulaması açılamadı."
        }
    }

    fun openSmsDraft(recipient: String?, message: String?): Pair<Boolean, String> {
        val cleanRecipient = recipient?.trim().orEmpty()
        val cleanMessage = message?.trim().orEmpty()

        // Validate recipient if provided as a phone number
        val phoneTarget = when {
            cleanRecipient.isEmpty() -> ""
            isPhoneLike(cleanRecipient) -> {
                val normalized = cleanRecipient.filter { it.isDigit() || it == '+' }
                if (normalized.count { it.isDigit() } < 3) {
                    return false to "Geçerli bir telefon numarası bulunamadı: '$cleanRecipient'."
                }
                normalized
            }
            else -> {
                // Contact name lookup happens upstream via lookupContactMatches; fallback if called directly
                when (val lookup = lookupContactMatches(cleanRecipient)) {
                    is com.example.domain.ContactLookupResult.SingleMatch -> lookup.match.phoneNumber
                    is com.example.domain.ContactLookupResult.MultipleMatches ->
                        return false to "'$cleanRecipient' için birden fazla kişi bulundu. Lütfen hangi kişiyi kastettiğinizi seçin."
                    com.example.domain.ContactLookupResult.PermissionMissing ->
                        return false to "Kişi adını numaraya çevirmek için Rehber (READ_CONTACTS) izni gerekiyor."
                    com.example.domain.ContactLookupResult.NotFound ->
                        return false to "Rehberde '$cleanRecipient' adlı bir kişi bulunamadı."
                }
            }
        }

        // Do NOT over-encode '+' in smsto: URIs so Android Messages parses international numbers cleanly.
        val smstoUri = if (phoneTarget.isNotBlank()) {
            Uri.parse("smsto:${phoneTarget.replace(" ", "")}")
        } else {
            Uri.parse("smsto:")
        }
        val intent = Intent(Intent.ACTION_SENDTO, smstoUri).apply {
            if (cleanMessage.isNotBlank()) {
                putExtra("sms_body", cleanMessage)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val resolved = context.packageManager.resolveActivity(intent, 0)
        return if (resolved != null && safeStart(intent)) {
            val targetLabel = if (cleanRecipient.isNotBlank()) "$cleanRecipient için " else ""
            true to "${targetLabel}SMS taslağı mesaj uygulamasında açıldı. Gönderimi onaylamadan mesaj iletilmez."
        } else {
            // Fallback to generic text/plain share only if message body exists
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                if (cleanMessage.isNotBlank()) putExtra(Intent.EXTRA_TEXT, cleanMessage)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (cleanMessage.isNotBlank() && safeStart(Intent.createChooser(shareIntent, "Mesaj uygulamasını seç"))) {
                true to "Varsayılan SMS uygulaması bulunamadı; mesaj paylaşım menüsü açıldı."
            } else {
                false to "Cihazda SMS gönderebilecek varsayılan mesaj uygulaması bulunamadı."
            }
        }
    }

    fun openDialer(target: String): Pair<Boolean, String> {
        val clean = target.trim()
        val number = if (isPhoneLike(clean)) {
            clean.filter { it.isDigit() || it == '+' }
        } else {
            when (val lookup = lookupContactMatches(clean)) {
                is com.example.domain.ContactLookupResult.SingleMatch -> lookup.match.phoneNumber
                is com.example.domain.ContactLookupResult.MultipleMatches ->
                    return false to "'$clean' için birden fazla kişi bulundu. Lütfen listeden seçin."
                com.example.domain.ContactLookupResult.PermissionMissing ->
                    return false to "Rehberdeki kişiyi aramak için Rehber izni gerekiyor."
                com.example.domain.ContactLookupResult.NotFound ->
                    return false to "Rehberde '$clean' bulunamadı."
            }
        }
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number"))
        return if (safeStart(intent)) {
            val label = if (number.isNotBlank()) clean else "arama ekranı"
            true to "$label için arama ekranı açıldı. Arama sizin onayınızla başlar."
        } else {
            false to "Telefon uygulaması bulunamadı."
        }
    }

    fun lookupContactMatches(name: String): com.example.domain.ContactLookupResult {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return com.example.domain.ContactLookupResult.PermissionMissing
        }
        val cleanQuery = name.trim()
        if (cleanQuery.isBlank()) return com.example.domain.ContactLookupResult.NotFound
        return try {
            val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
            val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
            val results = mutableListOf<com.example.domain.ContactMatch>()
            val seenNumbers = mutableSetOf<String>()
            context.contentResolver.query(
                uri,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                selection,
                arrayOf("%$cleanQuery%"),
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                while (cursor.moveToNext() && results.size < 6) {
                    val display = cursor.getString(0).orEmpty().trim()
                    val num = cursor.getString(1).orEmpty().trim()
                    val normalizedNum = num.filter { it.isDigit() || it == '+' }
                    if (normalizedNum.isNotBlank() && seenNumbers.add(normalizedNum)) {
                        results.add(com.example.domain.ContactMatch(display, normalizedNum))
                    }
                }
            }
            when {
                results.isEmpty() -> com.example.domain.ContactLookupResult.NotFound
                results.size == 1 -> com.example.domain.ContactLookupResult.SingleMatch(results.first())
                else -> com.example.domain.ContactLookupResult.MultipleMatches(results)
            }
        } catch (_: Exception) {
            com.example.domain.ContactLookupResult.NotFound
        }
    }

    fun isPhoneLike(value: String): Boolean {
        val stripped = value.replace(" ", "").replace("-", "").replace("(", "").replace(")", "")
        return stripped.isNotEmpty() && stripped.all { it.isDigit() || it == '+' } && stripped.count { it.isDigit() } >= 3
    }

    private fun launchPackage(packageName: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        return safeStart(intent)
    }

    private fun safeStart(intent: Intent): Boolean {
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
