package com.rajiya.ai.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import javax.net.ssl.HttpsURLConnection

sealed class ConnectionTestResult {
    data class Success(
        val availableModels: List<String>,
        val availableLiveModels: List<String>
    ) : ConnectionTestResult()
    data class Failure(val message: String) : ConnectionTestResult()
}

object GeminiConnectionService {

    suspend fun testApiKey(apiKey: String): ConnectionTestResult = withContext(Dispatchers.IO) {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) {
            return@withContext ConnectionTestResult.Failure("Please enter a Gemini API key first.")
        }

        var conn: HttpsURLConnection? = null
        try {
            val url = URL("https://generativelanguage.googleapis.com/v1beta/models")
            conn = (url.openConnection() as HttpsURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("x-goog-api-key", trimmed)
                connectTimeout = 12_000
                readTimeout = 15_000
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()

            if (code in 200..299) {
                val (textModels, liveModels) = parseModels(body)
                return@withContext ConnectionTestResult.Success(textModels, liveModels)
            }

            val apiMsg = runCatching {
                JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
            }.getOrDefault("")

            val friendly = when (code) {
                400, 401, 403 -> apiMsg.ifBlank { "Invalid API key or insufficient permissions (HTTP $code)." }
                429 -> "API quota exceeded (HTTP 429). Please check your Google AI Studio quota."
                else -> apiMsg.ifBlank { "Connection failed with HTTP $code." }
            }
            ConnectionTestResult.Failure(friendly)
        } catch (_: UnknownHostException) {
            ConnectionTestResult.Failure("No internet connection. Please check your network.")
        } catch (_: SocketTimeoutException) {
            ConnectionTestResult.Failure("Request timed out. Please try again.")
        } catch (e: Exception) {
            ConnectionTestResult.Failure(e.localizedMessage ?: "Unexpected network error.")
        } finally {
            conn?.disconnect()
        }
    }

    private fun parseModels(jsonBody: String): Pair<List<String>, List<String>> {
        val textModels = mutableListOf<String>()
        val liveModels = mutableListOf<String>()
        val root = JSONObject(jsonBody)
        val array = root.optJSONArray("models") ?: return emptyList<String>() to emptyList()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val methods = item.optJSONArray("supportedGenerationMethods") ?: continue
            var supportsText = false
            var supportsLive = false
            for (j in 0 until methods.length()) {
                when (methods.optString(j)) {
                    "generateContent" -> supportsText = true
                    "bidiGenerateContent" -> supportsLive = true
                }
            }
            val rawName = item.optString("name").removePrefix("models/")
            if (rawName.isNotBlank()) {
                if (supportsText) textModels.add(rawName)
                if (supportsLive) liveModels.add(rawName)
            }
        }
        return textModels to liveModels
    }
}
