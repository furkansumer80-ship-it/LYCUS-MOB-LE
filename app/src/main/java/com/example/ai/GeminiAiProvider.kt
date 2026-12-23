package com.example.ai

import android.util.Log
import com.example.domain.LycusAction
import com.example.domain.SettingsSection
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
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "LycusGeminiAI"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class AiInterpretation(
    val replyText: String,
    val validatedActions: List<LycusAction>
)

class GeminiAiProvider {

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
                                "SAVE_NOTE", "ADD_SHOPPING", "WEB_SEARCH", "OPEN_MAPS",
                                "RUN_ROUTINE", "ASK_CLARIFICATION"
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

    private val sysInstruction = content {
        text(
            "Sen Lycus adında nazik, zeki ve özlü bir Türkçe kişisel sesli asistansın. " +
                "Cevaplarını her zaman kısa (1-2 cümle), doğal Türkçe ve sesli okumaya uygun ver. " +
                "Eğer kullanıcı cihaz kontrolü istiyorsa yalnızca tanımlı action tiplerini döndür; " +
                "keyfi kod veya izin dışı sistem işlemi önerme. Basit sohbet ve bilgi sorularında actions boş olsun."
        )
    }

    private fun buildModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = sysInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = intentSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy {
        buildModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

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

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun interpretAndReply(
        userText: String,
        languageCode: String,
        onPartialReply: (String) -> Unit = {}
    ): Result<AiInterpretation> {
        return try {
            val prompt = if (languageCode.startsWith("en")) {
                "Respond in English. User request: $userText"
            } else {
                "Kullanıcı isteği: $userText"
            }

            val rawJson = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onPartialReply(buffer.toString())
                    }
                }
                buffer.toString()
            }

            if (rawJson.isBlank()) {
                return Result.failure(IllegalStateException("Yapay zekâ boş bir yanıt döndürdü."))
            }

            val json = JSONObject(rawJson)
            val reply = json.optString("reply", "").ifBlank { "Anlaşıldı." }
            val actionsJson = json.optJSONArray("actions")
            val validated = mutableListOf<LycusAction>()

            if (actionsJson != null) {
                for (i in 0 until actionsJson.length()) {
                    val obj = actionsJson.optJSONObject(i) ?: continue
                    mapValidatedAction(obj)?.let { validated.add(it) }
                }
            }

            Result.success(AiInterpretation(replyText = reply, validatedActions = validated))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini timed out after fallback attempt", e)
            Result.failure(Exception("Yapay zekâ yanıtı zaman aşımına uğradı. Lütfen tekrar deneyin."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI Logic error", e)
            Result.failure(e)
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
            "OPEN_MAPS" -> target?.let { LycusAction.OpenMaps(it, navigate = false) }
            "RUN_ROUTINE" -> target?.let { LycusAction.RunRoutine(it) }
            "ASK_CLARIFICATION" -> target?.let { LycusAction.AskClarification(it) }
            else -> null
        }
    }
}
