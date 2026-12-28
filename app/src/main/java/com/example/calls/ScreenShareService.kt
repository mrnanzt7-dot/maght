package com.example.calls

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.util.Base64
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Android 14+ compliant MediaProjection foreground service for live Screen Sharing during voice calls.
 * Captures frames on a dedicated background thread via VirtualDisplay + ImageReader, keeps a smooth
 * local preview, and streams compressed JPEG frames to Firestore `screen_frames/{uid}` so remote
 * room participants see the live screen even when the broadcaster switches to another app.
 */
class ScreenShareService : Service() {

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var captureThread: HandlerThread? = null
    private var bgHandler: Handler? = null

    private var lastPreviewMs = 0L
    private var lastUploadMs = 0L
    private var lastSampleHash = 0L
    private var frameSeq = 0L
    private val uploadInFlight = AtomicBoolean(false)
    private var stopping = false

    private var activeMajlisId = ""
    private var activeChannelId = ""
    private var activeUserId = ""
    private var activeDisplayName = ""
    private var activeMemberUids: List<String> = emptyList()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopProjectionAndSelf()
            return START_NOT_STICKY
        }

        ensureChannel(this)
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
            ?: Activity.RESULT_CANCELED
        val data: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent?.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra(EXTRA_RESULT_DATA)
        }

        activeMajlisId = intent?.getStringExtra(EXTRA_MAJLIS_ID).orEmpty()
        activeChannelId = intent?.getStringExtra(EXTRA_CHANNEL_ID).orEmpty()
        activeUserId = intent?.getStringExtra(EXTRA_USER_ID).orEmpty()
        activeDisplayName = intent?.getStringExtra(EXTRA_DISPLAY_NAME).orEmpty().ifBlank { "عضو مجلس" }.take(50)
        val passedMembers = intent?.getStringArrayListExtra(EXTRA_MEMBER_UIDS).orEmpty()
        activeMemberUids = (passedMembers + activeUserId)
            .filter { it.isNotBlank() }
            .distinct()
            .take(50)

        if (resultCode != Activity.RESULT_OK || data == null) {
            stopProjectionAndSelf()
            return START_NOT_STICKY
        }

        startCapture(resultCode, data)
        return START_NOT_STICKY
    }

    private fun startCapture(resultCode: Int, data: Intent) {
        stopping = false
        _uploadError.value = null
        _framesUploaded.value = 0L
        lastPreviewMs = 0L
        lastUploadMs = 0L
        lastSampleHash = 0L
        frameSeq = System.currentTimeMillis()
        uploadInFlight.set(false)

        val thread = HandlerThread("MajlisScreenShareThread").apply { start() }
        captureThread = thread
        val handler = Handler(thread.looper)
        bgHandler = handler

        val mpm = getSystemService(MediaProjectionManager::class.java) ?: run {
            stopProjectionAndSelf()
            return
        }
        val projection = mpm.getMediaProjection(resultCode, data) ?: run {
            stopProjectionAndSelf()
            return
        }
        mediaProjection = projection
        projection.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                stopProjectionAndSelf()
            }
        }, handler)

        val metrics = resources.displayMetrics
        val captureW = (metrics.widthPixels / 2).coerceIn(360, 720)
        val captureH = (metrics.heightPixels / 2).coerceIn(640, 1280)
        val dpi = metrics.densityDpi

        val reader = ImageReader.newInstance(captureW, captureH, PixelFormat.RGBA_8888, 2)
        imageReader = reader
        reader.setOnImageAvailableListener({ ir ->
            if (stopping) return@setOnImageAvailableListener
            val image = runCatching { ir.acquireLatestImage() }.getOrNull() ?: return@setOnImageAvailableListener
            var temp: Bitmap? = null
            var cropped: Bitmap? = null
            try {
                val now = System.currentTimeMillis()
                val needsPreview = now - lastPreviewMs >= PREVIEW_INTERVAL_MS
                val canUpload = canBroadcastToFirestore() &&
                    !uploadInFlight.get() &&
                    (now - lastUploadMs >= UPLOAD_INTERVAL_MS)
                if (!needsPreview && !canUpload) return@setOnImageAvailableListener

                val plane = image.planes[0]
                val buffer = plane.buffer
                buffer.rewind()
                val pixelStride = plane.pixelStride
                val rowStride = plane.rowStride
                val rowPadding = rowStride - pixelStride * image.width
                val bitmapWidth = image.width + rowPadding / pixelStride
                val raw = Bitmap.createBitmap(bitmapWidth, image.height, Bitmap.Config.ARGB_8888)
                temp = raw
                raw.copyPixelsFromBuffer(buffer)

                val frameBitmap = if (bitmapWidth != image.width) {
                    Bitmap.createBitmap(raw, 0, 0, image.width, image.height).also {
                        raw.recycle()
                        temp = null
                        cropped = it
                    }
                } else {
                    temp = null
                    cropped = raw
                    raw
                }

                if (needsPreview) {
                    lastPreviewMs = now
                    // Keep a separate copy for Compose preview so upload scaling never recycles it in-place
                    _previewFrame.value = frameBitmap.copy(Bitmap.Config.ARGB_8888, false)
                }

                if (canUpload) {
                    val sampleHash = computeSampleHash(frameBitmap)
                    val changed = sampleHash != lastSampleHash
                    val keepAliveDue = now - lastUploadMs >= KEEP_ALIVE_MS
                    if (lastUploadMs == 0L || changed || keepAliveDue) {
                        lastSampleHash = sampleHash
                        lastUploadMs = now
                        uploadFrameToFirestore(frameBitmap)
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Frame capture error: ${e.message}")
            } finally {
                cropped?.recycle()
                temp?.recycle()
                runCatching { image.close() }
            }
        }, handler)

        virtualDisplay = projection.createVirtualDisplay(
            "MajlisScreenShare",
            captureW,
            captureH,
            dpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader.surface,
            null,
            handler
        )
        _isSharing.value = true
    }

    private fun canBroadcastToFirestore(): Boolean =
        activeMajlisId.isNotBlank() &&
            activeChannelId.isNotBlank() &&
            activeUserId.isNotBlank() &&
            activeMemberUids.isNotEmpty()

    private fun computeSampleHash(bmp: Bitmap): Long {
        val w = bmp.width
        val h = bmp.height
        if (w <= 0 || h <= 0) return 0L
        var hash = (w.toLong() shl 32) xor h.toLong()
        val steps = 8
        for (yi in 1..steps) {
            val y = ((h - 1) * yi) / (steps + 1)
            for (xi in 1..steps) {
                val x = ((w - 1) * xi) / (steps + 1)
                hash = hash * 31L + bmp.getPixel(x, y).toLong()
            }
        }
        return hash
    }

    private fun uploadFrameToFirestore(source: Bitmap) {
        if (!uploadInFlight.compareAndSet(false, true)) return
        val encoded = encodeFrameSafely(source)
        if (encoded == null) {
            uploadInFlight.set(false)
            return
        }
        val (base64, outW, outH) = encoded
        val db = runCatching {
            FirebaseFirestore.getInstance(applicationContext.getString(R.string.firestore_database_id))
        }.getOrNull()
        if (db == null) {
            uploadInFlight.set(false)
            _uploadError.value = "تعذر الاتصال بخدمة البث"
            return
        }

        frameSeq += 1L
        val payload = mapOf(
            "userId" to activeUserId,
            "displayName" to activeDisplayName,
            "memberUids" to activeMemberUids,
            "frameBase64" to base64,
            "width" to outW,
            "height" to outH,
            "seq" to frameSeq,
            "updatedAt" to FieldValue.serverTimestamp()
        )

        db.collection("majlises").document(activeMajlisId)
            .collection("channels").document(activeChannelId)
            .collection("screen_frames").document(activeUserId)
            .set(payload)
            .addOnSuccessListener {
                uploadInFlight.set(false)
                _uploadError.value = null
                _framesUploaded.value = _framesUploaded.value + 1L
            }
            .addOnFailureListener { e ->
                uploadInFlight.set(false)
                Log.w(TAG, "Screen frame upload failed: ${e.message}")
                _uploadError.value = "تعذر إرسال إطار الشاشة للآخرين"
            }
    }

    private fun encodeFrameSafely(source: Bitmap): Triple<String, Int, Int>? {
        val maxSide = 760
        val maxWidth = 460
        var scaled: Bitmap? = null
        return try {
            var targetW = source.width
            var targetH = source.height
            if (targetW > maxWidth || targetH > maxSide) {
                val ratio = minOf(maxWidth.toFloat() / targetW, maxSide.toFloat() / targetH)
                targetW = (targetW * ratio).toInt().coerceAtLeast(160)
                targetH = (targetH * ratio).toInt().coerceAtLeast(160)
            }
            val work = if (targetW != source.width || targetH != source.height) {
                Bitmap.createScaledBitmap(source, targetW, targetH, true).also { scaled = it }
            } else {
                source
            }

            val baos = ByteArrayOutputStream()
            work.compress(Bitmap.CompressFormat.JPEG, 52, baos)
            if (baos.size() > MAX_JPEG_BYTES) {
                baos.reset()
                work.compress(Bitmap.CompressFormat.JPEG, 36, baos)
            }
            var finalW = work.width
            var finalH = work.height
            if (baos.size() > MAX_JPEG_BYTES) {
                val smallW = (work.width * 0.72f).toInt().coerceAtLeast(140)
                val smallH = (work.height * 0.72f).toInt().coerceAtLeast(140)
                val smaller = Bitmap.createScaledBitmap(work, smallW, smallH, true)
                try {
                    baos.reset()
                    smaller.compress(Bitmap.CompressFormat.JPEG, 34, baos)
                    finalW = smaller.width
                    finalH = smaller.height
                } finally {
                    smaller.recycle()
                }
            }
            val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            if (b64.isBlank() || b64.length > MAX_BASE64_LEN) null
            else Triple(b64, finalW.coerceIn(1, 1280), finalH.coerceIn(1, 2560))
        } catch (e: Exception) {
            Log.w(TAG, "Frame encode failed: ${e.message}")
            null
        } finally {
            scaled?.recycle()
        }
    }

    private fun clearRemoteFrameAsync() {
        if (!canBroadcastToFirestore()) return
        val mId = activeMajlisId
        val cId = activeChannelId
        val uid = activeUserId
        runCatching {
            val db = FirebaseFirestore.getInstance(applicationContext.getString(R.string.firestore_database_id))
            db.collection("majlises").document(mId)
                .collection("channels").document(cId)
                .collection("screen_frames").document(uid)
                .delete()
            db.collection("majlises").document(mId)
                .collection("channels").document(cId)
                .collection("voice_members").document(uid)
                .update(
                    mapOf(
                        "screenSharing" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(
            this, 42, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = Intent(this, ScreenShareService::class.java).apply { action = ACTION_STOP }
        val stopPi = PendingIntent.getService(
            this, 43, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_share)
            .setContentTitle("مجلس — مشاركة الشاشة نشطة")
            .setContentText("يتم بث شاشتك لباقي أعضاء المكالمة")
            .setContentIntent(openPi)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "إيقاف المشاركة", stopPi)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun releaseCaptureResources() {
        stopping = true
        _isSharing.value = false
        _previewFrame.value = null
        _uploadError.value = null
        _framesUploaded.value = 0L
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        runCatching { imageReader?.close() }
        imageReader = null
        runCatching { mediaProjection?.stop() }
        mediaProjection = null
        runCatching { captureThread?.quitSafely() }
        captureThread = null
        bgHandler = null
        uploadInFlight.set(false)
    }

    private fun stopProjectionAndSelf() {
        if (stopping) {
            stopSelf()
            return
        }
        clearRemoteFrameAsync()
        releaseCaptureResources()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (!stopping) {
            clearRemoteFrameAsync()
            releaseCaptureResources()
        }
    }

    companion object {
        private const val TAG = "ScreenShareService"
        private const val CHANNEL_ID = "majlis_screen_share"
        private const val NOTIFICATION_ID = 7041
        private const val ACTION_STOP = "com.example.action.STOP_SCREEN_SHARE"
        private const val EXTRA_RESULT_CODE = "result_code"
        private const val EXTRA_RESULT_DATA = "result_data"
        private const val EXTRA_MAJLIS_ID = "majlis_id"
        private const val EXTRA_CHANNEL_ID = "channel_id"
        private const val EXTRA_USER_ID = "user_id"
        private const val EXTRA_DISPLAY_NAME = "display_name"
        private const val EXTRA_MEMBER_UIDS = "member_uids"

        private const val PREVIEW_INTERVAL_MS = 300L
        private const val UPLOAD_INTERVAL_MS = 750L
        private const val KEEP_ALIVE_MS = 3000L
        private const val MAX_JPEG_BYTES = 145_000
        private const val MAX_BASE64_LEN = 255_000

        private val _isSharing = MutableStateFlow(false)
        val isSharing: StateFlow<Boolean> = _isSharing.asStateFlow()

        private val _previewFrame = MutableStateFlow<Bitmap?>(null)
        val previewFrame: StateFlow<Bitmap?> = _previewFrame.asStateFlow()

        private val _framesUploaded = MutableStateFlow(0L)
        val framesUploaded: StateFlow<Long> = _framesUploaded.asStateFlow()

        private val _uploadError = MutableStateFlow<String?>(null)
        val uploadError: StateFlow<String?> = _uploadError.asStateFlow()

        fun start(
            context: Context,
            resultCode: Int,
            data: Intent,
            majlisId: String = "",
            channelId: String = "",
            userId: String = "",
            displayName: String = "",
            memberUids: List<String> = emptyList()
        ) {
            val intent = Intent(context, ScreenShareService::class.java).apply {
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
                putExtra(EXTRA_MAJLIS_ID, majlisId)
                putExtra(EXTRA_CHANNEL_ID, channelId)
                putExtra(EXTRA_USER_ID, userId)
                putExtra(EXTRA_DISPLAY_NAME, displayName)
                putStringArrayListExtra(EXTRA_MEMBER_UIDS, ArrayList(memberUids))
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, ScreenShareService::class.java))
            _isSharing.value = false
            _previewFrame.value = null
            _uploadError.value = null
            _framesUploaded.value = 0L
        }

        private fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(NotificationManager::class.java) ?: return
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "مشاركة الشاشة",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "إشعار دائم أثناء مشاركة شاشة الهاتف في المكالمة"
                }
                nm.createNotificationChannel(ch)
            }
        }
    }
}
