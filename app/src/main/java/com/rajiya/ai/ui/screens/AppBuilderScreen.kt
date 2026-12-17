package com.rajiya.ai.ui.screens

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.rajiya.ai.data.AppBuilderRepository
import com.rajiya.ai.data.GitHubApkBuilderService
import com.rajiya.ai.data.BuiltAppItem
import com.rajiya.ai.state.RajiyaUiState
import com.rajiya.ai.ui.components.JarvisBackdrop
import com.rajiya.ai.ui.components.premierGlow
import com.rajiya.ai.ui.theme.AmberAlert
import com.rajiya.ai.ui.theme.ArcCyan
import com.rajiya.ai.ui.theme.EmeraldReady
import com.rajiya.ai.ui.theme.HudBorder
import com.rajiya.ai.ui.theme.HudSurface
import com.rajiya.ai.ui.theme.InkPrimary
import com.rajiya.ai.ui.theme.InkSecondary
import com.rajiya.ai.ui.theme.ReactorBlue
import com.rajiya.ai.ui.theme.VoidBlack
import java.io.File

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AppBuilderScreen(
    uiState: RajiyaUiState,
    onBuildApp: (String) -> Unit,
    onBuildApk: (BuiltAppItem) -> Unit,
    onInstallReadyApk: (String) -> Unit,
    onClearApkStatus: () -> Unit,
    onSaveGithubToken: (String) -> Unit,
    onSaveGithubConfig: (String, String) -> Unit = { tk, _ -> onSaveGithubToken(tk) },
    onOpenPreview: (BuiltAppItem) -> Unit,
    onClosePreview: () -> Unit,
    onPublishWeb: (BuiltAppItem) -> Unit = {},
    onClearWebPublishStatus: () -> Unit = {},
    onDeleteApp: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var promptDraft by remember { mutableStateOf("") }
    var ghTokenDraft by remember { mutableStateOf("") }
    var ghRepoDraft by remember(uiState.customBuildRepo) { mutableStateOf(uiState.customBuildRepo) }
    var showGithubConfig by remember { mutableStateOf(false) }
    var showCodeView by remember { mutableStateOf(false) }

    val previewItem = uiState.activePreviewApp

    JarvisBackdrop {
        if (previewItem != null) {
            val htmlSource = remember(previewItem.filePath) {
                runCatching { File(previewItem.filePath).readText(Charsets.UTF_8) }.getOrDefault("")
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(onClick = {
                            showCodeView = false
                            onClosePreview()
                        }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close", tint = ArcCyan)
                        }
                        Column {
                            Text(
                                text = previewItem.title,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = ArcCyan,
                                maxLines = 1
                            )
                            Text(
                                text = "${previewItem.category} • Live Preview",
                                fontSize = 10.sp,
                                color = EmeraldReady
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xFF1A1405),
                            border = BorderStroke(1.dp, AmberAlert),
                            modifier = Modifier
                                .premierGlow(AmberAlert, cornerRadius = 50.dp, enabled = !uiState.isBuildingApk)
                                .clickable(enabled = !uiState.isBuildingApk) {
                                    onBuildApk(previewItem)
                                }
                        ) {
                            Text(
                                text = if (uiState.isBuildingApk) "⏳ APK..." else "📦 APK",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = AmberAlert,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = HudSurface,
                            border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .premierGlow(ArcCyan, cornerRadius = 50.dp)
                                .clickable { showCodeView = !showCodeView }
                        ) {
                            Text(
                                text = if (showCodeView) "▶ Preview" else "</> Code",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = ArcCyan,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xFF092A22),
                            border = BorderStroke(1.dp, EmeraldReady),
                            modifier = Modifier
                                .premierGlow(EmeraldReady, cornerRadius = 50.dp)
                                .clickable {
                                    val (_, msg) = AppBuilderRepository.exportToDownloads(
                                        context,
                                        previewItem.title,
                                        previewItem.filePath
                                    )
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                        ) {
                            Text(
                                text = "⬇ Save",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldReady,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                if (uiState.webPublishStatus.isNotBlank() || uiState.isPublishingWeb) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = HudSurface.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, EmeraldReady.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = uiState.webPublishStatus.ifBlank { "ওয়েবসাইট পাবলিশ হচ্ছে..." },
                            fontSize = 12.sp,
                            color = InkPrimary
                        )
                        if (uiState.publishedWebUrl.isNotBlank()) {
                            Text(
                                text = uiState.publishedWebUrl,
                                fontSize = 11.sp,
                                color = ArcCyan
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                android.content.Intent(
                                                    android.content.Intent.ACTION_VIEW,
                                                    android.net.Uri.parse(uiState.publishedWebUrl)
                                                )
                                            )
                                        }
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, EmeraldReady)
                                ) {
                                    Text("🌐 Open Site", fontSize = 11.sp, color = EmeraldReady)
                                }
                                OutlinedButton(
                                    onClick = onClearWebPublishStatus,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, HudBorder)
                                ) {
                                    Text("Dismiss", fontSize = 11.sp, color = InkSecondary)
                                }
                            }
                        }
                    }
                }
            }

            if (uiState.apkBuildStatus.isNotBlank() || uiState.isBuildingApk) {
                    Spacer(Modifier.height(6.dp))
                    ApkStatusBanner(
                        isBuilding = uiState.isBuildingApk,
                        status = uiState.apkBuildStatus,
                        readyApkPath = uiState.readyApkPath,
                        readyApkTitle = uiState.readyApkTitle,
                        onInstallReadyApk = onInstallReadyApk,
                        onClear = onClearApkStatus
                    )
                }

                Spacer(Modifier.height(8.dp))

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = VoidBlack,
                    border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.55f))
                ) {
                    if (showCodeView) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("HTML / CSS / JS Source", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ArcCyan)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = ArcCyan.copy(alpha = 0.16f),
                                        border = BorderStroke(1.dp, ArcCyan),
                                        modifier = Modifier.clickable {
                                            AppBuilderRepository.shareHtml(context, previewItem.title, previewItem.filePath)
                                        }
                                    ) {
                                        Text(
                                            text = "↗ Share",
                                            fontSize = 11.sp,
                                            color = ArcCyan,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = ArcCyan.copy(alpha = 0.16f),
                                        border = BorderStroke(1.dp, ArcCyan),
                                        modifier = Modifier.clickable {
                                            clipboard.setText(AnnotatedString(htmlSource))
                                            Toast.makeText(context, "Code copied!", Toast.LENGTH_SHORT).show()
                                        }
                                    ) {
                                        Text(
                                            text = "Copy",
                                            fontSize = 11.sp,
                                            color = ArcCyan,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                Text(
                                    text = htmlSource,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = InkPrimary
                                )
                            }
                        }
                    } else {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    settings.allowFileAccess = true
                                    webViewClient = WebViewClient()
                                    webChromeClient = WebChromeClient()
                                    loadDataWithBaseURL("https://sagor.local/", htmlSource, "text/html", "UTF-8", null)
                                }
                            },
                            update = { webView ->
                                webView.loadDataWithBaseURL("https://sagor.local/", htmlSource, "text/html", "UTF-8", null)
                            }
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ArcCyan)
                        }
                        Column {
                            Text(
                                text = "APP & APK STUDIO",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.2.sp,
                                color = ArcCyan
                            )
                            Text(
                                text = "AI, Bots, Gaming Panels & Installable .APKs",
                                fontSize = 11.sp,
                                color = InkSecondary
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (uiState.ownerGithubTokenSaved) EmeraldReady.copy(alpha = 0.14f) else Color(0xFF1A1405),
                        border = BorderStroke(1.dp, if (uiState.ownerGithubTokenSaved) EmeraldReady.copy(alpha = 0.7f) else AmberAlert),
                        modifier = Modifier.clickable { showGithubConfig = !showGithubConfig }
                    ) {
                        Text(
                            text = if (uiState.ownerGithubTokenSaved) "⚙️ GitHub ✓" else "🔑 GitHub",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (uiState.ownerGithubTokenSaved) EmeraldReady else AmberAlert,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                if (!uiState.ownerGithubTokenSaved || showGithubConfig) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF1A1405),
                        border = BorderStroke(1.dp, AmberAlert.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "🔑 .APK বিল্ড করতে GitHub Token ও মেম্বার Repo সেট করুন:",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = AmberAlert
                            )
                            OutlinedTextField(
                                value = ghTokenDraft,
                                onValueChange = { ghTokenDraft = it },
                                placeholder = {
                                    Text(
                                        if (uiState.ownerGithubTokenSaved) "নতুন ghp_... (পরিবর্তন না করলে ফাঁকা রাখুন)" else "ghp_... (repo + workflow পারমিশন)",
                                        fontSize = 11.sp,
                                        color = InkSecondary
                                    )
                                },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = AmberAlert,
                                    unfocusedBorderColor = HudBorder,
                                    focusedTextColor = InkPrimary,
                                    unfocusedTextColor = InkPrimary
                                )
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = ghRepoDraft,
                                    onValueChange = { ghRepoDraft = it },
                                    placeholder = { Text("মেম্বার Repo: username/my-apps (ওনার হলে ফাঁকা)", fontSize = 11.sp, color = InkSecondary) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = AmberAlert,
                                        unfocusedBorderColor = HudBorder,
                                        focusedTextColor = InkPrimary,
                                        unfocusedTextColor = InkPrimary
                                    )
                                )
                                Button(
                                    onClick = {
                                        onSaveGithubConfig(ghTokenDraft, ghRepoDraft)
                                        ghTokenDraft = ""
                                        showGithubConfig = false
                                    },
                                    enabled = ghTokenDraft.isNotBlank() || uiState.ownerGithubTokenSaved,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = AmberAlert,
                                        contentColor = VoidBlack
                                    )
                                ) {
                                    Text("Save", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }

                if (uiState.lastExecutedAction.startsWith("Build failed", ignoreCase = true)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF2B0B0E),
                        border = BorderStroke(1.dp, Color(0xFFFF5252).copy(alpha = 0.8f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "⚠️ ${uiState.lastExecutedAction}",
                            fontSize = 11.sp,
                            color = Color(0xFFFF8A8A),
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }

                if (uiState.apkBuildStatus.isNotBlank() || uiState.isBuildingApk) {
                    ApkStatusBanner(
                        isBuilding = uiState.isBuildingApk,
                        status = uiState.apkBuildStatus,
                        readyApkPath = uiState.readyApkPath,
                        readyApkTitle = uiState.readyApkTitle,
                        onInstallReadyApk = onInstallReadyApk,
                        onClear = onClearApkStatus
                    )
                    Spacer(Modifier.height(8.dp))
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = HudSurface.copy(alpha = 0.90f),
                    border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = promptDraft,
                            onValueChange = { promptDraft = it },
                            placeholder = {
                                Text(
                                    "যেমন: গেমিং প্যানেল, সাগর AI-এর মতো ভয়েস AI, টেলিগ্রাম/ডিসকর্ড বট বা অ্যাপ বানাও...",
                                    fontSize = 12.sp,
                                    color = InkSecondary
                                )
                            },
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ArcCyan,
                                unfocusedBorderColor = HudBorder,
                                focusedTextColor = InkPrimary,
                                unfocusedTextColor = InkPrimary
                            )
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                "🤖 SAGOR AI Clone (Voice+Chat)" to "Build a standalone Jarvis/SAGOR AI-style Holographic Voice & Chat AI web app with an animated glowing cyber Voice Orb, Web Speech API microphone input (Bangla bn-BD and English en-US) + speechSynthesis TTS voice output, a built-in Settings modal to save the user's Gemini API Key in localStorage and call Gemini generateContent API directly, custom AI Name & Persona selector, and persistent chat history.",
                                "🧠 All-AI Studio (Custom AI)" to "Build an All-in-One Custom AI Studio platform where users can switch between or create any type of AI assistant: Coding AI, Study & Exam Tutor AI, Business & Marketing AI, Health & Fitness Advisor AI, Content Writer AI, or Custom Persona AI, powered by Gemini API (with API key saved in localStorage), voice input/output, and prompt presets.",
                                "🤖 Bot Builder (TG/Discord/WA)" to "Build a complete Multi-Platform Bot Builder & Control Studio for Telegram Bots, Discord Bots, WhatsApp Auto-Reply Bots, Customer Support Bots, and Trading Alert Bots — featuring a custom command & auto-reply builder (/start, /help, /menu, custom triggers), a live interactive Bot Chat Simulator, a real Telegram Bot API live message tester (using api.telegram.org/bot<TOKEN>/sendMessage), and 1-click Copy/Export of ready-to-run Python and Node.js bot code.",
                                "🎮 Pro Gaming Panel" to "Build a futuristic neon Cyber Gaming Control Panel (Pro Gaming HUD) with real-time simulated FPS/Ping/Temp gauges, Sensitivity & DPI Pro Calculator (Free Fire, PUBG, CODM, Valorant presets), interactive SVG Custom Crosshair Designer, Game Mode Booster toggles, HUD layout preset saver in localStorage, and Scrim/Clan leaderboard tracker.",
                                "🏪 Play Store (App Store)" to "Build a Play Store-style Public App Store (SAGOR STORE) where the public can search, filter, and download APKs from GitHub store_apps.json, and the Owner can unlock with an Owner Master Key + GitHub Token to upload real .apk files to GitHub Releases.",
                                "🛒 E-Commerce Shop" to "Build a modern dark-themed E-Commerce shopping platform with product cards, add to cart, quantity controls, and checkout summary.",
                                "📊 Business Dashboard" to "Build an interactive SaaS business analytics dashboard platform with KPI cards, revenue chart, recent orders table, and dark mode UI.",
                                "🎓 Learning Portal" to "Build an interactive online course & quiz learning platform with lesson modules, progress tracker, and instant quiz scoring.",
                                "💼 Portfolio Site" to "Build a sleek modern personal portfolio and agency landing page platform with services, project showcase, and contact form.",
                                "🎮 Arcade Game" to "Build a fun, touch-friendly neon Space Shooter / Brick Breaker mini game app with score counter and restart button."
                            ).forEach { (label, tplPrompt) ->
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = VoidBlack.copy(alpha = 0.7f),
                                    border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.55f)),
                                    modifier = Modifier
                                        .premierGlow(ArcCyan, cornerRadius = 50.dp)
                                        .clickable(enabled = !uiState.isBuildingApp) {
                                            onBuildApp(tplPrompt)
                                        }
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ArcCyan,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = {
                                if (promptDraft.isNotBlank()) {
                                    val p = promptDraft
                                    promptDraft = ""
                                    onBuildApp(p)
                                }
                            },
                            enabled = !uiState.isBuildingApp && promptDraft.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .premierGlow(ArcCyan, cornerRadius = 14.dp, enabled = !uiState.isBuildingApp && promptDraft.isNotBlank()),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.3.dp, Brush.horizontalGradient(listOf(ArcCyan, ReactorBlue))),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF0A2436),
                                contentColor = ArcCyan
                            )
                        ) {
                            if (uiState.isBuildingApp) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = ArcCyan)
                                Spacer(Modifier.size(8.dp))
                                Text("Building App / Platform...", fontWeight = FontWeight.Bold)
                            } else {
                                Text("🚀 Build App / Platform Now", fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                Text(
                    text = "MY BUILT APPS & PLATFORMS (${uiState.builtApps.size})",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = InkSecondary
                )

                Spacer(Modifier.height(8.dp))

                if (uiState.builtApps.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = HudSurface.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, HudBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "এখনো কোনো অ্যাপ বা প্লাটফর্ম তৈরি করা হয়নি। উপরের বক্সে লিখুন অথবা টেমপ্লেটে ট্যাপ করুন — এরপর ১ ট্যাপেই .APK বানিয়ে ইনস্টল করতে পারবেন!",
                            fontSize = 12.sp,
                            color = InkSecondary,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(uiState.builtApps, key = { it.id }) { item ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = HudSurface.copy(alpha = 0.88f),
                                border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.45f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(item.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = InkPrimary)
                                            Text("${item.category} • ${item.createdAt}", fontSize = 11.sp, color = InkSecondary)
                                        }
                                        IconButton(onClick = { onDeleteApp(item.id) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = Color(0xFFFF6E6E))
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { onOpenPreview(item) },
                                            modifier = Modifier
                                                .weight(0.9f)
                                                .premierGlow(ArcCyan, cornerRadius = 10.dp),
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, ArcCyan)
                                        ) {
                                            Text("▶ Open", color = ArcCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                        OutlinedButton(
                                            onClick = { onPublishWeb(item) },
                                            enabled = !uiState.isPublishingWeb,
                                            modifier = Modifier
                                                .weight(0.9f)
                                                .premierGlow(EmeraldReady, cornerRadius = 10.dp, enabled = !uiState.isPublishingWeb),
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, EmeraldReady)
                                        ) {
                                            Text(
                                                text = if (uiState.isPublishingWeb) "⏳..." else "🌐 Web",
                                                color = EmeraldReady,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { onBuildApk(item) },
                                            enabled = !uiState.isBuildingApk,
                                            modifier = Modifier
                                                .weight(1.2f)
                                                .premierGlow(AmberAlert, cornerRadius = 10.dp, enabled = !uiState.isBuildingApk),
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, AmberAlert)
                                        ) {
                                            Text(
                                                text = if (uiState.isBuildingApk) "⏳ APK..." else "📦 APK",
                                                color = AmberAlert,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ApkStatusBanner(
    isBuilding: Boolean,
    status: String,
    readyApkPath: String,
    readyApkTitle: String,
    onInstallReadyApk: (String) -> Unit,
    onClear: () -> Unit
) {
    val context = LocalContext.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF0A1D2B),
        border = BorderStroke(1.dp, if (readyApkPath.isNotBlank()) EmeraldReady else ArcCyan),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isBuilding) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = ArcCyan)
                }
                Text(
                    text = status.ifBlank { "APK তৈরি হচ্ছে..." },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = InkPrimary,
                    modifier = Modifier.weight(1f)
                )
                if (!isBuilding) {
                    Text(
                        text = "✕",
                        fontSize = 14.sp,
                        color = InkSecondary,
                        modifier = Modifier
                            .clickable { onClear() }
                            .padding(horizontal = 4.dp)
                    )
                }
            }
            if (readyApkPath.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onInstallReadyApk(readyApkPath) },
                        modifier = Modifier
                            .weight(1.2f)
                            .premierGlow(EmeraldReady, cornerRadius = 10.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldReady,
                            contentColor = VoidBlack
                        )
                    ) {
                        Text("📲 Install APK", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            val (_, msg) = GitHubApkBuilderService.exportApkToDownloads(
                                context,
                                readyApkTitle.ifBlank { "SagorApp" },
                                File(readyApkPath)
                            )
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ArcCyan)
                    ) {
                        Text("⬇ Save", color = ArcCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            GitHubApkBuilderService.shareApk(
                                context,
                                readyApkTitle.ifBlank { "SagorApp" },
                                File(readyApkPath)
                            )
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, AmberAlert)
                    ) {
                        Text("↗ Share", color = AmberAlert, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
