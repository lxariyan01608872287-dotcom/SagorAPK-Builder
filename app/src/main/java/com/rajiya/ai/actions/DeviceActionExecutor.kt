package com.rajiya.ai.actions

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.app.ActivityManager
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.net.Uri
import android.os.SystemClock
import android.view.KeyEvent
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings
import com.rajiya.ai.accessibility.RajiyaAccessibilityService
import com.rajiya.ai.data.AppBuilderRepository
import com.rajiya.ai.data.ContactsHelper
import com.rajiya.ai.data.PersonalMemoryRepository
import com.rajiya.ai.notifications.RajiyaNotificationListenerService
import com.rajiya.ai.notifications.ReminderScheduler
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

data class ActionOutcome(
    val success: Boolean,
    val summary: String,
    val payload: JSONObject,
    val updatedMemory: Boolean = false
)

class DeviceActionExecutor(
    private val context: Context,
    private val memoryRepo: PersonalMemoryRepository
) {

    fun execute(name: String, args: JSONObject): ActionOutcome {
        return try {
            when (name) {
                "toggle_flashlight" -> toggleFlashlight(args.optBoolean("enabled", true))
                "open_wifi_panel" -> openWifiPanel()
                "set_alarm" -> setAlarm(
                    hour = args.optInt("hour", 7),
                    minute = args.optInt("minute", 0),
                    label = args.optString("label", "SAGOR Alarm")
                )
                "set_timer" -> setTimer(
                    seconds = args.optInt("seconds", 60),
                    label = args.optString("label", "SAGOR Timer")
                )
                "dial_phone" -> dialPhone(
                    phoneNumber = args.optString("phone_number", ""),
                    contactName = args.optString("contact_name", ""),
                    directCall = args.optBoolean("direct_call", true)
                )
                "open_sms" -> openSms(
                    phoneNumber = args.optString("phone_number", ""),
                    message = args.optString("message", "")
                )
                "open_whatsapp" -> openWhatsApp(
                    phoneNumber = args.optString("phone_number", ""),
                    contactName = args.optString("contact_name", ""),
                    message = args.optString("message", "")
                )
                "read_notifications" -> readNotifications(args.optString("app_name", ""))
                "reply_notification" -> replyNotification(
                    sender = args.optString("sender", ""),
                    message = args.optString("message", "")
                )
                "set_smart_reminder" -> setSmartReminder(
                    title = args.optString("title", ""),
                    hour = if (args.has("hour")) args.optInt("hour") else null,
                    minute = if (args.has("minute")) args.optInt("minute") else null,
                    delayMinutes = if (args.has("delay_minutes")) args.optInt("delay_minutes") else null
                )
                "get_device_status" -> getDeviceStatus()
                "build_app_or_platform" -> buildAppOrPlatform(
                    args.optString("title", "SAGOR App"),
                    args.optString("category", "Web Platform"),
                    args.optString("html_code", "")
                )
                "adjust_device_control" -> adjustDeviceControl(args.optString("action", ""))
                "open_app" -> openApp(args.optString("app_name", ""))
                "play_youtube_song" -> playYouTubeSong(args.optString("query", ""))
                "send_app_message" -> sendAppMessage(
                    appName = args.optString("app_name", ""),
                    recipientName = args.optString("recipient_name", ""),
                    recipientAlt = args.optString("recipient_alt", ""),
                    message = args.optString("message", ""),
                    autoSend = args.optBoolean("auto_send", true)
                )
                "go_home" -> goHome()
                "go_back" -> goBack()
                "open_recent_apps" -> openRecentApps()
                "lock_phone" -> lockPhone()
                "open_lock_settings" -> openLockSettings()
                "next_video" -> nextVideo(args.optString("mode", "auto"))
                "previous_video" -> previousVideo(args.optString("mode", "auto"))
                "pause_or_play_video" -> pauseOrPlayVideo()
                "scroll_screen" -> scrollScreen(args.optString("direction", "down"))
                "look_at_screen" -> lookAtScreen()
                "type_text" -> typeTextInApp(
                    text = args.optString("text", ""),
                    fieldHint = args.optString("field_hint", ""),
                    submit = args.optBoolean("submit", false)
                )
                "tap_on_screen" -> tapOnScreen(args.optString("target", ""))
                "run_termux_command" -> runTermuxCommand(
                    command = args.optString("command", ""),
                    workdir = args.optString("workdir", "/data/data/com.termux/files/home"),
                    background = args.optBoolean("background", true)
                )
                "save_personal_memory" -> savePersonalMemory(
                    category = args.optString("category", "Note"),
                    content = args.optString("content", "")
                )
                "add_routine_task" -> addRoutineTask(
                    title = args.optString("title", ""),
                    timeHint = args.optString("time_hint", "")
                )
                "complete_routine_task" -> completeRoutineTask(
                    title = args.optString("title", "")
                )
                else -> ActionOutcome(
                    success = false,
                    summary = "Unknown command: $name",
                    payload = JSONObject().put("ok", false).put("error", "Unknown function $name")
                )
            }
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: "Failed to execute $name"
            ActionOutcome(
                success = false,
                summary = msg,
                payload = JSONObject().put("ok", false).put("error", msg)
            )
        }
    }

    private fun typeTextInApp(text: String, fieldHint: String, submit: Boolean): ActionOutcome {
        val service = RajiyaAccessibilityService.instance
            ?: return ActionOutcome(
                success = false,
                summary = "Enable 'SAGOR AI Navigation' in Accessibility Settings to type in apps",
                payload = JSONObject()
                    .put("ok", false)
                    .put("error", "Accessibility service 'SAGOR AI Navigation' is not enabled.")
            )
        val (ok, detail) = service.typeTextInCurrentApp(text = text, fieldHint = fieldHint, submit = submit)
        return ActionOutcome(
            success = ok,
            summary = detail,
            payload = JSONObject()
                .put("ok", ok)
                .put("active_app", service.getActivePackageName().orEmpty())
                .put("detail", detail)
        )
    }

    private fun tapOnScreen(target: String): ActionOutcome {
        val service = RajiyaAccessibilityService.instance
            ?: return ActionOutcome(
                success = false,
                summary = "Enable 'SAGOR AI Navigation' in Accessibility Settings to tap on screen",
                payload = JSONObject()
                    .put("ok", false)
                    .put("error", "Accessibility service 'SAGOR AI Navigation' is not enabled.")
            )
        val ok = service.tapTextOrButton(target)
        return ActionOutcome(
            success = ok,
            summary = if (ok) "Tapped '$target'" else "Could not find '$target' on screen",
            payload = JSONObject()
                .put("ok", ok)
                .put("target", target)
        )
    }

    private fun readNotifications(appName: String): ActionOutcome {
        if (!RajiyaNotificationListenerService.isEnabled(context)) {
            return ActionOutcome(
                false,
                "Enable Notification Access in Settings to read notifications",
                JSONObject().put("ok", false).put("error", "Notification access is not enabled. Ask user to turn on 'SAGOR AI Notifications' in Settings.")
            )
        }
        val items = RajiyaNotificationListenerService.getRecent(appName, limit = 6)
        if (items.isEmpty()) {
            return ActionOutcome(
                true,
                "No recent notifications",
                JSONObject().put("ok", true).put("count", 0).put("notifications", JSONArray())
            )
        }
        val arr = JSONArray()
        items.forEach { n ->
            arr.put(
                JSONObject()
                    .put("app", n.appName)
                    .put("sender", n.sender)
                    .put("message", n.message)
                    .put("can_reply", n.replyAction != null)
            )
        }
        return ActionOutcome(
            true,
            "Read ${items.size} recent notifications",
            JSONObject().put("ok", true).put("count", items.size).put("notifications", arr)
        )
    }

    private fun replyNotification(sender: String, message: String): ActionOutcome {
        if (!RajiyaNotificationListenerService.isEnabled(context)) {
            return ActionOutcome(
                false,
                "Enable Notification Access in Settings to reply",
                JSONObject().put("ok", false).put("error", "Notification access is not enabled.")
            )
        }
        val (ok, detail) = RajiyaNotificationListenerService.replyToSender(context, sender, message)
        return ActionOutcome(
            success = ok,
            summary = detail,
            payload = JSONObject().put("ok", ok).put("detail", detail)
        )
    }

    private fun buildAppOrPlatform(title: String, category: String, htmlCode: String): ActionOutcome {
        if (htmlCode.isBlank()) {
            return ActionOutcome(
                false,
                "HTML code is empty for $title.",
                JSONObject().put("ok", false).put("error", "HTML code is empty for $title.")
            )
        }
        val saved = AppBuilderRepository(context).saveApp(title, category, htmlCode)
        return ActionOutcome(
            success = true,
            summary = "🚀 App Built: ${saved.title}",
            payload = JSONObject()
                .put("ok", true)
                .put("appId", saved.id)
                .put("appTitle", saved.title)
                .put("appPath", saved.filePath)
                .put("category", saved.category)
        )
    }

    private fun getDeviceStatus(): ActionOutcome {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val batteryPct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        val isCharging = bm?.isCharging ?: false

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val availRamGb = String.format("%.1f", memInfo.availMem / (1024.0 * 1024.0 * 1024.0))
        val totalRamGb = String.format("%.1f", memInfo.totalMem / (1024.0 * 1024.0 * 1024.0))

        val stat = StatFs(Environment.getDataDirectory().path)
        val availStorageGb = String.format("%.1f", stat.availableBytes / (1024.0 * 1024.0 * 1024.0))
        val totalStorageGb = String.format("%.1f", stat.totalBytes / (1024.0 * 1024.0 * 1024.0))

        val summary = "Battery: $batteryPct%${if (isCharging) " (Charging)" else ""} | RAM free: $availRamGb/$totalRamGb GB | Storage free: $availStorageGb/$totalStorageGb GB"
        return ActionOutcome(
            true,
            summary,
            JSONObject()
                .put("ok", true)
                .put("battery_percent", batteryPct)
                .put("is_charging", isCharging)
                .put("ram_free_gb", availRamGb)
                .put("ram_total_gb", totalRamGb)
                .put("storage_free_gb", availStorageGb)
                .put("storage_total_gb", totalStorageGb)
        )
    }

    private fun adjustDeviceControl(action: String): ActionOutcome {
        val act = action.trim().lowercase()
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        return when (act) {
            "volume_up" -> {
                audio?.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                ActionOutcome(true, "Increased media volume", JSONObject().put("ok", true).put("action", act))
            }
            "volume_down" -> {
                audio?.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                ActionOutcome(true, "Decreased media volume", JSONObject().put("ok", true).put("action", act))
            }
            "mute" -> {
                audio?.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
                ActionOutcome(true, "Muted media audio", JSONObject().put("ok", true).put("action", act))
            }
            "unmute" -> {
                audio?.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, AudioManager.FLAG_SHOW_UI)
                ActionOutcome(true, "Unmuted media audio", JSONObject().put("ok", true).put("action", act))
            }
            "bluetooth_settings" -> {
                context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                ActionOutcome(true, "Opened Bluetooth settings", JSONObject().put("ok", true).put("action", act))
            }
            "brightness_settings", "display_settings" -> {
                context.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                ActionOutcome(true, "Opened Display & Brightness settings", JSONObject().put("ok", true).put("action", act))
            }
            "wifi_panel" -> openWifiPanel()
            else -> ActionOutcome(false, "Unknown control action: $action", JSONObject().put("ok", false).put("error", "Unknown control action"))
        }
    }

    private fun setSmartReminder(title: String, hour: Int?, minute: Int?, delayMinutes: Int?): ActionOutcome {
        val (ok, detail) = ReminderScheduler.schedule(context, title, hour, minute, delayMinutes)
        return ActionOutcome(
            success = ok,
            summary = detail,
            payload = JSONObject().put("ok", ok).put("detail", detail)
        )
    }

    private fun lookAtScreen(): ActionOutcome {
        if (!RajiyaAccessibilityService.isScreenVisionEnabled) {
            return ActionOutcome(
                success = false,
                summary = "Screen Vision is OFF. Tap '👁 Screen OFF' to turn it ON.",
                payload = JSONObject()
                    .put("ok", false)
                    .put("error", "Screen Vision is currently OFF.")
            )
        }
        val service = RajiyaAccessibilityService.instance
            ?: return ActionOutcome(
                success = false,
                summary = "Enable 'SAGOR AI Navigation' in Accessibility Settings to see the screen",
                payload = JSONObject()
                    .put("ok", false)
                    .put("error", "Accessibility service 'SAGOR AI Navigation' is not enabled.")
            )
        val pkg = service.getActivePackageName().orEmpty()
        val visibleText = service.readVisibleScreenText()
        return ActionOutcome(
            success = true,
            summary = "Reading phone screen",
            payload = JSONObject()
                .put("ok", true)
                .put("active_app", pkg)
                .put("visible_text", visibleText)
        )
    }

    private fun savePersonalMemory(category: String, content: String): ActionOutcome {
        val clean = content.trim()
        if (clean.isEmpty()) {
            return ActionOutcome(
                false,
                "Empty memory content",
                JSONObject().put("ok", false).put("error", "Memory content is empty.")
            )
        }
        memoryRepo.addMemory(category.ifBlank { "Note" }, clean)
        return ActionOutcome(
            success = true,
            summary = "Saved to Memory: $clean",
            payload = JSONObject().put("ok", true).put("saved", clean).put("category", category),
            updatedMemory = true
        )
    }

    private fun addRoutineTask(title: String, timeHint: String): ActionOutcome {
        val clean = title.trim()
        if (clean.isEmpty()) {
            return ActionOutcome(
                false,
                "Empty routine task",
                JSONObject().put("ok", false).put("error", "Routine title is empty.")
            )
        }
        memoryRepo.addRoutine(clean, timeHint)
        val label = if (timeHint.isNotBlank()) "$clean ($timeHint)" else clean
        return ActionOutcome(
            success = true,
            summary = "Added Routine: $label",
            payload = JSONObject().put("ok", true).put("title", clean).put("time_hint", timeHint),
            updatedMemory = true
        )
    }

    private fun completeRoutineTask(title: String): ActionOutcome {
        val clean = title.trim()
        if (clean.isEmpty()) {
            return ActionOutcome(
                false,
                "Task title missing",
                JSONObject().put("ok", false).put("error", "Task title is required.")
            )
        }
        val (_, matched) = memoryRepo.completeRoutineByTitle(clean)
        return if (matched) {
            ActionOutcome(
                success = true,
                summary = "Marked Done: $clean",
                payload = JSONObject().put("ok", true).put("completed", clean),
                updatedMemory = true
            )
        } else {
            ActionOutcome(
                success = false,
                summary = "Routine task '$clean' not found",
                payload = JSONObject().put("ok", false).put("error", "No matching routine task found.")
            )
        }
    }

    private fun toggleFlashlight(enabled: Boolean): ActionOutcome {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val cameraId = cm.cameraIdList.firstOrNull { id ->
            val chars = cm.getCameraCharacteristics(id)
            chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return ActionOutcome(
            false,
            "No flashlight hardware found",
            JSONObject().put("ok", false).put("error", "No flashlight available on this device.")
        )

        cm.setTorchMode(cameraId, enabled)
        val stateText = if (enabled) "ON" else "OFF"
        return ActionOutcome(
            true,
            "Flashlight turned $stateText",
            JSONObject().put("ok", true).put("flashlight", stateText)
        )
    }

    private fun openWifiPanel(): ActionOutcome {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_WIFI)
        } else {
            Intent(Settings.ACTION_WIFI_SETTINGS)
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        context.startActivity(intent)
        return ActionOutcome(
            true,
            "Opened Wi-Fi control panel",
            JSONObject().put("ok", true).put("message", "Wi-Fi panel opened so user can toggle Wi-Fi.")
        )
    }

    private fun setAlarm(hour: Int, minute: Int, label: String): ActionOutcome {
        val h = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, h)
            putExtra(AlarmClock.EXTRA_MINUTES, m)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "SAGOR Alarm" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        val formatted = String.format("%02d:%02d", h, m)
        return ActionOutcome(
            true,
            "Alarm set for $formatted",
            JSONObject().put("ok", true).put("time", formatted).put("label", label)
        )
    }

    private fun setTimer(seconds: Int, label: String): ActionOutcome {
        val sec = seconds.coerceAtLeast(1)
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, sec)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "SAGOR Timer" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return ActionOutcome(
            true,
            "Timer set for ${sec}s",
            JSONObject().put("ok", true).put("seconds", sec).put("label", label)
        )
    }

    private fun dialPhone(phoneNumber: String, contactName: String = "", directCall: Boolean = true): ActionOutcome {
        var cleaned = phoneNumber.trim()
        var resolvedName = contactName.trim()

        if (cleaned.isEmpty() || !cleaned.any { it.isDigit() }) {
            val query = resolvedName.ifBlank { cleaned }
            if (query.isEmpty()) {
                return ActionOutcome(
                    false,
                    "Phone number or contact name missing",
                    JSONObject().put("ok", false).put("error", "Phone number or contact name is required.")
                )
            }
            if (!ContactsHelper.hasContactsPermission(context)) {
                return ActionOutcome(
                    false,
                    "Contacts permission needed to find '$query'",
                    JSONObject().put("ok", false).put("error", "Please grant Contacts permission in App Settings to call by contact name.")
                )
            }
            val match = ContactsHelper.findBestContact(context, query)
                ?: return ActionOutcome(
                    false,
                    "No contact found for '$query'",
                    JSONObject().put("ok", false).put("error", "Could not find any contact named '$query'.")
                )
            cleaned = match.phoneNumber
            resolvedName = match.name
        }

        val useDirectCall = directCall && ContactsHelper.hasCallPermission(context)
        val action = if (useDirectCall) Intent.ACTION_CALL else Intent.ACTION_DIAL
        val intent = Intent(action, Uri.parse("tel:${Uri.encode(cleaned)}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        val label = if (resolvedName.isNotEmpty()) "$resolvedName ($cleaned)" else cleaned
        return ActionOutcome(
            true,
            if (useDirectCall) "Calling $label" else "Opened dialer for $label",
            JSONObject().put("ok", true).put("phone_number", cleaned).put("contact_name", resolvedName)
        )
    }

    private fun openSms(phoneNumber: String, message: String): ActionOutcome {
        val cleaned = phoneNumber.trim()
        val uri = if (cleaned.isNotEmpty()) Uri.parse("smsto:$cleaned") else Uri.parse("smsto:")
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            if (message.isNotBlank()) {
                putExtra("sms_body", message)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return ActionOutcome(
            true,
            "Opened SMS composer",
            JSONObject().put("ok", true).put("phone_number", cleaned).put("message", message)
        )
    }

    private fun openWhatsApp(phoneNumber: String, contactName: String = "", message: String): ActionOutcome {
        var rawNumber = phoneNumber.trim()
        if (rawNumber.replace(Regex("[^0-9+]"), "").isBlank() && contactName.isNotBlank()) {
            val match = ContactsHelper.findBestContact(context, contactName)
            if (match != null) {
                rawNumber = match.phoneNumber
            }
        }
        val digits = rawNumber.replace(Regex("[^0-9+]"), "")
        if (digits.isNotBlank()) {
            val normalized = if (digits.startsWith("01") && digits.length == 11) {
                "88$digits"
            } else {
                digits.removePrefix("+")
            }
            val encodedMsg = URLEncoder.encode(message, "UTF-8")
            val url = if (message.isNotBlank()) {
                "https://wa.me/$normalized?text=$encodedMsg"
            } else {
                "https://wa.me/$normalized"
            }
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return ActionOutcome(
                true,
                "Opened WhatsApp chat ($digits)",
                JSONObject().put("ok", true).put("phone_number", digits)
            )
        }

        val pm = context.packageManager
        val launch = pm.getLaunchIntentForPackage("com.whatsapp")
            ?: pm.getLaunchIntentForPackage("com.whatsapp.w4b")
        return if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launch)
            ActionOutcome(
                true,
                "Opened WhatsApp",
                JSONObject().put("ok", true).put("app", "WhatsApp")
            )
        } else {
            ActionOutcome(
                false,
                "WhatsApp is not installed",
                JSONObject().put("ok", false).put("error", "WhatsApp is not installed on this device.")
            )
        }
    }

    private fun normalizeAppQuery(raw: String): String {
        val q = raw.trim().lowercase()
        return when {
            q.contains("ইমু") || q == "imo" -> "imo"
            q.contains("হোয়াটসঅ্যাপ") || q.contains("হোয়াটসঅ্যাপ") -> "whatsapp"
            q.contains("মেসেঞ্জার") -> "messenger"
            q.contains("টেলিগ্রাম") -> "telegram"
            q.contains("ফেসবুক") -> "facebook"
            q.contains("ইউটিউব") -> "youtube"
            q.contains("টিকটক") -> "tiktok"
            q.contains("ইনস্টাগ্রাম") -> "instagram"
            else -> q
        }
    }

    private fun openApp(appName: String): ActionOutcome {
        val query = normalizeAppQuery(appName)
        if (query.isEmpty()) {
            return ActionOutcome(
                false,
                "App name missing",
                JSONObject().put("ok", false).put("error", "App name is required.")
            )
        }

        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(mainIntent, 0)

        val exact = apps.firstOrNull {
            it.loadLabel(pm).toString().trim().equals(query, ignoreCase = true)
        }
        val partial = exact ?: apps.firstOrNull {
            it.loadLabel(pm).toString().lowercase().contains(query) ||
                it.activityInfo.packageName.lowercase().contains(query)
        }

        if (partial == null) {
            return ActionOutcome(
                false,
                "App '$appName' not found",
                JSONObject().put("ok", false).put("error", "Could not find an installed app matching '$appName'.")
            )
        }

        val pkg = partial.activityInfo.packageName
        val label = partial.loadLabel(pm).toString()
        val launchIntent = pm.getLaunchIntentForPackage(pkg)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return ActionOutcome(
            false,
            "Cannot launch $label",
            JSONObject().put("ok", false).put("error", "App '$label' cannot be launched.")
        )

        context.startActivity(launchIntent)
        return ActionOutcome(
            true,
            "Opened $label",
            JSONObject().put("ok", true).put("app", label)
        )
    }


    private fun sendAppMessage(
        appName: String,
        recipientName: String,
        recipientAlt: String,
        message: String,
        autoSend: Boolean
    ): ActionOutcome {
        val acc = RajiyaAccessibilityService.instance
        if (acc == null) {
            return ActionOutcome(
                success = false,
                summary = "Enable Accessibility to message inside $appName",
                payload = JSONObject()
                    .put("ok", false)
                    .put("error", "অন্য অ্যাপের ভেতরে ঢুকে মেসেজ পাঠাতে Settings থেকে 'SAGOR AI Navigation' Accessibility চালু করুন।")
            )
        }
        val openRes = openApp(appName)
        if (!openRes.success) return openRes

        acc.automateAppMessage(
            recipientQueries = listOf(recipientName, recipientAlt),
            messageText = message,
            autoSend = autoSend
        )
        return ActionOutcome(
            success = true,
            summary = "Opening $appName to message $recipientName",
            payload = JSONObject()
                .put("ok", true)
                .put("app", appName)
                .put("recipient", recipientName)
                .put("message", message)
        )
    }

    private fun playYouTubeSong(query: String): ActionOutcome {
        val clean = query.trim()
        if (clean.isEmpty()) {
            return openApp("YouTube")
        }
        val pm = context.packageManager
        val acc = RajiyaAccessibilityService.instance
        val ytLaunch = pm.getLaunchIntentForPackage("com.google.android.youtube")
        if (ytLaunch != null && acc != null) {
            ytLaunch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(ytLaunch)
            acc.automateYouTubeSearchAndPlay(clean)
            return ActionOutcome(
                success = true,
                summary = "Searching & playing '$clean' on YouTube",
                payload = JSONObject()
                    .put("ok", true)
                    .put("app", "YouTube")
                    .put("query", clean)
                    .put("method", "accessibility_search")
            )
        }

        // Fallback if Accessibility is off: open YouTube search intent directly
        val encoded = URLEncoder.encode(clean, "UTF-8")
        val searchIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$encoded")).apply {
            setPackage("com.google.android.youtube")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(searchIntent) }.onFailure {
            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$encoded"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(webIntent)
        }
        return ActionOutcome(
            success = true,
            summary = "Opened YouTube search for '$clean'",
            payload = JSONObject().put("ok", true).put("app", "YouTube").put("query", clean)
        )
    }

    private fun lockPhone(): ActionOutcome {
        val acc = RajiyaAccessibilityService.instance
        if (acc != null && acc.performLockScreen()) {
            return ActionOutcome(
                success = true,
                summary = "Locked phone screen",
                payload = JSONObject()
                    .put("ok", true)
                    .put("action", "lock_phone")
                    .put("message", "Phone screen locked.")
            )
        }
        return ActionOutcome(
            success = false,
            summary = "Enable Accessibility to lock phone",
            payload = JSONObject()
                .put("ok", false)
                .put("error", "ফোন লক করতে Settings থেকে 'SAGOR AI Navigation' Accessibility চালু করুন (Android 9+ প্রয়োজন)।")
        )
    }

    private fun openLockSettings(): ActionOutcome {
        val setNewPwd = Intent(DevicePolicyManager.ACTION_SET_NEW_PASSWORD)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val launched = runCatching {
            context.startActivity(setNewPwd)
            true
        }.getOrElse {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                true
            }.getOrDefault(false)
        }
        return if (launched) {
            ActionOutcome(
                success = true,
                summary = "Opened Screen Lock settings",
                payload = JSONObject()
                    .put("ok", true)
                    .put("action", "open_lock_settings")
                    .put("message", "Opened Android screen lock / password change screen.")
            )
        } else {
            ActionOutcome(
                success = false,
                summary = "Could not open lock settings",
                payload = JSONObject().put("ok", false).put("error", "Could not open Security Settings.")
            )
        }
    }

    private fun goHome(): ActionOutcome {
        val acc = RajiyaAccessibilityService.instance
        if (acc != null && acc.performHome()) {
            return ActionOutcome(
                success = true,
                summary = "Returned to Home Screen",
                payload = JSONObject()
                    .put("ok", true)
                    .put("action", "go_home")
                    .put("method", "accessibility")
                    .put("message", "Exited the current app and returned to the phone home screen.")
            )
        }

        return try {
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(homeIntent)
            val hasOverlay = Settings.canDrawOverlays(context)
            val msg = if (hasOverlay) {
                "Exited to the phone home screen."
            } else {
                "Sent Home screen intent. For reliable exit from any app, enable 'SAGOR AI Navigation' in Accessibility Settings."
            }
            ActionOutcome(
                success = true,
                summary = "Returned to Home Screen",
                payload = JSONObject()
                    .put("ok", true)
                    .put("action", "go_home")
                    .put("method", "home_intent")
                    .put("message", msg)
            )
        } catch (e: Exception) {
            ActionOutcome(
                success = false,
                summary = "Enable Accessibility in Settings to exit apps",
                payload = JSONObject()
                    .put("ok", false)
                    .put("error", "Could not exit to home screen. Please enable 'SAGOR AI Navigation' in Android Accessibility Settings.")
            )
        }
    }

    private fun goBack(): ActionOutcome {
        val acc = RajiyaAccessibilityService.instance
        if (acc != null && acc.performBack()) {
            return ActionOutcome(
                success = true,
                summary = "Navigated Back",
                payload = JSONObject()
                    .put("ok", true)
                    .put("action", "go_back")
                    .put("message", "Pressed system Back.")
            )
        }
        return ActionOutcome(
            success = false,
            summary = "Enable Accessibility for Back",
            payload = JSONObject()
                .put("ok", false)
                .put("error", "To go back inside other apps, please enable 'SAGOR AI Navigation' in Android Accessibility Settings.")
        )
    }

    private fun openRecentApps(): ActionOutcome {
        val acc = RajiyaAccessibilityService.instance
        if (acc != null && acc.performRecents()) {
            return ActionOutcome(
                success = true,
                summary = "Opened Recent Apps",
                payload = JSONObject()
                    .put("ok", true)
                    .put("action", "open_recent_apps")
                    .put("message", "Opened recent apps switcher.")
            )
        }
        return ActionOutcome(
            success = false,
            summary = "Enable Accessibility for Recents",
            payload = JSONObject()
                .put("ok", false)
                .put("error", "To open recent apps, please enable 'SAGOR AI Navigation' in Android Accessibility Settings.")
        )
    }

    private fun sendMediaKey(keyCode: Int) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val now = SystemClock.uptimeMillis()
        am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
        am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
    }

    private fun isVerticalFeedApp(pkg: String?): Boolean {
        if (pkg.isNullOrBlank()) return false
        val p = pkg.lowercase()
        return p.contains("tiktok") || p.contains("musically") || p.contains("trill") ||
            p.contains("instagram") || p.contains("facebook") || p.contains("kwai") ||
            p.contains("snack") || p.contains("likee")
    }

    private fun nextVideo(mode: String): ActionOutcome {
        val acc = RajiyaAccessibilityService.instance
        val activePkg = acc?.getActivePackageName()
        if (mode == "swipe" || (mode != "media" && isVerticalFeedApp(activePkg))) {
            if (acc != null && acc.performSwipeUp()) {
                return ActionOutcome(
                    success = true,
                    summary = "Switched to next video",
                    payload = JSONObject().put("ok", true).put("action", "next_video").put("method", "swipe_up")
                )
            }
        }
        sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
        if (acc != null && (activePkg == null || activePkg.contains("youtube"))) {
            // If user is on YouTube Shorts, swipe up advances; on regular YouTube, KEYCODE_MEDIA_NEXT advances.
            if (mode == "shorts") acc.performSwipeUp()
        }
        return ActionOutcome(
            success = true,
            summary = "Switched to next video / track",
            payload = JSONObject().put("ok", true).put("action", "next_video").put("method", "media_next")
        )
    }

    private fun previousVideo(mode: String): ActionOutcome {
        val acc = RajiyaAccessibilityService.instance
        val activePkg = acc?.getActivePackageName()
        if (mode == "swipe" || (mode != "media" && isVerticalFeedApp(activePkg))) {
            if (acc != null && acc.performSwipeDown()) {
                return ActionOutcome(
                    success = true,
                    summary = "Returned to previous video",
                    payload = JSONObject().put("ok", true).put("action", "previous_video").put("method", "swipe_down")
                )
            }
        }
        sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        return ActionOutcome(
            success = true,
            summary = "Returned to previous video / track",
            payload = JSONObject().put("ok", true).put("action", "previous_video").put("method", "media_previous")
        )
    }

    private fun pauseOrPlayVideo(): ActionOutcome {
        sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        return ActionOutcome(
            success = true,
            summary = "Toggled video Play / Pause",
            payload = JSONObject().put("ok", true).put("action", "pause_or_play_video")
        )
    }

    private fun scrollScreen(direction: String): ActionOutcome {
        val acc = RajiyaAccessibilityService.instance
        if (acc != null) {
            val ok = if (direction.equals("up", ignoreCase = true) || direction.equals("previous", ignoreCase = true)) {
                acc.performSwipeDown()
            } else {
                acc.performSwipeUp()
            }
            if (ok) {
                return ActionOutcome(
                    success = true,
                    summary = "Scrolled $direction",
                    payload = JSONObject().put("ok", true).put("action", "scroll_screen").put("direction", direction)
                )
            }
        }
        return ActionOutcome(
            success = false,
            summary = "Enable Accessibility for scrolling",
            payload = JSONObject()
                .put("ok", false)
                .put("error", "To scroll or swipe videos in any app, please enable 'SAGOR AI Navigation' in Android Accessibility Settings.")
        )
    }


    private fun runTermuxCommand(
        command: String,
        workdir: String,
        background: Boolean
    ): ActionOutcome {
        val cleanCmd = command.trim()
        if (cleanCmd.isEmpty()) {
            return ActionOutcome(
                false,
                "Command is empty",
                JSONObject().put("ok", false).put("error", "Shell command cannot be empty.")
            )
        }
        val dir = workdir.trim().ifBlank { "/data/data/com.termux/files/home" }
        val intent = Intent("com.termux.RUN_COMMAND").apply {
            setClassName("com.termux", "com.termux.app.RunCommandService")
            putExtra("com.termux.RUN_COMMAND_PATH", "/data/data/com.termux/files/usr/bin/bash")
            putExtra("com.termux.RUN_COMMAND_ARGUMENTS", arrayOf("-lc", cleanCmd))
            putExtra("com.termux.RUN_COMMAND_WORKDIR", dir)
            putExtra("com.termux.RUN_COMMAND_BACKGROUND", background)
            putExtra("com.termux.RUN_COMMAND_SESSION_ACTION", "0")
        }
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
            ActionOutcome(
                true,
                "Started Termux command in background",
                JSONObject()
                    .put("ok", true)
                    .put("command", cleanCmd)
                    .put("workdir", dir)
                    .put("background", background)
            )
        } catch (e: SecurityException) {
            ActionOutcome(
                false,
                "Termux permission missing",
                JSONObject().put("ok", false).put(
                    "error",
                    "Termux-এ allow-external-apps=true এবং Android Settings থেকে SAGOR AI-এর Termux RUN_COMMAND পারমিশন চালু করুন।"
                )
            )
        } catch (e: Exception) {
            ActionOutcome(
                false,
                "Termux failed: ${e.localizedMessage}",
                JSONObject().put("ok", false).put("error", e.localizedMessage ?: "Failed to start Termux service.")
            )
        }
    }

    companion object {
        fun buildToolsJsonArray(): JSONArray {
            val declarations = JSONArray().apply {
                put(
                    fn(
                        name = "save_personal_memory",
                        description = "Save an important personal fact about the user (their name, preference, hobby, or note) so SAGOR remembers it in future conversations.",
                        properties = JSONObject()
                            .put("category", JSONObject().put("type", "STRING").put("description", "One of: Profile, Preference, Note"))
                            .put("content", JSONObject().put("type", "STRING").put("description", "Concise fact to remember")),
                        required = listOf("category", "content")
                    )
                )
                put(
                    fn(
                        name = "add_routine_task",
                        description = "Add a daily routine item or task to the user's personal routine list.",
                        properties = JSONObject()
                            .put("title", JSONObject().put("type", "STRING").put("description", "Task title"))
                            .put("time_hint", JSONObject().put("type", "STRING").put("description", "Optional time like 07:30 AM")),
                        required = listOf("title")
                    )
                )
                put(
                    fn(
                        name = "complete_routine_task",
                        description = "Mark an existing daily routine task as completed.",
                        properties = JSONObject()
                            .put("title", JSONObject().put("type", "STRING").put("description", "Task title to mark done")),
                        required = listOf("title")
                    )
                )
                put(
                    fn(
                        name = "toggle_flashlight",
                        description = "Turn the phone's flashlight / torch ON or OFF.",
                        properties = JSONObject().put(
                            "enabled",
                            JSONObject().put("type", "BOOLEAN").put("description", "true to turn on, false to turn off")
                        ),
                        required = listOf("enabled")
                    )
                )
                put(
                    fn(
                        name = "open_wifi_panel",
                        description = "Open the phone's Wi-Fi quick control panel so the user can toggle Wi-Fi or switch networks.",
                        properties = JSONObject(),
                        required = emptyList()
                    )
                )
                put(
                    fn(
                        name = "set_alarm",
                        description = "Set an alarm on the phone using 24-hour time.",
                        properties = JSONObject()
                            .put("hour", JSONObject().put("type", "INTEGER").put("description", "Hour in 24-hour format (0-23)"))
                            .put("minute", JSONObject().put("type", "INTEGER").put("description", "Minute (0-59)"))
                            .put("label", JSONObject().put("type", "STRING").put("description", "Short label for the alarm")),
                        required = listOf("hour", "minute")
                    )
                )
                put(
                    fn(
                        name = "set_timer",
                        description = "Set a countdown timer on the phone.",
                        properties = JSONObject()
                            .put("seconds", JSONObject().put("type", "INTEGER").put("description", "Duration in seconds"))
                            .put("label", JSONObject().put("type", "STRING").put("description", "Timer label")),
                        required = listOf("seconds")
                    )
                )
                put(
                    fn(
                        name = "dial_phone",
                        description = "Call a contact by name from the phone's contacts list (e.g. Ammu, Rahim) or dial a phone number directly.",
                        properties = JSONObject()
                            .put("phone_number", JSONObject().put("type", "STRING").put("description", "Phone number if known"))
                            .put("contact_name", JSONObject().put("type", "STRING").put("description", "Contact name to search in phone contacts"))
                            .put("direct_call", JSONObject().put("type", "BOOLEAN").put("description", "true to place the call directly")),
                        required = emptyList()
                    )
                )
                put(
                    fn(
                        name = "open_sms",
                        description = "Open the SMS messaging app with optional phone number and message text.",
                        properties = JSONObject()
                            .put("phone_number", JSONObject().put("type", "STRING").put("description", "Recipient phone number"))
                            .put("message", JSONObject().put("type", "STRING").put("description", "SMS message body")),
                        required = emptyList()
                    )
                )
                put(
                    fn(
                        name = "open_whatsapp",
                        description = "Open WhatsApp or start a WhatsApp chat with a contact name or phone number and optional message.",
                        properties = JSONObject()
                            .put("phone_number", JSONObject().put("type", "STRING").put("description", "Optional phone number"))
                            .put("contact_name", JSONObject().put("type", "STRING").put("description", "Optional contact name from phone contacts"))
                            .put("message", JSONObject().put("type", "STRING").put("description", "Optional prefilled message")),
                        required = emptyList()
                    )
                )
                put(
                    fn(
                        name = "read_notifications",
                        description = "Read recent incoming notifications (WhatsApp, Messenger, SMS, Telegram, etc.).",
                        properties = JSONObject()
                            .put("app_name", JSONObject().put("type", "STRING").put("description", "Optional app filter like WhatsApp or Messenger")),
                        required = emptyList()
                    )
                )
                put(
                    fn(
                        name = "reply_notification",
                        description = "Reply directly in the background to an incoming WhatsApp, Messenger, Telegram, or SMS notification.",
                        properties = JSONObject()
                            .put("sender", JSONObject().put("type", "STRING").put("description", "Sender name or app name"))
                            .put("message", JSONObject().put("type", "STRING").put("description", "Reply message text")),
                        required = listOf("message")
                    )
                )
                put(
                    fn(
                        name = "build_app_or_platform",
                        description = "Build and save a complete, interactive self-contained HTML5/CSS/JS web app, website, dashboard, game, or digital platform so the user can launch and use it live inside SAGOR AI.",
                        properties = JSONObject()
                            .put("title", JSONObject().put("type", "STRING").put("description", "Short title of the app or platform"))
                            .put("category", JSONObject().put("type", "STRING").put("description", "Category such as Web App, E-Commerce Platform, Dashboard, Portal, or Game"))
                            .put("html_code", JSONObject().put("type", "STRING").put("description", "Complete self-contained HTML5 document including inline <style> and <script>. NEVER use fake/placeholder URLs like example.com or dummy .apk links.")),
                        required = listOf("title", "html_code")
                    )
                )
                put(
                    fn(
                        name = "get_device_status",
                        description = "Get phone battery percentage, charging state, free RAM, and free internal storage.",
                        properties = JSONObject(),
                        required = emptyList()
                    )
                )
                put(
                    fn(
                        name = "adjust_device_control",
                        description = "Adjust volume (volume_up, volume_down, mute, unmute) or open Bluetooth, Brightness/Display, or Wi-Fi settings.",
                        properties = JSONObject()
                            .put("action", JSONObject().put("type", "STRING").put("description", "One of: volume_up, volume_down, mute, unmute, bluetooth_settings, brightness_settings, wifi_panel")),
                        required = listOf("action")
                    )
                )
                put(
                    fn(
                        name = "set_smart_reminder",
                        description = "Schedule a smart reminder notification/alert at a specific time (24h hour/minute) or after delay_minutes.",
                        properties = JSONObject()
                            .put("title", JSONObject().put("type", "STRING").put("description", "What to remind the user about"))
                            .put("hour", JSONObject().put("type", "INTEGER").put("description", "Optional 24-hour (0-23)"))
                            .put("minute", JSONObject().put("type", "INTEGER").put("description", "Optional minute (0-59)"))
                            .put("delay_minutes", JSONObject().put("type", "INTEGER").put("description", "Optional minutes from now (e.g. 15)")),
                        required = listOf("title")
                    )
                )
                put(
                    fn(
                        name = "open_app",
                        description = "Open an installed app on the phone by name (for example YouTube, imo, Messenger, Chrome, Camera, Settings, Facebook).",
                        properties = JSONObject().put(
                            "app_name",
                            JSONObject().put("type", "STRING").put("description", "Name of the app to open")
                        ),
                        required = listOf("app_name")
                    )
                )
                put(
                    fn(
                        name = "send_app_message",
                        description = "Open a messaging app (imo, Messenger, WhatsApp, Telegram, Instagram) and automatically search for a contact by name, type a message, and send it. Always provide recipient_alt with the English spelling if the name is in Bangla (e.g., recipient_name='সাদিয়া', recipient_alt='Sadia').",
                        properties = JSONObject()
                            .put("app_name", JSONObject().put("type", "STRING").put("description", "Messaging app name (e.g. imo, Messenger, WhatsApp, Telegram)"))
                            .put("recipient_name", JSONObject().put("type", "STRING").put("description", "Contact name as spoken/written by user"))
                            .put("recipient_alt", JSONObject().put("type", "STRING").put("description", "Optional English/alternate spelling of the contact name"))
                            .put("message", JSONObject().put("type", "STRING").put("description", "Message text to write and send"))
                            .put("auto_send", JSONObject().put("type", "BOOLEAN").put("description", "true to click Send automatically (default true)")),
                        required = listOf("app_name", "recipient_name", "message")
                    )
                )
                put(
                    fn(
                        name = "play_youtube_song",
                        description = "Open YouTube, type a song or video name into the YouTube search box, search, and play the video. Use whenever user asks to open YouTube and search/play a song or video.",
                        properties = JSONObject().put(
                            "query",
                            JSONObject().put("type", "STRING").put("description", "Song or video name to type into YouTube search box")
                        ),
                        required = listOf("query")
                    )
                )
                put(
                    fn(
                        name = "lock_phone",
                        description = "Lock the phone screen immediately. Use when user says lock phone, lock screen, ফোন লক করো, স্ক্রিন লক করো.",
                        properties = JSONObject(),
                        required = emptyList()
                    )
                )
                put(
                    fn(
                        name = "open_lock_settings",
                        description = "Open Android screen lock / password change settings so the user can change their PIN, pattern, or password. Use when user says change lock, change password, লক চেঞ্জ করো, পাসওয়ার্ড বদলাও.",
                        properties = JSONObject(),
                        required = emptyList()
                    )
                )
                put(
                    fn(
                        name = "go_home",
                        description = "Exit the current app and return to the phone's home screen. Use when the user asks to go home, exit the app, close the app, or says হোম স্ক্রিনে যাও, হোমে যাও, অ্যাপ থেকে বের হও, বের হয়ে যাও.",
                        properties = JSONObject(),
                        required = emptyList()
                    )
                )
                put(
                    fn(
                        name = "go_back",
                        description = "Press the phone's system Back button to go back one step or exit a screen. Use when the user says go back, back যাও, পেছনে যাও, or ব্যাক করো.",
                        properties = JSONObject(),
                        required = emptyList()
                    )
                )
                put(
                    fn(
                        name = "open_recent_apps",
                        description = "Open the phone's recent apps / app switcher screen.",
                        properties = JSONObject(),
                        required = emptyList()
                    )
                )
                put(
                    fn(
                        name = "next_video",
                        description = "Change or skip to the next video in any app (YouTube, TikTok, Reels, Facebook, MX Player, etc.). Use when user says next video, change video, পরের ভিডিও, ভিডিও চেঞ্জ করো, ভিডিও পাল্টাও.",
                        properties = JSONObject().put(
                            "mode",
                            JSONObject().put("type", "STRING").put("description", "Optional: auto, swipe, shorts, or media")
                        ),
                        required = emptyList()
                    )
                )
                put(
                    fn(
                        name = "previous_video",
                        description = "Go back to the previous video in any app. Use when user says previous video or আগের ভিডিও.",
                        properties = JSONObject().put(
                            "mode",
                            JSONObject().put("type", "STRING").put("description", "Optional: auto, swipe, or media")
                        ),
                        required = emptyList()
                    )
                )
                put(
                    fn(
                        name = "pause_or_play_video",
                        description = "Pause or resume/play the currently playing video or audio in any app.",
                        properties = JSONObject(),
                        required = emptyList()
                    )
                )
                put(
                    fn(
                        name = "scroll_screen",
                        description = "Swipe/scroll the screen up or down in any app (e.g., scrolling Reels, Shorts, TikTok, or feeds).",
                        properties = JSONObject().put(
                            "direction",
                            JSONObject().put("type", "STRING").put("description", "down or up")
                        ),
                        required = listOf("direction")
                    )
                )
                put(
                    fn(
                        name = "run_termux_command",
                        description = "Execute any shell command, script, or Android/Gradle app build silently in the background via Termux without opening the Termux UI.",
                        properties = JSONObject()
                            .put("command", JSONObject().put("type", "STRING").put("description", "Bash command or script to run in Termux"))
                            .put("workdir", JSONObject().put("type", "STRING").put("description", "Working directory (default /data/data/com.termux/files/home)"))
                            .put("background", JSONObject().put("type", "BOOLEAN").put("description", "true to run silently in background, false to open terminal")),
                        required = listOf("command")
                    )
                )
                put(
                    fn(
                        name = "type_text",
                        description = "Type any text into the currently open app (WhatsApp, Messenger, Facebook, Chrome, YouTube, Notes, Gmail, etc.). Use whenever the user asks to type, write, search, comment, or fill a box in the current app.",
                        properties = JSONObject()
                            .put("text", JSONObject().put("type", "STRING").put("description", "Exact text to type"))
                            .put("field_hint", JSONObject().put("type", "STRING").put("description", "Optional label/hint of the input field if multiple exist"))
                            .put("submit", JSONObject().put("type", "BOOLEAN").put("description", "true to press Enter or tap Send/Search after typing")),
                        required = listOf("text")
                    )
                )
                put(
                    fn(
                        name = "tap_on_screen",
                        description = "Tap a button, tab, link, or text element currently visible on the phone screen by its visible label.",
                        properties = JSONObject()
                            .put("target", JSONObject().put("type", "STRING").put("description", "Visible text or button label to tap")),
                        required = listOf("target")
                    )
                )
                put(
                    fn(
                        name = "look_at_screen",
                        description = "Look at and read what is currently displayed on the user's phone screen (screenshot + visible text). Call this whenever the user asks what is on their screen, asks to read/translate/solve something on screen, or says স্ক্রিনে কী আছে / স্ক্রিন দেখো / এটা পড়ে শোনাও.",
                        properties = JSONObject(),
                        required = emptyList()
                    )
                )
            }
            return JSONArray().put(JSONObject().put("functionDeclarations", declarations))
        }

        private fun fn(
            name: String,
            description: String,
            properties: JSONObject,
            required: List<String>
        ): JSONObject {
            val params = JSONObject().put("type", "OBJECT").put("properties", properties)
            if (required.isNotEmpty()) {
                params.put("required", JSONArray(required))
            }
            return JSONObject()
                .put("name", name)
                .put("description", description)
                .put("parameters", params)
        }
    }
}
