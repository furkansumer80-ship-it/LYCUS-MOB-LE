package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.CommandHistoryEntity
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyberViolet
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceLayer
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    history: List<CommandHistoryEntity>,
    onReplayCommand: (String) -> Unit,
    onDeleteItem: (Long) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }

    val filtered = remember(history, query) {
        if (query.isBlank()) history
        else history.filter {
            it.userText.contains(query, ignoreCase = true) ||
                it.assistantResponse.contains(query, ignoreCase = true)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(VoidBlack)
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 640.dp).fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Komut Geçmişi",
                    style = MaterialTheme.typography.headlineLarge,
                    color = TextPrimary
                )
                if (history.isNotEmpty()) {
                    IconButton(
                        onClick = { confirmClear = true },
                        modifier = Modifier.testTag("clear_history_button")
                    ) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = "Geçmişi temizle", tint = CoralAlert)
                    }
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Geçmişte ara...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = TextSecondary) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricBlue,
                    unfocusedBorderColor = SubtleBorder,
                    focusedContainerColor = SurfaceLayer,
                    unfocusedContainerColor = SurfaceLayer
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("history_search_input")
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (filtered.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 64.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.History, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(48.dp))
                    Text("Henüz komut kaydı yok", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text("Ham ses kayıtları gizliliğiniz için hiçbir zaman saklanmaz.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        HistoryCard(item = item, onReplay = { onReplayCommand(item.userText) })
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = SurfaceElevated,
            title = { Text("Geçmişi Temizle", color = TextPrimary) },
            text = { Text("Tüm komut geçmişi cihazınızdan kalıcı olarak silinecek.", color = TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        onClearAll()
                        confirmClear = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralAlert, contentColor = VoidBlack)
                ) {
                    Text("Temizle")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("İptal") }
            }
        )
    }
}

@Composable
private fun HistoryCard(item: CommandHistoryEntity, onReplay: () -> Unit) {
    val timeText = remember(item.timestamp) {
        SimpleDateFormat("dd MMM HH:mm", Locale.forLanguageTag("tr-TR")).format(Date(item.timestamp))
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfaceLayer,
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (item.usedCloudAi) Icons.Filled.Cloud else Icons.Filled.Security,
                        contentDescription = null,
                        tint = if (item.usedCloudAi) CyberViolet else EmeraldPulse,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (item.usedCloudAi) "Bulut AI" else "Yerel",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (item.usedCloudAi) CyberViolet else EmeraldPulse
                    )
                    Text("• $timeText", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }

                IconButton(onClick = onReplay) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = "Komutu tekrarla", tint = ElectricBlue)
                }
            }
            Text("“${item.userText}”", style = MaterialTheme.typography.titleMedium, color = ElectricBlue)
            Text(item.assistantResponse, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            if (item.stepsSummary.isNotBlank()) {
                Text(
                    text = item.stepsSummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (item.isSuccess) EmeraldPulse else CoralAlert
                )
            }
        }
    }
}
