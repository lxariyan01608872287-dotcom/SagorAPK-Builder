package com.rajiya.ai.data

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object BroadcastService {
    private const val BROADCAST_RAW_URL =
        "https://raw.githubusercontent.com/lxariyan01608872287-dotcom/SagorAI-Updates/main/broadcast.json"
    private const val BROADCAST_API_URL =
        "https://api.github.com/repos/lxariyan01608872287-dotcom/SagorAI-Updates/contents/broadcast.json"

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun fetchBroadcast(): String = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("$BROADCAST_RAW_URL?t=${System.currentTimeMillis()}")
                .header("Cache-Control", "no-cache")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext ""
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@withContext ""
                val obj = JSONObject(body)
                val active = obj.optBoolean("active", false)
                val msg = obj.optString("message", "").trim()
                if (active && msg.isNotBlank()) msg else ""
            }
        } catch (_: Exception) {
            ""
        }
    }

    suspend fun publishBroadcast(
        context: Context,
        message: String,
        active: Boolean
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val token = LicenseManager(context).getOwnerGithubToken().trim()
        if (token.isBlank()) {
            return@withContext false to "Settings-এ গিয়ে আগে Owner GitHub Token সেভ করুন।"
        }
        try {
            var existingSha: String? = null
            val getReq = Request.Builder()
                .url(BROADCAST_API_URL)
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/vnd.github+json")
                .get()
                .build()
            client.newCall(getReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    if (body.isNotBlank()) {
                        existingSha = JSONObject(body).optString("sha", "").ifBlank { null }
                    }
                }
            }

            val payloadObj = JSONObject()
                .put("active", active && message.isNotBlank())
                .put("message", message.trim())
                .put("updatedAt", System.currentTimeMillis())
            val contentB64 = Base64.encodeToString(
                payloadObj.toString(2).toByteArray(Charsets.UTF_8),
                Base64.NO_WRAP
            )
            val putBody = JSONObject()
                .put("message", if (active) "Update live broadcast offer" else "Clear live broadcast offer")
                .put("content", contentB64)
                .put("branch", "main")
            if (existingSha != null) putBody.put("sha", existingSha)

            val putReq = Request.Builder()
                .url(BROADCAST_API_URL)
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/vnd.github+json")
                .put(putBody.toString().toRequestBody("application/json; charset=UTF-8".toMediaType()))
                .build()
            client.newCall(putReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    if (active && message.isNotBlank()) {
                        true to "✅ অফার ব্যানার সব মেম্বারের অ্যাপে লাইভ হয়েছে!"
                    } else {
                        true to "✅ অফার ব্যানার বন্ধ করা হয়েছে।"
                    }
                } else {
                    false to "পাবলিশ ব্যর্থ (${resp.code})"
                }
            }
        } catch (e: Exception) {
            false to (e.localizedMessage ?: "নেটওয়ার্ক সমস্যা হয়েছে।")
        }
    }
}
