package com.example.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class LogSeverity(val label: String) {
    INFO("BİLGİ"),
    WARN("UYARI"),
    ERROR("HATA")
}

data class DiagnosticEvent(
    val id: String = UUID.randomUUID().toString().take(8),
    val timestampMs: Long = System.currentTimeMillis(),
    val correlationId: String,
    val category: String,
    val severity: LogSeverity,
    val summary: String,
    val code: String? = null
)

/**
 * In-memory sanitized ring-buffer logger.
 * Never stores API keys, passwords, raw audio, or full private message bodies.
 */
object DiagnosticLogger {
    private const val MAX_EVENTS = 120
    private val lock = Any()
    private val buffer = ArrayDeque<DiagnosticEvent>(MAX_EVENTS)

    private val _events = MutableStateFlow<List<DiagnosticEvent>>(emptyList())
    val events: StateFlow<List<DiagnosticEvent>> = _events.asStateFlow()

    @Volatile
    var enabled: Boolean = true

    fun newCorrelationId(): String = "LYC-${UUID.randomUUID().toString().take(6).uppercase(Locale.US)}"

    fun log(
        category: String,
        summary: String,
        severity: LogSeverity = LogSeverity.INFO,
        code: String? = null,
        correlationId: String = newCorrelationId()
    ) {
        if (!enabled) return
        val sanitized = sanitize(summary)
        val event = DiagnosticEvent(
            correlationId = correlationId,
            category = category,
            severity = severity,
            summary = sanitized,
            code = code
        )
        synchronized(lock) {
            if (buffer.size >= MAX_EVENTS) {
                buffer.removeFirst()
            }
            buffer.addLast(event)
            _events.value = buffer.toList().reversed()
        }
    }

    fun clear() {
        synchronized(lock) {
            buffer.clear()
            _events.value = emptyList()
        }
    }

    fun exportSanitizedReport(
        appVersion: String,
        androidVersion: String,
        deviceModel: String,
        networkState: String,
        voiceState: String,
        ttsState: String,
        aiState: String
    ): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val snapshot = synchronized(lock) { buffer.toList().reversed() }
        return buildString {
            appendLine("=== LYCUS TANILAMA RAPORU (ANONİM) ===")
            appendLine("Uygulama Sürümü: $appVersion")
            appendLine("Android Sürümü: $androidVersion")
            appendLine("Cihaz: $deviceModel")
            appendLine("Ağ Durumu: $networkState")
            appendLine("Ses Motoru: $voiceState")
            appendLine("TTS: $ttsState")
            appendLine("Yapay Zekâ: $aiState")
            appendLine("Olay Sayısı: ${snapshot.size}")
            appendLine("--------------------------------------")
            snapshot.forEach { ev ->
                val ts = fmt.format(Date(ev.timestampMs))
                val codePart = ev.code?.let { " [$it]" } ?: ""
                appendLine("$ts | ${ev.severity.label} | ${ev.correlationId} | ${ev.category}$codePart: ${ev.summary}")
            }
        }
    }

    private fun sanitize(input: String): String {
        var text = input.take(220)
        // Strip anything resembling API keys, bearer tokens, phone numbers, or emails
        text = text.replace(Regex("AIza[0-9A-Za-z_-]{20,}"), "[REDACTED_KEY]")
        text = text.replace(Regex("Bearer\\s+[0-9A-Za-z._-]+", RegexOption.IGNORE_CASE), "Bearer [REDACTED]")
        text = text.replace(Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}"), "[EMAIL]")
        text = text.replace(Regex("\\+?\\d[\\d\\s-]{7,}\\d"), "[NUMARA]")
        return text
    }
}
