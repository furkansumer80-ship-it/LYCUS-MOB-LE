package com.example.voice

import android.Manifest
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.ai.WakeWordMatcher
import com.example.core.DiagnosticLogger
import com.example.core.LogSeverity
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

data class WakeTriggerEvent(
    val wakePhrase: String,
    val pendingCommand: String,
    val isLockedAtTrigger: Boolean,
    val timestampMs: Long = System.currentTimeMillis()
)

/**
 * Visible foreground microphone service following Android 14+ foregroundServiceType rules.
 * Runs a real, bounded SpeechRecognizer wake-phrase loop with cooldown and duplicate protection.
 * Always displays an ongoing notification with an immediate Stop action button.
 *
 * Honest OS limitation: Android does not guarantee uninterrupted microphone access when the
 * screen is off, in Doze, or after the app is force-stopped. Always-on screen-off DSP wake
 * requires OEM/system-signed assistant integration.
 */
class LycusVoiceService : Service() {

    companion object {
        const val CHANNEL_ID = "lycus_voice_channel"
        const val NOTIFICATION_ID = 1001
        const val ACTION_START = "com.example.lycus.ACTION_START_LISTENING"
        const val ACTION_STOP = "com.example.lycus.ACTION_STOP_LISTENING"
        const val ACTION_PAUSE_WAKE_LOOP = "com.example.lycus.ACTION_PAUSE_WAKE_LOOP"
        const val ACTION_RESUME_WAKE_LOOP = "com.example.lycus.ACTION_RESUME_WAKE_LOOP"

        const val EXTRA_ALLOW_LOCK_SCREEN = "com.example.lycus.EXTRA_ALLOW_LOCK_SCREEN"

        private val _runningFlow = MutableStateFlow(false)
        val runningFlow: StateFlow<Boolean> = _runningFlow.asStateFlow()

        private val _wakeEvents = MutableSharedFlow<WakeTriggerEvent>(extraBufferCapacity = 4)
        val wakeEvents: SharedFlow<WakeTriggerEvent> = _wakeEvents.asSharedFlow()

        private val _lastServiceStatus = MutableStateFlow("Beklemede")
        val lastServiceStatus: StateFlow<String> = _lastServiceStatus.asStateFlow()

        /** Shared lock so the background wake loop stays paused while MainActivity's recognizer or TTS is active. */
        val mainSessionActive = AtomicBoolean(false)

        var isRunning: Boolean
            get() = _runningFlow.value
            private set(value) {
                _runningFlow.value = value
            }

        fun start(context: Context, allowLockScreen: Boolean = false) {
            val intent = Intent(context, LycusVoiceService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_ALLOW_LOCK_SCREEN, allowLockScreen)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, LycusVoiceService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {
                isRunning = false
            }
        }

        fun setMainSessionActive(active: Boolean, context: Context? = null) {
            mainSessionActive.set(active)
            if (context != null && isRunning) {
                val intent = Intent(context, LycusVoiceService::class.java).apply {
                    action = if (active) ACTION_PAUSE_WAKE_LOOP else ACTION_RESUME_WAKE_LOOP
                }
                try {
                    context.startService(intent)
                } catch (_: Exception) {
                    // Ignore if service stopped concurrently
                }
            }
        }
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var allowLockScreenWake: Boolean = false
    private var wakeLoopActive: Boolean = false
    private var consecutiveErrors: Int = 0
    private var lastTriggerMs: Long = 0L
    private val cooldownMs: Long = 2_400L

    private val restartRunnable = Runnable {
        if (wakeLoopActive && !mainSessionActive.get() && isRunning) {
            startWakeListeningCycle()
        }
    }

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                DiagnosticLogger.log("WakeService", "Ön plan uyandırma servisi kullanıcı tarafından durduruldu.", LogSeverity.INFO)
                stopSelfCleanly()
                return START_NOT_STICKY
            }
            ACTION_PAUSE_WAKE_LOOP -> {
                pauseWakeLoop()
                return START_NOT_STICKY
            }
            ACTION_RESUME_WAKE_LOOP -> {
                if (isRunning && !mainSessionActive.get()) {
                    scheduleRestart(850L)
                }
                return START_NOT_STICKY
            }
        }

        allowLockScreenWake = intent?.getBooleanExtra(EXTRA_ALLOW_LOCK_SCREEN, false) == true

        // Verify microphone permission before entering microphone FGS
        val hasMic = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            _lastServiceStatus.value = "Mikrofon izni verilmedi"
            DiagnosticLogger.log("WakeService", "Mikrofon izni eksik; uyandırma servisi başlatılamadı.", LogSeverity.ERROR, "MIC_MISSING")
            stopSelfCleanly()
            return START_NOT_STICKY
        }

        val notification = buildNotification("“Lycus, uyan” veya “Sistemi başlat” bekleniyor.")
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            isRunning = true
            wakeLoopActive = true
            consecutiveErrors = 0
            _lastServiceStatus.value = "Ön planda uyandırma bekleniyor"
            DiagnosticLogger.log("WakeService", "Ön plan uyandırma dinleyicisi başlatıldı (kilit ekranı: $allowLockScreenWake).", LogSeverity.INFO)
            if (!mainSessionActive.get()) {
                scheduleRestart(350L)
            }
        } catch (e: Exception) {
            _lastServiceStatus.value = "Servis sistem tarafından kısıtlandı"
            DiagnosticLogger.log("WakeService", "Ön plan servisi başlatılamadı: ${e.message}", LogSeverity.ERROR, "FGS_DENIED")
            stopSelfCleanly()
        }
        return START_NOT_STICKY
    }

    private fun pauseWakeLoop() {
        mainHandler.removeCallbacks(restartRunnable)
        destroyRecognizer()
    }

    private fun scheduleRestart(delayMs: Long) {
        mainHandler.removeCallbacks(restartRunnable)
        if (!wakeLoopActive || !isRunning) return
        mainHandler.postDelayed(restartRunnable, delayMs)
    }

    private fun startWakeListeningCycle() {
        if (mainSessionActive.get() || !wakeLoopActive || !isRunning) return
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            _lastServiceStatus.value = "Cihazda konuşma tanıma servisi bulunamadı"
            DiagnosticLogger.log("WakeService", "SpeechRecognizer kullanılabilir değil.", LogSeverity.ERROR, "STT_UNAVAILABLE")
            stopSelfCleanly()
            return
        }

        val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val isLocked = try {
            km?.isKeyguardLocked == true || km?.isDeviceLocked == true
        } catch (_: Exception) {
            false
        }
        if (isLocked && !allowLockScreenWake) {
            _lastServiceStatus.value = "Kilit ekranında uyandırma ayarı kapalı"
            scheduleRestart(3_000L)
            return
        }

        destroyRecognizer()
        try {
            val recognizer = SpeechRecognizer.createSpeechRecognizer(this)
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    consecutiveErrors = 0
                    _lastServiceStatus.value = if (isLocked) {
                        "Kilit ekranında uyandırma bekleniyor"
                    } else {
                        "Uyandırma kelimesi dinleniyor"
                    }
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    if (!wakeLoopActive || mainSessionActive.get()) return
                    when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                            scheduleRestart(600L)
                        }
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                            _lastServiceStatus.value = "Mikrofon izni reddedildi"
                            stopSelfCleanly()
                        }
                        SpeechRecognizer.ERROR_AUDIO,
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                            consecutiveErrors++
                            if (consecutiveErrors >= 6) {
                                _lastServiceStatus.value = "Mikrofon başka bir uygulama tarafından kullanılıyor"
                                scheduleRestart(4_000L)
                            } else {
                                scheduleRestart(1_400L)
                            }
                        }
                        else -> {
                            consecutiveErrors++
                            val backoff = (1_000L * consecutiveErrors.coerceAtMost(5))
                            scheduleRestart(backoff)
                        }
                    }
                }

                override fun onResults(results: Bundle?) {
                    val candidates = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                    if (handleTranscriptCandidates(candidates, isLocked)) return
                    scheduleRestart(550L)
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val candidates = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                    handleTranscriptCandidates(candidates, isLocked)
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "tr-TR")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
            }
            recognizer.startListening(intent)
        } catch (e: Exception) {
            consecutiveErrors++
            DiagnosticLogger.log("WakeService", "Uyandırma dinleyicisi hatası: ${e.message}", LogSeverity.WARN, "WAKE_ERR")
            scheduleRestart(2_000L)
        }
    }

    private fun handleTranscriptCandidates(candidates: List<String>, isLocked: Boolean): Boolean {
        val now = System.currentTimeMillis()
        if (lastTriggerMs > 0L && (now - lastTriggerMs) < cooldownMs) return false
        for (candidate in candidates) {
            val match = WakeWordMatcher.matchAndStrip(candidate, requireHeyPrefix = false)
            if (match.matched) {
                lastTriggerMs = now
                DiagnosticLogger.log("WakeService", "Uyandırma ifadesi algılandı: '${match.matchedPhrase}' (kilitli=$isLocked)", LogSeverity.INFO, "WAKE_HIT")
                pauseWakeLoop()

                val event = WakeTriggerEvent(
                    wakePhrase = match.matchedPhrase,
                    pendingCommand = match.remainingCommand,
                    isLockedAtTrigger = isLocked
                )
                _wakeEvents.tryEmit(event)
                launchOrNotifyMainActivity(event)
                return true
            }
        }
        return false
    }

    private fun launchOrNotifyMainActivity(event: WakeTriggerEvent) {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_START_LISTENING, true)
            putExtra(MainActivity.EXTRA_WAKE_PHRASE, event.wakePhrase)
            putExtra(MainActivity.EXTRA_PENDING_COMMAND, event.pendingCommand)
            putExtra(MainActivity.EXTRA_LOCK_SCREEN_WAKE, event.isLockedAtTrigger)
        }
        try {
            startActivity(launchIntent)
        } catch (_: Exception) {
            // Android 10+ BAL restrictions may block activity launch from background;
            // update notification with high-priority tap action so user isn't misled.
            val nm = getSystemService(NotificationManager::class.java)
            nm?.notify(NOTIFICATION_ID, buildNotification("Lycus uyandırıldı — açmak için dokunun."))
        }
        // Resume standby loop after short grace period if MainActivity doesn't hold the mic lock.
        scheduleRestart(4_000L)
    }

    private fun destroyRecognizer() {
        val r = speechRecognizer
        speechRecognizer = null
        try {
            r?.stopListening()
            r?.cancel()
            r?.destroy()
        } catch (_: Exception) {
            // Safe cleanup
        }
    }

    private fun stopSelfCleanly() {
        wakeLoopActive = false
        mainHandler.removeCallbacks(restartRunnable)
        destroyRecognizer()
        isRunning = false
        _lastServiceStatus.value = "Durduruldu"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    private fun buildNotification(statusText: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_START_LISTENING, true)
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = Intent(this, LycusVoiceService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_lycus_tile)
            .setContentTitle(getString(R.string.service_notification_title))
            .setContentText(statusText)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPending)
            .addAction(
                R.drawable.ic_lycus_tile,
                getString(R.string.service_action_stop),
                stopPending
            )
            .build()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.service_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.service_channel_desc)
            }
            nm.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        wakeLoopActive = false
        mainHandler.removeCallbacks(restartRunnable)
        destroyRecognizer()
        isRunning = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
