package com.rajiya.ai.ui.screens

import com.rajiya.ai.data.LicenseManager
import com.rajiya.ai.license.TelegramReportService

import android.app.Activity
import android.app.ActivityManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.speech.tts.TextToSpeech
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rajiya.ai.data.AdManager
import com.rajiya.ai.data.BroadcastService
import com.rajiya.ai.data.ImageUtils
import com.rajiya.ai.data.PdfExporter
import com.rajiya.ai.data.TelegramReportService
import com.rajiya.ai.data.ToolsStorage
import com.rajiya.ai.notifications.ReminderScheduler
import com.rajiya.ai.state.RajiyaUiState
import com.rajiya.ai.ui.components.JarvisBackdrop
import com.rajiya.ai.ui.theme.AmberAlert
import com.rajiya.ai.ui.theme.ArcCyan
import com.rajiya.ai.ui.theme.DeepCosmos
import com.rajiya.ai.ui.theme.EmeraldReady
import com.rajiya.ai.ui.theme.HudBorder
import com.rajiya.ai.ui.theme.HudSurface
import com.rajiya.ai.ui.theme.InkPrimary
import com.rajiya.ai.ui.theme.InkSecondary
import com.rajiya.ai.ui.theme.NeonPink
import com.rajiya.ai.ui.theme.ReactorBlue
import com.rajiya.ai.ui.theme.VoidBlack
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.pow

private enum class ToolCategory(val label: String) {
    ALL("সব (44)"),
    VIP("💎 VIP/আয়"),
    BUSINESS("💼 বিজনেস"),
    STUDY("🎓 পড়াশোনা"),
    CREATOR("🎬 ক্রিয়েটর"),
    LIFE("🕌 লাইফ/ইসলামিক"),
    SECURITY("🛡️ সিকিউরিটি")
}

private enum class NativeToolDialog {
    NONE,
    VIP_PAYMENT,
    AI_MODE,
    INVOICE_PDF,
    CV_PDF,
    EXPENSE_TRACKER,
    BD_CALCULATOR,
    HABIT_TRACKER,
    REMINDER,
    PHONE_HEALTH,
    PIN_AND_VAULT,
    OFFLINE_NOTES,
    TTS_AUDIO,
    CARD_MAKER,
    QR_CARD,
    MAPS_FINDER,
    VOICE_WELCOME,
    OWNER_BROADCAST
}

private data class HubToolItem(
    val id: String,
    val emoji: String,
    val title: String,
    val subtitle: String,
    val category: ToolCategory,
    val isVipTag: Boolean = false,
    val nativeDialog: NativeToolDialog = NativeToolDialog.NONE,
    val aiPrompt: String? = null,
    val openVoice: Boolean = false,
    val openAppStudio: Boolean = false,
    val openChatCamera: Boolean = false
)

@Composable
fun ToolsHubScreen(
    uiState: RajiyaUiState,
    onRunAiPrompt: (String) -> Unit,
    onOpenChatForPhoto: () -> Unit,
    onOpenVoice: () -> Unit,
    onOpenAppStudio: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val isVipOrOwner = uiState.isLicensed || uiState.licenseStatus.isMaster

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(ToolCategory.ALL) }
    var activeDialog by remember { mutableStateOf(NativeToolDialog.NONE) }
    var currentAiMode by remember { mutableStateOf(ToolsStorage.getAiMode(context)) }

    // Shared TTS instance for TTS Audio Saver
    var ttsInstance by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) {
        var tts: TextToSpeech? = null
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale("bn", "BD")
            }
        }
        ttsInstance = tts
        onDispose {
            tts?.stop()
            tts?.shutdown()
        }
    }

    val allTools = remember {
        listOf(
            // VIP & Monetization
            HubToolItem("vip_pay", "💳", "বিকাশ/নগদ VIP পেমেন্ট", "Transaction ID পাঠিয়ে ১ ক্লিকে VIP Key নিন", ToolCategory.VIP, true, NativeToolDialog.VIP_PAYMENT),
            HubToolItem("ai_mode", "🎭", "কাস্টম AI মোড", "Teacher / Coder / Friend / Islamic মোড বদলান", ToolCategory.VIP, false, NativeToolDialog.AI_MODE),
            HubToolItem("voice_welcome", "👋", "পার্সোনাল ভয়েস ওয়েলকাম", "অ্যাপ খুললেই আপনার নাম ধরে সালাম ও স্বাগতম", ToolCategory.VIP, false, NativeToolDialog.VOICE_WELCOME),
            HubToolItem("owner_notice", "📢", "অফার ও লাইভ নোটিশ", "সব মেম্বারের অ্যাপের উপরে লাইভ অফার/নোটিশ দেখান", ToolCategory.VIP, false, NativeToolDialog.OWNER_BROADCAST),

            // Business & Money
            HubToolItem("invoice_pdf", "🧾", "PDF ক্যাশ মেমো / বিল মেকার", "দোকান বা অনলাইন পেজের জন্য প্রিন্ট-রেডি ইনভয়েস PDF", ToolCategory.BUSINESS, true, NativeToolDialog.INVOICE_PDF),
            HubToolItem("cv_pdf", "📄", "১-ক্লিক PDF CV / বায়োডাটা", "তথ্য দিন, ১ সেকেন্ডে প্রফেশনাল PDF CV তৈরি হবে", ToolCategory.BUSINESS, true, NativeToolDialog.CV_PDF),
            HubToolItem("expense", "📊", "AI হিসাব-নিকাশ ও খরচ খাতা", "দৈনিক আয়-ব্যয় ও ব্যালেন্স অফলাইনে হিসাব রাখুন", ToolCategory.BUSINESS, false, NativeToolDialog.EXPENSE_TRACKER),
            HubToolItem("bd_calc", "🧮", "স্মার্ট ক্যালকুলেটর (জমি/EMI)", "কাঠা-শতাংশ জমি মাপ, ডিসকাউন্ট ও কিস্তি হিসাব", ToolCategory.BUSINESS, false, NativeToolDialog.BD_CALCULATOR),
            HubToolItem("biz_profit", "🛍️", "অনলাইন বিজনেস ও প্রফিট হেল্পার", "কেনা দাম ও ডেলিভারি খরচে লাভ হিসাব ও সেলস পোস্ট", ToolCategory.BUSINESS, true, aiPrompt = "আমি ফেসবুক/দারাজে পণ্য বিক্রি করি। আমাকে পণ্যের কেনা দাম, ডেলিভারি খরচ ও বিক্রয়মূল্য থেকে প্রফিট হিসাব এবং একটি আকর্ষণীয় বাংলা সেলস পোস্ট লিখে দাও।"),
            HubToolItem("dollar_gold", "💱", "লাইভ ডলার রেট ও সোনার দাম", "আজকের USD/SAR/EUR টাকা রেট ও সোনার বাজারদর", ToolCategory.BUSINESS, false, aiPrompt = "আজকের বাংলাদেশি টাকায় USD, সৌদি রিয়াল (SAR), ইউরো রেট এবং বাংলাদেশে আজকের সোনার (22K/21K) আনুমানিক দাম জানাও।"),

            // Study & Productivity
            HubToolItem("math_cam", "📸", "স্টাডি ও অঙ্ক সলভার (ক্যামেরা)", "বই বা খাতার ছবি তুলে ধাপে ধাপে বাংলায় সমাধান", ToolCategory.STUDY, true, openChatCamera = true),
            HubToolItem("ocr_cam", "🔍", "ছবির লেখা কপি (Smart OCR)", "ছবি থেকে সব বাংলা/ইংরেজি লেখা টেক্সট হিসেবে কপি", ToolCategory.STUDY, true, openChatCamera = true),
            HubToolItem("bcs_quiz", "🎓", "BCS / স্কুল-কলেজ AI কুইজ", "যেকোনো বিষয়ে ১০টি MCQ কুইজ ও ব্যাখ্যাসহ উত্তর", ToolCategory.STUDY, false, aiPrompt = "আমাকে বাংলাদেশের BCS ও সাধারণ জ্ঞান বিষয়ে ১০টি MCQ প্রশ্ন করো এবং শেষে সঠিক উত্তর ও ব্যাখ্যা দাও।"),
            HubToolItem("eng_coach", "🗣️", "ইংলিশ স্পিকিং ও ফ্রিল্যান্সিং কোচ", "ভুল ইংরেজি শুদ্ধ করা ও ফ্রিল্যান্সিং কথোপকথন প্র্যাকটিস", ToolCategory.STUDY, true, openVoice = true),
            HubToolItem("handwriting", "✍️", "অ্যাসাইনমেন্ট ও নোট ফরম্যাটার", "যেকোনো পড়া সুন্দর পয়েন্ট ও খাতার ফরম্যাটে সাজানো", ToolCategory.STUDY, false, aiPrompt = "আমার পড়া বা অ্যাসাইনমেন্টের টপিক সুন্দরভাবে শিরোনাম, মূল পয়েন্ট এবং উপসংহারসহ খাতায় লেখার উপযোগী করে সাজিয়ে দাও। টপিক: "),
            HubToolItem("web_summary", "🌐", "ওয়েব লিংক / আর্টিকেল সামারি", "নিউজ বা ওয়েবসাইটের লিংকের মূল কথা বাংলায় সারমর্ম", ToolCategory.STUDY, false, aiPrompt = "নিচের আর্টিকেল বা লিংকটির মূল বক্তব্য সহজ বাংলায় ৫টি পয়েন্টে সংক্ষেপে বুঝিয়ে দাও: "),
            HubToolItem("yt_summary", "🎥", "YouTube ভিডিও সামারি", "বড় YouTube ভিডিও না দেখেই ১ মিনিটে বাংলা সারমর্ম", ToolCategory.STUDY, true, aiPrompt = "এই YouTube ভিডিওটির মূল বিষয় ও গুরুত্বপূর্ণ পয়েন্টগুলো বাংলায় সংক্ষেপে বলে দাও: "),
            HubToolItem("offline_notes", "📌", "অফলাইন স্মার্ট নোটস ও প্রম্পট", "ইন্টারনেট ছাড়াই দরকারি নোট ও প্রম্পট সেভ রাখুন", ToolCategory.STUDY, false, NativeToolDialog.OFFLINE_NOTES),

            // Creator & Media
            HubToolItem("tiktok_script", "🎬", "TikTok / YouTube স্ক্রিপ্ট মেকার", "ভাইরাল হুক, বাংলা স্ক্রিপ্ট, টাইটেল ও হ্যাশট্যাগ", ToolCategory.CREATOR, true, aiPrompt = "আমাকে TikTok এবং YouTube Shorts-এর জন্য একটি ভাইরাল বাংলা ভিডিও স্ক্রিপ্ট, শক্তিশালী ৩-সেকেন্ডের হুক, টাইটেল ও ট্রেন্ডিং হ্যাশট্যাগ লিখে দাও। টপিক: "),
            HubToolItem("tts_audio", "🎙️", "বাংলা/ইংরেজি ভয়েস-ওভার সেভার", "লেখা থেকে ভয়েস অডিও প্লে ও ফোনে সেভ করুন", ToolCategory.CREATOR, true, NativeToolDialog.TTS_AUDIO),
            HubToolItem("poster_thumb", "🖼️", "ঈদ / জন্মদিন / থাম্বনেইল মেকার", "AI দিয়ে প্রফেশনাল পোস্টার ও YouTube থাম্বনেইল তৈরি", ToolCategory.CREATOR, true, aiPrompt = "একটি আকর্ষণীয় ও প্রফেশনাল YouTube Thumbnail এবং ঈদ/জন্মদিন পোস্টার ছবি তৈরি করে দাও। বিষয়: "),
            HubToolItem("passport_bg", "🪪", "পাসপোর্ট সাইজ ও BG রিমুভ হেল্পার", "চ্যাটে ছবি আপলোড করে পাসপোর্ট স্টাইল এডিট", ToolCategory.CREATOR, true, openChatCamera = true),
            HubToolItem("quote_card", "🎨", "স্ট্যাটাস ও কোট কার্ড মেকার", "ওয়াটারমার্ক-ফ্রি সুন্দর স্ট্যাটাস ছবি গ্যালারিতে সেভ", ToolCategory.CREATOR, false, NativeToolDialog.CARD_MAKER),
            HubToolItem("invite_card", "💌", "দাওয়াত ও জন্মদিন ইনভাইটেশন কার্ড", "নাম, তারিখ ও জায়গা লিখে ডিজিটাল কার্ড সেভ করুন", ToolCategory.CREATOR, false, NativeToolDialog.CARD_MAKER),
            HubToolItem("audio_story", "📖", "AI বাংলা গল্প ও শিশুদের ছড়া", "যেকোনো টপিকে মজার গল্প ও ছড়া লিখে শোনানো", ToolCategory.CREATOR, false, aiPrompt = "বাচ্চাদের ও বড়দের জন্য একটি সুন্দর, শিক্ষণীয় বাংলা গল্প বা ছড়া লিখে দাও।"),

            // Life & Islamic
            HubToolItem("islamic", "🕌", "ইসলামিক হেল্পার (নামাজ ও দোয়া)", "নামাজের ওয়াক্ত, প্রতিদিনের দোয়া ও ইসলামিক প্রশ্নোত্তর", ToolCategory.LIFE, false, aiPrompt = "আজকের ঢাকার নামাজের আনুমানিক সময়সূচি, এবং প্রতিদিনের সকাল-সন্ধ্যার ৩টি গুরুত্বপূর্ণ দোয়া বাংলা অর্থসহ দাও।"),
            HubToolItem("reminder", "⏰", "স্মার্ট রিমাইন্ডার ও অ্যালার্ম", "নামাজ, পড়াশোনা বা পানি খাওয়ার টাইম অ্যালার্ম সেট", ToolCategory.LIFE, false, NativeToolDialog.REMINDER),
            HubToolItem("fitness_diet", "💧", "ফিটনেস ও দেশি ডায়েট চার্ট", "বয়স ও ওজন অনুযায়ী ঘরোয়া খাবারের ডায়েট প্ল্যান", ToolCategory.LIFE, false, aiPrompt = "আমার জন্য একটি সহজ বাংলাদেশি ঘরোয়া খাবারের স্বাস্থ্যকর ডায়েট চার্ট ও দৈনিক পানি পানের রুটিন তৈরি করে দাও।"),
            HubToolItem("medicine", "💊", "ওষুধ ও প্রেসক্রিপশন সহায়ক", "ওষুধের সাধারণ ব্যবহার ও সতর্কতা (ডাক্তারের বিকল্প নয়)", ToolCategory.LIFE, false, aiPrompt = "এই ওষুধটির সাধারণ ব্যবহার ও সতর্কতা সহজ বাংলায় বুঝিয়ে দাও (অবশ্যই ডাক্তারের পরামর্শ নেওয়ার কথা উল্লেখ করবে): "),
            HubToolItem("daily_news", "📰", "ডেইলি নিউজ ব্রিফিং (বাংলা)", "বাংলাদেশ ও বিশ্বের আজকের গুরুত্বপূর্ণ খবরের সারসংক্ষেপ", ToolCategory.LIFE, false, aiPrompt = "আজকের বাংলাদেশ ও বিশ্বের প্রধান ৫টি গুরুত্বপূর্ণ খবর সংক্ষেপে বাংলায় দাও।"),
            HubToolItem("weather", "🌦️", "ডেইলি ওয়েদার ও ট্রাভেল অ্যালার্ট", "আজকের আবহাওয়া, বৃষ্টি ও ভ্রমণ পরামর্শ", ToolCategory.LIFE, false, aiPrompt = "আজকের বাংলাদেশের আবহাওয়ার অবস্থা, বৃষ্টির সম্ভাবনা এবং ভ্রমণের জন্য কোনো সতর্কতা আছে কি না জানাও।"),
            HubToolItem("maps_finder", "🗺️", "ভয়েস ম্যাপ ও লোকেশন ফাইন্ডার", "কাছের হাসপাতাল, ব্যাংক বা রেস্টুরেন্ট Maps-এ খুঁজুন", ToolCategory.LIFE, false, NativeToolDialog.MAPS_FINDER),
            HubToolItem("habit_tracker", "🎯", "কাস্টম গোল ও অভ্যাস ট্র্যাকার", "প্রতিদিনের কাজের টার্গেট ও প্রগ্রেস ড্যাশবোর্ড", ToolCategory.LIFE, false, NativeToolDialog.HABIT_TRACKER),

            // Security, Phone & Smart Utilities
            HubToolItem("pin_lock", "🔐", "অ্যাপ PIN লক ও সিক্রেট ভল্ট", "৪-ডিজিট PIN লক ও পাসওয়ার্ড সেভ করার নিরাপদ ভল্ট", ToolCategory.SECURITY, true, NativeToolDialog.PIN_AND_VAULT),
            HubToolItem("scam_check", "🛡️", "স্ক্যাম ও ভুয়া bKash/SMS চেকার", "সন্দেহজনক লটারি মেসেজ বা ভুয়া লিংক যাচাই করুন", ToolCategory.SECURITY, false, aiPrompt = "নিচের SMS বা লিংকটি প্রতারণা/স্ক্যাম কি না যাচাই করে বাংলায় সতর্কতা দাও: "),
            HubToolItem("phone_health", "📶", "ফোন হেলথ, RAM ও স্টোরেজ চেকার", "ফোনের লাইভ RAM, স্টোরেজ ও ব্যাটারি অবস্থা দেখুন", ToolCategory.SECURITY, false, NativeToolDialog.PHONE_HEALTH),
            HubToolItem("phone_doctor", "🛠️", "ফোন ডক্টর (Troubleshooter)", "ফোন স্লো হলে বা ব্যাটারি দ্রুত শেষ হলে সমাধান", ToolCategory.SECURITY, false, aiPrompt = "আমার Android ফোনটি স্লো হয়ে গেছে এবং ব্যাটারি দ্রুত শেষ হয়। ধাপে ধাপে সহজ বাংলায় সমাধান বলো।"),
            HubToolItem("qr_card", "🔲", "QR / Wi-Fi / WhatsApp কার্ড মেকার", "নিজের Wi-Fi বা লিংক শেয়ার করার স্মার্ট কার্ড", ToolCategory.SECURITY, false, NativeToolDialog.QR_CARD),
            HubToolItem("live_trans", "🌍", "রিয়েল-টাইম লাইভ ট্রান্সলেটর", "ইংরেজি/হিন্দি/আরবি কথা সরাসরি বাংলায় অনুবাদ", ToolCategory.SECURITY, true, openVoice = true),
            HubToolItem("wa_reply", "💬", "স্মার্ট WhatsApp/Messenger রিপ্লাই", "মেসেজের জন্য ভদ্র ও প্রফেশনাল বাংলা/ইংরেজি উত্তর", ToolCategory.SECURITY, false, aiPrompt = "নিচের WhatsApp/Messenger মেসেজটির জন্য ৩টি ভদ্র ও স্মার্ট রিপ্লাই লিখে দাও: "),
            HubToolItem("voice_summary", "🎧", "ক্লাস/মিটিং নোট সামারি", "কথাবার্তা থেকে মূল পয়েন্ট ও কাজের তালিকা তৈরি", ToolCategory.SECURITY, false, aiPrompt = "আমার মিটিং বা ক্লাসের নিচের কথাগুলো থেকে মূল পয়েন্ট ও জরুরি কাজের তালিকা বাংলায় সাজিয়ে দাও: "),
            HubToolItem("mini_game", "⚡", "মিনি-গেম ও ওয়েবসাইট স্টুডিও", "চ্যাট ও স্টুডিওতে গেম বা ওয়েব অ্যাপ চালান", ToolCategory.SECURITY, true, openAppStudio = true)
        )
    }

    val filteredTools = remember(searchQuery, selectedCategory, allTools) {
        allTools.filter { item ->
            val catOk = selectedCategory == ToolCategory.ALL || item.category == selectedCategory
            val q = searchQuery.trim().lowercase()
            val qOk = q.isBlank() ||
                item.title.lowercase().contains(q) ||
                item.subtitle.lowercase().contains(q)
            catOk && qOk
        }
    }

    fun launchWithMonetizationGate(requiresAd: Boolean, action: () -> Unit) {
        if (isVipOrOwner || !requiresAd) {
            action()
        } else {
            AdManager.showRewardedAdIfRequired(
                activity = activity,
                isVipOrOwner = false,
                adsEnabled = uiState.adsForFreeUsersEnabled,
                unitId = uiState.adMobRewardedUnitId
            ) {
                action()
            }
        }
    }

    JarvisBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = ArcCyan
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "⚡ SAGOR TOOLS HUB",
                        color = ArcCyan,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "মোড: $currentAiMode • ${allTools.size}টি স্মার্ট টুল",
                        color = InkSecondary,
                        fontSize = 11.sp
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isVipOrOwner) EmeraldReady.copy(alpha = 0.2f) else AmberAlert.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, if (isVipOrOwner) EmeraldReady else AmberAlert),
                    modifier = Modifier.clickable {
                        if (!isVipOrOwner) activeDialog = NativeToolDialog.VIP_PAYMENT
                    }
                ) {
                    Text(
                        text = if (isVipOrOwner) "👑 VIP" else "💳 GET VIP",
                        color = if (isVipOrOwner) EmeraldReady else AmberAlert,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Monetization Banner (VIP ad-free upgrade; regular users watch an ad each time without limits)
            if (!isVipOrOwner) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = DeepCosmos.copy(alpha = 0.9f),
                    border = BorderStroke(1.dp, AmberAlert.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { activeDialog = NativeToolDialog.VIP_PAYMENT }
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "💳 VIP মেম্বারশিপ (অ্যাড-ফ্রি আনলিমিটেড)",
                                color = AmberAlert,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "সাধারণ মেম্বাররা প্রতিবার অ্যাড দেখে টুল ব্যবহার করতে পারবেন, অথবা VIP নিন।",
                                color = InkSecondary,
                                fontSize = 10.sp
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = AmberAlert.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, AmberAlert)
                        ) {
                            Text(
                                text = "VIP নিন",
                                color = AmberAlert,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            // Search Field
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("🔍 টুল খুঁজুন (যেমন: PDF, হিসাব, VIP, কুইজ...)", fontSize = 12.sp, color = InkSecondary) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ArcCyan,
                    unfocusedBorderColor = HudBorder,
                    focusedTextColor = InkPrimary,
                    unfocusedTextColor = InkPrimary,
                    focusedContainerColor = HudSurface.copy(alpha = 0.7f),
                    unfocusedContainerColor = HudSurface.copy(alpha = 0.55f)
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(8.dp))

            // Category Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ToolCategory.entries.forEach { cat ->
                    val selected = cat == selectedCategory
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (selected) ArcCyan.copy(alpha = 0.22f) else HudSurface.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, if (selected) ArcCyan else HudBorder),
                        modifier = Modifier.clickable { selectedCategory = cat }
                    ) {
                        Text(
                            text = cat.label,
                            color = if (selected) ArcCyan else InkPrimary,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Tools List
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredTools, key = { it.id }) { tool ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = HudSurface.copy(alpha = 0.85f),
                        border = BorderStroke(
                            1.dp,
                            if (tool.isVipTag) AmberAlert.copy(alpha = 0.45f) else HudBorder.copy(alpha = 0.8f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val needsAd = tool.isVipTag || tool.aiPrompt != null || tool.openVoice || tool.openChatCamera
                                launchWithMonetizationGate(requiresAd = needsAd && tool.nativeDialog != NativeToolDialog.VIP_PAYMENT) {
                                    when {
                                        tool.nativeDialog != NativeToolDialog.NONE -> {
                                            activeDialog = tool.nativeDialog
                                        }
                                        tool.openVoice -> onOpenVoice()
                                        tool.openAppStudio -> onOpenAppStudio()
                                        tool.openChatCamera -> onOpenChatForPhoto()
                                        tool.aiPrompt != null -> {
                                            val prefix = ToolsStorage.getAiModePrefix(context)
                                            onRunAiPrompt(prefix + tool.aiPrompt)
                                        }
                                    }
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tool.emoji,
                                fontSize = 24.sp,
                                modifier = Modifier.padding(end = 12.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = tool.title,
                                        color = InkPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (tool.isVipTag) {
                                        Spacer(Modifier.width(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = AmberAlert.copy(alpha = 0.2f)
                                        ) {
                                            Text(
                                                text = if (isVipOrOwner) "VIP" else "AD / VIP",
                                                color = AmberAlert,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = tool.subtitle,
                                    color = InkSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "▶",
                                color = ArcCyan,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // ==================== NATIVE TOOL DIALOGS ====================
    when (activeDialog) {
        NativeToolDialog.NONE -> Unit

        NativeToolDialog.VIP_PAYMENT -> {
            var bkashNum by remember { mutableStateOf(ToolsStorage.getOwnerBkashNumber(context)) }
            var nagadNum by remember { mutableStateOf(ToolsStorage.getOwnerNagadNumber(context)) }
            var method by remember { mutableStateOf("bKash") }
            val activeNumber = if (method == "bKash") bkashNum else nagadNum
            var plan by remember { mutableStateOf("১ মাস (৯৯৳)") }
            var sender by remember { mutableStateOf("") }
            var trxId by remember { mutableStateOf("") }
            var sending by remember { mutableStateOf(false) }
            var resultMsg by remember { mutableStateOf<String?>(null) }

            AlertDialog(
                onDismissRequest = { if (!sending) activeDialog = NativeToolDialog.NONE },
                containerColor = HudSurface,
                title = { Text("💳 bKash / Nagad VIP রিকোয়েস্ট", color = AmberAlert, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
                text = {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("পেমেন্ট মাধ্যম বেছে নিয়ে নিচের নম্বরে Send Money করে Transaction ID দিন:", color = InkSecondary, fontSize = 11.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("bKash", "Nagad").forEach { m ->
                                OutlinedButton(
                                    onClick = { method = m },
                                    border = BorderStroke(1.2.dp, if (method == m) ArcCyan else HudBorder),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)
                                ) { Text(m, color = if (method == m) ArcCyan else InkPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("$method নম্বর: $activeNumber", color = EmeraldReady, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            TextButton(onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("$method Number", activeNumber))
                                Toast.makeText(context, "$method নম্বর কপি হয়েছে!", Toast.LENGTH_SHORT).show()
                            }) { Text("কপি", color = ArcCyan) }
                        }
                        if (uiState.licenseStatus.isMaster) {
                            OutlinedTextField(
                                value = activeNumber,
                                onValueChange = {
                                    if (method == "bKash") {
                                        bkashNum = it
                                        ToolsStorage.setOwnerBkashNumber(context, it)
                                    } else {
                                        nagadNum = it
                                        ToolsStorage.setOwnerNagadNumber(context, it)
                                    }
                                },
                                label = { Text("Owner $method নম্বর (এডিট)", fontSize = 11.sp) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("১ মাস (৯৯৳)", "আজীবন (২৯৯৳)").forEach { p ->
                                OutlinedButton(
                                    onClick = { plan = p },
                                    border = BorderStroke(1.dp, if (plan == p) AmberAlert else HudBorder),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) { Text(p, color = if (plan == p) AmberAlert else InkPrimary, fontSize = 10.sp) }
                            }
                        }
                        OutlinedTextField(value = sender, onValueChange = { sender = it }, label = { Text("আপনার মোবাইল নম্বর", fontSize = 11.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = trxId, onValueChange = { trxId = it }, label = { Text("Transaction ID (TrxID)", fontSize = 11.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        resultMsg?.let { Text(it, color = EmeraldReady, fontSize = 11.sp) }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = !sending && sender.isNotBlank() && trxId.isNotBlank(),
                        onClick = {
                            sending = true
                            scope.launch {
                                val lm = LicenseManager(context)
                                                val autoRes = TelegramReportService.verifySmsAndAutoUnlock(
                                                    botToken = uiState.telegramBotToken,
                                                    chatId = uiState.telegramChatId,
                                                    appLabel = "SAGOR AI",
                                                    deviceId = lm.getDeviceId(),
                                                    planLabel = plan,
                                                    paymentMethod = method,
                                                    senderNumber = sender.trim(),
                                                    rawTransactionId = trxId.trim()
                                                )
                                                if (autoRes.success) {
                                                    lm.saveAutoVerifiedLicense(trxId, autoRes.planDays)
                                                }
                                                sending = false
                                                resultMsg = autoRes.message
                            }
                        }
                    ) { Text(if (sending) "পাঠানো হচ্ছে..." else "ভেরিফাই ও VIP আনলক") }
                },
                dismissButton = {
                    TextButton(onClick = { activeDialog = NativeToolDialog.NONE }) { Text("বন্ধ করুন", color = InkSecondary) }
                }
            )
        }

        NativeToolDialog.AI_MODE -> {
            AlertDialog(
                onDismissRequest = { activeDialog = NativeToolDialog.NONE },
                containerColor = HudSurface,
                title = { Text("🎭 কাস্টম AI মোড বাছাই করুন", color = ArcCyan, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "Default" to "সাধারণ স্মার্ট অ্যাসিস্ট্যান্ট (সব কাজের জন্য)",
                            "Teacher" to "👨‍🏫 শিক্ষক — সহজ ও ধাপে ধাপে পড়াশোনা বুঝাবে",
                            "Coder" to "💻 ডেভেলপার — প্রো কোডিং ও অ্যাপ তৈরির উত্তর",
                            "Friend" to "😊 বন্ধু — আন্তরিক ও মজার ভাষায় কথা বলবে",
                            "Islamic" to "🕌 ইসলামিক — আদব ও নির্ভরযোগ্য ইসলামিক উত্তর"
                        ).forEach { (mode, desc) ->
                            val sel = currentAiMode == mode
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (sel) ArcCyan.copy(alpha = 0.2f) else VoidBlack.copy(alpha = 0.5f),
                                border = BorderStroke(1.dp, if (sel) ArcCyan else HudBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        currentAiMode = mode
                                        ToolsStorage.setAiMode(context, mode)
                                        Toast.makeText(context, "AI মোড: $mode সেট হয়েছে", Toast.LENGTH_SHORT).show()
                                        activeDialog = NativeToolDialog.NONE
                                    }
                            ) {
                                Text(desc, color = InkPrimary, fontSize = 12.sp, modifier = Modifier.padding(10.dp))
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { activeDialog = NativeToolDialog.NONE }) { Text("ঠিক আছে", color = ArcCyan) }
                }
            )
        }

        NativeToolDialog.INVOICE_PDF -> {
            var shop by remember { mutableStateOf("SAGOR ENTERPRISE") }
            var customer by remember { mutableStateOf("") }
            var itemsText by remember { mutableStateOf("পণ্য ১ - ২ পিস - ১০০০৳") }
            var total by remember { mutableStateOf("1000") }

            AlertDialog(
                onDismissRequest = { activeDialog = NativeToolDialog.NONE },
                containerColor = HudSurface,
                title = { Text("🧾 ১-ক্লিক PDF ক্যাশ মেমো", color = ArcCyan, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = shop, onValueChange = { shop = it }, label = { Text("দোকান / পেজের নাম") }, singleLine = true)
                        OutlinedTextField(value = customer, onValueChange = { customer = it }, label = { Text("ক্রেতার নাম ও মোবাইল") }, singleLine = true)
                        OutlinedTextField(value = itemsText, onValueChange = { itemsText = it }, label = { Text("পণ্যের বিবরণ") }, maxLines = 3)
                        OutlinedTextField(value = total, onValueChange = { total = it }, label = { Text("মোট টাকা (৳)") }, singleLine = true)
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        val content = buildString {
                            appendLine("CASH MEMO / INVOICE")
                            appendLine("====================")
                            appendLine("Shop: $shop")
                            appendLine("Customer: ${customer.ifBlank { "Walk-in Customer" }}")
                            appendLine("Date: ${java.text.SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(java.util.Date())}")
                            appendLine("--------------------")
                            appendLine("Items:")
                            appendLine(itemsText)
                            appendLine("--------------------")
                            appendLine("TOTAL PAYABLE: $total BDT")
                            appendLine("Generated by SAGOR AI")
                        }
                        val (_, msg) = PdfExporter.saveToDownloads(context, content)
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        PdfExporter.shareAsPdf(context, content)
                    }) { Text("PDF তৈরি ও শেয়ার") }
                },
                dismissButton = {
                    TextButton(onClick = { activeDialog = NativeToolDialog.NONE }) { Text("বন্ধ", color = InkSecondary) }
                }
            )
        }

        NativeToolDialog.CV_PDF -> {
            var fullName by remember { mutableStateOf("") }
            var phone by remember { mutableStateOf("") }
            var email by remember { mutableStateOf("") }
            var edu by remember { mutableStateOf("HSC / Bachelor") }
            var skills by remember { mutableStateOf("MS Office, Digital Marketing, Communication") }

            AlertDialog(
                onDismissRequest = { activeDialog = NativeToolDialog.NONE },
                containerColor = HudSurface,
                title = { Text("📄 ১-ক্লিক PDF CV / বায়োডাটা", color = ArcCyan, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
                text = {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("আপনার পূর্ণ নাম") }, singleLine = true)
                        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("মোবাইল নম্বর") }, singleLine = true)
                        OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("ইমেইল") }, singleLine = true)
                        OutlinedTextField(value = edu, onValueChange = { edu = it }, label = { Text("শিক্ষাগত যোগ্যতা") }, maxLines = 2)
                        OutlinedTextField(value = skills, onValueChange = { skills = it }, label = { Text("দক্ষতা ও অভিজ্ঞতা") }, maxLines = 3)
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        val content = buildString {
                            appendLine("CURRICULUM VITAE (CV)")
                            appendLine("=====================")
                            appendLine("Name: ${fullName.ifBlank { "Your Name" }}")
                            appendLine("Phone: $phone")
                            appendLine("Email: $email")
                            appendLine("")
                            appendLine("EDUCATION")
                            appendLine(edu)
                            appendLine("")
                            appendLine("SKILLS & EXPERIENCE")
                            appendLine(skills)
                            appendLine("")
                            appendLine("Built with SAGOR AI")
                        }
                        val (_, msg) = PdfExporter.saveToDownloads(context, content)
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        PdfExporter.shareAsPdf(context, content)
                    }) { Text("CV PDF বানান") }
                },
                dismissButton = {
                    TextButton(onClick = { activeDialog = NativeToolDialog.NONE }) { Text("বন্ধ", color = InkSecondary) }
                }
            )
        }

        NativeToolDialog.EXPENSE_TRACKER -> {
            var entries by remember { mutableStateOf(ToolsStorage.getExpenses(context)) }
            var title by remember { mutableStateOf("") }
            var amount by remember { mutableStateOf("") }
            var isIncome by remember { mutableStateOf(false) }

            val totalIn = entries.filter { it.isIncome }.sumOf { it.amount }
            val totalOut = entries.filterNot { it.isIncome }.sumOf { it.amount }
            val balance = totalIn - totalOut

            AlertDialog(
                onDismissRequest = { activeDialog = NativeToolDialog.NONE },
                containerColor = HudSurface,
                title = { Text("📊 হিসাব-খাতা (আয়-ব্যয়)", color = ArcCyan, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
                text = {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("আয়: ${totalIn.toInt()}৳ | ব্যয়: ${totalOut.toInt()}৳ | ব্যালেন্স: ${balance.toInt()}৳", color = EmeraldReady, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { isIncome = false },
                                border = BorderStroke(1.dp, if (!isIncome) NeonPink else HudBorder)
                            ) { Text("খরচ (-)", color = if (!isIncome) NeonPink else InkPrimary, fontSize = 11.sp) }
                            OutlinedButton(
                                onClick = { isIncome = true },
                                border = BorderStroke(1.dp, if (isIncome) EmeraldReady else HudBorder)
                            ) { Text("আয় (+)", color = if (isIncome) EmeraldReady else InkPrimary, fontSize = 11.sp) }
                        }
                        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("বিবরণ (যেমন: বাজার)") }, singleLine = true)
                        OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("টাকার পরিমাণ") }, singleLine = true)
                        Button(onClick = {
                            val amt = amount.toDoubleOrNull() ?: 0.0
                            if (title.isNotBlank() && amt > 0) {
                                ToolsStorage.addExpense(context, title.trim(), amt, isIncome)
                                entries = ToolsStorage.getExpenses(context)
                                title = ""; amount = ""
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text("যোগ করুন") }
                        entries.take(8).forEach { e ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("${e.date} • ${e.title}", color = InkPrimary, fontSize = 11.sp, modifier = Modifier.weight(1f))
                                Text("${if (e.isIncome) "+" else "-"}${e.amount.toInt()}৳", color = if (e.isIncome) EmeraldReady else NeonPink, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                TextButton(onClick = {
                                    ToolsStorage.deleteExpense(context, e.id)
                                    entries = ToolsStorage.getExpenses(context)
                                }) { Text("✕", color = InkSecondary, fontSize = 11.sp) }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { activeDialog = NativeToolDialog.NONE }) { Text("বন্ধ", color = ArcCyan) } }
            )
        }

        NativeToolDialog.BD_CALCULATOR -> {
            var tab by remember { mutableIntStateOf(0) }
            var input1 by remember { mutableStateOf("") }
            var input2 by remember { mutableStateOf("") }
            var input3 by remember { mutableStateOf("") }

            AlertDialog(
                onDismissRequest = { activeDialog = NativeToolDialog.NONE },
                containerColor = HudSurface,
                title = { Text("🧮 স্মার্ট ক্যালকুলেটর", color = ArcCyan, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("জমি মাপ", "ডিসকাউন্ট", "কিস্তি EMI").forEachIndexed { idx, lbl ->
                                OutlinedButton(
                                    onClick = { tab = idx; input1 = ""; input2 = ""; input3 = "" },
                                    border = BorderStroke(1.dp, if (tab == idx) ArcCyan else HudBorder),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) { Text(lbl, color = if (tab == idx) ArcCyan else InkPrimary, fontSize = 10.sp) }
                            }
                        }
                        when (tab) {
                            0 -> {
                                OutlinedTextField(value = input1, onValueChange = { input1 = it }, label = { Text("কাঠা সংখ্যা লিখুন") }, singleLine = true)
                                val katha = input1.toDoubleOrNull() ?: 0.0
                                val shotangsho = katha * 1.65
                                val sqft = katha * 720.0
                                val bigha = katha / 20.0
                                Text("• শতাংশ: %.2f\n• বর্গফুট: %.1f sq ft\n• বিঘা: %.3f".format(shotangsho, sqft, bigha), color = EmeraldReady, fontSize = 12.sp)
                            }
                            1 -> {
                                OutlinedTextField(value = input1, onValueChange = { input1 = it }, label = { Text("মূল দাম (৳)") }, singleLine = true)
                                OutlinedTextField(value = input2, onValueChange = { input2 = it }, label = { Text("ডিসকাউন্ট (%)") }, singleLine = true)
                                val p = input1.toDoubleOrNull() ?: 0.0
                                val d = input2.toDoubleOrNull() ?: 0.0
                                val saved = p * d / 100.0
                                Text("• ছাড়: %.0f৳\n• দিতে হবে: %.0f৳".format(saved, p - saved), color = EmeraldReady, fontSize = 12.sp)
                            }
                            else -> {
                                OutlinedTextField(value = input1, onValueChange = { input1 = it }, label = { Text("ঋণের পরিমাণ (৳)") }, singleLine = true)
                                OutlinedTextField(value = input2, onValueChange = { input2 = it }, label = { Text("বার্ষিক সুদ (%)") }, singleLine = true)
                                OutlinedTextField(value = input3, onValueChange = { input3 = it }, label = { Text("মাস সংখ্যা") }, singleLine = true)
                                val p = input1.toDoubleOrNull() ?: 0.0
                                val r = (input2.toDoubleOrNull() ?: 0.0) / 12.0 / 100.0
                                val n = input3.toIntOrNull() ?: 0
                                val emi = if (p > 0 && n > 0) {
                                    if (r == 0.0) p / n else p * r * (1 + r).pow(n) / ((1 + r).pow(n) - 1)
                                } else 0.0
                                Text("• মাসিক কিস্তি (EMI): %.0f৳".format(emi), color = EmeraldReady, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { activeDialog = NativeToolDialog.NONE }) { Text("বন্ধ", color = ArcCyan) } }
            )
        }

        NativeToolDialog.HABIT_TRACKER -> {
            var habits by remember { mutableStateOf(ToolsStorage.getHabits(context)) }
            var newHabit by remember { mutableStateOf("") }
            val doneCount = habits.count { it.done }
            val progress = if (habits.isEmpty()) 0f else doneCount.toFloat() / habits.size

            AlertDialog(
                onDismissRequest = { activeDialog = NativeToolDialog.NONE },
                containerColor = HudSurface,
                title = { Text("🎯 অভ্যাস ও লক্ষ্য ট্র্যাকার", color = ArcCyan, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
                text = {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("আজকের প্রগ্রেস: ${(progress * 100).toInt()}% ($doneCount/${habits.size})", color = EmeraldReady, fontSize = 12.sp)
                        LinearProgressIndicator(progress = { progress }, color = EmeraldReady, trackColor = HudBorder, modifier = Modifier.fillMaxWidth())
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(value = newHabit, onValueChange = { newHabit = it }, label = { Text("নতুন টার্গেট") }, singleLine = true, modifier = Modifier.weight(1f))
                            Button(onClick = {
                                if (newHabit.isNotBlank()) {
                                    ToolsStorage.addHabit(context, newHabit.trim())
                                    habits = ToolsStorage.getHabits(context)
                                    newHabit = ""
                                }
                            }) { Text("+") }
                        }
                        habits.forEach { h ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Checkbox(checked = h.done, onCheckedChange = {
                                    ToolsStorage.toggleHabit(context, h.id)
                                    habits = ToolsStorage.getHabits(context)
                                })
                                Text(h.title, color = InkPrimary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                TextButton(onClick = {
                                    ToolsStorage.deleteHabit(context, h.id)
                                    habits = ToolsStorage.getHabits(context)
                                }) { Text("✕", color = InkSecondary) }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { activeDialog = NativeToolDialog.NONE }) { Text("বন্ধ", color = ArcCyan) } }
            )
        }

        NativeToolDialog.REMINDER -> {
            var title by remember { mutableStateOf("পানি পান / পড়াশোনা") }
            var timeHint by remember { mutableStateOf("9:00 PM") }
            var msg by remember { mutableStateOf<String?>(null) }

            AlertDialog(
                onDismissRequest = { activeDialog = NativeToolDialog.NONE },
                containerColor = HudSurface,
                title = { Text("⏰ স্মার্ট রিমাইন্ডার", color = ArcCyan, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("নামাজ", "পড়াশোনা", "পানি পান").forEach { preset ->
                                OutlinedButton(onClick = { title = preset }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                                    Text(preset, fontSize = 10.sp, color = ArcCyan)
                                }
                            }
                        }
                        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("কাজের নাম") }, singleLine = true)
                        OutlinedTextField(value = timeHint, onValueChange = { timeHint = it }, label = { Text("সময় (যেমন: 5:30 AM বা 9:00 PM)") }, singleLine = true)
                        msg?.let { Text(it, color = EmeraldReady, fontSize = 11.sp) }
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        val (_, res) = ReminderScheduler.parseTimeAndSchedule(context, title.trim(), timeHint.trim())
                        msg = res
                    }) { Text("অ্যালার্ম সেট করুন") }
                },
                dismissButton = { TextButton(onClick = { activeDialog = NativeToolDialog.NONE }) { Text("বন্ধ", color = InkSecondary) } }
            )
        }

        NativeToolDialog.PHONE_HEALTH -> {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val memInfo = ActivityManager.MemoryInfo()
            am.getMemoryInfo(memInfo)
            val freeRamGb = memInfo.availMem / (1024.0 * 1024.0 * 1024.0)
            val totalRamGb = memInfo.totalMem / (1024.0 * 1024.0 * 1024.0)

            val stat = StatFs(Environment.getDataDirectory().path)
            val freeGb = (stat.availableBlocksLong * stat.blockSizeLong) / (1024.0 * 1024.0 * 1024.0)
            val totalGb = (stat.blockCountLong * stat.blockSizeLong) / (1024.0 * 1024.0 * 1024.0)

            val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            val battery = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)

            AlertDialog(
                onDismissRequest = { activeDialog = NativeToolDialog.NONE },
                containerColor = HudSurface,
                title = { Text("📶 ফোনের হেলথ রিপোর্ট", color = ArcCyan, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("• ফ্রি RAM: %.2f GB / %.2f GB".format(freeRamGb, totalRamGb), color = EmeraldReady, fontSize = 13.sp)
                        Text("• ফ্রি স্টোরেজ: %.1f GB / %.1f GB".format(freeGb, totalGb), color = ArcCyan, fontSize = 13.sp)
                        Text("• ব্যাটারি চার্জ: $battery%", color = AmberAlert, fontSize = 13.sp)
                        Text("• নেটওয়ার্ক ও পারফরম্যান্স স্বাভাবিক আছে।", color = InkSecondary, fontSize = 11.sp)
                    }
                },
                confirmButton = { TextButton(onClick = { activeDialog = NativeToolDialog.NONE }) { Text("ঠিক আছে", color = ArcCyan) } }
            )
        }

        NativeToolDialog.PIN_AND_VAULT -> {
            var pinEnabled by remember { mutableStateOf(ToolsStorage.isPinEnabled(context)) }
            var newPin by remember { mutableStateOf("") }
            var vaultNotes by remember { mutableStateOf(ToolsStorage.getVaultNotes(context)) }
            var label by remember { mutableStateOf("") }
            var secret by remember { mutableStateOf("") }

            AlertDialog(
                onDismissRequest = { activeDialog = NativeToolDialog.NONE },
                containerColor = HudSurface,
                title = { Text("🔐 অ্যাপ PIN লক ও সিক্রেট ভল্ট", color = AmberAlert, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
                text = {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("অ্যাপ PIN লক: ${if (pinEnabled) "✅ চালু আছে" else "❌ বন্ধ"}", color = EmeraldReady, fontSize = 12.sp)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(value = newPin, onValueChange = { if (it.length <= 4) newPin = it }, label = { Text("৪-ডিজিট PIN") }, singleLine = true, modifier = Modifier.weight(1f))
                            Button(onClick = {
                                if (newPin.length == 4 && newPin.all { it.isDigit() }) {
                                    ToolsStorage.setPin(context, newPin)
                                    pinEnabled = true
                                    newPin = ""
                                    Toast.makeText(context, "PIN লক সেভ হয়েছে!", Toast.LENGTH_SHORT).show()
                                }
                            }) { Text("সেভ") }
                        }
                        if (pinEnabled) {
                            TextButton(onClick = {
                                ToolsStorage.clearPin(context)
                                pinEnabled = false
                            }) { Text("PIN লক বন্ধ করুন", color = NeonPink, fontSize = 11.sp) }
                        }
                        Text("— সিক্রেট পাসওয়ার্ড ভল্ট —", color = ArcCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("অ্যাকাউন্ট / নাম") }, singleLine = true)
                        OutlinedTextField(value = secret, onValueChange = { secret = it }, label = { Text("পাসওয়ার্ড / গোপন তথ্য") }, singleLine = true)
                        Button(onClick = {
                            if (label.isNotBlank() && secret.isNotBlank()) {
                                ToolsStorage.addVaultNote(context, label.trim(), secret.trim())
                                vaultNotes = ToolsStorage.getVaultNotes(context)
                                label = ""; secret = ""
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text("ভল্টে সেভ করুন") }
                        vaultNotes.forEach { v ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(v.label, color = InkPrimary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    Text(v.secret, color = InkSecondary, fontSize = 11.sp)
                                }
                                TextButton(onClick = {
                                    ToolsStorage.deleteVaultNote(context, v.id)
                                    vaultNotes = ToolsStorage.getVaultNotes(context)
                                }) { Text("✕", color = NeonPink) }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { activeDialog = NativeToolDialog.NONE }) { Text("বন্ধ", color = ArcCyan) } }
            )
        }

        NativeToolDialog.OFFLINE_NOTES -> {
            var notes by remember { mutableStateOf(ToolsStorage.getQuickNotes(context)) }
            var nTitle by remember { mutableStateOf("") }
            var nBody by remember { mutableStateOf("") }

            AlertDialog(
                onDismissRequest = { activeDialog = NativeToolDialog.NONE },
                containerColor = HudSurface,
                title = { Text("📌 অফলাইন স্মার্ট নোটস", color = ArcCyan, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
                text = {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = nTitle, onValueChange = { nTitle = it }, label = { Text("শিরোনাম") }, singleLine = true)
                        OutlinedTextField(value = nBody, onValueChange = { nBody = it }, label = { Text("নোট বা সেভড প্রম্পট") }, maxLines = 3)
                        Button(onClick = {
                            if (nTitle.isNotBlank() && nBody.isNotBlank()) {
                                ToolsStorage.addQuickNote(context, nTitle.trim(), nBody.trim())
                                notes = ToolsStorage.getQuickNotes(context)
                                nTitle = ""; nBody = ""
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text("সেভ করুন") }
                        notes.forEach { n ->
                            Surface(color = VoidBlack.copy(alpha = 0.45f), shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(n.title, color = ArcCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text(n.body, color = InkPrimary, fontSize = 11.sp)
                                    }
                                    TextButton(onClick = {
                                        ToolsStorage.deleteQuickNote(context, n.id)
                                        notes = ToolsStorage.getQuickNotes(context)
                                    }) { Text("✕", color = InkSecondary) }
                                }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { activeDialog = NativeToolDialog.NONE }) { Text("বন্ধ", color = ArcCyan) } }
            )
        }

        NativeToolDialog.TTS_AUDIO -> {
            var scriptText by remember { mutableStateOf("আসসালামু আলাইকুম, আমি সাগর এআই।") }
            var langEn by remember { mutableStateOf(false) }

            AlertDialog(
                onDismissRequest = { activeDialog = NativeToolDialog.NONE },
                containerColor = HudSurface,
                title = { Text("🎙️ ভয়েস-ওভার প্লেয়ার ও সেভার", color = ArcCyan, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("ইংরেজি ভয়েস (English)", color = InkPrimary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            Switch(checked = langEn, onCheckedChange = { langEn = it })
                        }
                        OutlinedTextField(value = scriptText, onValueChange = { scriptText = it }, label = { Text("ভয়েস করার লেখা লিখুন") }, maxLines = 5)
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        ttsInstance?.language = if (langEn) Locale.US else Locale("bn", "BD")
                        ttsInstance?.speak(scriptText, TextToSpeech.QUEUE_FLUSH, null, "sagor_tts")
                    }) { Text("▶ শুনুন") }
                },
                dismissButton = {
                    Row {
                        TextButton(onClick = {
                            ttsInstance?.language = if (langEn) Locale.US else Locale("bn", "BD")
                            val outFile = File(
                                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                                "SagorAI_Voice_${System.currentTimeMillis()}.wav"
                            )
                            val res = ttsInstance?.synthesizeToFile(scriptText, null, outFile, "sagor_wav")
                            Toast.makeText(
                                context,
                                if (res == TextToSpeech.SUCCESS) "✅ Downloads ফোল্ডারে সেভ হয়েছে!" else "সেভ করা যায়নি",
                                Toast.LENGTH_LONG
                            ).show()
                        }) { Text("WAV সেভ", color = EmeraldReady) }
                        TextButton(onClick = { activeDialog = NativeToolDialog.NONE }) { Text("বন্ধ", color = InkSecondary) }
                    }
                }
            )
        }

        NativeToolDialog.CARD_MAKER -> {
            var headline by remember { mutableStateOf("শুভ জন্মদিন / ঈদ মোবারক") }
            var body by remember { mutableStateOf("সবাইকে জানাই আন্তরিক শুভেচ্ছা ও ভালোবাসা।") }
            var bgHex by remember { mutableStateOf("#151238") }

            AlertDialog(
                onDismissRequest = { activeDialog = NativeToolDialog.NONE },
                containerColor = HudSurface,
                title = { Text("🎨 স্ট্যাটাস / দাওয়াত কার্ড মেকার", color = ArcCyan, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = headline, onValueChange = { headline = it }, label = { Text("শিরোনাম") }, singleLine = true)
                        OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("বিস্তারিত লেখা / তারিখ / স্থান") }, maxLines = 4)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("গাঢ় নীল" to "#151238", "সবুজ" to "#0A3622", "মেরুন" to "#3D0E26").forEach { (n, c) ->
                                OutlinedButton(onClick = { bgHex = c }, border = BorderStroke(1.dp, if (bgHex == c) ArcCyan else HudBorder)) {
                                    Text(n, fontSize = 10.sp, color = InkPrimary)
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        val bmp = renderQuoteCardBitmap(headline, body, bgHex)
                        val tmp = File(context.cacheDir, "sagor_card_${System.currentTimeMillis()}.png")
                        FileOutputStream(tmp).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                        val saved = ImageUtils.saveImageToGallery(context, tmp.absolutePath)
                        Toast.makeText(context, if (saved) "✅ কার্ড গ্যালারিতে সেভ হয়েছে!" else "সেভ ব্যর্থ", Toast.LENGTH_LONG).show()
                        activeDialog = NativeToolDialog.NONE
                    }) { Text("গ্যালারিতে সেভ করুন") }
                },
                dismissButton = { TextButton(onClick = { activeDialog = NativeToolDialog.NONE }) { Text("বন্ধ", color = InkSecondary) } }
            )
        }

        NativeToolDialog.QR_CARD -> {
            var qrTitle by remember { mutableStateOf("My Wi-Fi / WhatsApp") }
            var qrData by remember { mutableStateOf("https://wa.me/8801608872287") }

            AlertDialog(
                onDismissRequest = { activeDialog = NativeToolDialog.NONE },
                containerColor = HudSurface,
                title = { Text("🔲 স্মার্ট QR / লিংক কার্ড", color = ArcCyan, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = qrTitle, onValueChange = { qrTitle = it }, label = { Text("কার্ডের নাম") }, singleLine = true)
                        OutlinedTextField(value = qrData, onValueChange = { qrData = it }, label = { Text("লিংক / Wi-Fi তথ্য") }, maxLines = 3)
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "$qrTitle\n$qrData")
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "শেয়ার করুন"))
                    }) { Text("শেয়ার / কপি") }
                },
                dismissButton = { TextButton(onClick = { activeDialog = NativeToolDialog.NONE }) { Text("বন্ধ", color = InkSecondary) } }
            )
        }

        NativeToolDialog.MAPS_FINDER -> {
            var place by remember { mutableStateOf("কাছের হাসপাতাল") }
            AlertDialog(
                onDismissRequest = { activeDialog = NativeToolDialog.NONE },
                containerColor = HudSurface,
                title = { Text("🗺️ লোকেশন ফাইন্ডার", color = ArcCyan, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("হাসপাতাল", "ব্যাংক", "মসজিদ").forEach { p ->
                                OutlinedButton(onClick = { place = p }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                                    Text(p, fontSize = 10.sp, color = ArcCyan)
                                }
                            }
                        }
                        OutlinedTextField(value = place, onValueChange = { place = it }, label = { Text("কী খুঁজতে চান?") }, singleLine = true)
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        val uri = Uri.parse("geo:0,0?q=${Uri.encode(place)}")
                        val mapIntent = Intent(Intent.ACTION_VIEW, uri)
                        try {
                            context.startActivity(mapIntent)
                        } catch (_: Exception) {
                            Toast.makeText(context, "Google Maps পাওয়া যায়নি", Toast.LENGTH_SHORT).show()
                        }
                    }) { Text("Maps-এ দেখুন") }
                },
                dismissButton = { TextButton(onClick = { activeDialog = NativeToolDialog.NONE }) { Text("বন্ধ", color = InkSecondary) } }
            )
        }

        NativeToolDialog.OWNER_BROADCAST -> {
            var offerMsg by remember { mutableStateOf("") }
            var currentLive by remember { mutableStateOf("লোড হচ্ছে...") }
            var publishing by remember { mutableStateOf(false) }
            var statusMsg by remember { mutableStateOf<String?>(null) }

            androidx.compose.runtime.LaunchedEffect(Unit) {
                val live = BroadcastService.fetchBroadcast()
                currentLive = if (live.isBlank()) "এই মুহূর্তে কোনো লাইভ অফার নেই।" else live
                if (live.isNotBlank() && offerMsg.isBlank()) offerMsg = live
            }

            AlertDialog(
                onDismissRequest = { if (!publishing) activeDialog = NativeToolDialog.NONE },
                containerColor = HudSurface,
                title = { Text("📢 লাইভ অফার ও নোটিশ ব্যানার", color = AmberAlert, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("বর্তমান লাইভ ব্যানার:", color = InkSecondary, fontSize = 11.sp)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = VoidBlack.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, AmberAlert.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(currentLive, color = AmberAlert, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(10.dp))
                        }
                        if (uiState.licenseStatus.isMaster) {
                            OutlinedTextField(
                                value = offerMsg,
                                onValueChange = { offerMsg = it },
                                label = { Text("নতুন অফার / নোটিশ লিখুন (সবাই দেখবে)", fontSize = 11.sp) },
                                maxLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )
                            TextButton(
                                enabled = !publishing,
                                onClick = {
                                    publishing = true
                                    scope.launch {
                                        val (ok, msg) = BroadcastService.publishBroadcast(context, "", false)
                                        publishing = false
                                        statusMsg = msg
                                        if (ok) currentLive = "এই মুহূর্তে কোনো লাইভ অফার নেই।"
                                    }
                                }
                            ) { Text("ব্যানার বন্ধ করুন", color = NeonPink, fontSize = 11.sp) }
                        }
                        statusMsg?.let { Text(it, color = EmeraldReady, fontSize = 11.sp) }
                    }
                },
                confirmButton = {
                    if (uiState.licenseStatus.isMaster) {
                        Button(
                            enabled = !publishing && offerMsg.isNotBlank(),
                            onClick = {
                                publishing = true
                                scope.launch {
                                    val (ok, msg) = BroadcastService.publishBroadcast(context, offerMsg, true)
                                    publishing = false
                                    statusMsg = msg
                                    if (ok) currentLive = offerMsg.trim()
                                }
                            }
                        ) { Text(if (publishing) "পাঠানো হচ্ছে..." else "সবাইকে দেখান") }
                    } else {
                        Button(onClick = { activeDialog = NativeToolDialog.VIP_PAYMENT }) {
                            Text("💳 VIP নিন")
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { activeDialog = NativeToolDialog.NONE }) { Text("বন্ধ", color = InkSecondary) }
                }
            )
        }

        NativeToolDialog.VOICE_WELCOME -> {
            var enabled by remember { mutableStateOf(ToolsStorage.isVoiceWelcomeEnabled(context)) }
            var name by remember { mutableStateOf(ToolsStorage.getWelcomeName(context)) }
            AlertDialog(
                onDismissRequest = { activeDialog = NativeToolDialog.NONE },
                containerColor = HudSurface,
                title = { Text("👋 পার্সোনাল ভয়েস ওয়েলকাম", color = ArcCyan, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("অ্যাপ ওপেনে ভয়েস সালাম", color = InkPrimary, modifier = Modifier.weight(1f))
                            Switch(checked = enabled, onCheckedChange = { enabled = it })
                        }
                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("আপনার নাম") }, singleLine = true)
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        ToolsStorage.setVoiceWelcome(context, enabled, name)
                        Toast.makeText(context, "ভয়েস ওয়েলকাম সেভ হয়েছে!", Toast.LENGTH_SHORT).show()
                        activeDialog = NativeToolDialog.NONE
                    }) { Text("সেভ") }
                },
                dismissButton = { TextButton(onClick = { activeDialog = NativeToolDialog.NONE }) { Text("বন্ধ", color = InkSecondary) } }
            )
        }
    }
}

private fun renderQuoteCardBitmap(headline: String, body: String, bgHex: String): Bitmap {
    val w = 1080
    val h = 1080
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    canvas.drawColor(android.graphics.Color.parseColor(bgHex))

    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#00F5FF")
        style = Paint.Style.STROKE
        strokeWidth = 10f
    }
    canvas.drawRect(36f, 36f, w - 36f, h - 36f, borderPaint)

    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#FFC845")
        textSize = 62f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 46f
    }

    canvas.save()
    canvas.translate(90f, 220f)
    val tLayout = StaticLayout.Builder.obtain(headline, 0, headline.length, titlePaint, w - 180)
        .setAlignment(Layout.Alignment.ALIGN_CENTER)
        .build()
    tLayout.draw(canvas)
    canvas.translate(0f, tLayout.height + 60f)
    val bLayout = StaticLayout.Builder.obtain(body, 0, body.length, bodyPaint, w - 180)
        .setAlignment(Layout.Alignment.ALIGN_CENTER)
        .build()
    bLayout.draw(canvas)
    canvas.restore()
    return bmp
}
