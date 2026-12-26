package com.example.calls

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min

/**
 * Real Android microphone energy analyzer (AudioRecord) + AudioManager routing helper.
 * Drives live speaking rings and audio levels when RECORD_AUDIO permission is granted.
 */
object VoiceAudioEngine {
    private const val TAG = "VoiceAudioEngine"
    private const val SAMPLE_RATE = 16000

    private val _audioLevel = MutableStateFlow(0)
    val audioLevel = _audioLevel.asStateFlow()

    private val _speaking = MutableStateFlow(false)
    val speaking = _speaking.asStateFlow()

    private val _muted = MutableStateFlow(false)
    val muted = _muted.asStateFlow()

    private val _speakerOn = MutableStateFlow(true)
    val speakerOn = _speakerOn.asStateFlow()

    private var monitorJob: Job? = null
    private var audioRecord: AudioRecord? = null

    fun hasMicPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun setMuted(value: Boolean) {
        _muted.value = value
        if (value) {
            _audioLevel.value = 0
            _speaking.value = false
        }
    }

    @Suppress("DEPRECATION")
    fun setSpeakerphone(context: Context, enabled: Boolean) {
        _speakerOn.value = enabled
        try {
            val am = context.getSystemService(AudioManager::class.java) ?: return
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            am.isSpeakerphoneOn = enabled
        } catch (e: Exception) {
            Log.w(TAG, "Speakerphone toggle failed: ${e.message}")
        }
    }

    @SuppressLint("MissingPermission")
    fun start(context: Context, scope: CoroutineScope) {
        if (monitorJob?.isActive == true) return
        setSpeakerphone(context, _speakerOn.value)
        if (!hasMicPermission(context)) {
            Log.w(TAG, "RECORD_AUDIO not granted; mic level monitoring idle")
            return
        }

        monitorJob = scope.launch(Dispatchers.IO) {
            val minBuffer = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuffer <= 0) {
                Log.w(TAG, "AudioRecord buffer unavailable on this device")
                return@launch
            }
            val bufferSize = maxOf(minBuffer, 2048)
            val buffer = ShortArray(bufferSize / 2)

            val recorder = try {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize
                )
            } catch (e: Exception) {
                Log.w(TAG, "AudioRecord init failed: ${e.message}")
                null
            }

            if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder?.release()
                return@launch
            }

            audioRecord = recorder
            try {
                recorder.startRecording()
                while (isActive) {
                    if (_muted.value) {
                        _audioLevel.value = 0
                        _speaking.value = false
                        delay(160)
                        continue
                    }
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        var sum = 0.0
                        for (i in 0 until read) {
                            sum += abs(buffer[i].toDouble())
                        }
                        val avg = sum / read
                        val normalized = min(100, (avg / 24.0).toInt())
                        _audioLevel.value = normalized
                        _speaking.value = normalized >= 14
                    }
                    delay(120)
                }
            } catch (e: Exception) {
                Log.w(TAG, "AudioRecord read loop stopped: ${e.message}")
            } finally {
                try {
                    if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                        recorder.stop()
                    }
                } catch (_: Exception) {
                }
                recorder.release()
                audioRecord = null
                _audioLevel.value = 0
                _speaking.value = false
            }
        }
    }

    @Suppress("DEPRECATION")
    fun stop(context: Context) {
        monitorJob?.cancel()
        monitorJob = null
        _audioLevel.value = 0
        _speaking.value = false
        _muted.value = false
        try {
            val am = context.getSystemService(AudioManager::class.java)
            am?.isSpeakerphoneOn = false
            am?.mode = AudioManager.MODE_NORMAL
        } catch (_: Exception) {
        }
    }
}
