package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.example.core.DiagnosticLogger
import com.example.core.LogSeverity
import com.example.domain.VoiceEngineState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicLong

/**
 * Lifecycle-safe Android SpeechRecognizer manager with:
 * - Session ID tokens preventing stale callbacks from corrupting newer sessions
 * - Explicit single-session ownership & duplicate-start guard
 * - TTS speaking lock to avoid self-triggering
 * - Full SpeechRecognizer.ERROR_* handling (including API 31+ language/rate/server errors)
 * - Bounded diagnostic logging
 */
class SpeechRecognitionManager(
    private val context: Context,
    private val onPartialResult: (String) -> Unit,
    private val onFinalResult: (String, Float) -> Unit,
    private val onError: (message: String, isTimeout: Boolean, errorCode: Int, isRecoverable: Boolean) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private val sessionSeq = AtomicLong(0L)

    @Volatile
    private var activeSessionId: Long = -1L

    @Volatile
    private var ttsSpeakingLock: Boolean = false

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _engineState = MutableStateFlow(VoiceEngineState.IDLE)
    val engineState: StateFlow<VoiceEngineState> = _engineState.asStateFlow()

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    private val _lastErrorCode = MutableStateFlow<Int?>(null)
    val lastErrorCode: StateFlow<Int?> = _lastErrorCode.asStateFlow()

    private var activeLanguage = "tr-TR"
    private var isAvailableCache: Boolean? = null

    fun isRecognitionAvailable(forceRefresh: Boolean = false): Boolean {
        if (forceRefresh) isAvailableCache = null
        return isAvailableCache ?: SpeechRecognizer.isRecognitionAvailable(context).also {
            isAvailableCache = it
        }
    }

    fun setTtsSpeaking(speaking: Boolean) {
        ttsSpeakingLock = speaking
        if (speaking && _isListening.value) {
            cancel()
        }
    }

    fun startListening(languageCode: String = "tr-TR", preferOffline: Boolean = false) {
        activeLanguage = languageCode
        mainHandler.post {
            if (ttsSpeakingLock) {
                DiagnosticLogger.log("VOICE", "TTS konuşurken mikrofon açılışı engellendi.", LogSeverity.INFO, "TTS_LOCK")
                return@post
            }
            if (!isRecognitionAvailable(forceRefresh = true)) {
                _engineState.value = VoiceEngineState.UNAVAILABLE
                val msg = "Bu cihazda Android Konuşma Tanıma servisi bulunamadı. Google uygulamasının etkin olduğunu kontrol edin."
                DiagnosticLogger.log("VOICE", msg, LogSeverity.ERROR, "REC_UNAVAILABLE")
                onError(msg, false, -100, false)
                return@post
            }
            if (_isListening.value && activeSessionId > 0L) {
                DiagnosticLogger.log("VOICE", "Zaten aktif bir dinleme oturumu var; çift başlatma yoksayıldı.", LogSeverity.WARN, "DUP_START")
                return@post
            }

            try {
                destroyInternal()
                val sessionId = sessionSeq.incrementAndGet()
                activeSessionId = sessionId
                _lastErrorCode.value = null
                _engineState.value = VoiceEngineState.READY

                recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                    setRecognitionListener(createSessionListener(sessionId))
                }

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, activeLanguage)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, activeLanguage)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
                    if (preferOffline) {
                        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                    }
                }
                _isListening.value = true
                _engineState.value = VoiceEngineState.LISTENING
                recognizer?.startListening(intent)
                DiagnosticLogger.log("VOICE", "Dinleme oturumu #$sessionId başlatıldı ($activeLanguage).", LogSeverity.INFO, "SESSION_START")
            } catch (e: SecurityException) {
                activeSessionId = -1L
                _isListening.value = false
                _amplitude.value = 0f
                _engineState.value = VoiceEngineState.PERMISSION_REQUIRED
                DiagnosticLogger.log("VOICE", "Mikrofon izni reddedildi.", LogSeverity.ERROR, "SEC_DENIED")
                onError("Mikrofon izni verilmedi.", false, SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS, false)
            } catch (e: Exception) {
                activeSessionId = -1L
                _isListening.value = false
                _amplitude.value = 0f
                _engineState.value = VoiceEngineState.ERROR
                val msg = "Mikrofon başlatılamadı (${e::class.java.simpleName})."
                DiagnosticLogger.log("VOICE", msg, LogSeverity.ERROR, "START_FAIL")
                onError(msg, false, -101, false)
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            try {
                recognizer?.stopListening()
            } catch (_: Exception) {
            }
            _isListening.value = false
            _amplitude.value = 0f
            _engineState.value = VoiceEngineState.PROCESSING
        }
    }

    fun cancel() {
        mainHandler.post {
            activeSessionId = -1L // Immediately invalidate any trailing callbacks
            try {
                recognizer?.cancel()
            } catch (_: Exception) {
            }
            _isListening.value = false
            _amplitude.value = 0f
            _engineState.value = VoiceEngineState.CANCELLED
        }
    }

    fun release() {
        mainHandler.post { destroyInternal() }
    }

    private fun destroyInternal() {
        activeSessionId = -1L
        try {
            recognizer?.destroy()
        } catch (_: Exception) {
        }
        recognizer = null
        _isListening.value = false
        _amplitude.value = 0f
    }

    private fun createSessionListener(sessionId: Long): RecognitionListener = object : RecognitionListener {
        private fun isCurrent(): Boolean = activeSessionId == sessionId

        override fun onReadyForSpeech(params: Bundle?) {
            if (!isCurrent()) return
            _isListening.value = true
            _engineState.value = VoiceEngineState.LISTENING
        }

        override fun onBeginningOfSpeech() {
            if (!isCurrent()) return
            _engineState.value = VoiceEngineState.RECOGNIZING
        }

        override fun onRmsChanged(rmsdB: Float) {
            if (!isCurrent()) return
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            _amplitude.value = normalized
        }

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {
            if (!isCurrent()) return
            _amplitude.value = 0.08f
            _engineState.value = VoiceEngineState.PROCESSING
        }

        override fun onError(error: Int) {
            if (!isCurrent()) return
            activeSessionId = -1L
            _isListening.value = false
            _amplitude.value = 0f
            _lastErrorCode.value = error

            val isTimeout = error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
            val isRecoverable = isTimeout || error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY
            val mapped = mapError(error)

            _engineState.value = when {
                error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> VoiceEngineState.PERMISSION_REQUIRED
                error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED || error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                    VoiceEngineState.UNAVAILABLE
                isRecoverable -> VoiceEngineState.IDLE
                else -> VoiceEngineState.ERROR
            }

            if (error != SpeechRecognizer.ERROR_CLIENT) {
                DiagnosticLogger.log("VOICE", mapped, if (isTimeout) LogSeverity.INFO else LogSeverity.WARN, "SR_ERR_$error")
            }
            onError(mapped, isTimeout, error, isRecoverable)
        }

        override fun onResults(results: Bundle?) {
            if (!isCurrent()) return
            activeSessionId = -1L
            _isListening.value = false
            _amplitude.value = 0f

            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            val scores = results?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)
            val bestText = matches.firstOrNull().orEmpty().trim()
            val confidence = scores?.firstOrNull()?.takeIf { it >= 0f } ?: 0.85f

            if (bestText.isNotBlank()) {
                _engineState.value = VoiceEngineState.PROCESSING
                onFinalResult(bestText, confidence)
            } else {
                _engineState.value = VoiceEngineState.IDLE
                onError("Konuşma anlaşılamadı. Lütfen tekrar söyleyin.", true, SpeechRecognizer.ERROR_NO_MATCH, true)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            if (!isCurrent()) return
            val text = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                .orEmpty()
            if (text.isNotBlank()) {
                _engineState.value = VoiceEngineState.RECOGNIZING
                onPartialResult(text)
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    private fun mapError(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_AUDIO -> "Ses kaydı sırasında donanım/mikrofon hatası oluştu."
        SpeechRecognizer.ERROR_CLIENT -> "Dinleme oturumu kapatıldı."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Mikrofon izni verilmedi."
        SpeechRecognizer.ERROR_NETWORK -> "Konuşma tanıma ağ hatası. İnternet bağlantısını kontrol edin."
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Konuşma tanıma ağı zaman aşımına uğradı."
        SpeechRecognizer.ERROR_NO_MATCH -> "Sizi tam anlayamadım, lütfen tekrar söyleyin."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Ses tanıma servisi şu anda meşgul; kısa süre sonra tekrar deneyin."
        SpeechRecognizer.ERROR_SERVER -> "Konuşma tanıma sunucusu geçici olarak yanıt vermedi."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Ses algılanamadı."
        SpeechRecognizer.ERROR_TOO_MANY_REQUESTS -> "Çok fazla ses tanıma isteği gönderildi. Birkaç saniye bekleyin."
        SpeechRecognizer.ERROR_SERVER_DISCONNECTED -> "Ses tanıma servisiyle bağlantı koptu."
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED -> "Seçilen dil ($activeLanguage) bu cihazdaki konuşma motorunda desteklenmiyor."
        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "Türkçe konuşma paketi cihazda yüklü değil. Google Ses ayarlarından indirebilirsiniz."
        else -> "Ses tanıma hatası (kod: $error)."
    }
}
