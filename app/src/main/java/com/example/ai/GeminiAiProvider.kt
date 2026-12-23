package com.example.ai

import android.util.Log
import com.example.core.DiagnosticLogger
import com.example.core.LogSeverity
import com.example.domain.ConnectionTestResult
import com.example.domain.ConnectionTestStatus
import com.example.domain.LycusAction
import com.example.domain.LycusError
import com.example.domain.SettingsSection
import com.example.domain.VoiceTurn
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.random.Random

private const val TAG = "LycusGeminiAI"
private const val PRIMARY_TIMEOUT_MS = 20_000L
private const val FALLBACK_TIMEOUT_MS = 30_000L
private const val MAX_CONTEXT_TURNS = 6
private const val MAX_TRANSIENT_RETRIES = 1

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class AiInterpretation(
    val replyText: String,
    val validatedActions: List<LycusAction>,
    val usedModel: String = "gemini-4-hydrogen",
    val latencyMs: Long = 0L
)

class GeminiAiException(val lycusError: LycusError, cause: Throwable? = null) :
    Exception(lycusError.userMessageTr, cause)

/**
 * Provider abstraction so conversation/command routing is testable and decoupled from SDK internals.
 */
interface AiProvider {
    suspend fun chatNaturally(
        userText: String,
        history: List<VoiceTurn>,
        languageCode: String,
        isNetworkUsable: Boolean,
        correlationId: String,
        onPartialReply: (String) -> Unit = {}
    ): Result<AiInterpretation>

    suspend fun interpretAndReply(
        userText: String,
        languageCode: String,
        isNetworkUsable: Boolean,
        correlationId: String,
        onPartialReply: (String) -> Unit = {}
    ): Result<AiInterpretation>

    suspend fun testConnection(isNetworkUsable: Boolean): ConnectionTestResult
}

class GeminiAiProvider : AiProvider {

    private val intentSchema = Schema.obj(
        properties = mapOf(
            "reply" to Schema.string(description = "Kısa, doğal Türkçe yanıt (en fazla 2 cümle)"),
            "actions" to Schema.array(
                description = "İsteğe bağlı doğrulanmış cihaz aksiyonları",
                items = Schema.obj(
                    properties = mapOf(
                        "type" to Schema.enumeration(
                            values = listOf(
                                "NONE", "MEDIA_PAUSE", "MEDIA_RESUME", "MEDIA_NEXT", "MEDIA_PREVIOUS",
                                "VOLUME_SET", "VOLUME_ADJUST", "FLASHLIGHT_ON", "FLASHLIGHT_OFF",
                                "OPEN_APP", "OPEN_SETTINGS", "SET_ALARM", "START_TIMER",
                                "QUERY_TIME", "QUERY_BATTERY", "QUERY_WEATHER",
                                "SAVE_NOTE", "ADD_SHOPPING", "WEB_SEARCH", "YOUTUBE_SEARCH",
                                "OPEN_MAPS", "RUN_ROUTINE", "ASK_CLARIFICATION"
                            )
                        ),
                        "target" to Schema.string(description = "Uygulama, not, arama veya rutin adı", nullable = true),
                        "numberValue" to Schema.integer(description = "Sayısal değer (yüzde, saat, saniye)", nullable = true),
                        "minuteValue" to Schema.integer(description = "Alarm için dakika", nullable = true)
                    ),
                    optionalProperties = listOf("target", "numberValue", "minuteValue")
                )
            )
        )
    )

    private val structuredSysInstruction = content {
        text(
            "Sen Lycus adında nazik, zeki ve özlü bir Türkçe kişisel sesli asistansın. " +
                "Cevaplarını her zaman kısa (1-2 cümle), doğal Türkçe ve sesli okumaya uygun ver. " +
                "Eğer kullanıcı cihaz kontrolü istiyorsa yalnızca tanımlı action tiplerini döndür; " +
                "keyfi kod veya izin dışı sistem işlemi önerme. Basit sohbet ve bilgi sorularında actions boş olsun."
        )
    }

    private val chatSysInstruction = content {
        text(
            "Sen Lycus adında nazik, yardımsever ve doğal konuşan bir Türkçe kişisel asistansın. " +
                "Günlük sohbetlerde ve bilgi sorularında açık, kısa ve akıcı Türkçe yanıt ver. " +
                "Cihaz ayarı değiştirdiğini veya başka bir uygulamada işlem yaptığını iddia etme."
        )
    }

    private fun buildStructuredModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = structuredSysInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = intentSchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private fun buildChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = chatSysInstruction,
            generationConfig = generationConfig {
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryStructured by lazy { buildStructuredModel("gemini-4-hydrogen", ThinkingLevel.LOW) }
    private val fallbackStructured by lazy { buildStructuredModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL) }

    private val primaryChat by lazy { buildChatModel("gemini-4-hydrogen", ThinkingLevel.LOW) }
    private val fallbackChat by lazy { buildChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL) }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallbackAndRetry(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        correlationId: String,
        block: suspend (GenerativeModel, String) -> T
    ): T {
        // Attempt 1: primary model with bounded transient retry
        var attempt = 0
        while (attempt <= MAX_TRANSIENT_RETRIES) {
            try {
                return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary, "gemini-4-hydrogen") }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                DiagnosticLogger.log("AI", "Birincil model zaman aşımı; yedek modele geçiliyor.", LogSeverity.WARN, "PRIMARY_TIMEOUT", correlationId)
                break
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientAiFailure(e)) throw e
                if (attempt < MAX_TRANSIENT_RETRIES) {
                    val backoffMs = 450L + Random.nextLong(100L, 400L)
                    DiagnosticLogger.log("AI", "Geçici hata, ${backoffMs}ms sonra yeniden denenecek.", LogSeverity.WARN, "RETRY_${attempt + 1}", correlationId)
                    delay(backoffMs)
                    attempt++
                } else {
                    DiagnosticLogger.log("AI", "Birincil model geçici hatası; yedek modele geçiliyor.", LogSeverity.WARN, "PRIMARY_FAILOVER", correlationId)
                    break
                }
            }
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, "gemini-3.5-flash-lite") }
    }

    override suspend fun chatNaturally(
        userText: String,
        history: List<VoiceTurn>,
        languageCode: String,
        isNetworkUsable: Boolean,
        correlationId: String,
        onPartialReply: (String) -> Unit
    ): Result<AiInterpretation> {
        if (!isNetworkUsable) {
            val err = AiErrorClassifier.classify(IllegalStateException("offline"), false, correlationId)
            return Result.failure(GeminiAiException(err))
        }
        val started = System.currentTimeMillis()
        return try {
            val contextPrompt = buildString {
                val recent = history.takeLast(MAX_CONTEXT_TURNS)
                if (recent.isNotEmpty()) {
                    appendLine("Son konuşma bağlamı:")
                    recent.forEach { turn ->
                        val label = if (turn.role == "user") "Kullanıcı" else "Lycus"
                        appendLine("$label: ${turn.text.take(200)}")
                    }
                    appendLine()
                }
                if (languageCode.startsWith("en")) {
                    append("Respond in natural English. User: $userText")
                } else {
                    append("Kullanıcı: $userText")
                }
            }

            val (reply, modelName) = runWithFallbackAndRetry(primaryChat, fallbackChat, correlationId) { model, name ->
                val buffer = StringBuilder()
                model.generateContentStream(contextPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onPartialReply(buffer.toString())
                    }
                }
                buffer.toString().trim() to name
            }

            if (reply.isBlank()) {
                val err = AiErrorClassifier.classify(IllegalStateException("empty"), true, correlationId)
                return Result.failure(GeminiAiException(err))
            }
            val elapsed = System.currentTimeMillis() - started
            DiagnosticLogger.log("AI", "Sohbet yanıtı alındı (${elapsed}ms, $modelName).", LogSeverity.INFO, "CHAT_OK", correlationId)
            Result.success(AiInterpretation(replyText = reply, validatedActions = emptyList(), usedModel = modelName, latencyMs = elapsed))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Chat request failed [$correlationId]", e)
            val err = AiErrorClassifier.classify(e, isNetworkUsable, correlationId)
            DiagnosticLogger.log("AI", err.userMessageTr, LogSeverity.ERROR, err.technicalCode, correlationId)
            Result.failure(GeminiAiException(err, e))
        }
    }

    override suspend fun interpretAndReply(
        userText: String,
        languageCode: String,
        isNetworkUsable: Boolean,
        correlationId: String,
        onPartialReply: (String) -> Unit
    ): Result<AiInterpretation> {
        if (!isNetworkUsable) {
            val err = AiErrorClassifier.classify(IllegalStateException("offline"), false, correlationId)
            return Result.failure(GeminiAiException(err))
        }
        val started = System.currentTimeMillis()
        return try {
            val prompt = if (languageCode.startsWith("en")) {
                "Respond in English. User request: $userText"
            } else {
                "Kullanıcı isteği: $userText"
            }

            val (rawJson, modelName) = runWithFallbackAndRetry(primaryStructured, fallbackStructured, correlationId) { model, name ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString().trim() to name
            }

            if (rawJson.isBlank()) {
                val err = AiErrorClassifier.classify(IllegalStateException("empty"), true, correlationId)
                return Result.failure(GeminiAiException(err))
            }

            val json = try {
                JSONObject(rawJson)
            } catch (parseErr: Exception) {
                // Safe fallback: if server returned plain text instead of JSON, don't crash or blame network!
                if (!rawJson.startsWith("{") && rawJson.length < 600) {
                    val elapsed = System.currentTimeMillis() - started
                    return Result.success(AiInterpretation(replyText = rawJson, validatedActions = emptyList(), usedModel = modelName, latencyMs = elapsed))
                }
                val err = AiErrorClassifier.classify(parseErr, true, correlationId)
                return Result.failure(GeminiAiException(err, parseErr))
            }

            val reply = json.optString("reply", "").ifBlank { "Anlaşıldı." }
            val actionsJson = json.optJSONArray("actions")
            val validated = mutableListOf<LycusAction>()

            if (actionsJson != null) {
                for (i in 0 until actionsJson.length()) {
                    val obj = actionsJson.optJSONObject(i) ?: continue
                    mapValidatedAction(obj)?.let { validated.add(it) }
                }
            }

            onPartialReply(reply)
            val elapsed = System.currentTimeMillis() - started
            DiagnosticLogger.log("AI", "Yapılandırılmış yanıt alındı (${elapsed}ms, $modelName).", LogSeverity.INFO, "INTENT_OK", correlationId)
            Result.success(AiInterpretation(replyText = reply, validatedActions = validated, usedModel = modelName, latencyMs = elapsed))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI Logic error [$correlationId]", e)
            val err = AiErrorClassifier.classify(e, isNetworkUsable, correlationId)
            DiagnosticLogger.log("AI", err.userMessageTr, LogSeverity.ERROR, err.technicalCode, correlationId)
            Result.failure(GeminiAiException(err, e))
        }
    }

    override suspend fun testConnection(isNetworkUsable: Boolean): ConnectionTestResult {
        val corrId = DiagnosticLogger.newCorrelationId()
        if (!isNetworkUsable) {
            val err = AiErrorClassifier.classify(IllegalStateException("offline"), false, corrId)
            return ConnectionTestResult(
                status = ConnectionTestStatus.FAILED,
                messageTr = err.userMessageTr,
                error = err,
                testedAtMs = System.currentTimeMillis()
            )
        }
        val started = System.currentTimeMillis()
        return try {
            val response = withTimeout(15_000L) {
                primaryChat.generateContent("Sadece 'OK' yaz.")
            }
            val elapsed = System.currentTimeMillis() - started
            val text = response.text?.trim().orEmpty()
            if (text.isNotBlank()) {
                DiagnosticLogger.log("AI_TEST", "Bağlantı testi başarılı (${elapsed}ms).", LogSeverity.INFO, "TEST_OK", corrId)
                ConnectionTestResult(
                    status = ConnectionTestStatus.SUCCESS,
                    messageTr = "Bağlantı başarılı (${elapsed} ms). Model: gemini-4-hydrogen",
                    latencyMs = elapsed,
                    testedAtMs = System.currentTimeMillis()
                )
            } else {
                val err = AiErrorClassifier.classify(IllegalStateException("empty"), true, corrId)
                ConnectionTestResult(
                    status = ConnectionTestStatus.FAILED,
                    messageTr = err.userMessageTr,
                    latencyMs = elapsed,
                    error = err,
                    testedAtMs = System.currentTimeMillis()
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val elapsed = System.currentTimeMillis() - started
            val err = AiErrorClassifier.classify(e, true, corrId)
            DiagnosticLogger.log("AI_TEST", "Bağlantı testi başarısız: ${err.technicalCode}", LogSeverity.ERROR, err.technicalCode, corrId)
            ConnectionTestResult(
                status = ConnectionTestStatus.FAILED,
                messageTr = err.userMessageTr,
                latencyMs = elapsed,
                error = err,
                testedAtMs = System.currentTimeMillis()
            )
        }
    }

    private fun mapValidatedAction(obj: JSONObject): LycusAction? {
        val type = obj.optString("type", "NONE")
        val target = obj.optString("target", "").takeIf { it.isNotBlank() && it != "null" }
        val num = if (obj.has("numberValue") && !obj.isNull("numberValue")) obj.optInt("numberValue") else null
        val min = if (obj.has("minuteValue") && !obj.isNull("minuteValue")) obj.optInt("minuteValue") else 0

        return when (type) {
            "MEDIA_PAUSE" -> LycusAction.MediaPause
            "MEDIA_RESUME" -> LycusAction.MediaResume
            "MEDIA_NEXT" -> LycusAction.MediaNext
            "MEDIA_PREVIOUS" -> LycusAction.MediaPrevious
            "VOLUME_SET" -> num?.let { LycusAction.VolumeSetPercent(it.coerceIn(0, 100)) }
            "VOLUME_ADJUST" -> num?.let { LycusAction.VolumeAdjust(it.coerceIn(-6, 6)) }
            "FLASHLIGHT_ON" -> LycusAction.FlashlightSet(true)
            "FLASHLIGHT_OFF" -> LycusAction.FlashlightSet(false)
            "OPEN_APP" -> target?.let { LycusAction.OpenApp(it) }
            "OPEN_SETTINGS" -> LycusAction.OpenSettings(SettingsSection.GENERAL)
            "SET_ALARM" -> num?.let { LycusAction.SetAlarm(it.coerceIn(0, 23), min.coerceIn(0, 59), target) }
            "START_TIMER" -> num?.let { LycusAction.StartTimer(it.coerceIn(5, 86400), target) }
            "QUERY_TIME" -> LycusAction.QueryTime
            "QUERY_BATTERY" -> LycusAction.QueryBattery
            "QUERY_WEATHER" -> LycusAction.QueryWeather
            "SAVE_NOTE" -> target?.let { LycusAction.SaveNote(it) }
            "ADD_SHOPPING" -> target?.let { LycusAction.AddShoppingItem(it) }
            "WEB_SEARCH" -> target?.let { LycusAction.WebSearch(it) }
            "YOUTUBE_SEARCH" -> target?.let { LycusAction.YouTubeSearch(it) }
            "OPEN_MAPS" -> target?.let { LycusAction.OpenMaps(it, navigate = false) }
            "RUN_ROUTINE" -> target?.let { LycusAction.RunRoutine(it) }
            "ASK_CLARIFICATION" -> target?.let { LycusAction.AskClarification(it) }
            else -> null
        }
    }
}
