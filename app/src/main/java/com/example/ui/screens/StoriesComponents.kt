package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Base64
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ArabicTimeFormatter
import com.example.data.MajlisMediaHelper
import com.example.data.StoryItem
import com.example.data.StoryViewer
import com.example.ui.components.AvatarCircle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private const val MAX_STORY_VIDEO_BYTES = 460_000
private const val MAX_STORY_THUMB_BASE64 = 120_000
private val QuickStoryReactions = listOf("❤️", "😂", "😮", "🔥", "👍")

private val StoryBgPresets: List<Pair<String, List<Color>>> = listOf(
    "ocean" to listOf(Color(0xFF00C6FF), Color(0xFF6366F1), Color(0xFF7C3AED)),
    "amber" to listOf(Color(0xFFFF9A44), Color(0xFFFC6076)),
    "pine" to listOf(Color(0xFF34D399), Color(0xFF059669)),
    "rose" to listOf(Color(0xFFEC4899), Color(0xFF9333EA))
)

fun storyGradientColors(key: String): List<Color> = when (key) {
    "ocean", "blue" -> listOf(Color(0xFF00C6FF), Color(0xFF6366F1), Color(0xFF7C3AED))
    "amber", "sunset" -> listOf(Color(0xFFFF9A44), Color(0xFFFC6076))
    "rose", "berry" -> listOf(Color(0xFFEC4899), Color(0xFF9333EA))
    "pine", "emerald" -> listOf(Color(0xFF34D399), Color(0xFF059669))
    "obsidian" -> listOf(Color(0xFF3F3F46), Color(0xFF18181B))
    else -> listOf(Color(0xFF00C6FF), Color(0xFF6366F1), Color(0xFF7C3AED))
}

private fun storyGradient(key: String): Brush =
    Brush.linearGradient(storyGradientColors(key))

private data class PickedStoryVideo(
    val videoBase64: String,
    val thumbBase64: String,
    val durationSec: Long
)

private suspend fun encodePickedStoryVideo(context: Context, uri: Uri): Result<PickedStoryVideo> =
    withContext(Dispatchers.IO) {
        runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_STORY_VIDEO_BYTES) {
                        error("حجم الفيديو كبير جداً، اختر مقطعاً قصيراً أصغر من 450 ك.ب")
                    }
                    out.write(buf, 0, read)
                }
                out.toByteArray()
            } ?: error("تعذر قراءة ملف الفيديو")

            if (bytes.isEmpty()) error("ملف الفيديو فارغ")

            val tempFile = File(context.cacheDir, "story_pick_${System.currentTimeMillis()}.mp4")
            var durationSec = 5L
            var thumbB64 = ""
            try {
                tempFile.writeBytes(bytes)
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(tempFile.absolutePath)
                    val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull() ?: 5000L
                    durationSec = ((durMs + 500L) / 1000L).coerceIn(1L, 120L)
                    val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    if (frame != null) {
                        val maxW = 480
                        val scaled = if (frame.width > maxW) {
                            val h = (frame.height * (maxW.toFloat() / frame.width)).toInt().coerceAtLeast(160)
                            Bitmap.createScaledBitmap(frame, maxW, h, true).also { frame.recycle() }
                        } else frame
                        try {
                            val baos = ByteArrayOutputStream()
                            scaled.compress(Bitmap.CompressFormat.JPEG, 60, baos)
                            val candidate = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                            if (candidate.length <= MAX_STORY_THUMB_BASE64) thumbB64 = candidate
                        } finally {
                            scaled.recycle()
                        }
                    }
                } finally {
                    runCatching { retriever.release() }
                }
            } finally {
                runCatching { tempFile.delete() }
            }

            val videoB64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            if (videoB64.length > 650_000) {
                error("حجم الفيديو كبير جداً، اختر مقطعاً أقصر أو أصغر")
            }
            PickedStoryVideo(
                videoBase64 = videoB64,
                thumbBase64 = thumbB64,
                durationSec = durationSec
            )
        }
    }

@Composable
fun StoriesStrip(
    currentUserId: String,
    myName: String,
    myPhotoUrl: String,
    stories: List<StoryItem>,
    onAddStory: () -> Unit,
    onOpenStory: (StoryItem) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val grouped = remember(stories) {
        stories.groupBy { it.userId }.values.map { it.first() }
    }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "add_story_tile") {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(68.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onAddStory)
                    .padding(vertical = 2.dp)
                    .testTag("add_story_button")
            ) {
                Box(modifier = Modifier.size(60.dp)) {
                    AvatarCircle(name = myName, photoUrl = myPhotoUrl, size = 56.dp)
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(cs.primary)
                            .border(2.dp, cs.background, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "إضافة قصة", tint = cs.onPrimary, modifier = Modifier.size(14.dp))
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "قصتك",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        items(grouped, key = { "story_${it.id}" }) { story ->
            val shortName = if (story.userId == currentUserId) "قصتي"
            else story.authorName.trim().substringBefore(" ").ifBlank { story.authorName }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(68.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onOpenStory(story) }
                    .padding(vertical = 2.dp)
                    .testTag("story_tile_${story.id}")
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .border(2.5.dp, cs.primary, CircleShape)
                        .padding(3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AvatarCircle(name = story.authorName, photoUrl = story.authorPhoto, size = 52.dp)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = shortName,
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurface,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun StoryComposerDialog(
    onDismiss: () -> Unit,
    onPublish: (text: String, imageBase64: String, bgColorKey: String, videoBase64: String, videoDurationSec: Long) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var bgKey by remember { mutableStateOf("ocean") }
    var imageBase64 by remember { mutableStateOf("") }
    var videoBase64 by remember { mutableStateOf("") }
    var videoDurationSec by remember { mutableStateOf(0L) }
    var loadingMedia by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val hasVideo = videoBase64.isNotBlank()
    val canPublish = !loadingMedia && (text.isNotBlank() || imageBase64.isNotBlank() || hasVideo)
    val messengerBlue = Color(0xFF0084FF)

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            loadingMedia = true
            errorText = null
            MajlisMediaHelper.encodePickedImage(context, uri)
                .onSuccess {
                    videoBase64 = ""
                    videoDurationSec = 0L
                    imageBase64 = it.base64
                }
                .onFailure { errorText = it.localizedMessage ?: "تعذر تجهيز الصورة" }
            loadingMedia = false
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            loadingMedia = true
            errorText = null
            encodePickedStoryVideo(context, uri)
                .onSuccess { picked ->
                    videoBase64 = picked.videoBase64
                    videoDurationSec = picked.durationSec
                    imageBase64 = picked.thumbBase64
                }
                .onFailure { errorText = it.localizedMessage ?: "تعذر تجهيز الفيديو" }
            loadingMedia = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = Color(0xFF14161D),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .border(1.dp, Color(0xFF282C38), RoundedCornerShape(26.dp))
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "إنشاء قصة جديدة",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "تختفي بعد 24 ساعة",
                        color = Color(0xFF9AA1B2),
                        style = MaterialTheme.typography.labelSmall
                    )
                }

                // Unified live story canvas: write directly in the center with bold white text
                val bmp = remember(imageBase64) {
                    if (imageBase64.isNotBlank()) MajlisMediaHelper.decodeImageBitmap(imageBase64) else null
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(236.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(storyGradient(bgKey))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "معاينة القصة",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.30f))
                        )
                    }

                    if (hasVideo) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.Black.copy(alpha = 0.65f),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "فيديو • ${ArabicTimeFormatter.formatDuration(videoDurationSec)}",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    if (bmp != null || hasVideo) {
                        IconButton(
                            onClick = {
                                imageBase64 = ""
                                videoBase64 = ""
                                videoDurationSec = 0L
                            },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(48.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.62f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "إزالة الوسائط",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    BasicTextField(
                        value = text,
                        onValueChange = { if (it.length <= 280) text = it },
                        textStyle = TextStyle(
                            color = Color.White,
                            fontSize = if (text.length > 90) 17.sp else 22.sp,
                            lineHeight = if (text.length > 90) 24.sp else 30.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        ),
                        cursorBrush = SolidColor(Color.White),
                        maxLines = 6,
                        decorationBox = { innerTextField ->
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 16.dp)
                                    .then(
                                        if ((bmp != null || hasVideo) && text.isNotBlank()) {
                                            Modifier
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(Color.Black.copy(alpha = 0.42f))
                                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                        } else Modifier
                                    )
                            ) {
                                if (text.isEmpty()) {
                                    Text(
                                        text = when {
                                            hasVideo -> "أضف تعليقاً على الفيديو..."
                                            bmp != null -> "أضف تعليقاً على صورتك..."
                                            else -> "اكتب قصتك هنا..."
                                        },
                                        color = Color.White.copy(alpha = 0.80f),
                                        fontSize = if (bmp != null || hasVideo) 17.sp else 21.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                innerTextField()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("story_text_input")
                    )

                    if (loadingMedia) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.48f)),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(30.dp))
                        }
                    }
                }

                // Vibrant gradient circles row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    StoryBgPresets.forEach { (key, colors) ->
                        val selected = bgKey == key
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { bgKey = key },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(colors))
                                    .border(
                                        width = if (selected) 3.dp else 1.5.dp,
                                        color = if (selected) Color.White else Color.White.copy(alpha = 0.35f),
                                        shape = CircleShape
                                    )
                            )
                        }
                    }
                }

                // Media picker buttons: Image + Video
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = {
                            imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFF222633),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .border(1.dp, Color(0xFF343A4A), RoundedCornerShape(18.dp))
                            .testTag("story_pick_image_button")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp)
                        ) {
                            Icon(Icons.Rounded.Image, contentDescription = "اختيار صورة", tint = Color(0xFF66B2FF), modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (!hasVideo && imageBase64.isNotBlank()) "تغيير الصورة" else "صورة",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        },
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFF222633),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .border(1.dp, Color(0xFF343A4A), RoundedCornerShape(18.dp))
                            .testTag("story_pick_video_button")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp)
                        ) {
                            Icon(Icons.Rounded.Videocam, contentDescription = "اختيار فيديو", tint = Color(0xFFF472B6), modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (hasVideo) "تغيير الفيديو" else "فيديو",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }

                if (errorText != null) {
                    Text(
                        text = errorText.orEmpty(),
                        color = Color(0xFFFF6B6B),
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Balanced equal-height Publish (#0084FF) and Cancel (outlined) buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { onPublish(text.trim(), imageBase64, bgKey, videoBase64, videoDurationSec) },
                        enabled = canPublish,
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = messengerBlue,
                            contentColor = Color.White,
                            disabledContainerColor = Color(0xFF2A2E38),
                            disabledContentColor = Color(0xFF7E8594)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("story_publish_button")
                    ) {
                        Text("نشر القصة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, Color(0xFF474D5C)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color(0xFF1D202A),
                            contentColor = Color(0xFFE4E6EB)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("story_cancel_button")
                    ) {
                        Text("إلغاء", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

private data class FloatingEmoji(
    val id: Long,
    val emoji: String,
    val startXFraction: Float
)

@Composable
fun StoryViewerDialog(
    story: StoryItem,
    isMine: Boolean,
    onDismiss: () -> Unit,
    onDelete: (String) -> Unit,
    authorStories: List<StoryItem> = listOf(story),
    observeViewers: (String) -> Flow<List<StoryViewer>> = { flowOf(emptyList()) },
    onStoryViewed: (StoryItem) -> Unit = {},
    onReact: (StoryItem, String) -> Unit = { _, _ -> },
    onReply: (StoryItem, String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val storyList = remember(authorStories, story.id) {
        if (authorStories.isNotEmpty()) authorStories else listOf(story)
    }
    var currentIndex by remember(story.id) {
        mutableIntStateOf(storyList.indexOfFirst { it.id == story.id }.coerceAtLeast(0))
    }
    val activeStory = storyList.getOrElse(currentIndex) { story }
    val activeIsMine = isMine || activeStory.userId == story.userId && isMine

    var isHolding by remember { mutableStateOf(false) }
    var replyDraft by remember { mutableStateOf("") }
    var replyFocused by remember { mutableStateOf(false) }
    var showViewersSheet by remember { mutableStateOf(false) }
    var progress by remember(activeStory.id) { mutableFloatStateOf(0f) }
    val floatingEmojis = remember { mutableStateListOf<FloatingEmoji>() }
    var emojiSeq by remember { mutableStateOf(0L) }

    val isPaused = isHolding || replyFocused || replyDraft.isNotBlank() || showViewersSheet
    val durationMs = remember(activeStory.id, activeStory.videoBase64, activeStory.videoDurationSec) {
        if (activeStory.videoBase64.isNotBlank() && activeStory.videoDurationSec > 0L) {
            (activeStory.videoDurationSec * 1000L).coerceIn(5000L, 15000L)
        } else 5000L
    }

    // Record real view when non-owner opens each slide
    LaunchedEffect(activeStory.id) {
        if (!activeIsMine) {
            onStoryViewed(activeStory)
        }
    }

    // Observe real viewers for owner's story
    val viewersFlow = remember(activeStory.id, activeIsMine) {
        if (activeIsMine) observeViewers(activeStory.id) else flowOf(emptyList())
    }
    val viewers by viewersFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    // Auto-advancing 5s progress bar (pauses while holding / typing / viewing viewers)
    LaunchedEffect(activeStory.id, isPaused, durationMs) {
        val tickMs = 50L
        while (progress < 1f) {
            if (isPaused) {
                delay(tickMs)
                continue
            }
            delay(tickMs)
            progress = (progress + (tickMs.toFloat() / durationMs.toFloat())).coerceAtMost(1f)
        }
        if (currentIndex < storyList.lastIndex) {
            currentIndex += 1
        } else {
            onDismiss()
        }
    }

    // Prepare real cached MP4 file for video stories
    var videoFilePath by remember(activeStory.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(activeStory.id, activeStory.videoBase64) {
        val b64 = activeStory.videoBase64
        if (b64.isBlank()) {
            videoFilePath = null
            return@LaunchedEffect
        }
        videoFilePath = withContext(Dispatchers.IO) {
            runCatching {
                val outFile = File(context.cacheDir, "story_play_${activeStory.id}.mp4")
                if (!outFile.exists() || outFile.length() == 0L) {
                    val bytes = Base64.decode(b64, Base64.NO_WRAP)
                    outFile.writeBytes(bytes)
                }
                outFile.absolutePath
            }.getOrNull()
        }
    }
    DisposableEffect(activeStory.id) {
        onDispose {
            val f = File(context.cacheDir, "story_play_${activeStory.id}.mp4")
            if (f.exists()) runCatching { f.delete() }
        }
    }

    val bmp = remember(activeStory.imageBase64) {
        if (activeStory.imageBase64.isNotBlank()) MajlisMediaHelper.decodeImageBitmap(activeStory.imageBase64) else null
    }
    val hasVideo = activeStory.videoBase64.isNotBlank() && videoFilePath != null

    val spawnEmoji: (String) -> Unit = { emoji ->
        repeat(4) { idx ->
            emojiSeq += 1L
            val id = emojiSeq
            val xFrac = (0.18f + Random.nextFloat() * 0.64f)
            floatingEmojis.add(FloatingEmoji(id = id, emoji = emoji, startXFraction = xFrac))
        }
        onReact(activeStory, emoji)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(storyGradient(activeStory.bgColorKey))
                .pointerInput(activeStory.id, currentIndex, storyList.size, showViewersSheet) {
                    if (showViewersSheet) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val downTime = System.currentTimeMillis()
                        var becameHold = false
                        val up = withTimeoutOrNull(220L) {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull() ?: continue
                                if (!change.pressed) return@withTimeoutOrNull change
                            }
                        }
                        if (up == null) {
                            becameHold = true
                            isHolding = true
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull() ?: continue
                                if (!change.pressed) break
                            }
                            isHolding = false
                        } else if (!becameHold && System.currentTimeMillis() - downTime < 260L) {
                            // Messenger RTL tap zones: Left = next, Right = previous
                            if (down.position.x < size.width * 0.45f) {
                                if (currentIndex < storyList.lastIndex) {
                                    currentIndex += 1
                                } else {
                                    onDismiss()
                                }
                            } else if (down.position.x > size.width * 0.55f) {
                                if (currentIndex > 0) {
                                    currentIndex -= 1
                                } else {
                                    progress = 0f
                                }
                            }
                        }
                    }
                }
        ) {
            // Full-screen video or image or gradient text
            if (hasVideo) {
                var videoViewRef by remember(videoFilePath) { mutableStateOf<VideoView?>(null) }
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            setVideoPath(videoFilePath)
                            setOnPreparedListener { mp ->
                                mp.isLooping = true
                                if (!isPaused) start()
                            }
                            videoViewRef = this
                        }
                    },
                    update = { vv ->
                        videoViewRef = vv
                        runCatching {
                            if (isPaused && vv.isPlaying) vv.pause()
                            else if (!isPaused && !vv.isPlaying) vv.start()
                        }
                    },
                    onRelease = { vv ->
                        runCatching { vv.stopPlayback() }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "قصة",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (activeStory.text.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = if (bmp != null || hasVideo) Color.Black.copy(alpha = 0.52f) else Color.Transparent,
                    modifier = Modifier
                        .align(if (bmp != null || hasVideo) Alignment.BottomCenter else Alignment.Center)
                        .padding(
                            horizontal = 24.dp,
                            vertical = if (bmp != null || hasVideo) 104.dp else 24.dp
                        )
                ) {
                    Text(
                        text = activeStory.text,
                        color = Color.White,
                        fontSize = if (bmp != null || hasVideo) 18.sp else 26.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        lineHeight = 34.sp,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
                    )
                }
            }

            // Flying animated emoji reaction bubbles
            floatingEmojis.forEach { item ->
                key(item.id) {
                    FloatingEmojiBubble(
                        emoji = item.emoji,
                        startXFraction = item.startXFraction,
                        onFinished = { floatingEmojis.remove(item) }
                    )
                }
            }

            // Top Progress Bars + Author Header (hidden during Hold)
            AnimatedVisibility(
                visible = !isHolding,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.58f), Color.Transparent)
                            )
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        storyList.forEachIndexed { idx, _ ->
                            val fill = when {
                                idx < currentIndex -> 1f
                                idx == currentIndex -> progress
                                else -> 0f
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(2.8.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color.White.copy(alpha = 0.34f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(fill)
                                        .height(2.8.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(Color.White)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AvatarCircle(name = activeStory.authorName, photoUrl = activeStory.authorPhoto, size = 38.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeStory.authorName,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = ArabicTimeFormatter.formatRelative(activeStory.createdAt),
                                color = Color(0xFFD0D5DD),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        if (activeIsMine) {
                            IconButton(
                                onClick = {
                                    onDelete(activeStory.id)
                                    if (storyList.size <= 1) onDismiss()
                                    else if (currentIndex >= storyList.lastIndex) currentIndex -= 1
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف القصة", tint = Color.White)
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(48.dp).testTag("story_viewer_close_button")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "إغلاق القصة", tint = Color.White)
                        }
                    }
                }
            }

            // Bottom Bar: Owner sees Viewers button; Friend sees transparent Reply pill + 5 quick reactions
            AnimatedVisibility(
                visible = !isHolding,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))
                            )
                        )
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                ) {
                    if (activeIsMine) {
                        Surface(
                            onClick = { showViewersSheet = true },
                            shape = RoundedCornerShape(24.dp),
                            color = Color.Black.copy(alpha = 0.55f),
                            modifier = Modifier
                                .align(Alignment.Center)
                                .height(48.dp)
                                .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
                                .testTag("story_viewers_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Visibility,
                                    contentDescription = "المشاهدون",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "المشاهدون (${viewers.size})",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                QuickStoryReactions.forEach { emoji ->
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.14f))
                                            .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                                            .clickable { spawnEmoji(emoji) }
                                            .testTag("story_react_$emoji"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(text = emoji, fontSize = 22.sp)
                                    }
                                }
                            }

                            val shortName = activeStory.authorName.trim().substringBefore(" ").ifBlank { activeStory.authorName }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(Color.Black.copy(alpha = 0.35f))
                                        .border(1.dp, Color.White.copy(alpha = 0.40f), RoundedCornerShape(24.dp))
                                        .padding(horizontal = 16.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    BasicTextField(
                                        value = replyDraft,
                                        onValueChange = { if (it.length <= 280) replyDraft = it },
                                        singleLine = true,
                                        textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                                        cursorBrush = SolidColor(Color.White),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                        keyboardActions = KeyboardActions(
                                            onSend = {
                                                val txt = replyDraft.trim()
                                                if (txt.isNotEmpty()) {
                                                    onReply(activeStory, txt)
                                                    replyDraft = ""
                                                    focusManager.clearFocus()
                                                }
                                            }
                                        ),
                                        decorationBox = { inner ->
                                            if (replyDraft.isEmpty()) {
                                                Text(
                                                    text = "إرسال رسالة إلى $shortName...",
                                                    color = Color.White.copy(alpha = 0.72f),
                                                    fontSize = 14.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            inner()
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onFocusChanged { replyFocused = it.isFocused }
                                            .testTag("story_reply_input")
                                    )
                                }

                                if (replyDraft.isNotBlank()) {
                                    IconButton(
                                        onClick = {
                                            val txt = replyDraft.trim()
                                            if (txt.isNotEmpty()) {
                                                onReply(activeStory, txt)
                                                replyDraft = ""
                                                focusManager.clearFocus()
                                            }
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF0084FF))
                                            .testTag("story_reply_send_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Send,
                                            contentDescription = "إرسال الرد",
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Owner's real Viewers & Reactions sheet
            if (showViewersSheet && activeIsMine) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.62f))
                        .clickable { showViewersSheet = false }
                ) {
                    Surface(
                        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
                        color = Color(0xFF14161D),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .heightIn(max = 420.dp)
                            .clickable(enabled = false) {}
                            .border(1.dp, Color(0xFF282C38), RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                    ) {
                        Column(
                            modifier = Modifier
                                .navigationBarsPadding()
                                .padding(horizontal = 18.dp, vertical = 14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "المشاهدون (${viewers.size})",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                IconButton(onClick = { showViewersSheet = false }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = Color.White)
                                }
                            }

                            if (viewers.isEmpty()) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "لا توجد مشاهدات لهذه القصة بعد",
                                        color = Color(0xFF9AA1B2),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            } else {
                                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(viewers, key = { it.userId }) { viewer ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            AvatarCircle(name = viewer.displayName, photoUrl = viewer.photoUrl, size = 44.dp)
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = viewer.displayName,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.SemiBold,
                                                    style = MaterialTheme.typography.bodyMedium
                                                )
                                                Text(
                                                    text = ArabicTimeFormatter.formatRelative(viewer.viewedAt),
                                                    color = Color(0xFF9AA1B2),
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                            if (viewer.reaction.isNotBlank()) {
                                                Text(text = viewer.reaction, fontSize = 24.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingEmojiBubble(
    emoji: String,
    startXFraction: Float,
    onFinished: () -> Unit
) {
    val progress = remember { Animatable(0f) }
    val swaySeed = remember { Random.nextFloat() * 6.28f }
    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1500, easing = LinearEasing)
        )
        onFinished()
    }
    val p = progress.value
    val yOffsetDp = -(p * 460f)
    val xSwayDp = sin(p * 6f + swaySeed) * 26f
    val alphaVal = (1f - (p * p)).coerceIn(0f, 1f)
    val scaleVal = 0.8f + (1f - (p - 0.3f).let { it * it }).coerceIn(0f, 1f) * 0.5f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 110.dp),
        contentAlignment = Alignment.BottomStart
    ) {
        androidx.compose.foundation.layout.BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val baseX = maxWidth * startXFraction
            Text(
                text = emoji,
                fontSize = 36.sp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset {
                        IntOffset(
                            x = (baseX + xSwayDp.dp).roundToPx(),
                            y = yOffsetDp.dp.roundToPx()
                        )
                    }
                    .scale(scaleVal)
                    .alpha(alphaVal)
            )
        }
    }
}
