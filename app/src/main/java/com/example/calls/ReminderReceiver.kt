package com.example.calls

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

/**
 * BroadcastReceiver delivering real message reminders and group event reminders
 * scheduled via AlarmManager (works even when the app is closed).
 */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "تذكير من مجلس"
        val body = intent.getStringExtra(EXTRA_BODY).orEmpty()
        val openChatUid = intent.getStringExtra(EXTRA_CHAT_UID).orEmpty()
        MajlisNotificationHelper.showReminderNotification(context, title, body, openChatUid)
    }

    companion object {
        private const val EXTRA_TITLE = "extra_reminder_title"
        private const val EXTRA_BODY = "extra_reminder_body"
        private const val EXTRA_CHAT_UID = "extra_reminder_chat_uid"

        fun schedule(
            context: Context,
            title: String,
            body: String,
            triggerAtMillis: Long,
            openChatUid: String = ""
        ): Boolean {
            val safeTrigger = triggerAtMillis.coerceAtLeast(System.currentTimeMillis() + 5_000L)
            val requestCode = (title + body + safeTrigger).hashCode() and 0x7FFFFFFF
            val intent = Intent(context, ReminderReceiver::class.java).apply {
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_BODY, body)
                putExtra(EXTRA_CHAT_UID, openChatUid)
            }
            val pi = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val am = context.getSystemService(AlarmManager::class.java) ?: return false
            return runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pi)
                } else {
                    am.set(AlarmManager.RTC_WAKEUP, safeTrigger, pi)
                }
                true
            }.getOrDefault(false)
        }
    }
}
