package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.ActiveTaskSnapshot
import com.example.domain.TaskStatus
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.InstrumentCyan
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.SurfaceLayer
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskDetailsSheet(
    task: ActiveTaskSnapshot,
    onDismiss: () -> Unit,
    onCancelTask: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = DeepObsidian,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("task_details_sheet")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Görev Detayları",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "ID: ${task.correlationId} • ${task.intentCategory.labelTr}",
                        style = MaterialTheme.typography.labelSmall,
                        color = InstrumentCyan
                    )
                }
                if (task.overallStatus == TaskStatus.RUNNING || task.overallStatus == TaskStatus.VALIDATING) {
                    TextButton(
                        onClick = onCancelTask,
                        colors = ButtonDefaults.textButtonColors(contentColor = CoralAlert),
                        modifier = Modifier.testTag("task_cancel_button")
                    ) {
                        Text("İptal Et")
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceLayer)
                    .border(1.dp, SubtleBorder, RoundedCornerShape(14.dp))
                    .padding(14.dp)
            ) {
                Text("Orijinal İstek", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Spacer(modifier = Modifier.height(4.dp))
                Text(task.originalRequest, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                val durationMs = ((task.finishedAtMs ?: System.currentTimeMillis()) - task.startedAtMs).coerceAtLeast(0L)
                Text(
                    "Durum: ${task.overallStatus.labelTr} • Süre: ${durationMs} ms",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricBlue
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text("6 Mantıksal Kanal", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Spacer(modifier = Modifier.height(8.dp))

            task.channels.forEach { ch ->
                val dotColor = when (ch.status) {
                    TaskStatus.COMPLETED -> EmeraldPulse
                    TaskStatus.RUNNING, TaskStatus.VALIDATING, TaskStatus.VERIFYING -> InstrumentCyan
                    TaskStatus.AWAITING_CONFIRMATION, TaskStatus.AWAITING_PERMISSION -> AmberGlow
                    TaskStatus.FAILED -> CoralAlert
                    else -> MutedSlate
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Text(
                        text = "${ch.channel.index + 1}. ${ch.channel.titleTr}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = ch.status.labelTr,
                        style = MaterialTheme.typography.labelSmall,
                        color = dotColor
                    )
                }
            }

            if (task.steps.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                Text("Doğrulanmış Adımlar", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                task.steps.forEach { step ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(SurfaceLayer)
                            .border(1.dp, SubtleBorder, RoundedCornerShape(10.dp))
                            .padding(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(step.title, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                            Text("${step.durationMs} ms", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(step.detail, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Text(
                            "İzin: ${step.permissionState} • Onay: ${step.confirmationState}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricBlue
                        )
                    }
                }
            }
        }
    }
}
