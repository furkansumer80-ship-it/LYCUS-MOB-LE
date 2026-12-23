package com.example.platform.integration

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.example.domain.AppCapability

data class AppIntegrationEntry(
    val id: String,
    val displayName: String,
    val packageName: String?,
    val aliases: List<String>,
    val supportedCapabilities: Set<AppCapability>,
    val unsupportedNoteTr: String? = null,
    val directTextInsertionSupported: Boolean = false,
    val fallbackNoteTr: String? = null
)

data class AppIntegrationRuntimeStatus(
    val entry: AppIntegrationEntry,
    val isInstalled: Boolean,
    val isResolvable: Boolean
)

/**
 * Honest capability matrix for third-party and system applications.
 * Never claims direct in-app typing or auto-sending unless Android exposes an official intent/contract.
 */
object AppCapabilityRegistry {

    val entries: List<AppIntegrationEntry> = listOf(
        AppIntegrationEntry(
            id = "gemini",
            displayName = "Google Gemini",
            packageName = "com.google.android.apps.bard",
            aliases = listOf("gemini", "google gemini", "bard"),
            supportedCapabilities = setOf(
                AppCapability.LAUNCH_APP,
                AppCapability.PREPARE_TEXT,
                AppCapability.OPEN_DEEP_LINK
            ),
            directTextInsertionSupported = false,
            unsupportedNoteTr = "Gemini, üçüncü taraf uygulamaların giriş kutusuna doğrudan yazı yazmasına izin veren genel bir API sunmaz.",
            fallbackNoteTr = "Metin panoya kopyalanır, Gemini açılır ve ayrıca Kopyala / Paylaş seçenekleri gösterilir."
        ),
        AppIntegrationEntry(
            id = "youtube",
            displayName = "YouTube",
            packageName = "com.google.android.youtube",
            aliases = listOf("youtube", "yt"),
            supportedCapabilities = setOf(
                AppCapability.LAUNCH_APP,
                AppCapability.SEARCH_CONTENT,
                AppCapability.OPEN_DEEP_LINK,
                AppCapability.OFFICIAL_ACTION
            ),
            directTextInsertionSupported = true,
            fallbackNoteTr = "Uygulama yüklü değilse tarayıcıda YouTube araması açılır."
        ),
        AppIntegrationEntry(
            id = "spotify",
            displayName = "Spotify",
            packageName = "com.spotify.music",
            aliases = listOf("spotify"),
            supportedCapabilities = setOf(
                AppCapability.LAUNCH_APP,
                AppCapability.SEARCH_CONTENT,
                AppCapability.OPEN_DEEP_LINK
            ),
            directTextInsertionSupported = true,
            fallbackNoteTr = "MEDIA_PLAY_FROM_SEARCH veya spotify:search derin bağlantısı kullanılır."
        ),
        AppIntegrationEntry(
            id = "chrome",
            displayName = "Chrome / Tarayıcı",
            packageName = "com.android.chrome",
            aliases = listOf("chrome", "tarayici", "browser", "google"),
            supportedCapabilities = setOf(
                AppCapability.LAUNCH_APP,
                AppCapability.SEARCH_CONTENT,
                AppCapability.OPEN_DEEP_LINK,
                AppCapability.OFFICIAL_ACTION
            ),
            directTextInsertionSupported = true
        ),
        AppIntegrationEntry(
            id = "gmail",
            displayName = "Gmail / E-posta",
            packageName = "com.google.android.gm",
            aliases = listOf("gmail", "e-posta", "eposta", "mail", "email"),
            supportedCapabilities = setOf(
                AppCapability.LAUNCH_APP,
                AppCapability.CREATE_DRAFT,
                AppCapability.OPEN_COMPOSE_SCREEN,
                AppCapability.OFFICIAL_ACTION
            ),
            directTextInsertionSupported = true,
            unsupportedNoteTr = "Otomatik e-posta gönderimi güvenlik nedeniyle kapalıdır; kullanıcı gönderim ekranında onaylar."
        ),
        AppIntegrationEntry(
            id = "messages",
            displayName = "Mesajlar (SMS)",
            packageName = null,
            aliases = listOf("mesaj", "mesajlar", "sms"),
            supportedCapabilities = setOf(
                AppCapability.LAUNCH_APP,
                AppCapability.CREATE_DRAFT,
                AppCapability.OPEN_COMPOSE_SCREEN,
                AppCapability.OFFICIAL_ACTION
            ),
            directTextInsertionSupported = true,
            unsupportedNoteTr = "Play Creator politikaları gereği SEND_SMS izni kullanılmaz; SMS taslağı açılır, gönderimi siz yaparsınız."
        ),
        AppIntegrationEntry(
            id = "maps",
            displayName = "Google Haritalar",
            packageName = "com.google.android.apps.maps",
            aliases = listOf("harita", "haritalar", "maps", "google maps"),
            supportedCapabilities = setOf(
                AppCapability.LAUNCH_APP,
                AppCapability.SEARCH_CONTENT,
                AppCapability.OPEN_DEEP_LINK,
                AppCapability.OFFICIAL_ACTION
            ),
            directTextInsertionSupported = true
        ),
        AppIntegrationEntry(
            id = "whatsapp",
            displayName = "WhatsApp",
            packageName = "com.whatsapp",
            aliases = listOf("whatsapp", "wp"),
            supportedCapabilities = setOf(
                AppCapability.LAUNCH_APP,
                AppCapability.PREPARE_TEXT
            ),
            directTextInsertionSupported = false,
            unsupportedNoteTr = "Kişiye özel otomatik mesaj gönderimi kısıtlıdır; paylaşım veya panoya kopyalama kullanılır."
        ),
        AppIntegrationEntry(
            id = "notes",
            displayName = "Lycus Notlar",
            packageName = null,
            aliases = listOf("not", "notlar", "not defteri"),
            supportedCapabilities = setOf(
                AppCapability.CREATE_DRAFT,
                AppCapability.PREPARE_TEXT,
                AppCapability.VERIFY_RESULT
            ),
            directTextInsertionSupported = true,
            fallbackNoteTr = "Notlar doğrudan Lycus yerel veritabanına kaydedilir (harici not uygulamasıyla senkron değildir)."
        ),
        AppIntegrationEntry(
            id = "calendar",
            displayName = "Takvim",
            packageName = null,
            aliases = listOf("takvim", "calendar"),
            supportedCapabilities = setOf(
                AppCapability.OPEN_SCREEN,
                AppCapability.CREATE_DRAFT,
                AppCapability.OFFICIAL_ACTION
            ),
            directTextInsertionSupported = true
        ),
        AppIntegrationEntry(
            id = "calculator",
            displayName = "Hesap Makinesi",
            packageName = "com.google.android.calculator",
            aliases = listOf("hesap makinesi", "calculator"),
            supportedCapabilities = setOf(
                AppCapability.LAUNCH_APP,
                AppCapability.OFFICIAL_ACTION
            ),
            directTextInsertionSupported = false
        ),
        AppIntegrationEntry(
            id = "camera",
            displayName = "Kamera",
            packageName = null,
            aliases = listOf("kamera", "camera"),
            supportedCapabilities = setOf(
                AppCapability.OPEN_SCREEN,
                AppCapability.OFFICIAL_ACTION
            ),
            directTextInsertionSupported = false
        ),
        AppIntegrationEntry(
            id = "settings",
            displayName = "Sistem Ayarları",
            packageName = null,
            aliases = listOf("ayarlar", "settings"),
            supportedCapabilities = setOf(
                AppCapability.OPEN_SCREEN,
                AppCapability.OFFICIAL_ACTION
            ),
            directTextInsertionSupported = false
        )
    )

    fun findByName(name: String): AppIntegrationEntry? {
        val norm = name.lowercase(java.util.Locale.forLanguageTag("tr-TR"))
            .replace('ı', 'i').replace('ğ', 'g').replace('ü', 'u')
            .replace('ş', 's').replace('ö', 'o').replace('ç', 'c')
            .trim()
        return entries.firstOrNull { entry ->
            entry.id == norm || entry.aliases.any { alias ->
                val na = alias.replace('ı', 'i').replace('ğ', 'g').replace('ü', 'u')
                    .replace('ş', 's').replace('ö', 'o').replace('ç', 'c')
                norm == na || norm.contains(na)
            }
        }
    }

    fun inspectAll(context: Context): List<AppIntegrationRuntimeStatus> {
        val pm = context.packageManager
        return entries.map { entry ->
            val installed = when {
                entry.id == "notes" -> true
                entry.id == "settings" -> true
                entry.id == "messages" -> pm.resolveActivity(
                    Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING),
                    PackageManager.MATCH_DEFAULT_ONLY
                ) != null
                entry.id == "camera" -> pm.resolveActivity(
                    Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
                    PackageManager.MATCH_DEFAULT_ONLY
                ) != null
                entry.id == "calendar" -> pm.resolveActivity(
                    Intent(Intent.ACTION_INSERT).setData(android.provider.CalendarContract.Events.CONTENT_URI),
                    PackageManager.MATCH_DEFAULT_ONLY
                ) != null
                entry.packageName != null -> pm.getLaunchIntentForPackage(entry.packageName) != null
                else -> false
            }
            AppIntegrationRuntimeStatus(
                entry = entry,
                isInstalled = installed,
                isResolvable = installed
            )
        }
    }
}
