package com.example.calls

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.DataChannel
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.audio.JavaAudioDeviceModule
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.random.Random

enum class CallAudioState(val labelArabic: String) {
    IDLE(""),
    NO_MIC_PERMISSION("اسمح بصلاحية الميكروفون للتحدث"),
    CONNECTING("جاري الاتصال بالصوت..."),
    CONNECTED("الصوت متصل • يمكنك التحدث الآن"),
    RECONNECTING("جاري إعادة الاتصال..."),
    FAILED("انقطع الاتصال — اضغط إعادة الاتصال")
}

/**
 * Real-time two-way voice engine using WebRTC (direct P2P with Google/Cloudflare/Twilio STUN)
 * as the primary low-latency transport, with automatic seamless fallback to [FirestoreVoiceRelay]
 * whenever carrier NAT or router restrictions block direct UDP — so calls always work over
 * any internet connection without extra user setup.
 */
object WebRtcCallEngine {
    private const val TAG = "WebRtcCallEngine"
    private const val TRACK_ID = "majlis_audio_track_0"
    private const val STREAM_ID = "majlis_audio_stream_0"

    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val initialized = AtomicBoolean(false)
    private val stateLock = Any()

    private val _audioState = MutableStateFlow(CallAudioState.IDLE)
    val audioState = _audioState.asStateFlow()

    private val _audioDetail = MutableStateFlow("")
    val audioDetail = _audioDetail.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted = _isMuted.asStateFlow()

    private val _isSpeakerOn = MutableStateFlow(true)
    val isSpeakerOn = _isSpeakerOn.asStateFlow()

    private val _activeCallId = MutableStateFlow<String?>(null)
    val activeCallId = _activeCallId.asStateFlow()

    @Volatile private var factory: PeerConnectionFactory? = null
    @Volatile private var audioDeviceModule: JavaAudioDeviceModule? = null
    @Volatile private var peerConnection: PeerConnection? = null
    private var localAudioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var signalListener: ListenerRegistration? = null
    private var connectTimeoutJob: Job? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var appContextRef: Context? = null

    private var currentDb: FirebaseFirestore? = null
    private var currentUid: String = ""
    private var currentParticipants: List<String> = emptyList()
    private var isCallerRole: Boolean = false
    private var remoteDescriptionSet: Boolean = false
    private var answerCreated: Boolean = false
    private var offerCreated: Boolean = false
    private var relayActive: Boolean = false
    private var relayStartedForToken: Int = -1
    private var sessionToken: Int = 0
    private val pendingRemoteIce = mutableListOf<IceCandidate>()
    private val processedSignalIds = HashSet<String>()

    fun hasMicPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    private fun ensureFactory(appContext: Context): PeerConnectionFactory {
        if (initialized.compareAndSet(false, true)) {
            PeerConnectionFactory.initialize(
                PeerConnectionFactory.InitializationOptions.builder(appContext)
                    .setEnableInternalTracer(false)
                    .createInitializationOptions()
            )
        }
        factory?.let { return it }

        val useHwAec = runCatching { JavaAudioDeviceModule.isBuiltInAcousticEchoCancelerSupported() }.getOrDefault(false)
        val useHwNs = runCatching { JavaAudioDeviceModule.isBuiltInNoiseSuppressorSupported() }.getOrDefault(false)

        val adm = JavaAudioDeviceModule.builder(appContext)
            .setUseHardwareAcousticEchoCanceler(useHwAec)
            .setUseHardwareNoiseSuppressor(useHwNs)
            .setAudioRecordErrorCallback(object : JavaAudioDeviceModule.AudioRecordErrorCallback {
                override fun onWebRtcAudioRecordInitError(errorMessage: String) {
                    Log.w(TAG, "AudioRecord init error: $errorMessage")
                    _audioDetail.value = "تعذر تهيئة المايكروفون"
                }

                override fun onWebRtcAudioRecordStartError(
                    errorCode: JavaAudioDeviceModule.AudioRecordStartErrorCode,
                    errorMessage: String
                ) {
                    Log.w(TAG, "AudioRecord start error ($errorCode): $errorMessage")
                    _audioDetail.value = "تعذر تشغيل المايكروفون"
                }

                override fun onWebRtcAudioRecordError(errorMessage: String) {
                    Log.w(TAG, "AudioRecord error: $errorMessage")
                }
            })
            .setAudioTrackErrorCallback(object : JavaAudioDeviceModule.AudioTrackErrorCallback {
                override fun onWebRtcAudioTrackInitError(errorMessage: String) {
                    Log.w(TAG, "AudioTrack init error: $errorMessage")
                    _audioDetail.value = "تعذر تهيئة سماعة المكالمة"
                }

                override fun onWebRtcAudioTrackStartError(
                    errorCode: JavaAudioDeviceModule.AudioTrackStartErrorCode,
                    errorMessage: String
                ) {
                    Log.w(TAG, "AudioTrack start error ($errorCode): $errorMessage")
                    _audioDetail.value = "تعذر تشغيل سماعة المكالمة"
                }

                override fun onWebRtcAudioTrackError(errorMessage: String) {
                    Log.w(TAG, "AudioTrack error: $errorMessage")
                }
            })
            .createAudioDeviceModule()
        audioDeviceModule = adm

        return PeerConnectionFactory.builder()
            .setAudioDeviceModule(adm)
            .createPeerConnectionFactory()
            .also { factory = it }
    }

    fun startCall(
        context: Context,
        db: FirebaseFirestore,
        callId: String,
        myUid: String,
        isCaller: Boolean,
        participantUids: List<String>,
        forceReconnect: Boolean = false
    ) {
        val appContext = context.applicationContext
        if (!forceReconnect && _activeCallId.value == callId && (peerConnection != null || FirestoreVoiceRelay.isRunning)) {
            return
        }
        if (callId.isBlank() || myUid.isBlank() || participantUids.size != 2) {
            Log.w(TAG, "Invalid call parameters for WebRTC")
            return
        }

        // Stop any existing peer connection cleanly before starting a fresh one
        // Keep PeerConnectionFactory alive across calls to avoid native audio thread corruption
        stopCall(appContext)
        VoiceAudioEngine.stop(appContext)

        val token = synchronized(stateLock) {
            sessionToken += 1
            appContextRef = appContext
            currentDb = db
            currentUid = myUid
            currentParticipants = participantUids.sorted()
            isCallerRole = isCaller
            remoteDescriptionSet = false
            answerCreated = false
            offerCreated = false
            relayActive = false
            relayStartedForToken = -1
            pendingRemoteIce.clear()
            processedSignalIds.clear()
            sessionToken
        }

        _activeCallId.value = callId
        _isMuted.value = false
        _isSpeakerOn.value = true
        _audioDetail.value = ""

        configureAudioRouting(appContext, speakerOn = true)

        if (!hasMicPermission(appContext)) {
            _audioState.value = CallAudioState.NO_MIC_PERMISSION
            _audioDetail.value = "اضغط للسماح بصلاحية الميكروفون"
            Log.w(TAG, "RECORD_AUDIO denied; cannot start WebRTC microphone")
            return
        }

        _audioState.value = CallAudioState.CONNECTING
        _audioDetail.value = if (isCaller) "جاري الاتصال بالطرف الآخر..." else "جاري تجهيز الصوت..."

        try {
            val pcFactory = ensureFactory(appContext)
            val iceServers = listOf(
                PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
                PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
                PeerConnection.IceServer.builder("stun:stun2.l.google.com:19302").createIceServer(),
                PeerConnection.IceServer.builder("stun:stun3.l.google.com:19302").createIceServer(),
                PeerConnection.IceServer.builder("stun:stun4.l.google.com:19302").createIceServer(),
                PeerConnection.IceServer.builder("stun:stun.cloudflare.com:3478").createIceServer(),
                PeerConnection.IceServer.builder("stun:global.stun.twilio.com:3478").createIceServer()
            )
            val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
                sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
                bundlePolicy = PeerConnection.BundlePolicy.MAXBUNDLE
                rtcpMuxPolicy = PeerConnection.RtcpMuxPolicy.REQUIRE
                tcpCandidatePolicy = PeerConnection.TcpCandidatePolicy.ENABLED
                continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
                iceTransportsType = PeerConnection.IceTransportsType.ALL
                iceCandidatePoolSize = 4
            }

            val pc = pcFactory.createPeerConnection(rtcConfig, createPeerObserver(callId, token))
            if (pc == null) {
                _audioState.value = CallAudioState.FAILED
                _audioDetail.value = "تعذر إنشاء اتصال الصوت"
                return
            }
            peerConnection = pc

            val audioConstraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googHighpassFilter", "true"))
            }
            val audioSource = pcFactory.createAudioSource(audioConstraints)
            val audioTrack = pcFactory.createAudioTrack(TRACK_ID, audioSource)
            audioTrack.setEnabled(true)
            audioTrack.setVolume(1.0)
            localAudioSource = audioSource
            localAudioTrack = audioTrack
            val sender = pc.addTrack(audioTrack, listOf(STREAM_ID))
            Log.d(TAG, "Local audio track added, sender=${sender?.id()}")

            // Ensure audio transceiver is strictly send+receive
            pc.transceivers.firstOrNull()?.let { tr ->
                runCatching { tr.direction = RtpTransceiver.RtpTransceiverDirection.SEND_RECV }
            }

            // Start listening for peer SDP/ICE signals BEFORE creating offer
            listenToSignals(db, callId, myUid, token)

            if (isCaller) {
                createAndSendOffer(callId, pc, token)
            }

            connectTimeoutJob?.cancel()
            connectTimeoutJob = engineScope.launch {
                delay(7_000L)
                if (token == sessionToken && _audioState.value != CallAudioState.CONNECTED && !relayActive) {
                    Log.d(TAG, "Direct WebRTC did not connect in 7s; switching seamlessly to internet voice relay")
                    switchToInternetRelay(callId, token, notifyPeer = true)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "WebRTC init error, falling back to internet voice relay: ${e.message}", e)
            switchToInternetRelay(callId, token, notifyPeer = true)
        }
    }

    private fun switchToInternetRelay(callId: String, token: Int, notifyPeer: Boolean) {
        val (ctx, db, uid, participants) = synchronized(stateLock) {
            if (token != sessionToken || relayStartedForToken == token) return
            relayStartedForToken = token
            relayActive = true
            listOf(appContextRef, currentDb, currentUid, currentParticipants)
        }
        val appContext = ctx as? Context ?: return
        val firestore = db as? FirebaseFirestore ?: return
        val myUid = uid as? String ?: return
        @Suppress("UNCHECKED_CAST")
        val participantUids = participants as? List<String> ?: return
        if (myUid.isBlank() || participantUids.size != 2) return

        connectTimeoutJob?.cancel()
        connectTimeoutJob = null

        if (notifyPeer) {
            writeSignal(
                callId = callId,
                payload = mapOf(
                    "senderId" to myUid,
                    "type" to "relay",
                    "participantUids" to participantUids,
                    "createdAt" to FieldValue.serverTimestamp()
                ),
                ignoreFailure = true
            )
        }

        // Release WebRTC mic & speaker cleanly BEFORE starting FirestoreVoiceRelay
        signalListener?.remove()
        signalListener = null
        releasePeerConnectionOnly()

        engineScope.launch {
            if (token != sessionToken) return@launch
            _audioState.value = CallAudioState.CONNECTING
            _audioDetail.value = "جاري الاتصال عبر الإنترنت..."
            FirestoreVoiceRelay.start(
                context = appContext,
                db = firestore,
                callId = callId,
                myUid = myUid,
                participantUids = participantUids,
                initialMuted = _isMuted.value,
                initialSpeakerOn = _isSpeakerOn.value,
                onStatus = { connected, detail ->
                    engineScope.launch {
                        if (token != sessionToken) return@launch
                        if (connected) {
                            _audioState.value = CallAudioState.CONNECTED
                            _audioDetail.value = detail
                        } else {
                            _audioState.value = CallAudioState.FAILED
                            _audioDetail.value = detail
                        }
                    }
                }
            )
        }
    }

    private fun releasePeerConnectionOnly() {
        try {
            localAudioTrack?.setEnabled(false)
            localAudioTrack?.dispose()
        } catch (_: Exception) {
        }
        localAudioTrack = null

        try {
            localAudioSource?.dispose()
        } catch (_: Exception) {
        }
        localAudioSource = null

        try {
            peerConnection?.close()
            peerConnection?.dispose()
        } catch (_: Exception) {
        }
        peerConnection = null
    }

    fun setMuted(muted: Boolean) {
        _isMuted.value = muted
        localAudioTrack?.setEnabled(!muted)
        FirestoreVoiceRelay.setMuted(muted)
    }

    fun setSpeakerphone(context: Context, enabled: Boolean) {
        _isSpeakerOn.value = enabled
        if (FirestoreVoiceRelay.isRunning) {
            FirestoreVoiceRelay.setSpeakerphone(context.applicationContext, enabled)
        } else {
            configureAudioRouting(context.applicationContext, speakerOn = enabled)
        }
    }

    fun stopCall(context: Context? = appContextRef) {
        connectTimeoutJob?.cancel()
        connectTimeoutJob = null

        signalListener?.remove()
        signalListener = null

        synchronized(stateLock) {
            sessionToken += 1
            remoteDescriptionSet = false
            answerCreated = false
            offerCreated = false
            relayActive = false
            relayStartedForToken = -1
            pendingRemoteIce.clear()
            processedSignalIds.clear()
        }

        FirestoreVoiceRelay.stop(context)
        releasePeerConnectionOnly()

        _activeCallId.value = null
        _isMuted.value = false
        _audioState.value = CallAudioState.IDLE
        _audioDetail.value = ""

        context?.let { restoreAudioRouting(it.applicationContext) }
    }

    private fun createPeerObserver(callId: String, token: Int): PeerConnection.Observer =
        object : PeerConnection.Observer {
            override fun onSignalingChange(state: PeerConnection.SignalingState?) {
                Log.d(TAG, "Signaling state: $state")
            }

            override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
                Log.d(TAG, "ICE connection state: $state")
                engineScope.launch {
                    if (token != sessionToken) return@launch
                    when (state) {
                        PeerConnection.IceConnectionState.CONNECTED,
                        PeerConnection.IceConnectionState.COMPLETED -> {
                            connectTimeoutJob?.cancel()
                            _audioState.value = CallAudioState.CONNECTED
                            _audioDetail.value = ""
                            appContextRef?.let { configureAudioRouting(it, _isSpeakerOn.value) }
                        }
                        PeerConnection.IceConnectionState.DISCONNECTED -> {
                            if (!relayActive) {
                                _audioState.value = CallAudioState.RECONNECTING
                                _audioDetail.value = "جاري تثبيت الصوت..."
                            }
                        }
                        PeerConnection.IceConnectionState.FAILED -> {
                            connectTimeoutJob?.cancel()
                            Log.d(TAG, "ICE FAILED; switching seamlessly to internet voice relay")
                            switchToInternetRelay(callId, token, notifyPeer = true)
                        }
                        PeerConnection.IceConnectionState.CHECKING -> {
                            if (_audioState.value != CallAudioState.CONNECTED && !relayActive) {
                                _audioState.value = CallAudioState.CONNECTING
                                _audioDetail.value = "جاري الاتصال بالصوت..."
                            }
                        }
                        else -> Unit
                    }
                }
            }

            override fun onIceConnectionReceivingChange(receiving: Boolean) {}
            override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) {
                Log.d(TAG, "ICE gathering state: $state")
            }

            override fun onIceCandidate(candidate: IceCandidate?) {
                if (candidate == null || token != sessionToken) return
                writeSignal(
                    callId = callId,
                    payload = mapOf(
                        "senderId" to currentUid,
                        "type" to "ice",
                        "candidate" to candidate.sdp,
                        "sdpMid" to (candidate.sdpMid ?: "0"),
                        "sdpMLineIndex" to candidate.sdpMLineIndex,
                        "participantUids" to currentParticipants,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}
            override fun onAddStream(stream: MediaStream?) {}
            override fun onRemoveStream(stream: MediaStream?) {}
            override fun onDataChannel(channel: DataChannel?) {}
            override fun onRenegotiationNeeded() {}

            override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {
                val track = receiver?.track()
                if (track is AudioTrack) {
                    track.setEnabled(true)
                    track.setVolume(1.5)
                    Log.d(TAG, "Remote audio track enabled via onAddTrack: ${track.id()}")
                }
            }

            override fun onTrack(transceiver: RtpTransceiver?) {
                val track = transceiver?.receiver?.track()
                if (track is AudioTrack) {
                    track.setEnabled(true)
                    track.setVolume(1.5)
                    Log.d(TAG, "Remote audio track enabled via onTrack: ${track.id()}")
                }
            }
        }

    private fun createAndSendOffer(callId: String, pc: PeerConnection, token: Int) {
        synchronized(stateLock) {
            if (offerCreated || token != sessionToken) return
            offerCreated = true
        }
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "false"))
        }
        pc.createOffer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(desc: SessionDescription?) {
                if (desc == null || token != sessionToken) return
                pc.setLocalDescription(object : SimpleSdpObserver() {
                    override fun onSetSuccess() {
                        if (token != sessionToken) return
                        engineScope.launch {
                            _audioDetail.value = "بانتظار رد الطرف الآخر صوتياً..."
                        }
                        writeSignal(
                            callId = callId,
                            payload = mapOf(
                                "senderId" to currentUid,
                                "type" to "offer",
                                "sdp" to desc.description,
                                "participantUids" to currentParticipants,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }

                    override fun onSetFailure(error: String?) {
                        Log.w(TAG, "setLocalDescription(offer) failed: $error")
                    }
                }, desc)
            }

            override fun onCreateFailure(error: String?) {
                Log.w(TAG, "createOffer failed: $error")
                synchronized(stateLock) { offerCreated = false }
                engineScope.launch {
                    if (token == sessionToken) {
                        switchToInternetRelay(callId, token, notifyPeer = true)
                    }
                }
            }
        }, constraints)
    }

    private fun createAndSendAnswer(callId: String, pc: PeerConnection, token: Int) {
        synchronized(stateLock) {
            if (answerCreated || token != sessionToken) return
            answerCreated = true
        }
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "false"))
        }
        pc.createAnswer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(desc: SessionDescription?) {
                if (desc == null || token != sessionToken) return
                pc.setLocalDescription(object : SimpleSdpObserver() {
                    override fun onSetSuccess() {
                        if (token != sessionToken) return
                        writeSignal(
                            callId = callId,
                            payload = mapOf(
                                "senderId" to currentUid,
                                "type" to "answer",
                                "sdp" to desc.description,
                                "participantUids" to currentParticipants,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }

                    override fun onSetFailure(error: String?) {
                        Log.w(TAG, "setLocalDescription(answer) failed: $error")
                    }
                }, desc)
            }

            override fun onCreateFailure(error: String?) {
                Log.w(TAG, "createAnswer failed: $error")
                synchronized(stateLock) { answerCreated = false }
                engineScope.launch {
                    if (token == sessionToken) {
                        switchToInternetRelay(callId, token, notifyPeer = true)
                    }
                }
            }
        }, constraints)
    }

    private fun listenToSignals(db: FirebaseFirestore, callId: String, myUid: String, token: Int) {
        signalListener?.remove()
        signalListener = db.collection("calls").document(callId)
            .collection("rtc_signals")
            .whereArrayContains("participantUids", myUid)
            .addSnapshotListener { snapshot, error ->
                if (token != sessionToken) return@addSnapshotListener
                if (error != null) {
                    Log.w(TAG, "RTC signal listener error: ${error.message}")
                    switchToInternetRelay(callId, token, notifyPeer = false)
                    return@addSnapshotListener
                }
                val pc = peerConnection ?: return@addSnapshotListener
                snapshot?.documents.orEmpty().forEach { doc ->
                    val shouldProcess = synchronized(stateLock) { processedSignalIds.add(doc.id) }
                    if (!shouldProcess) return@forEach
                    val senderId = doc.getString("senderId").orEmpty()
                    if (senderId.isBlank() || senderId == myUid) return@forEach
                    val type = doc.getString("type").orEmpty()
                    Log.d(TAG, "Received RTC signal: type=$type from=$senderId")
                    when (type) {
                        "offer" -> if (!isCallerRole) {
                            val sdp = doc.getString("sdp").orEmpty()
                            if (sdp.isNotBlank()) {
                                val remote = SessionDescription(SessionDescription.Type.OFFER, sdp)
                                pc.setRemoteDescription(object : SimpleSdpObserver() {
                                    override fun onSetSuccess() {
                                        if (token != sessionToken) return
                                        drainPendingIce(pc, markRemoteSet = true)
                                        createAndSendAnswer(callId, pc, token)
                                    }

                                    override fun onSetFailure(err: String?) {
                                        Log.w(TAG, "setRemoteDescription(offer) failed: $err")
                                    }
                                }, remote)
                            }
                        }

                        "answer" -> if (isCallerRole) {
                            val sdp = doc.getString("sdp").orEmpty()
                            if (sdp.isNotBlank()) {
                                val remote = SessionDescription(SessionDescription.Type.ANSWER, sdp)
                                pc.setRemoteDescription(object : SimpleSdpObserver() {
                                    override fun onSetSuccess() {
                                        if (token != sessionToken) return
                                        drainPendingIce(pc, markRemoteSet = true)
                                    }

                                    override fun onSetFailure(err: String?) {
                                        Log.w(TAG, "setRemoteDescription(answer) failed: $err")
                                    }
                                }, remote)
                            }
                        }

                        "ice" -> {
                            val candidateStr = doc.getString("candidate").orEmpty()
                            val sdpMid = doc.getString("sdpMid").orEmpty()
                            val sdpMLineIndex = (doc.getLong("sdpMLineIndex") ?: 0L).toInt()
                            if (candidateStr.isNotBlank()) {
                                val ice = IceCandidate(sdpMid, sdpMLineIndex, candidateStr)
                                val ready = synchronized(stateLock) {
                                    if (remoteDescriptionSet) true
                                    else {
                                        pendingRemoteIce.add(ice)
                                        false
                                    }
                                }
                                if (ready) {
                                    pc.addIceCandidate(ice)
                                }
                            }
                        }

                        "relay" -> {
                            Log.d(TAG, "Peer switched to internet voice relay; switching immediately")
                            switchToInternetRelay(callId, token, notifyPeer = false)
                            return@addSnapshotListener
                        }
                    }
                }
            }
    }

    private fun drainPendingIce(pc: PeerConnection, markRemoteSet: Boolean = false) {
        val copy = synchronized(stateLock) {
            if (markRemoteSet) remoteDescriptionSet = true
            val list = pendingRemoteIce.toList()
            pendingRemoteIce.clear()
            list
        }
        copy.forEach { pc.addIceCandidate(it) }
    }

    private fun writeSignal(callId: String, payload: Map<String, Any>, ignoreFailure: Boolean = false) {
        val db = currentDb ?: return
        val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
        val id = "sig_" + (1..14).map { chars[Random.nextInt(chars.length)] }.joinToString("")
        db.collection("calls").document(callId)
            .collection("rtc_signals").document(id)
            .set(payload)
            .addOnFailureListener { e ->
                Log.w(TAG, "Failed writing RTC signal (${payload["type"]}): ${e.message}")
                if (!ignoreFailure && !relayActive) {
                    engineScope.launch {
                        _audioState.value = CallAudioState.FAILED
                        _audioDetail.value = "تعذر الاتصال بالصوت — اضغط إعادة الاتصال"
                    }
                }
            }
    }

    @Suppress("DEPRECATION")
    private fun configureAudioRouting(context: Context, speakerOn: Boolean) {
        try {
            val am = context.getSystemService(AudioManager::class.java) ?: return
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(attrs)
                    .setAcceptsDelayedFocusGain(false)
                    .build()
                audioFocusRequest = req
                am.requestAudioFocus(req)
            } else {
                am.requestAudioFocus(null, AudioManager.STREAM_VOICE_CALL, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val targetType = if (speakerOn) {
                    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                } else {
                    AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                }
                val device = am.availableCommunicationDevices.firstOrNull { it.type == targetType }
                val applied = if (device != null) am.setCommunicationDevice(device) else false
                if (!applied) {
                    am.isSpeakerphoneOn = speakerOn
                }
            } else {
                am.isSpeakerphoneOn = speakerOn
            }
        } catch (e: Exception) {
            Log.w(TAG, "Audio routing config failed: ${e.message}")
        }
    }

    @Suppress("DEPRECATION")
    private fun restoreAudioRouting(context: Context) {
        try {
            val am = context.getSystemService(AudioManager::class.java) ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                am.clearCommunicationDevice()
            } else {
                am.isSpeakerphoneOn = false
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
                audioFocusRequest = null
            } else {
                am.abandonAudioFocus(null)
            }
            am.mode = AudioManager.MODE_NORMAL
        } catch (_: Exception) {
        }
    }

    private open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(desc: SessionDescription?) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(error: String?) {}
        override fun onSetFailure(error: String?) {}
    }
}
