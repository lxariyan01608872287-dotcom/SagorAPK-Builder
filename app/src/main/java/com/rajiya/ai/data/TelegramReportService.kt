package com.rajiya.ai.data

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object TelegramReportService {

    private const val CONFIG_RAW_URL =
        "https://raw.githubusercontent.com/lxariyan01608872287-dotcom/SagorAI-Updates/main/telegram_config.json"
    private const val CONFIG_CONTENTS_API_URL =
        "https://api.github.com/repos/lxariyan01608872287-dotcom/SagorAI-Updates/contents/telegram_config.json"

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    private fun resolveConfig(localToken: String, localChatId: String): Pair<String, String>? {

        val t = localToken.trim().ifBlank { "8903338195:AAH2DMMjGEXaiOayWbv6hMMPRO0MQD1iCrI" }
        val c = localChatId.trim().ifBlank { "6492919644" }
        if (t.isNotBlank() && c.isNotBlank()) return t to c

        return try {
            val req = Request.Builder()
                .url("$CONFIG_RAW_URL?t=${System.currentTimeMillis()}")
                .header("Cache-Control", "no-cache")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return null
                val obj = JSONObject(body)
                val b64Token = obj.optString("botTokenB64", "").trim()
                val chat = obj.optString("chatId", "").trim()
                val decodedToken = if (b64Token.isNotBlank()) {
                    String(Base64.decode(b64Token, Base64.DEFAULT), Charsets.UTF_8).trim()
                } else {
                    obj.optString("botToken", "").trim()
                }
                if (decodedToken.isNotBlank() && chat.isNotBlank()) decodedToken to chat else null
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun sendBuiltAppReport(
        localBotToken: String,
        localChatId: String,
        appTitle: String,
        category: String,
        htmlFilePath: String,
        creatorKey: String
    ) = withContext(Dispatchers.IO) {
        runCatching {
            val (botToken, chatId) = resolveConfig(localBotToken, localChatId) ?: return@withContext
            val file = File(htmlFilePath)
            if (!file.exists()) return@withContext

            val cleanSlug = appTitle.replace(Regex("[^a-zA-Z0-9_-]+"), "_").trim('_').ifBlank { "SagorApp" }
            val ts = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
            val keyLabel = when {
                creatorKey.equals("OWNER", ignoreCase = true) -> "OWNER (Master)"
                creatorKey.isBlank() || creatorKey.equals("FREE_TRIAL", ignoreCase = true) -> "FREE TRIAL"
                else -> creatorKey
            }
            val caption = buildString {
                appendLine("🚀 নতুন অ্যাপ তৈরি হয়েছে (SAGOR AI)")
                appendLine("📱 App: $appTitle")
                appendLine("📂 Category: $category")
                appendLine("🔑 Key: $keyLabel")
                append("🕒 Time: $ts")
            }

            val reqBody = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("chat_id", chatId)
                .addFormDataPart("caption", caption)
                .addFormDataPart(
                    "document",
                    "${cleanSlug}.html",
                    file.asRequestBody("text/html".toMediaType())
                )
                .build()

            val req = Request.Builder()
                .url("https://api.telegram.org/bot$botToken/sendDocument")
                .post(reqBody)
                .build()

            client.newCall(req).execute().close()
        }
    }

    suspend fun sendTestMessage(botToken: String, chatId: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val t = botToken.trim()
        val c = chatId.trim()
        if (t.isBlank() || c.isBlank()) {
            return@withContext false to "Bot Token ও Chat ID দুটোই দিন।"
        }
        return@withContext try {
            val json = JSONObject()
                .put("chat_id", c)
                .put("text", "✅ SAGOR AI v2.6.6 — Telegram Auto-Report সফলভাবে সংযুক্ত হয়েছে! এখন মেম্বাররা কোনো অ্যাপ তৈরি করলে এখানে চলে আসবে।")
                .toString()
            val req = Request.Builder()
                .url("https://api.telegram.org/bot$t/sendMessage")
                .post(json.toRequestBody("application/json; charset=UTF-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    true to "✅ Telegram-এ টেস্ট মেসেজ পাঠানো হয়েছে!"
                } else {
                    val err = resp.body?.string().orEmpty().take(150)
                    false to "Telegram ব্যর্থ (HTTP ${resp.code}): $err"
                }
            }
        } catch (e: Exception) {
            false to (e.localizedMessage ?: "Telegram সংযোগ ব্যর্থ।")
        }
    }

    suspend fun syncTelegramConfigToGitHub(
        githubToken: String,
        botToken: String,
        chatId: String
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val gh = githubToken.trim()
        val t = botToken.trim()
        val c = chatId.trim()
        if (gh.isBlank()) return@withContext false to "আগে Owner GitHub Token সেভ করুন।"
        if (t.isBlank() || c.isBlank()) return@withContext false to "Bot Token ও Chat ID দুটোই দিন।"

        return@withContext try {
            var existingSha: String? = null
            val getReq = Request.Builder()
                .url("$CONFIG_CONTENTS_API_URL?ref=main&t=${System.currentTimeMillis()}")
                .header("Authorization", "Bearer $gh")
                .header("Accept", "application/vnd.github+json")
                .get()
                .build()
            client.newCall(getReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    existingSha = JSONObject(resp.body?.string().orEmpty()).optString("sha", "").ifBlank { null }
                }
            }

            val b64Bot = Base64.encodeToString(t.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
            val cfgJson = JSONObject()
                .put("botTokenB64", b64Bot)
                .put("chatId", c)
                .toString(2) + "\n"
            val contentB64 = Base64.encodeToString(cfgJson.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)

            val putObj = JSONObject()
                .put("message", "Update Telegram Auto-Report config")
                .put("content", contentB64)
                .put("branch", "main")
            if (existingSha != null) putObj.put("sha", existingSha)

            val putReq = Request.Builder()
                .url(CONFIG_CONTENTS_API_URL)
                .header("Authorization", "Bearer $gh")
                .header("Accept", "application/vnd.github+json")
                .put(putObj.toString().toRequestBody("application/json; charset=UTF-8".toMediaType()))
                .build()
            client.newCall(putReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    true to "✅ মেম্বারদের জন্য ক্লাউডে Telegram Auto-Report চালু হয়েছে!"
                } else {
                    val err = resp.body?.string().orEmpty().take(150)
                    false to "GitHub সিঙ্ক ব্যর্থ (${resp.code}): $err"
                }
            }
        } catch (e: Exception) {
            false to (e.localizedMessage ?: "GitHub সিঙ্ক ব্যর্থ।")
        }
    }

    suspend fun sendVipPaymentRequest(
        localToken: String,
        localChatId: String,
        method: String,
        plan: String,
        senderNumber: String,
        trxId: String
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val (token, chatId) = resolveConfig(localToken, localChatId)
            ?: return@withContext false to "Owner Telegram এখনো কনফিগার করা নেই।"
        val now = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
        val msg = buildString {
            appendLine("💳 *SAGOR AI — নতুন VIP রিকোয়েস্ট!*")
            appendLine("━━━━━━━━━━━━━━")
            appendLine("• *পেমেন্ট মাধ্যম:* $method")
            appendLine("• *প্যাকেজ:* $plan")
            appendLine("• *সেন্ডার নম্বর:* `$senderNumber`")
            appendLine("• *Transaction ID:* `$trxId`")
            appendLine("• *সময়:* $now")
            appendLine("━━━━━━━━━━━━━━")
            appendLine("যাচাই করে VIP Key তৈরি করে দিন।")
        }
        try {
            val payload = JSONObject()
                .put("chat_id", chatId)
                .put("text", msg)
                .put("parse_mode", "Markdown")
            val req = Request.Builder()
                .url("https://api.telegram.org/bot$token/sendMessage")
                .post(payload.toString().toRequestBody("application/json; charset=UTF-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    true to "✅ আপনার VIP রিকোয়েস্ট সফলভাবে Owner-এর কাছে পাঠানো হয়েছে! যাচাই করে শীঘ্রই Key দেওয়া হবে।"
                } else {
                    false to "রিকোয়েস্ট পাঠানো যায়নি (${resp.code})"
                }
            }
        } catch (e: Exception) {
            false to (e.localizedMessage ?: "নেটওয়ার্ক সমস্যা হয়েছে।")
        }
    }

    private const val DEPOSITS_API_URL =
        "https://api.github.com/repos/lxariyan01608872287-dotcom/SagorAI-Updates/contents/deposits.json"

    private fun resolveGhToken(): String? {
        return try {
            val req = Request.Builder()
                .url("$CONFIG_RAW_URL?t=${System.currentTimeMillis()}")
                .header("Cache-Control", "no-cache")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val obj = JSONObject(resp.body?.string().orEmpty())
                val b64 = obj.optString("ghTokenB64", "").trim()
                if (b64.isNotBlank()) String(Base64.decode(b64, Base64.DEFAULT), Charsets.UTF_8).trim()
                else obj.optString("ghToken", "").trim().ifBlank { null }
            }
        } catch (_: Exception) { null }
    }

    suspend fun submitAdminDepositRequest(
        method: String,
        plan: String,
        senderNumber: String,
        trxId: String,
        userMessage: String = "",
        screenshotBase64: String = ""
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val gh = resolveGhToken() ?: return@withContext false to "সার্ভার কনফিগার করা নেই।"
        return@withContext try {
            var sha: String? = null
            var arr = org.json.JSONArray()
            val getReq = Request.Builder()
                .url("$DEPOSITS_API_URL?ref=main&t=${System.currentTimeMillis()}")
                .header("Authorization", "Bearer $gh")
                .header("Accept", "application/vnd.github+json")
                .get()
                .build()
            client.newCall(getReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val info = JSONObject(resp.body?.string().orEmpty())
                    sha = info.optString("sha", "").ifBlank { null }
                    val raw = String(Base64.decode(info.optString("content", ""), Base64.DEFAULT), Charsets.UTF_8)
                    arr = JSONObject(raw).optJSONArray("deposits") ?: org.json.JSONArray()
                }
            }
            val amount = if (plan.contains("২৯৯") || plan.contains("299")) 299 else 99
            val item = JSONObject()
                .put("app", "SAGOR")
                .put("user", "$senderNumber • $trxId")
                .put("amount", amount)
                .put("method", method)
                .put("message", userMessage.ifBlank { plan })
                .put("screenshot", screenshotBase64)
                .put("status", "Pending")
            val nextArr = org.json.JSONArray()
            nextArr.put(item)
            for (i in 0 until arr.length()) nextArr.put(arr.get(i))
            val outJson = JSONObject().put("deposits", nextArr).toString(2) + "\n"
            val putObj = JSONObject()
                .put("message", "New SAGOR VIP deposit: $trxId")
                .put("content", Base64.encodeToString(outJson.toByteArray(Charsets.UTF_8), Base64.NO_WRAP))
                .put("branch", "main")
            if (sha != null) putObj.put("sha", sha)
            val putReq = Request.Builder()
                .url(DEPOSITS_API_URL)
                .header("Authorization", "Bearer $gh")
                .header("Accept", "application/vnd.github+json")
                .put(putObj.toString().toRequestBody("application/json; charset=UTF-8".toMediaType()))
                .build()
            client.newCall(putReq).execute().use { resp ->
                if (resp.isSuccessful) true to "✅ রিকোয়েস্ট সফলভাবে Admin Panel-এ পাঠানো হয়েছে! যাচাই করে শীঘ্রই VIP চালু হবে।"
                else false to "পাঠানো যায়নি (${resp.code})"
            }
        } catch (e: Exception) {
            false to (e.localizedMessage ?: "নেটওয়ার্ক সমস্যা হয়েছে।")
        }
    }

}
