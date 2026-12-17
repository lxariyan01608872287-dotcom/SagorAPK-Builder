package com.rajiya.ai.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rajiya.ai.ui.components.JarvisBackdrop
import com.rajiya.ai.ui.components.RajiyaCoreOrb
import com.rajiya.ai.ui.theme.ArcCyan
import com.rajiya.ai.ui.theme.HudBorder
import com.rajiya.ai.ui.theme.HudSurface
import com.rajiya.ai.ui.theme.InkPrimary
import com.rajiya.ai.ui.theme.InkSecondary

@Composable
fun AboutScreen(onBack: () -> Unit) {
    JarvisBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = ArcCyan
                    )
                }
                Text(
                    text = "ABOUT SAGOR AI",
                    style = MaterialTheme.typography.titleMedium,
                    color = ArcCyan
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                RajiyaCoreOrb(orbSize = 140.dp)
                Text(
                    text = "SAGOR AI",
                    style = MaterialTheme.typography.headlineLarge,
                    color = ArcCyan
                )
                Text(
                    text = "Version 1.0.0 • Personal Jarvis Assistant",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkSecondary
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = HudSurface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, HudBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "SAGOR is a personal Jarvis-style AI assistant built for natural text and real-time voice conversations in Bangla, English, and Banglish.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(16.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = HudSurface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, HudBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "CORE CAPABILITIES",
                            style = MaterialTheme.typography.labelSmall,
                            color = ArcCyan
                        )
                        FeatureLine("Real-time two-way Live Voice via Gemini Live WebSocket")
                        FeatureLine("Multi-turn Text Chat with local history & voice-to-text")
                        FeatureLine("Dynamic model discovery & customizable SAGOR voice")
                        FeatureLine("On-device EncryptedSharedPreferences API key storage")
                    }
                }
            }
        }
    }
}

@Composable
private fun FeatureLine(text: String) {
    Text(
        text = "• $text",
        fontSize = 12.sp,
        fontWeight = FontWeight.Normal,
        color = InkSecondary
    )
}
