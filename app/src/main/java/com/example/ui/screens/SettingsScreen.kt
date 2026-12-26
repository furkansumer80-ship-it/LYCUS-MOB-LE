package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.ConversationMode
import com.example.domain.DeviceActivationState
import com.example.domain.ListeningMode
import com.example.domain.LycusSettings
import com.example.platform.PermissionItemStatus
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyberViolet
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.InstrumentCyan
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceLayer
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack
import com.example.voice.VoiceOption

@Composable
fun SettingsScreen(
    settings: LycusSettings,
    availableVoices: List<VoiceOption>,
    permissionStatuses: List<PermissionItemStatus>,
    isWakeServiceRunning: Boolean,
    activationState: DeviceActivationState = DeviceActivationState.UNLOCKED_VISIBLE,
    isDefaultAssistant: Boolean = false,
    wakeServiceStatus: String = "Beklemede",
    onUpdateSettings: ((LycusSettings) -> LycusSettings) -> Unit,
    onStartWakeService: () -> Unit,
    onStopWakeService: () -> Unit,
    onRequestDefaultAssistant: () -> Unit = {},
    onRequestPermission: (String) -> Unit,
    onOpenSpecialPermission: (String) -> Unit,
    onOpenIntegrations: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onResetSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(VoidBlack)
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "Ayarlar & Gizlilik",
                    style = MaterialTheme.typography.headlineLarge,
                    color = TextPrimary,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }

            // Quick links to Phase 2 Integrations & Diagnostics screens
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = onOpenIntegrations,
                        shape = RoundedCornerShape(16.dp),
                        color = SurfaceLayer,
                        border = BorderStroke(1.dp, SubtleBorder),
                        modifier = Modifier.weight(1f).testTag("open_integrations_button")
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Entegrasyonlar", style = MaterialTheme.typography.titleSmall, color = ElectricBlue)
                            Text("Uygulama yetenek matrisi", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }
                    Surface(
                        onClick = onOpenDiagnostics,
                        shape = RoundedCornerShape(16.dp),
                        color = SurfaceLayer,
                        border = BorderStroke(1.dp, SubtleBorder),
                        modifier = Modifier.weight(1f).testTag("open_diagnostics_button")
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Tanılama & Test", style = MaterialTheme.typography.titleSmall, color = ElectricBlue)
                            Text("AI testi ve hata günlüğü", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }
                }
            }

            // Voice & Language
            item {
                SettingsCard(title = "Ses & Dil", icon = Icons.Filled.RecordVoiceOver) {
                    Text("Asistan Dili", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = settings.languageCode == "tr-TR",
                            onClick = { onUpdateSettings { it.copy(languageCode = "tr-TR") } },
                            label = { Text("Türkçe (TR)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricBlue.copy(alpha = 0.22f),
                                selectedLabelColor = ElectricBlue
                            )
                        )
                        FilterChip(
                            selected = settings.languageCode == "en-US",
                            onClick = { onUpdateSettings { it.copy(languageCode = "en-US") } },
                            label = { Text("English (EN)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricBlue.copy(alpha = 0.22f),
                                selectedLabelColor = ElectricBlue
                            )
                        )
                    }

                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Konuşma Hızı: ${String.format("%.2fx", settings.speechRate)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary
                    )
                    Slider(
                        value = settings.speechRate,
                        onValueChange = { rate -> onUpdateSettings { it.copy(speechRate = rate) } },
                        valueRange = 0.6f..1.6f,
                        colors = SliderDefaults.colors(thumbColor = ElectricBlue, activeTrackColor = ElectricBlue)
                    )

                    SwitchRow(
                        label = "Sesli yanıtlar",
                        subtitle = "Kapalıyken yanıtlar sesli okunmadan yalnızca ekranda gösterilir",
                        checked = !settings.silentMode,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(silentMode = !c) } }
                    )

                    SwitchRow(
                        label = "Azaltılmış Hareket (Erişilebilirlik)",
                        subtitle = "6 çizgili simge animasyonlarını sadeleştirir",
                        checked = settings.reducedMotion,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(reducedMotion = c) } }
                    )

                    if (availableVoices.isNotEmpty()) {
                        Text("TTS Ses Seçimi", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            availableVoices.take(4).forEach { voice ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onUpdateSettings { it.copy(selectedVoiceName = voice.name) } }
                                        .padding(vertical = 2.dp)
                                ) {
                                    RadioButton(
                                        selected = settings.selectedVoiceName == voice.name,
                                        onClick = { onUpdateSettings { it.copy(selectedVoiceName = voice.name) } },
                                        colors = RadioButtonDefaults.colors(selectedColor = ElectricBlue)
                                    )
                                    Text(voice.label, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                }
                            }
                        }
                    }
                }
            }

            // Wake Word, Hands-Free & Listening Mode (Section 39.6)
            item {
                SettingsCard(title = "Sesle uyandırma", icon = Icons.Filled.Hearing) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SurfaceElevated,
                        border = BorderStroke(1.dp, InstrumentCyan.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Anlık Durum: ${activationState.labelTr}",
                                style = MaterialTheme.typography.labelLarge,
                                color = InstrumentCyan
                            )
                            Text(
                                text = "Ön plan servisi: $wakeServiceStatus",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }

                    SwitchRow(
                        label = "Sesle uyandırma",
                        subtitle = "Ön plan dinleme etkinken uyandırma ifadesini algılayıp “Dinliyorum.” der",
                        checked = settings.wakeWordEnabled,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(wakeWordEnabled = c) } }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Lycus, uyan", "Sistemi başlat", "Hey Lycus").forEach { phrase ->
                            FilterChip(
                                selected = settings.wakeWordPhrase == phrase,
                                onClick = { onUpdateSettings { it.copy(wakeWordPhrase = phrase) } },
                                label = { Text(phrase, maxLines = 1) }
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Text("Konuşma Sürekliliği Modu", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    ConversationMode.entries.forEach { mode ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onUpdateSettings { it.copy(conversationMode = mode) } }
                                .padding(vertical = 2.dp)
                        ) {
                            RadioButton(
                                selected = settings.conversationMode == mode,
                                onClick = { onUpdateSettings { it.copy(conversationMode = mode) } },
                                colors = RadioButtonDefaults.colors(selectedColor = InstrumentCyan)
                            )
                            Column {
                                Text(mode.titleTr, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(mode.subtitleTr, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Text("Dinleme Modu", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    ListeningMode.entries.forEach { mode ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onUpdateSettings { it.copy(listeningMode = mode) } }
                                .padding(vertical = 4.dp)
                        ) {
                            RadioButton(
                                selected = settings.listeningMode == mode,
                                onClick = { onUpdateSettings { it.copy(listeningMode = mode) } },
                                colors = RadioButtonDefaults.colors(selectedColor = ElectricBlue)
                            )
                            Column {
                                Text(mode.titleTr, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(mode.subtitleTr, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onStartWakeService,
                            enabled = !isWakeServiceRunning,
                            colors = ButtonDefaults.buttonColors(containerColor = CyberViolet, contentColor = TextPrimary),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("start_wake_service_button")
                        ) {
                            Text("Ön Plan Başlat")
                        }
                        OutlinedButton(
                            onClick = onStopWakeService,
                            enabled = isWakeServiceRunning,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("stop_wake_service_button")
                        ) {
                            Text("Durdur", color = CoralAlert)
                        }
                    }

                    HonestNoteBanner(
                        "Pil & Mikrofon: Sürekli ön plan dinleme görünür bildirimle mikrofon kullanır ve pil tüketimini artırır. Uygulama 'Durdurmaya zorla' ile kapatılırsa Android dinlemeyi durdurur."
                    )
                }
            }

            // Section 39.6 — Lock-Screen & Default Digital Assistant Controls
            item {
                SettingsCard(title = "Kilit Ekranı & Dijital Asistan", icon = Icons.Filled.Lock) {
                    SwitchRow(
                        label = "Kilit ekranında sesli kullanım",
                        subtitle = "Kapatıldığında kilitli ekranda aktivasyon hemen devre dışı kalır",
                        checked = settings.lockScreenVoiceEnabled,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(lockScreenVoiceEnabled = c) } }
                    )
                    SwitchRow(
                        label = "Ekran kapalıyken uyandırma",
                        subtitle = "Yalnızca cihazın desteklediği sistem asistanı/uyandırma mekanizması aktifken çalışır",
                        checked = settings.screenOffWakeEnabled,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(screenOffWakeEnabled = c) } }
                    )
                    SwitchRow(
                        label = "Kilit ekranında izin verilen işlemler",
                        subtitle = "Saat, pil, fener, müzik kontrolü ve sayaç kilitliyken çalışabilir; mesaj/not/özel uygulamalar her zaman kilit açma ister",
                        checked = settings.lockScreenCommandsEnabled,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(lockScreenCommandsEnabled = c) } }
                    )

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SurfaceElevated,
                        border = BorderStroke(1.dp, SubtleBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (isDefaultAssistant) Icons.Filled.CheckCircle else Icons.Filled.WarningAmber,
                                contentDescription = null,
                                tint = if (isDefaultAssistant) EmeraldPulse else AmberGlow
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Varsayılan dijital asistan", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    text = if (isDefaultAssistant) "Lycus seçili (VoiceInteractionService aktif)" else "Seçili değil — kilit ekranı asistan kısayolu için önerilir",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            OutlinedButton(
                                onClick = onRequestDefaultAssistant,
                                border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.6f)),
                                modifier = Modifier.testTag("select_default_assistant_button")
                            ) {
                                Text(if (isDefaultAssistant) "Ayarlar" else "Seç")
                            }
                        }
                    }

                    HonestNoteBanner(
                        "Önemli Android Sınırı: Ekran tamamen kapalıyken ve uygulama zorla durdurulmuşken donanımsal DSP hotword erişimi yalnızca sistem imzalı asistanlara açıktır. Lycus güvenliği aşmaz, ekran kilidini sessizce açmaz ve ses tanımayı kimlik doğrulama yerine kullanmaz."
                    )
                }
            }

            // Music Control Settings
            item {
                SettingsCard(title = "Müzik & Ses Davranışı", icon = Icons.Filled.MusicNote) {
                    SwitchRow(
                        label = "Konuşurken Müziği Kıs",
                        subtitle = "AudioFocus ile sesli etkileşim sırasında müziği geçici kısar",
                        checked = settings.duckMusicDuringVoice,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(duckMusicDuringVoice = c) } }
                    )
                    SwitchRow(
                        label = "Etkileşim Sonrası Devam Ettir",
                        subtitle = "'Müziği durdur' demediyseniz etkileşim sonunda devam ettirmeye çalışır",
                        checked = settings.autoResumeMusic,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(autoResumeMusic = c) } }
                    )
                }
            }

            // AI & Privacy
            item {
                SettingsCard(title = "Yapay Zekâ & Gizlilik", icon = Icons.Filled.Cloud) {
                    SwitchRow(
                        label = "Yalnızca Yerel (Çevrimdışı) Mod",
                        subtitle = "Hiçbir metin veya komut bulut sunucusuna gönderilmez",
                        checked = settings.localOnlyMode,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(localOnlyMode = c) } }
                    )
                    SwitchRow(
                        label = "Karmaşık Sorular için Gemini AI",
                        subtitle = "Firebase AI Logic (App Check korumalı, API anahtarı gömülü değildir)",
                        checked = settings.cloudAiEnabled && !settings.localOnlyMode,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(cloudAiEnabled = c, localOnlyMode = if (c) false else it.localOnlyMode) } }
                    )
                    SwitchRow(
                        label = "Kilit Ekranı Gizlilik Koruması",
                        subtitle = "Cihaz kilitliyken not, liste ve mesaj bilgilerini sesli okuma",
                        checked = settings.lockScreenPrivacyGuard,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(lockScreenPrivacyGuard = c) } }
                    )
                    SwitchRow(
                        label = "Komut Geçmişini Kaydet",
                        subtitle = "Kapalıyken yeni komutlar cihaz geçmişine yazılmaz",
                        checked = settings.historyStorageEnabled,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(historyStorageEnabled = c) } }
                    )
                    SwitchRow(
                        label = "Anonim Tanılama Günlüğü",
                        subtitle = "API anahtarı veya mesaj içeriği olmadan yalnızca hata kodlarını tutar",
                        checked = settings.diagnosticLoggingEnabled,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(diagnosticLoggingEnabled = c) } }
                    )
                    Text("Varsayılan Hava Durumu Şehri", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Istanbul", "Ankara", "Izmir", "Antalya").forEach { city ->
                            FilterChip(
                                selected = settings.defaultCity == city,
                                onClick = { onUpdateSettings { it.copy(defaultCity = city) } },
                                label = { Text(city) }
                            )
                        }
                    }
                    HonestNoteBanner(
                        "Gizlilik Garantisi: Lycus ham ses kayıtlarını cihazda veya sunucuda saklamaz. Basit telefon komutları (fener, pil, saat, müzik, alarm, hesaplama) tamamen çevrimdışı çalışır."
                    )
                }
            }

            // Permissions Manager
            item {
                SettingsCard(title = "İzin Yönetimi & Pil", icon = Icons.Filled.Security) {
                    permissionStatuses.forEach { perm ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = SurfaceElevated,
                            border = BorderStroke(1.dp, SubtleBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = when {
                                        perm.isGranted -> Icons.Filled.CheckCircle
                                        perm.id == "battery" -> Icons.Filled.BatteryAlert
                                        else -> Icons.Filled.WarningAmber
                                    },
                                    contentDescription = null,
                                    tint = if (perm.isGranted) EmeraldPulse else AmberGlow
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(perm.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text(perm.description, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                }
                                if (!perm.isGranted) {
                                    OutlinedButton(
                                        onClick = {
                                            if (perm.isSpecialSetting) onOpenSpecialPermission(perm.id)
                                            else onRequestPermission(perm.id)
                                        },
                                        border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.6f))
                                    ) {
                                        Text(if (perm.isSpecialSetting) "Aç" else "İzin Ver")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Reset Settings
            item {
                OutlinedButton(
                    onClick = onResetSettings,
                    border = BorderStroke(1.dp, CoralAlert.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reset_settings_button")
                ) {
                    Icon(Icons.Filled.RestartAlt, contentDescription = null, tint = CoralAlert)
                    Spacer(Modifier.size(6.dp))
                    Text("Tüm Ayarları Varsayılana Sıfırla", color = CoralAlert)
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = SurfaceLayer,
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(icon, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            }
            content()
        }
    }
}

@Composable
private fun SwitchRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(label, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = ElectricBlue,
                uncheckedTrackColor = SubtleBorder
            )
        )
    }
}

@Composable
private fun HonestNoteBanner(text: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF141935),
        border = BorderStroke(1.dp, CyberViolet.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(Icons.Filled.Info, contentDescription = null, tint = CyberViolet, modifier = Modifier.size(16.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
    }
}
