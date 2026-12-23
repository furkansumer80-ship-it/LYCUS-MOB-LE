package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SpeechRecognitionManager(
    private val context: Context,
    private val onPartialResult: (String) -> Unit,
    private val onFinalResult: (String, Float) -> Unit,
    private val onError: (String, Boolean) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    private var activeLanguage = "tr-TR"
    private var isAvailableCache: Boolean? = null

    fun isRecognitionAvailable(): Boolean {
        return isAvailableCache ?: SpeechRecognizer.isRecognitionAvailable(context).also {
            isAvailableCache = it
        }
    }

    fun startListening(languageCode: String = "tr-TR", preferOffline: Boolean = false) {
        activeLanguage = languageCode
        mainHandler.post {
            if (!isRecognitionAvailable()) {
                onError("Bu cihazda Android Konuşma Tanıma servisi bulunamadı. Google uygulaması etkin mi kontrol edin.", false)
                return@post
            }

            try {
                destroyInternal()
                recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                    setRecognitionListener(listener)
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
                recognizer?.startListening(intent)
            } catch (e: Exception) {
                _isListening.value = false
                _amplitude.value = 0f
                onError("Mikrofon başlatılamadı: ${e.localizedMessage ?: "Bilinmeyen hata"}", false)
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
        }
    }

    fun cancel() {
        mainHandler.post {
            try {
                recognizer?.cancel()
            } catch (_: Exception) {
            }
            _isListening.value = false
            _amplitude.value = 0f
        }
    }

    fun release() {
        mainHandler.post { destroyInternal() }
    }

    private fun destroyInternal() {
        try {
            recognizer?.destroy()
        } catch (_: Exception) {
        }
        recognizer = null
        _isListening.value = false
        _amplitude.value = 0f
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            _isListening.value = true
        }

        override fun onBeginningOfSpeech() {}

        override fun onRmsChanged(rmsdB: Float) {
            // Normalize typical SpeechRecognizer rmsdB (-2..10) into 0f..1f
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            _amplitude.value = normalized
        }

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {
            _amplitude.value = 0.1f
        }

        override fun onError(error: Int) {
            _isListening.value = false
            _amplitude.value = 0f
            val isTimeout = error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
            val message = when (error) {
                SpeechRecognizer.ERROR_AUDIO -> "Ses kaydı sırasında hata oluştu."
                SpeechRecognizer.ERROR_CLIENT -> "Dinleme iptal edildi."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Mikrofon izni verilmedi."
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                    "İnternet bağlantısı yok. Çevrimdışı Türkçe ses paketini yükleyebilir veya yazarak komut verebilirsiniz."
                SpeechRecognizer.ERROR_NO_MATCH -> "Sizi tam anlayamadım, lütfen tekrar söyleyin."
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Ses tanıma servisi şu anda meşgul."
                SpeechRecognizer.ERROR_SERVER -> "Ses sunucusuna ulaşılamadı."
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Ses algılanamadı."
                else -> "Ses tanıma hatası ($error)."
            }
            onError(message, isTimeout)
        }

        override fun onResults(results: Bundle?) {
            _isListening.value = false
            _amplitude.value = 0f
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            val scores = results?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)
            val bestText = matches.firstOrNull().orEmpty()
            val confidence = scores?.firstOrNull()?.takeIf { it >= 0f } ?: 0.85f
            if (bestText.isNotBlank()) {
                onFinalResult(bestText, confidence)
            } else {
                onError("Konuşma anlaşılamadı.", true)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val text = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                .orEmpty()
            if (text.isNotBlank()) {
                onPartialResult(text)
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }
}
