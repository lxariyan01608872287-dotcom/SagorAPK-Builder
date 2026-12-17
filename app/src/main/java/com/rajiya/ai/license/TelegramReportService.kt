package com.rajiya.ai.license

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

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

    private fun resolveConfig(localToken: String, localChatId: String): Pair<String, String> {
        val cleanLocalToken = localToken.trim()
        val cleanLocalChat = localChatId.trim()
        if (cleanLocalToken.isNotEmpty() && cleanLocalChat.isNotEmpty()) {
            return Pair(cleanLocalToken, cleanLocalChat)
        }
        try {
            val conn = (URL(CONFIG_RAW_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
            }
            if (conn.responseCode in 200..299) {
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                val remoteToken = json.optString("botToken", "").trim()
                val remoteChat = json.optString("chatId", "").trim()
                if (remoteToken.isNotEmpty() && remoteChat.isNotEmpty()) {
                    return Pair(remoteToken, remoteChat)
                }
            }
        } catch (_: Exception) {}
        return Pair(DEFAULT_BOT_TOKEN, DEFAULT_CHAT_ID)
    }

    suspend fun sendPaymentRequest(
        botToken: String,
        chatId: String,
        appLabel: String,
        deviceId: String,
        planLabel: String,
        paymentMethod: String,
        senderNumber: String,
        transactionId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val (token, chat) = resolveConfig(botToken, chatId)
        val bdFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Dhaka")
        }
        val timeStr = bdFormat.format(Date())
        val text = buildString {
            appendLine("💎 নতুন VIP পেমেন্ট রিকোয়েস্ট ($appLabel)")
            appendLine("━━━━━━━━━━━━━━━━━━")
            appendLine("📱 অ্যাপ: $appLabel")
            appendLine("🆔 Device ID: `$deviceId`")
            appendLine("📦 প্যাকেজ: $planLabel")
            appendLine("💳 মাধ্যম: $paymentMethod")
            appendLine("📞 সেন্ডার নম্বর: $senderNumber")
            appendLine("🧾 TrxID: `$transactionId`")
            appendLine("⏰ সময়: $timeStr")
        }
        sendTelegramMessage(token, chat, text)
    }


    suspend fun sendVipPaymentRequest(
        localToken: String,
        localChatId: String,
        method: String,
        plan: String,
        senderNumber: String,
        trxId: String
    ): Pair<Boolean, String> {
        val res = sendPaymentRequest(localToken, localChatId, "APP", "AUTO", plan, method, senderNumber, trxId)
        return if (res.isSuccess) Pair(true, "রিকোয়েস্ট পাঠানো হয়েছে") else Pair(false, "ত্রুটি হয়েছে")
    }

    suspend fun sendLicenseTransferNotice(
        botToken: String,
        chatId: String,
        appLabel: String,
        oldDeviceId: String,
        newDeviceId: String,
        licenseKey: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val (token, chat) = resolveConfig(botToken, chatId)
        val text = "🔄 লাইসেন্স ট্রান্সফার ($appLabel)\nKey: `$licenseKey`\nOld: `$oldDeviceId`\nNew: `$newDeviceId`"
        sendTelegramMessage(token, chat, text)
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
            val url = URL("https://api.telegram.org/bot$token/getUpdates?limit=100&allowed_updates=%5B%22message%22,%22channel_post%22%5D")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
            }
            if (conn.responseCode !in 200..299) {
                return@withContext AutoVerifyResult(false, "সার্ভার সংযোগে সমস্যা হয়েছে, আবার চেষ্টা করুন।")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val updates = JSONObject(body).optJSONArray("result") ?: JSONArray()

            var alreadyClaimed = false
            var matchedOfficialSms = false

            for (i in 0 until updates.length()) {
                val upd = updates.optJSONObject(i) ?: continue
                val msgObj = upd.optJSONObject("message") ?: upd.optJSONObject("channel_post") ?: continue
                val msgChatId = msgObj.optJSONObject("chat")?.opt("id")?.toString() ?: ""
                if (msgChatId != chat) continue
                val txt = msgObj.optString("text", "")
                if (txt.isBlank()) continue
                val upper = txt.uppercase()

                if (upper.contains("[CLAIMED_TRX:$trxId]")) {
                    alreadyClaimed = true
                }

                val isOfficialHeader = upper.contains("FROM: BKASH") || upper.contains("FROM: NAGAD") ||
                    upper.startsWith("BKASH") || upper.startsWith("NAGAD")
                val isOfficialReceipt = upper.contains("YOU HAVE RECEIVED") ||
                    upper.contains("MONEY RECEIVED") ||
                    upper.contains("CASH IN")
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

            val lockNotice = buildString {
                appendLine("✅ অটো-ভেরিফাইড VIP আনলক ($appLabel)")
                appendLine("[CLAIMED_TRX:$trxId]")
                appendLine("🆔 Device ID: `$deviceId`")
                appendLine("📦 প্যাকেজ: $planLabel ($requiredAmount৳)")
                appendLine("💳 মাধ্যম: $paymentMethod | সেন্ডার: $senderNumber")
            }
            sendTelegramMessage(token, chat, lockNotice)

            AutoVerifyResult(
                success = true,
                message = "পেমেন্ট ভেরিফাই সফল! আপনার VIP আনলক হয়ে গেছে।",
                planDays = planDays
            )
        } catch (e: Exception) {
            AutoVerifyResult(false, "নেটওয়ার্ক ত্রুটি: ${e.message ?: "আবার চেষ্টা করুন"}")
        }
    }

    private fun sendTelegramMessage(token: String, chat: String, text: String): Result<Unit> {
        return try {
            val url = URL("https://api.telegram.org/bot$token/sendMessage")
            val payload = "chat_id=${URLEncoder.encode(chat, "UTF-8")}&text=${URLEncoder.encode(text, "UTF-8")}&parse_mode=Markdown"
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                connectTimeout = 8000
                readTimeout = 8000
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload) }
            if (conn.responseCode in 200..299) Result.success(Unit)
            else Result.failure(Exception("HTTP ${conn.responseCode}"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
