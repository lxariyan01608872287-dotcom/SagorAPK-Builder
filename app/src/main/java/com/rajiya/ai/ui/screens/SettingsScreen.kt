package com.rajiya.ai.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.rajiya.ai.data.AdManager
import com.rajiya.ai.data.SecureSettingsRepository
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.rajiya.ai.accessibility.RajiyaAccessibilityService
import com.rajiya.ai.data.ContactsHelper
import com.rajiya.ai.notifications.RajiyaNotificationListenerService
import com.rajiya.ai.overlay.FloatingOrbService
import com.rajiya.ai.state.AiConnectionStatus
import com.rajiya.ai.state.RajiyaUiState
import com.rajiya.ai.ui.components.BackdropTheme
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

private const val GEMINI_API_KEY_URL = "https://aistudio.google.com/app/apikey"

@Composable
fun SettingsScreen(
    uiState: RajiyaUiState,
    onSaveApiKey: (String) -> Unit,
    onTestConnection: (String) -> Unit,
    onSelectModel: (String) -> Unit,
    onSelectLiveModel: (String) -> Unit,
    onSelectVoiceName: (String) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onClearChatHistory: () -> Unit,
    onOpenAbout: () -> Unit,
    onSaveOwnerGithubToken: (String) -> Unit = {},
    onLoadOwnerLicenses: () -> Unit = {},
    onCreateOwnerLicense: (String, Int) -> Unit = { _, _ -> },
    onToggleOwnerLicense: (String) -> Unit = {},
    onDeleteOwnerLicense: (String) -> Unit = {},
    onActivateLicense: (String) -> Unit = {},
    onToggleWakeWord: () -> Unit = {},
    onSaveBackupApiKeys: (String, String) -> Unit = { _, _ -> },
    onSaveHfToken: (String) -> Unit = {},
    onSaveThemeMode: (String) -> Unit = {},
    onPickGalleryWallpaper: (Uri) -> Unit = {},
    onClearWallpaper: () -> Unit = {},
    onSaveAdMobConfig: (String, Boolean) -> Unit = { _, _ -> },
    onToggleAutoRotateKeys: (Boolean) -> Unit = {},
    onSaveTelegramConfig: (String, String) -> Unit = { _, _ -> },
    onTestTelegramReport: (String, String) -> Unit = { _, _ -> },
    onSyncTelegramToCloud: (String, String) -> Unit = { _, _ -> },
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var apiKeyInput by remember(uiState.savedApiKey) { mutableStateOf(uiState.savedApiKey) }
    var showKey by remember { mutableStateOf(false) }
    var showBackupKeys by remember { mutableStateOf(false) }
    var backupKey1Input by remember(uiState.backupApiKey1) { mutableStateOf(uiState.backupApiKey1) }
    var backupKey2Input by remember(uiState.backupApiKey2) { mutableStateOf(uiState.backupApiKey2) }
    var hfTokenInput by remember(uiState.hfToken) { mutableStateOf(uiState.hfToken) }
    var adUnitInput by remember(uiState.adMobRewardedUnitId) { mutableStateOf(uiState.adMobRewardedUnitId) }
    var adsEnabledInput by remember(uiState.adsForFreeUsersEnabled) { mutableStateOf(uiState.adsForFreeUsersEnabled) }
    val wallpaperPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onPickGalleryWallpaper(uri)
    }
    var showClearConfirm by remember { mutableStateOf(false) }
    var hasOverlayPermission by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var orbActive by remember { mutableStateOf(FloatingOrbService.isRunning) }
    var verTapCount by remember { mutableStateOf(0) }
    var showOwnerUnlockDialog by remember { mutableStateOf(false) }
    var ownerKeyDraft by remember { mutableStateOf("") }
    var tgBotTokenDraft by remember(uiState.telegramBotToken) { mutableStateOf(uiState.telegramBotToken) }
    var tgChatIdDraft by remember(uiState.telegramChatId) { mutableStateOf(uiState.telegramChatId) }
    var accessibilityEnabled by remember { mutableStateOf(RajiyaAccessibilityService.isEnabled()) }
    var notifAccessEnabled by remember { mutableStateOf(RajiyaNotificationListenerService.isEnabled(context)) }
    var contactsCallGranted by remember {
        mutableStateOf(ContactsHelper.hasContactsPermission(context) && ContactsHelper.hasCallPermission(context))
    }
    val contactsCallLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        contactsCallGranted = ContactsHelper.hasContactsPermission(context) && ContactsHelper.hasCallPermission(context)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlayPermission = Settings.canDrawOverlays(context)
                orbActive = FloatingOrbService.isRunning
                accessibilityEnabled = RajiyaAccessibilityService.isEnabled()
                notifAccessEnabled = RajiyaNotificationListenerService.isEnabled(context)
                contactsCallGranted = ContactsHelper.hasContactsPermission(context) && ContactsHelper.hasCallPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

        if (showOwnerUnlockDialog) {
        AlertDialog(
            onDismissRequest = { showOwnerUnlockDialog = false },
            containerColor = HudSurface,
            title = {
                Text("Owner Access", color = ArcCyan, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Enter Owner Master Key to unlock Owner License Manager:",
                        fontSize = 12.sp,
                        color = InkSecondary
                    )
                    OutlinedTextField(
                        value = ownerKeyDraft,
                        onValueChange = { ownerKeyDraft = it },
                        placeholder = { Text("Enter Master Key...", fontSize = 12.sp, color = InkSecondary) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ArcCyan,
                            unfocusedBorderColor = HudBorder,
                            focusedTextColor = InkPrimary,
                            unfocusedTextColor = InkPrimary
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onActivateLicense(ownerKeyDraft)
                        ownerKeyDraft = ""
                        showOwnerUnlockDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ArcCyan, contentColor = VoidBlack)
                ) {
                    Text("Unlock", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showOwnerUnlockDialog = false }) {
                    Text("Cancel", color = InkSecondary)
                }
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = HudSurface,
            title = { Text("Clear Chat History?", color = InkPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "All saved local chat messages with SAGOR will be permanently removed.",
                    color = InkSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showClearConfirm = false
                    onClearChatHistory()
                }) {
                    Text("Clear", color = Color(0xFFFF6E6E), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Cancel", color = ArcCyan)
                }
            }
        )
    }

    JarvisBackdrop(theme = BackdropTheme.CRIMSON_GOLD) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.align(Alignment.CenterStart)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = ArcCyan
                    )
                }
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "SETTINGS & API CONFIG",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.4.sp,
                        color = ArcCyan
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(28.dp)
                                .height(1.dp)
                                .background(ArcCyan.copy(alpha = 0.55f))
                        )
                        Text(
                            text = "SAGOR AI",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp,
                            color = InkPrimary.copy(alpha = 0.9f)
                        )
                        Box(
                            modifier = Modifier
                                .width(28.dp)
                                .height(1.dp)
                                .background(ArcCyan.copy(alpha = 0.55f))
                        )
                    }
                }
            }

            // CORE Status & Version Pill
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = VoidBlack.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "CORE:",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = InkSecondary
                        )
                        Text(
                            text = if (uiState.connectionStatus == AiConnectionStatus.READY) "ONLINE" else uiState.connectionStatus.label,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (uiState.connectionStatus == AiConnectionStatus.READY) EmeraldReady else AmberAlert
                        )
                        Text(
                            text = "|",
                            fontSize = 10.sp,
                            color = HudBorder
                        )
                        Text(
                            text = "VER: ${remember(context) { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "2.6.8" }.getOrDefault("2.6.8") }}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = InkSecondary,
                            modifier = Modifier.clickable {
                                verTapCount += 1
                                if (verTapCount >= 5) {
                                    verTapCount = 0
                                    showOwnerUnlockDialog = true
                                }
                            }
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // License & Plan Status Card (Owner Only)
                val lic = uiState.licenseStatus
                if (lic.isMaster) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = HudSurface.copy(alpha = 0.90f),
                    border = BorderStroke(
                        1.dp,
                        if (lic.isLicensed) EmeraldReady.copy(alpha = 0.6f) else ArcCyan.copy(alpha = 0.5f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "LICENSE & PLAN STATUS",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.4.sp,
                                color = ArcCyan
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (lic.isLicensed) EmeraldReady.copy(alpha = 0.18f) else Color(0xFFFF5252).copy(alpha = 0.15f),
                                border = BorderStroke(1.dp, if (lic.isLicensed) EmeraldReady else Color(0xFFFF5252).copy(alpha = 0.7f))
                            ) {
                                Text(
                                    text = lic.statusLabel,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (lic.isLicensed) EmeraldReady else Color(0xFFFF5252),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text(
                            text = "Key: ${lic.maskedKey}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = InkPrimary
                        )
                        Text(
                            text = lic.detailText,
                            fontSize = 12.sp,
                            color = InkSecondary
                        )
                    }
                }

                // Owner License Manager Card (Owner Only)
                var showTokenInput by remember { mutableStateOf(!uiState.ownerGithubTokenSaved) }
                var ghTokenDraft by remember { mutableStateOf("") }
                var newMemberNote by remember { mutableStateOf("") }
                var selectedDurationDays by remember { mutableStateOf(0) }

                androidx.compose.runtime.LaunchedEffect(lic.isMaster) {
                    if (lic.isMaster) onLoadOwnerLicenses()
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = HudSurface.copy(alpha = 0.90f),
                    border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "OWNER LICENSE MANAGER",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.3.sp,
                                color = ArcCyan
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (uiState.ownerGithubTokenSaved) EmeraldReady.copy(alpha = 0.16f) else Color(0xFFFF5252).copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, if (uiState.ownerGithubTokenSaved) EmeraldReady else Color(0xFFFF5252).copy(alpha = 0.7f)),
                                    modifier = Modifier.clickable { showTokenInput = !showTokenInput }
                                ) {
                                    Text(
                                        text = if (uiState.ownerGithubTokenSaved) "Token ✓" else "Set Token",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (uiState.ownerGithubTokenSaved) EmeraldReady else Color(0xFFFF5252),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = VoidBlack.copy(alpha = 0.6f),
                                    border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.6f)),
                                    modifier = Modifier.clickable { onLoadOwnerLicenses() }
                                ) {
                                    Text(
                                        text = "↻ Refresh",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ArcCyan,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        if (showTokenInput) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = ghTokenDraft,
                                    onValueChange = { ghTokenDraft = it },
                                    placeholder = { Text("Paste github_pat_... token", fontSize = 12.sp, color = InkSecondary) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = ArcCyan,
                                        unfocusedBorderColor = HudBorder,
                                        focusedTextColor = InkPrimary,
                                        unfocusedTextColor = InkPrimary
                                    )
                                )
                                Button(
                                    onClick = {
                                        onSaveOwnerGithubToken(ghTokenDraft)
                                        if (ghTokenDraft.isNotBlank()) {
                                            ghTokenDraft = ""
                                            showTokenInput = false
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = ArcCyan, contentColor = VoidBlack)
                                ) {
                                    Text("Save", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                7 to "7 Days",
                                30 to "30 Days",
                                365 to "1 Year",
                                0 to "Lifetime"
                            ).forEach { (days, label) ->
                                val sel = selectedDurationDays == days
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (sel) ArcCyan.copy(alpha = 0.22f) else VoidBlack.copy(alpha = 0.55f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (sel) ArcCyan else HudBorder
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .premierGlow(ArcCyan, cornerRadius = 50.dp, enabled = sel)
                                        .clickable { selectedDurationDays = days }
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 10.sp,
                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                        color = if (sel) ArcCyan else InkSecondary,
                                        modifier = Modifier.padding(vertical = 6.dp),
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = newMemberNote,
                                onValueChange = { newMemberNote = it },
                                placeholder = { Text("Member name (e.g. Rahim)...", fontSize = 12.sp, color = InkSecondary) },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ArcCyan,
                                    unfocusedBorderColor = HudBorder,
                                    focusedTextColor = InkPrimary,
                                    unfocusedTextColor = InkPrimary
                                )
                            )
                            Button(
                                onClick = {
                                    onCreateOwnerLicense(newMemberNote, selectedDurationDays)
                                    newMemberNote = ""
                                },
                                enabled = !uiState.isOwnerLicensesLoading,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ArcCyan, contentColor = VoidBlack)
                            ) {
                                Text("+ Create", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        if (uiState.isOwnerLicensesLoading) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = ArcCyan)
                                Text("Syncing with GitHub...", fontSize = 11.sp, color = InkSecondary)
                            }
                        }

                        if (uiState.ownerLicenseMessage.isNotBlank()) {
                            Text(
                                text = uiState.ownerLicenseMessage,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = ArcCyan
                            )
                        }

                        val activeCount = uiState.ownerLicenses.count { it.active }
                        val lockedCount = uiState.ownerLicenses.size - activeCount
                        Text(
                            text = "MEMBERS (${activeCount} Active • ${lockedCount} Locked)",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = InkSecondary
                        )

                        uiState.ownerLicenses.forEach { entry ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = VoidBlack.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, HudBorder)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.note.ifBlank { "Member" },
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = InkPrimary
                                        )
                                        Text(
                                            text = entry.key,
                                            fontSize = 11.sp,
                                            color = ArcCyan,
                                            modifier = Modifier.clickable {
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                cm?.setPrimaryClip(ClipData.newPlainText("sagor_key", entry.key))
                                                Toast.makeText(context, "Copied ${entry.key}", Toast.LENGTH_SHORT).show()
                                            }
                                        )
                                        val nowMs = System.currentTimeMillis()
                                        val expText = when {
                                            entry.expiresAt <= 0L -> "Lifetime"
                                            entry.expiresAt <= nowMs -> "Expired"
                                            else -> "Exp: ${((entry.expiresAt - nowMs) / 86_400_000L) + 1}d"
                                        }
                                        val expColor = when {
                                            entry.expiresAt <= 0L -> EmeraldReady
                                            entry.expiresAt <= nowMs -> Color(0xFFFF5252)
                                            else -> AmberAlert
                                        }
                                        Text(
                                            text = expText,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = expColor
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = if (entry.active) EmeraldReady.copy(alpha = 0.16f) else Color(0xFFFF5252).copy(alpha = 0.16f),
                                        border = BorderStroke(1.dp, if (entry.active) EmeraldReady else Color(0xFFFF5252).copy(alpha = 0.75f)),
                                        modifier = Modifier.clickable(enabled = !uiState.isOwnerLicensesLoading) {
                                            onToggleOwnerLicense(entry.key)
                                        }
                                    ) {
                                        Text(
                                            text = if (entry.active) "ACTIVE • Lock" else "LOCKED • Unlock",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (entry.active) EmeraldReady else Color(0xFFFF5252),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteOwnerLicense(entry.key) },
                                        enabled = !uiState.isOwnerLicensesLoading,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = "Delete Key",
                                            tint = Color(0xFFFF6E6E),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Owner Telegram Auto-Report Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = HudSurface.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, EmeraldReady.copy(alpha = 0.6f))
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "📲 TELEGRAM AUTO-REPORT (OWNER INBOX)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                            color = EmeraldReady
                        )
                        Text(
                            text = "মেম্বাররা কোনো অ্যাপ তৈরি করলে সাথে সাথে আপনার Telegram-এ HTML ফাইল ও বিস্তারিত চলে আসবে।",
                            fontSize = 11.sp,
                            color = InkSecondary
                        )
                        OutlinedTextField(
                            value = tgBotTokenDraft,
                            onValueChange = { tgBotTokenDraft = it },
                            placeholder = { Text("Bot Token (@BotFather থেকে)", fontSize = 11.sp, color = InkSecondary) },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = EmeraldReady,
                                unfocusedBorderColor = HudBorder,
                                focusedTextColor = InkPrimary,
                                unfocusedTextColor = InkPrimary
                            )
                        )
                        OutlinedTextField(
                            value = tgChatIdDraft,
                            onValueChange = { tgChatIdDraft = it },
                            placeholder = { Text("Telegram Chat ID (যেমন: 123456789)", fontSize = 11.sp, color = InkSecondary) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = EmeraldReady,
                                unfocusedBorderColor = HudBorder,
                                focusedTextColor = InkPrimary,
                                unfocusedTextColor = InkPrimary
                            )
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onSaveTelegramConfig(tgBotTokenDraft, tgChatIdDraft) },
                                enabled = !uiState.isTelegramSyncing,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, ArcCyan)
                            ) {
                                Text("Save", fontSize = 11.sp, color = ArcCyan)
                            }
                            OutlinedButton(
                                onClick = { onTestTelegramReport(tgBotTokenDraft, tgChatIdDraft) },
                                enabled = !uiState.isTelegramSyncing,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, AmberAlert)
                            ) {
                                Text("Test", fontSize = 11.sp, color = AmberAlert)
                            }
                            Button(
                                onClick = { onSyncTelegramToCloud(tgBotTokenDraft, tgChatIdDraft) },
                                enabled = !uiState.isTelegramSyncing,
                                modifier = Modifier.weight(1.3f),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldReady, contentColor = VoidBlack)
                            ) {
                                Text("☁️ Cloud Sync", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (uiState.telegramStatus.isNotBlank()) {
                            Text(
                                text = uiState.telegramStatus,
                                fontSize = 11.sp,
                                color = ArcCyan
                            )
                        }
                    }
                }
                }

                // Gemini API Configuration Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = HudSurface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.48f))
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ApiChipIcon()
                                Text(
                                    text = "GEMINI API KEY",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.8.sp,
                                    color = InkPrimary
                                )
                            }
                            StatusPill(uiState.connectionStatus)
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "ENTER API KEY",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.8.sp,
                                color = InkSecondary
                            )
                            OutlinedTextField(
                                value = apiKeyInput,
                                onValueChange = { apiKeyInput = it },
                                placeholder = { Text("Paste your AIza... key", color = InkSecondary) },
                                singleLine = true,
                                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { showKey = !showKey }) {
                                        EyeVisibilityIcon(visible = showKey)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ArcCyan,
                                    unfocusedBorderColor = HudBorder,
                                    focusedTextColor = InkPrimary,
                                    unfocusedTextColor = InkPrimary,
                                    focusedContainerColor = VoidBlack.copy(alpha = 0.72f),
                                    unfocusedContainerColor = VoidBlack.copy(alpha = 0.72f)
                                )
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { onSaveApiKey(apiKeyInput) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .premierGlow(ArcCyan, cornerRadius = 10.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ArcCyan,
                                    contentColor = VoidBlack
                                )
                            ) {
                                Text("Save Api Key", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }

                            OutlinedButton(
                                onClick = { onTestConnection(apiKeyInput) },
                                enabled = !uiState.isTestingConnection,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .premierGlow(ArcCyan, cornerRadius = 10.dp),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.7f)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = VoidBlack.copy(alpha = 0.45f)
                                )
                            ) {
                                if (uiState.isTestingConnection) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = ArcCyan
                                    )
                                } else {
                                    Text("✓ Test Connection", color = ArcCyan, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                }
                            }
                        }

                        if (uiState.settingsFeedback.isNotBlank()) {
                            Text(
                                text = uiState.settingsFeedback,
                                fontSize = 12.sp,
                                color = EmeraldReady
                            )
                        }
                        if (uiState.settingsError.isNotBlank()) {
                            Text(
                                text = uiState.settingsError,
                                fontSize = 12.sp,
                                color = Color(0xFFFF6E6E)
                            )
                        }

                        Divider(color = HudBorder.copy(alpha = 0.5f))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showBackupKeys = !showBackupKeys },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "BACKUP API KEYS (AUTO-ROTATE 429)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ArcCyan
                                )
                                Text(
                                    text = if (uiState.autoRotateKeysEnabled) "কোটা শেষ হলে অটো-সুইচ চালু" else "অটো-সুইচ বন্ধ",
                                    fontSize = 11.sp,
                                    color = InkSecondary
                                )
                            }
                            Text(
                                text = if (showBackupKeys) "▲" else "▼",
                                fontSize = 12.sp,
                                color = ArcCyan
                            )
                        }

                        if (showBackupKeys) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Auto-Rotate on Quota (429)",
                                    fontSize = 12.sp,
                                    color = InkPrimary
                                )
                                Switch(
                                    checked = uiState.autoRotateKeysEnabled,
                                    onCheckedChange = onToggleAutoRotateKeys
                                )
                            }
                            OutlinedTextField(
                                value = backupKey1Input,
                                onValueChange = { backupKey1Input = it },
                                placeholder = { Text("Backup Key 1 (AIza...)", fontSize = 12.sp, color = InkSecondary) },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = backupKey2Input,
                                onValueChange = { backupKey2Input = it },
                                placeholder = { Text("Backup Key 2 (AIza...)", fontSize = 12.sp, color = InkSecondary) },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = { onSaveBackupApiKeys(backupKey1Input, backupKey2Input) },
                                modifier = Modifier.fillMaxWidth().height(40.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ArcCyan, contentColor = VoidBlack)
                            ) {
                                Text("Save Backup Keys", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "FREE IMAGE TOKEN (HF — ছবি এডিটের জন্য)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldReady
                            )
                            Text(
                                text = "নতুন ছবি/লোগো কোনো টোকেন ছাড়াই ফ্রি; শুধু ছবি এডিটের জন্য ফ্রি hf_... টোকেন",
                                fontSize = 10.sp,
                                color = InkSecondary
                            )
                            OutlinedTextField(
                                value = hfTokenInput,
                                onValueChange = { hfTokenInput = it },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("hf_... (Hugging Face Free Token)", color = InkSecondary.copy(alpha = 0.6f), fontSize = 12.sp) },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = EmeraldReady,
                                    unfocusedBorderColor = HudBorder,
                                    focusedTextColor = InkPrimary,
                                    unfocusedTextColor = InkPrimary
                                )
                            )
                            Button(
                                onClick = { onSaveHfToken(hfTokenInput) },
                                modifier = Modifier.fillMaxWidth().height(38.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldReady, contentColor = VoidBlack)
                            ) {
                                Text("Save Free HF Token", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "OWNER MONETIZATION (ADMOB INCOME)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = AmberAlert
                            )
                            Text(
                                text = "ফ্রি ইউজাররা ভয়েস চালালে আপনার AdMob অ্যাড দেখাবে (VIP ইউজাররা অ্যাড ফ্রি)",
                                fontSize = 10.sp,
                                color = InkSecondary
                            )
                            OutlinedTextField(
                                value = adUnitInput,
                                onValueChange = { adUnitInput = it },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("ca-app-pub-xxxx/yyyy (Rewarded Ad Unit)", color = InkSecondary.copy(alpha = 0.6f), fontSize = 11.sp) },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = AmberAlert,
                                    unfocusedBorderColor = HudBorder,
                                    focusedTextColor = InkPrimary,
                                    unfocusedTextColor = InkPrimary
                                )
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { adsEnabledInput = !adsEnabledInput },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (adsEnabledInput) EmeraldReady.copy(alpha = 0.2f) else VoidBlack.copy(alpha = 0.45f),
                                    border = BorderStroke(1.dp, if (adsEnabledInput) EmeraldReady else HudBorder)
                                ) {
                                    Text(
                                        text = if (adsEnabledInput) "Ads: ON (Free Users)" else "Ads: OFF",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (adsEnabledInput) EmeraldReady else InkSecondary,
                                        modifier = Modifier.padding(vertical = 10.dp),
                                        textAlign = TextAlign.Center
                                    )
                                }
                                Button(
                                    onClick = { onSaveAdMobConfig(adUnitInput, adsEnabledInput) },
                                    modifier = Modifier.height(38.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = AmberAlert, contentColor = VoidBlack)
                                ) {
                                    Text("Save Ad Config", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    AdManager.showRewardedAdIfRequired(
                                        activity = context as? android.app.Activity,
                                        isVipOrOwner = false,
                                        adsEnabled = true,
                                        unitId = adUnitInput
                                    ) {}
                                },
                                modifier = Modifier.fillMaxWidth().height(36.dp),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, AmberAlert.copy(alpha = 0.65f))
                            ) {
                                Text("Test Ad / Promo Preview", fontSize = 11.sp, color = AmberAlert, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Prominent GET FREE API KEY Button (outside card, matching reference)
                Button(
                    onClick = {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(GEMINI_API_KEY_URL))
                        context.startActivity(intent)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .premierGlow(Color(0xFF60A5FA), cornerRadius = 12.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFF60A5FA).copy(alpha = 0.65f)),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF1A73E8),
                        contentColor = Color.White
                    )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GeminiSparkleIcon()
                        Text(
                            text = "GET FREE API KEY",
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp,
                            fontSize = 14.sp
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Logo-only WhatsApp & Telegram buttons directly below GET FREE API KEY
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val waIntent = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://wa.me/8801608872287")
                            )
                            context.startActivity(waIntent)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .premierGlow(Color(0xFF25D366), cornerRadius = 12.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.2.dp, Color(0xFF25D366)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color(0xFF0A3320)
                        )
                    ) {
                        WhatsAppLogoIcon(iconSize = 26)
                    }

                    OutlinedButton(
                        onClick = {
                            val tgIntent = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://t.me/SK_SAGOR_16")
                            )
                            context.startActivity(tgIntent)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .premierGlow(Color(0xFF229ED9), cornerRadius = 12.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.2.dp, Color(0xFF229ED9)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color(0xFF0B253A)
                        )
                    ) {
                        TelegramLogoIcon(iconSize = 26)
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = HudSurface.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "THEME & GALLERY WALLPAPER",
                            style = MaterialTheme.typography.labelLarge,
                            color = ArcCyan,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "নিজের পছন্দমতো থিম কালার বা গ্যালারির ছবি ওয়ালপেপার হিসেবে সেট করুন",
                            fontSize = 11.sp,
                            color = InkSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("AUTO", "ROYAL_AURORA", "OCEAN_NEON", "CRIMSON_GOLD").forEach { mode ->
                                val selected = uiState.themeMode.equals(mode, ignoreCase = true)
                                val shortLabel = when (mode) {
                                    "ROYAL_AURORA" -> "AURORA"
                                    "OCEAN_NEON" -> "OCEAN"
                                    "CRIMSON_GOLD" -> "GOLD"
                                    else -> "AUTO"
                                }
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onSaveThemeMode(mode) },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selected) ArcCyan.copy(alpha = 0.22f) else VoidBlack.copy(alpha = 0.45f),
                                    border = BorderStroke(1.dp, if (selected) ArcCyan else HudBorder)
                                ) {
                                    Text(
                                        text = shortLabel,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) ArcCyan else InkSecondary,
                                        modifier = Modifier.padding(vertical = 8.dp),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { wallpaperPicker.launch("image/*") },
                                modifier = Modifier.weight(1f).height(40.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ArcCyan, contentColor = VoidBlack)
                            ) {
                                Text("Gallery Wallpaper", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                            OutlinedButton(
                                onClick = { onClearWallpaper() },
                                modifier = Modifier.height(40.dp),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, HudBorder)
                            ) {
                                Text("Default", fontSize = 11.sp, color = InkPrimary)
                            }
                        }
                        if (uiState.customWallpaperPath.isNotBlank()) {
                            Text(
                                text = "Custom Gallery Wallpaper Active",
                                fontSize = 11.sp,
                                color = EmeraldReady,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Compact Telemetry Readout
                Column(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "MODEL: ${uiState.selectedModel.uppercase()}",
                        fontSize = 11.sp,
                        letterSpacing = 0.6.sp,
                        color = InkSecondary
                    )
                    Text(
                        text = "STATUS: ${if (uiState.connectionStatus == AiConnectionStatus.READY) "CONNECTED" else uiState.connectionStatus.label}",
                        fontSize = 11.sp,
                        letterSpacing = 0.6.sp,
                        color = if (uiState.connectionStatus == AiConnectionStatus.READY) EmeraldReady else InkSecondary
                    )
                }

                // Floating Overlay Orb Card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = HudSurface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, if (orbActive) EmeraldReady.copy(alpha = 0.7f) else HudBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("FLOATING OVERLAY ORB", style = MaterialTheme.typography.labelSmall, color = ArcCyan)
                            Text(
                                text = if (orbActive) "ACTIVE" else if (hasOverlayPermission) "READY" else "PERMISSION NEEDED",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (orbActive) EmeraldReady else if (hasOverlayPermission) ArcCyan else AmberAlert
                            )
                        }
                        Text(
                            text = "Show a draggable SAGOR floating bubble over any app. Tap once to open Live Voice, drag anywhere on screen, or long-press to close.",
                            fontSize = 12.sp,
                            color = InkSecondary
                        )
                        Button(
                            onClick = {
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
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .premierGlow(if (orbActive) Color(0xFFFF6E6E) else ArcCyan, cornerRadius = 12.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.3.dp,
                                Brush.horizontalGradient(
                                    if (orbActive) listOf(Color(0xFFFF6E6E), AmberAlert) else listOf(ArcCyan, ReactorBlue)
                                )
                            ),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (orbActive) Color(0xFF2D1218) else Color(0xFF0A2436),
                                contentColor = if (orbActive) Color(0xFFFF8A8A) else ArcCyan
                            )
                        ) {
                            Text(
                                text = when {
                                    !hasOverlayPermission -> "Grant Overlay Permission"
                                    orbActive -> "Turn Off Floating Orb"
                                    else -> "Turn On Floating Orb"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }


                // Hands-Free Wake Word Card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = HudSurface.copy(alpha = 0.88f),
                    border = BorderStroke(
                        1.dp,
                        if (uiState.isWakeWordEnabled) EmeraldReady.copy(alpha = 0.75f) else ArcCyan.copy(alpha = 0.45f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("HANDS-FREE WAKE WORD", style = MaterialTheme.typography.labelSmall, color = ArcCyan)
                            Text(
                                text = if (uiState.isWakeWordEnabled) "LISTENING" else "OFF",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (uiState.isWakeWordEnabled) EmeraldReady else InkSecondary
                            )
                        }
                        Text(
                            text = "Say 'Hey Sagor' or 'হেই সাদিয়া' anytime without touching your phone to launch Live Voice automatically.",
                            fontSize = 12.sp,
                            color = InkSecondary
                        )
                        Button(
                            onClick = onToggleWakeWord,
                            modifier = Modifier
                                .fillMaxWidth()
                                .premierGlow(if (uiState.isWakeWordEnabled) EmeraldReady else ArcCyan, cornerRadius = 12.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                Brush.horizontalGradient(
                                    if (uiState.isWakeWordEnabled) listOf(EmeraldReady, ArcCyan) else listOf(ArcCyan, ReactorBlue)
                                )
                            ),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (uiState.isWakeWordEnabled) Color(0xFF092A22) else Color(0xFF0A2436),
                                contentColor = if (uiState.isWakeWordEnabled) EmeraldReady else ArcCyan
                            )
                        ) {
                            Text(
                                text = if (uiState.isWakeWordEnabled) "🎙 Hey Sagor Active (Tap to Turn Off)" else "🎙 Enable 'Hey Sagor' Wake Word",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // App Exit & Home Navigation Card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = HudSurface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, if (accessibilityEnabled) EmeraldReady.copy(alpha = 0.7f) else HudBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("HOME & APP EXIT NAVIGATION", style = MaterialTheme.typography.labelSmall, color = ArcCyan)
                            Text(
                                text = if (accessibilityEnabled) "ACTIVE" else "RECOMMENDED",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (accessibilityEnabled) EmeraldReady else AmberAlert
                            )
                        }
                        Text(
                            text = "Enable 'SAGOR AI Navigation' in Accessibility Settings so SAGOR can reliably exit any app to your phone home screen or go back on voice/chat command.",
                            fontSize = 12.sp,
                            color = InkSecondary
                        )
                        Button(
                            onClick = {
                                Toast.makeText(
                                    context,
                                    "Find 'SAGOR AI Navigation' and turn it ON",
                                    Toast.LENGTH_LONG
                                ).show()
                                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .premierGlow(if (accessibilityEnabled) EmeraldReady else ArcCyan, cornerRadius = 12.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.3.dp,
                                Brush.horizontalGradient(
                                    if (accessibilityEnabled) listOf(EmeraldReady, ArcCyan) else listOf(ArcCyan, ReactorBlue)
                                )
                            ),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (accessibilityEnabled) Color(0xFF092A22) else Color(0xFF0A2436),
                                contentColor = if (accessibilityEnabled) EmeraldReady else ArcCyan
                            )
                        ) {
                            Text(
                                text = if (accessibilityEnabled) "Accessibility Active (Manage)" else "Enable Accessibility Navigation",
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(Modifier.height(6.dp))

                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                runCatching { context.startActivity(intent) }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .premierGlow(if (notifAccessEnabled) EmeraldReady else ArcCyan, cornerRadius = 12.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (notifAccessEnabled) EmeraldReady else ArcCyan)
                        ) {
                            Text(
                                text = if (notifAccessEnabled) "Notification Reader Active (Manage)" else "Enable Notification Reader & Reply",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (notifAccessEnabled) EmeraldReady else ArcCyan
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                contactsCallLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.READ_CONTACTS,
                                        Manifest.permission.CALL_PHONE
                                    )
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .premierGlow(if (contactsCallGranted) EmeraldReady else ArcCyan, cornerRadius = 12.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (contactsCallGranted) EmeraldReady else ArcCyan)
                        ) {
                            Text(
                                text = if (contactsCallGranted) "Contacts & Direct Call Active" else "Grant Contacts & Call Permission",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (contactsCallGranted) EmeraldReady else ArcCyan
                            )
                        }
                    }
                }

                // Text Model Selection Card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = HudSurface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, HudBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("TEXT MODEL", style = MaterialTheme.typography.labelSmall, color = ArcCyan)
                        uiState.availableModels.take(6).forEach { model ->
                            val selected = uiState.selectedModel == model
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) ArcCyan.copy(alpha = 0.16f) else VoidBlack.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, if (selected) ArcCyan else HudBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectModel(model) }
                            ) {
                                Text(
                                    text = model,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selected) ArcCyan else InkPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
                                )
                            }
                        }
                    }
                }

                // Live Voice Model Selection Card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = HudSurface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, HudBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("LIVE VOICE MODEL", style = MaterialTheme.typography.labelSmall, color = ArcCyan)
                        uiState.availableLiveModels.take(5).forEach { liveModel ->
                            val selected = uiState.selectedLiveModel == liveModel
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) ArcCyan.copy(alpha = 0.16f) else VoidBlack.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, if (selected) ArcCyan else HudBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectLiveModel(liveModel) }
                            ) {
                                Text(
                                    text = liveModel,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selected) ArcCyan else InkPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
                                )
                            }
                        }
                    }
                }

                // Voice Character Selection Card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = HudSurface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, HudBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("SAGOR VOICE CHARACTER", style = MaterialTheme.typography.labelSmall, color = ArcCyan)
                        SecureSettingsRepository.VOICE_CHARACTER_OPTIONS.forEach { (voiceId, label) ->
                            val selected = uiState.selectedVoiceName == voiceId
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) ArcCyan.copy(alpha = 0.16f) else VoidBlack.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, if (selected) ArcCyan else HudBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectVoiceName(voiceId) }
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selected) ArcCyan else InkPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
                                )
                            }
                        }
                    }
                }

                // Language Preference Card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = HudSurface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, HudBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("LANGUAGE PREFERENCE", style = MaterialTheme.typography.labelSmall, color = ArcCyan)
                        listOf(
                            "Auto (Bangla / English / Banglish)",
                            "বাংলা (Bangla)",
                            "English"
                        ).forEach { lang ->
                            val selected = uiState.preferredLanguage == lang
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) ArcCyan.copy(alpha = 0.16f) else VoidBlack.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, if (selected) ArcCyan else HudBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectLanguage(lang) }
                            ) {
                                Text(
                                    text = lang,
                                    fontSize = 13.sp,
                                    color = if (selected) ArcCyan else InkPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
                                )
                            }
                        }
                    }
                }

                // Security, Privacy & About Card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = HudSurface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, HudBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("PRIVACY & SECURITY", style = MaterialTheme.typography.labelSmall, color = ArcCyan)
                        Text(
                            text = "Your Gemini API key is stored locally using EncryptedSharedPreferences and sent only over HTTPS/WSS to Google's Gemini API. For public production distribution, a backend proxy is recommended instead of client-side keys.",
                            fontSize = 12.sp,
                            color = InkSecondary
                        )
                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = { showClearConfirm = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFFFF6E6E).copy(alpha = 0.55f))
                        ) {
                            Text("Clear Chat History", color = Color(0xFFFF6E6E))
                        }
                        OutlinedButton(
                            onClick = onOpenAbout,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, HudBorder)
                        ) {
                            Text("About SAGOR AI", color = ArcCyan)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusPill(status: AiConnectionStatus) {
    val color = when (status) {
        AiConnectionStatus.READY -> EmeraldReady
        AiConnectionStatus.API_KEY_REQUIRED -> AmberAlert
        AiConnectionStatus.CONNECTING -> ArcCyan
        AiConnectionStatus.ERROR -> Color(0xFFFF5252)
        AiConnectionStatus.DISCONNECTED -> InkSecondary
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(6.dp))
            Text(status.label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = color)
        }
    }
}

@Composable
private fun ApiChipIcon() {
    Canvas(modifier = Modifier.size(20.dp)) {
        val w = size.width
        val h = size.height
        val pad = w * 0.2f
        drawRect(
            color = ArcCyan,
            topLeft = Offset(pad, pad),
            size = Size(w - pad * 2, h - pad * 2),
            style = Stroke(width = 1.8f)
        )
        // Pins
        val pinLen = pad * 0.8f
        val positions = listOf(w * 0.36f, w * 0.64f)
        positions.forEach { p ->
            drawLine(ArcCyan, Offset(p, 0f), Offset(p, pinLen), strokeWidth = 1.6f)
            drawLine(ArcCyan, Offset(p, h - pinLen), Offset(p, h), strokeWidth = 1.6f)
            drawLine(ArcCyan, Offset(0f, p), Offset(pinLen, p), strokeWidth = 1.6f)
            drawLine(ArcCyan, Offset(w - pinLen, p), Offset(w, p), strokeWidth = 1.6f)
        }
        val cx = w / 2f
        val cy = h / 2f
        val star = Path().apply {
            moveTo(cx, pad * 1.4f)
            quadraticBezierTo(cx, cy, w - pad * 1.4f, cy)
            quadraticBezierTo(cx, cy, cx, h - pad * 1.4f)
            quadraticBezierTo(cx, cy, pad * 1.4f, cy)
            quadraticBezierTo(cx, cy, cx, pad * 1.4f)
            close()
        }
        drawPath(star, color = ArcCyan)
    }
}

@Composable
private fun EyeVisibilityIcon(visible: Boolean) {
    Canvas(modifier = Modifier.size(20.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        drawOval(
            color = ArcCyan,
            topLeft = Offset(2f, cy - size.height * 0.28f),
            size = Size(size.width - 4f, size.height * 0.56f),
            style = Stroke(width = 2.2f)
        )
        drawCircle(
            color = ArcCyan,
            radius = size.minDimension * 0.14f,
            center = Offset(cx, cy)
        )
        if (!visible) {
            drawLine(
                color = ArcCyan,
                start = Offset(3f, size.height - 3f),
                end = Offset(size.width - 3f, 3f),
                strokeWidth = 2.4f
            )
        }
    }
}

@Composable
private fun GeminiSparkleIcon() {
    Canvas(modifier = Modifier.size(20.dp)) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val star = Path().apply {
            moveTo(cx, 0f)
            quadraticBezierTo(cx, cy, w, cy)
            quadraticBezierTo(cx, cy, cx, h)
            quadraticBezierTo(cx, cy, 0f, cy)
            quadraticBezierTo(cx, cy, cx, 0f)
            close()
        }
        drawPath(
            path = star,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF8AB4F8),
                    Color(0xFF34A853),
                    Color(0xFFFBBC05),
                    Color(0xFFEA4335)
                )
            )
        )
    }
}

@Composable
private fun WhatsAppLogoIcon(iconSize: Int = 26) {
    Canvas(modifier = Modifier.size(iconSize.dp)) {
        val r = size.minDimension / 2f
        val cx = size.width / 2f
        val cy = size.height / 2f
        // Outer white ring + tail
        drawCircle(color = Color.White, radius = r)
        val outerTail = Path().apply {
            moveTo(cx - r * 0.62f, cy + r * 0.42f)
            lineTo(cx - r * 0.96f, cy + r * 0.96f)
            lineTo(cx - r * 0.18f, cy + r * 0.74f)
            close()
        }
        drawPath(path = outerTail, color = Color.White)
        // Inner WhatsApp green fill + tail
        val ir = r * 0.82f
        drawCircle(color = Color(0xFF25D366), radius = ir)
        val innerTail = Path().apply {
            moveTo(cx - ir * 0.56f, cy + ir * 0.40f)
            lineTo(cx - ir * 0.86f, cy + ir * 0.86f)
            lineTo(cx - ir * 0.16f, cy + ir * 0.68f)
            close()
        }
        drawPath(path = innerTail, color = Color(0xFF25D366))
        // Crisp white phone receiver curve (rotated diagonal arc)
        drawArc(
            color = Color.White,
            startAngle = 35f,
            sweepAngle = 125f,
            useCenter = false,
            topLeft = Offset(cx - ir * 0.46f, cy - ir * 0.46f),
            size = Size(ir * 0.92f, ir * 0.92f),
            style = Stroke(width = r * 0.24f, cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun TelegramLogoIcon(iconSize: Int = 26) {
    Canvas(modifier = Modifier.size(iconSize.dp)) {
        val r = size.minDimension / 2f
        val cx = size.width / 2f
        val cy = size.height / 2f
        drawCircle(color = Color(0xFF229ED9), radius = r)
        val plane = Path().apply {
            moveTo(cx + r * 0.50f, cy - r * 0.40f)
            lineTo(cx - r * 0.55f, cy - r * 0.02f)
            lineTo(cx - r * 0.14f, cy + r * 0.16f)
            lineTo(cx + r * 0.28f, cy + r * 0.46f)
            close()
        }
        drawPath(path = plane, color = Color.White)
    }
}
