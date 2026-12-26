package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.NetworkStatus
import com.example.domain.ActionStepLog
import com.example.domain.ActiveTaskSnapshot
import com.example.domain.AssistantState
import com.example.domain.BatteryStatus
import com.example.domain.ChannelState
import com.example.domain.ContactMatch
import com.example.domain.DeviceActivationState
import com.example.domain.LycusError
import com.example.domain.LycusSettings
import com.example.domain.LycusVisualState
import com.example.domain.MusicStatus
import com.example.domain.PendingConfirmation
import com.example.domain.PreparedTextFallback
import com.example.domain.TaskChannel
import com.example.domain.TaskStatus
import com.example.domain.TimerState
import com.example.domain.WakeWordState
import com.example.ui.components.LycusMiniMark
import com.example.ui.components.LycusSixLineMark
import com.example.ui.components.TaskDetailsSheet
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyberViolet
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.InstrumentCyan
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceLayer
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

@Composable
fun AssistantHomeScreen(
    assistantState: AssistantState,
    visualState: LycusVisualState,
    wakeWordState: WakeWordState,
    networkStatus: NetworkStatus,
    amplitude: Float,
    liveTranscript: String,
    assistantReply: String,
    lastUsedCloudAi: Boolean,
    lastSteps: List<ActionStepLog>,
    activeTask: ActiveTaskSnapshot?,
    lastError: LycusError?,
    lastFailedDraft: String?,
    preparedTextFallback: PreparedTextFallback?,
    disambiguationContacts: List<ContactMatch>,
    musicStatus: MusicStatus,
    batteryStatus: BatteryStatus,
    isTorchOn: Boolean,
    micManuallyDisabled: Boolean,
    timerState: TimerState,
    settings: LycusSettings,
    hasMicPermission: Boolean,
    pendingConfirmation: PendingConfirmation?,
    activationState: DeviceActivationState = DeviceActivationState.UNLOCKED_VISIBLE,
    pendingUnlockPrompt: String? = null,
    onRequestUnlock: () -> Unit = {},
    onDismissUnlock: () -> Unit = {},
    onMicPress: () -> Unit,
    onToggleMicDisabled: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onSubmitTextCommand: (String) -> Unit,
    onCancelActiveTask: () -> Unit,
    onRetryLastFailed: () -> Unit,
    onCopyPreparedText: (String) -> Unit,
    onSharePreparedText: (String, String) -> Unit,
    onDismissPreparedFallback: () -> Unit,
    onSelectDisambiguatedContact: (ContactMatch) -> Unit,
    onDismissDisambiguation: () -> Unit,
    onMediaAction: (String) -> Unit,
    onToggleFlashlight: () -> Unit,
    onToggleTimerPause: () -> Unit,
    onCancelTimer: () -> Unit,
    onConfirmPending: () -> Unit,
    onDismissPending: () -> Unit,
    modifier: Modifier = Modifier
) {
    var textCommand by remember { mutableStateOf("") }
    var channelPanelExpanded by remember { mutableStateOf(false) }
    var showTaskDetails by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    // Preserve draft if a send failed and input is empty
    LaunchedEffect(lastFailedDraft) {
        if (!lastFailedDraft.isNullOrBlank() && textCommand.isBlank()) {
            textCommand = lastFailedDraft
        }
    }

    val defaultChannels = remember { TaskChannel.entries.map { ChannelState(it) } }
    val visibleChannels = activeTask?.channels ?: defaultChannels

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF070C1A),
                        VoidBlack,
                        Color(0xFF050814)
                    )
                )
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Technical instrument top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LycusMiniMark(size = 28.dp)
                    Column {
                        Text(
                            text = "LYCUS",
                            style = MaterialTheme.typography.titleLarge.copy(
                                letterSpacing = 4.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = TextPrimary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = when {
                                    !networkStatus.isInternetUsable -> Icons.Filled.WifiOff
                                    lastUsedCloudAi && !settings.localOnlyMode -> Icons.Filled.Cloud
                                    else -> Icons.Filled.Security
                                },
                                contentDescription = null,
                                tint = when {
                                    !networkStatus.isInternetUsable -> AmberGlow
                                    lastUsedCloudAi && !settings.localOnlyMode -> InstrumentCyan
                                    else -> EmeraldPulse
                                },
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = when {
                                    settings.localOnlyMode -> "YEREL MOD"
                                    !networkStatus.isInternetUsable -> "ÇEVRİMDIŞI"
                                    lastUsedCloudAi -> "GEMINI AI"
                                    else -> networkStatus.transportLabelTr.uppercase()
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = SurfaceElevated,
                        border = BorderStroke(1.dp, SubtleBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (batteryStatus.isCharging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd,
                                contentDescription = "Pil durumu",
                                tint = if (batteryStatus.percent <= 20) CoralAlert else EmeraldPulse,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "%${batteryStatus.percent}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary
                            )
                        }
                    }

                    FilledTonalIconButton(
                        onClick = onToggleFlashlight,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = if (isTorchOn) AmberGlow.copy(alpha = 0.22f) else SurfaceElevated,
                            contentColor = if (isTorchOn) AmberGlow else TextSecondary
                        ),
                        modifier = Modifier.testTag("home_flashlight_button")
                    ) {
                        Icon(
                            imageVector = if (isTorchOn) Icons.Filled.FlashlightOn else Icons.Filled.FlashlightOff,
                            contentDescription = if (isTorchOn) "El fenerini kapat" else "El fenerini aç",
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    FilledTonalIconButton(
                        onClick = onToggleMicDisabled,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = if (micManuallyDisabled) CoralAlert.copy(alpha = 0.20f) else SurfaceElevated,
                            contentColor = if (micManuallyDisabled) CoralAlert else InstrumentCyan
                        ),
                        modifier = Modifier.testTag("home_mic_kill_switch")
                    ) {
                        Icon(
                            imageVector = if (micManuallyDisabled) Icons.Filled.MicOff else Icons.Filled.Mic,
                            contentDescription = if (micManuallyDisabled) "Mikrofonu etkinleştir" else "Mikrofonu devre dışı bırak",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Live Timer Banner if running
            AnimatedVisibility(visible = timerState.isRunning) {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceElevated,
                    border = BorderStroke(1.dp, InstrumentCyan.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Timer, contentDescription = null, tint = InstrumentCyan, modifier = Modifier.size(18.dp))
                                Text(timerState.label, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            }
                            Text(formatSeconds(timerState.remainingSeconds), style = MaterialTheme.typography.titleLarge, color = InstrumentCyan)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        val progress = if (timerState.totalSeconds > 0) {
                            timerState.remainingSeconds.toFloat() / timerState.totalSeconds.toFloat()
                        } else 0f
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)),
                            color = InstrumentCyan,
                            trackColor = SubtleBorder
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = onToggleTimerPause) { Text(if (timerState.isPaused) "Devam Et" else "Duraklat") }
                            TextButton(onClick = onCancelTimer) { Text("İptal", color = CoralAlert) }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Central 6-line animated Lycus technical emblem
            Box(
                modifier = Modifier.clickable(onClick = {
                    if (!hasMicPermission && !micManuallyDisabled) onRequestMicPermission() else onMicPress()
                }),
                contentAlignment = Alignment.Center
            ) {
                LycusSixLineMark(
                    visualState = visualState,
                    channels = visibleChannels,
                    amplitude = amplitude,
                    reducedMotion = settings.reducedMotion,
                    size = 218.dp
                )
            }

            // Optional wake-word / lock-state caption (Section 39.5)
            val isLockedState = activationState == DeviceActivationState.LOCKED_SCREEN_ON ||
                activationState == DeviceActivationState.LOCKED_SCREEN_OFF ||
                activationState == DeviceActivationState.AUTHENTICATION_REQUIRED
            if (isLockedState || wakeWordState != WakeWordState.DISABLED) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isLockedState) AmberGlow.copy(alpha = 0.14f) else SurfaceElevated,
                    border = BorderStroke(
                        1.dp,
                        if (isLockedState) AmberGlow.copy(alpha = 0.45f) else SubtleBorder
                    ),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (isLockedState) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = AmberGlow, modifier = Modifier.size(12.dp))
                        }
                        Text(
                            text = if (isLockedState) activationState.labelTr else wakeWordState.labelTr,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isLockedState) AmberGlow else TextSecondary
                        )
                    }
                }
            }

            // Lock-screen unlock-required prompt (never exposes private contents while locked!)
            AnimatedVisibility(visible = pendingUnlockPrompt != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = AmberGlow.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, AmberGlow.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Bu işlem için telefonun kilidini açman gerekiyor.",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "Gizlilik için kilitliyken özel veriler ekranda gösterilmez.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onRequestUnlock,
                                colors = ButtonDefaults.buttonColors(containerColor = AmberGlow, contentColor = VoidBlack),
                                modifier = Modifier.testTag("unlock_to_continue_button")
                            ) {
                                Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Kilidi Aç")
                            }
                            TextButton(onClick = onDismissUnlock) {
                                Text("İptal", color = TextSecondary)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Transcript & Response Card (with Retry + Prepared Text Fallback actions)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = SurfaceLayer.copy(alpha = 0.94f),
                border = BorderStroke(
                    1.dp,
                    if (lastError != null) CoralAlert.copy(alpha = 0.55f) else SubtleBorder
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (liveTranscript.isNotBlank()) {
                        Text(
                            text = "“$liveTranscript”",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InstrumentCyan,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = assistantReply,
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextPrimary
                    )

                    if (lastError != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(CoralAlert.copy(alpha = 0.10f))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${lastError.category.labelTr} • ${lastError.technicalCode}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CoralAlert
                            )
                            lastError.recoveryHintTr?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                            if (!lastFailedDraft.isNullOrBlank()) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = onRetryLastFailed,
                                        border = BorderStroke(1.dp, CoralAlert.copy(alpha = 0.6f)),
                                        modifier = Modifier.testTag("retry_failed_command_button")
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, tint = CoralAlert, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Tekrar Dene", color = CoralAlert)
                                    }
                                }
                            }
                        }
                    }

                    if (preparedTextFallback != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(SurfaceElevated)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${preparedTextFallback.targetAppName} • Metin Hazır",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InstrumentCyan
                                )
                                TextButton(onClick = onDismissPreparedFallback) {
                                    Text("Kapat", color = TextSecondary)
                                }
                            }
                            Text(
                                text = preparedTextFallback.text,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = preparedTextFallback.reason,
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberGlow
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onCopyPreparedText(preparedTextFallback.text) },
                                    colors = ButtonDefaults.buttonColors(containerColor = InstrumentCyan, contentColor = VoidBlack),
                                    modifier = Modifier.testTag("fallback_copy_button")
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Kopyala")
                                }
                                OutlinedButton(
                                    onClick = { onSharePreparedText(preparedTextFallback.targetAppName, preparedTextFallback.text) },
                                    modifier = Modifier.testTag("fallback_share_button")
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Paylaş", color = ElectricBlue)
                                }
                            }
                        }
                    }

                    if (lastSteps.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            lastSteps.forEach { step ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (step.success) EmeraldPulse.copy(alpha = 0.14f) else CoralAlert.copy(alpha = 0.14f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (step.success) EmeraldPulse.copy(alpha = 0.35f) else CoralAlert.copy(alpha = 0.35f)
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (step.success) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                                            contentDescription = null,
                                            tint = if (step.success) EmeraldPulse else CoralAlert,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(step.title, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Expandable 6-Channel Task Panel
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = SurfaceLayer,
                border = BorderStroke(1.dp, SubtleBorder)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { channelPanelExpanded = !channelPanelExpanded }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "6 Kanallı Görev Akışı",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary
                            )
                            Text(
                                text = activeTask?.let { "${it.intentCategory.labelTr} • ${it.overallStatus.labelTr}" }
                                    ?: "Tüm kanallar beklemede",
                                style = MaterialTheme.typography.labelSmall,
                                color = InstrumentCyan
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (activeTask != null) {
                                if (activeTask.overallStatus == TaskStatus.RUNNING || activeTask.overallStatus == TaskStatus.VALIDATING) {
                                    TextButton(
                                        onClick = onCancelActiveTask,
                                        modifier = Modifier.testTag("home_cancel_task_button")
                                    ) {
                                        Text("İptal", color = CoralAlert)
                                    }
                                }
                                TextButton(
                                    onClick = { showTaskDetails = true },
                                    modifier = Modifier.testTag("home_open_task_details")
                                ) {
                                    Text("Detay", color = ElectricBlue)
                                }
                            }
                            Icon(
                                imageVector = if (channelPanelExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (channelPanelExpanded) "Paneli daralt" else "Paneli genişlet",
                                tint = TextSecondary
                            )
                        }
                    }

                    AnimatedVisibility(visible = channelPanelExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp)
                                .padding(bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            visibleChannels.forEach { ch ->
                                val c = when (ch.status) {
                                    TaskStatus.COMPLETED -> EmeraldPulse
                                    TaskStatus.RUNNING, TaskStatus.VALIDATING, TaskStatus.VERIFYING -> InstrumentCyan
                                    TaskStatus.AWAITING_CONFIRMATION, TaskStatus.AWAITING_PERMISSION -> AmberGlow
                                    TaskStatus.FAILED -> CoralAlert
                                    else -> MutedSlate
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(c))
                                    Text(
                                        text = "${ch.channel.index + 1}. ${ch.channel.titleTr}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = ch.detail,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Permission hint banner
            if (!hasMicPermission && !micManuallyDisabled) {
                Surface(
                    onClick = onRequestMicPermission,
                    modifier = Modifier.fillMaxWidth().testTag("grant_mic_permission_banner"),
                    shape = RoundedCornerShape(16.dp),
                    color = CyberViolet.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, CyberViolet.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Filled.Mic, contentDescription = null, tint = InstrumentCyan)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Mikrofon İzni Gerekli", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("Sesli komutlar için dokunarak izin verin veya aşağıya yazın.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            // Primary Microphone Control
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Surface(
                    onClick = {
                        if (!hasMicPermission && !micManuallyDisabled) onRequestMicPermission() else onMicPress()
                    },
                    shape = CircleShape,
                    color = Color.Transparent,
                    shadowElevation = 12.dp,
                    modifier = Modifier.size(72.dp).testTag("main_mic_button")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    colors = when {
                                        micManuallyDisabled -> listOf(Color(0xFF334155), Color(0xFF1E293B))
                                        assistantState == AssistantState.LISTENING -> listOf(CoralAlert, CyberViolet)
                                        assistantState == AssistantState.SPEAKING -> listOf(CyberViolet, InstrumentCyan)
                                        else -> listOf(InstrumentCyan, ElectricBlue)
                                    }
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when {
                                micManuallyDisabled -> Icons.Filled.MicOff
                                assistantState == AssistantState.LISTENING -> Icons.Filled.Stop
                                assistantState == AssistantState.SPEAKING -> Icons.Filled.Close
                                else -> Icons.Filled.Mic
                            },
                            contentDescription = when {
                                micManuallyDisabled -> "Mikrofon kapalı"
                                assistantState == AssistantState.LISTENING -> "Dinlemeyi durdur"
                                assistantState == AssistantState.SPEAKING -> "Konuşmayı kes"
                                else -> "Sesli komut başlat"
                            },
                            tint = if (micManuallyDisabled) TextSecondary else VoidBlack,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (micManuallyDisabled) "Mikrofon devre dışı" else "Konuşmak için dokunun • “${settings.wakeWordPhrase}”",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Text command input bar (preserves draft if failed!)
            OutlinedTextField(
                value = textCommand,
                onValueChange = { textCommand = it },
                placeholder = {
                    Text(
                        text = "Komut veya mesaj yazın...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = InstrumentCyan,
                    unfocusedBorderColor = SubtleBorder,
                    focusedContainerColor = SurfaceLayer,
                    unfocusedContainerColor = SurfaceLayer,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                trailingIcon = {
                    IconButton(
                        onClick = {
                            if (textCommand.isNotBlank()) {
                                onSubmitTextCommand(textCommand)
                                textCommand = ""
                            }
                        },
                        modifier = Modifier.testTag("send_text_command_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Komutu gönder",
                            tint = if (textCommand.isNotBlank()) InstrumentCyan else TextSecondary
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = {
                    if (textCommand.isNotBlank()) {
                        onSubmitTextCommand(textCommand)
                        textCommand = ""
                    }
                }),
                modifier = Modifier.fillMaxWidth().testTag("text_command_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Quick Turkish command chips
            val quickChips = listOf(
                "Günaydın",
                "Müziği durdur",
                "Feneri aç",
                "Pil kaç?",
                "YouTube'da lofi müzik ara",
                "Gemini'yi aç ve şu metni yaz: Bana modern bir uygulama tasarla.",
                "25×4 kaç eder?"
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickChips.forEach { chip ->
                    Surface(
                        onClick = { onSubmitTextCommand(chip) },
                        shape = RoundedCornerShape(50),
                        color = SurfaceElevated,
                        border = BorderStroke(1.dp, SubtleBorder),
                        modifier = Modifier.testTag("quick_chip_${chip.hashCode()}")
                    ) {
                        Text(
                            text = if (chip.length > 26) "Gemini'ye metin hazırla" else chip,
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Music & Media Quick Deck
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = SurfaceLayer,
                border = BorderStroke(1.dp, SubtleBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = when {
                                    musicStatus.isBluetoothConnected -> Icons.Filled.BluetoothAudio
                                    musicStatus.isHeadsetConnected -> Icons.Filled.Headphones
                                    else -> Icons.Filled.MusicNote
                                },
                                contentDescription = null,
                                tint = if (musicStatus.isMusicActive) EmeraldPulse else InstrumentCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = if (musicStatus.isMusicActive) "Müzik Çalıyor" else "Müzik Kontrolü",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "${musicStatus.outputRoute} • Ses %${musicStatus.volumePercent}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }

                        TextButton(
                            onClick = { onSubmitTextCommand("Spotify'ı aç") },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("Spotify", color = EmeraldPulse)
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { onMediaAction("vol_down") }, modifier = Modifier.testTag("media_vol_down")) {
                            Icon(Icons.AutoMirrored.Filled.VolumeDown, contentDescription = "Sesi azalt", tint = TextSecondary)
                        }
                        IconButton(onClick = { onMediaAction("prev") }, modifier = Modifier.testTag("media_prev")) {
                            Icon(Icons.Filled.SkipPrevious, contentDescription = "Önceki şarkı", tint = TextPrimary)
                        }
                        Surface(
                            onClick = { onMediaAction(if (musicStatus.isMusicActive) "pause" else "play") },
                            shape = CircleShape,
                            color = InstrumentCyan.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, InstrumentCyan.copy(alpha = 0.55f)),
                            modifier = Modifier.size(48.dp).testTag("media_play_pause")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (musicStatus.isMusicActive) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (musicStatus.isMusicActive) "Duraklat" else "Oynat",
                                    tint = InstrumentCyan
                                )
                            }
                        }
                        IconButton(onClick = { onMediaAction("next") }, modifier = Modifier.testTag("media_next")) {
                            Icon(Icons.Filled.SkipNext, contentDescription = "Sonraki şarkı", tint = TextPrimary)
                        }
                        IconButton(onClick = { onMediaAction("vol_up") }, modifier = Modifier.testTag("media_vol_up")) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Sesi artır", tint = TextSecondary)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    if (showTaskDetails && activeTask != null) {
        TaskDetailsSheet(
            task = activeTask,
            onDismiss = { showTaskDetails = false },
            onCancelTask = {
                onCancelActiveTask()
                showTaskDetails = false
            }
        )
    }

    // Contact Disambiguation Dialog for SMS
    if (disambiguationContacts.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = onDismissDisambiguation,
            containerColor = SurfaceElevated,
            title = { Text("Hangi Kişiyi Kastettiniz?", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Birden fazla eşleşme bulundu. Seçiminizle yalnızca SMS taslağı açılır:", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    disambiguationContacts.forEach { contact ->
                        Surface(
                            onClick = { onSelectDisambiguatedContact(contact) },
                            shape = RoundedCornerShape(12.dp),
                            color = SurfaceLayer,
                            border = BorderStroke(1.dp, SubtleBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(contact.displayName, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                Text(contact.phoneNumber, style = MaterialTheme.typography.labelSmall, color = InstrumentCyan)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = onDismissDisambiguation) {
                    Text("İptal", color = TextSecondary)
                }
            }
        )
    }

    // Sensitive Action Confirmation Dialog
    if (pendingConfirmation != null) {
        AlertDialog(
            onDismissRequest = onDismissPending,
            containerColor = SurfaceElevated,
            title = { Text(pendingConfirmation.title, color = TextPrimary) },
            text = { Text(pendingConfirmation.description, color = TextSecondary) },
            confirmButton = {
                Button(
                    onClick = onConfirmPending,
                    colors = ButtonDefaults.buttonColors(containerColor = InstrumentCyan, contentColor = VoidBlack),
                    modifier = Modifier.testTag("confirm_sensitive_action")
                ) {
                    Text(pendingConfirmation.confirmLabel)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissPending) {
                    Text("İptal", color = TextSecondary)
                }
            }
        )
    }
}

private fun formatSeconds(totalSeconds: Int): String {
    val m = totalSeconds / 60
    val s = totalSeconds % 60
    return String.format("%02d:%02d", m, s)
}
