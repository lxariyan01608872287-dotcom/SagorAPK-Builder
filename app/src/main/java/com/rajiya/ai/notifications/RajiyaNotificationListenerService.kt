package com.rajiya.ai.notifications

import android.app.Notification
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class IncomingNotif(
    val id: String,
    val packageName: String,
    val appName: String,
    val sender: String,
    val message: String,
    val timestamp: Long,
    val replyAction: Notification.Action? = null,
    val remoteInput: RemoteInput? = null
)

class RajiyaNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
    }

    override fun onListenerDisconnected() {
        if (instance === this) instance = null
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val item = sbn ?: return
        val pkg = item.packageName.orEmpty()
        if (pkg == packageName || pkg == "android" || pkg == "com.android.systemui") return

        val notif = item.notification ?: return
        if ((notif.flags and Notification.FLAG_ONGOING_EVENT) != 0) return

        val extras = notif.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()?.trim().orEmpty()

        if (title.isBlank() && text.isBlank()) return

        var replyAction: Notification.Action? = null
        var remoteInput: RemoteInput? = null
        notif.actions?.forEach { action ->
            val inputs = action.remoteInputs
            if (inputs != null && inputs.isNotEmpty()) {
                replyAction = action
                remoteInput = inputs[0]
            }
        }

        val appLabel = friendlyAppName(pkg)
        val entry = IncomingNotif(
            id = "${item.key}_${item.postTime}",
            packageName = pkg,
            appName = appLabel,
            sender = title.ifBlank { appLabel },
            message = text,
            timestamp = item.postTime,
            replyAction = replyAction,
            remoteInput = remoteInput
        )

        synchronized(recentNotifs) {
            recentNotifs.removeAll { it.sender == entry.sender && it.message == entry.message && (entry.timestamp - it.timestamp) < 3000L }
            recentNotifs.addFirst(entry)
            while (recentNotifs.size > 25) {
                recentNotifs.removeLast()
            }
        }
        _latestNotif.value = entry
    }

    companion object {
        @Volatile
        var instance: RajiyaNotificationListenerService? = null
            private set

        private val recentNotifs = ArrayDeque<IncomingNotif>()
        private val _latestNotif = MutableStateFlow<IncomingNotif?>(null)
        val latestNotif: StateFlow<IncomingNotif?> = _latestNotif.asStateFlow()

        fun isEnabled(context: Context): Boolean {
            val flat = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ).orEmpty()
            val cn = ComponentName(context, RajiyaNotificationListenerService::class.java)
            return flat.contains(cn.flattenToString()) || flat.contains(cn.flattenToShortString())
        }

        fun getRecent(appFilter: String = "", limit: Int = 8): List<IncomingNotif> {
            val filter = appFilter.trim()
            synchronized(recentNotifs) {
                return recentNotifs.filter {
                    filter.isEmpty() ||
                        it.appName.contains(filter, ignoreCase = true) ||
                        it.packageName.contains(filter, ignoreCase = true)
                }.take(limit)
            }
        }

        fun replyToSender(context: Context, senderQuery: String, replyText: String): Pair<Boolean, String> {
            val query = senderQuery.trim()
            val text = replyText.trim()
            if (text.isEmpty()) return false to "Reply message is empty."

            val target = synchronized(recentNotifs) {
                if (query.isBlank()) {
                    recentNotifs.firstOrNull { it.replyAction != null && it.remoteInput != null }
                } else {
                    recentNotifs.firstOrNull {
                        it.replyAction != null && it.remoteInput != null &&
                            (it.sender.contains(query, ignoreCase = true) || it.appName.contains(query, ignoreCase = true))
                    }
                }
            } ?: return false to "No replyable notification found for '${query.ifBlank { "recent sender" }}'."

            val action = target.replyAction ?: return false to "This notification does not support quick reply."
            val remote = target.remoteInput ?: return false to "This notification does not support quick reply."

            return try {
                val intent = Intent()
                val bundle = Bundle().apply {
                    putCharSequence(remote.resultKey, text)
                }
                RemoteInput.addResultsToIntent(arrayOf(remote), intent, bundle)
                action.actionIntent.send(context, 0, intent)
                true to "Replied to ${target.sender} on ${target.appName}: $text"
            } catch (e: Exception) {
                false to (e.localizedMessage ?: "Failed to send notification reply.")
            }
        }

        private fun friendlyAppName(pkg: String): String {
            return when {
                pkg.contains("whatsapp") -> "WhatsApp"
                pkg.contains("orca") -> "Messenger"
                pkg.contains("katana") -> "Facebook"
                pkg.contains("telegram") -> "Telegram"
                pkg.contains("imo") -> "imo"
                pkg.contains("instagram") -> "Instagram"
                pkg.contains("messaging") || pkg.contains("mms") -> "SMS"
                pkg.contains("gm") -> "Gmail"
                else -> pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
            }
        }
    }
}
