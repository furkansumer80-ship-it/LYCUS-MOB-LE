package com.example

import android.Manifest
import android.app.Activity
import android.app.role.RoleManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.configureAppCheck
import com.example.ui.LycusViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import com.example.ui.screens.AssistantHomeScreen
import com.example.ui.screens.DiagnosticsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.IntegrationsScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.InstrumentCyan
import com.example.ui.theme.LycusTheme
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack
import com.example.voice.LycusVoiceService

data class WakeIntentPayload(
    val startListening: Boolean,
    val wakePhrase: String = "",
    val pendingCommand: String = "",
    val lockScreenWake: Boolean = false,
    val nonce: Long = System.nanoTime()
)

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_START_LISTENING = "com.example.lycus.EXTRA_START_LISTENING"
        const val EXTRA_WAKE_PHRASE = "com.example.lycus.EXTRA_WAKE_PHRASE"
        const val EXTRA_PENDING_COMMAND = "com.example.lycus.EXTRA_PENDING_COMMAND"
        const val EXTRA_LOCK_SCREEN_WAKE = "com.example.lycus.EXTRA_LOCK_SCREEN_WAKE"
    }

    private val incomingWakeFlow = MutableStateFlow<WakeIntentPayload?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Required App Check wiring with launch intent BEFORE Compose UI / ViewModels / Firebase
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        applyLockScreenFlagsIfNeeded(intent)
        dispatchWakeIntent(intent)

        setContent {
            LycusTheme {
                LycusAppRoot(
                    incomingWakeFlow = incomingWakeFlow,
                    onConsumeWake = { incomingWakeFlow.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyLockScreenFlagsIfNeeded(intent)
        dispatchWakeIntent(intent)
    }

    private fun dispatchWakeIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_START_LISTENING, false) == true) {
            incomingWakeFlow.value = WakeIntentPayload(
                startListening = true,
                wakePhrase = intent.getStringExtra(EXTRA_WAKE_PHRASE).orEmpty(),
                pendingCommand = intent.getStringExtra(EXTRA_PENDING_COMMAND).orEmpty(),
                lockScreenWake = intent.getBooleanExtra(EXTRA_LOCK_SCREEN_WAKE, false)
            )
        }
    }

    private fun applyLockScreenFlagsIfNeeded(intent: Intent?) {
        val lockWake = intent?.getBooleanExtra(EXTRA_LOCK_SCREEN_WAKE, false) == true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(lockWake)
            setTurnScreenOn(lockWake)
        } else if (lockWake) {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
    }
}

private data class NavDestination(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private enum class SettingsSubRoute {
    NONE,
    INTEGRATIONS,
    DIAGNOSTICS
}

@Composable
private fun LycusAppRoot(
    incomingWakeFlow: MutableStateFlow<WakeIntentPayload?>,
    onConsumeWake: () -> Unit,
    vm: LycusViewModel = viewModel()
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current

    val settings by vm.settings.collectAsStateWithLifecycle()
    val assistantState by vm.assistantState.collectAsStateWithLifecycle()
    val visualState by vm.visualState.collectAsStateWithLifecycle()
    val wakeWordState by vm.wakeWordState.collectAsStateWithLifecycle()
    val networkStatus by vm.networkStatus.collectAsStateWithLifecycle()
    val amplitude by vm.amplitude.collectAsStateWithLifecycle()
    val liveTranscript by vm.liveTranscript.collectAsStateWithLifecycle()
    val assistantReply by vm.assistantReply.collectAsStateWithLifecycle()
    val lastUsedCloudAi by vm.lastUsedCloudAi.collectAsStateWithLifecycle()
    val lastSteps by vm.lastSteps.collectAsStateWithLifecycle()
    val activeTask by vm.activeTask.collectAsStateWithLifecycle()
    val lastError by vm.lastError.collectAsStateWithLifecycle()
    val lastFailedDraft by vm.lastFailedDraft.collectAsStateWithLifecycle()
    val preparedTextFallback by vm.preparedTextFallback.collectAsStateWithLifecycle()
    val disambiguationContacts by vm.disambiguationContacts.collectAsStateWithLifecycle()
    val connectionTest by vm.connectionTest.collectAsStateWithLifecycle()
    val integrationStatuses by vm.integrationStatuses.collectAsStateWithLifecycle()
    val diagnosticEvents by vm.diagnosticEvents.collectAsStateWithLifecycle()
    val voiceEngineState by vm.voiceEngineState.collectAsStateWithLifecycle()
    val ttsReady by vm.ttsReady.collectAsStateWithLifecycle()

    val activationState by vm.activationState.collectAsStateWithLifecycle()
    val isDefaultAssistant by vm.isDefaultAssistant.collectAsStateWithLifecycle()
    val pendingUnlockPrompt by vm.pendingUnlockPrompt.collectAsStateWithLifecycle()
    val wakeServiceStatus by vm.wakeServiceStatus.collectAsStateWithLifecycle()
    val incomingWake by incomingWakeFlow.collectAsStateWithLifecycle()

    val musicStatus by vm.musicStatus.collectAsStateWithLifecycle()
    val batteryStatus by vm.batteryStatus.collectAsStateWithLifecycle()
    val isTorchOn by vm.isTorchOn.collectAsStateWithLifecycle()
    val micManuallyDisabled by vm.micManuallyDisabled.collectAsStateWithLifecycle()
    val timerState by vm.timerState.collectAsStateWithLifecycle()
    val pendingConfirmation by vm.pendingConfirmation.collectAsStateWithLifecycle()
    val permissionStatuses by vm.permissionStatuses.collectAsStateWithLifecycle()
    val availableVoices by vm.availableVoices.collectAsStateWithLifecycle()
    val statusMessage by vm.statusMessage.collectAsStateWithLifecycle()

    val history by vm.history.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val shoppingItems by vm.shoppingItems.collectAsStateWithLifecycle()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val routines by vm.routines.collectAsStateWithLifecycle()
    val shortcuts by vm.shortcuts.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    val assistantRoleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { _ -> vm.refreshActivationState() }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> vm.refreshDeviceAndPermissions() }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> vm.refreshDeviceAndPermissions() }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> vm.refreshDeviceAndPermissions() }

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> vm.refreshDeviceAndPermissions() }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    vm.onAppForegroundChanged(true)
                    vm.refreshActivationState()
                }
                Lifecycle.Event.ON_PAUSE -> vm.onAppForegroundChanged(false)
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            vm.consumeStatusMessage()
        }
    }

    LaunchedEffect(incomingWake?.nonce) {
        val payload = incomingWake ?: return@LaunchedEffect
        onConsumeWake()
        if (payload.startListening && vm.permissionManager.hasMicrophonePermission()) {
            if (payload.wakePhrase.isNotBlank() || payload.pendingCommand.isNotBlank()) {
                vm.handleWakeActivation(
                    wakePhrase = payload.wakePhrase.ifBlank { "Lycus" },
                    pendingCommand = payload.pendingCommand,
                    isLocked = payload.lockScreenWake || vm.deviceStateMonitor.isDeviceLocked()
                )
            } else {
                vm.onMicButtonPressed()
            }
        }
    }

    val hasMicPermission = permissionStatuses.firstOrNull { it.id == "mic" }?.isGranted == true

    if (!settings.onboardingCompleted) {
        OnboardingScreen(
            onRequestMicPermission = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
            onFinish = { vm.completeOnboarding() },
            modifier = Modifier
                .fillMaxSize()
                .background(VoidBlack)
                .windowInsetsPadding(WindowInsets.safeDrawing)
        )
        return
    }

    val destinations = remember {
        listOf(
            NavDestination("Asistan", Icons.Filled.Mic, Icons.Outlined.Mic),
            NavDestination("Araçlar", Icons.Filled.Build, Icons.Outlined.Build),
            NavDestination("Geçmiş", Icons.Filled.History, Icons.Outlined.History),
            NavDestination("Ayarlar", Icons.Filled.Settings, Icons.Outlined.Settings)
        )
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var settingsSubRoute by rememberSaveable { mutableStateOf(SettingsSubRoute.NONE) }

    LaunchedEffect(Unit) {
        vm.navigationEvent.collect { dest ->
            when (dest) {
                "settings" -> {
                    settingsSubRoute = SettingsSubRoute.NONE
                    selectedTab = 3
                    vm.refreshDeviceAndPermissions()
                }
                "history" -> {
                    settingsSubRoute = SettingsSubRoute.NONE
                    selectedTab = 2
                }
                "tools" -> {
                    settingsSubRoute = SettingsSubRoute.NONE
                    selectedTab = 1
                }
                "diagnostics" -> {
                    selectedTab = 3
                    settingsSubRoute = SettingsSubRoute.DIAGNOSTICS
                }
                "integrations" -> {
                    selectedTab = 3
                    vm.refreshIntegrations()
                    settingsSubRoute = SettingsSubRoute.INTEGRATIONS
                }
                else -> {
                    settingsSubRoute = SettingsSubRoute.NONE
                    selectedTab = 0
                }
            }
        }
    }

    if (settingsSubRoute != SettingsSubRoute.NONE) {
        BackHandler { settingsSubRoute = SettingsSubRoute.NONE }
    } else if (selectedTab != 0) {
        BackHandler { selectedTab = 0 }
    }

    val requestPermById: (String) -> Unit = { id ->
        when (id) {
            "mic" -> micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            "notif" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            "contacts" -> contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
            "calendar" -> calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(VoidBlack)) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = VoidBlack,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail && settingsSubRoute == SettingsSubRoute.NONE) {
                    NavigationBar(
                        containerColor = DeepObsidian,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        destinations.forEachIndexed { index, dest ->
                            NavigationBarItem(
                                selected = selectedTab == index,
                                onClick = {
                                    selectedTab = index
                                    if (index == 3) vm.refreshDeviceAndPermissions()
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == index) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = InstrumentCyan,
                                    selectedTextColor = InstrumentCyan,
                                    indicatorColor = SurfaceElevated,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && settingsSubRoute == SettingsSubRoute.NONE) {
                    NavigationRail(containerColor = DeepObsidian) {
                        destinations.forEachIndexed { index, dest ->
                            NavigationRailItem(
                                selected = selectedTab == index,
                                onClick = {
                                    selectedTab = index
                                    if (index == 3) vm.refreshDeviceAndPermissions()
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == index) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = InstrumentCyan,
                                    selectedTextColor = InstrumentCyan,
                                    indicatorColor = SurfaceElevated,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                )
                            )
                        }
                    }
                }

                when {
                    settingsSubRoute == SettingsSubRoute.INTEGRATIONS -> IntegrationsScreen(
                        statuses = integrationStatuses,
                        onBack = { settingsSubRoute = SettingsSubRoute.NONE }
                    )

                    settingsSubRoute == SettingsSubRoute.DIAGNOSTICS -> DiagnosticsScreen(
                        appVersion = "1.0 (Fixed)",
                        networkStatus = networkStatus,
                        voiceEngineState = voiceEngineState,
                        speechAvailable = vm.speechManager.isRecognitionAvailable(),
                        ttsReady = ttsReady,
                        connectionTest = connectionTest,
                        events = diagnosticEvents,
                        onTestAiConnection = { vm.testAiConnection() },
                        onExportReport = { vm.exportDiagnosticsReport() },
                        onClearLogs = { vm.clearDiagnosticLogs() },
                        onBack = { settingsSubRoute = SettingsSubRoute.NONE }
                    )

                    selectedTab == 0 -> AssistantHomeScreen(
                        assistantState = assistantState,
                        visualState = visualState,
                        wakeWordState = wakeWordState,
                        networkStatus = networkStatus,
                        amplitude = amplitude,
                        liveTranscript = liveTranscript,
                        assistantReply = assistantReply,
                        lastUsedCloudAi = lastUsedCloudAi,
                        lastSteps = lastSteps,
                        activeTask = activeTask,
                        lastError = lastError,
                        lastFailedDraft = lastFailedDraft,
                        preparedTextFallback = preparedTextFallback,
                        disambiguationContacts = disambiguationContacts,
                        musicStatus = musicStatus,
                        batteryStatus = batteryStatus,
                        isTorchOn = isTorchOn,
                        micManuallyDisabled = micManuallyDisabled,
                        timerState = timerState,
                        settings = settings,
                        hasMicPermission = hasMicPermission,
                        pendingConfirmation = pendingConfirmation,
                        activationState = activationState,
                        pendingUnlockPrompt = pendingUnlockPrompt,
                        onRequestUnlock = {
                            if (activity != null) {
                                vm.deviceStateMonitor.requestUnlockForPendingAction(
                                    activity = activity,
                                    onUnlocked = { vm.onDeviceUnlockedConfirmed() },
                                    onCancelledOrFailed = {}
                                )
                            }
                        },
                        onDismissUnlock = { vm.dismissPendingUnlock() },
                        onMicPress = { vm.onMicButtonPressed() },
                        onToggleMicDisabled = { vm.toggleMicrophoneEnabled() },
                        onRequestMicPermission = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                        onSubmitTextCommand = { vm.submitTextCommand(it) },
                        onCancelActiveTask = { vm.cancelActiveTask() },
                        onRetryLastFailed = { vm.retryLastFailed() },
                        onCopyPreparedText = { vm.copyPreparedText(it) },
                        onSharePreparedText = { app, txt -> vm.sharePreparedText(app, txt) },
                        onDismissPreparedFallback = { vm.dismissPreparedFallback() },
                        onSelectDisambiguatedContact = { vm.selectDisambiguatedContact(it) },
                        onDismissDisambiguation = { vm.dismissDisambiguation() },
                        onMediaAction = { action ->
                            when (action) {
                                "pause" -> vm.submitTextCommand("müziği durdur")
                                "play" -> vm.submitTextCommand("müziğe devam et")
                                "next" -> vm.submitTextCommand("sonraki şarkıya geç")
                                "prev" -> vm.submitTextCommand("önceki şarkıyı aç")
                                "vol_up" -> vm.submitTextCommand("sesi aç")
                                "vol_down" -> vm.submitTextCommand("sesi kıs")
                            }
                        },
                        onToggleFlashlight = {
                            vm.submitTextCommand(if (isTorchOn) "feneri kapat" else "feneri aç")
                        },
                        onToggleTimerPause = { vm.toggleTimerPause() },
                        onCancelTimer = { vm.cancelTimer() },
                        onConfirmPending = { vm.confirmPendingAction() },
                        onDismissPending = { vm.dismissPendingAction() }
                    )

                    selectedTab == 1 -> ToolsScreen(
                        routines = routines,
                        notes = notes,
                        shoppingItems = shoppingItems,
                        reminders = reminders,
                        shortcuts = shortcuts,
                        timerState = timerState,
                        onRunRoutine = {
                            selectedTab = 0
                            vm.runRoutineNow(it)
                        },
                        onAddRoutine = { name, trigger, cmds -> vm.addCustomRoutine(name, trigger, cmds) },
                        onDeleteRoutine = { vm.deleteRoutine(it) },
                        onAddNote = { vm.addNote(it) },
                        onDeleteNote = { vm.deleteNote(it) },
                        onAddShopping = { vm.addShoppingItem(it) },
                        onToggleShopping = { vm.toggleShoppingItem(it) },
                        onDeleteShopping = { vm.deleteShoppingItem(it) },
                        onAddReminder = { t, h -> vm.addReminder(t, h) },
                        onToggleReminder = { vm.toggleReminder(it) },
                        onDeleteReminder = { vm.deleteReminder(it) },
                        onStartTimer = { secs, label -> vm.startTimer(secs, label) },
                        onToggleTimerPause = { vm.toggleTimerPause() },
                        onCancelTimer = { vm.cancelTimer() },
                        onAddShortcut = { a, c, f -> vm.addShortcut(a, c, f) },
                        onToggleShortcutFavorite = { vm.toggleShortcutFavorite(it) },
                        onDeleteShortcut = { vm.deleteShortcut(it) },
                        onRunShortcutCommand = {
                            selectedTab = 0
                            vm.submitTextCommand(it)
                        }
                    )

                    selectedTab == 2 -> HistoryScreen(
                        history = history,
                        onReplayCommand = {
                            selectedTab = 0
                            vm.submitTextCommand(it)
                        },
                        onDeleteItem = { vm.deleteHistoryItem(it) },
                        onClearAll = { vm.clearHistory() }
                    )

                    selectedTab == 3 -> SettingsScreen(
                        settings = settings,
                        availableVoices = availableVoices,
                        permissionStatuses = permissionStatuses,
                        isWakeServiceRunning = LycusVoiceService.isRunning,
                        activationState = activationState,
                        isDefaultAssistant = isDefaultAssistant,
                        wakeServiceStatus = wakeServiceStatus,
                        onUpdateSettings = { vm.updateSettings(it) },
                        onStartWakeService = { vm.startForegroundWakeMode() },
                        onStopWakeService = { vm.stopAllVoiceActivity() },
                        onRequestDefaultAssistant = {
                            try {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    val roleManager = context.getSystemService(RoleManager::class.java)
                                    if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_ASSISTANT) && !roleManager.isRoleHeld(RoleManager.ROLE_ASSISTANT)) {
                                        assistantRoleLauncher.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT))
                                        return@SettingsScreen
                                    }
                                }
                                assistantRoleLauncher.launch(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS))
                            } catch (_: Exception) {
                                vm.permissionManager.openSpecialSetting("apps")
                            }
                        },
                        onRequestPermission = requestPermById,
                        onOpenSpecialPermission = { vm.permissionManager.openSpecialSetting(it) },
                        onOpenIntegrations = {
                            vm.refreshIntegrations()
                            settingsSubRoute = SettingsSubRoute.INTEGRATIONS
                        },
                        onOpenDiagnostics = { settingsSubRoute = SettingsSubRoute.DIAGNOSTICS },
                        onResetSettings = { vm.resetSettings() }
                    )
                }
            }
        }
    }
}
