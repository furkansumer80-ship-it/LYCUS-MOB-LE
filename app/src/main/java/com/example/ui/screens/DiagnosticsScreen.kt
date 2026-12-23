package com.example.ui.screens

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WifiFind
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.DiagnosticEvent
import com.example.core.LogSeverity
import com.example.core.NetworkStatus
import com.example.domain.ConnectionTestResult
import com.example.domain.ConnectionTestStatus
import com.example.domain.VoiceEngineState
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.InstrumentCyan
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.SurfaceLayer
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DiagnosticsScreen(
    appVersion: String,
    networkStatus: NetworkStatus,
    voiceEngineState: VoiceEngineState,
    speechAvailable: Boolean,
    ttsReady: Boolean,
    connectionTest: ConnectionTestResult,
    events: List<DiagnosticEvent>,
    onTestAiConnection: () -> Unit,
    onExportReport: () -> Unit,
    onClearLogs: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(VoidBlack)
            .padding(horizontal = 16.dp)
            .testTag("diagnostics_screen")
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("diagnostics_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri", tint = TextPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Tanılama", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                Text("Anonim sistem ve bağlantı günlükleri", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            IconButton(onClick = onExportReport, modifier = Modifier.testTag("diagnostics_export_button")) {
                Icon(Icons.Filled.Share, contentDescription = "Raporu Paylaş", tint = InstrumentCyan)
            }
            IconButton(onClick = onClearLogs, modifier = Modifier.testTag("diagnostics_clear_button")) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = "Günlükleri Temizle", tint = CoralAlert)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SurfaceLayer)
                        .border(1.dp, SubtleBorder, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Sistem Özeti", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    DiagRow("Uygulama Sürümü", appVersion, InstrumentCyan)
                    DiagRow("Android", "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})", TextPrimary)
                    DiagRow("Cihaz", "${Build.MANUFACTURER} ${Build.MODEL}", TextPrimary)
                    DiagRow(
                        "Ağ Doğrulaması",
                        networkStatus.transportLabelTr,
                        if (networkStatus.isInternetUsable) EmeraldPulse else AmberGlow
                    )
                    DiagRow(
                        "Konuşma Tanıma Servisi",
                        if (speechAvailable) voiceEngineState.labelTr else "Kullanılamıyor",
                        if (speechAvailable) EmeraldPulse else CoralAlert
                    )
                    DiagRow(
                        "TTS (Sesli Okuma)",
                        if (ttsReady) "Hazır" else "Başlatılıyor / Yok",
                        if (ttsReady) EmeraldPulse else AmberGlow
                    )
                }
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SurfaceLayer)
                        .border(1.dp, SubtleBorder, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Yapay Zekâ Bağlantı Testi", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text(
                        connectionTest.messageTr,
                        style = MaterialTheme.typography.bodySmall,
                        color = when (connectionTest.status) {
                            ConnectionTestStatus.SUCCESS -> EmeraldPulse
                            ConnectionTestStatus.FAILED -> CoralAlert
                            else -> TextSecondary
                        }
                    )
                    connectionTest.error?.recoveryHintTr?.let { hint ->
                        Text(hint, style = MaterialTheme.typography.labelSmall, color = AmberGlow)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onTestAiConnection,
                            enabled = connectionTest.status != ConnectionTestStatus.TESTING,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = VoidBlack),
                            modifier = Modifier.testTag("diag_test_ai_button")
                        ) {
                            if (connectionTest.status == ConnectionTestStatus.TESTING) {
                                CircularProgressIndicator(color = VoidBlack, strokeWidth = 2.dp, modifier = Modifier.padding(end = 6.dp).height(16.dp).width(16.dp))
                            } else {
                                Icon(Icons.Filled.WifiFind, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text("Bağlantıyı Test Et")
                        }
                        OutlinedButton(
                            onClick = onExportReport,
                            modifier = Modifier.testTag("diag_export_btn_inline")
                        ) {
                            Text("Raporu Dışa Aktar", color = InstrumentCyan)
                        }
                    }
                }
            }

            item {
                Text(
                    "Anonim Hata & Olay Günlüğü (${events.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    modifier = Modifier.padding(top = 6.dp)
                )
                Text(
                    "API anahtarları, ses kayıtları ve özel mesaj içerikleri kaydedilmez.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }

            if (events.isEmpty()) {
                item {
                    Text(
                        "Henüz kayıtlı olay yok.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }
            } else {
                items(events, key = { it.id }) { ev ->
                    val sevColor = when (ev.severity) {
                        LogSeverity.ERROR -> CoralAlert
                        LogSeverity.WARN -> AmberGlow
                        LogSeverity.INFO -> ElectricBlue
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(SurfaceLayer)
                            .border(1.dp, SubtleBorder, RoundedCornerShape(12.dp))
                            .padding(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "${ev.category}${ev.code?.let { " • $it" } ?: ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = sevColor
                            )
                            Text(
                                "${timeFmt.format(Date(ev.timestampMs))} • ${ev.correlationId}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(ev.summary, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun DiagRow(label: String, value: String, valueColor: androidx.compose.ui.graphics.Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.labelSmall, color = valueColor)
    }
}
