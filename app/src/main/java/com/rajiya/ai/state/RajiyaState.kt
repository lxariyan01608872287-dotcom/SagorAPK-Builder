package com.rajiya.ai.state

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rajiya.ai.actions.DeviceActionExecutor
import com.rajiya.ai.ai.ChatApiResult
import com.rajiya.ai.ai.ConnectionTestResult
import com.rajiya.ai.ai.GeminiChatService
import com.rajiya.ai.ai.GeminiConnectionService
import com.rajiya.ai.ai.GeminiLiveListener
import com.rajiya.ai.ai.GeminiLiveService
import com.rajiya.ai.audio.LiveVoiceForegroundService
import com.rajiya.ai.audio.VoiceAudioManager
import com.rajiya.ai.audio.WakeWordService
import com.rajiya.ai.notifications.ReminderScheduler
import com.rajiya.ai.overlay.FloatingOrbService
import com.rajiya.ai.data.AppBuilderRepository
import com.rajiya.ai.data.GitHubApkBuilderService
import java.io.File
import com.rajiya.ai.data.AppUpdateChecker
import com.rajiya.ai.data.BuiltAppItem
import com.rajiya.ai.data.AppUpdateInfo
import com.rajiya.ai.data.ChatHistoryRepository
import com.rajiya.ai.data.ChatMessage
import com.rajiya.ai.data.MemoryItem
import com.rajiya.ai.data.PersonalMemoryRepository
import com.rajiya.ai.data.RoutineItem
import com.rajiya.ai.data.ImageUtils
import com.rajiya.ai.data.LicenseCheckResult
import com.rajiya.ai.data.LicenseEntry
import com.rajiya.ai.data.LicenseManager
import com.rajiya.ai.data.LicenseStatusInfo
import com.rajiya.ai.notifications.RajiyaNotificationListenerService
import com.rajiya.ai.data.SecureSettingsRepository
import com.rajiya.ai.data.TelegramReportService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AiConnectionStatus(val label: String) {
    API_KEY_REQUIRED("API KEY REQUIRED"),
    DISCONNECTED("DISCONNECTED"),
    CONNECTING("CONNECTING"),
    READY("GEMINI READY"),
    ERROR("INVALID KEY / ERROR")
}

enum class VoiceSessionState(val label: String) {
    STANDBY("STANDBY"),
    CONNECTING("CONNECTING"),
    LISTENING("LISTENING"),
    THINKING("THINKING"),
    SPEAKING("SPEAKING"),
    DISCONNECTED("DISCONNECTED")
}

data class RajiyaUiState(
    val connectionStatus: AiConnectionStatus = AiConnectionStatus.API_KEY_REQUIRED,
    val voiceState: VoiceSessionState = VoiceSessionState.STANDBY,
    val statusDetail: String = "Configure Gemini API key in Settings to activate SAGOR",
    val savedApiKey: String = "",
    val backupApiKey1: String = "",
    val backupApiKey2: String = "",
    val hfToken: String = "",
    val themeMode: String = "AUTO",
    val customWallpaperPath: String = "",
    val adMobRewardedUnitId: String = "",
    val adsForFreeUsersEnabled: Boolean = false,
    val autoRotateKeysEnabled: Boolean = true,
    val selectedModel: String = SecureSettingsRepository.DEFAULT_MODEL,
    val availableModels: List<String> = listOf(
        "gemini-flash-latest",
        "gemini-3.5-flash-lite",
        "gemini-2.5-flash",
        "gemini-2.5-pro"
    ),
    val selectedLiveModel: String = SecureSettingsRepository.DEFAULT_LIVE_MODEL,
    val availableLiveModels: List<String> = SecureSettingsRepository.LIVE_MODEL_OPTIONS,
    val selectedVoiceName: String = SecureSettingsRepository.DEFAULT_VOICE_NAME,
    val preferredLanguage: String = "Auto (Bangla / English / Banglish)",
    val isTestingConnection: Boolean = false,
    val settingsFeedback: String = "",
    val settingsError: String = "",
    val chatMessages: List<ChatMessage> = emptyList(),
    val isChatLoading: Boolean = false,
    val isWebSearchEnabled: Boolean = true,
    val voiceInputTranscript: String = "",
    val voiceOutputTranscript: String = "",
    val voiceError: String = "",
    val voiceAudioLevel: Float = 0f,
    val lastExecutedAction: String = "",
    val personalMemories: List<MemoryItem> = emptyList(),
    val dailyRoutines: List<RoutineItem> = emptyList(),
    val pendingSharedUri: Uri? = null,
    val availableUpdate: AppUpdateInfo? = null,
    val isAppLocked: Boolean = false,
    val isLicenseChecking: Boolean = false,
    val licenseError: String = "",
    val remainingTrialMinutes: Int = 20,
    val remainingTrialSeconds: Long = 1200L,
    val isLicensed: Boolean = false,
    val isScreenShareEnabled: Boolean = false,
    val isTranslatorMode: Boolean = false,
    val translatorTargetLang: String = "English",
    val isAutoReadNotifEnabled: Boolean = false,
    val isWakeWordEnabled: Boolean = false,
    val builtApps: List<BuiltAppItem> = emptyList(),
    val activePreviewApp: BuiltAppItem? = null,
    val isBuildingApp: Boolean = false,
    val isBuildingApk: Boolean = false,
    val apkBuildStatus: String = "",
    val readyApkPath: String = "",
    val readyApkTitle: String = "",
    val isPublishingWeb: Boolean = false,
    val webPublishStatus: String = "",
    val publishedWebUrl: String = "",
    val ownerGithubTokenSaved: Boolean = false,
    val customBuildRepo: String = "",
    val telegramBotToken: String = "",
    val telegramChatId: String = "",
    val isTelegramSyncing: Boolean = false,
    val telegramStatus: String = "",
    val ownerLicenses: List<LicenseEntry> = emptyList(),
    val isOwnerLicensesLoading: Boolean = false,
    val ownerLicenseMessage: String = "",
    val licenseStatus: LicenseStatusInfo = LicenseStatusInfo(
        statusLabel = "FREE TRIAL",
        maskedKey = "TRIAL",
        detailText = "Remaining: 10:00",
        isLicensed = false,
        isMaster = false,
        remainingTrialSeconds = 1200L
    )
)

class RajiyaViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = SecureSettingsRepository(application)
    private val chatRepo = ChatHistoryRepository(application)
    private val liveService = GeminiLiveService()
    private val audioManager = VoiceAudioManager()
    private val memoryRepo = PersonalMemoryRepository(application)
    private val licenseManager = LicenseManager(application)
    private val appBuilderRepo = AppBuilderRepository(application)
    private val deviceActions = DeviceActionExecutor(application, memoryRepo)

    private val _uiState = MutableStateFlow(RajiyaUiState())
    val uiState: StateFlow<RajiyaUiState> = _uiState.asStateFlow()

    @Volatile
    private var liveSessionActive = false

    @Volatile
    private var newLiveInputTurn = true

    @Volatile
    private var newLiveOutputTurn = true

    private var screenShareJob: kotlinx.coroutines.Job? = null

    init {
        LiveVoiceForegroundService.onStopRequested = { stopLiveSession() }
        WakeWordService.onWakeTriggered = { startLiveSession() }
        val wakeEnabled = repo.isWakeWordEnabled()
        if (wakeEnabled && androidx.core.content.ContextCompat.checkSelfPermission(
                application,
                android.Manifest.permission.RECORD_AUDIO
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            runCatching { WakeWordService.start(application) }
        }
        observeIncomingNotifications()
        _uiState.update {
            it.copy(
                ownerGithubTokenSaved = licenseManager.getOwnerGithubToken().isNotBlank(),
                customBuildRepo = repo.getCustomBuildRepo(),
                telegramBotToken = repo.getTelegramBotToken(),
                telegramChatId = repo.getTelegramChatId()
            )
        }
        val key = repo.getApiKey()
        val backup1 = repo.getBackupApiKey1()
        val backup2 = repo.getBackupApiKey2()
        val autoRotate = repo.isAutoRotateKeysEnabled()
        val model = repo.getSelectedModel()
        val liveModel = repo.getSelectedLiveModel()
        val voiceName = repo.getSelectedVoiceName()
        val lang = repo.getLanguagePreference()
        val savedMessages = chatRepo.loadMessages()
        val memorySnap = memoryRepo.load()
        _uiState.update {
            it.copy(
                savedApiKey = key,
                backupApiKey1 = backup1,
                backupApiKey2 = backup2,
                autoRotateKeysEnabled = autoRotate,
                selectedModel = model,
                selectedLiveModel = liveModel,
                selectedVoiceName = voiceName,
                preferredLanguage = lang,
                hfToken = repo.getHfToken(),
                themeMode = repo.getThemeMode(),
                customWallpaperPath = repo.getCustomWallpaperPath(),
                adMobRewardedUnitId = repo.getAdMobRewardedUnitId(),
                adsForFreeUsersEnabled = repo.isAdsForFreeUsersEnabled(),
                isWakeWordEnabled = wakeEnabled,
                builtApps = appBuilderRepo.listApps(),
                chatMessages = savedMessages,
                personalMemories = memorySnap.memories,
                dailyRoutines = memorySnap.routines,
                connectionStatus = if (key.isNotBlank()) AiConnectionStatus.READY else AiConnectionStatus.API_KEY_REQUIRED,
                statusDetail = if (key.isNotBlank()) {
                    "Gemini API key configured ($model)"
                } else {
                    "Configure Gemini API key in Settings to activate SAGOR"
                }
            )
        }
        val initialLicense = licenseManager.getSnapshot()
        _uiState.update {
            it.copy(
                isAppLocked = initialLicense.isLocked,
                isLicensed = initialLicense.isLicensed,
                remainingTrialSeconds = initialLicense.remainingTrialSeconds,
                remainingTrialMinutes = ((initialLicense.remainingTrialSeconds + 59L) / 60L).toInt()
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            while (true) {
                val stillValid = licenseManager.revalidateSavedLicense()
                if (!stillValid) {
                    stopLiveSession()
                    _uiState.update {
                        it.copy(
                            isAppLocked = true,
                            isLicensed = false,
                            licenseStatus = licenseManager.getLicenseStatusInfo(),
                            licenseError = "আপনার লাইসেন্স কী-টি সাময়িকভাবে বন্ধ করা হয়েছে।"
                        )
                    }
                } else if (_uiState.value.isAppLocked && licenseManager.getSavedLicenseKey().isNotBlank()) {
                    _uiState.update {
                        it.copy(
                            isAppLocked = false,
                            isLicensed = true,
                            licenseStatus = licenseManager.getLicenseStatusInfo(),
                            licenseError = ""
                        )
                    }
                }
                kotlinx.coroutines.delay(30_000L)
            }
        }
        viewModelScope.launch {
            while (true) {
                kotlinx.coroutines.delay(1_000L)
                val snap = licenseManager.getSnapshot()
        val lInfo = licenseManager.getLicenseStatusInfo()
                if (snap.isLocked && !_uiState.value.isAppLocked) {
                    stopLiveSession()
                }
                _uiState.update {
                    it.copy(
                        isAppLocked = snap.isLocked,
                        isLicensed = snap.isLicensed,
                        licenseStatus = lInfo,
                        remainingTrialSeconds = snap.remainingTrialSeconds,
                        remainingTrialMinutes = ((snap.remainingTrialSeconds + 59L) / 60L).toInt()
                    )
                }
                if (snap.isLicensed) break
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            val update = AppUpdateChecker.checkForUpdate(getApplication())
            if (update != null) {
                _uiState.update { it.copy(availableUpdate = update) }
            }
        }
    }

    fun dismissUpdateDialog() {
        _uiState.update { it.copy(availableUpdate = null) }
    }

    private fun nowTime(): String =
        SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())

    // --- Live Voice Session Controls ---

    fun startLiveSession() {
        val state = _uiState.value
        if (liveSessionActive || state.voiceState == VoiceSessionState.CONNECTING) return

        if (state.savedApiKey.isBlank()) {
            _uiState.update {
                it.copy(
                    voiceState = VoiceSessionState.DISCONNECTED,
                    voiceError = "Gemini API key is required. Open Settings to add your key."
                )
            }
            return
        }

        liveSessionActive = true
        WakeWordService.isPausedForLiveVoice = true
        newLiveInputTurn = true
        newLiveOutputTurn = true
        _uiState.update {
            it.copy(
                voiceState = VoiceSessionState.CONNECTING,
                voiceError = "",
                voiceInputTranscript = "",
                voiceOutputTranscript = "",
                voiceAudioLevel = 0f,
                lastExecutedAction = "",
                statusDetail = "Connecting to ${state.selectedLiveModel}..."
            )
        }

        liveService.connect(
            apiKey = state.savedApiKey,
            liveModel = state.selectedLiveModel,
            voiceName = state.selectedVoiceName,
            preferredLanguage = state.preferredLanguage,
            memoryContext = memoryRepo.buildMemoryContextForPrompt(),
            translatorMode = state.isTranslatorMode,
            translatorTargetLang = state.translatorTargetLang,
            listener = object : GeminiLiveListener {
                override fun onSetupComplete(activeModel: String) {
                    if (!liveSessionActive) return
                    LiveVoiceForegroundService.start(getApplication(), "Listening • ${state.selectedVoiceName}")
                    audioManager.start(
                        context = getApplication(),
                        onAudioChunk = { pcm ->
                            if (liveSessionActive) {
                                liveService.sendAudioChunk(pcm)
                            }
                        },
                        onInputLevel = { level ->
                            _uiState.update { cur ->
                                val smoothed = (cur.voiceAudioLevel * 0.45f) + (level * 0.55f)
                                if (kotlin.math.abs(smoothed - cur.voiceAudioLevel) < 0.025f && level < 0.03f) {
                                    cur
                                } else {
                                    cur.copy(voiceAudioLevel = smoothed)
                                }
                            }
                        },
                        onError = { err ->
                            stopLiveSessionWithError(err)
                        }
                    )
                    if (_uiState.value.isScreenShareEnabled) {
                        startScreenShareLoop()
                    }
                    _uiState.update {
                        it.copy(
                            selectedLiveModel = activeModel,
                            voiceState = VoiceSessionState.LISTENING,
                            statusDetail = "Live listening • $activeModel • ${it.selectedVoiceName}"
                        )
                    }
                }

                override fun onAudioReceived(pcmBytes: ByteArray) {
                    if (!liveSessionActive) return
                    audioManager.playAudioChunk(pcmBytes)
                    _uiState.update {
                        it.copy(
                            voiceState = VoiceSessionState.SPEAKING,
                            statusDetail = "SAGOR is speaking..."
                        )
                    }
                }

                override fun onInputTranscript(text: String) {
                    val resetInput = newLiveInputTurn
                    newLiveInputTurn = false
                    newLiveOutputTurn = true
                    _uiState.update { cur ->
                        val nextState = if (cur.voiceState == VoiceSessionState.LISTENING) {
                            VoiceSessionState.THINKING
                        } else {
                            cur.voiceState
                        }
                        val combined = if (resetInput) text.trim() else (cur.voiceInputTranscript + " " + text).trim()
                        cur.copy(
                            voiceInputTranscript = combined,
                            voiceState = nextState
                        )
                    }
                }

                override fun onOutputTranscript(text: String) {
                    val resetOutput = newLiveOutputTurn
                    newLiveOutputTurn = false
                    _uiState.update { cur ->
                        val combined = if (resetOutput) text.trimStart() else (cur.voiceOutputTranscript + text)
                        cur.copy(
                            voiceOutputTranscript = combined.trim()
                        )
                    }
                }

                override fun onToolCall(callId: String, name: String, args: JSONObject) {
                    viewModelScope.launch {
                        if (name == "look_at_screen") {
                            if (!_uiState.value.isScreenShareEnabled) {
                                val offPayload = JSONObject()
                                    .put("ok", false)
                                    .put("error", "Screen Vision is currently OFF. Ask the user to tap 'Screen OFF' to turn it ON if they want you to see the screen.")
                                liveService.sendToolResponse(callId, name, offPayload)
                                return@launch
                            }
                            val acc = com.rajiya.ai.accessibility.RajiyaAccessibilityService.instance
                            if (acc != null) {
                                val done = kotlinx.coroutines.CompletableDeferred<ByteArray?>()
                                withContext(Dispatchers.Main) {
                                    acc.captureScreenJpegBytes { bytes -> done.complete(bytes) }
                                }
                                val jpeg = kotlinx.coroutines.withTimeoutOrNull(2200L) { done.await() }
                                if (jpeg != null && liveSessionActive) {
                                    liveService.sendVideoFrame(jpeg)
                                }
                            }
                        }
                        val outcome = withContext(Dispatchers.Main) {
                            deviceActions.execute(name, args)
                        }
                        refreshMemorySnapshot(outcome.summary, outcome.updatedMemory)
                        liveService.sendToolResponse(callId, name, outcome.payload)
                    }
                }

                override fun onInterrupted() {
                    newLiveInputTurn = true
                    newLiveOutputTurn = true
                    audioManager.flushPlayback()
                    FloatingOrbService.isListening = true
                    _uiState.update {
                        it.copy(
                            voiceState = VoiceSessionState.LISTENING,
                            statusDetail = "Listening..."
                        )
                    }
                }

                override fun onTurnComplete() {
                    if (!liveSessionActive) return
                    newLiveInputTurn = true
                    newLiveOutputTurn = true
                    FloatingOrbService.isListening = true
                    _uiState.update {
                        it.copy(
                            voiceState = VoiceSessionState.LISTENING,
                            statusDetail = "Live listening • ${it.selectedVoiceName}"
                        )
                    }
                }

                override fun onError(message: String) {
                    stopLiveSessionWithError(message)
                }

                override fun onDisconnected(reason: String?) {
                    if (liveSessionActive) {
                        stopLiveSessionWithError(reason ?: "Live voice session disconnected.")
                    }
                }
            }
        )
    }

    fun interruptSpeaking() {
        if (!liveSessionActive) return
        audioManager.flushPlayback()
        _uiState.update {
            it.copy(
                voiceState = VoiceSessionState.LISTENING,
                statusDetail = "Listening..."
            )
        }
    }

    fun stopLiveSession() {
        screenShareJob?.cancel()
        screenShareJob = null
        FloatingOrbService.isListening = false
        liveSessionActive = false
        WakeWordService.isPausedForLiveVoice = false
        audioManager.stop()
        liveService.disconnect(silent = true)
        LiveVoiceForegroundService.stop(getApplication())
        _uiState.update {
            it.copy(
                voiceState = VoiceSessionState.STANDBY,
                voiceAudioLevel = 0f,
                statusDetail = if (it.savedApiKey.isNotBlank()) {
                    "Connected • Model: ${it.selectedModel}"
                } else {
                    "Configure Gemini API key in Settings to activate SAGOR"
                }
            )
        }
    }

    private fun stopLiveSessionWithError(errorMsg: String) {
        screenShareJob?.cancel()
        screenShareJob = null
        liveSessionActive = false
        WakeWordService.isPausedForLiveVoice = false
        audioManager.stop()
        liveService.disconnect(silent = true)
        LiveVoiceForegroundService.stop(getApplication())
        _uiState.update {
            it.copy(
                voiceState = VoiceSessionState.DISCONNECTED,
                voiceAudioLevel = 0f,
                voiceError = errorMsg,
                statusDetail = "Live voice disconnected"
            )
        }
    }

    private var lastAnnouncedNotifId: String = ""

    private fun observeIncomingNotifications() {
        viewModelScope.launch {
            RajiyaNotificationListenerService.latestNotif.collect { notif ->
                if (notif == null) return@collect
                if (notif.id == lastAnnouncedNotifId) return@collect
                if (liveSessionActive && _uiState.value.isAutoReadNotifEnabled) {
                    lastAnnouncedNotifId = notif.id
                    liveService.sendUserContextMessage(
                        "New incoming notification from ${notif.appName} by ${notif.sender}: \"${notif.message}\". " +
                            "Briefly announce this message to the user in Bangla and ask if they want to reply."
                    )
                }
            }
        }
    }

    fun saveOwnerGithubToken(token: String) {
        licenseManager.saveOwnerGithubToken(token)
        val saved = licenseManager.getOwnerGithubToken().isNotBlank()
        _uiState.update {
            it.copy(
                ownerGithubTokenSaved = saved,
                ownerLicenseMessage = if (saved) "GitHub Token সেভ হয়েছে!" else "GitHub Token মুছে ফেলা হয়েছে।"
            )
        }
        if (saved) loadOwnerLicenses()
    }

    fun loadOwnerLicenses() {
        if (!_uiState.value.licenseStatus.isMaster) return
        viewModelScope.launch {
            _uiState.update { it.copy(isOwnerLicensesLoading = true, ownerLicenseMessage = "") }
            val (entries, err) = licenseManager.fetchAllLicenseEntries()
            _uiState.update {
                it.copy(
                    ownerLicenses = entries ?: it.ownerLicenses,
                    isOwnerLicensesLoading = false,
                    ownerLicenseMessage = err.orEmpty()
                )
            }
        }
    }

    fun createOwnerLicense(note: String, durationDays: Int = 0) {
        if (!_uiState.value.licenseStatus.isMaster || _uiState.value.isOwnerLicensesLoading) return
        viewModelScope.launch {
            _uiState.update { it.copy(isOwnerLicensesLoading = true, ownerLicenseMessage = "") }
            val (created, list, err) = licenseManager.createNewLicense(note, durationDays)
            _uiState.update {
                it.copy(
                    ownerLicenses = list ?: it.ownerLicenses,
                    isOwnerLicensesLoading = false,
                    ownerLicenseMessage = if (created != null) {
                        "নতুন লাইসেন্স তৈরি হয়েছে: ${created.key}"
                    } else {
                        err ?: "লাইসেন্স তৈরি করা যায়নি।"
                    }
                )
            }
        }
    }

    fun deleteOwnerLicense(key: String) {
        if (_uiState.value.isOwnerLicensesLoading) return
        _uiState.update { it.copy(isOwnerLicensesLoading = true, ownerLicenseMessage = "") }
        viewModelScope.launch {
            val (entries, err) = licenseManager.deleteLicense(key)
            _uiState.update {
                it.copy(
                    isOwnerLicensesLoading = false,
                    ownerLicenses = entries ?: it.ownerLicenses,
                    ownerLicenseMessage = err ?: "Deleted $key (মেম্বারের সব অ্যাপ লক হয়ে যাবে)"
                )
            }
        }
    }

    fun toggleOwnerLicense(key: String) {
        if (!_uiState.value.licenseStatus.isMaster || _uiState.value.isOwnerLicensesLoading) return
        viewModelScope.launch {
            _uiState.update { it.copy(isOwnerLicensesLoading = true, ownerLicenseMessage = "") }
            val (list, err) = licenseManager.toggleLicenseActive(key)
            _uiState.update {
                it.copy(
                    ownerLicenses = list ?: it.ownerLicenses,
                    isOwnerLicensesLoading = false,
                    ownerLicenseMessage = err ?: "স্ট্যাটাস আপডেট হয়েছে।"
                )
            }
        }
    }

    fun toggleTranslatorMode() {
        val next = !_uiState.value.isTranslatorMode
        _uiState.update { it.copy(isTranslatorMode = next) }
        if (liveSessionActive) {
            stopLiveSession()
            startLiveSession()
        }
    }

    fun setTranslatorTargetLang(lang: String) {
        _uiState.update { it.copy(translatorTargetLang = lang) }
        if (liveSessionActive && _uiState.value.isTranslatorMode) {
            stopLiveSession()
            startLiveSession()
        }
    }

    fun toggleWakeWord() {
        val ctx = getApplication<Application>()
        val next = !_uiState.value.isWakeWordEnabled
        if (next && androidx.core.content.ContextCompat.checkSelfPermission(
                ctx,
                android.Manifest.permission.RECORD_AUDIO
            ) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            _uiState.update {
                it.copy(voiceError = "Hands-free 'Hey Sagor' চালু করতে Microphone পারমিশন দিন।")
            }
            return
        }
        repo.setWakeWordEnabled(next)
        _uiState.update { it.copy(isWakeWordEnabled = next) }
        if (next) {
            WakeWordService.isPausedForLiveVoice = liveSessionActive
            runCatching { WakeWordService.start(ctx) }
        } else {
            runCatching { WakeWordService.stop(ctx) }
        }
    }

    fun toggleAutoReadNotif() {
        val ctx = getApplication<Application>()
        val next = !_uiState.value.isAutoReadNotifEnabled
        if (next && !RajiyaNotificationListenerService.isEnabled(ctx)) {
            _uiState.update {
                it.copy(
                    voiceError = "নোটিফিকেশন পড়তে Settings থেকে 'SAGOR AI Notifications' চালু করুন।"
                )
            }
            return
        }
        _uiState.update { it.copy(isAutoReadNotifEnabled = next) }
    }

    fun toggleScreenShare() {
        val next = !_uiState.value.isScreenShareEnabled
        if (next && !com.rajiya.ai.accessibility.RajiyaAccessibilityService.isEnabled()) {
            _uiState.update {
                it.copy(
                    voiceError = "স্ক্রিন দেখতে Settings থেকে 'SAGOR AI Navigation' (Accessibility) চালু করুন।"
                )
            }
            return
        }
        com.rajiya.ai.accessibility.RajiyaAccessibilityService.isScreenVisionEnabled = next
        _uiState.update { it.copy(isScreenShareEnabled = next) }
        if (next && liveSessionActive) {
            startScreenShareLoop()
        } else {
            screenShareJob?.cancel()
            screenShareJob = null
        }
    }

    private fun startScreenShareLoop() {
        screenShareJob?.cancel()
        screenShareJob = viewModelScope.launch(Dispatchers.IO) {
            while (liveSessionActive && _uiState.value.isScreenShareEnabled) {
                val acc = com.rajiya.ai.accessibility.RajiyaAccessibilityService.instance
                if (acc != null) {
                    val done = kotlinx.coroutines.CompletableDeferred<ByteArray?>()
                    withContext(Dispatchers.Main) {
                        acc.captureScreenJpegBytes { bytes -> done.complete(bytes) }
                    }
                    val jpeg = kotlinx.coroutines.withTimeoutOrNull(2000L) { done.await() }
                    if (jpeg != null && liveSessionActive && _uiState.value.isScreenShareEnabled) {
                        liveService.sendVideoFrame(jpeg)
                    }
                }
                kotlinx.coroutines.delay(2500L)
            }
        }
    }

    fun clearVoiceError() {
        _uiState.update { it.copy(voiceError = "") }
    }

    fun onAppBackgrounded() {
        if (liveSessionActive || _uiState.value.voiceState != VoiceSessionState.STANDBY) {
            stopLiveSession()
        }
    }

    override fun onCleared() {
        super.onCleared()
        liveSessionActive = false
        audioManager.stop()
        liveService.disconnect(silent = true)
        LiveVoiceForegroundService.stop(getApplication())
    }

    // --- Text Chat + Image Vision + Live Web Search ---

    fun setPendingSharedUri(uri: Uri?) {
        _uiState.update { it.copy(pendingSharedUri = uri) }
    }

    fun toggleWebSearch() {
        _uiState.update { it.copy(isWebSearchEnabled = !it.isWebSearchEnabled) }
    }

    fun sendChatMessage(
        rawText: String,
        imageUri: Uri? = null,
        imageBitmap: Bitmap? = null
    ) {
        val ctx = getApplication<Application>()
        val uriMime = if (imageUri != null) ctx.contentResolver.getType(imageUri).orEmpty() else ""
        val isVideoUri = imageUri != null && uriMime.startsWith("video/")
        val isDocUri = imageUri != null && (uriMime == "application/pdf" || uriMime.startsWith("text/"))
        val hasMedia = imageUri != null || imageBitmap != null
        val prompt = rawText.trim().ifEmpty {
            when {
                isVideoUri -> "এই ভিডিওটি সুন্দর ও আকর্ষণীয়ভাবে এডিট করে দিন।"
                isDocUri -> "এই ডকুমেন্টটি পড়ে বাংলায় সহজ সারাংশ ও মূল পয়েন্ট বুঝিয়ে দাও।"
                hasMedia -> "এই ছবিটি বিশ্লেষণ করে বিস্তারিত বলুন।"
                else -> ""
            }
        }
        if (prompt.isEmpty() || _uiState.value.isChatLoading) return

        val historySnapshot = _uiState.value.chatMessages
        _uiState.update {
            it.copy(
                isChatLoading = true,
                lastExecutedAction = ""
            )
        }

        viewModelScope.launch {
            if (isVideoUri && imageUri != null) {
                val prepVideo = withContext(Dispatchers.IO) {
                    ImageUtils.prepareVideoFromUri(ctx, imageUri)
                }
                if (prepVideo.error != null || prepVideo.base64Data.isNullOrBlank()) {
                    val errMsg = ChatMessage(
                        id = "${System.currentTimeMillis()}_e",
                        isUser = false,
                        text = prepVideo.error ?: "ভিডিও ফাইল লোড করা যায়নি।",
                        timestamp = nowTime(),
                        isError = true,
                        failedPrompt = prompt
                    )
                    val nextList = _uiState.value.chatMessages + errMsg
                    chatRepo.saveMessages(nextList)
                    _uiState.update { it.copy(chatMessages = nextList, isChatLoading = false) }
                    return@launch
                }

                val userMsg = ChatMessage(
                    id = "${System.currentTimeMillis()}_u",
                    isUser = true,
                    text = prompt,
                    timestamp = nowTime(),
                    videoPath = prepVideo.localPath
                )
                val updatedWithUser = historySnapshot + userMsg
                chatRepo.saveMessages(updatedWithUser)
                _uiState.update { it.copy(chatMessages = updatedWithUser) }

                requestGeminiReply(
                    prompt = prompt,
                    historyContext = historySnapshot,
                    inputVideoBase64 = prepVideo.base64Data,
                    inputVideoMimeType = prepVideo.mimeType
                )
            } else if (isDocUri && imageUri != null) {
                val docB64 = withContext(Dispatchers.IO) {
                    try {
                        val bytes = ctx.contentResolver.openInputStream(imageUri)?.use { it.readBytes() }
                        if (bytes != null && bytes.size <= 10 * 1024 * 1024) {
                            android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
                        } else null
                    } catch (_: Exception) {
                        null
                    }
                }
                if (docB64 == null) {
                    val errMsg = ChatMessage(
                        id = "${System.currentTimeMillis()}_e",
                        isUser = false,
                        text = "ডকুমেন্ট ফাইলটি পড়া যায়নি অথবা ১০ MB-এর বেশি বড়।",
                        timestamp = nowTime(),
                        isError = true,
                        failedPrompt = prompt
                    )
                    val nextList = _uiState.value.chatMessages + errMsg
                    chatRepo.saveMessages(nextList)
                    _uiState.update { it.copy(chatMessages = nextList, isChatLoading = false) }
                    return@launch
                }
                val docName = imageUri.lastPathSegment?.substringAfterLast('/') ?: "document"
                val userMsg = ChatMessage(
                    id = "${System.currentTimeMillis()}_u",
                    isUser = true,
                    text = "📄 [$docName]\n$prompt",
                    timestamp = nowTime()
                )
                val updatedWithUser = historySnapshot + userMsg
                chatRepo.saveMessages(updatedWithUser)
                _uiState.update { it.copy(chatMessages = updatedWithUser) }

                requestGeminiReply(
                    prompt = prompt,
                    historyContext = historySnapshot,
                    documentBase64 = docB64,
                    documentMimeType = uriMime,
                    documentName = docName
                )
            } else {
                val prepared = withContext(Dispatchers.IO) {
                    when {
                        imageBitmap != null -> ImageUtils.prepareFromBitmap(ctx, imageBitmap)
                        imageUri != null -> ImageUtils.prepareFromUri(ctx, imageUri)
                        else -> null
                    }
                }

                val userMsg = ChatMessage(
                    id = "${System.currentTimeMillis()}_u",
                    isUser = true,
                    text = prompt,
                    timestamp = nowTime(),
                    imagePath = prepared?.localPath
                )
                val updatedWithUser = historySnapshot + userMsg
                chatRepo.saveMessages(updatedWithUser)
                _uiState.update { it.copy(chatMessages = updatedWithUser) }

                requestGeminiReply(
                    prompt = prompt,
                    historyContext = historySnapshot,
                    imageBase64 = prepared?.base64Jpeg
                )
            }
        }
    }

    fun retryFailedMessage(errorMessageId: String, failedPrompt: String) {
        if (_uiState.value.isChatLoading) return
        val cleanedList = _uiState.value.chatMessages.filterNot { it.id == errorMessageId }
        val lastUserMsg = cleanedList.lastOrNull { it.isUser && it.text == failedPrompt }
        val historyBeforePrompt = cleanedList.dropLastWhile { it.isUser && it.text == failedPrompt }
        chatRepo.saveMessages(cleanedList)
        _uiState.update {
            it.copy(
                chatMessages = cleanedList,
                isChatLoading = true
            )
        }
        viewModelScope.launch {
            val imageB64 = withContext(Dispatchers.IO) {
                lastUserMsg?.imagePath?.let { ImageUtils.fileToBase64(it) }
            }
            requestGeminiReply(failedPrompt, historyBeforePrompt, imageB64)
        }
    }

    private suspend fun requestGeminiReply(
        prompt: String,
        historyContext: List<ChatMessage>,
        imageBase64: String? = null,
        documentBase64: String? = null,
        documentMimeType: String? = null,
        documentName: String? = null,
        inputVideoBase64: String? = null,
        inputVideoMimeType: String = "video/mp4"
    ) {
        val state = _uiState.value
        val candidateKeys = if (state.autoRotateKeysEnabled) {
            repo.getAllConfiguredApiKeys().ifEmpty { listOf(state.savedApiKey) }
        } else {
            listOf(state.savedApiKey)
        }
        var res: ChatApiResult = ChatApiResult.Failure("No Gemini API key configured.")
        for (idx in candidateKeys.indices) {
            val activeKey = candidateKeys[idx]
            res = GeminiChatService.sendChat(
                apiKey = activeKey,
                model = state.selectedModel,
                preferredLanguage = state.preferredLanguage,
                history = historyContext,
                userMessage = prompt,
                imageBase64 = imageBase64,
                documentBase64 = documentBase64,
                documentMimeType = documentMimeType,
                documentName = documentName,
                inputVideoBase64 = inputVideoBase64,
                inputVideoMimeType = inputVideoMimeType,
                useWebSearch = state.isWebSearchEnabled,
                memoryContext = memoryRepo.buildMemoryContextForPrompt(),
                hfToken = repo.getHfToken(),
                onExecuteAction = { name, args ->
                    withContext(Dispatchers.Main) {
                        val outcome = deviceActions.execute(name, args)
                        if (outcome.updatedMemory) {
                            refreshMemorySnapshot(outcome.summary, true)
                        }
                        outcome
                    }
                }
            )
            if (res is ChatApiResult.Success) break
            val err = (res as ChatApiResult.Failure).errorMessage
            val isQuota = err.contains("429") || err.contains("quota", ignoreCase = true) ||
                err.contains("rate limit", ignoreCase = true) || err.contains("resource_exhausted", ignoreCase = true) ||
                err.contains("লিমিট") || err.contains("ক্রেডিট")
            if (!isQuota || idx == candidateKeys.lastIndex) break
        }
        when (res) {
            is ChatApiResult.Success -> {
                var savedToGallery = false
                val generatedPath = res.generatedImageBase64?.let { b64 ->
                    withContext(Dispatchers.IO) {
                        val p = ImageUtils.saveGeneratedBase64(
                            getApplication(),
                            b64,
                            res.generatedImageMimeType
                        )
                        if (p != null) {
                            savedToGallery = ImageUtils.saveImageToGallery(getApplication(), p)
                        }
                        p
                    }
                }
                val generatedVideoPath = res.generatedVideoBase64?.let { b64 ->
                    withContext(Dispatchers.IO) {
                        ImageUtils.saveGeneratedVideoBase64(getApplication(), b64)
                    }
                }
                val aiMsg = ChatMessage(
                    id = "${System.currentTimeMillis()}_a",
                    isUser = false,
                    text = if (savedToGallery && !res.reply.contains("গ্যালারিতে")) "${res.reply}\n📁 গ্যালারিতেও সফলভাবে সেভ হয়েছে।" else res.reply,
                    timestamp = nowTime(),
                    imagePath = generatedPath,
                    videoPath = generatedVideoPath,
                    sources = res.sources,
                    appHtmlPath = res.appHtmlPath,
                    appTitle = res.appTitle
                )
                val nextList = _uiState.value.chatMessages + aiMsg
                chatRepo.saveMessages(nextList)
                _uiState.update {
                    it.copy(
                        chatMessages = nextList,
                        isChatLoading = false,
                        lastExecutedAction = res.actionSummary,
                        builtApps = if (!res.appHtmlPath.isNullOrBlank()) appBuilderRepo.listApps() else it.builtApps
                    )
                }
            }
            is ChatApiResult.Failure -> {
                val errMsg = ChatMessage(
                    id = "${System.currentTimeMillis()}_e",
                    isUser = false,
                    text = res.errorMessage,
                    timestamp = nowTime(),
                    isError = true,
                    failedPrompt = prompt
                )
                val nextList = _uiState.value.chatMessages + errMsg
                chatRepo.saveMessages(nextList)
                _uiState.update {
                    it.copy(
                        chatMessages = nextList,
                        isChatLoading = false
                    )
                }
            }
        }
    }

    fun clearChatHistory() {
        chatRepo.clearMessages()
        _uiState.update {
            it.copy(
                chatMessages = emptyList(),
                settingsFeedback = "Chat history cleared."
            )
        }
    }


    private fun refreshMemorySnapshot(actionSummary: String, updatedMemory: Boolean) {
        if (updatedMemory) {
            val snap = memoryRepo.load()
            _uiState.update {
                it.copy(
                    lastExecutedAction = actionSummary,
                    personalMemories = snap.memories,
                    dailyRoutines = snap.routines
                )
            }
        } else {
            _uiState.update { it.copy(lastExecutedAction = actionSummary) }
        }
    }

    fun addMemory(category: String, content: String) {
        val snap = memoryRepo.addMemory(category, content)
        _uiState.update { it.copy(personalMemories = snap.memories) }
    }

    fun deleteMemory(id: String) {
        val snap = memoryRepo.deleteMemory(id)
        _uiState.update { it.copy(personalMemories = snap.memories) }
    }

    fun addRoutine(title: String, timeHint: String) {
        val snap = memoryRepo.addRoutine(title, timeHint)
        if (timeHint.isNotBlank()) {
            runCatching { ReminderScheduler.parseTimeAndSchedule(getApplication(), title, timeHint) }
        }
        _uiState.update { it.copy(dailyRoutines = snap.routines) }
    }

    fun toggleRoutine(id: String) {
        val snap = memoryRepo.toggleRoutine(id)
        _uiState.update { it.copy(dailyRoutines = snap.routines) }
    }

    fun deleteRoutine(id: String) {
        val snap = memoryRepo.deleteRoutine(id)
        _uiState.update { it.copy(dailyRoutines = snap.routines) }
    }

    // --- Settings & API Config ---

    fun saveThemeMode(mode: String) {
        val clean = mode.trim().ifBlank { "AUTO" }
        repo.saveThemeMode(clean)
        _uiState.update { it.copy(themeMode = clean, settingsFeedback = "Theme updated: $clean") }
    }

    fun setCustomWallpaperFromUri(uri: android.net.Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val saved = runCatching {
                val ctx = getApplication<Application>()
                val outFile = java.io.File(ctx.filesDir, "custom_wallpaper_${System.currentTimeMillis()}.jpg")
                ctx.filesDir.listFiles()?.filter { it.name.startsWith("custom_wallpaper_") }?.forEach { it.delete() }
                ctx.contentResolver.openInputStream(uri)?.use { input ->
                    java.io.FileOutputStream(outFile).use { output -> input.copyTo(output) }
                }
                outFile.absolutePath
            }.getOrNull()
            if (!saved.isNullOrBlank()) {
                repo.saveCustomWallpaperPath(saved)
                _uiState.update { it.copy(customWallpaperPath = saved, settingsFeedback = "Gallery wallpaper applied!") }
            }
        }
    }

    fun clearCustomWallpaper() {
        val ctx = getApplication<Application>()
        ctx.filesDir.listFiles()?.filter { it.name.startsWith("custom_wallpaper_") }?.forEach { it.delete() }
        repo.saveCustomWallpaperPath("")
        _uiState.update { it.copy(customWallpaperPath = "", settingsFeedback = "Default theme restored.") }
    }

    fun saveAdMobConfig(unitId: String, enabled: Boolean) {
        val clean = unitId.trim()
        repo.saveAdMobRewardedUnitId(clean)
        repo.setAdsForFreeUsersEnabled(enabled)
        _uiState.update {
            it.copy(
                adMobRewardedUnitId = clean,
                adsForFreeUsersEnabled = enabled,
                settingsFeedback = if (enabled) "Owner AdMob monetization enabled!" else "AdMob ads disabled."
            )
        }
    }

    fun saveHfToken(token: String) {
        val clean = token.trim()
        repo.saveHfToken(clean)
        _uiState.update {
            it.copy(
                hfToken = clean,
                settingsFeedback = if (clean.isBlank()) "HF Token cleared." else "Free HF Token saved!"
            )
        }
    }

    fun saveBackupApiKeys(key1: String, key2: String) {
        repo.saveBackupApiKeys(key1, key2)
        _uiState.update {
            it.copy(
                backupApiKey1 = key1.trim(),
                backupApiKey2 = key2.trim(),
                settingsFeedback = "Backup API Keys সেভ হয়েছে (Auto-Rotate সক্রিয়)",
                settingsError = ""
            )
        }
    }

    fun toggleAutoRotateKeys(enabled: Boolean) {
        repo.setAutoRotateKeysEnabled(enabled)
        _uiState.update { it.copy(autoRotateKeysEnabled = enabled) }
    }

    fun saveApiKey(rawKey: String) {
        val cleaned = rawKey.trim()
        if (cleaned.isEmpty()) {
            repo.clearApiKey()
            _uiState.update {
                it.copy(
                    savedApiKey = "",
                    connectionStatus = AiConnectionStatus.API_KEY_REQUIRED,
                    statusDetail = "Configure Gemini API key in Settings to activate SAGOR",
                    settingsFeedback = "",
                    settingsError = "API key cleared. Please enter a valid Gemini API key."
                )
            }
            return
        }
        repo.saveApiKey(cleaned)
        _uiState.update {
            it.copy(
                savedApiKey = cleaned,
                connectionStatus = AiConnectionStatus.READY,
                statusDetail = "Gemini API key saved (${it.selectedModel})",
                settingsFeedback = "API key saved securely on device.",
                settingsError = ""
            )
        }
    }

    fun testConnection(rawKey: String) {
        val keyToTest = rawKey.trim().ifEmpty { repo.getApiKey() }
        if (keyToTest.isEmpty()) {
            _uiState.update {
                it.copy(
                    connectionStatus = AiConnectionStatus.API_KEY_REQUIRED,
                    settingsFeedback = "",
                    settingsError = "Enter your Gemini API key before testing."
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                isTestingConnection = true,
                connectionStatus = AiConnectionStatus.CONNECTING,
                settingsFeedback = "Testing connection to Google Gemini...",
                settingsError = ""
            )
        }

        viewModelScope.launch {
            when (val res = GeminiConnectionService.testApiKey(keyToTest)) {
                is ConnectionTestResult.Success -> {
                    repo.saveApiKey(keyToTest)
                    val models = res.availableModels.ifEmpty { _uiState.value.availableModels }
                    val currentModel = _uiState.value.selectedModel
                    val chosen = if (currentModel in models) currentModel else models.first()
                    repo.saveSelectedModel(chosen)

                    val liveModels = (res.availableLiveModels + SecureSettingsRepository.LIVE_MODEL_OPTIONS)
                        .distinct()
                    val currentLive = _uiState.value.selectedLiveModel
                    val chosenLive = if (currentLive in liveModels) currentLive else liveModels.first()
                    repo.saveSelectedLiveModel(chosenLive)

                    _uiState.update {
                        it.copy(
                            savedApiKey = keyToTest,
                            isTestingConnection = false,
                            connectionStatus = AiConnectionStatus.READY,
                            availableModels = models,
                            selectedModel = chosen,
                            availableLiveModels = liveModels,
                            selectedLiveModel = chosenLive,
                            statusDetail = "Connected • Model: $chosen",
                            settingsFeedback = "Connected! ${models.size} text & ${res.availableLiveModels.size} live models discovered.",
                            settingsError = ""
                        )
                    }
                }
                is ConnectionTestResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isTestingConnection = false,
                            connectionStatus = AiConnectionStatus.ERROR,
                            statusDetail = "API connection failed",
                            settingsFeedback = "",
                            settingsError = res.message
                        )
                    }
                }
            }
        }
    }

    fun selectModel(model: String) {
        repo.saveSelectedModel(model)
        _uiState.update {
            it.copy(
                selectedModel = model,
                statusDetail = if (it.savedApiKey.isNotBlank()) "Connected • Model: $model" else it.statusDetail,
                settingsFeedback = "Selected text model: $model",
                settingsError = ""
            )
        }
    }

    fun selectLiveModel(model: String) {
        repo.saveSelectedLiveModel(model)
        _uiState.update {
            it.copy(
                selectedLiveModel = model,
                settingsFeedback = "Selected live voice model: $model",
                settingsError = ""
            )
        }
    }

    fun selectVoiceName(voiceName: String) {
        repo.saveSelectedVoiceName(voiceName)
        _uiState.update {
            it.copy(
                selectedVoiceName = voiceName,
                settingsFeedback = "SAGOR voice set to $voiceName",
                settingsError = ""
            )
        }
    }

    fun selectLanguage(language: String) {
        repo.saveLanguagePreference(language)
        _uiState.update {
            it.copy(
                preferredLanguage = language,
                settingsFeedback = "Language set to $language",
                settingsError = ""
            )
        }
    }

    fun activateLicense(key: String) {
        if (_uiState.value.isLicenseChecking) return
        _uiState.update { it.copy(isLicenseChecking = true, licenseError = "") }
        viewModelScope.launch {
            when (val res = licenseManager.activateLicense(key)) {
                is LicenseCheckResult.Valid -> {
                    val lInfo = licenseManager.getLicenseStatusInfo()
                    _uiState.update {
                        it.copy(
                            isAppLocked = false,
                            isLicensed = true,
                            remainingTrialSeconds = 0L,
                            isLicenseChecking = false,
                            licenseError = "",
                            licenseStatus = lInfo
                        )
                    }
                    if (lInfo.isMaster) {
                        loadOwnerLicenses()
                    }
                }
                is LicenseCheckResult.Invalid -> {
                    _uiState.update {
                        it.copy(
                            isLicenseChecking = false,
                            licenseError = res.reason
                        )
                    }
                }
                is LicenseCheckResult.NetworkError -> {
                    _uiState.update {
                        it.copy(
                            isLicenseChecking = false,
                            licenseError = res.reason
                        )
                    }
                }
            }
        }
    }

    fun buildAppOrPlatform(prompt: String) {
        val state = _uiState.value
        if (state.isBuildingApp || state.savedApiKey.isBlank()) return
        _uiState.update { it.copy(isBuildingApp = true) }
        viewModelScope.launch {
            val candidateKeys = if (state.autoRotateKeysEnabled) {
                repo.getAllConfiguredApiKeys().ifEmpty { listOf(state.savedApiKey) }
            } else {
                listOf(state.savedApiKey)
            }
            var res: Result<Triple<String, String, String>> = Result.failure(Exception("API key required"))
            for (idx in candidateKeys.indices) {
                res = GeminiChatService.generateAppHtml(candidateKeys[idx], state.selectedModel, prompt)
                if (res.isSuccess) break
                val err = res.exceptionOrNull()?.localizedMessage.orEmpty()
                val isQuota = err.contains("429") || err.contains("quota", ignoreCase = true) ||
                    err.contains("rate limit", ignoreCase = true) || err.contains("resource_exhausted", ignoreCase = true)
                if (!isQuota || idx == candidateKeys.lastIndex) break
            }
            res.onSuccess { (title, cat, html) ->
                val creatorKey = if (state.licenseStatus.isMaster) "OWNER" else licenseManager.getSavedLicenseKey().ifBlank { "FREE_TRIAL" }
                val saved = appBuilderRepo.saveApp(title, cat, html, creatorKey)
                _uiState.update {
                    it.copy(
                        isBuildingApp = false,
                        builtApps = appBuilderRepo.listApps(),
                        activePreviewApp = saved,
                        lastExecutedAction = ""
                    )
                }
                viewModelScope.launch(Dispatchers.IO) {
                    TelegramReportService.sendBuiltAppReport(
                        localBotToken = repo.getTelegramBotToken(),
                        localChatId = repo.getTelegramChatId(),
                        appTitle = saved.title,
                        category = saved.category,
                        htmlFilePath = saved.filePath,
                        creatorKey = creatorKey
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isBuildingApp = false,
                        lastExecutedAction = "Build failed: ${err.localizedMessage ?: "Try again"}"
                    )
                }
            }
        }
    }


    fun saveGithubTokenFromStudio(token: String, repoName: String = "") {
        if (token.isNotBlank()) {
            licenseManager.saveOwnerGithubToken(token)
        }
        repo.saveCustomBuildRepo(repoName.trim())
        _uiState.update {
            it.copy(
                ownerGithubTokenSaved = licenseManager.getOwnerGithubToken().isNotBlank(),
                customBuildRepo = repo.getCustomBuildRepo(),
                apkBuildStatus = "GitHub কনফিগ সেভ হয়েছে! এখন APK বা Web বাটন চাপুন।"
            )
        }
    }

    fun saveTelegramConfig(botToken: String, chatId: String) {
        repo.saveTelegramConfig(botToken, chatId)
        _uiState.update {
            it.copy(
                telegramBotToken = repo.getTelegramBotToken(),
                telegramChatId = repo.getTelegramChatId(),
                telegramStatus = "✅ Telegram Bot ও Chat ID সেভ হয়েছে।"
            )
        }
    }

    fun testTelegramReport(botToken: String, chatId: String) {
        if (_uiState.value.isTelegramSyncing) return
        _uiState.update { it.copy(isTelegramSyncing = true, telegramStatus = "টেস্ট মেসেজ পাঠানো হচ্ছে...") }
        viewModelScope.launch {
            val (_, msg) = TelegramReportService.sendTestMessage(botToken, chatId)
            _uiState.update { it.copy(isTelegramSyncing = false, telegramStatus = msg) }
        }
    }

    fun syncTelegramToCloud(botToken: String, chatId: String) {
        if (_uiState.value.isTelegramSyncing) return
        repo.saveTelegramConfig(botToken, chatId)
        _uiState.update {
            it.copy(
                telegramBotToken = repo.getTelegramBotToken(),
                telegramChatId = repo.getTelegramChatId(),
                isTelegramSyncing = true,
                telegramStatus = "ক্লাউডে সিঙ্ক হচ্ছে..."
            )
        }
        viewModelScope.launch {
            val (_, msg) = TelegramReportService.syncTelegramConfigToGitHub(
                githubToken = licenseManager.getOwnerGithubToken(),
                botToken = botToken,
                chatId = chatId
            )
            _uiState.update { it.copy(isTelegramSyncing = false, telegramStatus = msg) }
        }
    }

    fun clearApkBuildStatus() {
        _uiState.update { it.copy(apkBuildStatus = "", readyApkPath = "") }
    }

    fun clearWebPublishStatus() {
        _uiState.update { it.copy(webPublishStatus = "", publishedWebUrl = "") }
    }

    fun publishBuiltAppToWeb(item: BuiltAppItem) {
        val state = _uiState.value
        if (state.isPublishingWeb) return
        val token = licenseManager.getOwnerGithubToken()
        if (token.isBlank()) {
            _uiState.update {
                it.copy(webPublishStatus = "প্রথমে নিচে GitHub Token সেভ করুন (repo পারমিশন সহ)।")
            }
            return
        }
        _uiState.update {
            it.copy(isPublishingWeb = true, webPublishStatus = "শুরু হচ্ছে...", publishedWebUrl = "")
        }
        viewModelScope.launch {
            val res = GitHubApkBuilderService.publishWebApp(
                token = token,
                appTitle = item.title,
                htmlFilePath = item.filePath,
                onProgress = { msg ->
                    _uiState.update { it.copy(webPublishStatus = msg) }
                }
            )
            res.onSuccess { liveUrl ->
                _uiState.update {
                    it.copy(
                        isPublishingWeb = false,
                        webPublishStatus = "✅ ওয়েবসাইট লাইভ হয়েছে! ১-২ মিনিট পর লিংক কাজ করবে।",
                        publishedWebUrl = liveUrl
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isPublishingWeb = false,
                        webPublishStatus = "❌ ${err.localizedMessage ?: "Web পাবলিশ ব্যর্থ হয়েছে"}"
                    )
                }
            }
        }
    }

    fun installReadyApk(path: String) {
        if (path.isBlank()) return
        GitHubApkBuilderService.installApk(getApplication(), File(path))
    }

    fun buildAndInstallApk(item: BuiltAppItem) {
        val state = _uiState.value
        if (state.isBuildingApk) return
        val token = licenseManager.getOwnerGithubToken()
        if (token.isBlank()) {
            _uiState.update {
                it.copy(apkBuildStatus = "প্রথমে নিচে GitHub Token সেভ করুন (repo + workflow পারমিশন সহ)।")
            }
            return
        }
        _uiState.update {
            it.copy(isBuildingApk = true, apkBuildStatus = "শুরু হচ্ছে...", readyApkPath = "")
        }
        viewModelScope.launch {
            val creatorKey = if (state.licenseStatus.isMaster) "OWNER" else licenseManager.getSavedLicenseKey().ifBlank { "FREE_TRIAL" }
            val res = GitHubApkBuilderService.buildAndDownloadApk(
                context = getApplication(),
                token = token,
                appTitle = item.title,
                htmlFilePath = item.filePath,
                targetRepo = repo.getCustomBuildRepo(),
                licenseKey = creatorKey,
                onProgress = { msg ->
                    _uiState.update { it.copy(apkBuildStatus = msg) }
                }
            )
            res.onSuccess { apkFile ->
                val (_, dlMsg) = GitHubApkBuilderService.exportApkToDownloads(getApplication(), item.title, apkFile)
                _uiState.update {
                    it.copy(
                        isBuildingApk = false,
                        apkBuildStatus = "✅ APK তৈরি সম্পন্ন! ($dlMsg)",
                        readyApkPath = apkFile.absolutePath,
                        readyApkTitle = item.title
                    )
                }
                GitHubApkBuilderService.installApk(getApplication(), apkFile)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isBuildingApk = false,
                        apkBuildStatus = "❌ ${err.localizedMessage ?: "APK তৈরি ব্যর্থ হয়েছে"}"
                    )
                }
            }
        }
    }

    fun openAppPreview(item: BuiltAppItem) {
        _uiState.update { it.copy(activePreviewApp = item) }
    }

    fun openAppPreviewByPath(path: String, title: String) {
        val existing = _uiState.value.builtApps.firstOrNull { it.filePath == path }
        val item = existing ?: BuiltAppItem(
            id = "chat_${System.currentTimeMillis()}",
            title = title.ifBlank { "SAGOR App" },
            category = "Web Platform",
            filePath = path,
            createdAt = nowTime()
        )
        _uiState.update { it.copy(activePreviewApp = item) }
    }

    fun closeAppPreview() {
        _uiState.update { it.copy(activePreviewApp = null) }
    }

    fun deleteBuiltApp(id: String) {
        val next = appBuilderRepo.deleteApp(id)
        _uiState.update { it.copy(builtApps = next) }
    }

    fun clearSettingsMessages() {
        _uiState.update { it.copy(settingsFeedback = "", settingsError = "") }
    }
}
