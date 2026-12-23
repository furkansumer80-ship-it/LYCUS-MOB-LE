package com.example.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

data class VoiceOption(
    val name: String,
    val label: String,
    val localeTag: String
)

class TtsManager(
    context: Context,
    private val onSpeakingFinished: () -> Unit = {}
) {
    private var tts: TextToSpeech? = null
    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<VoiceOption>>(emptyList())
    val availableVoices: StateFlow<List<VoiceOption>> = _availableVoices.asStateFlow()

    private var currentLanguage = "tr-TR"
    private var currentRate = 1.0f
    private var currentVoiceName = ""

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                applyLanguage(currentLanguage)
                loadVoices()
                _isReady.value = true
            }
        }
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                _isSpeaking.value = true
            }

            override fun onDone(utteranceId: String?) {
                _isSpeaking.value = false
                onSpeakingFinished()
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                _isSpeaking.value = false
                onSpeakingFinished()
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                _isSpeaking.value = false
                onSpeakingFinished()
            }
        })
    }

    private fun loadVoices() {
        val engine = tts ?: return
        val voices = try {
            engine.voices
                ?.filter { it.locale.language == "tr" || it.locale.language == "en" }
                ?.sortedBy { if (it.locale.language == "tr") 0 else 1 }
                ?.take(20)
                ?.map { v: Voice ->
                    VoiceOption(
                        name = v.name,
                        label = "${v.locale.displayLanguage} (${v.name.takeLast(12)})",
                        localeTag = v.locale.toLanguageTag()
                    )
                }
                ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
        _availableVoices.value = voices
    }

    fun updateConfig(languageCode: String, speechRate: Float, voiceName: String) {
        currentLanguage = languageCode
        currentRate = speechRate.coerceIn(0.5f, 1.8f)
        currentVoiceName = voiceName
        if (_isReady.value) {
            applyLanguage(languageCode)
            tts?.setSpeechRate(currentRate)
            if (voiceName.isNotBlank()) {
                tts?.voices?.firstOrNull { it.name == voiceName }?.let {
                    tts?.voice = it
                }
            }
        }
    }

    private fun applyLanguage(languageCode: String) {
        val locale = Locale.forLanguageTag(languageCode)
        val res = tts?.setLanguage(locale)
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts?.setLanguage(Locale.forLanguageTag("en-US"))
        }
    }

    fun speak(text: String, silentMode: Boolean) {
        if (silentMode || !_isReady.value || text.isBlank()) {
            onSpeakingFinished()
            return
        }
        tts?.setSpeechRate(currentRate)
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }

    fun stop() {
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        _isSpeaking.value = false
    }

    fun release() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
    }
}
