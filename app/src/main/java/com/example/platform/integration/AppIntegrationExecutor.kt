package com.example.platform.integration

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.core.DiagnosticLogger
import com.example.core.LogSeverity
import com.example.domain.ExecutionResult
import com.example.domain.PreparedTextFallback
import com.example.domain.TaskChannel
import com.example.domain.TextActionMode

/**
 * Capability-aware execution helpers for opening third-party apps with prepared text,
 * searching YouTube, composing Gmail/email drafts, and providing explicit Copy/Share fallbacks.
 */
class AppIntegrationExecutor(private val context: Context) {

    fun copyToClipboard(label: String, text: String): Boolean {
        return try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: return false
            clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
            true
        } catch (_: Exception) {
            false
        }
    }

    fun shareText(title: String, text: String, targetPackage: String? = null): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
                if (!targetPackage.isNullOrBlank()) {
                    setPackage(targetPackage)
                }
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = if (targetPackage == null) {
                Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            } else {
                intent
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openYouTubeSearch(query: String): ExecutionResult {
        val clean = query.trim()
        if (clean.isBlank()) {
            return ExecutionResult(
                success = false,
                spokenMessage = "YouTube'da aramak için bir konu veya şarkı söyleyin.",
                stepTitle = "YouTube Araması",
                channel = TaskChannel.APP_INTEGRATION
            )
        }
        val ytSearchIntent = Intent(Intent.ACTION_SEARCH).apply {
            setPackage("com.google.android.youtube")
            putExtra("query", clean)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val webUri = Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(clean)}")
        val launchedApp = safeStart(ytSearchIntent)
        val launchedWeb = if (!launchedApp) safeStart(Intent(Intent.ACTION_VIEW, webUri)) else false

        return when {
            launchedApp -> {
                DiagnosticLogger.log("APP_INT", "YouTube araması başlatıldı.", LogSeverity.INFO, "YT_SEARCH")
                ExecutionResult(
                    success = true,
                    spokenMessage = "YouTube açıldı ve '$clean' aranıyor.",
                    stepTitle = "YouTube Araması",
                    channel = TaskChannel.APP_INTEGRATION
                )
            }
            launchedWeb -> {
                DiagnosticLogger.log("APP_INT", "YouTube tarayıcıda açıldı.", LogSeverity.INFO, "YT_WEB")
                ExecutionResult(
                    success = true,
                    spokenMessage = "YouTube uygulaması bulunamadı; tarayıcıda '$clean' araması açıldı.",
                    stepTitle = "YouTube (Tarayıcı)",
                    channel = TaskChannel.APP_INTEGRATION
                )
            }
            else -> ExecutionResult(
                success = false,
                spokenMessage = "YouTube veya tarayıcı açılamadı.",
                stepTitle = "YouTube Hatası",
                channel = TaskChannel.APP_INTEGRATION
            )
        }
    }

    fun openEmailDraft(recipient: String?, subject: String?, body: String?): ExecutionResult {
        val target = recipient.orEmpty().trim()
        val subj = subject.orEmpty().trim()
        val text = body.orEmpty().trim()

        if (target.isNotBlank() && !Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$").matches(target)) {
            return ExecutionResult(
                success = false,
                spokenMessage = "Geçerli bir e-posta adresi belirtilmedi: '$target'.",
                stepTitle = "E-posta Doğrulama",
                channel = TaskChannel.APP_INTEGRATION
            )
        }

        val mailUri = Uri.parse("mailto:${Uri.encode(target)}")
        val intent = Intent(Intent.ACTION_SENDTO, mailUri).apply {
            if (subj.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, subj)
            if (text.isNotBlank()) putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val ok = safeStart(intent)
        return if (ok) {
            DiagnosticLogger.log("APP_INT", "E-posta taslak ekranı açıldı.", LogSeverity.INFO, "MAIL_COMPOSE")
            ExecutionResult(
                success = true,
                spokenMessage = "E-posta taslağı açıldı. Göndermeden önce kontrol edip siz onaylayın.",
                stepTitle = "E-posta Taslağı",
                channel = TaskChannel.APP_INTEGRATION
            )
        } else {
            ExecutionResult(
                success = false,
                spokenMessage = "Cihazda e-posta uygulaması bulunamadı.",
                stepTitle = "E-posta Hatası",
                channel = TaskChannel.APP_INTEGRATION
            )
        }
    }

    fun openAppWithPreparedText(
        appName: String,
        text: String,
        mode: TextActionMode
    ): ExecutionResult {
        val cleanText = text.trim()
        if (cleanText.isBlank()) {
            return ExecutionResult(
                success = false,
                spokenMessage = "Hazırlanacak metin boş. Lütfen 'şunu yaz:' sonrasında metni söyleyin.",
                stepTitle = "Metin Eksik",
                channel = TaskChannel.APP_INTEGRATION
            )
        }

        val entry = AppCapabilityRegistry.findByName(appName)
        val displayName = entry?.displayName ?: appName.replaceFirstChar { it.uppercase() }
        val pkg = entry?.packageName

        if (mode == TextActionMode.COPY_TEXT) {
            val copied = copyToClipboard(displayName, cleanText)
            return ExecutionResult(
                success = copied,
                spokenMessage = if (copied) "Metin panoya kopyalandı." else "Metin panoya kopyalanamadı.",
                stepTitle = "Panoya Kopyalandı",
                channel = TaskChannel.APP_INTEGRATION,
                preparedTextFallback = PreparedTextFallback(displayName, cleanText, "Kullanıcı isteğiyle panoya kopyalandı.", autoCopied = copied)
            )
        }

        // Check app availability
        val launchIntent = pkg?.let { context.packageManager.getLaunchIntentForPackage(it) }
        val isInstalled = launchIntent != null

        // Always copy honestly when direct insertion isn't supported
        val copied = copyToClipboard("$displayName metni", cleanText)

        if (!isInstalled) {
            DiagnosticLogger.log("APP_INT", "$displayName yüklü değil; fallback sunuldu.", LogSeverity.WARN, "APP_MISSING")
            return ExecutionResult(
                success = false,
                spokenMessage = "$displayName cihazda yüklü değil. Metninizi panoya kopyaladım; aşağıdaki Kopyala veya Paylaş düğmelerini kullanabilirsiniz.",
                stepTitle = "$displayName Bulunamadı",
                channel = TaskChannel.APP_INTEGRATION,
                preparedTextFallback = PreparedTextFallback(
                    targetAppName = displayName,
                    text = cleanText,
                    reason = "$displayName uygulaması cihazda yüklü değil veya görünürlük izni yok.",
                    autoCopied = copied
                )
            )
        }

        // For Gemini (and other apps without direct input API), launch honestly and NEVER claim text was inserted.
        val opened = safeStart(launchIntent)
        return if (opened) {
            val reason = entry.unsupportedNoteTr
                ?: "$displayName doğrudan metin eklemeyi desteklemiyor."
            DiagnosticLogger.log("APP_INT", "$displayName açıldı; metin panoya hazırlandı.", LogSeverity.INFO, "PREPARE_TEXT")
            ExecutionResult(
                success = true,
                spokenMessage = "$displayName açıldı. $reason Metninizi panoya kopyaladım; doğrudan yapıştırıp gönderebilirsiniz.",
                stepTitle = "$displayName Açıldı (Metin Hazır)",
                channel = TaskChannel.APP_INTEGRATION,
                preparedTextFallback = PreparedTextFallback(
                    targetAppName = displayName,
                    text = cleanText,
                    reason = reason,
                    autoCopied = copied
                )
            )
        } else {
            ExecutionResult(
                success = false,
                spokenMessage = "$displayName açılamadı. Metninizi panoya kopyaladım.",
                stepTitle = "$displayName Açılamadı",
                channel = TaskChannel.APP_INTEGRATION,
                preparedTextFallback = PreparedTextFallback(
                    targetAppName = displayName,
                    text = cleanText,
                    reason = "Uygulama başlatılamadı.",
                    autoCopied = copied
                )
            )
        }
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
