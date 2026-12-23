package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.domain.ChannelState
import com.example.domain.LycusVisualState
import com.example.domain.TaskChannel
import com.example.domain.TaskStatus
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyberViolet
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.InstrumentCyan
import com.example.ui.theme.LuminousCyan
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Motion parameters describing each of the exact 6 independent Lycus task lines.
 */
data class LycusLineState(
    val channel: TaskChannel,
    val baseAngleDeg: Float,
    val speedFactor: Float,
    val phaseOffset: Float,
    val curvature: Float,
    val radiusRatio: Float,
    val brightness: Float,
    val color: Color,
    val isActive: Boolean,
    val isFailed: Boolean,
    val isCompleted: Boolean
)

object LycusMotionController {
    private val baseColors = listOf(
        InstrumentCyan,
        ElectricBlue,
        LuminousCyan,
        CyberViolet,
        ElectricBlue,
        EmeraldPulse
    )

    fun buildLineStates(
        visualState: LycusVisualState,
        channels: List<ChannelState>
    ): List<LycusLineState> {
        return TaskChannel.entries.mapIndexed { idx, channel ->
            val chState = channels.firstOrNull { it.channel == channel }?.status ?: TaskStatus.IDLE
            val isFailed = chState == TaskStatus.FAILED || visualState == LycusVisualState.ERROR
            val isCompleted = chState == TaskStatus.COMPLETED || visualState == LycusVisualState.COMPLETED
            val isActive = chState == TaskStatus.RUNNING ||
                chState == TaskStatus.VALIDATING ||
                chState == TaskStatus.VERIFYING ||
                (visualState == LycusVisualState.LISTENING && idx == 0) ||
                (visualState == LycusVisualState.RECOGNIZING && (idx == 0 || idx == 1)) ||
                (visualState == LycusVisualState.PROCESSING && idx in 1..4) ||
                (visualState == LycusVisualState.CONNECTING && (idx == 1 || idx == 3)) ||
                (visualState == LycusVisualState.SPEAKING && (idx == 0 || idx == 5))

            val lineColor = when {
                isFailed -> CoralAlert
                visualState == LycusVisualState.OFFLINE -> AmberGlow
                visualState == LycusVisualState.PERMISSION_REQUIRED -> AmberGlow
                visualState == LycusVisualState.MIC_DISABLED -> MutedSlate
                isCompleted -> if (idx == 5) EmeraldPulse else InstrumentCyan
                else -> baseColors[idx]
            }

            LycusLineState(
                channel = channel,
                baseAngleDeg = idx * 60f, // Exact 6-fold radial symmetry when converged
                speedFactor = 0.72f + (idx * 0.14f) * (if (idx % 2 == 0) 1f else -1f),
                phaseOffset = idx * 1.0472f, // 60 deg radians
                curvature = 0.18f + (idx % 3) * 0.09f,
                radiusRatio = 0.34f + (idx % 3) * 0.06f,
                brightness = when {
                    visualState == LycusVisualState.MIC_DISABLED -> 0.3f
                    isActive -> 1.0f
                    isCompleted -> 0.92f
                    isFailed -> 0.95f
                    else -> 0.56f
                },
                color = lineColor,
                isActive = isActive,
                isFailed = isFailed,
                isCompleted = isCompleted
            )
        }
    }
}

/**
 * Primary Lycus six-line animated emblem.
 * Strictly renders 6 independent animated lines mapped to the 6 logical task channels,
 * converging into a balanced circular emblem when complete or resting.
 */
@Composable
fun LycusSixLineMark(
    visualState: LycusVisualState,
    channels: List<ChannelState>,
    amplitude: Float,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 236.dp
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember { mutableStateOf(true) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            isResumed = event == Lifecycle.Event.ON_RESUME || event == Lifecycle.Event.ON_START
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val shouldAnimate = isResumed && !reducedMotion

    val infiniteTransition = rememberInfiniteTransition(label = "lycus_six_line_motion")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "lycus_phase"
    )

    val activePhase = if (shouldAnimate) phase else 0f

    // Convergence target: 1f = crisp circular emblem, 0f = open independent orbiting vectors
    val convergenceTarget = when (visualState) {
        LycusVisualState.IDLE -> 0.88f
        LycusVisualState.COMPLETED, LycusVisualState.CONVERGING -> 1.0f
        LycusVisualState.MIC_DISABLED -> 0.96f
        LycusVisualState.LISTENING -> 0.25f
        LycusVisualState.RECOGNIZING -> 0.16f
        LycusVisualState.PROCESSING, LycusVisualState.CONNECTING -> 0.12f
        LycusVisualState.SPEAKING -> 0.38f
        LycusVisualState.RECOVERING -> 0.45f
        LycusVisualState.OFFLINE, LycusVisualState.PERMISSION_REQUIRED, LycusVisualState.ERROR -> 0.65f
    }

    val convergence by animateFloatAsState(
        targetValue = convergenceTarget,
        animationSpec = tween(durationMillis = if (reducedMotion) 120 else 680),
        label = "lycus_convergence"
    )

    val smoothedAmp by animateFloatAsState(
        targetValue = if (visualState == LycusVisualState.LISTENING || visualState == LycusVisualState.RECOGNIZING) {
            amplitude.coerceIn(0f, 1f)
        } else if (visualState == LycusVisualState.SPEAKING) {
            0.35f + (sin(activePhase * 4f) * 0.22f).coerceIn(0f, 0.3f)
        } else {
            0f
        },
        animationSpec = tween(durationMillis = 120),
        label = "lycus_amp"
    )

    val lines = remember(visualState, channels) {
        LycusMotionController.buildLineStates(visualState, channels)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .testTag("lycus_six_line_mark")
            .semantics { contentDescription = "Lycus altı çizgili durum simgesi: ${visualState.labelTr}" }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(size)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val maxR = this.size.minDimension / 2f

                // 1. Subtle radial instrument dial backdrop
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            InstrumentCyan.copy(alpha = if (visualState == LycusVisualState.MIC_DISABLED) 0.03f else 0.10f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = maxR * 0.96f
                    ),
                    radius = maxR * 0.96f,
                    center = center
                )

                // Outer concentric calibration rings
                drawCircle(
                    color = SubtleBorder.copy(alpha = 0.65f),
                    radius = maxR * 0.92f,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
                drawCircle(
                    color = SubtleBorder.copy(alpha = 0.38f),
                    radius = maxR * 0.72f,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )

                // Fine radial tick marks (instrument reticle)
                for (i in 0 until 36) {
                    val deg = i * 10f
                    val rad = Math.toRadians(deg.toDouble())
                    val isMajor = i % 6 == 0
                    val inner = maxR * (if (isMajor) 0.855f else 0.885f)
                    val outer = maxR * 0.92f
                    val tickAlpha = if (isMajor) 0.60f else 0.25f
                    drawLine(
                        color = if (isMajor) ElectricBlue.copy(alpha = tickAlpha) else SubtleBorder.copy(alpha = tickAlpha),
                        start = Offset(center.x + (cos(rad) * inner).toFloat(), center.y + (sin(rad) * inner).toFloat()),
                        end = Offset(center.x + (cos(rad) * outer).toFloat(), center.y + (sin(rad) * outer).toFloat()),
                        strokeWidth = if (isMajor) 1.5.dp.toPx() else 0.8.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // 2. Render EXACTLY 6 independent animated task lines
                lines.forEach { line ->
                    drawIndependentLycusLine(
                        center = center,
                        maxR = maxR,
                        line = line,
                        phase = activePhase,
                        convergence = convergence,
                        amplitude = smoothedAmp
                    )
                }

                // 3. Minimal crisp core ring
                val coreColor = when {
                    visualState == LycusVisualState.ERROR -> CoralAlert
                    visualState == LycusVisualState.COMPLETED -> EmeraldPulse
                    visualState == LycusVisualState.OFFLINE -> AmberGlow
                    visualState == LycusVisualState.MIC_DISABLED -> MutedSlate
                    else -> InstrumentCyan
                }
                drawCircle(
                    color = coreColor.copy(alpha = 0.24f),
                    radius = maxR * (0.14f + smoothedAmp * 0.04f),
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx())
                )
                drawCircle(
                    color = coreColor.copy(alpha = 0.88f),
                    radius = maxR * 0.042f,
                    center = center
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Crisp monospace state pill + 6-channel micro-indicators
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF0E1322))
                .padding(horizontal = 12.dp, vertical = 5.dp)
        ) {
            Text(
                text = visualState.labelTr,
                style = MaterialTheme.typography.labelSmall,
                color = when (visualState) {
                    LycusVisualState.ERROR -> CoralAlert
                    LycusVisualState.COMPLETED -> EmeraldPulse
                    LycusVisualState.OFFLINE, LycusVisualState.PERMISSION_REQUIRED -> AmberGlow
                    LycusVisualState.MIC_DISABLED -> MutedSlate
                    else -> InstrumentCyan
                }
            )
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                lines.forEach { line ->
                    Box(
                        modifier = Modifier
                            .size(width = if (line.isActive) 10.dp else 5.dp, height = 4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(
                                line.color.copy(
                                    alpha = when {
                                        line.isActive || line.isCompleted || line.isFailed -> 1f
                                        else -> 0.35f
                                    }
                                )
                            )
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawIndependentLycusLine(
    center: Offset,
    maxR: Float,
    line: LycusLineState,
    phase: Float,
    convergence: Float,
    amplitude: Float
) {
    val activeBoost = if (line.isActive) 0.14f else 0f
    val dynamicOffset = (1f - convergence)

    // Orbit angle moves independently when open; snaps toward 60-degree symmetry when converged
    val freeOrbit = line.baseAngleDeg + Math.toDegrees((phase * line.speedFactor + line.phaseOffset).toDouble()).toFloat()
    val angleStartDeg = lerp(freeOrbit, line.baseAngleDeg - 90f, convergence)

    // Radius oscillates gently with voice amplitude & line's own phase
    val waveR = sin(phase * (2f + abs(line.speedFactor)) + line.phaseOffset) * maxR * 0.11f * dynamicOffset
    val ampR = amplitude * maxR * 0.13f * (if (line.isActive) 1f else 0.45f)
    val targetR = maxR * 0.56f
    val freeR = maxR * (line.radiusRatio + activeBoost) + waveR + ampR
    val radius = lerp(freeR, targetR, convergence)

    val sweepDeg = lerp(
        start = 42f + (line.curvature * 140f) + (amplitude * 28f),
        stop = 52f, // Six 52-degree arcs with crisp 8-degree gaps form the circular Lycus emblem!
        fraction = convergence
    )

    val strokeWidthPx = (if (line.isActive) 3.4f else 2.2f).dp.toPx()

    // Soft glow under active lines
    if (line.isActive || line.isCompleted || line.isFailed) {
        drawArc(
            color = line.color.copy(alpha = 0.22f * line.brightness),
            startAngle = angleStartDeg,
            sweepAngle = sweepDeg,
            useCenter = false,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = strokeWidthPx * 2.7f, cap = StrokeCap.Round)
        )
    }

    // Crisp vector arc line
    drawArc(
        color = line.color.copy(alpha = line.brightness),
        startAngle = angleStartDeg,
        sweepAngle = sweepDeg,
        useCenter = false,
        topLeft = Offset(center.x - radius, center.y - radius),
        size = Size(radius * 2f, radius * 2f),
        style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round)
    )

    // When active/open, draw subtle independent tangent vector whisker for technical instrument feel
    if (dynamicOffset > 0.22f) {
        val midRad = Math.toRadians((angleStartDeg + sweepDeg / 2f).toDouble())
        val leadRad = Math.toRadians((angleStartDeg + sweepDeg).toDouble())
        val ctrlR = radius + maxR * 0.08f * line.curvature * dynamicOffset
        val path = Path().apply {
            moveTo(
                center.x + (cos(leadRad) * radius).toFloat(),
                center.y + (sin(leadRad) * radius).toFloat()
            )
            quadraticTo(
                center.x + (cos(midRad) * ctrlR).toFloat(),
                center.y + (sin(midRad) * ctrlR).toFloat(),
                center.x + (cos(leadRad) * (radius + maxR * 0.045f * dynamicOffset)).toFloat(),
                center.y + (sin(leadRad) * (radius + maxR * 0.045f * dynamicOffset)).toFloat()
            )
        }
        drawPath(
            path = path,
            color = line.color.copy(alpha = 0.35f * dynamicOffset),
            style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
        )
    }

    // Tiny endpoint dot for channel visibility
    val endRad = Math.toRadians((angleStartDeg + sweepDeg).toDouble())
    drawCircle(
        color = line.color.copy(alpha = line.brightness),
        radius = (if (line.isActive) 3.0f else 2.0f).dp.toPx(),
        center = Offset(
            center.x + (cos(endRad) * radius).toFloat(),
            center.y + (sin(endRad) * radius).toFloat()
        )
    )
}

/**
 * Compact 6-line static/minimal emblem for headers, onboarding, and diagnostics.
 */
@Composable
fun LycusMiniMark(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    tint: Color = InstrumentCyan
) {
    Canvas(modifier = modifier.size(size)) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val r = this.size.minDimension * 0.40f
        val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        for (i in 0 until 6) {
            drawArc(
                color = if (i == 3) CyberViolet else tint.copy(alpha = if (i % 2 == 0) 0.95f else 0.72f),
                startAngle = i * 60f - 90f,
                sweepAngle = 46f,
                useCenter = false,
                topLeft = Offset(center.x - r, center.y - r),
                size = Size(r * 2f, r * 2f),
                style = stroke
            )
        }
        drawCircle(color = tint, radius = this.size.minDimension * 0.08f, center = center)
    }
}

private fun lerp(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction.coerceIn(0f, 1f)

private fun abs(value: Float): Float = if (value < 0f) -value else value
