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
import com.example.data.MajlisRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/**
 * Shared in-process bridge between notification actions/services and MajlisViewModel.
 */
object VoiceEvents {
    private val _endRequested = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val endRequested = _endRequested.asSharedFlow()

    private val _muteToggled = MutableSharedFlow<Boolean>(extraBufferCapacity = 4)
    val muteToggled = _muteToggled.asSharedFlow()

    private val _answerCall = MutableSharedFlow<IncomingCallPayload>(extraBufferCapacity = 4)
    val answerCall = _answerCall.asSharedFlow()

    private val _openChat = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val openChat = _openChat.asSharedFlow()

    private val _inAppMessage = MutableSharedFlow<InAppMessagePayload>(extraBufferCapacity = 8)
    val inAppMessage = _inAppMessage.asSharedFlow()

    @Volatile var currentlyOpenChatUid: String? = null
    @Volatile var isAppInForeground: Boolean = false

    fun emitEndRequested() {
        _endRequested.tryEmit(Unit)
    }

    fun emitMuteToggled(muted: Boolean) {
        _muteToggled.tryEmit(muted)
    }

    fun emitAnswerCall(payload: IncomingCallPayload) {
        _answerCall.tryEmit(payload)
    }

    fun emitOpenChat(otherUid: String) {
        _openChat.tryEmit(otherUid)
    }

    fun emitInAppMessage(payload: InAppMessagePayload) {
        _inAppMessage.tryEmit(payload)
    }
}

data class InAppMessagePayload(
    val id: String,
    val otherUid: String,
    val senderName: String,
    val senderPhotoUrl: String,
    val messageText: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class IncomingCallPayload(
    val callId: String,
    val callerId: String,
    val callerName: String,
    val kind: String,
    val majlisId: String = "",
    val channelId: String = "",
    val channelName: String = "",
    val isTestCall: Boolean = false
)

/**
 * Keeps a real-time Firestore listener alive as a foreground dataSync service so incoming calls
 * and scheduled test rings fire reliably with CallStyle ringing notifications even outside the app.
 */
class CallMonitorService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var monitorJob: Job? = null
    private var messageMonitorJob: Job? = null
    private var testRingJob: Job? = null
    @Volatile private var testRingShowing = false
    private val notifiedCallIds = mutableSetOf<String>()
    private val lastSeenThreadMillis = mutableMapOf<String, Long>()
    private var messageWatermarkReady = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = MajlisNotificationHelper.buildMonitorNotification(this)
        try {
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            } else {
                0
            }
            ServiceCompat.startForeground(
                this,
                MajlisNotificationHelper.NOTIF_ID_MONITOR,
                notification,
                type
            )
        } catch (e: Exception) {
            Log.w(TAG, "Unable to enter foreground: ${e.message}")
            stopSelf()
            return START_NOT_STICKY
        }

        when (intent?.action) {
            MajlisNotificationHelper.ACTION_SCHEDULE_TEST_RING -> {
                val delayMs = intent.getLongExtra(MajlisNotificationHelper.EXTRA_TEST_DELAY_MS, 5_000L)
                    .coerceIn(1_000L, 60_000L)
                val callerName = intent.getStringExtra(MajlisNotificationHelper.EXTRA_CALLER_NAME)
                    ?.ifBlank { "أحمد (تجربة رنين)" } ?: "أحمد (تجربة رنين)"
                val kind = intent.getStringExtra(MajlisNotificationHelper.EXTRA_CALL_KIND)
                    ?.ifBlank { "direct" } ?: "direct"
                val channelName = intent.getStringExtra(MajlisNotificationHelper.EXTRA_CHANNEL_NAME)
                    ?.ifBlank { "ديوانية الصوت" } ?: "ديوانية الصوت"

                scheduleTestRingInService(delayMs, callerName, kind, channelName)
            }

            MajlisNotificationHelper.ACTION_CANCEL_TEST_RING -> {
                testRingJob?.cancel()
                testRingJob = null
                testRingShowing = false
                MajlisNotificationHelper.cancelIncomingCallNotification(applicationContext)
            }
        }

        startObservingIncomingCalls()
        startObservingIncomingMessages()
        return START_STICKY
    }

    private fun scheduleTestRingInService(
        delayMs: Long,
        callerName: String,
        kind: String,
        channelName: String
    ) {
        testRingJob?.cancel()
        testRingShowing = true
        testRingJob = serviceScope.launch {
            delay(delayMs)
            MajlisNotificationHelper.showIncomingCallNotification(
                context = applicationContext,
                callId = "test_${System.currentTimeMillis()}",
                callerId = "test_caller",
                callerName = callerName,
                kind = kind,
                channelName = channelName,
                isTestCall = true
            )
            // Keep testRingShowing true while the notification can ring (45s timeout)
            delay(45_000L)
            testRingShowing = false
        }
    }

    private fun startObservingIncomingCalls() {
        val uid = Firebase.auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            return
        }
        if (monitorJob?.isActive == true) return

        val repo = MajlisRepository(applicationContext)
        monitorJob = serviceScope.launch {
            repo.observeCalls(uid)
                .catch { e ->
                    Log.w(TAG, "Incoming call listener stopped: ${e.message}")
                }
                .collect { calls ->
                    val activeRinging = calls.firstOrNull {
                        it.calleeId == uid && it.status == "ringing"
                    }
                    if (activeRinging != null) {
                        if (notifiedCallIds.add(activeRinging.id)) {
                            MajlisNotificationHelper.showIncomingCallNotification(
                                context = applicationContext,
                                callId = activeRinging.id,
                                callerId = activeRinging.callerId,
                                callerName = activeRinging.callerName,
                                kind = activeRinging.kind,
                                majlisId = activeRinging.majlisId,
                                channelId = activeRinging.channelId,
                                channelName = activeRinging.channelName,
                                isTestCall = false
                            )
                        }
                    } else if (!testRingShowing) {
                        // Only auto-cancel if no active test ring is running
                        MajlisNotificationHelper.cancelIncomingCallNotification(applicationContext)
                    }
                }
        }
    }

    private fun startObservingIncomingMessages() {
        val uid = Firebase.auth.currentUser?.uid
        if (uid.isNullOrBlank() || messageMonitorJob?.isActive == true) return
        val repo = MajlisRepository(applicationContext)
        messageMonitorJob = serviceScope.launch {
            repo.observeDirectThreads(uid)
                .catch { e ->
                    Log.w(TAG, "Message listener stopped: ${e.message}")
                }
                .collect { threads ->
                    if (!messageWatermarkReady) {
                        threads.forEach { t ->
                            lastSeenThreadMillis[t.id] = t.updatedAt?.toDate()?.time ?: 0L
                        }
                        messageWatermarkReady = true
                        return@collect
                    }
                    threads.forEach { t ->
                        val updatedMs = t.updatedAt?.toDate()?.time ?: 0L
                        val prevMs = lastSeenThreadMillis[t.id] ?: 0L
                        if (updatedMs > prevMs) {
                            lastSeenThreadMillis[t.id] = updatedMs
                            val otherUid = t.participantUids.firstOrNull { it != uid } ?: return@forEach
                            val fromOther = t.lastSenderId.isNotBlank() && t.lastSenderId != uid
                            val viewingThisChat = VoiceEvents.isAppInForeground && VoiceEvents.currentlyOpenChatUid == otherUid
                            if (fromOther && !viewingThisChat && t.lastMessage.isNotBlank()) {
                                val senderProfile = repo.getProfileSummary(otherUid)
                                val senderName = senderProfile?.displayName?.takeIf { it.isNotBlank() } ?: "رسالة جديدة"
                                val senderPhotoUrl = senderProfile?.photoUrl.orEmpty()
                                if (VoiceEvents.isAppInForeground) {
                                    // Show only the sleek floating in-app Messenger banner (no duplicate system banner)
                                    if (!com.example.data.FavoritesStore.isQuietMode(applicationContext)) {
                                        VoiceEvents.emitInAppMessage(
                                            InAppMessagePayload(
                                                id = "${t.id}_$updatedMs",
                                                otherUid = otherUid,
                                                senderName = senderName,
                                                senderPhotoUrl = senderPhotoUrl,
                                                messageText = t.lastMessage,
                                                timestampMillis = updatedMs
                                            )
                                        )
                                    }
                                } else {
                                    MajlisNotificationHelper.showMessageNotification(
                                        context = applicationContext,
                                        otherUid = otherUid,
                                        senderName = senderName,
                                        messageText = t.lastMessage,
                                        senderPhotoUrl = senderPhotoUrl
                                    )
                                }
                            }
                        }
                    }
                }
        }
    }

    override fun onDestroy() {
        testRingJob?.cancel()
        monitorJob?.cancel()
        messageMonitorJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "CallMonitorService"

        fun start(context: Context) {
            if (Firebase.auth.currentUser == null) return
            if (!MajlisNotificationHelper.hasNotificationPermission(context)) return
            try {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, CallMonitorService::class.java)
                )
            } catch (e: Exception) {
                Log.w(TAG, "Could not start CallMonitorService: ${e.message}")
            }
        }

        fun scheduleTestRing(
            context: Context,
            delaySeconds: Int,
            kind: String = "direct",
            callerName: String = if (kind == "voice_invite") "سالم (دعوة غرفة)" else "أحمد (تجربة رنين)",
            channelName: String = "ديوانية الصوت"
        ) {
            if (!MajlisNotificationHelper.hasNotificationPermission(context)) return
            val intent = Intent(context, CallMonitorService::class.java).apply {
                action = MajlisNotificationHelper.ACTION_SCHEDULE_TEST_RING
                putExtra(MajlisNotificationHelper.EXTRA_TEST_DELAY_MS, delaySeconds * 1000L)
                putExtra(MajlisNotificationHelper.EXTRA_CALL_KIND, kind)
                putExtra(MajlisNotificationHelper.EXTRA_CALLER_NAME, callerName)
                putExtra(MajlisNotificationHelper.EXTRA_CHANNEL_NAME, channelName)
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (e: Exception) {
                Log.w(TAG, "Could not schedule test ring via service: ${e.message}")
            }
        }

        fun cancelTestRing(context: Context) {
            val intent = Intent(context, CallMonitorService::class.java).apply {
                action = MajlisNotificationHelper.ACTION_CANCEL_TEST_RING
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {
            }
        }

        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, CallMonitorService::class.java))
            } catch (_: Exception) {
            }
        }
    }
}
