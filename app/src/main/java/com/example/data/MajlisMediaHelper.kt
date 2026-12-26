package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Base64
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

/**
 * Compact device-side recorder/player and zero-permission Photo/File encoder.
 * Outputs stay well under Firestore's 1MB document limit (max ~240KB Base64).
 */
object MajlisMediaHelper {
    const val MAX_BASE64_LEN = 250_000
    private const val MAX_IMAGE_DIM = 560
    private const val MAX_RAW_FILE_BYTES = 160_000

    fun decodeImageBitmap(base64: String): Bitmap? = runCatching {
        if (base64.isBlank()) return null
        val bytes = Base64.decode(base64, Base64.NO_WRAP)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()

    fun isMeteredNetwork(context: Context): Boolean = runCatching {
        val cm = context.getSystemService(android.net.ConnectivityManager::class.java)
        cm?.isActiveNetworkMetered == true
    }.getOrDefault(false)

    suspend fun encodePickedImage(
        context: Context,
        uri: Uri,
        dataSaverEnabled: Boolean = false
    ): Result<EncodedMediaPayload> =
        withContext(Dispatchers.IO) {
            runCatching {
                val input = context.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("تعذر قراءة الصورة")
                val raw = input.use { it.readBytes() }
                val decoded = BitmapFactory.decodeByteArray(raw, 0, raw.size)
                    ?: throw IllegalStateException("ملف الصورة غير مدعوم")

                val compact = dataSaverEnabled && isMeteredNetwork(context)
                val maxDim = if (compact) 340 else MAX_IMAGE_DIM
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

                var quality = if (compact) 46 else 68
                var encoded = ""
                val out = ByteArrayOutputStream()
                while (quality >= 22) {
                    out.reset()
                    resized.compress(Bitmap.CompressFormat.JPEG, quality, out)
                    encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                    if (encoded.length <= maxLen) break
                    quality -= 12
                }
                if (resized !== decoded) resized.recycle()
                decoded.recycle()

                require(encoded.length <= MAX_BASE64_LEN) {
                    "الصورة كبيرة جداً — اختر صورة أصغر أو أرسل رابطها"
                }
                EncodedMediaPayload(
                    base64 = encoded,
                    mime = "image/jpeg",
                    name = queryDisplayName(context, uri) ?: "صورة.jpg"
                )
            }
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

    fun start(): Result<Unit> = runCatching {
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
            setMaxDuration(30_000)
            setOutputFile(file.absolutePath)
            prepare()
            start()
        }
        recorder = rec
        outputFile = file
        startedAtMs = System.currentTimeMillis()
    }

    fun stopAndEncode(): Result<EncodedMediaPayload> = runCatching {
        val rec = recorder ?: throw IllegalStateException("التسجيل غير نشط")
        val file = outputFile ?: throw IllegalStateException("ملف التسجيل مفقود")
        val durationSec = ((System.currentTimeMillis() - startedAtMs) / 1000L).coerceIn(1L, 30L)
        runCatching { rec.stop() }
        rec.release()
        recorder = null
        outputFile = null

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
    }
}

object VoiceNotePlayer {
    private var player: MediaPlayer? = null
    private var tempFile: File? = null
    private var progressJob: Job? = null

    private val _playingId = MutableStateFlow<String?>(null)
    val playingId = _playingId.asStateFlow()

    private val _progress = MutableStateFlow(0f)
    val progress = _progress.asStateFlow()

    fun togglePlay(
        context: Context,
        scope: CoroutineScope,
        messageId: String,
        base64: String
    ) {
        if (_playingId.value == messageId) {
            stop()
            return
        }
        stop()
        runCatching {
            val bytes = Base64.decode(base64, Base64.NO_WRAP)
            val file = File(context.cacheDir, "play_${messageId.hashCode()}.m4a")
            FileOutputStream(file).use { it.write(bytes) }
            tempFile = file

            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
                setOnCompletionListener { stop() }
                start()
            }
            player = mp
            _playingId.value = messageId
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
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        runCatching { tempFile?.delete() }
        tempFile = null
        _playingId.value = null
        _progress.value = 0f
    }
}
