package com.example.domain

enum class AssistantState {
    IDLE,
    LISTENING,
    PROCESSING,
    SPEAKING,
    COMPLETED,
    ERROR,
    MIC_DISABLED
}

enum class ListeningMode(val titleTr: String, val subtitleTr: String) {
    PUSH_TO_TALK(
        "Bas-Konuş (Önerilen)",
        "Yalnızca düğmeye bastığınızda mikrofon açılır. En düşük pil tüketimi."
    ),
    WAKE_WORD_FOREGROUND(
        "Ön Plan Uyandırma (Hey Lycus)",
        "Görünür bildirim ile ön plan servisinde sürekli uyandırma kelimesi dinler."
    ),
    POWER_SAVE(
        "Pil Tasarrufu Modu",
        "Sürekli dinlemeyi kapatır; mikrofon yalnızca uygulama içi dokunuşla çalışır."
    )
}

enum class SettingsSection(val labelTr: String) {
    GENERAL("Genel Ayarlar"),
    WIFI("Wi-Fi Ayarları"),
    BLUETOOTH("Bluetooth Ayarları"),
    DISPLAY("Ekran Ayarları"),
    SOUND("Ses Ayarları"),
    BATTERY("Pil Ayarları"),
    APPS("Uygulamalar"),
    DND("Rahatsız Etmeyin"),
    ASSISTANT("Varsayılan Asistan")
}

sealed interface LycusAction {
    // Media & Music
    data object MediaPause : LycusAction
    data object MediaResume : LycusAction
    data object MediaStop : LycusAction
    data object MediaNext : LycusAction
    data object MediaPrevious : LycusAction
    data class MediaSeek(val deltaSeconds: Int) : LycusAction
    data class MediaSearch(val query: String, val appHint: String? = null) : LycusAction

    // Audio & Device
    data class VolumeSetPercent(val percent: Int) : LycusAction
    data class VolumeAdjust(val deltaSteps: Int) : LycusAction
    data class VolumeMute(val mute: Boolean) : LycusAction
    data class BrightnessSetPercent(val percent: Int) : LycusAction
    data class FlashlightSet(val enabled: Boolean) : LycusAction
    data class OpenApp(val targetName: String) : LycusAction
    data class OpenSettings(val section: SettingsSection) : LycusAction
    data class SetDnd(val enabled: Boolean) : LycusAction

    // Alarms & Timers
    data class SetAlarm(val hour: Int, val minute: Int, val label: String? = null) : LycusAction
    data class StartTimer(val durationSeconds: Int, val label: String? = null) : LycusAction

    // Info & Math
    data object QueryTime : LycusAction
    data object QueryDate : LycusAction
    data object QueryBattery : LycusAction
    data object QueryDeviceInfo : LycusAction
    data object QueryWeather : LycusAction
    data class Calculate(val expression: String) : LycusAction
    data class ConvertUnit(val value: Double, val fromUnit: String, val toUnit: String) : LycusAction

    // Productivity
    data class SaveNote(val content: String) : LycusAction
    data object ReadNotes : LycusAction
    data class AddShoppingItem(val item: String) : LycusAction
    data object ReadShoppingList : LycusAction
    data object ClearShoppingList : LycusAction
    data class AddReminder(val title: String, val timeHint: String? = null) : LycusAction
    data class CreateCalendarEvent(val title: String, val timeHint: String? = null) : LycusAction

    // Intents & Capability-Based App Integrations
    data class WebSearch(val query: String) : LycusAction
    data class OpenMaps(val query: String, val navigate: Boolean = false) : LycusAction
    data class PrepareSms(val recipient: String?, val message: String?) : LycusAction
    data class OpenDialer(val target: String) : LycusAction
    data class YouTubeSearch(val query: String) : LycusAction
    data class PrepareEmail(val recipient: String?, val subject: String?, val body: String?) : LycusAction
    data class OpenAppWithText(
        val appName: String,
        val text: String,
        val mode: TextActionMode = TextActionMode.PREPARE_TEXT
    ) : LycusAction

    // Routines, Navigation & System
    data class RunRoutine(val routineKey: String) : LycusAction
    data class NavigateUi(val destination: String) : LycusAction
    data class VoiceHelp(val topic: String? = null) : LycusAction
    data object CancelOrStop : LycusAction
    data class AskClarification(val question: String) : LycusAction
    data class UnsupportedExplanation(
        val feature: String,
        val explanation: String,
        val alternativeAction: String? = null
    ) : LycusAction
    data class GeneralAnswer(val text: String) : LycusAction

    val isSensitive: Boolean
        get() = this is PrepareSms || this is OpenDialer || this is ClearShoppingList || this is PrepareEmail

    val isExplicitMediaStop: Boolean
        get() = this is MediaPause || this is MediaStop
}

data class ActionStepLog(
    val title: String,
    val detail: String,
    val success: Boolean
)

data class ExecutionResult(
    val success: Boolean,
    val spokenMessage: String,
    val stepTitle: String,
    val requiresConfirmation: PendingConfirmation? = null,
    val wasExplicitMediaStop: Boolean = false,
    val channel: TaskChannel = TaskChannel.DEVICE_MEDIA,
    val preparedTextFallback: PreparedTextFallback? = null,
    val disambiguationMatches: List<ContactMatch>? = null,
    val smsPendingBody: String? = null,
    val error: LycusError? = null
)

data class PendingConfirmation(
    val id: Long = System.currentTimeMillis(),
    val title: String,
    val description: String,
    val confirmLabel: String,
    val action: LycusAction
)

data class MusicStatus(
    val isMusicActive: Boolean = false,
    val volumePercent: Int = 50,
    val isMuted: Boolean = false,
    val outputRoute: String = "Telefon Hoparlörü",
    val isBluetoothConnected: Boolean = false,
    val isHeadsetConnected: Boolean = false
)

data class BatteryStatus(
    val percent: Int = 0,
    val isCharging: Boolean = false,
    val chargingType: String = "Bilinmiyor"
)

data class TimerState(
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val label: String = "Zamanlayıcı",
    val totalSeconds: Int = 0,
    val remainingSeconds: Int = 0
)

data class LycusSettings(
    val languageCode: String = "tr-TR",
    val wakeWordEnabled: Boolean = true,
    val wakeWordPhrase: String = "Lycus, uyan",
    val listeningMode: ListeningMode = ListeningMode.PUSH_TO_TALK,
    val conversationMode: ConversationMode = ConversationMode.FOLLOW_UP_LISTENING,
    val lockScreenVoiceEnabled: Boolean = false,
    val screenOffWakeEnabled: Boolean = false,
    val lockScreenCommandsEnabled: Boolean = true,
    val speechRate: Float = 1.0f,
    val silentMode: Boolean = false,
    val selectedVoiceName: String = "",
    val cloudAiEnabled: Boolean = true,
    val localOnlyMode: Boolean = false,
    val lockScreenPrivacyGuard: Boolean = true,
    val duckMusicDuringVoice: Boolean = true,
    val autoResumeMusic: Boolean = true,
    val waveformEnabled: Boolean = true,
    val reducedMotion: Boolean = false,
    val historyStorageEnabled: Boolean = true,
    val diagnosticLoggingEnabled: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val defaultCity: String = "Istanbul"
)

data class ParsedCommandPlan(
    val rawText: String,
    val commandText: String,
    val wakeWordDetected: Boolean,
    val actions: List<LycusAction>,
    val confidence: Float,
    val needsCloudAi: Boolean = false,
    val intentCategory: IntentCategory = IntentCategory.UNKNOWN,
    val extractedDictation: String? = null
)
