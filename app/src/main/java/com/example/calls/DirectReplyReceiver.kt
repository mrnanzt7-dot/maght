package com.example.calls

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.RemoteInput
import com.example.data.MajlisRepository
import com.example.data.PublicProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles inline quick replies submitted directly from message notifications without opening the app.
 */
class DirectReplyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != MajlisNotificationHelper.ACTION_INLINE_REPLY) return
        val remoteInput = RemoteInput.getResultsFromIntent(intent) ?: return
        val replyText = remoteInput.getCharSequence(MajlisNotificationHelper.KEY_TEXT_REPLY)
            ?.toString()
            ?.trim()
            .orEmpty()
        if (replyText.isBlank()) return

        val otherUid = intent.getStringExtra(MajlisNotificationHelper.EXTRA_REPLY_OTHER_UID).orEmpty()
        val notifId = intent.getIntExtra(MajlisNotificationHelper.EXTRA_NOTIF_ID, 0)
        val user = Firebase.auth.currentUser
        if (otherUid.isBlank() || user == null) {
            if (notifId != 0) MajlisNotificationHelper.cancelMessageNotification(context, notifId)
            return
        }

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = MajlisRepository(context)
                val senderProfile = PublicProfile(
                    userId = user.uid,
                    displayName = user.displayName?.takeIf { it.isNotBlank() }
                        ?: user.email?.substringBefore("@")
                        ?: "عضو مجلس",
                    photoUrl = user.photoUrl?.toString().orEmpty()
                )
                repo.sendDirectMessage(otherUid = otherUid, senderProfile = senderProfile, body = replyText)
                if (notifId != 0) {
                    MajlisNotificationHelper.cancelMessageNotification(context, notifId)
                }
            } catch (e: Exception) {
                Log.w("DirectReply", "Inline reply failed: ${e.message}")
            } finally {
                pending.finish()
            }
        }
    }
}
