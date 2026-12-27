package com.example.calls

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import android.util.Base64
import android.util.Log
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

/**
 * Pure internet voice relay over Firestore using compressed 8kHz IMA-ADPCM (4-bit) audio
 * stored in a bounded 4-slot ring buffer per speaker. Automatically activates when direct
 * peer-to-peer WebRTC cannot punch through mobile carrier NAT or restrictive Wi-Fi routers,
 * so calls always carry live two-way audio with zero extra user setup.
 */
object FirestoreVoiceRelay {
    private const val TAG = "FirestoreVoiceRelay"
    private const val SAMPLE_RATE = 8000
    private const val FRAME_SAMPLES = 3200 // 400ms frames
    private const val RING_SLOTS = 4
    private const val VAD_THRESHOLD = 55 // low threshold so quiet voices always come through
    private const val VAD_HANGOVER_FRAMES = 2

    private val relayScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val stateLock = Any()

    @Volatile private var activeSessionToken: Int = 0
    @Volatile private var running: Boolean = false
    @Volatile private var isMuted: Boolean = false
    @Volatile private var isSpeakerOn: Boolean = true
    @Volatile private var lastPlayedSeq: Long = -1L

    private var captureJob: Job? = null
    private var signalListener: ListenerRegistration? = null
    private var audioRecord: AudioRecord? = null
    private var audioTrack: AudioTrack? = null
    private var aec: AcousticEchoCanceler? = null
    private var ns: NoiseSuppressor? = null
    private var agc: AutomaticGainControl? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var appContextRef: Context? = null
    private val seenSlotSeq = ConcurrentHashMap<String, Long>()

    val isRunning: Boolean
        get() = running

    @SuppressLint("MissingPermission")
    fun start(
        context: Context,
        db: FirebaseFirestore,
        callId: String,
        myUid: String,
        participantUids: List<String>,
        initialMuted: Boolean,
        initialSpeakerOn: Boolean,
        onStatus: (connected: Boolean, detail: String) -> Unit
    ) {
        stop(context)

        val appContext = context.applicationContext
        val sortedParticipants = participantUids.sorted()
        val token = synchronized(stateLock) {
            activeSessionToken += 1
            appContextRef = appContext
            running = true
            isMuted = initialMuted
            isSpeakerOn = initialSpeakerOn
            lastPlayedSeq = -1L
            seenSlotSeq.clear()
            activeSessionToken
        }

        configureAudioRouting(appContext, initialSpeakerOn)

        val track = createAudioTrack()
        if (track == null) {
            Log.w(TAG, "AudioTrack unavailable for voice relay")
            onStatus(false, "تعذر تشغيل سماعة المكالمة")
            return
        }
        audioTrack = track
        runCatching { track.play() }

        // Subscribe to peer audio ring-buffer slots
        signalListener = db.collection("calls").document(callId)
            .collection("audio_relay")
            .whereArrayContains("participantUids", myUid)
            .addSnapshotListener { snapshot, error ->
                if (token != activeSessionToken || !running) return@addSnapshotListener
                if (error != null) {
                    Log.w(TAG, "Audio relay listener error: ${error.message}")
                    onStatus(false, "تعذر الاتصال بقناة الصوت")
                    return@addSnapshotListener
                }
                val docs = snapshot?.documents.orEmpty()
                val remoteFrames = ArrayList<Pair<Long, String>>()
                for (doc in docs) {
                    val senderId = doc.getString("senderId").orEmpty()
                    if (senderId.isBlank() || senderId == myUid) continue
                    val seq = doc.getLong("seq") ?: continue
                    val prev = seenSlotSeq[doc.id]
                    if (prev != null && prev == seq) continue
                    seenSlotSeq[doc.id] = seq
                    val pcmB64 = doc.getString("pcm").orEmpty()
                    if (pcmB64.isBlank()) continue
                    if (seq > lastPlayedSeq) {
                        remoteFrames.add(seq to pcmB64)
                    }
                }
                if (remoteFrames.isNotEmpty()) {
                    remoteFrames.sortBy { it.first }
                    relayScope.launch {
                        for ((seq, encoded) in remoteFrames) {
                            if (token != activeSessionToken || !running) break
                            if (seq <= lastPlayedSeq) continue
                            lastPlayedSeq = seq
                            val decoded = runCatching {
                                val bytes = Base64.decode(encoded, Base64.NO_WRAP)
                                ImaAdpcm.decode(bytes)
                            }.getOrNull() ?: continue
                            val activeTrack = audioTrack ?: break
                            runCatching {
                                activeTrack.write(decoded, 0, decoded.size, AudioTrack.WRITE_BLOCKING)
                            }
                        }
                    }
                }
            }

        onStatus(true, "متصل عبر الإنترنت")

        // Start microphone capture loop
        captureJob = relayScope.launch {
            val minBuf = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            val bufferBytes = maxOf(minBuf, FRAME_SAMPLES * 2 * 2)
            val recorder = createAudioRecord(bufferBytes)
            if (recorder == null) {
                Log.w(TAG, "AudioRecord failed to initialize for voice relay")
                onStatus(false, "تعذر تشغيل الميكروفون")
                return@launch
            }
            audioRecord = recorder
            attachAudioEffects(recorder.audioSessionId)

            val pcmBuffer = ShortArray(FRAME_SAMPLES)
            var seq = System.currentTimeMillis()
            var slot = 0
            var hangover = 2 // always send first 2 frames to warm up audio path

            try {
                recorder.startRecording()
                while (isActive && token == activeSessionToken && running) {
                    var offset = 0
                    while (offset < FRAME_SAMPLES && isActive && token == activeSessionToken && running) {
                        val read = recorder.read(pcmBuffer, offset, FRAME_SAMPLES - offset)
                        if (read > 0) {
                            offset += read
                        } else if (read < 0) {
                            break
                        }
                    }
                    if (!isActive || token != activeSessionToken || !running || offset <= 0) continue
                    if (isMuted) continue

                    var sum = 0L
                    for (i in 0 until offset) {
                        sum += abs(pcmBuffer[i].toInt())
                    }
                    val avgAmp = sum / offset
                    val shouldSend = if (avgAmp >= VAD_THRESHOLD) {
                        hangover = VAD_HANGOVER_FRAMES
                        true
                    } else if (hangover > 0) {
                        hangover -= 1
                        true
                    } else {
                        false
                    }
                    if (!shouldSend) continue

                    val frame = if (offset == FRAME_SAMPLES) pcmBuffer else pcmBuffer.copyOf(offset)
                    val encoded = Base64.encodeToString(ImaAdpcm.encode(frame), Base64.NO_WRAP)
                    seq += 1L
                    val docId = "${myUid}_${slot % RING_SLOTS}"
                    slot += 1

                    db.collection("calls").document(callId)
                        .collection("audio_relay").document(docId)
                        .set(
                            mapOf(
                                "senderId" to myUid,
                                "participantUids" to sortedParticipants,
                                "seq" to seq,
                                "pcm" to encoded,
                                "sampleRate" to SAMPLE_RATE,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        )
                        .addOnFailureListener { e ->
                            Log.w(TAG, "Relay chunk write failed: ${e.message}")
                        }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Relay capture loop ended: ${e.message}")
            } finally {
                releaseRecorderOnly()
            }
        }
    }

    fun setMuted(muted: Boolean) {
        isMuted = muted
    }

    fun setSpeakerphone(context: Context, enabled: Boolean) {
        isSpeakerOn = enabled
        configureAudioRouting(context.applicationContext, enabled)
    }

    fun stop(context: Context? = appContextRef) {
        synchronized(stateLock) {
            activeSessionToken += 1
            running = false
            seenSlotSeq.clear()
        }
        captureJob?.cancel()
        captureJob = null
        signalListener?.remove()
        signalListener = null

        releaseRecorderOnly()

        try {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.stop()
            audioTrack?.release()
        } catch (_: Exception) {
        }
        audioTrack = null

        context?.let { restoreAudioRouting(it.applicationContext) }
    }

    @SuppressLint("MissingPermission")
    private fun createAudioRecord(bufferBytes: Int): AudioRecord? {
        val sources = listOf(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            MediaRecorder.AudioSource.MIC
        )
        for (source in sources) {
            val rec = try {
                AudioRecord(
                    source,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferBytes
                )
            } catch (e: Exception) {
                Log.w(TAG, "AudioRecord source $source failed: ${e.message}")
                null
            }
            if (rec != null && rec.state == AudioRecord.STATE_INITIALIZED) {
                return rec
            }
            rec?.release()
        }
        return null
    }

    private fun createAudioTrack(): AudioTrack? {
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val bufferBytes = maxOf(minBuf, FRAME_SAMPLES * 2 * 3)
        return try {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            val format = AudioFormat.Builder()
                .setSampleRate(SAMPLE_RATE)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(format)
                .setBufferSizeInBytes(bufferBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (e: Exception) {
            Log.w(TAG, "AudioTrack init failed: ${e.message}")
            null
        }
    }

    private fun attachAudioEffects(sessionId: Int) {
        runCatching {
            if (AcousticEchoCanceler.isAvailable()) {
                aec = AcousticEchoCanceler.create(sessionId)?.apply { enabled = true }
            }
        }
        runCatching {
            if (NoiseSuppressor.isAvailable()) {
                ns = NoiseSuppressor.create(sessionId)?.apply { enabled = true }
            }
        }
        runCatching {
            if (AutomaticGainControl.isAvailable()) {
                agc = AutomaticGainControl.create(sessionId)?.apply { enabled = true }
            }
        }
    }

    private fun releaseRecorderOnly() {
        runCatching { aec?.release() }; aec = null
        runCatching { ns?.release() }; ns = null
        runCatching { agc?.release() }; agc = null
        val rec = audioRecord
        audioRecord = null
        if (rec != null) {
            runCatching {
                if (rec.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    rec.stop()
                }
            }
            runCatching { rec.release() }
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
            Log.w(TAG, "Relay audio routing failed: ${e.message}")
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

    /**
     * Compact 4:1 IMA-ADPCM voice codec (16-bit PCM <-> 4-bit ADPCM + 4-byte frame header).
     */
    private object ImaAdpcm {
        private val INDEX_TABLE = intArrayOf(
            -1, -1, -1, -1, 2, 4, 6, 8,
            -1, -1, -1, -1, 2, 4, 6, 8
        )
        private val STEP_TABLE = intArrayOf(
            7, 8, 9, 10, 11, 12, 13, 14, 16, 17,
            19, 21, 23, 25, 28, 31, 34, 37, 41, 45,
            50, 55, 60, 66, 73, 80, 88, 97, 107, 118,
            130, 143, 157, 173, 190, 209, 230, 253, 279, 307,
            337, 371, 408, 449, 494, 544, 598, 658, 724, 796,
            876, 963, 1060, 1166, 1282, 1411, 1552, 1707, 1878, 2066,
            2272, 2499, 2749, 3024, 3327, 3660, 4026, 4428, 4871, 5358,
            5894, 6484, 7132, 7845, 8630, 9493, 10442, 11487, 12635, 13899,
            15289, 16818, 18500, 20350, 22385, 24623, 27086, 29794, 32767
        )

        fun encode(samples: ShortArray): ByteArray {
            if (samples.isEmpty()) return ByteArray(0)
            val dataLen = (samples.size + 1) / 2
            val out = ByteArray(4 + dataLen)
            var predictor = samples[0].toInt()
            var index = 0
            out[0] = (predictor and 0xFF).toByte()
            out[1] = ((predictor shr 8) and 0xFF).toByte()
            out[2] = index.toByte()
            out[3] = (samples.size and 0xFF).toByte() // unused reserved high bits; exact count derived from len

            var bytePos = 4
            var lowNibble = true
            var packed = 0
            for (i in samples.indices) {
                val sample = samples[i].toInt()
                var diff = sample - predictor
                var code = 0
                if (diff < 0) {
                    code = 8
                    diff = -diff
                }
                var step = STEP_TABLE[index]
                var tempStep = step
                if (diff >= tempStep) {
                    code = code or 4
                    diff -= tempStep
                }
                tempStep = tempStep shr 1
                if (diff >= tempStep) {
                    code = code or 2
                    diff -= tempStep
                }
                tempStep = tempStep shr 1
                if (diff >= tempStep) {
                    code = code or 1
                }

                var diffQ = step shr 3
                if ((code and 4) != 0) diffQ += step
                if ((code and 2) != 0) diffQ += step shr 1
                if ((code and 1) != 0) diffQ += step shr 2
                predictor += if ((code and 8) != 0) -diffQ else diffQ
                predictor = predictor.coerceIn(-32768, 32767)
                index = (index + INDEX_TABLE[code]).coerceIn(0, 88)

                if (lowNibble) {
                    packed = code and 0x0F
                    lowNibble = false
                } else {
                    out[bytePos++] = (packed or ((code and 0x0F) shl 4)).toByte()
                    lowNibble = true
                }
            }
            if (!lowNibble && bytePos < out.size) {
                out[bytePos] = packed.toByte()
            }
            return out
        }

        fun decode(data: ByteArray): ShortArray {
            if (data.size <= 4) return ShortArray(0)
            var predictor = (data[0].toInt() and 0xFF) or (data[1].toInt() shl 8)
            var index = data[2].toInt().coerceIn(0, 88)
            val totalSamples = (data.size - 4) * 2
            val out = ShortArray(totalSamples)
            var outIdx = 0
            for (i in 4 until data.size) {
                val b = data[i].toInt() and 0xFF
                for (shift in intArrayOf(0, 4)) {
                    val code = (b shr shift) and 0x0F
                    val step = STEP_TABLE[index]
                    var diffQ = step shr 3
                    if ((code and 4) != 0) diffQ += step
                    if ((code and 2) != 0) diffQ += step shr 1
                    if ((code and 1) != 0) diffQ += step shr 2
                    predictor += if ((code and 8) != 0) -diffQ else diffQ
                    predictor = predictor.coerceIn(-32768, 32767)
                    index = (index + INDEX_TABLE[code]).coerceIn(0, 88)
                    out[outIdx++] = predictor.toShort()
                }
            }
            return out
        }
    }
}
