package com.rajiya.ai.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class WebSource(
    val title: String,
    val url: String
)

data class ChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timestamp: String,
    val isError: Boolean = false,
    val failedPrompt: String? = null,
    val imagePath: String? = null,
    val videoPath: String? = null,
    val appHtmlPath: String? = null,
    val appTitle: String? = null,
    val sources: List<WebSource> = emptyList()
)

class ChatHistoryRepository(private val context: Context) {

    private val historyFile: File
        get() = File(context.filesDir, "rajiya_chat_history.json")

    fun loadMessages(): List<ChatMessage> {
        return try {
            if (!historyFile.exists()) return emptyList()
            val raw = historyFile.readText()
            if (raw.isBlank()) return emptyList()
            val array = JSONArray(raw)
            val list = mutableListOf<ChatMessage>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val sourcesArr = obj.optJSONArray("sources")
                val sourcesList = mutableListOf<WebSource>()
                if (sourcesArr != null) {
                    for (j in 0 until sourcesArr.length()) {
                        val sObj = sourcesArr.optJSONObject(j) ?: continue
                        val url = sObj.optString("url", "")
                        if (url.isNotBlank()) {
                            sourcesList.add(
                                WebSource(
                                    title = sObj.optString("title", url),
                                    url = url
                                )
                            )
                        }
                    }
                }
                list.add(
                    ChatMessage(
                        id = obj.optString("id"),
                        isUser = obj.optBoolean("isUser", true),
                        text = obj.optString("text"),
                        timestamp = obj.optString("timestamp"),
                        isError = obj.optBoolean("isError", false),
                        failedPrompt = obj.optString("failedPrompt").ifBlank { null },
                        imagePath = obj.optString("imagePath").ifBlank { null },
                        videoPath = obj.optString("videoPath").ifBlank { null },
                        appHtmlPath = obj.optString("appHtmlPath").ifBlank { null },
                        appTitle = obj.optString("appTitle").ifBlank { null },
                        sources = sourcesList
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveMessages(messages: List<ChatMessage>) {
        try {
            val array = JSONArray()
            messages.takeLast(120).forEach { msg ->
                val sourcesArr = JSONArray()
                msg.sources.forEach { src ->
                    sourcesArr.put(
                        JSONObject()
                            .put("title", src.title)
                            .put("url", src.url)
                    )
                }
                array.put(
                    JSONObject().apply {
                        put("id", msg.id)
                        put("isUser", msg.isUser)
                        put("text", msg.text)
                        put("timestamp", msg.timestamp)
                        put("isError", msg.isError)
                        put("failedPrompt", msg.failedPrompt ?: "")
                        put("imagePath", msg.imagePath ?: "")
                        put("videoPath", msg.videoPath ?: "")
                        put("appHtmlPath", msg.appHtmlPath ?: "")
                        put("appTitle", msg.appTitle ?: "")
                        put("sources", sourcesArr)
                    }
                )
            }
            historyFile.writeText(array.toString())
        } catch (_: Exception) {
        }
    }

    fun clearMessages() {
        try {
            if (historyFile.exists()) historyFile.delete()
            ImageUtils.clearSavedImages(context)
        } catch (_: Exception) {
        }
    }
}
