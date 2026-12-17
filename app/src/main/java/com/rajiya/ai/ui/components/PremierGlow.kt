package com.rajiya.ai.ui.components

import android.graphics.BlurMaskFilter
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

fun Modifier.premierGlow(
    glowColor: Color,
    cornerRadius: Dp = 14.dp,
    enabled: Boolean = true
): Modifier = if (!enabled) this else composed {
    val transition = rememberInfiniteTransition(label = "premier_glow")
    val pulse by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )
    val paint = remember { Paint() }
    this.drawBehind {
        val radiusPx = cornerRadius.toPx()
        val blurPx = 12.dp.toPx()
        drawIntoCanvas { canvas ->
            val frameworkPaint = paint.asFrameworkPaint()
            frameworkPaint.isAntiAlias = true
            frameworkPaint.color = glowColor.copy(alpha = 0.55f * pulse).toArgb()
            frameworkPaint.maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.OUTER)
            canvas.drawRoundRect(
                left = 0f,
                top = 0f,
                right = size.width,
                bottom = size.height,
                radiusX = radiusPx,
                radiusY = radiusPx,
                paint = paint
            )
        }
    }
}

fun Modifier.premierGlowCircle(
    glowColor: Color,
    enabled: Boolean = true
): Modifier = if (!enabled) this else composed {
    val transition = rememberInfiniteTransition(label = "premier_glow_circle")
    val pulse by transition.animateFloat(
        initialValue = 0.48f,
        targetValue = 0.90f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "circle_pulse"
    )
    val paint = remember { Paint() }
    this.drawBehind {
        val radius = size.minDimension / 2f
        val blurPx = 14.dp.toPx()
        drawIntoCanvas { canvas ->
            val frameworkPaint = paint.asFrameworkPaint()
            frameworkPaint.isAntiAlias = true
            frameworkPaint.color = glowColor.copy(alpha = 0.62f * pulse).toArgb()
            frameworkPaint.maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.OUTER)
            canvas.drawCircle(
                center = center,
                radius = radius,
                paint = paint
            )
        }
    }
}
