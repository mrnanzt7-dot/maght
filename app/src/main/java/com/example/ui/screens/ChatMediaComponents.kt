package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.Reply
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.example.data.ArabicTimeFormatter
import com.example.data.MajlisMediaHelper
import com.example.data.MessageReplyDraft
import com.example.data.QueuedVoiceNote
import com.example.data.VoiceNotePlayer
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch
import kotlin.math.abs

val QuickReactionEmojis = listOf("👍", "❤️", "😂", "😮", "😢", "🔥", "🙏")
val ReadTickBlue = Color(0xFF42B5FF)

@Composable
fun MessageStatusTicks(status: String, modifier: Modifier = Modifier) {
    val (icon, tint, desc) = when (status) {
        "read" -> Triple(Icons.Rounded.DoneAll, ReadTickBlue, "تمت القراءة")
        "delivered" -> Triple(Icons.Rounded.DoneAll, Color(0xFF9BA0A6), "تم الاستلام")
        else -> Triple(Icons.Rounded.Done, Color(0xFF9BA0A6).copy(alpha = 0.8f), "تم الإرسال")
    }
    Icon(
        imageVector = icon,
        contentDescription = desc,
        tint = tint,
        modifier = modifier.size(14.dp)
    )
}

@Composable
fun TypingIndicatorBubble(peerName: String) {
    val transition = rememberInfiniteTransition(label = "typingDots")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "typingPhase"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.Absolute.Left,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 20.dp),
            color = Color(0xFF262626),
            modifier = Modifier.testTag("typing_indicator_bubble")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                repeat(3) { idx ->
                    val dist = abs(phase - idx)
                    val a = (1f - (dist * 0.65f)).coerceIn(0.28f, 1f)
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .alpha(a)
                            .clip(CircleShape)
                            .background(Color(0xFF0084FF))
                    )
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "$peerName يكتب...",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFB0B3B8)
                )
            }
        }
    }
}

@Composable
fun QuotedReplyBox(
    senderName: String,
    preview: String,
    isMineBubble: Boolean
) {
    val barColor = if (isMineBubble) Color.White.copy(alpha = 0.85f) else Color(0xFF0084FF)
    val bgColor = if (isMineBubble) Color.Black.copy(alpha = 0.22f) else Color(0xFF3A3A3C)
    val titleColor = if (isMineBubble) Color.White else Color(0xFF4CA5FF)
    val bodyColor = if (isMineBubble) Color.White.copy(alpha = 0.88f) else Color(0xFFD0D2D6)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(28.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(barColor)
        )
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f, fill = false)) {
            Text(
                text = senderName,
                style = MaterialTheme.typography.labelSmall,
                color = titleColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = preview,
                style = MaterialTheme.typography.bodySmall,
                color = bodyColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ReplyComposerPreview(
    draft: MessageReplyDraft,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF1C1C1E))
            .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
            .testTag("reply_composer_preview"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Reply, contentDescription = null, tint = Color(0xFF0084FF), modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "الرد على ${draft.senderName}",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF4CA5FF),
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = draft.preview,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFB0B3B8),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Rounded.Close, contentDescription = "إلغاء الرد", tint = Color(0xFFB0B3B8), modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
fun ReactionPillsRow(
    reactions: Map<String, String>,
    currentUserId: String,
    onToggleEmoji: (String) -> Unit
) {
    if (reactions.isEmpty()) return
    val grouped = remember(reactions) {
        reactions.values.filter { !it.startsWith("opt_") && it != "going" && it != "maybe" }
            .groupingBy { it }.eachCount()
    }
    if (grouped.isEmpty()) return
    val myEmoji = reactions[currentUserId]
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.padding(top = 2.dp, start = 4.dp, end = 4.dp)
    ) {
        grouped.entries.take(5).forEach { (emoji, count) ->
            val mine = emoji == myEmoji
            Surface(
                onClick = { onToggleEmoji(emoji) },
                shape = RoundedCornerShape(14.dp),
                color = if (mine) Color(0xFF1F2F4D) else Color(0xFF262628),
                modifier = Modifier
                    .border(
                        width = if (mine) 1.dp else 0.75.dp,
                        color = if (mine) Color(0xFF0084FF) else Color(0xFF3A3A3C),
                        shape = RoundedCornerShape(14.dp)
                    )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(emoji, fontSize = 12.sp)
                    if (count > 1) {
                        Text(
                            count.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (mine) Color(0xFF4CA5FF) else Color(0xFFB0B3B8),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun VoiceNoteBubbleContent(
    messageId: String,
    base64: String,
    durationSec: Long,
    isMine: Boolean,
    playingId: String?,
    progress: Float,
    mime: String = "audio/mp4",
    senderName: String = "رسالة صوتية",
    upcomingQueue: List<QueuedVoiceNote> = emptyList(),
    onSpeedChanged: (Float) -> Unit = {},
    onTranscribe: (suspend (String, String) -> Result<String>)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isPlayingThis = playingId == messageId
    val isPaused by VoiceNotePlayer.isPaused.collectAsState()
    val playbackSpeed by VoiceNotePlayer.speed.collectAsState()
    val isPlaying = isPlayingThis && !isPaused
    val fg = Color.White
    val activeBar = if (isMine) Color.White else Color(0xFF4CA5FF)
    val inactiveBar = if (isMine) Color.White.copy(alpha = 0.34f) else Color(0xFF5A5E66)

    var transcript by remember(messageId) { mutableStateOf<String?>(null) }
    var transcribing by remember(messageId) { mutableStateOf(false) }

    val bars = remember(messageId) {
        val seed = messageId.hashCode()
        List(26) { i ->
            val v = abs(((seed * (i + 3)) xor (i * 29)) % 100)
            0.22f + (v / 100f) * 0.78f
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "voiceWavePulse")
    val pulse by pulseTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.1f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulseVal"
    )

    Column(
        modifier = Modifier
            .widthIn(min = 215.dp, max = 278.dp)
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = {
                    if (base64.isNotBlank()) {
                        VoiceNotePlayer.togglePlay(
                            context = context,
                            scope = scope,
                            messageId = messageId,
                            base64 = base64,
                            senderName = senderName,
                            durationSec = durationSec,
                            upcomingQueue = upcomingQueue
                        )
                    }
                },
                modifier = Modifier
                    .size(46.dp)
                    .testTag("voice_play_$messageId")
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (isMine) Color.White.copy(alpha = 0.24f) else Color(0xFF0084FF).copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "إيقاف مؤقت" else "تشغيل الرسالة الصوتية",
                        tint = if (isMine) Color.White else Color(0xFF4CA5FF),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f).padding(end = 4.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    bars.forEachIndexed { idx, h ->
                        val frac = idx.toFloat() / bars.size.toFloat()
                        val filled = isPlayingThis && frac <= progress
                        val animatedH = if (isPlaying && filled) (h * pulse).coerceIn(0.2f, 1f) else h
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height((26f * animatedH).dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (filled) activeBar else inactiveBar)
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = ArabicTimeFormatter.formatDuration(durationSec.coerceAtLeast(1L)),
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = fg.copy(alpha = 0.85f),
                        maxLines = 1
                    )
                    Spacer(Modifier.weight(1f))
                    // 1x / 1.5x / 2x speed pill
                    Surface(
                        onClick = {
                            val next = VoiceNotePlayer.cycleSpeed()
                            onSpeedChanged(next)
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isMine) Color.Black.copy(alpha = 0.25f) else Color(0xFF3A3A3C),
                        modifier = Modifier.testTag("voice_speed_$messageId")
                    ) {
                        Text(
                            text = formatSpeedLabel(playbackSpeed),
                            fontSize = 10.sp,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = fg,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (onTranscribe != null && base64.isNotBlank()) {
                        Surface(
                            onClick = {
                                if (!transcribing && transcript == null) {
                                    transcribing = true
                                    scope.launch {
                                        val res = onTranscribe(base64, mime.ifBlank { "audio/mp4" })
                                        transcribing = false
                                        transcript = res.getOrElse { "تعذر التفريغ: ${it.localizedMessage.orEmpty()}" }
                                    }
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isMine) Color.Black.copy(alpha = 0.22f) else Color(0xFF3A3A3C),
                            modifier = Modifier.testTag("voice_transcribe_$messageId")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                if (transcribing) {
                                    CircularProgressIndicator(
                                        color = fg,
                                        strokeWidth = 1.5.dp,
                                        modifier = Modifier.size(10.dp)
                                    )
                                } else {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = fg, modifier = Modifier.size(11.dp))
                                }
                                Text(
                                    text = if (transcribing) "جارٍ..." else if (transcript != null) "تم" else "تفريغ نصي",
                                    fontSize = 10.sp,
                                    color = fg,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = !transcript.isNullOrBlank()) {
            Text(
                text = transcript.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = fg.copy(alpha = 0.92f),
                modifier = Modifier
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.22f))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
fun ImageBubbleContent(
    base64: String,
    caption: String,
    isMine: Boolean,
    onOpenFullscreen: (Bitmap) -> Unit
) {
    val bitmap = remember(base64) { MajlisMediaHelper.decodeImageBitmap(base64) }
    val fg = Color.White
    Column(modifier = Modifier.padding(4.dp)) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "صورة مرفقة",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(min = 180.dp, max = 250.dp)
                    .heightIn(min = 120.dp, max = 230.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onOpenFullscreen(bitmap) }
            )
        }
        if (caption.isNotBlank() && caption != "صورة") {
            Text(
                text = caption,
                style = MaterialTheme.typography.bodyMedium,
                color = fg,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
fun FileBubbleContent(
    fileName: String,
    mime: String,
    base64: String,
    isMine: Boolean
) {
    val context = LocalContext.current
    val fg = Color.White
    val iconTint = if (isMine) Color.White else Color(0xFF4CA5FF)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable { shareReceivedFile(context, base64, fileName, mime) }
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(iconTint.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.InsertDriveFile,
                contentDescription = "ملف",
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.widthIn(max = 185.dp)) {
            Text(
                text = fileName.ifBlank { "ملف مرفق" },
                style = MaterialTheme.typography.bodyMedium,
                color = fg,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "اضغط لفتح أو مشاركة الملف",
                style = MaterialTheme.typography.labelSmall,
                color = fg.copy(alpha = 0.78f),
                maxLines = 1
            )
        }
    }
}

private fun shareReceivedFile(context: Context, base64: String, fileName: String, mime: String) {
    if (base64.isBlank()) {
        Toast.makeText(context, "الملف غير متوفر", Toast.LENGTH_SHORT).show()
        return
    }
    val file = MajlisMediaHelper.writeTempAndShareFile(context, base64, fileName, mime)
    if (file == null) {
        Toast.makeText(context, "تعذر تجهيز الملف", Toast.LENGTH_SHORT).show()
        return
    }
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime.ifBlank { "*/*" }
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "فتح أو مشاركة الملف"))
    }.onFailure {
        Toast.makeText(context, "تعذر مشاركة الملف", Toast.LENGTH_SHORT).show()
    }
}

private data class AttachGridItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val color: Color,
    val onClick: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttachMediaDialog(
    onDismiss: () -> Unit,
    onPickImage: () -> Unit,
    onTakeCamera: (() -> Unit)? = null,
    onPickFile: () -> Unit,
    onShareLocation: (() -> Unit)? = null,
    onOpenWatchTogether: (() -> Unit)? = null,
    onOpenPoll: (() -> Unit)? = null,
    onOpenEvent: (() -> Unit)? = null,
    onOpenWhiteboard: (() -> Unit)? = null,
    onOpenAlbum: (() -> Unit)? = null,
    onOpenSpinWheel: (() -> Unit)? = null,
    onOpenCountdown: (() -> Unit)? = null,
    onOpenTimeSlot: (() -> Unit)? = null,
    onOpenGame: (() -> Unit)? = null,
    spoilerArmed: Boolean = false,
    onToggleSpoiler: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val items = buildList {
        add(AttachGridItem("gallery", "المعرض", Icons.Rounded.Image, Color(0xFF0084FF)) { onDismiss(); onPickImage() })
        if (onTakeCamera != null) {
            add(AttachGridItem("camera", "كاميرا", Icons.Rounded.PhotoCamera, Color(0xFF22C55E)) { onDismiss(); onTakeCamera() })
        }
        add(AttachGridItem("file", "ملف", Icons.Rounded.AttachFile, Color(0xFF6366F1)) { onDismiss(); onPickFile() })
        if (onShareLocation != null) {
            add(AttachGridItem("location", "الموقع", Icons.Rounded.LocationOn, Color(0xFFEF4444)) { onDismiss(); onShareLocation() })
        }
        if (onOpenPoll != null) {
            add(AttachGridItem("poll", "استطلاع", Icons.Rounded.Poll, Color(0xFFF59E0B)) { onDismiss(); onOpenPoll() })
        }
        if (onOpenEvent != null) {
            add(AttachGridItem("event", "حدث", Icons.Rounded.Event, Color(0xFFEC4899)) { onDismiss(); onOpenEvent() })
        }
        if (onOpenCountdown != null) {
            add(AttachGridItem("countdown", "عد تنازلي", Icons.Rounded.Timer, Color(0xFF06B6D4)) { onDismiss(); onOpenCountdown() })
        }
        if (onOpenTimeSlot != null) {
            add(AttachGridItem("timeslot", "اقتراح موعد", Icons.Rounded.Schedule, Color(0xFF8B5CF6)) { onDismiss(); onOpenTimeSlot() })
        }
        if (onOpenGame != null) {
            add(AttachGridItem("game", "لعبة", Icons.Rounded.SportsEsports, Color(0xFF3B82F6)) { onDismiss(); onOpenGame() })
        }
        if (onOpenWhiteboard != null) {
            add(AttachGridItem("board", "لوحة رسم", Icons.Rounded.Draw, Color(0xFFA033FF)) { onDismiss(); onOpenWhiteboard() })
        }
        if (onOpenAlbum != null) {
            add(AttachGridItem("album", "الألبوم", Icons.Rounded.Collections, Color(0xFF14B8A6)) { onDismiss(); onOpenAlbum() })
        }
        if (onOpenSpinWheel != null) {
            add(AttachGridItem("wheel", "عجلة الحظ", Icons.Rounded.Casino, Color(0xFFFF6B35)) { onDismiss(); onOpenSpinWheel() })
        }
        if (onToggleSpoiler != null) {
            add(
                AttachGridItem(
                    "spoiler",
                    if (spoilerArmed) "مخفية ✓" else "رسالة مخفية",
                    Icons.Rounded.VisibilityOff,
                    if (spoilerArmed) Color(0xFF10B981) else Color(0xFF64748B)
                ) { onToggleSpoiler(); onDismiss() }
            )
        }
        if (onOpenWatchTogether != null) {
            add(AttachGridItem("watch", "مشاهدة معاً", Icons.Rounded.SmartDisplay, Color(0xFFE11D48)) { onDismiss(); onOpenWatchTogether() })
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF161618),
        contentColor = Color.White,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 8.dp)
                    .width(42.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFF5A5A5E))
            )
        },
        modifier = Modifier.testTag("attach_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 26.dp)
        ) {
            Text(
                text = "إرسال مرفق",
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                textAlign = TextAlign.Center
            )
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 310.dp)
            ) {
                items(items, key = { it.id }) { item ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = item.onClick)
                            .padding(vertical = 6.dp)
                            .testTag("attach_grid_${item.id}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(item.color.copy(alpha = 0.2f))
                                .border(1.dp, item.color.copy(alpha = 0.45f), RoundedCornerShape(18.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = item.color,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = item.label,
                            color = Color(0xFFE4E6EB),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FullscreenImageViewerDialog(
    bitmap: Bitmap,
    onDismiss: () -> Unit,
    onExtractText: ((Bitmap) -> Unit)? = null,
    onForward: (() -> Unit)? = null,
    onReply: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var dragDismissY by remember { mutableFloatStateOf(0f) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = (0.96f - (kotlin.math.abs(dragDismissY) / 900f)).coerceIn(0.45f, 0.96f)))
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 4f)
                        scale = nextScale
                        offset = if (nextScale > 1f) offset + pan else Offset.Zero
                    }
                }
                .pointerInput(scale) {
                    if (scale <= 1.05f) {
                        detectVerticalDragGestures(
                            onDragEnd = {
                                if (dragDismissY > 180f) onDismiss()
                                else dragDismissY = 0f
                            },
                            onVerticalDrag = { _, delta ->
                                if (dragDismissY + delta > 0f) dragDismissY += delta
                            }
                        )
                    }
                }
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "عرض الصورة بالحجم الكامل",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y + dragDismissY
                    }
                    .padding(12.dp)
            )
            // Top close button
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.6f))
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = Color.White)
            }
            // Bottom action bar: Save to Majlis album, Forward, Reply, OCR
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = Color(0xFF1A1A22).copy(alpha = 0.92f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 18.dp, vertical = 22.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ViewerActionChip(Icons.Rounded.Download, "حفظ") {
                        MajlisMediaHelper.saveBitmapToMajlisAlbum(context, bitmap)
                            .onSuccess { Toast.makeText(context, "تم الحفظ في ألبوم Majlis", Toast.LENGTH_SHORT).show() }
                            .onFailure { Toast.makeText(context, it.localizedMessage ?: "تعذر الحفظ", Toast.LENGTH_SHORT).show() }
                    }
                    if (onForward != null) {
                        ViewerActionChip(Icons.AutoMirrored.Rounded.Forward, "توجيه") {
                            onDismiss(); onForward()
                        }
                    }
                    if (onReply != null) {
                        ViewerActionChip(Icons.Rounded.Reply, "رد") {
                            onDismiss(); onReply()
                        }
                    }
                    if (onExtractText != null) {
                        ViewerActionChip(Icons.Rounded.DocumentScanner, "OCR") {
                            onExtractText(bitmap)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ViewerActionChip(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(18.dp))
        Text(label, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
    }
}
