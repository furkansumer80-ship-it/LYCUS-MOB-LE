package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.AssistantState
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyberViolet
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.IndigoMist
import com.example.ui.theme.LuminousCyan
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.RoyalPurple
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun LycusOrb(
    state: AssistantState,
    amplitude: Float,
    showWaveform: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 224.dp
) {
    val infinite = rememberInfiniteTransition(label = "lycus_orb_transition")

    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    AssistantState.PROCESSING -> 1400
                    AssistantState.LISTENING -> 2200
                    AssistantState.SPEAKING -> 1800
                    else -> 4200
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_phase"
    )

    val spinDeg by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    AssistantState.PROCESSING -> 2000
                    AssistantState.LISTENING -> 4500
                    else -> 12000
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_spin"
    )

    val breathe by infinite.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_breathe"
    )

    val smoothAmp by animateFloatAsState(
        targetValue = amplitude.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 420f),
        label = "orb_amp"
    )

    val primaryColor by animateColorAsState(
        targetValue = when (state) {
            AssistantState.IDLE -> ElectricBlue
            AssistantState.LISTENING -> LuminousCyan
            AssistantState.PROCESSING -> CyberViolet
            AssistantState.SPEAKING -> IndigoMist
            AssistantState.COMPLETED -> EmeraldPulse
            AssistantState.ERROR -> CoralAlert
            AssistantState.MIC_DISABLED -> MutedSlate
        },
        animationSpec = tween(350),
        label = "orb_primary"
    )

    val secondaryColor by animateColorAsState(
        targetValue = when (state) {
            AssistantState.IDLE -> RoyalPurple
            AssistantState.LISTENING -> ElectricBlue
            AssistantState.PROCESSING -> AmberGlow
            AssistantState.SPEAKING -> ElectricBlue
            AssistantState.COMPLETED -> ElectricBlue
            AssistantState.ERROR -> RoyalPurple
            AssistantState.MIC_DISABLED -> Color(0xFF334155)
        },
        animationSpec = tween(350),
        label = "orb_secondary"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(size),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val baseRadius = this.size.minDimension * 0.34f
                val activeBoost = when (state) {
                    AssistantState.LISTENING -> 1f + smoothAmp * 0.24f
                    AssistantState.SPEAKING -> 1f + (sin(phase * 2.5f) * 0.06f + 0.06f)
                    AssistantState.PROCESSING -> 1.02f
                    AssistantState.MIC_DISABLED -> 0.9f
                    else -> breathe
                }
                val r = baseRadius * activeBoost

                // Ambient cosmic halo
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = if (state == AssistantState.MIC_DISABLED) 0.14f else 0.38f),
                            secondaryColor.copy(alpha = if (state == AssistantState.MIC_DISABLED) 0.06f else 0.18f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = this.size.minDimension * 0.50f
                    ),
                    radius = this.size.minDimension * 0.50f,
                    center = center
                )

                // Outer rotating orbital rings
                rotate(degrees = spinDeg, pivot = center) {
                    drawCircle(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color.Transparent,
                                primaryColor.copy(alpha = 0.72f),
                                secondaryColor.copy(alpha = 0.85f),
                                Color.Transparent
                            ),
                            center = center
                        ),
                        radius = r * 1.32f,
                        center = center,
                        style = Stroke(
                            width = if (state == AssistantState.PROCESSING) 4.5.dp.toPx() else 2.2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    )
                }

                rotate(degrees = -spinDeg * 0.7f, pivot = center) {
                    drawCircle(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                secondaryColor.copy(alpha = 0.55f),
                                Color.Transparent,
                                primaryColor.copy(alpha = 0.50f),
                                Color.Transparent
                            ),
                            center = center
                        ),
                        radius = r * 1.16f,
                        center = center,
                        style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // Organic wave-deformed glowing energy membrane when active
                if (state == AssistantState.LISTENING || state == AssistantState.SPEAKING) {
                    val path = Path()
                    val points = 72
                    val waveStrength = if (state == AssistantState.LISTENING) {
                        0.06f + smoothAmp * 0.12f
                    } else {
                        0.07f
                    }
                    for (i in 0..points) {
                        val theta = (i.toFloat() / points) * (2f * PI.toFloat())
                        val ripple = sin(theta * 5f + phase) * 0.5f + cos(theta * 3f - phase * 1.3f) * 0.5f
                        val dist = r * (1.03f + ripple * waveStrength)
                        val px = center.x + dist * cos(theta)
                        val py = center.y + dist * sin(theta)
                        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    path.close()
                    drawPath(
                        path = path,
                        color = primaryColor.copy(alpha = 0.35f),
                        style = Stroke(width = 2.5.dp.toPx())
                    )
                }

                // Luminous inner core sphere
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (state == AssistantState.MIC_DISABLED) 0.35f else 0.92f),
                            primaryColor.copy(alpha = 0.95f),
                            secondaryColor.copy(alpha = 0.85f),
                            Color(0xFF0A0D22)
                        ),
                        center = Offset(center.x - r * 0.16f, center.y - r * 0.18f),
                        radius = r * 1.15f
                    ),
                    radius = r,
                    center = center
                )

                // Crisp rim specular highlight
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.45f),
                            Color.Transparent,
                            primaryColor.copy(alpha = 0.4f)
                        ),
                        start = Offset(center.x - r, center.y - r),
                        end = Offset(center.x + r, center.y + r)
                    ),
                    radius = r,
                    center = center,
                    style = Stroke(width = 1.4.dp.toPx())
                )
            }
        }

        if (showWaveform) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.height(26.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val barCount = 13
                for (i in 0 until barCount) {
                    val centerDist = kotlin.math.abs(i - (barCount - 1) / 2f) / ((barCount - 1) / 2f)
                    val envelope = 1f - centerDist * 0.65f
                    val wave = when (state) {
                        AssistantState.LISTENING ->
                            ((sin(phase * 2.1f + i * 0.65f) * 0.5f + 0.5f) * (0.35f + smoothAmp * 0.85f) * envelope)
                        AssistantState.SPEAKING ->
                            ((sin(phase * 3.0f + i * 0.85f) * 0.5f + 0.5f) * 0.88f * envelope)
                        AssistantState.PROCESSING ->
                            ((sin(phase * 2.4f + i * 0.5f) * 0.5f + 0.5f) * 0.48f * envelope)
                        AssistantState.MIC_DISABLED -> 0.08f
                        else -> (0.14f + 0.08f * (sin(phase + i * 0.5f) * 0.5f + 0.5f)) * envelope
                    }
                    val barHeight = (4f + wave * 22f).dp
                    Surface(
                        modifier = Modifier
                            .width(3.5.dp)
                            .height(barHeight),
                        shape = RoundedCornerShape(50),
                        color = if (i % 2 == 0) primaryColor else secondaryColor
                    ) {}
                }
            }
        }
    }
}
