package com.rajiya.ai.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.rememberCoroutineScope
import com.rajiya.ai.data.AppUpdateChecker
import kotlinx.coroutines.launch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import android.speech.tts.TextToSpeech
import com.rajiya.ai.data.BroadcastService
import com.rajiya.ai.data.ToolsStorage
import com.rajiya.ai.overlay.FloatingOrbService
import java.util.Locale
import com.rajiya.ai.state.AiConnectionStatus
import com.rajiya.ai.state.RajiyaUiState
import com.rajiya.ai.ui.components.BackdropTheme
import com.rajiya.ai.ui.components.JarvisBackdrop
import com.rajiya.ai.ui.components.premierGlow
import com.rajiya.ai.ui.components.premierGlowCircle
import com.rajiya.ai.ui.components.RajiyaCoreOrb
import com.rajiya.ai.ui.components.WaveVisualizer
import com.rajiya.ai.ui.theme.AmberAlert
import com.rajiya.ai.ui.theme.ArcCyan
import com.rajiya.ai.ui.theme.EmeraldReady
import com.rajiya.ai.ui.theme.HudBorder
import com.rajiya.ai.ui.theme.HudSurface
import com.rajiya.ai.ui.theme.InkPrimary
import com.rajiya.ai.ui.theme.InkSecondary
import com.rajiya.ai.ui.theme.ReactorBlue
import com.rajiya.ai.ui.theme.VoidBlack

@Composable
fun HomeScreen(
    uiState: RajiyaUiState,
    onOpenVoice: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenMemory: () -> Unit,
    onOpenAppStudio: () -> Unit = {},
    onOpenToolsHub: () -> Unit = {},
    onOpenAbout: () -> Unit,
    onQuickPrompt: (String) -> Unit = {},
    onDismissUpdate: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var orbActive by remember { mutableStateOf(FloatingOrbService.isRunning) }
    var liveOfferBanner by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        liveOfferBanner = BroadcastService.fetchBroadcast()
    }
    LaunchedEffect(Unit) {
        if (ToolsStorage.isVoiceWelcomeEnabled(context)) {
            val userName = ToolsStorage.getWelcomeName(context)
            var tts: TextToSpeech? = null
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.language = Locale("bn", "BD")
                    tts?.speak("আসসালামু আলাইকুম $userName, আজ কীভাবে সাহায্য করতে পারি?", TextToSpeech.QUEUE_FLUSH, null, "welcome_tts")
                }
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                orbActive = FloatingOrbService.isRunning
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    JarvisBackdrop(theme = BackdropTheme.ROYAL_AURORA) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    val installedVer = remember(context) {
                        runCatching {
                            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "2.6.8"
                        }.getOrDefault("2.6.8")
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "SAGOR AI",
                            style = MaterialTheme.typography.headlineLarge,
                            color = ArcCyan
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = HudSurface.copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = "v$installedVer",
                                style = MaterialTheme.typography.labelSmall,
                                color = ArcCyan,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    ConnectionBadge(status = uiState.connectionStatus)
                }

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(HudSurface.copy(alpha = 0.8f))
                        .border(1.dp, HudBorder, CircleShape)
                        .clickable(onClick = onOpenAbout),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = "About SAGOR AI",
                        tint = ArcCyan,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (liveOfferBanner.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF281808).copy(alpha = 0.94f),
                    border = BorderStroke(1.2.dp, AmberAlert),
                    modifier = Modifier
                        .fillMaxWidth()
                        .premierGlow(AmberAlert, cornerRadius = 14.dp)
                        .clickable { onOpenToolsHub() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "📢 $liveOfferBanner",
                            color = AmberAlert,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = " ✕",
                            color = InkSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clickable { liveOfferBanner = "" }
                                .padding(start = 8.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onOpenVoice),
                contentAlignment = Alignment.Center
            ) {
                RajiyaCoreOrb(orbSize = 230.dp)
            }

            Spacer(Modifier.height(20.dp))

            Text(
                text = uiState.voiceState.label,
                style = MaterialTheme.typography.titleMedium,
                color = InkPrimary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = uiState.statusDetail,
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(22.dp))
            WaveVisualizer()
            Spacer(Modifier.height(16.dp))
            val memCount = uiState.personalMemories.size + uiState.dailyRoutines.size
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = HudSurface.copy(alpha = 0.82f),
                    border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .premierGlow(ArcCyan, cornerRadius = 50.dp)
                        .clickable(onClick = onOpenMemory)
                ) {
                    Text(
                        text = if (memCount > 0) "MEMORY ($memCount)" else "MEMORY & ROUTINE",
                        style = MaterialTheme.typography.labelSmall,
                        color = ArcCyan,
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (orbActive) EmeraldReady.copy(alpha = 0.18f) else HudSurface.copy(alpha = 0.82f),
                    border = BorderStroke(
                        1.dp,
                        if (orbActive) EmeraldReady else ArcCyan.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .premierGlow(if (orbActive) EmeraldReady else ArcCyan, cornerRadius = 50.dp)
                        .clickable {
                        if (!Settings.canDrawOverlays(context)) {
                            Toast.makeText(
                                context,
                                "Allow 'Display over other apps' for SAGOR AI",
                                Toast.LENGTH_LONG
                            ).show()
                            val intent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            )
                            context.startActivity(intent)
                        } else if (orbActive) {
                            FloatingOrbService.stop(context)
                            orbActive = false
                        } else {
                            FloatingOrbService.start(context)
                            orbActive = true
                        }
                    }
                ) {
                    Text(
                        text = if (orbActive) "FLOATING ORB: ON" else "FLOATING ORB: OFF",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (orbActive) EmeraldReady else ArcCyan,
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xFF0A2436),
                    border = BorderStroke(1.2.dp, Brush.horizontalGradient(listOf(ArcCyan, EmeraldReady))),
                    modifier = Modifier
                        .premierGlow(ArcCyan, cornerRadius = 50.dp)
                        .clickable(onClick = onOpenAppStudio)
                ) {
                    Text(
                        text = "🚀 APP STUDIO (${uiState.builtApps.size})",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = ArcCyan,
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xFF281808),
                    border = BorderStroke(1.2.dp, Brush.horizontalGradient(listOf(AmberAlert, ArcCyan))),
                    modifier = Modifier
                        .premierGlow(AmberAlert, cornerRadius = 50.dp)
                        .clickable(onClick = onOpenToolsHub)
                ) {
                    Text(
                        text = "⚡ TOOLS HUB (44+)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = AmberAlert,
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
            ) {
                listOf(
                    "🎨 লোগো" to "একটি আকর্ষণীয় আধুনিক 3D লোগো বানিয়ে দাও",
                    "🖼️ ছবি" to "একটি সুন্দর প্রকৃতির দৃশ্য তৈরি করে দাও",
                    "🌐 অনুবাদ" to "বাংলা থেকে ইংরেজি অনুবাদ করতে সাহায্য করো",
                    "💡 আইডিয়া" to "নতুন একটি লাভজনক অনলাইন বিজনেস আইডিয়া দাও"
                ).forEach { (label, prompt) ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = HudSurface.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.45f)),
                        modifier = Modifier.clickable { onQuickPrompt(prompt) }
                    ) {
                        Text(
                            text = label,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = InkPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.weight(1f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                HudActionCircle(
                    icon = Icons.Filled.Email,
                    label = "CHAT",
                    onClick = onOpenChat
                )
                VoiceActivationOrbButton(onClick = onOpenVoice)
                HudActionCircle(
                    icon = Icons.Filled.Settings,
                    label = "SETTINGS",
                    onClick = onOpenSettings
                )
            }
        }

        val updateInfo = uiState.availableUpdate
        if (updateInfo != null) {
            val updateScope = rememberCoroutineScope()
            var isDownloadingUpdate by remember { mutableStateOf(false) }
            var downloadPct by remember { mutableStateOf(0) }
            var downloadError by remember { mutableStateOf<String?>(null) }

            AlertDialog(
                onDismissRequest = { if (!isDownloadingUpdate) onDismissUpdate() },
                containerColor = HudSurface,
                titleContentColor = ArcCyan,
                textContentColor = InkPrimary,
                title = {
                    Text(
                        text = "New Update Available",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = ArcCyan
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "SAGOR AI v${updateInfo.versionName}",
                            style = MaterialTheme.typography.titleMedium,
                            color = EmeraldReady
                        )
                        Text(
                            text = updateInfo.notes.ifBlank {
                                "A new version of SAGOR AI is ready to download and install."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary
                        )
                        if (isDownloadingUpdate) {
                            Spacer(Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { (downloadPct / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth(),
                                color = ArcCyan,
                                trackColor = HudBorder.copy(alpha = 0.4f)
                            )
                            Text(
                                text = "Downloading update... $downloadPct%",
                                style = MaterialTheme.typography.labelMedium,
                                color = ArcCyan
                            )
                        }
                        if (!downloadError.isNullOrBlank()) {
                            Text(
                                text = downloadError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = AmberAlert
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = !isDownloadingUpdate,
                        onClick = {
                            downloadError = null
                            isDownloadingUpdate = true
                            downloadPct = 0
                            updateScope.launch {
                                val res = AppUpdateChecker.downloadAndInstallUpdate(
                                    context = context,
                                    apkUrl = updateInfo.apkUrl,
                                    onProgress = { pct -> downloadPct = pct }
                                )
                                isDownloadingUpdate = false
                                res.onSuccess {
                                    onDismissUpdate()
                                }.onFailure { err ->
                                    downloadError = err.message ?: "Download failed"
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ArcCyan,
                            contentColor = VoidBlack
                        )
                    ) {
                        Text("Download Update", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismissUpdate) {
                        Text("Later", color = InkSecondary)
                    }
                }
            )
        }
    }
}

@Composable
private fun ConnectionBadge(status: AiConnectionStatus) {
    val dotColor = when (status) {
        AiConnectionStatus.READY -> EmeraldReady
        AiConnectionStatus.API_KEY_REQUIRED -> AmberAlert
        AiConnectionStatus.CONNECTING -> ArcCyan
        AiConnectionStatus.ERROR -> Color(0xFFFF5252)
        AiConnectionStatus.DISCONNECTED -> InkSecondary
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = HudSurface.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, HudBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = status.label,
                style = MaterialTheme.typography.labelSmall,
                color = InkSecondary
            )
        }
    }
}

@Composable
private fun VoiceActivationOrbButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(86.dp)
            .premierGlowCircle(ArcCyan)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(ArcCyan, ReactorBlue)))
            .border(2.dp, InkPrimary.copy(alpha = 0.45f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.PlayArrow,
            contentDescription = "Activate Voice Assistant",
            tint = VoidBlack,
            modifier = Modifier.size(38.dp)
        )
    }
}

@Composable
private fun HudActionCircle(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .premierGlowCircle(ArcCyan)
                .clip(CircleShape)
                .background(HudSurface.copy(alpha = 0.85f))
                .border(1.dp, ArcCyan.copy(alpha = 0.45f), CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = ArcCyan,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = InkSecondary
        )
    }
}
