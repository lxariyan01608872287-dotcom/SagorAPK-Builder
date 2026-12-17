package com.rajiya.ai.navigation

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.rajiya.ai.ui.components.LocalBackdropConfig
import com.rajiya.ai.ui.components.BackdropConfig
import com.rajiya.ai.data.AdManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.CompositionLocalProvider
import android.app.Activity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.rajiya.ai.MainActivity
import com.rajiya.ai.state.RajiyaViewModel
import com.rajiya.ai.ui.screens.AboutScreen
import com.rajiya.ai.ui.screens.AppBuilderScreen
import com.rajiya.ai.ui.screens.ChatScreen
import com.rajiya.ai.ui.screens.HomeScreen
import com.rajiya.ai.ui.screens.LicenseLockScreen
import com.rajiya.ai.ui.screens.MemoryScreen
import com.rajiya.ai.ui.screens.SettingsScreen
import com.rajiya.ai.ui.screens.ToolsHubScreen
import com.rajiya.ai.ui.screens.VoiceScreen
import com.rajiya.ai.data.ToolsStorage
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.rajiya.ai.ui.components.JarvisBackdrop
import com.rajiya.ai.ui.theme.ArcCyan
import com.rajiya.ai.ui.theme.InkPrimary
import com.rajiya.ai.ui.theme.NeonPink
import com.rajiya.ai.ui.theme.AmberAlert
import com.rajiya.ai.ui.theme.VoidBlack

enum class RajiyaRoute(val path: String) {
    HOME("home"),
    CHAT("chat"),
    VOICE_ASSISTANT("voice_assistant"),
    MEMORY("memory"),
    SETTINGS("settings"),
    ABOUT("about"),
    APP_STUDIO("app_studio"),
    TOOLS_HUB("tools_hub")
}

private fun NavHostController.navigateSingle(route: RajiyaRoute) {
    navigate(route.path) { launchSingleTop = true }
}

@Composable
fun RajiyaNavGraph(
    launchDestination: String? = null,
    launchNonce: Int = 0,
    sharedMediaUri: Uri? = null,
    sharedMediaNonce: Int = 0,
    vm: RajiyaViewModel = viewModel()
) {
    val navController = rememberNavController()
    val uiState by vm.uiState.collectAsState()
    val onBack: () -> Unit = { navController.popBackStack() }

    LaunchedEffect(sharedMediaNonce, sharedMediaUri) {
        if (sharedMediaUri != null) {
            vm.setPendingSharedUri(sharedMediaUri)
        }
    }

    LaunchedEffect(launchNonce, launchDestination) {
        when (launchDestination) {
            MainActivity.DEST_VOICE -> navController.navigateSingle(RajiyaRoute.VOICE_ASSISTANT)
            MainActivity.DEST_CHAT -> navController.navigateSingle(RajiyaRoute.CHAT)
        }
    }

    if (uiState.isAppLocked) {
        LicenseLockScreen(
            isChecking = uiState.isLicenseChecking,
            errorMessage = uiState.licenseError,
            onActivateLicense = vm::activateLicense
        )
        return
    }

    val navContext = LocalContext.current
    val navActivity = navContext as? Activity
    var pinUnlocked by remember { mutableStateOf(!ToolsStorage.isPinEnabled(navContext)) }
    if (!pinUnlocked) {
        var pinInput by remember { mutableStateOf("") }
        var pinErr by remember { mutableStateOf(false) }
        JarvisBackdrop {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = VoidBlack.copy(alpha = 0.9f),
                border = BorderStroke(1.2.dp, ArcCyan),
                modifier = Modifier.padding(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("🔐 SAGOR AI লক করা আছে", color = ArcCyan, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { if (it.length <= 4) { pinInput = it; pinErr = false } },
                        label = { Text("৪-ডিজিট PIN দিন") },
                        singleLine = true
                    )
                    if (pinErr) {
                        Text("ভুল PIN! আবার চেষ্টা করুন।", color = NeonPink, fontSize = 12.sp)
                    }
                    Button(onClick = {
                        if (pinInput == ToolsStorage.getPin(navContext)) {
                            pinUnlocked = true
                        } else {
                            pinErr = true
                        }
                    }) {
                        Text("আনলক করুন", color = InkPrimary)
                    }
                }
            }
            }
        }
        return
    }
    CompositionLocalProvider(
        LocalBackdropConfig provides BackdropConfig(
            themeMode = uiState.themeMode,
            customWallpaperPath = uiState.customWallpaperPath
        )
    ) {
    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = RajiyaRoute.HOME.path
        ) {
            composable(RajiyaRoute.HOME.path) {
                HomeScreen(
                    uiState = uiState,
                    onOpenVoice = {
                        val isVipOrOwner = uiState.isLicensed || uiState.licenseStatus.isMaster
                        AdManager.showRewardedAdIfRequired(
                            activity = navActivity,
                            isVipOrOwner = isVipOrOwner,
                            adsEnabled = uiState.adsForFreeUsersEnabled,
                            unitId = uiState.adMobRewardedUnitId
                        ) {
                            navController.navigateSingle(RajiyaRoute.VOICE_ASSISTANT)
                        }
                    },
                    onOpenChat = { navController.navigateSingle(RajiyaRoute.CHAT) },
                    onOpenSettings = {
                        vm.clearSettingsMessages()
                        navController.navigateSingle(RajiyaRoute.SETTINGS)
                    },
                    onOpenMemory = { navController.navigateSingle(RajiyaRoute.MEMORY) },
                    onOpenAppStudio = { navController.navigateSingle(RajiyaRoute.APP_STUDIO) },
                    onOpenToolsHub = { navController.navigateSingle(RajiyaRoute.TOOLS_HUB) },
                    onOpenAbout = { navController.navigateSingle(RajiyaRoute.ABOUT) },
                    onQuickPrompt = { prompt ->
                        navController.navigateSingle(RajiyaRoute.CHAT)
                        vm.sendChatMessage(prompt)
                    },
                    onDismissUpdate = vm::dismissUpdateDialog
                )
            }
            composable(RajiyaRoute.SETTINGS.path) {
                SettingsScreen(
                    uiState = uiState,
                    onSaveApiKey = vm::saveApiKey,
                    onTestConnection = vm::testConnection,
                    onSelectModel = vm::selectModel,
                    onSelectLiveModel = vm::selectLiveModel,
                    onSelectVoiceName = vm::selectVoiceName,
                    onSelectLanguage = vm::selectLanguage,
                    onClearChatHistory = vm::clearChatHistory,
                    onOpenAbout = { navController.navigateSingle(RajiyaRoute.ABOUT) },
                    onSaveOwnerGithubToken = vm::saveOwnerGithubToken,
                    onLoadOwnerLicenses = vm::loadOwnerLicenses,
                    onCreateOwnerLicense = vm::createOwnerLicense,
                    onToggleOwnerLicense = vm::toggleOwnerLicense,
                    onDeleteOwnerLicense = vm::deleteOwnerLicense,
                    onActivateLicense = vm::activateLicense,
                    onToggleWakeWord = vm::toggleWakeWord,
                    onSaveBackupApiKeys = vm::saveBackupApiKeys,
                    onSaveHfToken = vm::saveHfToken,
                    onSaveThemeMode = vm::saveThemeMode,
                    onPickGalleryWallpaper = vm::setCustomWallpaperFromUri,
                    onClearWallpaper = vm::clearCustomWallpaper,
                    onSaveAdMobConfig = vm::saveAdMobConfig,
                    onToggleAutoRotateKeys = vm::toggleAutoRotateKeys,
                    onSaveTelegramConfig = vm::saveTelegramConfig,
                    onTestTelegramReport = vm::testTelegramReport,
                    onSyncTelegramToCloud = vm::syncTelegramToCloud,
                    onBack = onBack
                )
            }
            composable(RajiyaRoute.CHAT.path) {
                ChatScreen(
                    uiState = uiState,
                    onSendMessage = vm::sendChatMessage,
                    onRetryMessage = vm::retryFailedMessage,
                    onToggleWebSearch = vm::toggleWebSearch,
                    onClearChat = vm::clearChatHistory,
                    onConsumeSharedUri = { vm.setPendingSharedUri(null) },
                    onOpenSettings = {
                        vm.clearSettingsMessages()
                        navController.navigateSingle(RajiyaRoute.SETTINGS)
                    },
                    onOpenAppPreview = { path, title ->
                        vm.openAppPreviewByPath(path, title)
                        navController.navigateSingle(RajiyaRoute.APP_STUDIO)
                    },
                    onBack = onBack
                )
            }
            composable(RajiyaRoute.VOICE_ASSISTANT.path) {
                VoiceScreen(
                    uiState = uiState,
                    onStartLiveSession = vm::startLiveSession,
                    onStopLiveSession = vm::stopLiveSession,
                    onToggleScreenShare = vm::toggleScreenShare,
                    onToggleTranslatorMode = vm::toggleTranslatorMode,
                    onSelectTranslatorLang = vm::setTranslatorTargetLang,
                    onToggleAutoReadNotif = vm::toggleAutoReadNotif,
                    onToggleWakeWord = vm::toggleWakeWord,
                    onInterruptSpeaking = vm::interruptSpeaking,
                    onClearError = vm::clearVoiceError,
                    onAppBackgrounded = vm::onAppBackgrounded,
                    onOpenChat = { navController.navigateSingle(RajiyaRoute.CHAT) },
                    onOpenSettings = {
                        vm.clearSettingsMessages()
                        navController.navigateSingle(RajiyaRoute.SETTINGS)
                    },
                    onBack = onBack
                )
            }
            composable(RajiyaRoute.MEMORY.path) {
                MemoryScreen(
                    uiState = uiState,
                    onAddMemory = vm::addMemory,
                    onDeleteMemory = vm::deleteMemory,
                    onAddRoutine = vm::addRoutine,
                    onToggleRoutine = vm::toggleRoutine,
                    onDeleteRoutine = vm::deleteRoutine,
                    onBack = onBack
                )
            }
            composable(RajiyaRoute.TOOLS_HUB.path) {
                ToolsHubScreen(
                    uiState = uiState,
                    onRunAiPrompt = { prompt ->
                        navController.navigateSingle(RajiyaRoute.CHAT)
                        vm.sendChatMessage(prompt)
                    },
                    onOpenChatForPhoto = { navController.navigateSingle(RajiyaRoute.CHAT) },
                    onOpenVoice = { navController.navigateSingle(RajiyaRoute.VOICE_ASSISTANT) },
                    onOpenAppStudio = { navController.navigateSingle(RajiyaRoute.APP_STUDIO) },
                    onBack = onBack
                )
            }
            composable(RajiyaRoute.ABOUT.path) {
                AboutScreen(onBack = onBack)
            }
            composable(RajiyaRoute.APP_STUDIO.path) {
                AppBuilderScreen(
                    uiState = uiState,
                    onBuildApp = vm::buildAppOrPlatform,
                    onBuildApk = vm::buildAndInstallApk,
                    onInstallReadyApk = vm::installReadyApk,
                    onClearApkStatus = vm::clearApkBuildStatus,
                    onSaveGithubToken = { tk -> vm.saveGithubTokenFromStudio(tk) },
                    onSaveGithubConfig = { tk, rp -> vm.saveGithubTokenFromStudio(tk, rp) },
                    onOpenPreview = vm::openAppPreview,
                    onClosePreview = vm::closeAppPreview,
                    onPublishWeb = vm::publishBuiltAppToWeb,
                    onClearWebPublishStatus = vm::clearWebPublishStatus,
                    onDeleteApp = vm::deleteBuiltApp,
                    onBack = onBack
                )
            }
        }

        if (!uiState.isLicensed && uiState.remainingTrialSeconds > 0L) {
            val mins = uiState.remainingTrialSeconds / 60L
            val secs = uiState.remainingTrialSeconds % 60L
            val formatted = String.format("%02d:%02d", mins, secs)
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 12.dp, end = 72.dp),
                shape = RoundedCornerShape(50),
                color = VoidBlack.copy(alpha = 0.84f),
                border = BorderStroke(1.dp, AmberAlert.copy(alpha = 0.75f))
            ) {
                Text(
                    text = "TRIAL $formatted",
                    color = AmberAlert,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
        }
    }
    }
}
