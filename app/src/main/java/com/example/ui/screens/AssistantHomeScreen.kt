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
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.example.domain.ActionStepLog
import com.example.domain.AssistantState
import com.example.domain.BatteryStatus
import com.example.domain.LycusSettings
import com.example.domain.MusicStatus
import com.example.domain.PendingConfirmation
import com.example.domain.TimerState
import com.example.ui.components.LycusOrb
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyberViolet
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.RoyalPurple
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceLayer
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AssistantHomeScreen(
    assistantState: AssistantState,
    amplitude: Float,
    liveTranscript: String,
    assistantReply: String,
    lastUsedCloudAi: Boolean,
    lastSteps: List<ActionStepLog>,
    musicStatus: MusicStatus,
    batteryStatus: BatteryStatus,
    isTorchOn: Boolean,
    micManuallyDisabled: Boolean,
    timerState: TimerState,
    settings: LycusSettings,
    hasMicPermission: Boolean,
    pendingConfirmation: PendingConfirmation?,
    onMicPress: () -> Unit,
    onToggleMicDisabled: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onSubmitTextCommand: (String) -> Unit,
    onMediaAction: (String) -> Unit,
    onToggleFlashlight: () -> Unit,
    onToggleTimerPause: () -> Unit,
    onCancelTimer: () -> Unit,
    onConfirmPending: () -> Unit,
    onDismissPending: () -> Unit,
    modifier: Modifier = Modifier
) {
    var textCommand by remember { mutableStateOf("") }
    val scrollState = rememberScrollState()

    val stateLabel = when (assistantState) {
        AssistantState.IDLE -> "HAZIR"
        AssistantState.LISTENING -> "DİNLİYOR..."
        AssistantState.PROCESSING -> "İŞLENİYOR..."
        AssistantState.SPEAKING -> "KONUŞUYOR"
        AssistantState.COMPLETED -> "TAMAMLANDI"
        AssistantState.ERROR -> "DİKKAT"
        AssistantState.MIC_DISABLED -> "MİKROFON KAPALI"
    }

    val stateAccent = when (assistantState) {
        AssistantState.IDLE -> ElectricBlue
        AssistantState.LISTENING -> Color(0xFF7DD3FC)
        AssistantState.PROCESSING -> CyberViolet
        AssistantState.SPEAKING -> Color(0xFF6366F1)
        AssistantState.COMPLETED -> EmeraldPulse
        AssistantState.ERROR -> CoralAlert
        AssistantState.MIC_DISABLED -> TextSecondary
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0A0F28),
                        Color(0xFF050714),
                        Color(0xFF090617)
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
            // Top bar with LYCUS brand, AI mode pill, battery, and mic privacy toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "LYCUS",
                        style = MaterialTheme.typography.headlineMedium.copy(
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
                            imageVector = if (lastUsedCloudAi && !settings.localOnlyMode) Icons.Filled.Cloud else Icons.Filled.Security,
                            contentDescription = null,
                            tint = if (lastUsedCloudAi && !settings.localOnlyMode) CyberViolet else EmeraldPulse,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (settings.localOnlyMode) "YALNIZCA YEREL" else if (lastUsedCloudAi) "GEMINI BULUT AI" else "ÇEVRİMDIŞI HAZIR",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Battery chip
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = SurfaceElevated,
                        border = BorderStroke(1.dp, SubtleBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (batteryStatus.isCharging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd,
                                contentDescription = "Pil durumu",
                                tint = if (batteryStatus.percent <= 20) CoralAlert else EmeraldPulse,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "%${batteryStatus.percent}",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary
                            )
                        }
                    }

                    // Instant Flashlight toggle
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

                    // Instant Microphone kill-switch
                    FilledTonalIconButton(
                        onClick = onToggleMicDisabled,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = if (micManuallyDisabled) CoralAlert.copy(alpha = 0.20f) else SurfaceElevated,
                            contentColor = if (micManuallyDisabled) CoralAlert else ElectricBlue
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = SurfaceElevated,
                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.5f))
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
                                Icon(Icons.Filled.Timer, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(18.dp))
                                Text(
                                    text = timerState.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                            }
                            Text(
                                text = formatSeconds(timerState.remainingSeconds),
                                style = MaterialTheme.typography.titleLarge.copy(color = ElectricBlue)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        val progress = if (timerState.totalSeconds > 0) {
                            timerState.remainingSeconds.toFloat() / timerState.totalSeconds.toFloat()
                        } else 0f
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(50)),
                            color = ElectricBlue,
                            trackColor = SubtleBorder
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = onToggleTimerPause) {
                                Text(if (timerState.isPaused) "Devam Et" else "Duraklat")
                            }
                            TextButton(onClick = onCancelTimer) {
                                Text("İptal", color = CoralAlert)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Animated status pill
            Surface(
                shape = RoundedCornerShape(50),
                color = stateAccent.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, stateAccent.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(stateAccent)
                    )
                    Text(
                        text = stateLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = stateAccent
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Central Hero Orb + Waveform
            Box(
                modifier = Modifier
                    .clickable(onClick = {
                        if (!hasMicPermission && !micManuallyDisabled) onRequestMicPermission() else onMicPress()
                    }),
                contentAlignment = Alignment.Center
            ) {
                LycusOrb(
                    state = assistantState,
                    amplitude = amplitude,
                    showWaveform = settings.waveformEnabled,
                    size = 216.dp
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Transcript & Response Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = SurfaceLayer.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, SubtleBorder)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (liveTranscript.isNotBlank()) {
                        Text(
                            text = "“$liveTranscript”",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ElectricBlue,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = assistantReply,
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextPrimary
                    )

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
                                        Text(
                                            text = step.title,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Primary Push-to-Talk Mic Button + Permission hint
            if (!hasMicPermission && !micManuallyDisabled) {
                Surface(
                    onClick = onRequestMicPermission,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("grant_mic_permission_banner"),
                    shape = RoundedCornerShape(16.dp),
                    color = RoyalPurple.copy(alpha = 0.28f),
                    border = BorderStroke(1.dp, CyberViolet.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Filled.Mic, contentDescription = null, tint = ElectricBlue)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Mikrofon İzni Gerekli", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("Sesli komutlar için buraya dokunarak izin verin veya aşağıya yazın.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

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
                    modifier = Modifier
                        .size(74.dp)
                        .testTag("main_mic_button")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    colors = when {
                                        micManuallyDisabled -> listOf(Color(0xFF334155), Color(0xFF1E293B))
                                        assistantState == AssistantState.LISTENING -> listOf(CoralAlert, RoyalPurple)
                                        assistantState == AssistantState.SPEAKING -> listOf(CyberViolet, ElectricBlue)
                                        else -> listOf(ElectricBlue, RoyalPurple)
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
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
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

            Spacer(modifier = Modifier.height(14.dp))

            // Text command fallback input bar
            OutlinedTextField(
                value = textCommand,
                onValueChange = { textCommand = it },
                placeholder = {
                    Text(
                        text = "Yazarak komut ver (ör. müziği durdur ve feneri aç)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricBlue,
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
                            tint = if (textCommand.isNotBlank()) ElectricBlue else TextSecondary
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
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("text_command_input")
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Quick Turkish command chips
            val quickChips = listOf(
                "Günaydın",
                "Müziği durdur",
                "Feneri aç",
                "Pil kaç?",
                "Saat kaç?",
                "Ders çalışma modu",
                "25×4 kaç eder?"
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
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
                            text = chip,
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Music & Media Quick Deck
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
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
                                tint = if (musicStatus.isMusicActive) EmeraldPulse else ElectricBlue,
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
                        IconButton(
                            onClick = { onMediaAction("vol_down") },
                            modifier = Modifier.testTag("media_vol_down")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.VolumeDown, contentDescription = "Sesi azalt", tint = TextSecondary)
                        }
                        IconButton(
                            onClick = { onMediaAction("prev") },
                            modifier = Modifier.testTag("media_prev")
                        ) {
                            Icon(Icons.Filled.SkipPrevious, contentDescription = "Önceki şarkı", tint = TextPrimary)
                        }
                        Surface(
                            onClick = { onMediaAction(if (musicStatus.isMusicActive) "pause" else "play") },
                            shape = CircleShape,
                            color = ElectricBlue.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("media_play_pause")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (musicStatus.isMusicActive) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (musicStatus.isMusicActive) "Duraklat" else "Oynat",
                                    tint = ElectricBlue
                                )
                            }
                        }
                        IconButton(
                            onClick = { onMediaAction("next") },
                            modifier = Modifier.testTag("media_next")
                        ) {
                            Icon(Icons.Filled.SkipNext, contentDescription = "Sonraki şarkı", tint = TextPrimary)
                        }
                        IconButton(
                            onClick = { onMediaAction("vol_up") },
                            modifier = Modifier.testTag("media_vol_up")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Sesi artır", tint = TextSecondary)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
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
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color(0xFF050714)),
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
