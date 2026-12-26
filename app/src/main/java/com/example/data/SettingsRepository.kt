package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.ListeningMode
import com.example.domain.LycusSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.lycusDataStore: DataStore<Preferences> by preferencesDataStore(name = "lycus_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language_code")
        val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
        val WAKE_WORD_PHRASE = stringPreferencesKey("wake_word_phrase")
        val LISTENING_MODE = stringPreferencesKey("listening_mode")
        val CONVERSATION_MODE = stringPreferencesKey("conversation_mode")
        val LOCK_SCREEN_VOICE = booleanPreferencesKey("lock_screen_voice_enabled")
        val SCREEN_OFF_WAKE = booleanPreferencesKey("screen_off_wake_enabled")
        val LOCK_SCREEN_COMMANDS = booleanPreferencesKey("lock_screen_commands_enabled")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val SILENT_MODE = booleanPreferencesKey("silent_mode")
        val VOICE_NAME = stringPreferencesKey("voice_name")
        val CLOUD_AI_ENABLED = booleanPreferencesKey("cloud_ai_enabled")
        val LOCAL_ONLY_MODE = booleanPreferencesKey("local_only_mode")
        val LOCK_SCREEN_GUARD = booleanPreferencesKey("lock_screen_guard")
        val DUCK_MUSIC = booleanPreferencesKey("duck_music")
        val AUTO_RESUME_MUSIC = booleanPreferencesKey("auto_resume_music")
        val WAVEFORM_ENABLED = booleanPreferencesKey("waveform_enabled")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val HISTORY_STORAGE_ENABLED = booleanPreferencesKey("history_storage_enabled")
        val DIAGNOSTIC_LOGGING_ENABLED = booleanPreferencesKey("diagnostic_logging_enabled")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val DEFAULT_CITY = stringPreferencesKey("default_city")
    }

    val settingsFlow: Flow<LycusSettings> = context.lycusDataStore.data.map { prefs ->
        val modeName = prefs[Keys.LISTENING_MODE] ?: ListeningMode.PUSH_TO_TALK.name
        val mode = ListeningMode.entries.firstOrNull { it.name == modeName } ?: ListeningMode.PUSH_TO_TALK
        val convName = prefs[Keys.CONVERSATION_MODE] ?: com.example.domain.ConversationMode.FOLLOW_UP_LISTENING.name
        val convMode = com.example.domain.ConversationMode.entries.firstOrNull { it.name == convName }
            ?: com.example.domain.ConversationMode.FOLLOW_UP_LISTENING

        LycusSettings(
            languageCode = prefs[Keys.LANGUAGE] ?: "tr-TR",
            wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: true,
            wakeWordPhrase = prefs[Keys.WAKE_WORD_PHRASE] ?: "Lycus, uyan",
            listeningMode = mode,
            conversationMode = convMode,
            lockScreenVoiceEnabled = prefs[Keys.LOCK_SCREEN_VOICE] ?: false,
            screenOffWakeEnabled = prefs[Keys.SCREEN_OFF_WAKE] ?: false,
            lockScreenCommandsEnabled = prefs[Keys.LOCK_SCREEN_COMMANDS] ?: true,
            speechRate = prefs[Keys.SPEECH_RATE] ?: 1.0f,
            silentMode = prefs[Keys.SILENT_MODE] ?: false,
            selectedVoiceName = prefs[Keys.VOICE_NAME] ?: "",
            cloudAiEnabled = prefs[Keys.CLOUD_AI_ENABLED] ?: true,
            localOnlyMode = prefs[Keys.LOCAL_ONLY_MODE] ?: false,
            lockScreenPrivacyGuard = prefs[Keys.LOCK_SCREEN_GUARD] ?: true,
            duckMusicDuringVoice = prefs[Keys.DUCK_MUSIC] ?: true,
            autoResumeMusic = prefs[Keys.AUTO_RESUME_MUSIC] ?: true,
            waveformEnabled = prefs[Keys.WAVEFORM_ENABLED] ?: true,
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
            historyStorageEnabled = prefs[Keys.HISTORY_STORAGE_ENABLED] ?: true,
            diagnosticLoggingEnabled = prefs[Keys.DIAGNOSTIC_LOGGING_ENABLED] ?: true,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            defaultCity = prefs[Keys.DEFAULT_CITY] ?: "Istanbul"
        )
    }

    suspend fun update(transform: (LycusSettings) -> LycusSettings) {
        context.lycusDataStore.edit { prefs ->
            val currentMode = ListeningMode.entries.firstOrNull {
                it.name == (prefs[Keys.LISTENING_MODE] ?: ListeningMode.PUSH_TO_TALK.name)
            } ?: ListeningMode.PUSH_TO_TALK
            val currentConv = com.example.domain.ConversationMode.entries.firstOrNull {
                it.name == (prefs[Keys.CONVERSATION_MODE] ?: com.example.domain.ConversationMode.FOLLOW_UP_LISTENING.name)
            } ?: com.example.domain.ConversationMode.FOLLOW_UP_LISTENING

            val current = LycusSettings(
                languageCode = prefs[Keys.LANGUAGE] ?: "tr-TR",
                wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: true,
                wakeWordPhrase = prefs[Keys.WAKE_WORD_PHRASE] ?: "Lycus, uyan",
                listeningMode = currentMode,
                conversationMode = currentConv,
                lockScreenVoiceEnabled = prefs[Keys.LOCK_SCREEN_VOICE] ?: false,
                screenOffWakeEnabled = prefs[Keys.SCREEN_OFF_WAKE] ?: false,
                lockScreenCommandsEnabled = prefs[Keys.LOCK_SCREEN_COMMANDS] ?: true,
                speechRate = prefs[Keys.SPEECH_RATE] ?: 1.0f,
                silentMode = prefs[Keys.SILENT_MODE] ?: false,
                selectedVoiceName = prefs[Keys.VOICE_NAME] ?: "",
                cloudAiEnabled = prefs[Keys.CLOUD_AI_ENABLED] ?: true,
                localOnlyMode = prefs[Keys.LOCAL_ONLY_MODE] ?: false,
                lockScreenPrivacyGuard = prefs[Keys.LOCK_SCREEN_GUARD] ?: true,
                duckMusicDuringVoice = prefs[Keys.DUCK_MUSIC] ?: true,
                autoResumeMusic = prefs[Keys.AUTO_RESUME_MUSIC] ?: true,
                waveformEnabled = prefs[Keys.WAVEFORM_ENABLED] ?: true,
                reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
                historyStorageEnabled = prefs[Keys.HISTORY_STORAGE_ENABLED] ?: true,
                diagnosticLoggingEnabled = prefs[Keys.DIAGNOSTIC_LOGGING_ENABLED] ?: true,
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
                defaultCity = prefs[Keys.DEFAULT_CITY] ?: "Istanbul"
            )
            val next = transform(current)
            prefs[Keys.LANGUAGE] = next.languageCode
            prefs[Keys.WAKE_WORD_ENABLED] = next.wakeWordEnabled
            prefs[Keys.WAKE_WORD_PHRASE] = next.wakeWordPhrase
            prefs[Keys.LISTENING_MODE] = next.listeningMode.name
            prefs[Keys.CONVERSATION_MODE] = next.conversationMode.name
            prefs[Keys.LOCK_SCREEN_VOICE] = next.lockScreenVoiceEnabled
            prefs[Keys.SCREEN_OFF_WAKE] = next.screenOffWakeEnabled
            prefs[Keys.LOCK_SCREEN_COMMANDS] = next.lockScreenCommandsEnabled
            prefs[Keys.SPEECH_RATE] = next.speechRate
            prefs[Keys.SILENT_MODE] = next.silentMode
            prefs[Keys.VOICE_NAME] = next.selectedVoiceName
            prefs[Keys.CLOUD_AI_ENABLED] = next.cloudAiEnabled
            prefs[Keys.LOCAL_ONLY_MODE] = next.localOnlyMode
            prefs[Keys.LOCK_SCREEN_GUARD] = next.lockScreenPrivacyGuard
            prefs[Keys.DUCK_MUSIC] = next.duckMusicDuringVoice
            prefs[Keys.AUTO_RESUME_MUSIC] = next.autoResumeMusic
            prefs[Keys.WAVEFORM_ENABLED] = next.waveformEnabled
            prefs[Keys.REDUCED_MOTION] = next.reducedMotion
            prefs[Keys.HISTORY_STORAGE_ENABLED] = next.historyStorageEnabled
            prefs[Keys.DIAGNOSTIC_LOGGING_ENABLED] = next.diagnosticLoggingEnabled
            prefs[Keys.ONBOARDING_COMPLETED] = next.onboardingCompleted
            prefs[Keys.DEFAULT_CITY] = next.defaultCity
        }
    }

    suspend fun resetAll() {
        context.lycusDataStore.edit { prefs ->
            prefs.clear()
            prefs[Keys.ONBOARDING_COMPLETED] = true
        }
    }
}
