package com.rajiya.ai.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.rajiya.ai.state.VoiceSessionState
import com.rajiya.ai.ui.theme.ArcCyan
import com.rajiya.ai.ui.theme.CyberGold
import com.rajiya.ai.ui.theme.EmeraldReady
import com.rajiya.ai.ui.theme.HoloTeal
import com.rajiya.ai.ui.theme.ReactorBlue
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun WaveVisualizer(
    voiceState: VoiceSessionState = VoiceSessionState.STANDBY,
    audioLevel: Float = 0f,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "sadiya_wave")
    val duration = when (voiceState) {
        VoiceSessionState.SPEAKING -> 900
        VoiceSessionState.LISTENING -> 1200
        else -> 1800
    }
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(duration, easing = LinearEasing)),
        label = "phase"
    )

    val activeColor = when (voiceState) {
        VoiceSessionState.LISTENING -> EmeraldReady
        VoiceSessionState.SPEAKING -> CyberGold
        else -> ArcCyan
    }

    val ampScale = when (voiceState) {
        VoiceSessionState.LISTENING -> (0.35f + audioLevel * 0.95f).coerceIn(0.28f, 1.15f)
        VoiceSessionState.SPEAKING -> 0.95f
        VoiceSessionState.CONNECTING, VoiceSessionState.THINKING -> 0.55f
        else -> 0.35f
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth(0.78f)
            .height(38.dp)
    ) {
        val count = 25
        val slot = size.width / count
        val barWidth = slot * 0.42f
        val midY = size.height / 2f

        for (i in 0 until count) {
            val centerFactor = 1f - abs(i - count / 2f) / (count / 2f)
            val wave = (sin(phase + i * 0.62f) + 1f) / 2f
            val h = (6f + wave * size.height * 0.82f * ampScale * (0.32f + centerFactor * 0.68f))
                .coerceAtMost(size.height)
            val x = i * slot + (slot - barWidth) / 2f
            val color = when {
                i % 3 == 0 -> HoloTeal
                i % 2 == 0 -> activeColor
                else -> ReactorBlue
            }
            drawRoundRect(
                color = color.copy(alpha = 0.90f),
                topLeft = Offset(x, midY - h / 2f),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
