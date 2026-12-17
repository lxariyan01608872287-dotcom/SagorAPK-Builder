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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rajiya.ai.state.VoiceSessionState
import com.rajiya.ai.ui.theme.AmberAlert
import com.rajiya.ai.ui.theme.ArcCyan
import com.rajiya.ai.ui.theme.DeepCosmos
import com.rajiya.ai.ui.theme.EmeraldReady
import com.rajiya.ai.ui.theme.HoloTeal
import com.rajiya.ai.ui.theme.ReactorBlue

@Composable
fun RajiyaCoreOrb(
    orbSize: Dp = 220.dp,
    voiceState: VoiceSessionState = VoiceSessionState.STANDBY,
    audioLevel: Float = 0f,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "rajiya_orb")
    val outerSpeed = when (voiceState) {
        VoiceSessionState.SPEAKING -> 4200
        VoiceSessionState.LISTENING -> 6800
        VoiceSessionState.CONNECTING, VoiceSessionState.THINKING -> 3500
        else -> 11000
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
        animationSpec = infiniteRepeatable(tween(7500, easing = LinearEasing)),
        label = "inner_angle"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.90f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            tween(if (voiceState == VoiceSessionState.SPEAKING) 900 else 2200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val primaryGlow = when (voiceState) {
        VoiceSessionState.LISTENING -> EmeraldReady
        VoiceSessionState.SPEAKING -> HoloTeal
        VoiceSessionState.CONNECTING, VoiceSessionState.THINKING -> AmberAlert
        VoiceSessionState.DISCONNECTED -> Color(0xFFFF6E6E)
        VoiceSessionState.STANDBY -> ArcCyan
    }

    Canvas(modifier = modifier.size(orbSize)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val r = size.minDimension / 2f
        val levelBoost = (audioLevel * 0.14f).coerceIn(0f, 0.14f)

        // Outer ambient halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primaryGlow.copy(alpha = 0.28f + levelBoost), Color.Transparent),
                center = center,
                radius = r
            ),
            radius = r,
            center = center
        )

        // Outer segmented HUD arcs
        val outerInset = r * 0.14f
        val outerRect = Size((r - outerInset) * 2f, (r - outerInset) * 2f)
        val outerTopLeft = Offset(center.x - (r - outerInset), center.y - (r - outerInset))
        for (i in 0 until 3) {
            drawArc(
                color = primaryGlow.copy(alpha = 0.78f),
                startAngle = outerAngle + i * 120f,
                sweepAngle = 78f,
                useCenter = false,
                topLeft = outerTopLeft,
                size = outerRect,
                style = Stroke(width = 3.5f, cap = StrokeCap.Round)
            )
        }

        // Middle counter-rotating arc
        val midInset = r * 0.26f
        val midRect = Size((r - midInset) * 2f, (r - midInset) * 2f)
        val midTopLeft = Offset(center.x - (r - midInset), center.y - (r - midInset))
        for (i in 0 until 4) {
            drawArc(
                color = ReactorBlue.copy(alpha = 0.85f),
                startAngle = innerAngle + i * 90f,
                sweepAngle = 52f,
                useCenter = false,
                topLeft = midTopLeft,
                size = midRect,
                style = Stroke(width = 3f, cap = StrokeCap.Round)
            )
        }

        // Core sphere
        val coreR = r * 0.48f * (pulse + levelBoost)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primaryGlow, ArcCyan, ReactorBlue, DeepCosmos),
                center = Offset(center.x - coreR * 0.22f, center.y - coreR * 0.22f),
                radius = coreR * 1.25f
            ),
            radius = coreR,
            center = center
        )
    }
}
