package com.rajiya.ai.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.rajiya.ai.ui.theme.AmberAlert
import com.rajiya.ai.ui.theme.ArcCyan
import com.rajiya.ai.ui.theme.DeepCosmos
import com.rajiya.ai.ui.theme.EmeraldReady
import com.rajiya.ai.ui.theme.HudBorder
import com.rajiya.ai.ui.theme.ReactorBlue
import com.rajiya.ai.ui.theme.VoidBlack

@Composable
fun JarvisBackdrop(content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(DeepCosmos, Color(0xFF0D1433), VoidBlack)
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 72f
            var x = 0f
            while (x < size.width) {
                drawLine(
                    color = HudBorder.copy(alpha = 0.16f),
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = 1f
                )
                x += step
            }
            var y = 0f
            while (y < size.height) {
                drawLine(
                    color = HudBorder.copy(alpha = 0.16f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1f
                )
                y += step
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ReactorBlue.copy(alpha = 0.24f), Color.Transparent),
                    center = Offset(size.width * 0.18f, size.height * 0.16f),
                    radius = size.minDimension * 0.72f
                ),
                radius = size.minDimension * 0.72f,
                center = Offset(size.width * 0.18f, size.height * 0.16f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ArcCyan.copy(alpha = 0.18f), Color.Transparent),
                    center = Offset(size.width * 0.82f, size.height * 0.44f),
                    radius = size.minDimension * 0.68f
                ),
                radius = size.minDimension * 0.68f,
                center = Offset(size.width * 0.82f, size.height * 0.44f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(AmberAlert.copy(alpha = 0.11f), EmeraldReady.copy(alpha = 0.05f), Color.Transparent),
                    center = Offset(size.width * 0.45f, size.height * 0.84f),
                    radius = size.minDimension * 0.62f
                ),
                radius = size.minDimension * 0.62f,
                center = Offset(size.width * 0.45f, size.height * 0.84f)
            )
        }
        content()
    }
}
