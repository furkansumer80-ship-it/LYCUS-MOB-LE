package com.example.ui

import android.app.Application
import android.app.KeyguardManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.ai.AiErrorClassifier
import com.example.ai.GeminiAiException
import com.example.ai.GeminiAiProvider
import com.example.ai.TurkishCommandParser
import com.example.ai.WakeWordMatcher
import com.example.ai.WakeWordStateMachine
import com.example.ai.WeatherService
import com.example.core.ConnectivityMonitor
import com.example.core.DiagnosticEvent
import com.example.core.DiagnosticLogger
import com.example.core.LogSeverity
import com.example.core.NetworkStatus
import com.example.data.CommandHistoryEntity
import com.example.data.CustomShortcutEntity
import com.example.data.LycusDatabase
import com.example.data.NoteEntity
import com.example.data.ReminderEntity
import com.example.data.RoutineEntity
import com.example.data.SettingsRepository
import com.example.data.ShoppingItemEntity
import com.example.domain.ActionStepLog
import com.example.domain.ActiveTaskSnapshot
import com.example.domain.AssistantState
import com.example.domain.BatteryStatus
import com.example.domain.ChannelState
import com.example.domain.ConnectionTestResult
import com.example.domain.ConnectionTestStatus
import com.example.domain.ContactMatch
import com.example.domain.ConversationContext
import com.example.domain.ConversationMode
import com.example.domain.DeviceActivationState
import com.example.domain.IntentCategory
import com.example.domain.ListeningMode
import com.example.domain.LycusAction
import com.example.domain.LycusError
import com.example.domain.LycusSettings
import com.example.domain.LycusVisualState
import com.example.domain.MusicStatus
import com.example.domain.PendingConfirmation
import com.example.domain.PreparedTextFallback
import com.example.domain.TaskChannel
import com.example.domain.TaskStatus
import com.example.domain.TaskStepDetail
import com.example.domain.TimerState
import com.example.domain.VoiceEngineState
import com.example.domain.VoiceTurn
import com.example.domain.WakeWordState
import com.example.platform.ActionExecutor
import com.example.platform.DeviceController
import com.example.platform.DeviceStateMonitor
import com.example.platform.LockScreenCommandPolicy
import com.example.platform.MediaController
import com.example.platform.PermissionItemStatus
import com.example.platform.PermissionManager
import com.example.platform.integration.AppCapabilityRegistry
import com.example.platform.integration.AppIntegrationExecutor
import com.example.platform.integration.AppIntegrationRuntimeStatus
import com.example.voice.LycusVoiceService
import com.example.voice.SpeechRecognitionManager
import com.example.voice.TtsManager
import com.example.voice.VoiceOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "LycusViewModel"
private const val TIMER_CHANNEL_ID = "lycus_timer_channel"
private const val MAX_CONSECUTIVE_WAKE_RECOVERIES = 2
private const val DUPLICATE_SEND_DEBOUNCE_MS = 900L

class LycusViewModel(application: Application) : AndroidViewModel(application) {

    private val context = application.applicationContext
    private val db = LycusDatabase.getInstance(context)
    private val settingsRepo = SettingsRepository(context)
    private val parser = TurkishCommandParser()
    private val geminiProvider = GeminiAiProvider()
    private val weatherService = WeatherService()
    private val connectivityMonitor = ConnectivityMonitor(context)
    private val wakeStateMachine = WakeWordStateMachine(cooldownMs = 2_200L)
    val appIntegrationExecutor = AppIntegrationExecutor(context)

    val mediaController = MediaController(context)
    val deviceController = DeviceController(context)
    val permissionManager = PermissionManager(context)
    val deviceStateMonitor = DeviceStateMonitor(context)

    private val _assistantState = MutableStateFlow(AssistantState.IDLE)
    val assistantState: StateFlow<AssistantState> = _assistantState.asStateFlow()

    private val _visualState = MutableStateFlow(LycusVisualState.IDLE)
    val visualState: StateFlow<LycusVisualState> = _visualState.asStateFlow()

    private val _wakeWordState = MutableStateFlow(WakeWordState.DISABLED)
    val wakeWordState: StateFlow<WakeWordState> = _wakeWordState.asStateFlow()

    private val _liveTranscript = MutableStateFlow("")
    val liveTranscript: StateFlow<String> = _liveTranscript.asStateFlow()

    private val _assistantReply = MutableStateFlow(
        "Merhaba, ben Lycus. Komut vermek için mikrofona dokunun veya aşağıya yazın."
    )
    val assistantReply: StateFlow<String> = _assistantReply.asStateFlow()

    private val _lastUsedCloudAi = MutableStateFlow(false)
    val lastUsedCloudAi: StateFlow<Boolean> = _lastUsedCloudAi.asStateFlow()

    private val _lastSteps = MutableStateFlow<List<ActionStepLog>>(emptyList())
    val lastSteps: StateFlow<List<ActionStepLog>> = _lastSteps.asStateFlow()

    private val _activeTask = MutableStateFlow<ActiveTaskSnapshot?>(null)
    val activeTask: StateFlow<ActiveTaskSnapshot?> = _activeTask.asStateFlow()

    private val _lastError = MutableStateFlow<LycusError?>(null)
    val lastError: StateFlow<LycusError?> = _lastError.asStateFlow()

    private val _lastFailedDraft = MutableStateFlow<String?>(null)
    val lastFailedDraft: StateFlow<String?> = _lastFailedDraft.asStateFlow()

    private val _preparedTextFallback = MutableStateFlow<PreparedTextFallback?>(null)
    val preparedTextFallback: StateFlow<PreparedTextFallback?> = _preparedTextFallback.asStateFlow()

    private val _disambiguationContacts = MutableStateFlow<List<ContactMatch>>(emptyList())
    val disambiguationContacts: StateFlow<List<ContactMatch>> = _disambiguationContacts.asStateFlow()
    private var pendingDisambiguationSmsBody: String? = null

    private val _connectionTest = MutableStateFlow(ConnectionTestResult())
    val connectionTest: StateFlow<ConnectionTestResult> = _connectionTest.asStateFlow()

    private val _integrationStatuses = MutableStateFlow<List<AppIntegrationRuntimeStatus>>(emptyList())
    val integrationStatuses: StateFlow<List<AppIntegrationRuntimeStatus>> = _integrationStatuses.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingConfirmation?> = _pendingConfirmation.asStateFlow()

    private val _musicStatus = MutableStateFlow(mediaController.getMusicStatus())
    val musicStatus: StateFlow<MusicStatus> = _musicStatus.asStateFlow()

    private val _batteryStatus = MutableStateFlow(deviceController.getBatteryStatus())
    val batteryStatus: StateFlow<BatteryStatus> = _batteryStatus.asStateFlow()

    private val _permissionStatuses = MutableStateFlow(permissionManager.getAllStatuses())
    val permissionStatuses: StateFlow<List<PermissionItemStatus>> = _permissionStatuses.asStateFlow()

    private val _timerState = MutableStateFlow(TimerState())
    val timerState: StateFlow<TimerState> = _timerState.asStateFlow()

    private val _micManuallyDisabled = MutableStateFlow(false)
    val micManuallyDisabled: StateFlow<Boolean> = _micManuallyDisabled.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _activationState = MutableStateFlow(DeviceActivationState.UNLOCKED_VISIBLE)
    val activationState: StateFlow<DeviceActivationState> = _activationState.asStateFlow()

    private val _isDefaultAssistant = MutableStateFlow(deviceStateMonitor.isDefaultAssistant())
    val isDefaultAssistant: StateFlow<Boolean> = _isDefaultAssistant.asStateFlow()

    private val _pendingUnlockPrompt = MutableStateFlow<String?>(null)
    val pendingUnlockPrompt: StateFlow<String?> = _pendingUnlockPrompt.asStateFlow()

    private val _navigationEvent = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val navigationEvent: SharedFlow<String> = _navigationEvent.asSharedFlow()

    val isTorchOn: StateFlow<Boolean> = deviceController.isTorchOn
    val networkStatus: StateFlow<NetworkStatus> = connectivityMonitor.status
    val diagnosticEvents: StateFlow<List<DiagnosticEvent>> = DiagnosticLogger.events
    val wakeServiceStatus: StateFlow<String> = LycusVoiceService.lastServiceStatus

    val settings: StateFlow<LycusSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, LycusSettings())

    val history: StateFlow<List<CommandHistoryEntity>> = db.commandHistoryDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notes: StateFlow<List<NoteEntity>> = db.noteDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val shoppingItems: StateFlow<List<ShoppingItemEntity>> = db.shoppingDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val reminders: StateFlow<List<ReminderEntity>> = db.reminderDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val routines: StateFlow<List<RoutineEntity>> = db.routineDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val shortcuts: StateFlow<List<CustomShortcutEntity>> = db.shortcutDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val conversationHistory = ArrayDeque<VoiceTurn>(10)
    private var activeCommandJob: Job? = null
    private var timerJob: Job? = null
    private var wakeLoopActive = false
    private var consecutiveWakeRecoveries = 0
    private var explicitStopInLastRun = false
    private var lastSubmittedText = ""
    private var lastSubmittedAtMs = 0L
    private var appInForeground = true
    private var conversationContext = ConversationContext()
    private var pendingUnlockRawText: String? = null
    private var pendingUnlockActions: List<LycusAction> = emptyList()
    private var openFollowUpAfterTts = false
    private var followUpTurnsRemaining = 0

    val ttsManager = TtsManager(context) {
        viewModelScope.launch {
            speechManager.setTtsSpeaking(false)
            wakeStateMachine.onSpeakingFinished(rearm = wakeLoopActive && !_micManuallyDisabled.value)
            _wakeWordState.value = wakeStateMachine.state

            val shouldOpenFollowUp = openFollowUpAfterTts &&
                !_micManuallyDisabled.value &&
                permissionManager.hasMicrophonePermission() &&
                !explicitStopInLastRun
            openFollowUpAfterTts = false

            if (shouldOpenFollowUp) {
                startSpeechSession(isWakeLoop = false)
                return@launch
            }

            LycusVoiceService.setMainSessionActive(false, context)
            mediaController.releaseVoiceFocus(
                explicitStopRequested = explicitStopInLastRun,
                shouldAutoResume = settings.value.autoResumeMusic
            )
            if (_assistantState.value == AssistantState.SPEAKING) {
                _assistantState.value = if (_micManuallyDisabled.value) AssistantState.MIC_DISABLED else AssistantState.COMPLETED
                _visualState.value = if (_micManuallyDisabled.value) LycusVisualState.MIC_DISABLED else LycusVisualState.CONVERGING
                delay(900)
                if (_assistantState.value == AssistantState.COMPLETED) {
                    _visualState.value = if (_micManuallyDisabled.value) LycusVisualState.MIC_DISABLED else LycusVisualState.COMPLETED
                    delay(1000)
                    if (_assistantState.value == AssistantState.COMPLETED) {
                        _assistantState.value = if (_micManuallyDisabled.value) AssistantState.MIC_DISABLED else AssistantState.IDLE
                        _visualState.value = if (_micManuallyDisabled.value) LycusVisualState.MIC_DISABLED else LycusVisualState.IDLE
                    }
                }
            }
            if (wakeLoopActive && !_micManuallyDisabled.value && permissionManager.hasMicrophonePermission()) {
                delay(900)
                if (wakeLoopActive && !_micManuallyDisabled.value) {
                    startSpeechSession(isWakeLoop = true)
                }
            }
        }
    }

    val availableVoices: StateFlow<List<VoiceOption>> = ttsManager.availableVoices
    val ttsReady: StateFlow<Boolean> = ttsManager.isReady

    val speechManager = SpeechRecognitionManager(
        context = context,
        onPartialResult = { partial ->
            _liveTranscript.value = partial
            _visualState.value = LycusVisualState.RECOGNIZING
            updateChannel(TaskChannel.VOICE_INPUT, TaskStatus.RUNNING, "Konuşma algılanıyor")
        },
        onFinalResult = { text, confidence ->
            consecutiveWakeRecoveries = 0
            handleSpeechResult(text, confidence)
        },
        onError = { errorMsg, isTimeout, _, isRecoverable ->
            handleSpeechError(errorMsg, isTimeout, isRecoverable)
        }
    )

    val amplitude: StateFlow<Float> = speechManager.amplitude
    val voiceEngineState: StateFlow<VoiceEngineState> = speechManager.engineState

    private val actionExecutor = ActionExecutor(
        deviceController = deviceController,
        mediaController = mediaController,
        weatherService = weatherService,
        appIntegrationExecutor = appIntegrationExecutor,
        onSaveNote = { content -> db.noteDao().insert(NoteEntity(content = content)) },
        onReadNotes = { db.noteDao().getAllOnce().map { it.content } },
        onAddShoppingItem = { item -> db.shoppingDao().insert(ShoppingItemEntity(name = item)) },
        onReadShoppingList = { db.shoppingDao().getUncheckedOnce().map { it.name } },
        onClearShoppingList = { db.shoppingDao().clearAll() },
        onAddReminder = { title, timeHint -> db.reminderDao().insert(ReminderEntity(title = title, timeHint = timeHint)) },
        onStartInAppTimer = { secs, label -> startTimer(secs, label) },
        onRunRoutine = { key -> executeRoutine(key) },
        defaultCityProvider = { settings.value.defaultCity },
        onNavigateUi = { dest -> handleVoiceNavigation(dest) },
        onVoiceHelp = { topic -> buildVoiceHelpMessage(topic) }
    )

    init {
        connectivityMonitor.start()
        refreshIntegrations()
        refreshActivationState()
        viewModelScope.launch {
            LycusDatabase.seedBuiltInRoutinesIfEmpty(db)
            settingsRepo.settingsFlow.collect { cfg ->
                DiagnosticLogger.enabled = cfg.diagnosticLoggingEnabled
                ttsManager.updateConfig(cfg.languageCode, cfg.speechRate, cfg.selectedVoiceName)
                refreshActivationState()
            }
        }
        viewModelScope.launch {
            LycusVoiceService.wakeEvents.collect { ev ->
                handleWakeActivation(
                    wakePhrase = ev.wakePhrase,
                    pendingCommand = ev.pendingCommand,
                    isLocked = ev.isLockedAtTrigger
                )
            }
        }
        viewModelScope.launch {
            while (true) {
                _musicStatus.value = mediaController.getMusicStatus()
                _batteryStatus.value = deviceController.getBatteryStatus()
                refreshActivationState()
                delay(4000)
            }
        }
    }

    fun onAppForegroundChanged(inForeground: Boolean) {
        appInForeground = inForeground
        refreshActivationState()
    }

    fun refreshActivationState() {
        _isDefaultAssistant.value = deviceStateMonitor.isDefaultAssistant()
        if (pendingUnlockActions.isNotEmpty() && deviceStateMonitor.isDeviceLocked()) {
            _activationState.value = DeviceActivationState.AUTHENTICATION_REQUIRED
            return
        }
        val state = deviceStateMonitor.computeActivationState(
            appInForeground = appInForeground,
            hasMicPermission = permissionManager.hasMicrophonePermission(),
            wakeEnabled = settings.value.wakeWordEnabled && (LycusVoiceService.isRunning || wakeLoopActive)
        )
        _activationState.value = state
    }

    fun handleWakeActivation(
        wakePhrase: String,
        pendingCommand: String = "",
        isLocked: Boolean = deviceStateMonitor.isDeviceLocked()
    ) {
        if (_micManuallyDisabled.value) return
        if (!permissionManager.hasMicrophonePermission()) {
            _activationState.value = DeviceActivationState.PERMISSION_UNAVAILABLE
            _assistantReply.value = "Sesle aktivasyon için mikrofon izni gerekli."
            return
        }
        if (isLocked && !settings.value.lockScreenVoiceEnabled) {
            DiagnosticLogger.log("WAKE", "Kilit ekranında sesli kullanım kapalı; aktivasyon yoksayıldı.", LogSeverity.INFO)
            return
        }

        LycusVoiceService.setMainSessionActive(true, context)
        wakeStateMachine.onProcessingStarted()
        _wakeWordState.value = wakeStateMachine.state
        refreshActivationState()

        if (pendingCommand.isNotBlank()) {
            processCommandText(pendingCommand)
        } else {
            openFollowUpAfterTts = true
            followUpTurnsRemaining = when (settings.value.conversationMode) {
                ConversationMode.SINGLE_COMMAND -> 0
                ConversationMode.FOLLOW_UP_LISTENING -> 1
                ConversationMode.CONTINUOUS_SESSION -> 12
            }
            respondAndSpeak("Dinliyorum.", listOf(ActionStepLog("Uyandırma", wakePhrase, true)), usedCloud = false)
        }
    }

    fun onDeviceUnlockedConfirmed() {
        val raw = pendingUnlockRawText
        val actions = pendingUnlockActions
        pendingUnlockRawText = null
        pendingUnlockActions = emptyList()
        _pendingUnlockPrompt.value = null
        refreshActivationState()

        if (deviceStateMonitor.isDeviceLocked()) {
            _statusMessage.value = LockScreenCommandPolicy.UNLOCK_REQUIRED_MESSAGE_TR
            return
        }
        if (actions.isNotEmpty() && raw != null) {
            viewModelScope.launch {
                executeActionsSequentially(raw, actions)
            }
        }
    }

    fun dismissPendingUnlock() {
        pendingUnlockRawText = null
        pendingUnlockActions = emptyList()
        _pendingUnlockPrompt.value = null
        refreshActivationState()
        _assistantReply.value = "Kilit açma gerektiren işlem iptal edildi."
    }

    private fun handleVoiceNavigation(dest: String): String {
        _navigationEvent.tryEmit(dest)
        return when (dest) {
            "settings" -> "Ayarlar açılıyor."
            "history" -> "Komut geçmişi gösteriliyor."
            "diagnostics" -> "Tanılama ve test ekranı açılıyor."
            "integrations" -> "Entegrasyon ekranı açılıyor."
            "tools" -> "Araçlar açılıyor."
            else -> "Ana ekrana dönülüyor."
        }
    }

    private fun buildVoiceHelpMessage(topic: String?): String {
        return when (topic) {
            "mic_permission" -> if (permissionManager.hasMicrophonePermission()) {
                "Mikrofon izni açık ve kullanıma hazır."
            } else {
                "Mikrofon izni verilmemiş. Ayarlar'dan izin verebilirsiniz."
            }
            "connectivity" -> {
                val net = connectivityMonitor.queryCurrentStatus()
                if (net.isInternetUsable) "İnternet bağlantısı aktif (${net.transportLabelTr})."
                else "Şu anda çevrimdışısınız. Temel cihaz komutları yerel olarak çalışır."
            }
            "why" -> {
                _lastError.value?.let { "${it.userMessageTr} ${it.recoveryHintTr.orEmpty()}" }
                    ?: conversationContext.lastErrorSummary
                    ?: "Son işlemde herhangi bir hata kaydedilmedi."
            }
            "repeat" -> {
                val prev = conversationContext.lastCommandText
                if (!prev.isNullOrBlank()) {
                    viewModelScope.launch { processCommandText(prev) }
                    "Son komut tekrarlanıyor: $prev"
                } else {
                    "Tekrarlanacak bir önceki komut bulunamadı."
                }
            }
            else -> "Müzik kontrolü, el feneri, saat, pil, alarm, sayaç, not, alışveriş listesi, uygulama açma ve Gemini ile sohbet edebilirim."
        }
    }

    fun refreshDeviceAndPermissions() {
        _permissionStatuses.value = permissionManager.getAllStatuses()
        _musicStatus.value = mediaController.getMusicStatus()
        _batteryStatus.value = deviceController.getBatteryStatus()
        refreshActivationState()
        refreshIntegrations()
    }

    fun refreshIntegrations() {
        _integrationStatuses.value = AppCapabilityRegistry.inspectAll(context)
    }

    fun toggleMicrophoneEnabled() {
        val nextDisabled = !_micManuallyDisabled.value
        _micManuallyDisabled.value = nextDisabled
        if (nextDisabled) {
            stopAllVoiceActivity()
            _assistantState.value = AssistantState.MIC_DISABLED
            _visualState.value = LycusVisualState.MIC_DISABLED
            _assistantReply.value = "Mikrofon kapatıldı. Tekrar açmak için mikrofon simgesine dokunun."
        } else {
            _assistantState.value = AssistantState.IDLE
            _visualState.value = LycusVisualState.IDLE
            _assistantReply.value = "Mikrofon hazır. Komut verebilirsiniz."
        }
    }

    fun onMicButtonPressed() {
        if (_micManuallyDisabled.value) {
            _statusMessage.value = "Mikrofon devre dışı. Önce mikrofonu etkinleştirin."
            return
        }
        if (_assistantState.value == AssistantState.SPEAKING) {
            interruptSpeaking()
            return
        }
        if (_assistantState.value == AssistantState.LISTENING) {
            speechManager.stopListening()
            _assistantState.value = AssistantState.PROCESSING
            _visualState.value = LycusVisualState.PROCESSING
            return
        }
        if (!permissionManager.hasMicrophonePermission()) {
            _assistantState.value = AssistantState.ERROR
            _visualState.value = LycusVisualState.PERMISSION_REQUIRED
            _assistantReply.value = "Sesli komut için mikrofon izni gerekli."
            return
        }
        _lastError.value = null
        consecutiveWakeRecoveries = 0
        startSpeechSession(isWakeLoop = false)
    }

    fun startForegroundWakeMode() {
        if (!permissionManager.hasMicrophonePermission()) {
            _statusMessage.value = "Uyandırma dinlemesi için mikrofon izni gerekli."
            return
        }
        if (_micManuallyDisabled.value) _micManuallyDisabled.value = false
        wakeLoopActive = true
        consecutiveWakeRecoveries = 0
        wakeStateMachine.arm(true)
        _wakeWordState.value = wakeStateMachine.state
        LycusVoiceService.start(context, allowLockScreen = settings.value.lockScreenVoiceEnabled)
        refreshActivationState()
        _statusMessage.value = "Ön plan uyandırma dinleme modu aktif ('${settings.value.wakeWordPhrase}')."
    }

    fun stopAllVoiceActivity() {
        wakeLoopActive = false
        openFollowUpAfterTts = false
        followUpTurnsRemaining = 0
        consecutiveWakeRecoveries = 0
        wakeStateMachine.arm(false)
        _wakeWordState.value = wakeStateMachine.state
        activeCommandJob?.cancel()
        speechManager.cancel()
        ttsManager.stop()
        speechManager.setTtsSpeaking(false)
        LycusVoiceService.setMainSessionActive(false, context)
        if (LycusVoiceService.isRunning) {
            LycusVoiceService.stop(context)
        }
        mediaController.releaseVoiceFocus(false, false)
        refreshActivationState()
        _assistantState.value = if (_micManuallyDisabled.value) AssistantState.MIC_DISABLED else AssistantState.IDLE
        _visualState.value = if (_micManuallyDisabled.value) LycusVisualState.MIC_DISABLED else LycusVisualState.IDLE
    }

    fun cancelActiveTask() {
        activeCommandJob?.cancel()
        _activeTask.value = _activeTask.value?.copy(
            overallStatus = TaskStatus.CANCELLED,
            finishedAtMs = System.currentTimeMillis()
        )
        _assistantState.value = AssistantState.IDLE
        _visualState.value = LycusVisualState.IDLE
        _assistantReply.value = "Görev iptal edildi."
        DiagnosticLogger.log("TASK", "Kullanıcı aktif görevi iptal etti.", LogSeverity.INFO, "USER_CANCEL")
    }

    fun interruptSpeaking() {
        ttsManager.stop()
        speechManager.setTtsSpeaking(false)
        mediaController.releaseVoiceFocus(explicitStopInLastRun, settings.value.autoResumeMusic)
        _assistantState.value = if (_micManuallyDisabled.value) AssistantState.MIC_DISABLED else AssistantState.IDLE
        _visualState.value = if (_micManuallyDisabled.value) LycusVisualState.MIC_DISABLED else LycusVisualState.IDLE
    }

    private fun startSpeechSession(isWakeLoop: Boolean) {
        LycusVoiceService.setMainSessionActive(!isWakeLoop, context)
        if (settings.value.duckMusicDuringVoice) {
            mediaController.requestDuckingForVoice()
        }
        _liveTranscript.value = ""
        _assistantState.value = AssistantState.LISTENING
        _visualState.value = LycusVisualState.LISTENING
        if (isWakeLoop) {
            wakeStateMachine.onListeningStarted()
            _wakeWordState.value = wakeStateMachine.state
        }
        speechManager.startListening(
            languageCode = settings.value.languageCode,
            preferOffline = settings.value.localOnlyMode
        )
    }

    private fun handleSpeechError(errorMsg: String, isTimeout: Boolean, isRecoverable: Boolean) {
        // Bounded wake-word recovery — never loop infinitely!
        if (wakeLoopActive && isRecoverable && !_micManuallyDisabled.value && permissionManager.hasMicrophonePermission()) {
            if (consecutiveWakeRecoveries < MAX_CONSECUTIVE_WAKE_RECOVERIES) {
                consecutiveWakeRecoveries++
                _visualState.value = LycusVisualState.RECOVERING
                viewModelScope.launch {
                    val backoffMs = 800L * consecutiveWakeRecoveries
                    delay(backoffMs)
                    if (wakeLoopActive && !_micManuallyDisabled.value) {
                        startSpeechSession(isWakeLoop = true)
                    }
                }
                return
            } else {
                // Stop infinite restart loop gracefully
                wakeLoopActive = false
                wakeStateMachine.onError()
                _wakeWordState.value = wakeStateMachine.state
                if (LycusVoiceService.isRunning) LycusVoiceService.stop(context)
                _assistantReply.value = "Sessizlik/tekrarlanan hata nedeniyle sürekli dinleme duraklatıldı. Tekrar başlatmak için dokunun."
                _assistantState.value = AssistantState.IDLE
                _visualState.value = LycusVisualState.IDLE
                return
            }
        }

        mediaController.releaseVoiceFocus(false, settings.value.autoResumeMusic)
        _assistantReply.value = errorMsg
        _assistantState.value = if (_micManuallyDisabled.value) AssistantState.MIC_DISABLED else AssistantState.ERROR
        _visualState.value = when {
            _micManuallyDisabled.value -> LycusVisualState.MIC_DISABLED
            errorMsg.contains("izin", ignoreCase = true) -> LycusVisualState.PERMISSION_REQUIRED
            isTimeout -> LycusVisualState.IDLE
            else -> LycusVisualState.ERROR
        }
    }

    private fun handleSpeechResult(text: String, confidence: Float) {
        _liveTranscript.value = text
        if (confidence < 0.32f) {
            _assistantReply.value = "Söylediğinizden emin olamadım, lütfen daha net tekrar edin."
            _assistantState.value = AssistantState.ERROR
            _visualState.value = LycusVisualState.ERROR
            return
        }

        val wakeCfg = settings.value.wakeWordEnabled
        if (wakeLoopActive && wakeCfg) {
            val match = wakeStateMachine.tryAcceptWakePhrase(text, settings.value.wakeWordPhrase)
            _wakeWordState.value = wakeStateMachine.state
            if (!match.matched) {
                if (consecutiveWakeRecoveries < MAX_CONSECUTIVE_WAKE_RECOVERIES) {
                    consecutiveWakeRecoveries++
                    viewModelScope.launch {
                        delay(700)
                        if (wakeLoopActive && !_micManuallyDisabled.value) {
                            startSpeechSession(isWakeLoop = true)
                        }
                    }
                }
                return
            }
            if (match.remainingCommand.isBlank()) {
                openFollowUpAfterTts = true
                followUpTurnsRemaining = when (settings.value.conversationMode) {
                    ConversationMode.SINGLE_COMMAND -> 0
                    ConversationMode.FOLLOW_UP_LISTENING -> 1
                    ConversationMode.CONTINUOUS_SESSION -> 12
                }
                respondAndSpeak("Dinliyorum.", emptyList(), usedCloud = false)
                return
            }
        }

        processCommandText(text)
    }

    fun submitTextCommand(text: String) {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return
        val now = System.currentTimeMillis()
        // Prevent duplicate accidental double-submission
        if (trimmed == lastSubmittedText && (now - lastSubmittedAtMs) < DUPLICATE_SEND_DEBOUNCE_MS) {
            return
        }
        lastSubmittedText = trimmed
        lastSubmittedAtMs = now
        _liveTranscript.value = trimmed
        _lastError.value = null
        _lastFailedDraft.value = null
        processCommandText(trimmed)
    }

    fun retryLastFailed() {
        val draft = _lastFailedDraft.value ?: return
        _lastError.value = null
        _lastFailedDraft.value = null
        processCommandText(draft)
    }

    fun copyPreparedText(text: String) {
        val ok = appIntegrationExecutor.copyToClipboard("Lycus Metni", text)
        _statusMessage.value = if (ok) "Metin panoya kopyalandı." else "Panoya kopyalanamadı."
    }

    fun sharePreparedText(appName: String, text: String) {
        val entry = AppCapabilityRegistry.findByName(appName)
        val ok = appIntegrationExecutor.shareText("$appName ile Paylaş", text, targetPackage = null)
        if (!ok && entry?.packageName != null) {
            _statusMessage.value = "Paylaşım ekranı açılamadı."
        }
    }

    fun dismissPreparedFallback() {
        _preparedTextFallback.value = null
    }

    fun selectDisambiguatedContact(contact: ContactMatch) {
        val body = pendingDisambiguationSmsBody
        _disambiguationContacts.value = emptyList()
        pendingDisambiguationSmsBody = null
        _pendingConfirmation.value = PendingConfirmation(
            title = "SMS Taslağı Onayı",
            description = "${contact.displayName} (${contact.phoneNumber}) kişisine şu taslak açılacak: \"${body.orEmpty()}\". Gönderimi yalnızca siz onaylarsınız.",
            confirmLabel = "Taslağı Aç",
            action = LycusAction.PrepareSms(contact.phoneNumber, body)
        )
    }

    fun dismissDisambiguation() {
        _disambiguationContacts.value = emptyList()
        pendingDisambiguationSmsBody = null
        _assistantReply.value = "Kişi seçimi iptal edildi."
        _assistantState.value = AssistantState.IDLE
        _visualState.value = LycusVisualState.IDLE
    }

    private fun processCommandText(rawText: String) {
        activeCommandJob?.cancel()
        val corrId = DiagnosticLogger.newCorrelationId()
        val startedMs = System.currentTimeMillis()
        _preparedTextFallback.value = null

        _activeTask.value = ActiveTaskSnapshot(
            taskId = corrId,
            originalRequest = rawText,
            intentCategory = IntentCategory.UNKNOWN,
            overallStatus = TaskStatus.VALIDATING,
            startedAtMs = startedMs,
            channels = TaskChannel.entries.map {
                ChannelState(
                    channel = it,
                    status = if (it == TaskChannel.VOICE_INPUT) TaskStatus.COMPLETED else if (it == TaskChannel.COMMAND_INTERPRETATION) TaskStatus.RUNNING else TaskStatus.IDLE,
                    detail = if (it == TaskChannel.VOICE_INPUT) "Alındı" else if (it == TaskChannel.COMMAND_INTERPRETATION) "Çözümleniyor" else "Beklemede"
                )
            },
            steps = emptyList(),
            correlationId = corrId
        )

        activeCommandJob = viewModelScope.launch {
            _assistantState.value = AssistantState.PROCESSING
            _visualState.value = LycusVisualState.PROCESSING
            wakeStateMachine.onProcessingStarted()
            _wakeWordState.value = wakeStateMachine.state
            _lastSteps.value = emptyList()
            explicitStopInLastRun = false

            try {
                val customAliases = db.shortcutDao().getAllOnce().associate { it.aliasPhrase to it.targetCommand }
                val plan = parser.parseWithContext(rawText, conversationContext, customAliases)
                _activeTask.value = _activeTask.value?.copy(intentCategory = plan.intentCategory)
                updateChannel(TaskChannel.COMMAND_INTERPRETATION, TaskStatus.COMPLETED, plan.intentCategory.labelTr)
                updateChannel(TaskChannel.TASK_PLANNING, TaskStatus.COMPLETED, if (plan.actions.isNotEmpty()) "${plan.actions.size} adım" else "AI yönlendirme")

                if (plan.actions.contains(LycusAction.CancelOrStop)) {
                    conversationContext = conversationContext.copy(pendingClarification = null, updatedAtMs = System.currentTimeMillis())
                    openFollowUpAfterTts = false
                    followUpTurnsRemaining = 0
                    stopAllVoiceActivity()
                    _assistantReply.value = "Tamam, beklemedeyim."
                    _lastSteps.value = listOf(ActionStepLog("İptal", "İşlem durduruldu", true))
                    recordHistory(rawText, "Tamam, beklemedeyim.", "İptal", true, false)
                    return@launch
                }

                // Store pending clarification if parser asked a follow-up question
                val inferredClarification = parser.inferPendingClarification(plan)
                if (inferredClarification != null) {
                    conversationContext = conversationContext.copy(
                        pendingClarification = inferredClarification,
                        updatedAtMs = System.currentTimeMillis()
                    )
                    openFollowUpAfterTts = true
                } else {
                    conversationContext = conversationContext.copy(
                        pendingClarification = null,
                        lastCommandText = rawText,
                        lastIntentCategory = plan.intentCategory,
                        updatedAtMs = System.currentTimeMillis()
                    )
                }

                if (plan.wakeWordDetected && plan.commandText.isBlank()) {
                    openFollowUpAfterTts = true
                    followUpTurnsRemaining = when (settings.value.conversationMode) {
                        ConversationMode.SINGLE_COMMAND -> 0
                        ConversationMode.FOLLOW_UP_LISTENING -> 1
                        ConversationMode.CONTINUOUS_SESSION -> 12
                    }
                    respondAndSpeak("Dinliyorum.", listOf(ActionStepLog("Uyandırma", "Aktif", true)), usedCloud = false)
                    return@launch
                }

                // Section 39.4 — check lock screen policy before routing to Cloud AI for sensitive/general queries
                if (plan.needsCloudAi && deviceStateMonitor.isDeviceLocked()) {
                    _pendingUnlockPrompt.value = rawText
                    _activationState.value = DeviceActivationState.AUTHENTICATION_REQUIRED
                    updateChannel(TaskChannel.VERIFICATION_FEEDBACK, TaskStatus.AWAITING_PERMISSION, "Kilitli")
                    respondAndSpeak(
                        LockScreenCommandPolicy.UNLOCK_REQUIRED_MESSAGE_TR,
                        listOf(ActionStepLog("Kilit Koruması", "Kimlik doğrulama gerekli", false)),
                        usedCloud = false
                    )
                    return@launch
                }

                if (!plan.needsCloudAi && plan.actions.isNotEmpty()) {
                    _lastUsedCloudAi.value = false
                    executeActionsSequentially(rawText, plan.actions, corrId = corrId)
                    return@launch
                }

                // Cloud AI routing for normal conversation or open-ended commands
                val cfg = settings.value
                if (!cfg.cloudAiEnabled || cfg.localOnlyMode) {
                    val msg = "Bu isteği çevrimdışı modda işleyemiyorum. Temel cihaz komutlarını kullanabilir veya Ayarlar'dan bulut yapay zekâyı açabilirsiniz."
                    respondAndSpeak(msg, listOf(ActionStepLog("Yerel Mod", "Eşleşme bulunamadı", false)), usedCloud = false)
                    recordHistory(rawText, msg, "Yerel eşleşme yok", false, false)
                    return@launch
                }

                val netUsable = connectivityMonitor.queryCurrentStatus().isInternetUsable
                _visualState.value = if (netUsable) LycusVisualState.CONNECTING else LycusVisualState.OFFLINE
                updateChannel(TaskChannel.APP_INTEGRATION, TaskStatus.RUNNING, "Gemini AI")
                _lastUsedCloudAi.value = true
                _assistantReply.value = "Bağlanıyor..."

                val aiResult = if (plan.intentCategory == IntentCategory.CONVERSATION) {
                    geminiProvider.chatNaturally(
                        userText = rawText,
                        history = conversationHistory.toList(),
                        languageCode = cfg.languageCode,
                        isNetworkUsable = netUsable,
                        correlationId = corrId
                    ) { partial ->
                        if (partial.isNotBlank()) _assistantReply.value = partial
                    }
                } else {
                    geminiProvider.interpretAndReply(
                        userText = rawText,
                        languageCode = cfg.languageCode,
                        isNetworkUsable = netUsable,
                        correlationId = corrId
                    )
                }

                aiResult.fold(
                    onSuccess = { interp ->
                        pushTurn("user", rawText)
                        pushTurn("model", interp.replyText)
                        updateChannel(TaskChannel.APP_INTEGRATION, TaskStatus.COMPLETED, "${interp.latencyMs} ms")
                        if (interp.validatedActions.isNotEmpty()) {
                            executeActionsSequentially(rawText, interp.validatedActions, prefixReply = interp.replyText, usedCloud = true, corrId = corrId)
                        } else {
                            updateChannel(TaskChannel.VERIFICATION_FEEDBACK, TaskStatus.COMPLETED, "Yanıtlandı")
                            finishActiveTask(TaskStatus.COMPLETED)
                            val steps = listOf(ActionStepLog("Yapay Zekâ Yanıtı", "${interp.usedModel} (${interp.latencyMs} ms)", true))
                            respondAndSpeak(interp.replyText, steps, usedCloud = true)
                            recordHistory(rawText, interp.replyText, "Yapay Zekâ", true, true)
                        }
                    },
                    onFailure = { err ->
                        val lycusErr = (err as? GeminiAiException)?.lycusError
                            ?: AiErrorClassifier.classify(err, netUsable, corrId)
                        Log.e(TAG, "AI failed [${lycusErr.technicalCode}]", err)
                        _lastError.value = lycusErr
                        _lastFailedDraft.value = rawText
                        updateChannel(TaskChannel.APP_INTEGRATION, TaskStatus.FAILED, lycusErr.technicalCode)
                        updateChannel(TaskChannel.VERIFICATION_FEEDBACK, TaskStatus.FAILED, lycusErr.category.labelTr)
                        finishActiveTask(TaskStatus.FAILED)

                        _assistantReply.value = lycusErr.userMessageTr
                        _lastSteps.value = listOf(ActionStepLog(lycusErr.category.labelTr, lycusErr.technicalCode, false))
                        _assistantState.value = AssistantState.ERROR
                        _visualState.value = if (!netUsable) LycusVisualState.OFFLINE else LycusVisualState.ERROR
                        recordHistory(rawText, lycusErr.userMessageTr, "AI Hatası: ${lycusErr.technicalCode}", false, true)
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Command processing error", e)
                val msg = "Komut işlenirken beklenmeyen bir hata oluştu."
                DiagnosticLogger.log("TASK", "${e::class.java.simpleName}: $msg", LogSeverity.ERROR, "PROC_ERR", corrId)
                _assistantReply.value = msg
                _assistantState.value = AssistantState.ERROR
                _visualState.value = LycusVisualState.ERROR
                finishActiveTask(TaskStatus.FAILED)
            }
        }
    }

    private suspend fun executeActionsSequentially(
        rawText: String,
        actions: List<LycusAction>,
        prefixReply: String? = null,
        usedCloud: Boolean = false,
        corrId: String = DiagnosticLogger.newCorrelationId()
    ) {
        val steps = mutableListOf<ActionStepLog>()
        val stepDetails = mutableListOf<TaskStepDetail>()
        val messages = mutableListOf<String>()
        var allSuccess = true

        for ((idx, action) in actions.withIndex()) {
            // Section 39.5 — recheck lock state IMMEDIATELY before every action!
            if (deviceStateMonitor.isDeviceLocked()) {
                val allowed = LockScreenCommandPolicy.isAllowedWhileLocked(
                    action = action,
                    lockScreenCommandsEnabled = settings.value.lockScreenCommandsEnabled && settings.value.lockScreenPrivacyGuard
                )
                if (!allowed) {
                    pendingUnlockRawText = rawText
                    pendingUnlockActions = actions.drop(idx)
                    _pendingUnlockPrompt.value = rawText
                    _activationState.value = DeviceActivationState.AUTHENTICATION_REQUIRED
                    steps.add(ActionStepLog("Kilit Koruması", LockScreenCommandPolicy.UNLOCK_REQUIRED_MESSAGE_TR, false))
                    updateChannel(TaskChannel.VERIFICATION_FEEDBACK, TaskStatus.AWAITING_PERMISSION, "Kilitli")
                    finishActiveTask(TaskStatus.AWAITING_PERMISSION)
                    respondAndSpeak(LockScreenCommandPolicy.UNLOCK_REQUIRED_MESSAGE_TR, steps, usedCloud)
                    recordHistory(rawText, LockScreenCommandPolicy.UNLOCK_REQUIRED_MESSAGE_TR, "Kilit açma gerekli", false, usedCloud)
                    return
                }
            }

            val stepStart = System.currentTimeMillis()
            val result = actionExecutor.execute(action, bypassConfirmation = false)
            val elapsed = (System.currentTimeMillis() - stepStart).coerceAtLeast(1L)

            // Update conversation context for natural follow-up commands ("oraya şunu yaz", "hayır kapat", "geri al")
            if (result.success) {
                val openedApp = when (action) {
                    is LycusAction.OpenApp -> action.targetName
                    is LycusAction.OpenAppWithText -> action.appName
                    else -> conversationContext.lastAppOpened
                }
                conversationContext = conversationContext.copy(
                    lastAppOpened = openedApp,
                    lastAction = action,
                    lastAiReply = result.spokenMessage,
                    updatedAtMs = System.currentTimeMillis()
                )
            } else {
                conversationContext = conversationContext.copy(
                    lastErrorSummary = result.spokenMessage,
                    updatedAtMs = System.currentTimeMillis()
                )
            }

            steps.add(ActionStepLog(result.stepTitle, result.spokenMessage, result.success))
            stepDetails.add(
                TaskStepDetail(
                    id = "$corrId-$idx",
                    channel = result.channel,
                    title = result.stepTitle,
                    detail = result.spokenMessage,
                    status = when {
                        result.requiresConfirmation != null -> TaskStatus.AWAITING_CONFIRMATION
                        result.success -> TaskStatus.COMPLETED
                        else -> TaskStatus.FAILED
                    },
                    durationMs = elapsed,
                    confirmationState = if (result.requiresConfirmation != null) "Bekleniyor" else "Tamam"
                )
            )
            updateChannel(
                result.channel,
                when {
                    result.requiresConfirmation != null -> TaskStatus.AWAITING_CONFIRMATION
                    result.success -> TaskStatus.COMPLETED
                    else -> TaskStatus.FAILED
                },
                result.stepTitle
            )

            if (result.preparedTextFallback != null) {
                _preparedTextFallback.value = result.preparedTextFallback
            }
            if (!result.disambiguationMatches.isNullOrEmpty()) {
                _disambiguationContacts.value = result.disambiguationMatches
                pendingDisambiguationSmsBody = result.smsPendingBody
            }
            if (result.requiresConfirmation != null) {
                _pendingConfirmation.value = result.requiresConfirmation
            }
            if (result.wasExplicitMediaStop) {
                explicitStopInLastRun = true
            }
            if (!result.success) allSuccess = false
            messages.add(result.spokenMessage)
        }

        _activeTask.value = _activeTask.value?.copy(steps = stepDetails)
        updateChannel(TaskChannel.VERIFICATION_FEEDBACK, if (allSuccess) TaskStatus.COMPLETED else TaskStatus.FAILED, if (allSuccess) "Doğrulandı" else "Eksik/Uyarı")
        finishActiveTask(if (allSuccess) TaskStatus.COMPLETED else TaskStatus.FAILED)

        val combined = if (!prefixReply.isNullOrBlank() && messages.isEmpty()) prefixReply else messages.joinToString(" ")
        val summary = steps.joinToString(" • ") { it.title }
        recordHistory(rawText, combined, summary, allSuccess, usedCloud)
        refreshDeviceAndPermissions()

        // Follow-up conversation mode: automatically listen for next command if turns remain
        if (!openFollowUpAfterTts && followUpTurnsRemaining > 0 && !explicitStopInLastRun &&
            actions.none { it is LycusAction.CancelOrStop || it is LycusAction.OpenApp || it is LycusAction.OpenAppWithText } &&
            _pendingConfirmation.value == null && pendingUnlockActions.isEmpty()
        ) {
            followUpTurnsRemaining--
            openFollowUpAfterTts = settings.value.conversationMode != ConversationMode.SINGLE_COMMAND
        }

        respondAndSpeak(combined, steps, usedCloud)
    }

    fun confirmPendingAction() {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        viewModelScope.launch {
            val result = actionExecutor.execute(pending.action, bypassConfirmation = true)
            val log = ActionStepLog(result.stepTitle, result.spokenMessage, result.success)
            respondAndSpeak(result.spokenMessage, listOf(log), usedCloud = false)
            recordHistory("Onaylandı: ${pending.title}", result.spokenMessage, result.stepTitle, result.success, false)
        }
    }

    fun dismissPendingAction() {
        _pendingConfirmation.value = null
        _assistantReply.value = "İşlem iptal edildi."
        _assistantState.value = if (_micManuallyDisabled.value) AssistantState.MIC_DISABLED else AssistantState.IDLE
        _visualState.value = if (_micManuallyDisabled.value) LycusVisualState.MIC_DISABLED else LycusVisualState.IDLE
    }

    fun testAiConnection() {
        viewModelScope.launch {
            _connectionTest.value = ConnectionTestResult(
                status = ConnectionTestStatus.TESTING,
                messageTr = "Firebase AI Logic bağlantısı test ediliyor..."
            )
            val netUsable = connectivityMonitor.queryCurrentStatus().isInternetUsable
            val res = geminiProvider.testConnection(isNetworkUsable = netUsable)
            _connectionTest.value = res
        }
    }

    fun exportDiagnosticsReport() {
        val report = DiagnosticLogger.exportSanitizedReport(
            appVersion = "1.0 (Fixed)",
            androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}",
            networkState = connectivityMonitor.queryCurrentStatus().transportLabelTr,
            voiceState = voiceEngineState.value.labelTr,
            ttsState = if (ttsReady.value) "Hazır" else "Hazır değil",
            aiState = connectionTest.value.messageTr
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Lycus Anonim Tanılama Raporu")
            putExtra(Intent.EXTRA_TEXT, report)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(Intent.createChooser(shareIntent, "Tanılama Raporunu Paylaş").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            _statusMessage.value = "Rapor paylaşılamadı."
        }
    }

    fun clearDiagnosticLogs() {
        DiagnosticLogger.clear()
        _statusMessage.value = "Tanılama günlükleri temizlendi."
    }

    private fun respondAndSpeak(message: String, steps: List<ActionStepLog>, usedCloud: Boolean) {
        _assistantReply.value = message
        _lastSteps.value = steps
        _lastUsedCloudAi.value = usedCloud
        if (settings.value.silentMode) {
            mediaController.releaseVoiceFocus(explicitStopInLastRun, settings.value.autoResumeMusic)
            _assistantState.value = if (_micManuallyDisabled.value) AssistantState.MIC_DISABLED else AssistantState.COMPLETED
            _visualState.value = if (_micManuallyDisabled.value) LycusVisualState.MIC_DISABLED else LycusVisualState.COMPLETED
        } else {
            speechManager.setTtsSpeaking(true) // Prevent TTS self-triggering
            wakeStateMachine.onSpeakingStarted()
            _wakeWordState.value = wakeStateMachine.state
            _assistantState.value = AssistantState.SPEAKING
            _visualState.value = LycusVisualState.SPEAKING
            ttsManager.speak(message, silentMode = false)
        }
    }

    private fun updateChannel(channel: TaskChannel, status: TaskStatus, detail: String) {
        val current = _activeTask.value ?: return
        val updated = current.channels.map {
            if (it.channel == channel) it.copy(status = status, detail = detail) else it
        }
        _activeTask.value = current.copy(channels = updated)
    }

    private fun finishActiveTask(status: TaskStatus) {
        val current = _activeTask.value ?: return
        _activeTask.value = current.copy(overallStatus = status, finishedAtMs = System.currentTimeMillis())
    }

    private fun pushTurn(role: String, text: String) {
        if (conversationHistory.size >= 10) conversationHistory.removeFirst()
        conversationHistory.addLast(VoiceTurn(role, text))
    }

    private suspend fun recordHistory(
        userText: String,
        reply: String,
        stepsSummary: String,
        success: Boolean,
        usedCloud: Boolean
    ) {
        if (!settings.value.historyStorageEnabled) return
        db.commandHistoryDao().insert(
            CommandHistoryEntity(
                userText = userText,
                assistantResponse = reply,
                stepsSummary = stepsSummary,
                isSuccess = success,
                usedCloudAi = usedCloud,
                languageCode = settings.value.languageCode
            )
        )
    }

    private suspend fun executeRoutine(key: String): String {
        val routine = db.routineDao().findByKey(key)
        return when (key) {
            "morning" -> {
                val time = deviceController.getCurrentTimeText()
                val battery = deviceController.getBatteryStatus()
                val calCount = deviceController.getTodayCalendarCount()
                val weather = weatherService.getWeather(settings.value.defaultCity).getOrNull()
                buildString {
                    append("Günaydın! Saat $time. Pil seviyesi yüzde ${battery.percent}.")
                    if (calCount != null) append(" Bugün takviminizde $calCount etkinlik var.")
                    if (weather != null) append(" ${weather.city} şu an ${weather.conditionTr}, ${weather.temperatureC.toInt()} derece.")
                }
            }
            "study" -> {
                startTimer(25 * 60, "Ders Çalışma")
                val (_, dndMsg) = deviceController.setDoNotDisturb(true)
                "25 dakikalık ders çalışma zamanlayıcısı başlatıldı. $dndMsg"
            }
            "night" -> {
                mediaController.pause()
                explicitStopInLastRun = true
                deviceController.setFlashlight(false)
                mediaController.setVolumePercent(20)
                "İyi geceler! Müzik duraklatıldı, fener kapatıldı ve medya sesi yüzde 20'ye ayarlandı."
            }
            else -> {
                if (routine != null) {
                    val cmds = routine.commandsCsv.split("|").map { it.trim() }.filter { it.isNotEmpty() }
                    val actions = cmds.flatMap { parser.parse(it).actions }
                    actions.forEach { actionExecutor.execute(it) }
                    "${routine.name} rutini çalıştırıldı (${cmds.size} adım)."
                } else {
                    "Belirtilen rutin bulunamadı."
                }
            }
        }
    }

    fun startTimer(durationSeconds: Int, label: String) {
        timerJob?.cancel()
        val total = durationSeconds.coerceAtLeast(1)
        _timerState.value = TimerState(
            isRunning = true,
            isPaused = false,
            label = label,
            totalSeconds = total,
            remainingSeconds = total
        )
        timerJob = viewModelScope.launch {
            while (_timerState.value.remainingSeconds > 0 && _timerState.value.isRunning) {
                if (!_timerState.value.isPaused) {
                    delay(1000L)
                    if (!_timerState.value.isPaused && _timerState.value.isRunning) {
                        _timerState.value = _timerState.value.copy(
                            remainingSeconds = (_timerState.value.remainingSeconds - 1).coerceAtLeast(0)
                        )
                    }
                } else {
                    delay(200L)
                }
            }
            if (_timerState.value.remainingSeconds == 0 && _timerState.value.isRunning) {
                _timerState.value = TimerState()
                notifyTimerFinished(label)
                respondAndSpeak("$label tamamlandı!", listOf(ActionStepLog(label, "Süre doldu", true)), false)
            }
        }
    }

    fun toggleTimerPause() {
        val current = _timerState.value
        if (!current.isRunning) return
        _timerState.value = current.copy(isPaused = !current.isPaused)
    }

    fun cancelTimer() {
        timerJob?.cancel()
        _timerState.value = TimerState()
    }

    private fun notifyTimerFinished(label: String) {
        if (!permissionManager.hasNotificationPermission()) return
        val nm = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(
                    TIMER_CHANNEL_ID,
                    context.getString(R.string.timer_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                )
            )
        }
        val notif = NotificationCompat.Builder(context, TIMER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_lycus_tile)
            .setContentTitle(context.getString(R.string.timer_finished_title))
            .setContentText("$label süresi sona erdi.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        nm.notify(2002, notif)
    }

    // CRUD helpers
    fun addNote(content: String) = viewModelScope.launch {
        if (content.isNotBlank()) db.noteDao().insert(NoteEntity(content = content.trim()))
    }
    fun deleteNote(note: NoteEntity) = viewModelScope.launch { db.noteDao().delete(note) }

    fun addShoppingItem(name: String) = viewModelScope.launch {
        if (name.isNotBlank()) db.shoppingDao().insert(ShoppingItemEntity(name = name.trim()))
    }
    fun toggleShoppingItem(item: ShoppingItemEntity) = viewModelScope.launch {
        db.shoppingDao().update(item.copy(isChecked = !item.isChecked))
    }
    fun deleteShoppingItem(item: ShoppingItemEntity) = viewModelScope.launch { db.shoppingDao().delete(item) }
    fun clearShoppingList() = viewModelScope.launch { db.shoppingDao().clearAll() }

    fun addReminder(title: String, timeHint: String?) = viewModelScope.launch {
        if (title.isNotBlank()) db.reminderDao().insert(ReminderEntity(title = title.trim(), timeHint = timeHint))
    }
    fun toggleReminder(reminder: ReminderEntity) = viewModelScope.launch {
        db.reminderDao().update(reminder.copy(isDone = !reminder.isDone))
    }
    fun deleteReminder(reminder: ReminderEntity) = viewModelScope.launch { db.reminderDao().delete(reminder) }

    fun addCustomRoutine(name: String, trigger: String, commandsCsv: String) = viewModelScope.launch {
        if (name.isNotBlank() && commandsCsv.isNotBlank()) {
            val key = "custom_${System.currentTimeMillis()}"
            db.routineDao().insert(
                RoutineEntity(
                    routineKey = key,
                    name = name.trim(),
                    triggerPhrase = trigger.trim().ifBlank { name.trim() },
                    description = commandsCsv.replace("|", " → "),
                    commandsCsv = commandsCsv.trim(),
                    isBuiltIn = false,
                    isEnabled = true
                )
            )
        }
    }
    fun deleteRoutine(routine: RoutineEntity) = viewModelScope.launch {
        if (!routine.isBuiltIn) db.routineDao().delete(routine)
    }
    fun runRoutineNow(routine: RoutineEntity) {
        submitTextCommand(routine.triggerPhrase)
    }

    fun addShortcut(alias: String, command: String, favorite: Boolean) = viewModelScope.launch {
        if (alias.isNotBlank() && command.isNotBlank()) {
            db.shortcutDao().insert(
                CustomShortcutEntity(aliasPhrase = alias.trim(), targetCommand = command.trim(), isFavorite = favorite)
            )
        }
    }
    fun toggleShortcutFavorite(s: CustomShortcutEntity) = viewModelScope.launch {
        db.shortcutDao().update(s.copy(isFavorite = !s.isFavorite))
    }
    fun deleteShortcut(s: CustomShortcutEntity) = viewModelScope.launch { db.shortcutDao().delete(s) }

    fun clearHistory() = viewModelScope.launch { db.commandHistoryDao().clearAll() }
    fun deleteHistoryItem(id: Long) = viewModelScope.launch { db.commandHistoryDao().deleteById(id) }

    fun updateSettings(transform: (LycusSettings) -> LycusSettings) {
        viewModelScope.launch {
            settingsRepo.update(transform)
            val updated = settingsRepo.settingsFlow.first()
            if (updated.listeningMode != ListeningMode.WAKE_WORD_FOREGROUND && wakeLoopActive) {
                stopAllVoiceActivity()
            }
            // Immediately disable lock-screen listening when the user turns it off (Section 39.6)
            if (!updated.lockScreenVoiceEnabled && LycusVoiceService.isRunning) {
                LycusVoiceService.start(context, allowLockScreen = false)
            }
            refreshActivationState()
        }
    }

    fun completeOnboarding() {
        updateSettings { it.copy(onboardingCompleted = true) }
    }

    fun resetSettings() {
        viewModelScope.launch {
            settingsRepo.resetAll()
            _statusMessage.value = "Ayarlar varsayılan değerlere sıfırlandı."
        }
    }

    fun consumeStatusMessage() {
        _statusMessage.value = null
    }

    override fun onCleared() {
        wakeLoopActive = false
        connectivityMonitor.stop()
        timerJob?.cancel()
        speechManager.release()
        ttsManager.release()
        deviceController.release()
        super.onCleared()
    }
}
