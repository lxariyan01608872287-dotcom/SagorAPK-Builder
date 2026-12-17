package com.rajiya.ai.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object ReminderScheduler {


    fun parseTimeAndSchedule(context: Context, title: String, timeHint: String): Pair<Boolean, String> {
        val clean = timeHint.trim().lowercase()
        if (clean.isEmpty()) return false to "No time specified."
        val match = Regex("(\\d{1,2})(?::(\\d{1,2}))?").find(clean)
            ?: return false to "Could not parse time from '$timeHint'."
        var hour = match.groupValues[1].toIntOrNull() ?: return false to "Invalid hour."
        val minute = match.groupValues[2].toIntOrNull() ?: 0
        val isPm = clean.contains("pm") || clean.contains("বিকাল") || clean.contains("সন্ধ্যা") || clean.contains("রাত")
        val isAm = clean.contains("am") || clean.contains("সকাল") || clean.contains("ভোর")
        if (isPm && hour in 1..11) hour += 12
        if (isAm && hour == 12) hour = 0
        if (hour !in 0..23) return false to "Hour out of range."
        return schedule(context, title, hour = hour, minute = minute)
    }

    fun schedule(
        context: Context,
        title: String,
        hour: Int? = null,
        minute: Int? = null,
        delayMinutes: Int? = null
    ): Pair<Boolean, String> {
        val cleanTitle = title.trim().ifBlank { "SAGOR Reminder" }
        val now = System.currentTimeMillis()

        val triggerMs = when {
            delayMinutes != null && delayMinutes > 0 -> now + delayMinutes * 60_000L
            hour != null && hour in 0..23 -> {
                val cal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, hour)
                    set(Calendar.MINUTE, (minute ?: 0).coerceIn(0, 59))
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                    if (timeInMillis <= now) {
                        add(Calendar.DAY_OF_YEAR, 1)
                    }
                }
                cal.timeInMillis
            }
            else -> return false to "Please specify either delay_minutes or hour/minute for the reminder."
        }

        val reqCode = (triggerMs and 0x7FFFFFFFL).toInt()
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(ReminderReceiver.EXTRA_TITLE, cleanTitle)
            putExtra(ReminderReceiver.EXTRA_ID, reqCode)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
            }
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
        }

        val timeStr = SimpleDateFormat("hh:mm a, dd MMM", Locale.getDefault()).format(Date(triggerMs))
        return true to "Reminder set for $timeStr: $cleanTitle"
    }
}
