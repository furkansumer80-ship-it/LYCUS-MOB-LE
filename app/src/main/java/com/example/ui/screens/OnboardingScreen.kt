package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.AssistantState
import com.example.ui.components.LycusOrb
import com.example.ui.theme.CyberViolet
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.SurfaceLayer
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

private data class OnboardingPage(
    val title: String,
    val description: String,
    val badge: String,
    val state: AssistantState
)

@Composable
fun OnboardingScreen(
    onRequestMicPermission: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pages = remember {
        listOf(
            OnboardingPage(
                title = "Lycus ile Tanışın",
                description = "Türkçe konuşan kişisel sesli asistanınız. Uygulama açma, el feneri, alarm, pil durumu ve çok adımlı komutları çevrimdışı anlayabilir.",
                badge = "SESLİ ASİSTAN",
                state = AssistantState.IDLE
            ),
            OnboardingPage(
                title = "Müzik & Çok Adımlı Kontrol",
                description = "“Müziği durdur ve feneri aç” gibi doğal cümlelerle cihazınızı yönetin. Konuşurken müziği geçici kısar; Spotify ve Bluetooth ile uyumludur.",
                badge = "MEDYA KONTROLÜ",
                state = AssistantState.LISTENING
            ),
            OnboardingPage(
                title = "Gizlilik Öncelikli Tasarım",
                description = "Ham ses kayıtları asla saklanmaz. Karmaşık sorular için isteğe bağlı Gemini AI kullanılır ve dilediğiniz an yalnızca yerel moda geçebilirsiniz.",
                badge = "İZİNLER & GÜVENLİK",
                state = AssistantState.COMPLETED
            )
        )
    }

    var pageIndex by remember { mutableIntStateOf(0) }
    val page = pages[pageIndex]

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0A0F28), VoidBlack, Color(0xFF0B061A))
                )
            )
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LYCUS",
                    style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 4.sp, fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
                TextButton(onClick = onFinish) {
                    Text("Atla", color = TextSecondary)
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                LycusOrb(
                    state = page.state,
                    amplitude = if (pageIndex == 1) 0.55f else 0.1f,
                    showWaveform = true,
                    size = 200.dp
                )

                Surface(
                    shape = RoundedCornerShape(50),
                    color = ElectricBlue.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = when (pageIndex) {
                                0 -> Icons.Filled.Mic
                                1 -> Icons.Filled.MusicNote
                                else -> Icons.Filled.Security
                            },
                            contentDescription = null,
                            tint = ElectricBlue,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(page.badge, style = MaterialTheme.typography.labelSmall, color = ElectricBlue)
                    }
                }

                Text(
                    text = page.title,
                    style = MaterialTheme.typography.displayMedium,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = page.description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )

                if (pageIndex == 2) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SurfaceLayer,
                        border = BorderStroke(1.dp, SubtleBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.Mic, contentDescription = null, tint = EmeraldPulse)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Mikrofon İzni", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text("Sesli komutlar için isteğe bağlıdır.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            }
                            OutlinedButton(
                                onClick = onRequestMicPermission,
                                border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.6f))
                            ) {
                                Text("İzin Ver")
                            }
                        }
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pages.indices.forEach { i ->
                        Box(
                            modifier = Modifier
                                .size(width = if (i == pageIndex) 24.dp else 8.dp, height = 8.dp)
                                .clip(CircleShape)
                                .background(if (i == pageIndex) ElectricBlue else SubtleBorder)
                        )
                    }
                }

                Button(
                    onClick = {
                        if (pageIndex < pages.lastIndex) pageIndex++ else onFinish()
                    },
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (pageIndex == pages.lastIndex) CyberViolet else ElectricBlue,
                        contentColor = if (pageIndex == pages.lastIndex) TextPrimary else VoidBlack
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("onboarding_next_button")
                ) {
                    Text(
                        text = if (pageIndex < pages.lastIndex) "Devam Et" else "Lycus'u Başlat",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }
    }
}
