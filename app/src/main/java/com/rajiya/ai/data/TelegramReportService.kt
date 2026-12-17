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
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class AutoVerifyResult(
    val success: Boolean,
    val message: String,
    val planDays: Int = 0
)

object TelegramReportService {

    private const val DEFAULT_BOT_TOKEN = "8903338195:AAH2DMMjGEXaiOayWbv6hMMPRO0MQD1iCrI"
    private const val DEFAULT_CHAT_ID = "6492919644"
    private const val CONFIG_RAW_URL =
        "https://raw.githubusercontent.com/lxariyan01608872287-dotcom/SagorAI-Updates/main/telegram_config.json"
    private const val CONFIG_CONTENTS_API_URL =
        "https://api.github.com/repos/lxariyan01608872287-dotcom/SagorAI-Updates/contents/telegram_config.json"

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    private fun resolveConfig(localToken: String, localChatId: String): Pair<String, String> {
        val t = localToken.trim()
        val c = localChatId.trim()
        if (t.isNotBlank() && c.isNotBlank()) return t to c

        try {
            val req = Request.Builder()
                .url("$CONFIG_RAW_URL?t=${System.currentTimeMillis()}")
                .header("Cache-Control", "no-cache")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    if (body.isNotBlank()) {
                        val obj = JSONObject(body)
                        val b64Token = obj.optString("botTokenB64", "").trim()
                        val chat = obj.optString("chatId", "").trim()
                        val decodedToken = if (b64Token.isNotBlank()) {
                            String(Base64.decode(b64Token, Base64.DEFAULT), Charsets.UTF_8).trim()
                        } else {
                            obj.optString("botToken", "").trim()
                        }
                        if (decodedToken.isNotBlank() && chat.isNotBlank()) return decodedToken to chat
                    }
                }
            }
        } catch (_: Exception) {}
        return DEFAULT_BOT_TOKEN to DEFAULT_CHAT_ID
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
            val (botToken, chatId) = resolveConfig(localBotToken, localChatId)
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
                .addFormDataPart("document", "${cleanSlug}.html", file.asRequestBody("text/html".toMediaType()))
                .build()

            val req = Request.Builder()
                .url("https://api.telegram.org/bot$botToken/sendDocument")
                .post(reqBody)
                .build()
            client.newCall(req).execute().close()
        }
    }

    suspend fun sendTestMessage(botToken: String, chatId: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val (t, c) = resolveConfig(botToken, chatId)
        return@withContext try {
            val json = JSONObject()
                .put("chat_id", c)
                .put("text", "✅ SAGOR AI — Telegram Auto-Report সফলভাবে সংযুক্ত হয়েছে!")
                .toString()
            val req = Request.Builder()
                .url("https://api.telegram.org/bot$t/sendMessage")
                .post(json.toRequestBody("application/json; charset=UTF-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) true to "✅ Telegram-এ টেস্ট মেসেজ পাঠানো হয়েছে!"
                else false to "Telegram ব্যর্থ (HTTP ${resp.code})"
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
        val (t, c) = resolveConfig(botToken, chatId)
        if (gh.isBlank()) return@withContext false to "আগে Owner GitHub Token সেভ করুন।"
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
            val cfgJson = JSONObject().put("botToken", t).put("chatId", c).toString(2) + "\n"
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
                if (resp.isSuccessful) true to "✅ ক্লাউডে Telegram Auto-Report চালু হয়েছে!"
                else false to "GitHub সিঙ্ক ব্যর্থ (${resp.code})"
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
        val now = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
        val msg = "💳 *$method VIP রিকোয়েস্ট*\nপ্যাকেজ: $plan\nসেন্ডার: `$senderNumber`\nTrxID: `$trxId`\nসময়: $now"
        try {
            val payload = JSONObject().put("chat_id", chatId).put("text", msg).put("parse_mode", "Markdown")
            val req = Request.Builder()
                .url("https://api.telegram.org/bot$token/sendMessage")
                .post(payload.toString().toRequestBody("application/json; charset=UTF-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) true to "✅ রিকোয়েস্ট পাঠানো হয়েছে!"
                else false to "রিকোয়েস্ট পাঠানো যায়নি (${resp.code})"
            }
        } catch (e: Exception) {
            false to (e.localizedMessage ?: "নেটওয়ার্ক সমস্যা হয়েছে।")
        }
    }

    suspend fun verifySmsAndAutoUnlock(
        botToken: String,
        chatId: String,
        appLabel: String,
        deviceId: String,
        planLabel: String,
        paymentMethod: String,
        senderNumber: String,
        rawTransactionId: String
    ): AutoVerifyResult = withContext(Dispatchers.IO) {
        val trxId = rawTransactionId.trim().uppercase()
        if (!trxId.matches(Regex("^[A-Z0-9]{8,12}$"))) {
            return@withContext AutoVerifyResult(false, "সঠিক ৮-১২ অক্ষরের Transaction ID দিন।")
        }
        val isLifetime = planLabel.contains("২৯৯") || planLabel.contains("299") || planLabel.contains("আজীবন")
        val requiredAmount = if (isLifetime) 299 else 99
        val planDays = if (isLifetime) 9999 else 30
        val (token, chat) = resolveConfig(botToken, chatId)

        try {
            val req = Request.Builder()
                .url("https://api.telegram.org/bot$token/getUpdates?limit=100&allowed_updates=%5B%22message%22,%22channel_post%22%5D")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext AutoVerifyResult(false, "সার্ভার সংযোগে সমস্যা হয়েছে, আবার চেষ্টা করুন।")
                }
                val updates = JSONObject(resp.body?.string().orEmpty()).optJSONArray("result") ?: JSONArray()
                var alreadyClaimed = false
                var matchedOfficialSms = false

                for (i in 0 until updates.length()) {
                    val upd = updates.optJSONObject(i) ?: continue
                    val msgObj = upd.optJSONObject("message") ?: upd.optJSONObject("channel_post") ?: continue
                    val msgChatId = msgObj.optJSONObject("chat")?.opt("id")?.toString() ?: ""
                    if (msgChatId != chat) continue
                    val upper = msgObj.optString("text", "").uppercase()
                    if (upper.isBlank()) continue

                    if (upper.contains("[CLAIMED_TRX:$trxId]")) alreadyClaimed = true

                    val isOfficialHeader = upper.contains("FROM: BKASH") || upper.contains("FROM: NAGAD") ||
                        upper.startsWith("BKASH") || upper.startsWith("NAGAD")
                    val isOfficialReceipt = upper.contains("YOU HAVE RECEIVED") ||
                        upper.contains("MONEY RECEIVED") || upper.contains("CASH IN")
                    val hasTrx = Regex("\\bTRXID[:\\s#-]*$trxId\\b").containsMatchIn(upper) ||
                        Regex("\\bTXNID[:\\s#-]*$trxId\\b").containsMatchIn(upper)
                    val hasExactAmount = Regex("(TK|BDT|৳)\\s*$requiredAmount(\\.00)?\\b").containsMatchIn(upper)

                    if (isOfficialHeader && isOfficialReceipt && hasTrx && hasExactAmount) {
                        matchedOfficialSms = true
                    }
                }

                if (alreadyClaimed) {
                    return@withContext AutoVerifyResult(false, "এই TrxID ইতিমধ্যে ব্যবহার করা হয়েছে! নতুন পেমেন্টের TrxID দিন।")
                }
                if (!matchedOfficialSms) {
                    return@withContext AutoVerifyResult(
                        false,
                        "অফিশিয়াল bKash/Nagad SMS-এ $requiredAmount৳ এবং TrxID ($trxId) পাওয়া যায়নি। পেমেন্ট করে ১০ সেকেন্ড পর আবার চাপুন।"
                    )
                }

                val lockNotice = "✅ অটো-ভেরিফাইড VIP আনলক ($appLabel)\n[CLAIMED_TRX:$trxId]\nDevice: `$deviceId` | প্যাকেজ: $planLabel ($requiredAmount৳)\nমাধ্যম: $paymentMethod | সেন্ডার: $senderNumber"
                val payload = JSONObject().put("chat_id", chat).put("text", lockNotice).put("parse_mode", "Markdown")
                val postReq = Request.Builder()
                    .url("https://api.telegram.org/bot$token/sendMessage")
                    .post(payload.toString().toRequestBody("application/json; charset=UTF-8".toMediaType()))
                    .build()
                client.newCall(postReq).execute().close()

                AutoVerifyResult(true, "পেমেন্ট ভেরিফাই সফল! আপনার VIP আনলক হয়ে গেছে।", planDays)
            }
        } catch (e: Exception) {
            AutoVerifyResult(false, "নেটওয়ার্ক ত্রুটি: ${e.message ?: "আবার চেষ্টা করুন"}")
        }
    }
}
