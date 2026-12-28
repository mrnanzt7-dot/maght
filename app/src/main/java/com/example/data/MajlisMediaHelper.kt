package com.example.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.PlaybackParams
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Base64
import android.util.LruCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

data class EncodedMediaPayload(
    val base64: String,
    val mime: String,
    val name: String,
    val durationSec: Long = 0L
)

data class PlayingVoiceMeta(
    val messageId: String,
    val senderName: String,
    val durationSec: Long,
    val base64: String
)

data class QueuedVoiceNote(
    val messageId: String,
    val senderName: String,
    val durationSec: Long,
    val base64: String
)

/**
 * Compact device-side recorder/player and zero-permission Photo/File encoder.
 * Outputs stay well under Firestore's 1MB document limit (max ~240KB Base64).
 */
object MajlisMediaHelper {
    const val MAX_BASE64_LEN = 250_000
    private const val MAX_IMAGE_DIM = 560
    private const val MAX_IMAGE_DIM_HD = 1024
    private const val MAX_RAW_FILE_BYTES = 160_000

    private val bitmapCache = object : LruCache<Int, Bitmap>(28) {}

    fun decodeImageBitmap(base64: String): Bitmap? = runCatching {
        if (base64.isBlank()) return null
        val key = base64.hashCode() xor base64.length
        bitmapCache.get(key)?.takeIf { !it.isRecycled }?.let { return it }
        val bytes = Base64.decode(base64, Base64.NO_WRAP)
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        if (bmp != null) bitmapCache.put(key, bmp)
        bmp
    }.getOrNull()

    fun isMeteredNetwork(context: Context): Boolean = runCatching {
        val cm = context.getSystemService(android.net.ConnectivityManager::class.java)
        cm?.isActiveNetworkMetered == true
    }.getOrDefault(false)

    suspend fun encodePickedImage(
        context: Context,
        uri: Uri,
        dataSaverEnabled: Boolean = false,
        hd: Boolean = false
    ): Result<EncodedMediaPayload> =
        withContext(Dispatchers.IO) {
            runCatching {
                val input = context.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("تعذر قراءة الصورة")
                val raw = input.use { it.readBytes() }
                val decoded = BitmapFactory.decodeByteArray(raw, 0, raw.size)
                    ?: throw IllegalStateException("ملف الصورة غير مدعوم")
                val payload = encodeBitmapInternal(
                    context = context,
                    decoded = decoded,
                    name = queryDisplayName(context, uri) ?: "صورة.jpg",
                    dataSaverEnabled = dataSaverEnabled,
                    hd = hd
                )
                decoded.recycle()
                payload
            }
        }

    suspend fun encodeBitmapPayload(
        context: Context,
        bitmap: Bitmap,
        name: String = "صورة.jpg",
        dataSaverEnabled: Boolean = false,
        hd: Boolean = false
    ): Result<EncodedMediaPayload> =
        withContext(Dispatchers.IO) {
            runCatching {
                encodeBitmapInternal(
                    context = context,
                    decoded = bitmap,
                    name = name,
                    dataSaverEnabled = dataSaverEnabled,
                    hd = hd
                )
            }
        }

    private fun encodeBitmapInternal(
        context: Context,
        decoded: Bitmap,
        name: String,
        dataSaverEnabled: Boolean,
        hd: Boolean
    ): EncodedMediaPayload {
        val compact = !hd && dataSaverEnabled && isMeteredNetwork(context)
        val maxDim = when {
            hd -> MAX_IMAGE_DIM_HD
            compact -> 340
            else -> MAX_IMAGE_DIM
        }
        val maxLen = if (compact) 95_000 else MAX_BASE64_LEN

        val scale = minOf(
            1f,
            maxDim.toFloat() / maxOf(decoded.width, decoded.height).coerceAtLeast(1)
        )
        val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
        val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
        val resized = if (scale < 1f) {
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
        } else decoded

        var quality = when {
            hd -> 84
            compact -> 46
            else -> 68
        }
        var encoded = ""
        val out = ByteArrayOutputStream()
        while (quality >= 20) {
            out.reset()
            resized.compress(Bitmap.CompressFormat.JPEG, quality, out)
            encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            if (encoded.length <= maxLen) break
            quality -= 10
        }
        if (resized !== decoded) resized.recycle()

        require(encoded.length <= MAX_BASE64_LEN) {
            "الصورة كبيرة جداً — اختر صورة أصغر أو أرسل رابطها"
        }
        return EncodedMediaPayload(
            base64 = encoded,
            mime = "image/jpeg",
            name = name
        )
    }

    /** Zero-permission save into dedicated Pictures/Majlis gallery album (Android 10+). */
    fun saveBitmapToMajlisAlbum(context: Context, bitmap: Bitmap): Result<Uri> = runCatching {
        val fileName = "Majlis_${System.currentTimeMillis()}.jpg"
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Majlis")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("تعذر حفظ الصورة في المعرض")
        resolver.openOutputStream(uri)?.use { out ->
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)) {
                throw IllegalStateException("فشل ضغط الصورة")
            }
        } ?: throw IllegalStateException("تعذر فتح مسار الحفظ")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        uri
    }

    suspend fun encodePickedFile(context: Context, uri: Uri): Result<EncodedMediaPayload> =
        withContext(Dispatchers.IO) {
            runCatching {
                val name = queryDisplayName(context, uri) ?: "ملف"
                val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
                val input = context.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("تعذر قراءة الملف")
                val bytes = input.use { it.readBytes() }
                require(bytes.size <= MAX_RAW_FILE_BYTES) {
                    "حجم الملف يتجاوز 150 كيلوبايت — للملفات والفيديوهات الكبيرة شارك رابط Drive أو Cloudinary"
                }
                val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
                EncodedMediaPayload(
                    base64 = encoded,
                    mime = mime.take(80),
                    name = name.take(120)
                )
            }
        }

    fun writeTempAndShareFile(context: Context, base64: String, fileName: String, mime: String): File? =
        runCatching {
            val bytes = Base64.decode(base64, Base64.NO_WRAP)
            val safeName = fileName.replace(Regex("[^a-zA-Z0-9._\\-\\u0600-\\u06FF ]"), "_").ifBlank { "file" }
            val dir = File(context.cacheDir, "shared_media").apply { mkdirs() }
            val file = File(dir, safeName)
            FileOutputStream(file).use { it.write(bytes) }
            file
        }.getOrNull()

    private fun queryDisplayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }.getOrNull()
}

class VoiceNoteRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtMs: Long = 0L
    private var pausedAtMs: Long = 0L
    private var pausedTotalMs: Long = 0L

    private val _isPaused = MutableStateFlow(false)
    val isPaused = _isPaused.asStateFlow()

    val isActive: Boolean get() = recorder != null

    fun currentAmplitudeNormalized(): Float = runCatching {
        val amp = recorder?.maxAmplitude ?: 0
        (amp / 22_000f).coerceIn(0.08f, 1f)
    }.getOrDefault(0.1f)

    fun start(maxDurationMs: Int = 30_000): Result<Unit> = runCatching {
        stopAndDiscard()
        val file = File(context.cacheDir, "vn_${System.currentTimeMillis()}.m4a")
        val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        rec.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioSamplingRate(16_000)
            setAudioChannels(1)
            setAudioEncodingBitRate(24_000)
            setMaxDuration(maxDurationMs)
            setOutputFile(file.absolutePath)
            prepare()
            start()
        }
        recorder = rec
        outputFile = file
        startedAtMs = System.currentTimeMillis()
        pausedAtMs = 0L
        pausedTotalMs = 0L
        _isPaused.value = false
    }

    fun togglePause(): Boolean {
        val rec = recorder ?: return false
        return if (!_isPaused.value) {
            runCatching {
                rec.pause()
                pausedAtMs = System.currentTimeMillis()
                _isPaused.value = true
                true
            }.getOrDefault(false)
        } else {
            runCatching {
                rec.resume()
                if (pausedAtMs > 0L) pausedTotalMs += (System.currentTimeMillis() - pausedAtMs)
                pausedAtMs = 0L
                _isPaused.value = false
                true
            }.getOrDefault(false)
        }
    }

    fun stopAndEncode(): Result<EncodedMediaPayload> = runCatching {
        val rec = recorder ?: throw IllegalStateException("التسجيل غير نشط")
        val file = outputFile ?: throw IllegalStateException("ملف التسجيل مفقود")
        val endMs = if (_isPaused.value && pausedAtMs > 0L) pausedAtMs else System.currentTimeMillis()
        val durationSec = ((endMs - startedAtMs - pausedTotalMs) / 1000L).coerceIn(1L, 30L)
        runCatching { rec.stop() }
        rec.release()
        recorder = null
        outputFile = null
        _isPaused.value = false

        val bytes = file.readBytes()
        file.delete()
        require(bytes.isNotEmpty()) { "التسجيل قصير جداً" }
        val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
        require(encoded.length <= MajlisMediaHelper.MAX_BASE64_LEN) {
            "الرسالة الصوتية أطول من الحد المسموح (30 ثانية)"
        }
        EncodedMediaPayload(
            base64 = encoded,
            mime = "audio/mp4",
            name = "رسالة صوتية",
            durationSec = durationSec
        )
    }

    fun stopAndDiscard() {
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
        runCatching { outputFile?.delete() }
        outputFile = null
        _isPaused.value = false
    }
}

object VoiceNotePlayer {
    private var player: MediaPlayer? = null
    private var tempFile: File? = null
    private var progressJob: Job? = null
    private var nextQueue: List<QueuedVoiceNote> = emptyList()
    private var appContextRef: Context? = null
    private var scopeRef: CoroutineScope? = null

    private val _playingId = MutableStateFlow<String?>(null)
    val playingId = _playingId.asStateFlow()

    private val _playingMeta = MutableStateFlow<PlayingVoiceMeta?>(null)
    val playingMeta = _playingMeta.asStateFlow()

    private val _isPaused = MutableStateFlow(false)
    val isPaused = _isPaused.asStateFlow()

    private val _progress = MutableStateFlow(0f)
    val progress = _progress.asStateFlow()

    private val _speed = MutableStateFlow(1.0f)
    val speed = _speed.asStateFlow()

    fun cycleSpeed(): Float {
        val next = when {
            _speed.value < 1.25f -> 1.5f
            _speed.value < 1.75f -> 2.0f
            else -> 1.0f
        }
        setSpeed(next)
        return next
    }

    fun setSpeed(newSpeed: Float) {
        _speed.value = newSpeed
        runCatching {
            val mp = player ?: return@runCatching
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && mp.isPlaying) {
                mp.playbackParams = PlaybackParams().setSpeed(newSpeed)
            }
        }
    }

    fun togglePauseResume() {
        val mp = player ?: return
        if (_isPaused.value) {
            runCatching {
                mp.start()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    mp.playbackParams = PlaybackParams().setSpeed(_speed.value)
                }
                _isPaused.value = false
            }
        } else {
            runCatching {
                mp.pause()
                _isPaused.value = true
            }
        }
    }

    fun seekToSeconds(seconds: Long) {
        val mp = player ?: return
        runCatching {
            val targetMs = (seconds * 1000L).toInt().coerceIn(0, mp.duration.coerceAtLeast(1))
            mp.seekTo(targetMs)
            _progress.value = targetMs.toFloat() / mp.duration.coerceAtLeast(1).toFloat()
        }
    }

    fun togglePlay(
        context: Context,
        scope: CoroutineScope,
        messageId: String,
        base64: String,
        senderName: String = "رسالة صوتية",
        durationSec: Long = 0L,
        upcomingQueue: List<QueuedVoiceNote> = emptyList(),
        startAtSec: Long = 0L
    ) {
        if (_playingId.value == messageId) {
            togglePauseResume()
            return
        }
        stop()
        appContextRef = context.applicationContext
        scopeRef = scope
        nextQueue = upcomingQueue
        runCatching {
            val bytes = Base64.decode(base64, Base64.NO_WRAP)
            val file = File(context.cacheDir, "play_${messageId.hashCode()}.m4a")
            FileOutputStream(file).use { it.write(bytes) }
            tempFile = file

            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
                if (startAtSec > 0L) {
                    seekTo((startAtSec * 1000L).toInt().coerceIn(0, duration.coerceAtLeast(1)))
                }
                setOnCompletionListener {
                    val q = nextQueue
                    val ctx = appContextRef
                    val sc = scopeRef
                    if (q.isNotEmpty() && ctx != null && sc != null) {
                        val nxt = q.first()
                        togglePlay(ctx, sc, nxt.messageId, nxt.base64, nxt.senderName, nxt.durationSec, q.drop(1))
                    } else {
                        stop()
                    }
                }
                start()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && _speed.value != 1.0f) {
                    runCatching { playbackParams = PlaybackParams().setSpeed(_speed.value) }
                }
            }
            player = mp
            _playingId.value = messageId
            _playingMeta.value = PlayingVoiceMeta(messageId, senderName, durationSec, base64)
            _isPaused.value = false
            _progress.value = 0f

            progressJob = scope.launch(Dispatchers.Main) {
                while (isActive && player != null) {
                    val cur = runCatching { player?.currentPosition ?: 0 }.getOrDefault(0)
                    val total = runCatching { player?.duration ?: 1 }.getOrDefault(1).coerceAtLeast(1)
                    _progress.value = (cur.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    delay(120L)
                }
            }
        }.onFailure { stop() }
    }

    fun stop() {
        progressJob?.cancel()
        progressJob = null
        nextQueue = emptyList()
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        runCatching { tempFile?.delete() }
        tempFile = null
        _playingId.value = null
        _playingMeta.value = null
        _isPaused.value = false
        _progress.value = 0f
    }
}
