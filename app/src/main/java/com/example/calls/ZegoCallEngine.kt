package com.example.calls

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import android.view.TextureView
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import im.zego.zegoexpress.ZegoExpressEngine
import im.zego.zegoexpress.callback.IZegoEventHandler
import im.zego.zegoexpress.constants.ZegoRemoteDeviceState
import im.zego.zegoexpress.constants.ZegoRoomStateChangedReason
import im.zego.zegoexpress.constants.ZegoScenario
import im.zego.zegoexpress.constants.ZegoUpdateType
import im.zego.zegoexpress.constants.ZegoViewMode
import im.zego.zegoexpress.entity.ZegoCanvas
import im.zego.zegoexpress.entity.ZegoEngineProfile
import im.zego.zegoexpress.entity.ZegoStream
import im.zego.zegoexpress.entity.ZegoUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.lang.ref.WeakReference

/**
 * ZEGOCLOUD Express Video/Audio real-time call engine.
 * Reads ZEGO_APP_ID and ZEGO_APP_SIGN from BuildConfig (populated via AI Studio Secrets panel).
 * When credentials are not configured yet, [isConfigured] returns false so the app falls back
 * seamlessly to [WebRtcCallEngine] + [FirestoreVoiceRelay].
 */
object ZegoCallEngine {
    private const val TAG = "ZegoCallEngine"

    val appId: Long
        get() = BuildConfig.ZEGO_APP_ID.trim().toLongOrNull() ?: 0L

    val appSign: String
        get() = BuildConfig.ZEGO_APP_SIGN.trim()

    val isConfigured: Boolean
        get() = appId > 0L &&
            appSign.length >= 32 &&
            !appSign.startsWith("YOUR_")

    private val _activeCallId = MutableStateFlow<String?>(null)
    val activeCallId = _activeCallId.asStateFlow()

    private val _audioState = MutableStateFlow(CallAudioState.IDLE)
    val audioState = _audioState.asStateFlow()

    private val _audioDetail = MutableStateFlow("")
    val audioDetail = _audioDetail.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted = _isMuted.asStateFlow()

    private val _isSpeakerOn = MutableStateFlow(true)
    val isSpeakerOn = _isSpeakerOn.asStateFlow()

    private val _isVideoEnabled = MutableStateFlow(false)
    val isVideoEnabled = _isVideoEnabled.asStateFlow()

    private val _isFrontCamera = MutableStateFlow(true)
    val isFrontCamera = _isFrontCamera.asStateFlow()

    private val _remoteStreamId = MutableStateFlow<String?>(null)
    val remoteStreamId = _remoteStreamId.asStateFlow()

    private val _remoteVideoActive = MutableStateFlow(false)
    val remoteVideoActive = _remoteVideoActive.asStateFlow()

    @Volatile
    private var engine: ZegoExpressEngine? = null
    private var currentRoomId: String? = null
    private var currentStreamId: String? = null
    private var localPreviewRef: WeakReference<TextureView>? = null
    private var remoteViewRef: WeakReference<TextureView>? = null

    fun hasMicPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun hasCameraPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    private fun ensureEngine(context: Context): ZegoExpressEngine? {
        if (!isConfigured) return null
        engine?.let { return it }

        val application = context.applicationContext as? Application ?: return null
        return try {
            val profile = ZegoEngineProfile().apply {
                appID = this@ZegoCallEngine.appId
                appSign = this@ZegoCallEngine.appSign
                scenario = ZegoScenario.GENERAL
                this.application = application
            }
            val created = ZegoExpressEngine.createEngine(profile, eventHandler)
            engine = created
            created
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize ZegoExpressEngine: ${e.message}", e)
            _audioState.value = CallAudioState.FAILED
            _audioDetail.value = "تعذر تشغيل محرك المكالمات"
            null
        }
    }

    private val eventHandler = object : IZegoEventHandler() {
        override fun onRoomStateChanged(
            roomID: String?,
            reason: ZegoRoomStateChangedReason?,
            errorCode: Int,
            extendedData: JSONObject?
        ) {
            if (roomID != currentRoomId) return
            Log.d(TAG, "onRoomStateChanged room=$roomID reason=$reason error=$errorCode")
            when (reason) {
                ZegoRoomStateChangedReason.LOGINING -> {
                    _audioState.value = CallAudioState.CONNECTING
                    _audioDetail.value = "جاري الاتصال بالصوت..."
                }
                ZegoRoomStateChangedReason.LOGINED -> {
                    _audioState.value = CallAudioState.CONNECTED
                    _audioDetail.value = "الصوت متصل • ZegoCloud"
                }
                ZegoRoomStateChangedReason.RECONNECTING -> {
                    _audioState.value = CallAudioState.RECONNECTING
                    _audioDetail.value = "جاري إعادة الاتصال..."
                }
                ZegoRoomStateChangedReason.RECONNECTED -> {
                    _audioState.value = CallAudioState.CONNECTED
                    _audioDetail.value = "الصوت متصل • ZegoCloud"
                }
                ZegoRoomStateChangedReason.LOGIN_FAILED -> {
                    _audioState.value = CallAudioState.FAILED
                    _audioDetail.value = "تعذر الاتصال (تحقق من مفتاح ZegoCloud والإنترنت)"
                }
                ZegoRoomStateChangedReason.RECONNECT_FAILED -> {
                    _audioState.value = CallAudioState.FAILED
                    _audioDetail.value = "انقطع الاتصال — اضغط إعادة الاتصال"
                }
                ZegoRoomStateChangedReason.LOGOUT,
                ZegoRoomStateChangedReason.KICK_OUT -> {
                    _remoteStreamId.value = null
                    _remoteVideoActive.value = false
                }
                else -> Unit
            }
        }

        override fun onRoomStreamUpdate(
            roomID: String?,
            updateType: ZegoUpdateType?,
            streamList: ArrayList<ZegoStream>?,
            extendedData: JSONObject?
        ) {
            if (roomID != currentRoomId) return
            val ze = engine ?: return
            when (updateType) {
                ZegoUpdateType.ADD -> {
                    val stream = streamList?.firstOrNull { it.streamID != currentStreamId } ?: return
                    val remoteId = stream.streamID
                    Log.d(TAG, "Remote stream added: $remoteId")
                    _remoteStreamId.value = remoteId
                    val rv = remoteViewRef?.get()
                    if (rv != null) {
                        val canvas = ZegoCanvas(rv).apply {
                            viewMode = ZegoViewMode.ASPECT_FILL
                        }
                        ze.startPlayingStream(remoteId, canvas)
                    } else {
                        ze.startPlayingStream(remoteId)
                    }
                    ze.setAudioRouteToSpeaker(_isSpeakerOn.value)
                    _audioState.value = CallAudioState.CONNECTED
                    _audioDetail.value = "الصوت متصل • ZegoCloud"
                }
                ZegoUpdateType.DELETE -> {
                    streamList.orEmpty().forEach { stream ->
                        ze.stopPlayingStream(stream.streamID)
                        if (stream.streamID == _remoteStreamId.value) {
                            _remoteStreamId.value = null
                            _remoteVideoActive.value = false
                        }
                    }
                }
                null -> Unit
            }
        }

        override fun onRemoteCameraStateUpdate(streamID: String?, state: ZegoRemoteDeviceState?) {
            if (streamID == null || streamID != _remoteStreamId.value) return
            val active = state == ZegoRemoteDeviceState.OPEN
            Log.d(TAG, "onRemoteCameraStateUpdate stream=$streamID state=$state active=$active")
            _remoteVideoActive.value = active
        }
    }

    fun startCall(
        context: Context,
        callId: String,
        myUid: String,
        myName: String,
        enableVideo: Boolean = false,
        forceReconnect: Boolean = false
    ) {
        if (!isConfigured) return
        val appContext = context.applicationContext
        if (!forceReconnect && _activeCallId.value == callId && currentRoomId == callId) {
            if (enableVideo && !_isVideoEnabled.value) {
                setVideoEnabled(appContext, true)
            }
            return
        }

        if (callId.isBlank() || myUid.isBlank()) return

        stopCall()
        VoiceAudioEngine.stop(appContext)
        WebRtcCallEngine.stopCall(appContext)

        _activeCallId.value = callId
        _isMuted.value = false
        _isSpeakerOn.value = true
        _isFrontCamera.value = true
        _remoteStreamId.value = null
        _remoteVideoActive.value = false

        if (!hasMicPermission(appContext)) {
            _audioState.value = CallAudioState.NO_MIC_PERMISSION
            _audioDetail.value = "اضغط للسماح بصلاحية الميكروفون"
            return
        }

        val ze = ensureEngine(appContext) ?: return

        val shouldEnableVideo = enableVideo && hasCameraPermission(appContext)
        _isVideoEnabled.value = shouldEnableVideo
        _audioState.value = CallAudioState.CONNECTING
        _audioDetail.value = "جاري الاتصال عبر ZegoCloud..."

        currentRoomId = callId
        val streamId = "${callId}_${myUid.take(12)}"
        currentStreamId = streamId

        try {
            ze.enableCamera(shouldEnableVideo)
            ze.useFrontCamera(true)
            ze.muteMicrophone(false)
            ze.setAudioRouteToSpeaker(true)

            val safeName = myName.ifBlank { "عضو مجلس" }.take(32)
            val user = ZegoUser(myUid, safeName)
            ze.loginRoom(callId, user)

            if (shouldEnableVideo) {
                localPreviewRef?.get()?.let { startLocalPreview(it) }
            }
            ze.startPublishingStream(streamId)
        } catch (e: Exception) {
            Log.e(TAG, "Zego startCall error: ${e.message}", e)
            _audioState.value = CallAudioState.FAILED
            _audioDetail.value = "تعذر بدء المكالمة عبر ZegoCloud"
        }
    }

    fun setMuted(muted: Boolean) {
        _isMuted.value = muted
        engine?.muteMicrophone(muted)
    }

    fun setSpeakerphone(enabled: Boolean) {
        _isSpeakerOn.value = enabled
        engine?.setAudioRouteToSpeaker(enabled)
    }

    fun setVideoEnabled(context: Context, enabled: Boolean): Boolean {
        val ze = engine ?: return false
        if (enabled && !hasCameraPermission(context)) {
            return false
        }
        _isVideoEnabled.value = enabled
        ze.enableCamera(enabled)
        if (enabled) {
            localPreviewRef?.get()?.let { startLocalPreview(it) }
        } else {
            ze.stopPreview()
        }
        return true
    }

    fun switchCamera() {
        val next = !_isFrontCamera.value
        _isFrontCamera.value = next
        engine?.useFrontCamera(next)
    }

    fun bindLocalPreview(textureView: TextureView?) {
        localPreviewRef = textureView?.let { WeakReference(it) }
        val ze = engine ?: return
        if (textureView != null && _isVideoEnabled.value) {
            startLocalPreview(textureView)
        }
    }

    private fun startLocalPreview(textureView: TextureView) {
        val canvas = ZegoCanvas(textureView).apply {
            viewMode = ZegoViewMode.ASPECT_FILL
        }
        engine?.startPreview(canvas)
    }

    fun bindRemoteVideo(textureView: TextureView?) {
        remoteViewRef = textureView?.let { WeakReference(it) }
        val ze = engine ?: return
        val remoteId = _remoteStreamId.value ?: return
        if (textureView != null) {
            val canvas = ZegoCanvas(textureView).apply {
                viewMode = ZegoViewMode.ASPECT_FILL
            }
            ze.startPlayingStream(remoteId, canvas)
        } else {
            ze.startPlayingStream(remoteId)
        }
    }

    fun stopCall() {
        val ze = engine
        val roomId = currentRoomId
        val remoteId = _remoteStreamId.value
        try {
            if (ze != null) {
                ze.stopPreview()
                ze.enableCamera(false)
                ze.stopPublishingStream()
                if (!remoteId.isNullOrBlank()) {
                    ze.stopPlayingStream(remoteId)
                }
                if (!roomId.isNullOrBlank()) {
                    ze.logoutRoom(roomId)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Zego stopCall cleanup warning: ${e.message}")
        }
        currentRoomId = null
        currentStreamId = null
        localPreviewRef = null
        remoteViewRef = null
        _activeCallId.value = null
        _isMuted.value = false
        _isVideoEnabled.value = false
        _remoteStreamId.value = null
        _remoteVideoActive.value = false
        _audioState.value = CallAudioState.IDLE
        _audioDetail.value = ""
    }
}
