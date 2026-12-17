package com.rajiya.ai.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.rajiya.ai.state.RajiyaUiState
import com.rajiya.ai.state.VoiceSessionState
import com.rajiya.ai.ui.components.JarvisBackdrop
import com.rajiya.ai.ui.components.premierGlow
import com.rajiya.ai.ui.components.premierGlowCircle
import com.rajiya.ai.ui.components.RajiyaCoreOrb
import com.rajiya.ai.ui.components.WaveVisualizer
import com.rajiya.ai.ui.theme.AmberAlert
import com.rajiya.ai.ui.theme.ArcCyan
import com.rajiya.ai.ui.theme.EmeraldReady
import com.rajiya.ai.ui.theme.HoloTeal
import com.rajiya.ai.ui.theme.HudBorder
import com.rajiya.ai.ui.theme.HudSurface
import com.rajiya.ai.ui.theme.InkPrimary
import com.rajiya.ai.ui.theme.InkSecondary
import com.rajiya.ai.ui.theme.ReactorBlue
import com.rajiya.ai.ui.theme.VoidBlack

@Composable
fun VoiceScreen(
    uiState: RajiyaUiState,
    onStartLiveSession: () -> Unit,
    onStopLiveSession: () -> Unit,
    onToggleScreenShare: () -> Unit,
    onToggleTranslatorMode: () -> Unit = {},
    onSelectTranslatorLang: (String) -> Unit = {},
    onToggleAutoReadNotif: () -> Unit = {},
    onToggleWakeWord: () -> Unit = {},
    onInterruptSpeaking: () -> Unit,
    onClearError: () -> Unit,
    onAppBackgrounded: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionDeniedOnce by remember { mutableStateOf(false) }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission = granted
        if (granted) {
            permissionDeniedOnce = false
            onClearError()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            onStartLiveSession()
        } else {
            permissionDeniedOnce = true
        }
    }

// Background mode enabled via LiveVoiceForegroundService

    val isSessionActive = uiState.voiceState == VoiceSessionState.CONNECTING ||
        uiState.voiceState == VoiceSessionState.LISTENING ||
        uiState.voiceState == VoiceSessionState.THINKING ||
        uiState.voiceState == VoiceSessionState.SPEAKING

    JarvisBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = ArcCyan
                        )
                    }
                    Column {
                        Text(
                            text = "SAGOR LIVE VOICE",
                            style = MaterialTheme.typography.titleMedium,
                            color = ArcCyan
                        )
                        Text(
                            text = "${uiState.selectedLiveModel} • ${uiState.selectedVoiceName}",
                            fontSize = 11.sp,
                            color = InkSecondary
                        )
                    }
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = "Settings",
                        tint = ArcCyan
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Voice State Pill + Screen Vision Toggle
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VoiceStatePill(uiState.voiceState)
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (uiState.isScreenShareEnabled) EmeraldReady.copy(alpha = 0.16f) else HudSurface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, if (uiState.isScreenShareEnabled) EmeraldReady else HudBorder),
                    modifier = Modifier
                        .premierGlow(if (uiState.isScreenShareEnabled) EmeraldReady else ArcCyan, cornerRadius = 50.dp)
                        .clickable { onToggleScreenShare() }
                ) {
                    Text(
                        text = if (uiState.isScreenShareEnabled) "👁 Screen ON" else "👁 Screen OFF",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (uiState.isScreenShareEnabled) EmeraldReady else InkSecondary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (uiState.isTranslatorMode) ArcCyan.copy(alpha = 0.2f) else HudSurface,
                    border = BorderStroke(1.dp, if (uiState.isTranslatorMode) ArcCyan else HudBorder),
                    modifier = Modifier
                        .premierGlow(ArcCyan, cornerRadius = 50.dp)
                        .clickable { onToggleTranslatorMode() }
                ) {
                    Text(
                        text = if (uiState.isTranslatorMode) "🌐 Translate: ${uiState.translatorTargetLang}" else "🌐 Translate OFF",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (uiState.isTranslatorMode) ArcCyan else InkSecondary,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                    )
                }

                if (uiState.isTranslatorMode) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = HudSurface,
                        border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.6f)),
                        modifier = Modifier.clickable {
                            val langs = listOf("English", "Arabic", "Hindi", "Malay")
                            val nextIdx = (langs.indexOf(uiState.translatorTargetLang) + 1) % langs.size
                            onSelectTranslatorLang(langs[nextIdx])
                        }
                    ) {
                        Text(
                            text = "↻ Lang",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ArcCyan,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (uiState.isAutoReadNotifEnabled) EmeraldReady.copy(alpha = 0.18f) else HudSurface,
                    border = BorderStroke(1.dp, if (uiState.isAutoReadNotifEnabled) EmeraldReady else HudBorder),
                    modifier = Modifier
                        .premierGlow(if (uiState.isAutoReadNotifEnabled) EmeraldReady else ArcCyan, cornerRadius = 50.dp)
                        .clickable { onToggleAutoReadNotif() }
                ) {
                    Text(
                        text = if (uiState.isAutoReadNotifEnabled) "🔔 Notif ON" else "🔔 Notif OFF",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (uiState.isAutoReadNotifEnabled) EmeraldReady else InkSecondary,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (uiState.isWakeWordEnabled) ArcCyan.copy(alpha = 0.22f) else HudSurface,
                    border = BorderStroke(
                        1.dp,
                        Brush.horizontalGradient(
                            if (uiState.isWakeWordEnabled) listOf(ArcCyan, EmeraldReady) else listOf(HudBorder, ArcCyan.copy(alpha = 0.4f))
                        )
                    ),
                    modifier = Modifier
                        .premierGlow(if (uiState.isWakeWordEnabled) EmeraldReady else ArcCyan, cornerRadius = 50.dp)
                        .clickable { onToggleWakeWord() }
                ) {
                    Text(
                        text = if (uiState.isWakeWordEnabled) "🎙 Hey Sagor ON" else "🎙 Hey Sagor OFF",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (uiState.isWakeWordEnabled) ArcCyan else InkSecondary,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                    )
                }
            }

            if (isSessionActive) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Background Mode Ready • You can minimize the app",
                    fontSize = 11.sp,
                    color = EmeraldReady
                )
            }

            if (uiState.lastExecutedAction.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = EmeraldReady.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, EmeraldReady.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = "⚡ ${uiState.lastExecutedAction}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = EmeraldReady,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }

            Spacer(Modifier.weight(0.6f))

            // Central Orb
            RajiyaCoreOrb(
                orbSize = 200.dp,
                voiceState = uiState.voiceState,
                audioLevel = uiState.voiceAudioLevel
            )

            Spacer(Modifier.height(14.dp))

            WaveVisualizer(
                voiceState = uiState.voiceState,
                audioLevel = uiState.voiceAudioLevel
            )

            Spacer(Modifier.height(14.dp))

            // Live Transcript / Permission / Error Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (uiState.savedApiKey.isBlank()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = HudSurface.copy(alpha = 0.9f),
                        border = BorderStroke(1.dp, AmberAlert.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Gemini API Key Required",
                                fontWeight = FontWeight.Bold,
                                color = AmberAlert,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "Add your free Gemini API key in Settings before starting a live voice conversation.",
                                color = InkSecondary,
                                fontSize = 12.sp
                            )
                            Button(
                                onClick = onOpenSettings,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ArcCyan,
                                    contentColor = VoidBlack
                                ),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Open Settings", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else if (!hasAudioPermission) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = HudSurface.copy(alpha = 0.9f),
                        border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Microphone Permission Needed",
                                fontWeight = FontWeight.Bold,
                                color = ArcCyan,
                                fontSize = 14.sp
                            )
                            Text(
                                text = if (permissionDeniedOnce) {
                                    "Microphone access was denied. Grant RECORD_AUDIO permission to talk live with SAGOR, or use Text Chat."
                                } else {
                                    "SAGOR needs microphone access to listen continuously during a live voice session."
                                },
                                color = InkSecondary,
                                fontSize = 12.sp
                            )
                            Button(
                                onClick = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ArcCyan,
                                    contentColor = VoidBlack
                                ),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Allow Microphone", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                if (uiState.voiceError.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF2B1218).copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, Color(0xFFFF6E6E).copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = uiState.voiceError,
                                color = Color(0xFFFFB4B4),
                                fontSize = 12.sp
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        onClearError()
                                        if (hasAudioPermission) {
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            onStartLiveSession()
                                        } else {
                                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, ArcCyan)
                                ) {
                                    Text("Retry Live", color = ArcCyan, fontSize = 12.sp)
                                }
                                OutlinedButton(
                                    onClick = {
                                        onStopLiveSession()
                                        onOpenChat()
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, HudBorder)
                                ) {
                                    Text("Use Text Chat", color = InkPrimary, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                // Live Transcript Box
                if (uiState.voiceInputTranscript.isNotBlank() || uiState.voiceOutputTranscript.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = HudSurface.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, HudBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (uiState.voiceInputTranscript.isNotBlank()) {
                                Text(
                                    text = "You: ${uiState.voiceInputTranscript}",
                                    color = InkSecondary,
                                    fontSize = 12.sp
                                )
                            }
                            if (uiState.voiceOutputTranscript.isNotBlank()) {
                                Text(
                                    text = "SAGOR: ${uiState.voiceOutputTranscript}",
                                    color = InkPrimary,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                } else if (uiState.voiceError.isBlank() && hasAudioPermission && uiState.savedApiKey.isNotBlank()) {
                    Text(
                        text = if (isSessionActive) {
                            "Speak naturally in Bangla, English, or Banglish. You can interrupt SAGOR anytime."
                        } else {
                            "Tap the microphone orb below to start a real-time two-way voice conversation."
                        },
                        color = InkSecondary,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Controls Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onInterruptSpeaking,
                    enabled = uiState.voiceState == VoiceSessionState.SPEAKING,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(
                        1.dp,
                        if (uiState.voiceState == VoiceSessionState.SPEAKING) AmberAlert else HudBorder
                    )
                ) {
                    Text(
                        text = "Stop Speaking",
                        color = if (uiState.voiceState == VoiceSessionState.SPEAKING) AmberAlert else InkSecondary,
                        fontSize = 12.sp
                    )
                }

                // Main Start / End Live Session Orb Button
                Box(
                    modifier = Modifier
                        .size(78.dp)
                        .premierGlowCircle(if (isSessionActive) Color(0xFFFF5252) else ArcCyan)
                        .clip(CircleShape)
                        .background(
                            if (isSessionActive) {
                                Brush.linearGradient(listOf(Color(0xFFFF5252), Color(0xFFD50000)))
                            } else {
                                Brush.linearGradient(listOf(ArcCyan, ReactorBlue))
                            }
                        )
                        .border(2.dp, InkPrimary.copy(alpha = 0.45f), CircleShape)
                        .clickable {
                            if (isSessionActive) {
                                onStopLiveSession()
                            } else if (uiState.savedApiKey.isBlank()) {
                                onOpenSettings()
                            } else if (hasAudioPermission) {
                                onClearError()
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            onStartLiveSession()
                            } else {
                                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (isSessionActive) {
                        StopSquareIcon(color = InkPrimary)
                    } else {
                        MicCanvasIcon(color = VoidBlack)
                    }
                }

                OutlinedButton(
                    onClick = {
                        onStopLiveSession()
                        onOpenChat()
                    },
                    modifier = Modifier.premierGlow(ArcCyan, cornerRadius = 50.dp),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.65f))
                ) {
                    Text("Text Chat", color = ArcCyan, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun VoiceStatePill(state: VoiceSessionState) {
    val color = when (state) {
        VoiceSessionState.LISTENING -> EmeraldReady
        VoiceSessionState.SPEAKING -> HoloTeal
        VoiceSessionState.CONNECTING, VoiceSessionState.THINKING -> AmberAlert
        VoiceSessionState.DISCONNECTED -> Color(0xFFFF5252)
        VoiceSessionState.STANDBY -> ArcCyan
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = HudSurface.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.65f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = state.label,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun MicCanvasIcon(color: Color) {
    Canvas(modifier = Modifier.size(30.dp)) {
        val w = size.width
        val h = size.height
        val capsuleW = w * 0.36f
        val capsuleH = h * 0.48f
        val capsuleLeft = (w - capsuleW) / 2f
        drawRoundRect(
            color = color,
            topLeft = Offset(capsuleLeft, h * 0.1f),
            size = Size(capsuleW, capsuleH),
            cornerRadius = CornerRadius(capsuleW / 2f, capsuleW / 2f)
        )
        drawArc(
            color = color,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.22f, h * 0.28f),
            size = Size(w * 0.56f, h * 0.44f),
            style = Stroke(width = 3.2f, cap = StrokeCap.Round)
        )
        drawLine(
            color = color,
            start = Offset(w / 2f, h * 0.72f),
            end = Offset(w / 2f, h * 0.88f),
            strokeWidth = 3.2f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(w * 0.34f, h * 0.88f),
            end = Offset(w * 0.66f, h * 0.88f),
            strokeWidth = 3.2f,
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun StopSquareIcon(color: Color) {
    Canvas(modifier = Modifier.size(24.dp)) {
        drawRoundRect(
            color = color,
            topLeft = Offset(size.width * 0.12f, size.height * 0.12f),
            size = Size(size.width * 0.76f, size.height * 0.76f),
            cornerRadius = CornerRadius(6f, 6f)
        )
    }
}
