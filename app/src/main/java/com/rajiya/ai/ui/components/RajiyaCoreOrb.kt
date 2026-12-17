package com.rajiya.ai.ui.components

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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rajiya.ai.state.VoiceSessionState
import com.rajiya.ai.ui.theme.AmberAlert
import com.rajiya.ai.ui.theme.ArcCyan
import com.rajiya.ai.ui.theme.CyberGold
import com.rajiya.ai.ui.theme.DeepCosmos
import com.rajiya.ai.ui.theme.EmeraldReady
import com.rajiya.ai.ui.theme.HoloTeal
import com.rajiya.ai.ui.theme.NeonPink
import com.rajiya.ai.ui.theme.ReactorBlue
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun RajiyaCoreOrb(
    orbSize: Dp = 220.dp,
    voiceState: VoiceSessionState = VoiceSessionState.STANDBY,
    audioLevel: Float = 0f,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "sadiya_orb")
    val outerSpeed = when (voiceState) {
        VoiceSessionState.SPEAKING -> 4600
        VoiceSessionState.LISTENING -> 6400
        VoiceSessionState.CONNECTING, VoiceSessionState.THINKING -> 3800
        else -> 12000
    }
    val outerAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(outerSpeed, easing = LinearEasing)),
        label = "outer_angle"
    )
    val innerAngle by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(8000, easing = LinearEasing)),
        label = "inner_angle"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            tween(if (voiceState == VoiceSessionState.SPEAKING) 850 else 2100),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val primaryGlow = when (voiceState) {
        VoiceSessionState.LISTENING -> EmeraldReady
        VoiceSessionState.SPEAKING -> CyberGold
        VoiceSessionState.CONNECTING, VoiceSessionState.THINKING -> AmberAlert
        VoiceSessionState.DISCONNECTED -> Color(0xFFFF6E6E)
        VoiceSessionState.STANDBY -> ArcCyan
    }

    Canvas(modifier = modifier.size(orbSize)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val r = size.minDimension / 2f
        val levelBoost = (audioLevel * 0.16f).coerceIn(0f, 0.16f)

        // Outer velvet rose-gold halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primaryGlow.copy(alpha = 0.34f + levelBoost), ReactorBlue.copy(alpha = 0.14f), Color.Transparent),
                center = center,
                radius = r
            ),
            radius = r,
            center = center
        )

        // Dashed champagne-gold outer ring
        val ringR = r * 0.86f
        drawCircle(
            color = HoloTeal.copy(alpha = 0.52f),
            radius = ringR,
            center = center,
            style = Stroke(
                width = 2.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 14f), outerAngle)
            )
        )

        // Rotating 8-petal lotus geometry
        rotate(degrees = outerAngle, pivot = center) {
            val petalDist = r * 0.56f
            val petalSize = Size(r * 0.32f, r * 0.32f)
            for (i in 0 until 8) {
                val rad = (i * 45.0) * (PI / 180.0)
                val px = center.x + (cos(rad) * petalDist).toFloat() - petalSize.width / 2f
                val py = center.y + (sin(rad) * petalDist).toFloat() - petalSize.height / 2f
                drawOval(
                    color = (if (i % 2 == 0) primaryGlow else ReactorBlue).copy(alpha = 0.28f + levelBoost),
                    topLeft = Offset(px, py),
                    size = petalSize,
                    style = Stroke(width = 2.4f)
                )
            }
        }

        // Orbiting starlight particles
        for (i in 0 until 6) {
            val rad = ((innerAngle + i * 60f) * PI / 180.0)
            val orbitR = r * (0.74f + (i % 2) * 0.08f)
            val px = center.x + (cos(rad) * orbitR).toFloat()
            val py = center.y + (sin(rad) * orbitR).toFloat()
            drawCircle(
                color = if (i % 2 == 0) CyberGold else NeonPink,
                radius = if (i % 2 == 0) 4.5f else 3.5f,
                center = Offset(px, py)
            )
        }

        // Dual counter-rotating rose arcs
        val midInset = r * 0.28f
        val midRect = Size((r - midInset) * 2f, (r - midInset) * 2f)
        val midTopLeft = Offset(center.x - (r - midInset), center.y - (r - midInset))
        for (i in 0 until 2) {
            drawArc(
                color = primaryGlow.copy(alpha = 0.85f),
                startAngle = innerAngle + i * 180f,
                sweepAngle = 115f,
                useCenter = false,
                topLeft = midTopLeft,
                size = midRect,
                style = Stroke(width = 3.5f, cap = StrokeCap.Round)
            )
        }

        // Core pearl-rose sphere
        val coreR = r * 0.44f * (pulse + levelBoost)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFF0F6), primaryGlow, ReactorBlue, DeepCosmos),
                center = Offset(center.x - coreR * 0.22f, center.y - coreR * 0.22f),
                radius = coreR * 1.25f
            ),
            radius = coreR,
            center = center
        )
    }
}
