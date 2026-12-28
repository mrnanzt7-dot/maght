package com.example.calls

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.data.MajlisRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles Answer/Decline/Mute/End actions tapped directly from notification shade outside the app.
 */
class CallActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val callId = intent.getStringExtra(MajlisNotificationHelper.EXTRA_CALL_ID).orEmpty()
        val isTest = intent.getBooleanExtra(MajlisNotificationHelper.EXTRA_IS_TEST_CALL, false)

        when (action) {
            MajlisNotificationHelper.ACTION_DECLINE_CALL -> {
                MajlisNotificationHelper.cancelIncomingCallNotification(context)
                if (isTest) {
                    CallMonitorService.cancelTestRing(context)
                } else if (callId.isNotBlank() && Firebase.auth.currentUser != null) {
                    val pending = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            MajlisRepository(context).updateCallStatus(callId, "declined")
                        } catch (e: Exception) {
                            Log.w("CallAction", "Failed to decline call: ${e.message}")
                        } finally {
                            pending.finish()
                        }
                    }
                }
            }

            MajlisNotificationHelper.ACTION_END_CALL -> {
                ZegoCallEngine.stopCall()
                WebRtcCallEngine.stopCall(context)
                VoiceEvents.emitEndRequested()
                ActiveVoiceService.stop(context)
                MajlisNotificationHelper.cancelOngoingVoiceNotification(context)
            }

            MajlisNotificationHelper.ACTION_TOGGLE_MUTE -> {
                val next = when {
                    ZegoCallEngine.activeCallId.value != null -> !ZegoCallEngine.isMuted.value
                    WebRtcCallEngine.activeCallId.value != null -> !WebRtcCallEngine.isMuted.value
                    else -> !VoiceAudioEngine.muted.value
                }
                ZegoCallEngine.setMuted(next)
                WebRtcCallEngine.setMuted(next)
                VoiceAudioEngine.setMuted(next)
                VoiceEvents.emitMuteToggled(next)
            }
        }
    }
}
