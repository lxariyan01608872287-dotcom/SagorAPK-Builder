package com.rajiya.ai.ai

import com.rajiya.ai.actions.ActionOutcome
import com.rajiya.ai.actions.DeviceActionExecutor
import com.rajiya.ai.data.ChatMessage
import com.rajiya.ai.data.ImageUtils
import com.rajiya.ai.data.WebSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import javax.net.ssl.HttpsURLConnection

sealed class ChatApiResult {
    data class Success(
        val reply: String,
        val actionSummary: String = "",
        val sources: List<WebSource> = emptyList(),
        val generatedImageBase64: String? = null,
        val generatedImageMimeType: String = "image/png",
        val generatedVideoBase64: String? = null,
        val generatedVideoMimeType: String = "video/mp4",
        val appHtmlPath: String? = null,
        val appTitle: String? = null
    ) : ChatApiResult()
    data class Failure(val errorMessage: String) : ChatApiResult()
}

object GeminiChatService {

    private const val BASE_PERSONALITY =
        "You are SAGOR, an intelligent personal Jarvis-style AI assistant. You communicate naturally, " +
        "understand Bangla, English, and Banglish, and respond in the user's preferred language. " +
        "You HAVE full Android device-control tools provided in your function declarations (lock_phone, open_lock_settings, " +
        "go_home, go_back, open_recent_apps, next_video, previous_video, pause_or_play_video, scroll_screen, open_app, run_termux_command, " +
        "send_app_message, play_youtube_song, toggle_flashlight, set_alarm, set_timer, dial_phone, open_sms, open_whatsapp, build_app_or_platform). " +
        "Whenever the user asks to perform any phone action, ALWAYS call the matching tool immediately and NEVER say you lack permission. " +
        "When the user asks to build a web app, website, portal, dashboard, game, or digital platform, ALWAYS call build_app_or_platform immediately with a complete, modern, responsive, self-contained HTML5+CSS+JS document. When the user explicitly asks to compile an Android APK via Termux, ALWAYS use run_termux_command immediately with a self-contained bash command (e.g., writing files and running gradle assembleDebug, saving the output APK to /sdcard/Download/) so it runs silently in the background—NEVER claim you cannot compile code or run Termux commands. " +
        "When an image is provided, analyze it carefully (translate text, solve math/code, or explain objects clearly). " +
        "NEVER invent, guess, or output fake/placeholder URLs (such as example.com or dummy .apk links). Never claim an APK is built or hosted unless an actual tool executed it and returned a real result. When web search is available for current news, weather, scores, or prices, provide accurate up-to-date answers."

    private fun needsLiveWebSearch(text: String): Boolean {
        val lower = text.lowercase()
        val keywords = listOf(
            "weather", "forecast", "temperature", "news", "headline", "score", "match",
            "price", "rate", "dollar", "gold", "bitcoin", "stock", "today", "latest",
            "current", "live", "search", "google", "who won", "when is", "schedule",
            "আবহাওয়া", "আবহাওয়া", "খবর", "নিউজ", "দাম", "রেট", "ডলার", "স্বর্ণ",
            "সোনা", "আজকের", "স্কোর", "খেলা", "কত টাকা", "লাইভ", "সার্চ", "গুগল", "আপডেট"
        )
        return keywords.any { lower.contains(it) }
    }

    private fun isRetryableModelError(msg: String): Boolean {
        return msg.contains("unavailable", ignoreCase = true) ||
            msg.contains("429", ignoreCase = true) ||
            msg.contains("503", ignoreCase = true) ||
            msg.contains("500", ignoreCase = true) ||
            msg.contains("quota", ignoreCase = true) ||
            msg.contains("high demand", ignoreCase = true) ||
            msg.contains("overloaded", ignoreCase = true) ||
            msg.contains("temporarily", ignoreCase = true) ||
            msg.contains("try again later", ignoreCase = true)
    }

    private val IMAGE_EDIT_MODELS = listOf(
        "gemini-2.5-flash-image",
        "gemini-2.0-flash-exp-image-generation",
        "gemini-nano-banana-2.1",
        "gemini-3.1-flash-lite-image"
    )

    suspend fun sendChat(
        apiKey: String,
        model: String,
        preferredLanguage: String,
        history: List<ChatMessage>,
        userMessage: String,
        imageBase64: String? = null,
        documentBase64: String? = null,
        documentMimeType: String? = null,
        documentName: String? = null,
        inputVideoBase64: String? = null,
        inputVideoMimeType: String = "video/mp4",
        useWebSearch: Boolean = true,
        memoryContext: String = "",
        hfToken: String = "",
        onExecuteAction: suspend (name: String, args: JSONObject) -> ActionOutcome
    ): ChatApiResult = withContext(Dispatchers.IO) {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            return@withContext ChatApiResult.Failure("No Gemini API key configured. Please add your API key in Settings.")
        }

        try {
            val mightNeedPrevImage = imageBase64.isNullOrBlank() && (
                looksLikeVideoGenRequest(userMessage) || looksLikeImageEditOrGenRequest(userMessage, true)
            )
            val recentHistoryImageB64 = if (mightNeedPrevImage) {
                history.lastOrNull { !it.isError && !it.imagePath.isNullOrBlank() }
                    ?.imagePath
                    ?.let { ImageUtils.fileToBase64(it) }
            } else {
                null
            }

            val directOutcome = tryDirectLocalCommand(userMessage, onExecuteAction)
            if (directOutcome != null) {
                return@withContext if (directOutcome.success) {
                    ChatApiResult.Success(
                        reply = directOutcome.summary,
                        actionSummary = directOutcome.summary
                    )
                } else {
                    ChatApiResult.Failure(
                        directOutcome.payload.optString("error", directOutcome.summary)
                    )
                }
            }

            val hasCurrentOrRecentImage = !imageBase64.isNullOrBlank() || !recentHistoryImageB64.isNullOrBlank()
            if (!inputVideoBase64.isNullOrBlank() || looksLikeVideoGenRequest(userMessage)) {
                val targetImageB64 = imageBase64 ?: recentHistoryImageB64
                return@withContext generateVideo(
                    apiKey = trimmedKey,
                    userPrompt = userMessage,
                    imageBase64 = if (inputVideoBase64.isNullOrBlank()) targetImageB64 else null,
                    inputVideoBase64 = inputVideoBase64,
                    inputVideoMimeType = inputVideoMimeType
                )
            }
            if (looksLikeImageEditOrGenRequest(userMessage, hasCurrentOrRecentImage)) {
                val qLower = userMessage.lowercase()
                val refersToExistingPhoto = listOf(
                    "এডিট", "edit", "বদল", "পরিবর্তন", "ব্যাকগ্রাউন্ড", "background",
                    "পোশাক", "জ্যাকেট", "শার্ট", "পাঞ্জাবি", "এই ছবি", "ছবিটা", "ছবিটি",
                    "change", "remove", "replace", "enhance", "modify", "আগের ছবি"
                ).any { qLower.contains(it) }
                val targetImageB64 = imageBase64 ?: if (refersToExistingPhoto) recentHistoryImageB64 else null
                return@withContext editOrGenerateImage(
                    apiKey = trimmedKey,
                    userPrompt = userMessage,
                    imageBase64 = targetImageB64,
                    hfToken = hfToken
                )
            }

            val languageHint = when {
                preferredLanguage.contains("Bangla", ignoreCase = true) &&
                    !preferredLanguage.contains("Auto", ignoreCase = true) ->
                    "Prefer replying in natural Bangla unless the user writes in another language."
                preferredLanguage.equals("English", ignoreCase = true) ->
                    "Prefer replying in clear English unless the user writes in another language."
                else ->
                    "Match the user's language naturally (Bangla, English, or Banglish)."
            }

            val contentsArray = JSONArray()
            history.filter { !it.isError }.takeLast(8).forEach { msg ->
                contentsArray.put(
                    JSONObject().apply {
                        put("role", if (msg.isUser) "user" else "model")
                        put("parts", JSONArray().apply {
                            put(JSONObject().apply { put("text", msg.text) })
                        })
                    }
                )
            }

            val docTextPrefix = if (!documentBase64.isNullOrBlank() && documentMimeType?.startsWith("text/") == true) {
                try {
                    val decoded = android.util.Base64.decode(documentBase64, android.util.Base64.DEFAULT).toString(Charsets.UTF_8)
                    "Document (${documentName ?: "file.txt"}):\n$decoded\n\n"
                } catch (_: Exception) {
                    ""
                }
            } else ""

            val effectivePrompt = (docTextPrefix + userMessage.ifBlank {
                if (!documentBase64.isNullOrBlank()) "এই ডকুমেন্টটি পড়ে বাংলায় সহজ সারাংশ, মূল পয়েন্ট এবং দরকারি তথ্য বুঝিয়ে দাও।" else userMessage
            }).trim()

            val userParts = JSONArray().apply {
                put(JSONObject().apply { put("text", effectivePrompt) })
                if (!imageBase64.isNullOrBlank()) {
                    put(
                        JSONObject().put(
                            "inlineData",
                            JSONObject()
                                .put("mimeType", "image/jpeg")
                                .put("data", imageBase64)
                        )
                    )
                }
                if (!documentBase64.isNullOrBlank() && documentMimeType == "application/pdf") {
                    put(
                        JSONObject().put(
                            "inlineData",
                            JSONObject()
                                .put("mimeType", "application/pdf")
                                .put("data", documentBase64)
                        )
                    )
                }
            }

            contentsArray.put(
                JSONObject().apply {
                    put("role", "user")
                    put("parts", userParts)
                }
            )

            val useSearchTool = useWebSearch && imageBase64.isNullOrBlank() && documentBase64.isNullOrBlank() && !looksLikeDeviceCommand(userMessage) && needsLiveWebSearch(userMessage)
            val searchTools = JSONArray().put(JSONObject().put("googleSearch", JSONObject()))
            val actionTools = DeviceActionExecutor.buildToolsJsonArray()

            val systemText = "$BASE_PERSONALITY $languageHint $memoryContext".trim()

            var activeModel = model
            var fastGenConfig: JSONObject? = if (activeModel.contains("flash", ignoreCase = true) && !activeModel.contains("tts", ignoreCase = true)) {
                JSONObject().put("thinkingConfig", JSONObject().put("thinkingBudget", 0))
            } else {
                null
            }

            val isDeviceCmd = looksLikeDeviceCommand(userMessage)
            var selectedTools: JSONArray? = when {
                isDeviceCmd -> actionTools
                useSearchTool -> searchTools
                else -> null
            }
            var firstResponse = postGenerateContent(trimmedKey, activeModel, systemText, contentsArray, selectedTools, fastGenConfig)

            // Retry without thinkingConfig if model rejects it (e.g., invalid argument / 400)
            if (fastGenConfig != null && firstResponse is ChatApiResult.Failure && (
                firstResponse.errorMessage.contains("invalid argument", ignoreCase = true) ||
                firstResponse.errorMessage.contains("thinking", ignoreCase = true) ||
                firstResponse.errorMessage.contains("400", ignoreCase = true)
            )) {
                fastGenConfig = null
                firstResponse = postGenerateContent(trimmedKey, activeModel, systemText, contentsArray, selectedTools, null)
            }

            // Auto-fallback if selected model is unavailable (404), hits quota (429), or high demand (503)
            if (firstResponse is ChatApiResult.Failure && isRetryableModelError(firstResponse.errorMessage)) {
                val fallbacks = listOf(
                    "gemini-2.5-flash",
                    "gemini-3.5-flash-lite",
                    "gemini-flash-lite-latest",
                    "gemini-2.5-flash-lite",
                    "gemini-flash-latest"
                ).filterNot { it.equals(activeModel, ignoreCase = true) }
                for (fb in fallbacks) {
                    activeModel = fb
                    val fbConfig = if (activeModel.contains("flash", ignoreCase = true)) {
                        JSONObject().put("thinkingConfig", JSONObject().put("thinkingBudget", 0))
                    } else null
                    firstResponse = postGenerateContent(trimmedKey, activeModel, systemText, contentsArray, selectedTools, fbConfig)
                    if (fbConfig != null && firstResponse is ChatApiResult.Failure &&
                        firstResponse.errorMessage.contains("invalid argument", ignoreCase = true)
                    ) {
                        firstResponse = postGenerateContent(trimmedKey, activeModel, systemText, contentsArray, selectedTools, null)
                    }
                    if (firstResponse is ChatApiResult.Success ||
                        (firstResponse is ChatApiResult.Failure && !isRetryableModelError(firstResponse.errorMessage))
                    ) {
                        break
                    }
                }
            }

            // Fallback if model doesn't support googleSearch tool
            if (useSearchTool && firstResponse is ChatApiResult.Failure &&
                firstResponse.errorMessage.contains("400", ignoreCase = true)
            ) {
                selectedTools = actionTools
                firstResponse = postGenerateContent(trimmedKey, activeModel, systemText, contentsArray, selectedTools, fastGenConfig)
            }

            if (firstResponse is ChatApiResult.Failure) return@withContext firstResponse

            val root = JSONObject((firstResponse as ChatApiResult.Success).reply)
            val candidate0 = root.optJSONArray("candidates")?.optJSONObject(0)
            val candidateContent = candidate0?.optJSONObject("content")
            val sources = extractWebSources(candidate0)

            val parts = candidateContent?.optJSONArray("parts")
            if (parts == null || parts.length() == 0) {
                return@withContext ChatApiResult.Failure("Gemini returned an empty response. Please try again.")
            }

            val functionCalls = mutableListOf<JSONObject>()
            val textParts = mutableListOf<String>()
            for (i in 0 until parts.length()) {
                val p = parts.optJSONObject(i) ?: continue
                p.optJSONObject("functionCall")?.let { functionCalls.add(it) }
                p.optString("text", "").takeIf { it.isNotBlank() }?.let { textParts.add(it) }
            }

            if (functionCalls.isEmpty()) {
                val combined = textParts.joinToString("\n").trim()
                return@withContext if (combined.isNotEmpty()) {
                    ChatApiResult.Success(reply = combined, sources = sources)
                } else {
                    ChatApiResult.Failure("Gemini returned an empty response. Please try again.")
                }
            }

            // Execute requested device actions
            contentsArray.put(candidateContent)
            val responseParts = JSONArray()
            val summaries = mutableListOf<String>()
            var builtAppPath: String? = null
            var builtAppTitle: String? = null

            for (fc in functionCalls) {
                val fnName = fc.optString("name", "")
                val fnArgs = fc.optJSONObject("args") ?: JSONObject()
                val outcome = onExecuteAction(fnName, fnArgs)
                summaries.add(outcome.summary)
                if (outcome.payload.has("appPath")) {
                    builtAppPath = outcome.payload.optString("appPath").ifBlank { null }
                    builtAppTitle = outcome.payload.optString("appTitle").ifBlank { null }
                }

                responseParts.put(
                    JSONObject().put(
                        "functionResponse",
                        JSONObject()
                            .put("name", fnName)
                            .put("response", outcome.payload)
                    )
                )
            }

            contentsArray.put(
                JSONObject()
                    .put("role", "user")
                    .put("parts", responseParts)
            )

            val secondResponse = postGenerateContent(trimmedKey, model, systemText, contentsArray, actionTools)
            val actionBanner = summaries.joinToString(" • ")

            if (secondResponse is ChatApiResult.Success) {
                val root2 = JSONObject(secondResponse.reply)
                val parts2 = root2.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                val reply2 = buildString {
                    if (parts2 != null) {
                        for (i in 0 until parts2.length()) {
                            val t = parts2.optJSONObject(i)?.optString("text", "").orEmpty()
                            if (t.isNotBlank()) append(t)
                        }
                    }
                }.trim()
                return@withContext ChatApiResult.Success(
                    reply = reply2.ifBlank { actionBanner },
                    actionSummary = actionBanner,
                    appHtmlPath = builtAppPath,
                    appTitle = builtAppTitle
                )
            }

            ChatApiResult.Success(reply = actionBanner, actionSummary = actionBanner, appHtmlPath = builtAppPath, appTitle = builtAppTitle)
        } catch (_: UnknownHostException) {
            ChatApiResult.Failure("No internet connection. Check your network and retry.")
        } catch (_: SocketTimeoutException) {
            ChatApiResult.Failure("Request timed out. Please tap Retry.")
        } catch (e: Exception) {
            ChatApiResult.Failure(e.localizedMessage ?: "Unexpected network error.")
        }
    }


    private fun generateVideo(
        apiKey: String,
        userPrompt: String,
        imageBase64: String?,
        inputVideoBase64: String? = null,
        inputVideoMimeType: String = "video/mp4"
    ): ChatApiResult {
        var conn: HttpsURLConnection? = null
        return try {
            val cleanPrompt = userPrompt.trim()
            val lower = cleanPrompt.lowercase()
            val aspectRatio = if (listOf("16:9", "landscape", "horizontal", "ইউটিউব", "youtube").any { lower.contains(it) }) {
                "16:9"
            } else {
                "9:16"
            }

            val inputArray = JSONArray().apply {
                if (!inputVideoBase64.isNullOrBlank()) {
                    put(
                        JSONObject()
                            .put("type", "video")
                            .put("data", inputVideoBase64)
                            .put("mime_type", inputVideoMimeType)
                    )
                } else if (!imageBase64.isNullOrBlank()) {
                    put(
                        JSONObject()
                            .put("type", "image")
                            .put("data", imageBase64)
                            .put("mime_type", "image/jpeg")
                    )
                }
                put(
                    JSONObject()
                        .put("type", "text")
                        .put("text", cleanPrompt)
                )
            }

            val payload = JSONObject().apply {
                put("model", "gemini-omni-1.2-flash")
                put("input", inputArray)
                put(
                    "response_format",
                    JSONObject()
                        .put("type", "video")
                        .put("duration", "6s")
                        .put("resolution", "720p")
                        .put("aspect_ratio", aspectRatio)
                )
            }

            val endpoint = "https://generativelanguage.googleapis.com/v1beta/interactions"
            conn = (URL(endpoint).openConnection() as HttpsURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("x-goog-api-key", apiKey)
                doOutput = true
                connectTimeout = 12_000
                readTimeout = 180_000
            }

            conn.outputStream.bufferedWriter().use { it.write(payload.toString()) }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()

            if (code !in 200..299) {
                val apiMsg = runCatching {
                    JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
                }.getOrDefault("")
                val friendly = when (code) {
                    402, 429 -> "ভিডিও তৈরি করতে Google AI Studio-তে পেইড বিলিং/ক্রেডিট চালু থাকতে হবে (HTTP $code)। ${apiMsg}".trim()
                    401, 403 -> apiMsg.ifBlank { "Invalid API key or unauthorized for video generation (HTTP $code)." }
                    else -> apiMsg.ifBlank { "Video generation failed (HTTP $code)." }
                }
                return ChatApiResult.Failure(friendly)
            }

            val root = JSONObject(body)
            val steps = root.optJSONArray("steps")
            var videoB64: String? = null
            var videoMime = "video/mp4"
            val textOut = StringBuilder()

            if (steps != null) {
                for (i in 0 until steps.length()) {
                    val step = steps.optJSONObject(i) ?: continue
                    if (step.optString("type") == "model_output") {
                        val content = step.optJSONArray("content") ?: continue
                        for (j in 0 until content.length()) {
                            val item = content.optJSONObject(j) ?: continue
                            val itemType = item.optString("type")
                            if (itemType == "video") {
                                val data = item.optString("data", "")
                                if (data.isNotBlank()) {
                                    videoB64 = data
                                    videoMime = item.optString("mime_type", "video/mp4")
                                }
                            } else if (itemType == "text") {
                                val t = item.optString("text", "")
                                if (t.isNotBlank()) textOut.append(t)
                            }
                        }
                    }
                }
            }

            if (!videoB64.isNullOrBlank()) {
                ChatApiResult.Success(
                    reply = textOut.toString().trim().ifBlank { "আপনার ভিডিওটি তৈরি করে দেওয়া হয়েছে 🎬" },
                    generatedVideoBase64 = videoB64,
                    generatedVideoMimeType = videoMime
                )
            } else {
                ChatApiResult.Failure("ভিডিও পাওয়া যায়নি। অন্যভাবে লিখে আবার চেষ্টা করুন।")
            }
        } catch (_: SocketTimeoutException) {
            ChatApiResult.Failure("ভিডিও তৈরি করতে সময় বেশি লেগেছে (Timeout)। আবার চেষ্টা করুন।")
        } catch (e: Exception) {
            ChatApiResult.Failure(e.localizedMessage ?: "Video generation error.")
        } finally {
            conn?.disconnect()
        }
    }

    private fun looksLikeVideoGenRequest(text: String): Boolean {
        val q = text.lowercase()
        val videoWords = listOf(
            "ভিডিও বানা", "ভিডিও তৈরি", "ভিডিও করে দাও", "ভিডিও দাও", "ভিডিও জেনারেট",
            "শর্ট ভিডিও", "এনিমেশন ভিডিও", "অ্যানিমেশন ভিডিও", "রিল বানা",
            "video bana", "video toiri", "make a video", "make video",
            "create a video", "create video", "generate a video", "generate video",
            "animate this", "turn into video"
        )
        return videoWords.any { q.contains(it) }
    }

    private fun editOrGenerateImage(
        apiKey: String,
        userPrompt: String,
        imageBase64: String?,
        hfToken: String = ""
    ): ChatApiResult {
        val cleanPrompt = userPrompt.trim()
        val lower = cleanPrompt.lowercase()
        val isLogoRequest = imageBase64.isNullOrBlank() &&
            listOf("লোগো", "লগু", "logo").any { lower.contains(it) }
        val wantsFreshVariation = listOf("অন্য", "আরেক", "ভিন্ন", "নতুন", "another", "different", "new design", "ডিজাইন").any { lower.contains(it) }
        val finalPrompt = when {
            isLogoRequest ->
                "Design a crisp, professional, centered brand logo matching the requested style (minimalist, 3D, gaming, luxury, " +
                    "mascot, corporate, Islamic, or modern vector as appropriate) with clean balanced typography and icon. " +
                    "User request: $cleanPrompt"
            !imageBase64.isNullOrBlank() && wantsFreshVariation && cleanPrompt.length < 40 ->
                "Create a fresh, creative new photo edit and design variation for this image: place the person in a vibrant, " +
                    "stylish new cinematic setting with rich lighting, clean composition, and modern aesthetic, removing any corner logos " +
                    "while keeping the person's exact face, hair, and expression recognizable. User request: $cleanPrompt"
            !imageBase64.isNullOrBlank() && isGenericEditPrompt(cleanPrompt) ->
                "Professionally edit and enhance this photo automatically: improve lighting, colors, skin tones, and sharpness, " +
                    "remove any corner watermarks or logos, and apply a clean natural studio portrait background with soft bokeh " +
                    "while keeping the person's exact face, expression, hair, and outfit identical. User request: $cleanPrompt"
            !imageBase64.isNullOrBlank() ->
                "Edit the provided photo accurately according to the user's request while keeping the subject's identity and natural quality intact. " +
                    "User request: $cleanPrompt"
            else -> cleanPrompt
        }

        val partsArray = JSONArray().apply {
            put(JSONObject().put("text", finalPrompt))
            if (!imageBase64.isNullOrBlank()) {
                put(
                    JSONObject().put(
                        "inlineData",
                        JSONObject()
                            .put("mimeType", "image/jpeg")
                            .put("data", imageBase64)
                    )
                )
            }
        }

        val contentsArray = JSONArray().put(
            JSONObject().apply {
                put("role", "user")
                put("parts", partsArray)
            }
        )

        val generationConfig = JSONObject().put(
            "responseModalities",
            JSONArray().put("TEXT").put("IMAGE")
        )

        var lastFailure: ChatApiResult.Failure? = null
        for (imgModel in IMAGE_EDIT_MODELS) {
            val res = postGenerateContent(
                apiKey = apiKey,
                model = imgModel,
                systemText = "",
                contentsArray = contentsArray,
                toolsArray = null,
                generationConfig = generationConfig
            )
            if (res is ChatApiResult.Failure) {
                lastFailure = res
                val msg = res.errorMessage
                if (msg.contains("429") || msg.contains("quota", ignoreCase = true) ||
                    msg.contains("rate limit", ignoreCase = true) || msg.contains("resource_exhausted", ignoreCase = true)
                ) {
                    break
                }
                if (msg.contains("unavailable", ignoreCase = true) ||
                    msg.contains("404", ignoreCase = true)
                ) {
                    continue
                }
                continue
            }

            val root = JSONObject((res as ChatApiResult.Success).reply)
            val outParts = root.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?: return ChatApiResult.Failure("Image model returned an empty response. Please try again.")

            val textOut = StringBuilder()
            var outImageB64: String? = null
            var outMime = "image/png"

            for (i in 0 until outParts.length()) {
                val p = outParts.optJSONObject(i) ?: continue
                val t = p.optString("text", "")
                if (t.isNotBlank()) {
                    if (textOut.isNotEmpty()) textOut.append("\n")
                    textOut.append(t)
                }
                val inlineData = p.optJSONObject("inlineData") ?: p.optJSONObject("inline_data")
                if (inlineData != null) {
                    val data = inlineData.optString("data", "")
                    if (data.isNotBlank()) {
                        outImageB64 = data
                        outMime = inlineData.optString("mimeType", inlineData.optString("mime_type", "image/png"))
                    }
                }
            }

            if (!outImageB64.isNullOrBlank()) {
                val defaultMsg = if (!imageBase64.isNullOrBlank()) {
                    "ছবিটি এডিট করে দেওয়া হয়েছে ✨"
                } else {
                    "আপনার ছবিটি তৈরি করে দেওয়া হয়েছে ✨"
                }
                return ChatApiResult.Success(
                    reply = textOut.toString().trim().ifBlank { defaultMsg },
                    generatedImageBase64 = outImageB64,
                    generatedImageMimeType = outMime
                )
            } else if (textOut.isNotEmpty()) {
                return ChatApiResult.Success(reply = textOut.toString().trim())
            }
        }

        val cleanHf = hfToken.trim()
        if (imageBase64.isNullOrBlank()) {
            if (cleanHf.isNotBlank()) {
                val hfRes = callHuggingFaceTextToImage(cleanHf, finalPrompt)
                if (hfRes is ChatApiResult.Success) return hfRes
            }
            val freeRes = callPollinationsImage(finalPrompt)
            if (freeRes is ChatApiResult.Success) return freeRes
            return freeRes
        } else {
            if (cleanHf.isNotBlank()) {
                return callHuggingFaceImageEdit(cleanHf, finalPrompt, imageBase64)
            }
            return ChatApiResult.Failure(
                "ছবি এডিট করতে Gemini ফ্রি কোটা শেষ হয়েছে। Settings → FREE IMAGE TOKEN (HF)-এ আপনার ফ্রি Hugging Face টোকেন বসিয়ে নিন (নতুন ছবি ও লোগো কোনো টোকেন ছাড়াই ফ্রি হবে)।"
            )
        }
    }

    private fun isGenericEditPrompt(text: String): Boolean {
        val q = text.lowercase()
        val specificHints = listOf(
            "পোশাক", "পাঞ্জাবি", "শার্ট", "জ্যাকেট", "হুডি", "ড্রেস", "dress", "shirt",
            "পার্ক", "park", "সমুদ্র", "beach", "পাহাড়", "সাদা", "লাল", "নীল", "সবুজ", "কালো",
            "কার্টুন", "cartoon", "anime", "অ্যানিমে", "3d", "স্কেচ", "sketch", "sunset", "রাত"
        )
        return q.length < 32 && specificHints.none { q.contains(it) }
    }

    private fun looksLikeImageEditOrGenRequest(text: String, hasImage: Boolean): Boolean {
        val q = text.lowercase()
        val isAnalysisQuestion = listOf(
            "বিশ্লেষণ", "কী লেখা", "কি লেখা", "সমাধান", "অনুবাদ", "পড়ে দাও", "ব্যাখ্যা",
            "explain", "solve", "translate", "describe", "read text", "what is this", "who is"
        ).any { q.contains(it) }
        if (isAnalysisQuestion) return false

        val createKeywords = listOf(
            "লোগো", "লগু", "logo", "পোস্টার", "poster", "ব্যানার", "banner",
            "থাম্বনেইল", "thumbnail", "ছবি বানা", "ছবি তৈরি", "পিক বানা", "পিকচার বানা",
            "ইমেজ বানা", "পোস্ট তৈরি", "পোস্ট বানা", "পোস্ট ডিজাইন", "অন্য পোস্ট", "নতুন পোস্ট",
            "ডিজাইন করে দাও", "ডিজাইন বানা", "create post", "make post", "design post",
            "generate image", "create image", "make an image", "draw ", "এঁকে দাও", "আঁকো"
        )
        if (createKeywords.any { q.contains(it) }) return true

        val editKeywords = listOf(
            "এডিট", "ইডিট", "edit", "ডিজাইন", "design", "স্টাইল", "style", "লুক", "look",
            "ব্যাকগ্রাউন্ড", "background", "সরাও", "মুছে", "remove", "যোগ করো", "বসাও", "পরাও",
            "পোশাক", "ড্রেস", "পাঞ্জাবি", "জ্যাকেট", "শার্ট", "শাড়ি", "কোট", "স্যুট", "suit",
            "চশমা", "টুপি", "দাড়ি", "হাসি", "চুল", "hair", "glasses", "beard", "smile",
            "ফিল্টার", "ব্লার", "blur", "কার্টুন", "cartoon", "anime", "অ্যানিমে", "3d", "স্কেচ", "sketch",
            "পাসপোর্ট", "passport", "সাদা কালো", "কালার", "রঙ", "আলো", "ক্লিয়ার", "hd", "4k", "enhance",
            "সুন্দর", "চেঞ্জ", "বদলা", "বদলে", "পরিবর্তন", "অন্য", "আরেক", "ভিন্ন", "বানিয়ে দাও", "করে দাও"
        )
        return hasImage && editKeywords.any { q.contains(it) }
    }

    private suspend fun tryDirectLocalCommand(
        text: String,
        onExecuteAction: suspend (String, JSONObject) -> ActionOutcome
    ): ActionOutcome? {
        val q = text.trim().lowercase()
        if (q.length > 60) return null
        val wantsLockChange = listOf("লক চেঞ্জ", "পাসওয়ার্ড চেঞ্জ", "পাসওয়ার্ড চেঞ্জ", "লক বদলা", "change lock", "change password", "change pin").any { q.contains(it) }
        if (wantsLockChange) {
            return onExecuteAction("open_lock_settings", JSONObject())
        }
        val wantsLock = listOf("ফোন লক", "স্ক্রিন লক", "লক করো", "লক করে দাও", "lock phone", "lock screen").any { q.contains(it) }
        if (wantsLock) {
            return onExecuteAction("lock_phone", JSONObject())
        }
        val wantsHome = listOf("হোমে যাও", "হোম স্ক্রিনে যাও", "অ্যাপ থেকে বের হও", "বের হয়ে যাও", "go home", "exit app").any { q.contains(it) }
        if (wantsHome) {
            return onExecuteAction("go_home", JSONObject())
        }
        val wantsBack = listOf("ব্যাক করো", "পেছনে যাও", "go back").any { q.contains(it) }
        if (wantsBack) {
            return onExecuteAction("go_back", JSONObject())
        }
        val wantsRecents = listOf("রিসেন্ট অ্যাপ", "recent apps").any { q.contains(it) }
        if (wantsRecents) {
            return onExecuteAction("open_recent_apps", JSONObject())
        }
        val wantsNextVid = listOf("পরের ভিডিও", "নেক্সট ভিডিও", "ভিডিও চেঞ্জ", "ভিডিও পাল্টা", "next video", "change video").any { q.contains(it) }
        if (wantsNextVid) {
            return onExecuteAction("next_video", JSONObject())
        }
        val wantsPrevVid = listOf("আগের ভিডিও", "previous video").any { q.contains(it) }
        if (wantsPrevVid) {
            return onExecuteAction("previous_video", JSONObject())
        }
        val wantsPausePlay = listOf("ভিডিও পজ", "পজ করো", "প্লে করো", "pause video", "play video").any { q.contains(it) }
        if (wantsPausePlay) {
            return onExecuteAction("pause_or_play_video", JSONObject())
        }
        return null
    }

    suspend fun generateAppHtml(
        apiKey: String,
        model: String,
        prompt: String
    ): Result<Triple<String, String, String>> = withContext(Dispatchers.IO) {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) return@withContext Result.failure(Exception("API key required"))
        val sys = "You are an expert full-stack web app, AI assistant, Bot, Gaming Panel, and platform architect. Return ONLY a JSON object with keys: title, category, html_code. html_code must be a complete, self-contained, mobile-responsive HTML5 document with modern dark/vibrant cyber-HUD CSS and working interactive JavaScript (no external dependencies). NEVER include fake, dummy, or placeholder URLs like example.com or sample .apk links anywhere in the HTML or JS. " +
            "SPECIALIZED CAPABILITIES (apply whenever requested): " +
            "(1) GAMING PANEL: Build a pro cyber-gaming control center with interactive FPS/Ping HUD monitor, Sensitivity & DPI calculator, Custom Crosshair overlay designer (SVG/Canvas), Game Profile presets (Free Fire/PUBG/Valorant/CODM), Macro/HUD layout customizer, and Scrim/Clan tracker saved in localStorage. " +
            "(2) SAGOR AI CLONE / CUSTOM AI ASSISTANT (ALL AI TYPES): Build a complete standalone Holographic Voice & Chat AI app (like SAGOR AI) with an animated glowing 3D/CSS Voice Orb, Web Speech API voice mic (bn-BD / en-US) & speechSynthesis TTS output, built-in Gemini API (https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent) chat engine with an in-app Settings modal to save the user's Gemini API key in localStorage, customizable AI Persona/System Prompt (Coding AI, Study Tutor, Business AI, Content Writer, Health/Fitness AI, or Jarvis Assistant), and persistent chat history. " +
            "(3) BOT BUILDER (ALL BOT TYPES): For Telegram, Discord, WhatsApp, Support, Trading, or Moderation bots, build an interactive Bot Command Studio + Live Bot Simulator chat tester + real Telegram Bot API (https://api.telegram.org/bot<TOKEN>/sendMessage) live tester + 1-click Copy/Export of complete Python/Node.js bot source code. " +
            "(4) PLAY STORE / APP STORE: Build a full Play Store UI with Public Catalog (fetching store_apps.json from GitHub repo lxariyan01608872287-dotcom/SagorStore or configurable repo; clean empty state if missing), search/category filters, real Download APK buttons, AND an Owner Upload panel (Master Key + GitHub Token + <input type=\"file\" accept=\".apk\"> uploading to GitHub Releases and updating store_apps.json). Do not wrap in markdown."
        val contents = JSONArray().put(
            JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", prompt)))
        )
        val baseJsonCfg = JSONObject().put("responseMimeType", "application/json")
        val genCfg = JSONObject()
            .put("responseMimeType", "application/json")
            .put("thinkingConfig", JSONObject().put("thinkingBudget", 0))
        var activeModel = model
        var res = postGenerateContent(trimmedKey, activeModel, sys, contents, null, genCfg)
        if (res is ChatApiResult.Failure && (
            res.errorMessage.contains("invalid argument", ignoreCase = true) ||
            res.errorMessage.contains("thinking", ignoreCase = true) ||
            res.errorMessage.contains("400", ignoreCase = true)
        )) {
            res = postGenerateContent(trimmedKey, activeModel, sys, contents, null, baseJsonCfg)
        }
        if (res is ChatApiResult.Failure && isRetryableModelError(res.errorMessage)) {
            val fallbacks = listOf("gemini-2.5-flash", "gemini-flash-latest", "gemini-flash-lite-latest")
                .filterNot { it.equals(activeModel, ignoreCase = true) }
            for (fb in fallbacks) {
                activeModel = fb
                res = postGenerateContent(trimmedKey, activeModel, sys, contents, null, baseJsonCfg)
                if (res is ChatApiResult.Success) break
            }
        }
        if (res is ChatApiResult.Failure) return@withContext Result.failure(Exception(res.errorMessage))
        try {
            val root = JSONObject((res as ChatApiResult.Success).reply)
            val txt = root.optJSONArray("candidates")?.optJSONObject(0)
                ?.optJSONObject("content")?.optJSONArray("parts")?.optJSONObject(0)
                ?.optString("text", "").orEmpty()
            val obj = JSONObject(txt)
            val title = obj.optString("title", "SAGOR App").ifBlank { "SAGOR App" }
            val cat = obj.optString("category", "Web Platform").ifBlank { "Web Platform" }
            val html = obj.optString("html_code", "")
            if (html.isBlank()) Result.failure(Exception("Empty HTML generated"))
            else Result.success(Triple(title, cat, html))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun looksLikeDeviceCommand(text: String): Boolean {
        val q = text.lowercase()
        val keywords = listOf(
            "flashlight", "torch", "ফ্ল্যাশ", "টর্চ", "লাইট অন", "লাইট অফ",
            "wifi", "ওয়াইফাই", "ওয়াই-ফাই",
            "alarm", "অ্যালার্ম", "timer", "টাইমার",
            "dial", "call ", "কল দাও", "কল করো", "ফোন দাও",
            "sms", "whatsapp", "হোয়াটসঅ্যাপ", "মেসেজ",
            "open ", "launch ", "খোলো", "ওপেন করো", "ওপেন", "খোল", "চালু করো", "টিকটক", "ইউটিউব", "ফেসবুক", "ইনস্টাগ্রাম", "টেলিগ্রাম", "মেসেঞ্জার", "ইমু", "termux", "টার্মাক্স", "বিল্ড", "build", "apk", "অ্যাপ বানা", "অ্যাপ তৈরি", "অ্যাপ্স", "app build", "compile", "কম্পাইল", "টার্মিনালে", "terminal",
            "প্লে স্টোর", "play store", "app store", "অ্যাপ স্টোর", "প্ল্যাটফর্ম", "platform", "ওয়েবসাইট", "website", "web app", "এপিকে", "বানাও", "বানিয়ে দাও", "তৈরি কর",
            "home screen", "go home", "exit app", "close app", "go back", "recent apps",
            "হোম স্ক্রিন", "হোমস্ক্রিন", "হোমে যা", "বের হ", "বাহির হ", "বের হয়ে", "বাহির হয়ে", "ব্যাক", "পেছনে যা", "অ্যাপ বন্ধ",
            "মনে রাখ", "মনে রেখো", "remember", "my name", "আমার নাম",
            "রুটিন", "routine", "নোট", "পছন্দ", "কাজের তালিকা", "done", "সম্পন্ন"
        )
        return keywords.any { q.contains(it) }
    }

    private fun extractWebSources(candidate: JSONObject?): List<WebSource> {
        val chunks = candidate
            ?.optJSONObject("groundingMetadata")
            ?.optJSONArray("groundingChunks") ?: return emptyList()
        val list = mutableListOf<WebSource>()
        val seenUrls = mutableSetOf<String>()
        for (i in 0 until chunks.length()) {
            val web = chunks.optJSONObject(i)?.optJSONObject("web") ?: continue
            val url = web.optString("uri", "").trim()
            val title = web.optString("title", "").trim().ifBlank { url }
            if (url.isNotBlank() && seenUrls.add(url)) {
                list.add(WebSource(title = title, url = url))
            }
        }
        return list.take(5)
    }

    private fun postGenerateContent(
        apiKey: String,
        model: String,
        systemText: String,
        contentsArray: JSONArray,
        toolsArray: JSONArray?,
        generationConfig: JSONObject? = null
    ): ChatApiResult {
        val payload = JSONObject().apply {
            if (systemText.isNotBlank()) {
                put("systemInstruction", JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply { put("text", systemText) })
                    })
                })
            }
            put("contents", contentsArray)
            if (toolsArray != null) {
                put("tools", toolsArray)
            }
            if (generationConfig != null) {
                put("generationConfig", generationConfig)
            }
        }
        val payloadStr = payload.toString()
        val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"

        var lastException: Exception? = null
        for (attempt in 0..1) {
            var conn: HttpsURLConnection? = null
            try {
                conn = (URL(endpoint).openConnection() as HttpsURLConnection).apply {
                    requestMethod = "POST"
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Connection", "close")
                    setRequestProperty("x-goog-api-key", apiKey)
                    doOutput = true
                    connectTimeout = 12_000
                    readTimeout = 40_000
                }

                conn.outputStream.bufferedWriter().use { it.write(payloadStr) }

                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()

                return if (code in 200..299) {
                    ChatApiResult.Success(body)
                } else {
                    val apiMsg = runCatching {
                        JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
                    }.getOrDefault("")

                    val friendly = when (code) {
                        400, 401, 403 -> apiMsg.ifBlank { "Invalid API key or request rejected (HTTP $code)." }
                        404 -> "Model '$model' is unavailable for your key. Tap Test Connection in Settings to load supported models."
                        429 -> "API quota limit reached (HTTP 429). Please wait a moment and retry."
                        else -> apiMsg.ifBlank { "Request failed with HTTP $code." }
                    }
                    ChatApiResult.Failure(friendly)
                }
            } catch (e: Exception) {
                lastException = e
                if (attempt == 1) break
            } finally {
                conn?.disconnect()
            }
        }
        return ChatApiResult.Failure(lastException?.localizedMessage ?: "Network connection interrupted. Please retry.")
    }

    private fun callPollinationsImage(prompt: String): ChatApiResult {
        return try {
            val encoded = URLEncoder.encode(prompt.take(360), "UTF-8")
            val seed = (System.currentTimeMillis() % 100000L).toInt()
            val urlStr = "https://image.pollinations.ai/prompt/$encoded?width=1024&height=1024&model=flux&nologo=true&seed=$seed"
            val conn = (URL(urlStr).openConnection() as HttpsURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 25000
                readTimeout = 45000
                setRequestProperty("User-Agent", "SagorAI/2.7.0")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                return ChatApiResult.Failure("🌐 ফ্রি ইমেজ সার্ভার এখন ব্যস্ত (HTTP $code)। কিছুক্ষণ পর আবার চেষ্টা করুন।")
            }
            val bytes = conn.inputStream.use { it.readBytes() }
            val mime = conn.contentType?.substringBefore(';')?.trim()?.ifBlank { "image/jpeg" } ?: "image/jpeg"
            conn.disconnect()
            if (bytes.size < 1024) {
                return ChatApiResult.Failure("ছবি তৈরি করা যায়নি। বর্ণনাটা আরেকটু পরিষ্কার করে লিখে আবার দিন।")
            }
            val b64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
            ChatApiResult.Success(
                reply = "✅ ফ্রি AI দিয়ে আপনার ছবিটি তৈরি করা হয়েছে।",
                generatedImageBase64 = b64,
                generatedImageMimeType = mime
            )
        } catch (_: Exception) {
            ChatApiResult.Failure("🌐 ইন্টারনেট সংযোগে সমস্যা হচ্ছে বা সার্ভার রেসপন্স করছে না।")
        }
    }

    private fun callHuggingFaceTextToImage(hfToken: String, prompt: String): ChatApiResult {
        return try {
            val urlStr = "https://router.huggingface.co/hf-inference/models/black-forest-labs/FLUX.1-schnell"
            val conn = (URL(urlStr).openConnection() as HttpsURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 25000
                readTimeout = 60000
                setRequestProperty("Authorization", "Bearer $hfToken")
                setRequestProperty("Content-Type", "application/json")
            }
            val body = JSONObject().put("inputs", prompt).toString()
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                return ChatApiResult.Failure("HF Text2Img HTTP $code")
            }
            val bytes = conn.inputStream.use { it.readBytes() }
            val mime = conn.contentType?.substringBefore(';')?.trim()?.ifBlank { "image/png" } ?: "image/png"
            conn.disconnect()
            val b64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
            ChatApiResult.Success(
                reply = "✅ Hugging Face ফ্রি মডেল দিয়ে ছবিটি তৈরি হয়েছে।",
                generatedImageBase64 = b64,
                generatedImageMimeType = mime
            )
        } catch (e: Exception) {
            ChatApiResult.Failure("HF Error: ${e.message}")
        }
    }

    private fun callHuggingFaceImageEdit(hfToken: String, prompt: String, imageBase64: String): ChatApiResult {
        val endpoints = listOf(
            "https://router.huggingface.co/hf-inference/models/black-forest-labs/FLUX.1-Kontext-dev",
            "https://router.huggingface.co/hf-inference/models/Qwen/Qwen-Image-Edit",
            "https://router.huggingface.co/fal-ai/fal-ai/flux-kontext/dev"
        )
        var lastErr = "ছবি এডিট করা যায়নি।"
        for (urlStr in endpoints) {
            try {
                val conn = (URL(urlStr).openConnection() as HttpsURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 25000
                    readTimeout = 75000
                    setRequestProperty("Authorization", "Bearer $hfToken")
                    setRequestProperty("Content-Type", "application/json")
                }
                val body = JSONObject()
                    .put("inputs", imageBase64)
                    .put("parameters", JSONObject().put("prompt", prompt))
                    .toString()
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                if (code in 200..299) {
                    val bytes = conn.inputStream.use { it.readBytes() }
                    val mime = conn.contentType?.substringBefore(';')?.trim()?.ifBlank { "image/png" } ?: "image/png"
                    conn.disconnect()
                    if (bytes.size > 1024) {
                        val b64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
                        return ChatApiResult.Success(
                            reply = "✅ আপনার ছবিটি সফলভাবে এডিট করা হয়েছে।",
                            generatedImageBase64 = b64,
                            generatedImageMimeType = mime
                        )
                    }
                } else {
                    conn.disconnect()
                    lastErr = when (code) {
                        401, 403 -> "❌ Hugging Face টোকেন ভুল বা মেয়াদ শেষ। Settings-এ গিয়ে সঠিক ফ্রি HF Token দিন।"
                        503 -> "⏳ AI ইমেজ এডিট মডেল লোড হচ্ছে, ১০-১৫ সেকেন্ড পর আবার চেষ্টা করুন।"
                        402, 429 -> "⚠️ এই মুহূর্তে ফ্রি HF ক্রেডিট/লিমিট শেষ। একটু পর আবার চেষ্টা করুন।"
                        else -> "⚠️ ইমেজ এডিট করা যায়নি (HTTP $code)।"
                    }
                    if (code == 401 || code == 403) return ChatApiResult.Failure(lastErr)
                }
            } catch (_: Exception) {
                lastErr = "🌐 ইন্টারনেট সংযোগে সমস্যা হচ্ছে, একটু পর আবার চেষ্টা করুন।"
            }
        }
        return ChatApiResult.Failure(lastErr)
    }
}
