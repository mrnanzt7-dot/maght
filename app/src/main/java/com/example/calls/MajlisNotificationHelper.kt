package com.example.calls

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.provider.Settings
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import android.util.Base64
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.MainActivity
import com.example.R
import java.net.HttpURLConnection
import java.net.URL

object MajlisNotificationHelper {
    const val CHANNEL_INCOMING_CALLS = "majlis_incoming_calls_v1"
    const val CHANNEL_ACTIVE_VOICE = "majlis_active_voice_v1"
    const val CHANNEL_CALL_MONITOR = "majlis_call_monitor_v1"
    const val CHANNEL_MESSAGES = "majlis_messages_v1"

    const val NOTIF_ID_INCOMING_CALL = 4101
    const val NOTIF_ID_ACTIVE_VOICE = 4102
    const val NOTIF_ID_MONITOR = 4103

    const val EXTRA_CALL_ID = "extra_call_id"
    const val EXTRA_CALLER_ID = "extra_caller_id"
    const val EXTRA_CALLER_NAME = "extra_caller_name"
    const val EXTRA_CHANNEL_NAME = "extra_channel_name"
    const val EXTRA_MAJLIS_ID = "extra_majlis_id"
    const val EXTRA_CHANNEL_ID = "extra_channel_id"
    const val EXTRA_CALL_KIND = "extra_call_kind"
    const val EXTRA_ACTION = "extra_call_action"
    const val EXTRA_IS_TEST_CALL = "extra_is_test_call"
    const val EXTRA_TEST_DELAY_MS = "extra_test_delay_ms"

    const val ACTION_DECLINE_CALL = "com.example.action.DECLINE_CALL"
    const val ACTION_END_CALL = "com.example.action.END_CALL"
    const val ACTION_TOGGLE_MUTE = "com.example.action.TOGGLE_MUTE"
    const val ACTION_ANSWER_CALL = "com.example.action.ANSWER_CALL"
    const val ACTION_SCHEDULE_TEST_RING = "com.example.action.SCHEDULE_TEST_RING"
    const val ACTION_CANCEL_TEST_RING = "com.example.action.CANCEL_TEST_RING"
    const val ACTION_INLINE_REPLY = "com.example.action.INLINE_REPLY"
    const val KEY_TEXT_REPLY = "key_text_reply"
    const val EXTRA_REPLY_OTHER_UID = "extra_reply_other_uid"
    const val EXTRA_NOTIF_ID = "extra_notif_id"
    const val EXTRA_OPEN_CHAT_UID = "extra_open_chat_uid"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return

        val ringtoneUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val incomingChannel = NotificationChannel(
            CHANNEL_INCOMING_CALLS,
            "المكالمات الواردة",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "تنبيهات الرنين والمكالمات الصوتية الواردة من تطبيق مجلس"
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 800, 400, 800, 400, 800)
            setSound(ringtoneUri, audioAttributes)
            setBypassDnd(false)
        }

        val voiceChannel = NotificationChannel(
            CHANNEL_ACTIVE_VOICE,
            "الغرف الصوتية النشطة",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "إشعار مستمر أثناء تواجدك في غرفة صوتية أو مكالمة جارية"
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setSound(null, null)
        }

        val monitorChannel = NotificationChannel(
            CHANNEL_CALL_MONITOR,
            "استقبال المكالمات خارج التطبيق",
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            description = "يبقي استقبال رنين المكالمات نشطاً حتى عند استخدام تطبيقات أخرى"
            setShowBadge(false)
            setSound(null, null)
        }

        val messagesChannel = NotificationChannel(
            CHANNEL_MESSAGES,
            "الرسائل والمحادثات",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "إشعارات الرسائل المباشرة مع إمكانية الرد السريع"
            enableVibration(true)
            setShowBadge(true)
        }

        nm.createNotificationChannels(listOf(incomingChannel, voiceChannel, monitorChannel, messagesChannel))
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun canUseFullScreenIntent(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm?.canUseFullScreenIntent() ?: true
        } else {
            true
        }
    }

    fun openFullScreenIntentSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            try {
                val intent = Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (_: Exception) {
                openAppNotificationSettings(context)
            }
        } else {
            openAppNotificationSettings(context)
        }
    }

    fun openAppNotificationSettings(context: Context) {
        try {
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    fun buildMonitorNotification(context: Context): Notification {
        ensureChannels(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(
            context, 100, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_CALL_MONITOR)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("مجلس جاهز لاستقبال المكالمات")
            .setContentText("ستصلك إشعارات الرنين فوراً عند الاتصال بك")
            .setContentIntent(openPi)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    fun showIncomingCallNotification(
        context: Context,
        callId: String,
        callerId: String,
        callerName: String,
        kind: String,
        majlisId: String = "",
        channelId: String = "",
        channelName: String = "",
        isTestCall: Boolean = false
    ) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return

        val fullScreenIntent = Intent(context, IncomingCallActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_CALL_ID, callId)
            putExtra(EXTRA_CALLER_ID, callerId)
            putExtra(EXTRA_CALLER_NAME, callerName)
            putExtra(EXTRA_CALL_KIND, kind)
            putExtra(EXTRA_MAJLIS_ID, majlisId)
            putExtra(EXTRA_CHANNEL_ID, channelId)
            putExtra(EXTRA_CHANNEL_NAME, channelName)
            putExtra(EXTRA_IS_TEST_CALL, isTestCall)
        }
        val fullScreenPi = PendingIntent.getActivity(
            context, 201, fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val answerIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_ACTION, ACTION_ANSWER_CALL)
            putExtra(EXTRA_CALL_ID, callId)
            putExtra(EXTRA_CALLER_ID, callerId)
            putExtra(EXTRA_CALLER_NAME, callerName)
            putExtra(EXTRA_CALL_KIND, kind)
            putExtra(EXTRA_MAJLIS_ID, majlisId)
            putExtra(EXTRA_CHANNEL_ID, channelId)
            putExtra(EXTRA_CHANNEL_NAME, channelName)
            putExtra(EXTRA_IS_TEST_CALL, isTestCall)
        }
        val answerPi = PendingIntent.getActivity(
            context, 202, answerIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val declineIntent = Intent(context, CallActionReceiver::class.java).apply {
            action = ACTION_DECLINE_CALL
            putExtra(EXTRA_CALL_ID, callId)
            putExtra(EXTRA_IS_TEST_CALL, isTestCall)
        }
        val declinePi = PendingIntent.getBroadcast(
            context, 203, declineIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val callerPerson = Person.Builder()
            .setName(callerName.ifBlank { "عضو مجلس" })
            .setImportant(true)
            .build()

        val subtitle = if (kind == "voice_invite" && channelName.isNotBlank()) {
            "دعوة للانضمام إلى غرفة «$channelName»"
        } else {
            "مكالمة صوتية واردة • مجلس"
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_INCOMING_CALLS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(callerName.ifBlank { "مكالمة واردة" })
            .setContentText(subtitle)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setTimeoutAfter(45_000L)
            .setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE))
            .setVibrate(longArrayOf(0, 800, 400, 800, 400, 800))
            .setContentIntent(fullScreenPi)
            .setFullScreenIntent(fullScreenPi, true)
            .setStyle(
                NotificationCompat.CallStyle.forIncomingCall(
                    callerPerson,
                    declinePi,
                    answerPi
                )
            )
            .build()
            .apply {
                flags = flags or Notification.FLAG_INSISTENT
            }

        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.notify(NOTIF_ID_INCOMING_CALL, notification)
    }

    fun buildOngoingVoiceNotification(
        context: Context,
        roomTitle: String,
        muted: Boolean
    ): Notification {
        ensureChannels(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(
            context, 301, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val endIntent = Intent(context, CallActionReceiver::class.java).apply {
            action = ACTION_END_CALL
        }
        val endPi = PendingIntent.getBroadcast(
            context, 302, endIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val muteIntent = Intent(context, CallActionReceiver::class.java).apply {
            action = ACTION_TOGGLE_MUTE
        }
        val mutePi = PendingIntent.getBroadcast(
            context, 303, muteIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val person = Person.Builder()
            .setName(roomTitle)
            .setImportant(true)
            .build()

        return NotificationCompat.Builder(context, CHANNEL_ACTIVE_VOICE)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(roomTitle)
            .setContentText(if (muted) "الميكروفون مكتوم" else "الميكروفون نشط الآن")
            .setContentIntent(openPi)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(
                0,
                if (muted) "تشغيل الميكروفون" else "كتم الصوت",
                mutePi
            )
            .setStyle(
                NotificationCompat.CallStyle.forOngoingCall(person, endPi)
            )
            .build()
    }

    fun cancelIncomingCallNotification(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.cancel(NOTIF_ID_INCOMING_CALL)
    }

    fun cancelOngoingVoiceNotification(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.cancel(NOTIF_ID_ACTIVE_VOICE)
    }

    fun showMessageNotification(
        context: Context,
        otherUid: String,
        senderName: String,
        messageText: String,
        senderPhotoUrl: String = ""
    ) {
        ensureChannels(context)
        if (!hasNotificationPermission(context) || otherUid.isBlank()) return
        if (com.example.data.FavoritesStore.isQuietMode(context)) return

        val hidePreview = com.example.data.FavoritesStore.isHideNotifPreview(context)
        val notifId = 5000 + (otherUid.hashCode() and 0x0FFF)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_CHAT_UID, otherUid)
        }
        val openPi = PendingIntent.getActivity(
            context, notifId, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val remoteInput = androidx.core.app.RemoteInput.Builder(KEY_TEXT_REPLY)
            .setLabel("اكتب ردك هنا...")
            .build()

        val replyIntent = Intent(context, DirectReplyReceiver::class.java).apply {
            action = ACTION_INLINE_REPLY
            putExtra(EXTRA_REPLY_OTHER_UID, otherUid)
            putExtra(EXTRA_NOTIF_ID, notifId)
        }
        val replyFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val replyPi = PendingIntent.getBroadcast(context, notifId + 1, replyIntent, replyFlags)

        val replyAction = NotificationCompat.Action.Builder(
            android.R.drawable.ic_menu_send,
            "رد سريع",
            replyPi
        )
            .addRemoteInput(remoteInput)
            .setAllowGeneratedReplies(true)
            .build()

        val publicVersion = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("مجلس")
            .setContentText("لديك رسالة جديدة")
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .build()

        val displayTitle = if (hidePreview) "مجلس" else senderName.ifBlank { "رسالة جديدة" }
        val displayBody = if (hidePreview) "لديك رسالة جديدة" else messageText

        val builder = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(displayTitle)
            .setContentText(displayBody)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(if (hidePreview) NotificationCompat.VISIBILITY_PRIVATE else NotificationCompat.VISIBILITY_PUBLIC)
            .setPublicVersion(publicVersion)
            .setAutoCancel(true)
            .setContentIntent(openPi)

        if (!hidePreview) {
            val avatars = loadCircularAndBadgedAvatars(context, senderPhotoUrl, senderName)
            val senderPerson = Person.Builder()
                .setName(senderName.ifBlank { "عضو مجلس" })
                .apply {
                    if (avatars.first != null) {
                        setIcon(IconCompat.createWithBitmap(avatars.first!!))
                    }
                }
                .build()
            // Leave conversationTitle null for 1-on-1 chats to prevent duplicating sender name
            val style = NotificationCompat.MessagingStyle(senderPerson)
                .addMessage(messageText, System.currentTimeMillis(), senderPerson)
            builder.setStyle(style).addAction(replyAction)
            if (avatars.second != null) {
                builder.setLargeIcon(avatars.second)
            }
        }

        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.notify(notifId, builder.build())
    }

    /**
     * Returns (circularAvatar, circularAvatarWithMajlisBadge) sized for notification icons.
     */
    private fun loadCircularAndBadgedAvatars(
        context: Context,
        photoUrl: String,
        senderName: String
    ): Pair<Bitmap?, Bitmap?> {
        return try {
            val sizePx = (64f * context.resources.displayMetrics.density).toInt().coerceIn(96, 256)
            val rawBitmap = decodeSenderBitmap(photoUrl)
            val circular = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val cCanvas = Canvas(circular)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)

            if (rawBitmap != null) {
                val scaled = Bitmap.createScaledBitmap(rawBitmap, sizePx, sizePx, true)
                paint.shader = BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                cCanvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2f, paint)
                paint.shader = null
            } else {
                paint.shader = LinearGradient(
                    0f, 0f, sizePx.toFloat(), sizePx.toFloat(),
                    Color.parseColor("#3B82F6"), Color.parseColor("#6366F1"),
                    Shader.TileMode.CLAMP
                )
                cCanvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2f, paint)
                paint.shader = null
                paint.color = Color.WHITE
                paint.textAlign = Paint.Align.CENTER
                paint.textSize = sizePx * 0.44f
                paint.isFakeBoldText = true
                val initial = senderName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "م"
                val yPos = sizePx / 2f - (paint.descent() + paint.ascent()) / 2f
                cCanvas.drawText(initial, sizePx / 2f, yPos, paint)
            }

            // Composite small Majlis app icon badge at bottom-right corner
            val badged = circular.copy(Bitmap.Config.ARGB_8888, true)
            val bCanvas = Canvas(badged)
            val badgeSize = (sizePx * 0.36f).toInt()
            val borderPx = (sizePx * 0.04f).coerceAtLeast(2f)
            val cx = sizePx - badgeSize / 2f
            val cy = sizePx - badgeSize / 2f
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1A1A23") }
            bCanvas.drawCircle(cx, cy, badgeSize / 2f + borderPx, bgPaint)

            val logoRaw = BitmapFactory.decodeResource(context.resources, R.drawable.majlis_app_icon_1798447189305)
            if (logoRaw != null) {
                val logoScaled = Bitmap.createScaledBitmap(logoRaw, badgeSize, badgeSize, true)
                val logoCircle = Bitmap.createBitmap(badgeSize, badgeSize, Bitmap.Config.ARGB_8888)
                val lCanvas = Canvas(logoCircle)
                val lPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = BitmapShader(logoScaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                }
                lCanvas.drawCircle(badgeSize / 2f, badgeSize / 2f, badgeSize / 2f, lPaint)
                bCanvas.drawBitmap(
                    logoCircle,
                    null,
                    RectF(cx - badgeSize / 2f, cy - badgeSize / 2f, cx + badgeSize / 2f, cy + badgeSize / 2f),
                    Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                )
            }
            circular to badged
        } catch (_: Exception) {
            null to null
        }
    }

    private fun decodeSenderBitmap(photoUrl: String): Bitmap? {
        if (photoUrl.isBlank()) return null
        return try {
            if (photoUrl.startsWith("data:image", ignoreCase = true)) {
                val b64 = photoUrl.substringAfter("base64,", "")
                if (b64.isBlank()) return null
                val bytes = Base64.decode(b64, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            } else if (photoUrl.startsWith("http://") || photoUrl.startsWith("https://")) {
                val conn = (URL(photoUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 4_000
                    readTimeout = 4_000
                    instanceFollowRedirects = true
                }
                conn.inputStream.use { BitmapFactory.decodeStream(it) }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun showReminderNotification(
        context: Context,
        title: String,
        body: String,
        openChatUid: String = ""
    ) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return
        val notifId = 6000 + ((title + body).hashCode() and 0x0FFF)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (openChatUid.isNotBlank()) putExtra(EXTRA_OPEN_CHAT_UID, openChatUid)
        }
        val openPi = PendingIntent.getActivity(
            context, notifId, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title.ifBlank { "تذكير من مجلس" })
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openPi)
            .build()
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.notify(notifId, notification)
    }

    fun cancelMessageNotification(context: Context, notifId: Int) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.cancel(notifId)
    }
}
