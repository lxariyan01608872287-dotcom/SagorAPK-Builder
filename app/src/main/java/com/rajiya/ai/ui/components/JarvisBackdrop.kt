package com.rajiya.ai.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.rajiya.ai.ui.theme.AmberAlert
import com.rajiya.ai.ui.theme.ArcCyan
import com.rajiya.ai.ui.theme.DeepCosmos
import com.rajiya.ai.ui.theme.EmeraldReady
import com.rajiya.ai.ui.theme.HudBorder
import com.rajiya.ai.ui.theme.NeonPink
import com.rajiya.ai.ui.theme.ReactorBlue
import com.rajiya.ai.ui.theme.VoidBlack
import java.io.File

enum class BackdropTheme {
    CYBER_SPECTRUM,
    ROYAL_AURORA,
    OCEAN_NEON,
    CRIMSON_GOLD
}

data class BackdropConfig(
    val themeMode: String = "AUTO",
    val customWallpaperPath: String = ""
)

val LocalBackdropConfig = compositionLocalOf { BackdropConfig() }

@Composable
fun JarvisBackdrop(
    theme: BackdropTheme = BackdropTheme.CYBER_SPECTRUM,
    content: @Composable BoxScope.() -> Unit
) {
    val cfg = LocalBackdropConfig.current
    val effectiveTheme = when (cfg.themeMode) {
        "ROYAL_AURORA" -> BackdropTheme.ROYAL_AURORA
        "OCEAN_NEON" -> BackdropTheme.OCEAN_NEON
        "CRIMSON_GOLD" -> BackdropTheme.CRIMSON_GOLD
        "CYBER_SPECTRUM" -> BackdropTheme.CYBER_SPECTRUM
        else -> theme
    }

    val wallpaperBitmap = remember(cfg.customWallpaperPath) {
        val p = cfg.customWallpaperPath.trim()
        if (p.isNotBlank() && File(p).exists()) {
            runCatching { BitmapFactory.decodeFile(p)?.asImageBitmap() }.getOrNull()
        } else {
            null
        }
    }

    val bgColors = when (effectiveTheme) {
        BackdropTheme.ROYAL_AURORA -> listOf(Color(0xFF1C0C42), Color(0xFF0E133A), Color(0xFF050714))
        BackdropTheme.OCEAN_NEON -> listOf(Color(0xFF062C33), Color(0xFF081933), Color(0xFF040914))
        BackdropTheme.CRIMSON_GOLD -> listOf(Color(0xFF330A26), Color(0xFF1A0B2B), Color(0xFF070612))
        BackdropTheme.CYBER_SPECTRUM -> listOf(Color(0xFF280B1C), Color(0xFF170814), VoidBlack)
    }
    val orb1 = when (effectiveTheme) {
        BackdropTheme.ROYAL_AURORA -> ReactorBlue.copy(alpha = 0.30f)
        BackdropTheme.OCEAN_NEON -> EmeraldReady.copy(alpha = 0.24f)
        BackdropTheme.CRIMSON_GOLD -> NeonPink.copy(alpha = 0.26f)
        BackdropTheme.CYBER_SPECTRUM -> ReactorBlue.copy(alpha = 0.24f)
    }
    val orb2 = when (effectiveTheme) {
        BackdropTheme.ROYAL_AURORA -> ArcCyan.copy(alpha = 0.22f)
        BackdropTheme.OCEAN_NEON -> ArcCyan.copy(alpha = 0.24f)
        BackdropTheme.CRIMSON_GOLD -> AmberAlert.copy(alpha = 0.22f)
        BackdropTheme.CYBER_SPECTRUM -> ArcCyan.copy(alpha = 0.18f)
    }
    val orb3 = when (effectiveTheme) {
        BackdropTheme.ROYAL_AURORA -> NeonPink.copy(alpha = 0.14f)
        BackdropTheme.OCEAN_NEON -> ReactorBlue.copy(alpha = 0.16f)
        BackdropTheme.CRIMSON_GOLD -> ReactorBlue.copy(alpha = 0.16f)
        BackdropTheme.CYBER_SPECTRUM -> AmberAlert.copy(alpha = 0.11f)
    }
    val gridColor = when (effectiveTheme) {
        BackdropTheme.ROYAL_AURORA -> ReactorBlue.copy(alpha = 0.18f)
        BackdropTheme.OCEAN_NEON -> ArcCyan.copy(alpha = 0.16f)
        BackdropTheme.CRIMSON_GOLD -> NeonPink.copy(alpha = 0.15f)
        BackdropTheme.CYBER_SPECTRUM -> NeonPink.copy(alpha = 0.10f)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(colors = bgColors))
    ) {
        if (wallpaperBitmap != null) {
            Image(
                bitmap = wallpaperBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xAD050714))
            )
        }
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 72f
            var x = 0f
            while (x < size.width) {
                drawLine(
                    color = gridColor,
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = 1f
                )
                x += step
            }
            var y = 0f
            while (y < size.height) {
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1f
                )
                y += step
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(orb1, Color.Transparent),
                    center = Offset(size.width * 0.18f, size.height * 0.16f),
                    radius = size.minDimension * 0.74f
                ),
                radius = size.minDimension * 0.74f,
                center = Offset(size.width * 0.18f, size.height * 0.16f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(orb2, Color.Transparent),
                    center = Offset(size.width * 0.84f, size.height * 0.45f),
                    radius = size.minDimension * 0.70f
                ),
                radius = size.minDimension * 0.70f,
                center = Offset(size.width * 0.84f, size.height * 0.45f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(orb3, Color.Transparent),
                    center = Offset(size.width * 0.42f, size.height * 0.85f),
                    radius = size.minDimension * 0.65f
                ),
                radius = size.minDimension * 0.65f,
                center = Offset(size.width * 0.42f, size.height * 0.85f)
            )
        }
        content()
    }
}
