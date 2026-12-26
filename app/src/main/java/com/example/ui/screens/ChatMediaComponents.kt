package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Reply
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.example.data.ArabicTimeFormatter
import com.example.data.MajlisMediaHelper
import com.example.data.MessageReplyDraft
import com.example.data.VoiceNotePlayer
import com.example.ui.theme.JetBrainsMonoFontFamily

val QuickReactionEmojis = listOf("👍", "❤️", "😂", "😮", "😢", "🔥", "🙏")
val ReadTickBlue = Color(0xFF42B5FF)

@Composable
fun MessageStatusTicks(status: String, modifier: Modifier = Modifier) {
    val (icon, tint, desc) = when (status) {
        "read" -> Triple(Icons.Rounded.DoneAll, ReadTickBlue, "تمت القراءة")
        "delivered" -> Triple(Icons.Rounded.DoneAll, MaterialTheme.colorScheme.onSurfaceVariant, "تم الاستلام")
        else -> Triple(Icons.Rounded.Done, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f), "تم الإرسال")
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
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp),
            color = cs.surface,
            modifier = Modifier
                .border(1.dp, cs.outlineVariant, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp))
                .testTag("typing_indicator_bubble")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = "$peerName يكتب",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant
                )
                repeat(3) { idx ->
                    val dist = kotlin.math.abs(phase - idx)
                    val a = (1f - (dist * 0.65f)).coerceIn(0.28f, 1f)
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .alpha(a)
                            .clip(CircleShape)
                            .background(cs.primary)
                    )
                }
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
    val cs = MaterialTheme.colorScheme
    val barColor = if (isMineBubble) cs.onPrimary.copy(alpha = 0.75f) else cs.primary
    val bgColor = if (isMineBubble) cs.onPrimary.copy(alpha = 0.14f) else cs.surfaceContainerHigh
    val titleColor = if (isMineBubble) cs.onPrimary else cs.primary
    val bodyColor = if (isMineBubble) cs.onPrimary.copy(alpha = 0.85f) else cs.onSurfaceVariant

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
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(cs.surfaceContainerHigh)
            .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
            .testTag("reply_composer_preview"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Reply, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "الرد على ${draft.senderName}",
                style = MaterialTheme.typography.labelSmall,
                color = cs.primary,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = draft.preview,
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Rounded.Close, contentDescription = "إلغاء الرد", tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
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
        reactions.values.groupingBy { it }.eachCount()
    }
    val myEmoji = reactions[currentUserId]
    val cs = MaterialTheme.colorScheme
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.padding(top = 2.dp, start = 4.dp, end = 4.dp)
    ) {
        grouped.entries.take(5).forEach { (emoji, count) ->
            val mine = emoji == myEmoji
            Surface(
                onClick = { onToggleEmoji(emoji) },
                shape = RoundedCornerShape(14.dp),
                color = if (mine) cs.primaryContainer else cs.surfaceContainerHigh,
                modifier = Modifier
                    .border(
                        width = if (mine) 1.dp else 0.75.dp,
                        color = if (mine) cs.primary.copy(alpha = 0.6f) else cs.outlineVariant,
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
                            color = if (mine) cs.primary else cs.onSurfaceVariant,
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
    progress: Float
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    val isPlaying = playingId == messageId
    val fg = if (isMine) cs.onPrimary else cs.onSurface
    val accent = if (isMine) cs.onPrimary else cs.primary
    val track = if (isMine) cs.onPrimary.copy(alpha = 0.25f) else cs.surfaceContainerHighest

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .widthIn(min = 180.dp, max = 240.dp)
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        IconButton(
            onClick = {
                if (base64.isNotBlank()) {
                    VoiceNotePlayer.togglePlay(context, scope, messageId, base64)
                }
            },
            modifier = Modifier
                .size(48.dp)
                .testTag("voice_play_$messageId")
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = if (isMine) 0.22f else 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "إيقاف الصوت" else "تشغيل الرسالة الصوتية",
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            LinearProgressIndicator(
                progress = { if (isPlaying) progress else 0f },
                color = accent,
                trackColor = track,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "رسالة صوتية • ${ArabicTimeFormatter.formatDuration(durationSec.coerceAtLeast(1L))}",
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = fg.copy(alpha = 0.85f),
                maxLines = 1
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
    val cs = MaterialTheme.colorScheme
    val fg = if (isMine) cs.onPrimary else cs.onSurface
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
    val cs = MaterialTheme.colorScheme
    val fg = if (isMine) cs.onPrimary else cs.onSurface
    val iconTint = if (isMine) cs.onPrimary else cs.primary

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable {
                shareReceivedFile(context, base64, fileName, mime)
            }
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(iconTint.copy(alpha = 0.16f)),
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

@Composable
fun AttachMediaDialog(
    onDismiss: () -> Unit,
    onPickImage: () -> Unit,
    onPickFile: () -> Unit,
    onShareLocation: (() -> Unit)? = null,
    onOpenWatchTogether: (() -> Unit)? = null
) {
    val cs = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cs.surface,
        title = { Text("إرسال مرفق", color = cs.onSurface, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AttachOptionRow(
                    icon = Icons.Rounded.Image,
                    title = "صورة من المعرض",
                    subtitle = "تُضغط وتُرسل مباشرة داخل المحادثة",
                    onClick = { onDismiss(); onPickImage() }
                )
                AttachOptionRow(
                    icon = Icons.Rounded.AttachFile,
                    title = "ملف صغير (حتى 150 KB)",
                    subtitle = "للفيديوهات والملفات الكبيرة أرسل رابط Drive أو Cloudinary",
                    onClick = { onDismiss(); onPickFile() }
                )
                if (onShareLocation != null) {
                    AttachOptionRow(
                        icon = Icons.Rounded.LocationOn,
                        title = "مشاركة موقعي المباشر",
                        subtitle = "إرسال إحداثيات موقعك لفتحها على الخريطة",
                        onClick = { onDismiss(); onShareLocation() }
                    )
                }
                if (onOpenWatchTogether != null) {
                    AttachOptionRow(
                        icon = Icons.Rounded.SmartDisplay,
                        title = "المشاهدة معاً (فيديو متزامن)",
                        subtitle = "تشغيل YouTube أو فيديو في نفس اللحظة لدى الطرفين",
                        onClick = { onDismiss(); onOpenWatchTogether() }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق", color = cs.primary)
            }
        }
    )
}

@Composable
private fun AttachOptionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(cs.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(cs.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = cs.primary, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = cs.onSurface, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
        }
    }
}

@Composable
fun FullscreenImageViewerDialog(
    bitmap: Bitmap,
    onDismiss: () -> Unit,
    onExtractText: ((Bitmap) -> Unit)? = null
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
                .clickable(onClick = onDismiss)
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "عرض الصورة بالحجم الكامل",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            )
            if (onExtractText != null) {
                Surface(
                    onClick = { onExtractText(bitmap) },
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 28.dp)
                        .height(48.dp)
                        .testTag("ocr_extract_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.DocumentScanner, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
                        Text("استخراج النص من الصورة (OCR)", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = Color.White)
            }
        }
    }
}
