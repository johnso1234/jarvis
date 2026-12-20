package com.jarvis.assistant.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jarvis.assistant.core.AssistantPhase
import com.jarvis.assistant.ui.theme.JarvisBlueElectric
import com.jarvis.assistant.ui.theme.JarvisCyanGlow
import com.jarvis.assistant.ui.theme.JarvisError
import com.jarvis.assistant.ui.theme.JarvisPurple
import com.jarvis.assistant.ui.theme.JarvisPurpleGlow

@Composable
fun ArcReactorOrb(
    phase: AssistantPhase,
    audioLevel: Float,
    modifier: Modifier = Modifier,
    size: Dp = 180.dp,
    glowIntensity: Float = 0.9f
) {
    val infinite = rememberInfiniteTransition(label = "jarvis_orb")
    val spinSlow by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (phase) {
                    AssistantPhase.THINKING -> 1600
                    AssistantPhase.COMMAND_LISTENING, AssistantPhase.SPEAKING -> 3200
                    AssistantPhase.WAKE_LISTENING -> 9000
                    else -> 16000
                },
                easing = LinearEasing
            )
        ),
        label = "spinSlow"
    )
    val spinCounter by infinite.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (phase) {
                    AssistantPhase.THINKING -> 1200
                    AssistantPhase.COMMAND_LISTENING -> 4500
                    else -> 11000
                },
                easing = LinearEasing
            )
        ),
        label = "spinCounter"
    )
    val breath by infinite.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath"
    )

    val activeAccent = when (phase) {
        AssistantPhase.ERROR -> JarvisError
        AssistantPhase.IDLE -> JarvisPurple.copy(alpha = 0.6f)
        else -> JarvisCyanGlow
    }
    val primaryGlow = when (phase) {
        AssistantPhase.ERROR -> JarvisError
        AssistantPhase.IDLE -> Color(0xFF3B2C66)
        else -> JarvisPurpleGlow
    }
    val blueElectric = JarvisBlueElectric

    Canvas(modifier = modifier.size(size)) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val radius = this.size.minDimension / 2f
        val pulseBoost = 1f + (audioLevel.coerceIn(0f, 1f) * 0.14f)
        val dynamicBreath = if (phase == AssistantPhase.IDLE) 0.94f else breath * pulseBoost

        // Outer ambient halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryGlow.copy(alpha = 0.34f * glowIntensity),
                    blueElectric.copy(alpha = 0.16f * glowIntensity),
                    Color.Transparent
                ),
                center = center,
                radius = radius * dynamicBreath
            ),
            radius = radius * dynamicBreath,
            center = center
        )

        // Outer segmented arc ring
        rotate(degrees = spinSlow, pivot = center) {
            val outerStroke = Stroke(width = radius * 0.055f, cap = StrokeCap.Round)
            val inset = radius * 0.18f
            val arcSize = Size((radius - inset) * 2f, (radius - inset) * 2f)
            val topLeft = Offset(center.x - (radius - inset), center.y - (radius - inset))
            val sweepGradient = Brush.linearGradient(
                colors = listOf(primaryGlow, activeAccent, blueElectric)
            )
            listOf(0f, 95f, 190f, 285f).forEach { start ->
                drawArc(
                    brush = sweepGradient,
                    startAngle = start,
                    sweepAngle = 58f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = outerStroke
                )
            }
        }

        // Counter-rotating inner orbital ring
        rotate(degrees = spinCounter, pivot = center) {
            val innerRadius = radius * 0.57f
            val innerStroke = Stroke(width = radius * 0.028f, cap = StrokeCap.Round)
            val topLeft = Offset(center.x - innerRadius, center.y - innerRadius)
            val arcSize = Size(innerRadius * 2f, innerRadius * 2f)
            drawArc(
                color = activeAccent.copy(alpha = 0.72f),
                startAngle = 15f,
                sweepAngle = 120f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = innerStroke
            )
            drawArc(
                color = primaryGlow.copy(alpha = 0.8f),
                startAngle = 195f,
                sweepAngle = 120f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = innerStroke
            )
        }

        // Dark glass chamber
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF1E1344),
                    Color(0xFF0A081A)
                ),
                center = center,
                radius = radius * 0.44f
            ),
            radius = radius * 0.44f,
            center = center
        )

        // Core glowing sphere
        val coreRadius = radius * (0.23f + audioLevel * 0.06f) * (if (phase == AssistantPhase.IDLE) 0.9f else breath)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (phase == AssistantPhase.IDLE) 0.55f else 0.96f),
                    activeAccent.copy(alpha = 0.88f),
                    primaryGlow.copy(alpha = 0.55f),
                    Color.Transparent
                ),
                center = center,
                radius = coreRadius * 1.65f
            ),
            radius = coreRadius * 1.65f,
            center = center
        )

        drawCircle(
            color = Color.White.copy(alpha = if (phase == AssistantPhase.IDLE) 0.45f else 0.9f),
            radius = coreRadius * 0.55f,
            center = center
        )
    }
}
