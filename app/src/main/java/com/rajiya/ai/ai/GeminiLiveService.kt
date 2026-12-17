package com.rajiya.ai.ai

import android.util.Base64
import com.rajiya.ai.actions.DeviceActionExecutor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

interface GeminiLiveListener {
    fun onSetupComplete(activeModel: String)
    fun onAudioReceived(pcmBytes: ByteArray)
    fun onInputTranscript(text: String)
    fun onOutputTranscript(text: String)
    fun onToolCall(callId: String, name: String, args: JSONObject)
    fun onInterrupted()
    fun onTurnComplete()
    fun onError(message: String)
    fun onDisconnected(reason: String?)
}

class GeminiLiveService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(15, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var webSocket: WebSocket? = null

    @Volatile
    private var setupCompleted = false

    @Volatile
    private var manuallyClosed = false

    @Volatile
    private var activeFallbackQueue: List<String> = emptyList()

    @Volatile
    private var fallbackIndex = 0

    fun connect(
        apiKey: String,
        liveModel: String,
        voiceName: String,
        preferredLanguage: String,
        memoryContext: String = "",
        translatorMode: Boolean = false,
        translatorTargetLang: String = "English",
        listener: GeminiLiveListener
    ) {
        disconnect(silent = true)

        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            listener.onError("Gemini API key is missing. Please configure it in Settings.")
            return
        }

        manuallyClosed = false
        setupCompleted = false

        activeFallbackQueue = listOf(
            liveModel,
            "gemini-4-live",
            "gemini-3.8-live",
            "gemini-2.5-flash-native-audio-preview-12-2025"
        ).distinct()
        fallbackIndex = 0

        openSocketForCurrentModel(
            apiKey = trimmedKey,
            voiceName = voiceName,
            preferredLanguage = preferredLanguage,
            memoryContext = memoryContext,
            translatorMode = translatorMode,
            translatorTargetLang = translatorTargetLang,
            listener = listener
        )
    }

    private fun openSocketForCurrentModel(
        apiKey: String,
        voiceName: String,
        preferredLanguage: String,
        memoryContext: String,
        translatorMode: Boolean,
        translatorTargetLang: String,
        listener: GeminiLiveListener
    ) {
        val currentModel = activeFallbackQueue.getOrElse(fallbackIndex) { "gemini-4-live" }
        setupCompleted = false

        val request = Request.Builder()
            .url(LIVE_WS_URL)
            .addHeader("x-goog-api-key", apiKey)
            .build()

        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val setupJson = buildSetupMessage(currentModel, voiceName, preferredLanguage, memoryContext, translatorMode, translatorTargetLang)
                webSocket.send(setupJson)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleServerPayload(text, currentModel, apiKey, voiceName, preferredLanguage, memoryContext, translatorMode, translatorTargetLang, listener)
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                handleServerPayload(bytes.utf8(), currentModel, apiKey, voiceName, preferredLanguage, memoryContext, translatorMode, translatorTargetLang, listener)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (this@GeminiLiveService.webSocket !== webSocket) return
                this@GeminiLiveService.webSocket = null
                if (!manuallyClosed) {
                    if (!setupCompleted && tryNextFallback(apiKey, voiceName, preferredLanguage, memoryContext, translatorMode, translatorTargetLang, listener)) {
                        return
                    }
                    val msg = if (reason.isNotBlank()) {
                        "Live session closed ($code): $reason"
                    } else if (!setupCompleted) {
                        "Live model '$currentModel' closed the session. Try switching Live Model in Settings or use Text Chat."
                    } else {
                        "Live voice session disconnected."
                    }
                    listener.onDisconnected(msg)
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (this@GeminiLiveService.webSocket !== webSocket) return
                this@GeminiLiveService.webSocket = null
                if (!manuallyClosed) {
                    val code = response?.code
                    if (!setupCompleted && (code == 404 || code == 429) &&
                        tryNextFallback(apiKey, voiceName, preferredLanguage, memoryContext, translatorMode, translatorTargetLang, listener)
                    ) {
                        return
                    }
                    val msg = when (code) {
                        401, 403 -> "Invalid or unauthorized Gemini API key (HTTP $code)."
                        404 -> "Live model '$currentModel' is not available for your API key (HTTP 404). Try another Live Model in Settings."
                        429 -> "API quota limit reached (HTTP 429). Please wait a moment and retry."
                        else -> t.message ?: "Unable to connect to Gemini Live voice service."
                    }
                    listener.onError(msg)
                    listener.onDisconnected(msg)
                }
            }
        })
    }

    private fun tryNextFallback(
        apiKey: String,
        voiceName: String,
        preferredLanguage: String,
        memoryContext: String,
        translatorMode: Boolean,
        translatorTargetLang: String,
        listener: GeminiLiveListener
    ): Boolean {
        if (fallbackIndex + 1 >= activeFallbackQueue.size) return false
        fallbackIndex += 1
        try {
            webSocket?.close(1000, "Switching live model")
        } catch (_: Exception) {
        }
        webSocket = null
        openSocketForCurrentModel(apiKey, voiceName, preferredLanguage, memoryContext, translatorMode, translatorTargetLang, listener)
        return true
    }

    fun sendUserContextMessage(text: String) {
        val ws = webSocket ?: return
        if (!setupCompleted) return
        val msg = JSONObject().put(
            "clientContent",
            JSONObject()
                .put(
                    "turns",
                    JSONArray().put(
                        JSONObject()
                            .put("role", "user")
                            .put("parts", JSONArray().put(JSONObject().put("text", text)))
                    )
                )
                .put("turnComplete", true)
        )
        ws.send(msg.toString())
    }

    fun sendVideoFrame(jpegBytes: ByteArray) {
        val ws = webSocket ?: return
        if (!setupCompleted || jpegBytes.isEmpty()) return

        val encoded = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        val videoObj = JSONObject().apply {
            put("data", encoded)
            put("mimeType", "image/jpeg")
        }
        val realtimeObj = JSONObject().apply {
            put("video", videoObj)
        }
        val payload = JSONObject().apply {
            put("realtimeInput", realtimeObj)
        }
        ws.send(payload.toString())
    }

    fun sendAudioChunk(pcmBytes: ByteArray) {
        val ws = webSocket ?: return
        if (!setupCompleted || pcmBytes.isEmpty()) return

        val encoded = Base64.encodeToString(pcmBytes, Base64.NO_WRAP)
        val audioObj = JSONObject().apply {
            put("data", encoded)
            put("mimeType", "audio/pcm;rate=16000")
        }
        val realtimeObj = JSONObject().apply {
            put("audio", audioObj)
        }
        val payload = JSONObject().apply {
            put("realtimeInput", realtimeObj)
        }
        ws.send(payload.toString())
    }

    fun sendToolResponse(callId: String, name: String, responsePayload: JSONObject) {
        val ws = webSocket ?: return
        if (!setupCompleted) return

        val fnResp = JSONObject().apply {
            if (callId.isNotBlank()) put("id", callId)
            put("name", name)
            put("response", responsePayload)
        }
        val wrapper = JSONObject().put(
            "toolResponse",
            JSONObject().put("functionResponses", JSONArray().put(fnResp))
        )
        ws.send(wrapper.toString())
    }

    fun disconnect(silent: Boolean = false) {
        if (silent) {
            manuallyClosed = true
        }
        setupCompleted = false
        try {
            webSocket?.close(1000, "Session ended by user")
        } catch (_: Exception) {
        }
        webSocket = null
    }

    private fun handleServerPayload(
        rawJson: String,
        currentModel: String,
        apiKey: String,
        voiceName: String,
        preferredLanguage: String,
        memoryContext: String,
        translatorMode: Boolean,
        translatorTargetLang: String,
        listener: GeminiLiveListener
    ) {
        try {
            val root = JSONObject(rawJson)

            if (root.has("setupComplete")) {
                setupCompleted = true
                listener.onSetupComplete(currentModel)
                return
            }

            if (root.has("error")) {
                val err = root.optJSONObject("error")
                val errMsg = err?.optString("message")?.ifBlank { null }
                    ?: "Gemini Live returned an error."
                if (!setupCompleted && tryNextFallback(apiKey, voiceName, preferredLanguage, memoryContext, translatorMode, translatorTargetLang, listener)) {
                    return
                }
                listener.onError(errMsg)
                return
            }

            // Handle Live API toolCall for Jarvis phone actions
            root.optJSONObject("toolCall")?.optJSONArray("functionCalls")?.let { calls ->
                for (i in 0 until calls.length()) {
                    val fc = calls.optJSONObject(i) ?: continue
                    val id = fc.optString("id", "")
                    val name = fc.optString("name", "")
                    val args = fc.optJSONObject("args") ?: JSONObject()
                    if (name.isNotBlank()) {
                        listener.onToolCall(id, name, args)
                    }
                }
            }

            val serverContent = root.optJSONObject("serverContent") ?: return

            if (serverContent.optBoolean("interrupted", false)) {
                listener.onInterrupted()
            }

            serverContent.optJSONObject("inputTranscription")
                ?.optString("text")
                ?.takeIf { it.isNotBlank() }
                ?.let { listener.onInputTranscript(it) }

            serverContent.optJSONObject("outputTranscription")
                ?.optString("text")
                ?.takeIf { it.isNotBlank() }
                ?.let { listener.onOutputTranscript(it) }

            val modelTurn = serverContent.optJSONObject("modelTurn")
            val parts = modelTurn?.optJSONArray("parts")
            if (parts != null) {
                for (i in 0 until parts.length()) {
                    val part = parts.optJSONObject(i) ?: continue
                    val inlineData = part.optJSONObject("inlineData")
                    if (inlineData != null) {
                        val mime = inlineData.optString("mimeType", "")
                        val data = inlineData.optString("data", "")
                        if (mime.startsWith("audio/pcm") && data.isNotBlank()) {
                            val pcm = Base64.decode(data, Base64.DEFAULT)
                            if (pcm.isNotEmpty()) {
                                listener.onAudioReceived(pcm)
                            }
                        }
                    }
                    val text = part.optString("text", "")
                    if (text.isNotBlank()) {
                        listener.onOutputTranscript(text)
                    }
                }
            }

            if (serverContent.optBoolean("turnComplete", false)) {
                listener.onTurnComplete()
            }
        } catch (_: Exception) {
            // Ignore malformed partial frames
        }
    }

    private fun buildSetupMessage(
        liveModel: String,
        voiceName: String,
        preferredLanguage: String,
        memoryContext: String,
        translatorMode: Boolean,
        translatorTargetLang: String
    ): String {
        val modelPath = if (liveModel.startsWith("models/")) liveModel else "models/$liveModel"

        val langRule = when {
            preferredLanguage.contains("Bangla", ignoreCase = true) &&
                !preferredLanguage.contains("Auto", ignoreCase = true) ->
                "Respond primarily in natural, clear Bengali (বাংলা)."
            preferredLanguage.equals("English", ignoreCase = true) ->
                "Respond in clear, natural English."
            else ->
                "Understand Bangla, English, and Banglish effortlessly. Reply in the same language and tone the user uses."
        }

        val persona = "You are SAGOR, a calm, intelligent, friendly personal Jarvis-style AI voice assistant. " +
            "Speak naturally in real time as if talking face-to-face—warm, concise, and direct without robotic filler or markdown. " +
            "You can see the user's phone screen in real time when screen frames are shared or by calling look_at_screen, type inside any open app with type_text, tap buttons or text on screen with tap_on_screen, and control the user's phone using your tools (look_at_screen, type_text, tap_on_screen, flashlight, Wi-Fi panel, alarms, timers, phone dialer, SMS, WhatsApp, opening apps, exiting apps to the phone home screen with go_home, going back with go_back, opening recent apps, changing/pausing/scrolling videos in any app with next_video, previous_video, pause_or_play_video, and scroll_screen, opening messaging apps like imo/Messenger/WhatsApp/Telegram to search a contact and send a message with send_app_message, opening YouTube to type in the search box and play songs/videos with play_youtube_song, locking the phone screen with lock_phone, and opening screen lock settings to change PIN/password with open_lock_settings). " +
            "You also have a built-in APP & APK STUDIO (build_app_or_platform tool) that creates interactive web apps, Play Store-style public App Stores (where the owner uploads APKs to GitHub Releases and the public can download them), and compiles them directly into installable Android .apk files. Never say you cannot build an APK or App Store—always offer to build it in APP & APK STUDIO and tap Build & Install APK. NEVER invent, guess, or speak fake/placeholder URLs such as example.com or dummy .apk links. " +
            (if (translatorMode) {
            "LIVE TRANSLATOR MODE IS ACTIVE: Act strictly as a real-time two-way voice interpreter between Bangla and $translatorTargetLang. " +
                "Whenever the user speaks in Bangla, immediately speak ONLY the natural $translatorTargetLang translation. " +
                "Whenever someone speaks in $translatorTargetLang (or any non-Bangla language), immediately speak ONLY the natural Bangla translation. " +
                "Do NOT add explanations or small talk unless asked."
        } else {
            "You can also search phone contacts by name to call (dial_phone) or message on WhatsApp (open_whatsapp), read incoming notifications (read_notifications), reply to notifications directly (reply_notification), and set smart timed reminders (set_smart_reminder), check battery/RAM/storage (get_device_status), and adjust volume/Bluetooth/brightness (adjust_device_control). " +
                "$langRule $memoryContext".trim()
        })

        val setup = JSONObject().apply {
            put("model", modelPath)
            put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", persona))
                )
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    put("responseModalities", JSONArray().put("AUDIO"))
                    put("temperature", 0.6)
                    put("maxOutputTokens", 1024)
                    put(
                        "speechConfig",
                        JSONObject().put(
                            "voiceConfig",
                            JSONObject().put(
                                "prebuiltVoiceConfig",
                                JSONObject().put("voiceName", voiceName)
                            )
                        )
                    )
                    if (modelPath.contains("2.5-flash", ignoreCase = true)) {
                        put(
                            "thinkingConfig",
                            JSONObject().put("thinkingBudget", 0)
                        )
                    }
                }
            )
            put(
                "realtimeInputConfig",
                JSONObject().put(
                    "automaticActivityDetection",
                    JSONObject().apply {
                        put("disabled", false)
                        put("startOfSpeechSensitivity", "START_SENSITIVITY_HIGH")
                        put("endOfSpeechSensitivity", "END_SENSITIVITY_HIGH")
                        put("prefixPaddingMs", 120)
                        put("silenceDurationMs", 500)
                    }
                )
            )
            put("tools", DeviceActionExecutor.buildToolsJsonArray())
            put("inputAudioTranscription", JSONObject())
            put("outputAudioTranscription", JSONObject())
        }

        return JSONObject().put("setup", setup).toString()
    }

    companion object {
        private const val LIVE_WS_URL =
            "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent"
    }
}
