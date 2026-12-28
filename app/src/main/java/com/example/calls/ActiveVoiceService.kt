package com.example.calls

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Foreground microphone service running strictly while the user is in an active voice room or call.
 */
class ActiveVoiceService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var currentTitle: String = "غرفة صوتية"

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        currentTitle = intent?.getStringExtra(EXTRA_ROOM_TITLE)?.takeIf { it.isNotBlank() } ?: "غرفة صوتية"
        val notification = MajlisNotificationHelper.buildOngoingVoiceNotification(
            this, currentTitle, VoiceAudioEngine.muted.value
        )

        try {
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                VoiceAudioEngine.hasMicPermission(this)
            ) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            } else {
                0
            }
            ServiceCompat.startForeground(
                this,
                MajlisNotificationHelper.NOTIF_ID_ACTIVE_VOICE,
                notification,
                type
            )
        } catch (e: Exception) {
            Log.w(TAG, "ActiveVoiceService startForeground failed: ${e.message}")
            stopSelf()
            return START_NOT_STICKY
        }

        if (WebRtcCallEngine.activeCallId.value == null && ZegoCallEngine.activeCallId.value == null) {
            VoiceAudioEngine.start(applicationContext, serviceScope)
        }

        serviceScope.launch {
            VoiceAudioEngine.muted.collectLatest { isMuted ->
                val updated = MajlisNotificationHelper.buildOngoingVoiceNotification(
                    applicationContext, currentTitle, isMuted
                )
                val nm = getSystemService(android.app.NotificationManager::class.java)
                nm?.notify(MajlisNotificationHelper.NOTIF_ID_ACTIVE_VOICE, updated)
            }
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        if (WebRtcCallEngine.activeCallId.value == null && ZegoCallEngine.activeCallId.value == null) {
            VoiceAudioEngine.stop(applicationContext)
        }
        MajlisNotificationHelper.cancelOngoingVoiceNotification(applicationContext)
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "ActiveVoiceService"
        private const val EXTRA_ROOM_TITLE = "extra_room_title"

        fun start(context: Context, roomTitle: String) {
            if (!MajlisNotificationHelper.hasNotificationPermission(context)) return
            if (!VoiceAudioEngine.hasMicPermission(context)) return
            try {
                val intent = Intent(context, ActiveVoiceService::class.java).apply {
                    putExtra(EXTRA_ROOM_TITLE, roomTitle)
                }
                ContextCompat.startForegroundService(context, intent)
            } catch (e: Exception) {
                Log.w(TAG, "Could not start ActiveVoiceService: ${e.message}")
            }
        }

        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, ActiveVoiceService::class.java))
            } catch (_: Exception) {
            }
        }
    }
}
