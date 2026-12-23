package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.platform.integration.AppIntegrationRuntimeStatus
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.InstrumentCyan
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceLayer
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IntegrationsScreen(
    statuses: List<AppIntegrationRuntimeStatus>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(VoidBlack)
            .padding(horizontal = 16.dp)
            .testTag("integrations_screen")
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("integrations_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri", tint = TextPrimary)
            }
            Column {
                Text("Uygulama Entegrasyonları", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                Text("Yetenek matrisi ve dürüst kısıtlama bilgileri", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(statuses, key = { it.entry.id }) { item ->
                val e = item.entry
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SurfaceLayer)
                        .border(1.dp, SubtleBorder, RoundedCornerShape(16.dp))
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(e.displayName, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            if (e.packageName != null) {
                                Text(e.packageName, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (item.isInstalled) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                                contentDescription = if (item.isInstalled) "Hazır" else "Yüklü değil",
                                tint = if (item.isInstalled) EmeraldPulse else AmberGlow
                            )
                            Text(
                                text = if (item.isInstalled) "Hazır" else "Yüklü değil",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (item.isInstalled) EmeraldPulse else AmberGlow
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        e.supportedCapabilities.forEach { cap ->
                            Text(
                                text = cap.labelTr,
                                style = MaterialTheme.typography.labelSmall,
                                color = InstrumentCyan,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(SurfaceElevated)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (e.directTextInsertionSupported) {
                            "Resmî metin / taslak aktarımını destekler."
                        } else {
                            "Doğrudan metin girişi desteklenmez (panoya kopyalama/paylaşım kullanılır)."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (e.directTextInsertionSupported) EmeraldPulse else AmberGlow
                    )

                    if (!e.unsupportedNoteTr.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(e.unsupportedNoteTr, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    if (!e.fallbackNoteTr.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Yedek akış: ${e.fallbackNoteTr}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }
}
