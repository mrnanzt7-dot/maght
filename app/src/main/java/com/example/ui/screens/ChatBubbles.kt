package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.Reply
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.calls.ReminderReceiver
import com.example.data.MajlisMediaHelper
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MessageBubble(
    item: DisplayMessageItem,
    isMine: Boolean,
    showSenderName: Boolean,
    showAvatar: Boolean,
    isFirstInGroup: Boolean,
    isLastInGroup: Boolean,
    showReadReceiptAvatar: Boolean,
    peerPhotoUrl: String,
    isGroup: Boolean,
    outgoingBrush: Brush,
    incomingBg: Color,
    currentUserId: String,
    playingVoiceId: String?,
    voiceProgress: Float,
    translatedText: String?,
    isTranslating: Boolean,
    onLongClick: () -> Unit,
    onSwipeReply: () -> Unit,
    onReact: (String) -> Unit,
    onOpenImage: (Bitmap) -> Unit,
    onJoinCallLog: () -> Unit,
    onTranscribeVoice: (suspend (String, String) -> Result<String>)? = null,
    onNotice: (String) -> Unit = {},
    fontScale: Float = 1f,
    onUpdateGame: (String) -> Unit = {},
    onOpenImageWithItem: ((DisplayMessageItem, Bitmap) -> Unit)? = null,
    onJumpVoiceSec: ((Int) -> Unit)? = null,
    onQuickCopy: ((String, String) -> Unit)? = null,
    reactionBurstToken: Int = 0,
    reactionBurstEmoji: String = ""
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val swipeOffset = remember { Animatable(0f) }
    var crossedThreshold by remember { mutableStateOf(false) }
    var spoilerRevealed by remember(item.id) { mutableStateOf(!item.spoiler) }
    var textExpanded by remember(item.id) { mutableStateOf(false) }
    val enterScale = remember(item.id) {
        Animatable(if (System.currentTimeMillis() - item.createdAtMillis < 4_000L) 0.88f else 1f)
    }
    LaunchedEffect(item.id) {
        if (enterScale.value < 1f) {
            enterScale.animateTo(1f, spring(dampingRatio = 0.68f, stiffness = 420f))
        }
    }

    val isCallLog = item.kind == "call_log"
    val isPureThumbsUp = !item.deleted && item.kind == "text" && item.body.trim() == "👍"
    val isJumboEmoji = !item.deleted && item.kind == "text" && !isPureThumbsUp && isJumboEmojiMessage(item.body)
    val isSticker = !item.deleted && item.kind == "sticker"
    val isPoll = !item.deleted && item.kind == "poll"
    val isEvent = !item.deleted && item.kind == "event"
    val isCountdown = !item.deleted && item.kind == "countdown"
    val isGame = !item.deleted && item.kind == "game"
    val isTimeSlot = !item.deleted && item.kind == "timeslot"
    val isViewOnce = !item.deleted && item.kind == "image" && item.mediaName == "VIEW_ONCE"
    val viewOnceOpened = isViewOnce && item.reactions.values.contains("opened")
    val firstUrl = remember(item.body, item.kind, item.deleted) {
        if (!item.deleted && item.kind == "text") extractFirstUrl(item.body) else null
    }
    val quickCopyToken = remember(item.body, item.kind, item.deleted) {
        if (!item.deleted && item.kind == "text") detectQuickCopyToken(item.body) else null
    }
    val audioJumpSec = remember(item.body, item.kind, item.deleted) {
        if (!item.deleted && item.kind == "text") extractAudioTimestampSec(item.body) else null
    }

    val bubbleShape = RoundedCornerShape(
        topStart = if (!isMine && !isFirstInGroup) 6.dp else 20.dp,
        topEnd = if (isMine && !isFirstInGroup) 6.dp else 20.dp,
        bottomStart = if (!isMine && !isLastInGroup) 6.dp else 20.dp,
        bottomEnd = if (isMine && !isLastInGroup) 6.dp else 20.dp
    )

    // Physical RTL guarantee: mine ALWAYS RIGHT, peer ALWAYS LEFT
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                top = if (isFirstInGroup) 6.dp else 2.dp,
                bottom = if (item.reactions.isNotEmpty() || isLastInGroup) 3.dp else 0.dp
            )
            .pointerInput(item.id, item.deleted) {
                if (item.deleted) return@pointerInput
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (crossedThreshold) onSwipeReply()
                        crossedThreshold = false
                        scope.launch { swipeOffset.animateTo(0f, spring(dampingRatio = 0.7f)) }
                    },
                    onDragCancel = {
                        crossedThreshold = false
                        scope.launch { swipeOffset.animateTo(0f, spring(dampingRatio = 0.7f)) }
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        val next = (swipeOffset.value + dragAmount).coerceIn(-120f, 120f)
                        scope.launch { swipeOffset.snapTo(next) }
                        val hit = kotlin.math.abs(next) >= 72f
                        if (hit && !crossedThreshold) {
                            crossedThreshold = true
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        } else if (!hit) {
                            crossedThreshold = false
                        }
                    }
                )
            }
    ) {
        if (kotlin.math.abs(swipeOffset.value) > 20f) {
            Icon(
                imageVector = Icons.Rounded.Reply,
                contentDescription = "رد",
                tint = Color(0xFF0084FF),
                modifier = Modifier
                    .align(if (swipeOffset.value > 0) Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(horizontal = 16.dp)
                    .size(22.dp)
                    .alpha((kotlin.math.abs(swipeOffset.value) / 72f).coerceIn(0f, 1f))
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(swipeOffset.value.roundToInt(), 0) }
                .scale(enterScale.value)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = if (isMine) Arrangement.Absolute.Right else Arrangement.Absolute.Left,
                verticalAlignment = Alignment.Bottom
            ) {
                // Incoming peer avatar sits physically to the LEFT of the peer bubble
                if (!isMine && !isCallLog) {
                    if (showAvatar) {
                        val avatarUrl = item.senderPhoto.ifBlank { peerPhotoUrl }
                        Box(
                            modifier = Modifier
                                .padding(end = 7.dp)
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1F1F22)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (avatarUrl.isNotBlank()) {
                                AsyncImage(
                                    model = avatarUrl,
                                    contentDescription = item.senderName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                                )
                            } else {
                                Text(
                                    text = item.senderName.trim().take(1).ifBlank { "م" },
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    } else {
                        Spacer(Modifier.width(35.dp))
                    }
                }

                Column(
                    horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
                ) {
                    if (showSenderName && !isMine && !isCallLog) {
                        Text(
                            text = item.senderName,
                            fontSize = 11.5.sp,
                            color = ChatMutedText,
                            modifier = Modifier.padding(start = 10.dp, bottom = 2.dp)
                        )
                    }

                    when {
                        isCallLog -> {
                            val isMissed = item.body.contains("لم يتم") || item.body.contains("فائتة")
                            val isVideo = item.body.contains("فيديو")
                            val lines = item.body.split("•").map { it.trim() }
                            val cardTitle = lines.firstOrNull().orEmpty().ifBlank { item.body }
                            val cardSub = lines.getOrNull(1).orEmpty().ifBlank { item.timeLabel }
                            GroupCallInviteBubbleCard(
                                title = cardTitle,
                                timeLabel = cardSub,
                                isGroup = isGroup,
                                isVideo = isVideo,
                                isMissed = isMissed,
                                onClick = onJoinCallLog
                            )
                        }

                        isPureThumbsUp -> {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .combinedClickable(onClick = {}, onLongClick = onLongClick)
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                                    .testTag("message_bubble_${item.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ThumbUp,
                                    contentDescription = "إعجاب",
                                    tint = Color(0xFF0084FF),
                                    modifier = Modifier.size(44.dp)
                                )
                            }
                        }

                        isJumboEmoji -> {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .combinedClickable(onClick = {}, onLongClick = onLongClick)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .testTag("message_bubble_${item.id}")
                            ) {
                                Text(text = item.body.trim(), fontSize = (42f * fontScale).sp)
                            }
                        }

                        isSticker -> {
                            AnimatedStickerBubble(
                                raw = item.body,
                                onLongClick = onLongClick
                            )
                        }

                        isCountdown -> {
                            val cd = remember(item.body) { CountdownPayload.decode(item.body) }
                            if (cd != null) {
                                Box(modifier = Modifier.combinedClickable(onClick = {}, onLongClick = onLongClick)) {
                                    CountdownBubbleCard(payload = cd)
                                }
                            }
                        }

                        isGame -> {
                            val gm = remember(item.body) { MiniGamePayload.decode(item.body) }
                            if (gm != null) {
                                Box(modifier = Modifier.combinedClickable(onClick = {}, onLongClick = onLongClick)) {
                                    LiveMiniGameBubbleCard(
                                        game = gm,
                                        currentUserId = currentUserId,
                                        onUpdateGame = { updated -> onUpdateGame(updated.encode()) }
                                    )
                                }
                            }
                        }

                        isTimeSlot -> {
                            val slots = remember(item.body) { item.body.lines().map { it.trim() }.filter { it.isNotBlank() } }
                            val title = slots.firstOrNull().orEmpty().ifBlank { "اختيار وقت مناسب" }
                            val choices = slots.drop(1)
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color(0xFF1F1F26),
                                modifier = Modifier
                                    .widthIn(min = 230.dp, max = 282.dp)
                                    .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                                    .combinedClickable(onClick = {}, onLongClick = onLongClick)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Rounded.Schedule, null, tint = Color(0xFF38BDF8), modifier = Modifier.size(18.dp))
                                        Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                                    }
                                    choices.forEachIndexed { idx, slot ->
                                        val key = "slot_$idx"
                                        val count = item.reactions.values.count { it == key }
                                        val picked = item.reactions[currentUserId] == key
                                        Surface(
                                            onClick = { onReact(key) },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (picked) Color(0xFF0084FF) else Color(0xFF2B2B34),
                                            modifier = Modifier.fillMaxWidth().height(42.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(slot, color = Color.White, fontSize = 13.sp, fontWeight = if (picked) FontWeight.Bold else FontWeight.Medium)
                                                if (count > 0) Text("($count)", color = Color(0xFFE0F2FE), fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        isPoll -> {
                            val poll = remember(item.body) { PollPayload.decode(item.body) }
                            if (poll != null) {
                                PollBubbleContent(
                                    poll = poll,
                                    reactions = item.reactions,
                                    currentUserId = currentUserId,
                                    isMine = isMine,
                                    onVote = { optIdx -> onReact("opt_$optIdx") },
                                    onLongClick = onLongClick
                                )
                            }
                        }

                        isEvent -> {
                            val event = remember(item.body) { EventPayload.decode(item.body) }
                            if (event != null) {
                                EventBubbleContent(
                                    event = event,
                                    reactions = item.reactions,
                                    currentUserId = currentUserId,
                                    onRsvp = { status -> onReact(status) },
                                    onRemind = {
                                        val trigger = if (event.timeMillis > System.currentTimeMillis()) {
                                            event.timeMillis - 15 * 60_000L
                                        } else {
                                            System.currentTimeMillis() + 60 * 60_000L
                                        }
                                        ReminderReceiver.schedule(
                                            context = context,
                                            title = "موعد: ${event.title}",
                                            body = event.location.ifBlank { event.dateLabel },
                                            triggerAtMillis = trigger.coerceAtLeast(System.currentTimeMillis() + 5_000L)
                                        )
                                        onNotice("تم تفعيل تذكير الحدث")
                                    },
                                    onLongClick = onLongClick
                                )
                            }
                        }

                        else -> {
                            val bgModifier = if (item.deleted) {
                                Modifier.background(Color(0xFF1C1C1E), bubbleShape)
                            } else if (isMine) {
                                Modifier.background(outgoingBrush, bubbleShape)
                            } else {
                                Modifier.background(incomingBg, bubbleShape)
                            }

                            Box(
                                modifier = Modifier
                                    .widthIn(min = 48.dp, max = 278.dp)
                                    .clip(bubbleShape)
                                    .then(bgModifier)
                                    .combinedClickable(
                                        onClick = {
                                            if (item.spoiler && !spoilerRevealed) {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                spoilerRevealed = true
                                            }
                                        },
                                        onLongClick = onLongClick
                                    )
                                    .testTag("message_bubble_${item.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(
                                        horizontal = if (item.kind == "image" && !item.deleted) 2.dp else 13.dp,
                                        vertical = if (item.kind == "image" && !item.deleted) 2.dp else 8.dp
                                    )
                                ) {
                                    if (item.replyToPreview.isNotBlank() && !item.deleted) {
                                        QuotedReplyBox(
                                            senderName = item.replyToSender.ifBlank { "رسالة" },
                                            preview = item.replyToPreview,
                                            isMineBubble = isMine
                                        )
                                        Spacer(Modifier.height(5.dp))
                                    }

                                    when {
                                        item.deleted -> {
                                            Text(
                                                text = "تم حذف هذه الرسالة",
                                                color = ChatMutedText,
                                                fontSize = 14.sp,
                                                fontStyle = FontStyle.Italic
                                            )
                                        }

                                        item.spoiler && !spoilerRevealed -> {
                                            SpoilerHiddenOverlay()
                                        }

                                        item.kind == "voice" -> {
                                            VoiceNoteBubbleContent(
                                                messageId = item.id,
                                                base64 = item.mediaBase64,
                                                durationSec = item.mediaDurationSec,
                                                isMine = isMine,
                                                playingId = playingVoiceId,
                                                progress = voiceProgress,
                                                mime = item.mediaMime.ifBlank { "audio/mp4" },
                                                onTranscribe = onTranscribeVoice
                                            )
                                        }

                                        item.kind == "image" && isViewOnce -> {
                                            val bmp = remember(item.mediaBase64, viewOnceOpened) {
                                                if (viewOnceOpened) null else MajlisMediaHelper.decodeImageBitmap(item.mediaBase64)
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .clickable(enabled = !viewOnceOpened && bmp != null) {
                                                        if (bmp != null) {
                                                            if (onOpenImageWithItem != null) {
                                                                onOpenImageWithItem(item, bmp)
                                                            } else {
                                                                onOpenImage(bmp)
                                                            }
                                                        }
                                                    }
                                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(30.dp)
                                                        .clip(CircleShape)
                                                        .border(
                                                            1.8.dp,
                                                            if (viewOnceOpened) Color(0xFF9CA3AF) else Color.White,
                                                            CircleShape
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (viewOnceOpened) {
                                                        Icon(Icons.Rounded.VisibilityOff, null, tint = Color(0xFF9CA3AF), modifier = Modifier.size(16.dp))
                                                    } else {
                                                        Text("1", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                                    }
                                                }
                                                Text(
                                                    text = if (viewOnceOpened) "تم فتح الصورة" else "صورة تُعرض لمرة واحدة",
                                                    color = if (viewOnceOpened) Color.White.copy(alpha = 0.65f) else Color.White,
                                                    fontSize = (14.sp.value * fontScale).sp,
                                                    fontWeight = if (viewOnceOpened) FontWeight.Normal else FontWeight.SemiBold
                                                )
                                                if (!viewOnceOpened) {
                                                    Icon(Icons.Rounded.Visibility, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }

                                        item.kind == "image" -> {
                                            ImageBubbleContent(
                                                base64 = item.mediaBase64,
                                                caption = item.body,
                                                isMine = isMine,
                                                onOpenFullscreen = { bmp ->
                                                    if (onOpenImageWithItem != null) {
                                                        onOpenImageWithItem(item, bmp)
                                                    } else {
                                                        onOpenImage(bmp)
                                                    }
                                                }
                                            )
                                        }

                                        item.kind == "file" -> {
                                            FileBubbleContent(
                                                fileName = item.mediaName,
                                                mime = item.mediaMime,
                                                base64 = item.mediaBase64,
                                                isMine = isMine
                                            )
                                        }

                                        item.kind == "location" -> {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable {
                                                        val geo = Uri.parse("geo:${item.latitude},${item.longitude}?q=${item.latitude},${item.longitude}(${Uri.encode(item.locationLabel.ifBlank { "موقع" })})")
                                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, geo)) }
                                                            .onFailure { Toast.makeText(context, "تعذر فتح الخريطة", Toast.LENGTH_SHORT).show() }
                                                    }
                                                    .padding(4.dp)
                                            ) {
                                                Icon(Icons.Rounded.LocationOn, null, tint = Color.White, modifier = Modifier.size(22.dp))
                                                Spacer(Modifier.width(8.dp))
                                                Column {
                                                    Text(
                                                        item.locationLabel.ifBlank { "موقع مباشر" },
                                                        color = Color.White,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 14.sp
                                                    )
                                                    Text(
                                                        String.format("%.4f, %.4f", item.latitude, item.longitude),
                                                        color = Color.White.copy(alpha = 0.8f),
                                                        fontFamily = JetBrainsMonoFontFamily,
                                                        fontSize = 11.sp
                                                    )
                                                }
                                            }
                                        }

                                        else -> {
                                            val isLongText = item.body.length > 420 || item.body.count { it == '\n' } >= 15
                                            val shownText = if (isLongText && !textExpanded) item.body.take(420) + "…" else item.body
                                            val rich = remember(shownText) { parseRichChatText(shownText) }
                                            Text(
                                                text = rich,
                                                color = Color.White,
                                                fontSize = (15.5f * fontScale).sp,
                                                lineHeight = (21f * fontScale).sp
                                            )
                                            if (isLongText) {
                                                Text(
                                                    text = if (textExpanded) "عرض أقل" else "قراءة المزيد",
                                                    color = Color(0xFFDBEAFE),
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier
                                                        .padding(top = 4.dp)
                                                        .clickable { textExpanded = !textExpanded }
                                                )
                                            }
                                            if (quickCopyToken != null && onQuickCopy != null) {
                                                Spacer(Modifier.height(6.dp))
                                                Surface(
                                                    onClick = { onQuickCopy(quickCopyToken.label, quickCopyToken.value) },
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = Color.Black.copy(alpha = 0.25f)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        Icon(Icons.Rounded.ContentCopy, null, tint = Color.White, modifier = Modifier.size(13.dp))
                                                        Text(quickCopyToken.label, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                                    }
                                                }
                                            }
                                            if (audioJumpSec != null && onJumpVoiceSec != null) {
                                                Spacer(Modifier.height(6.dp))
                                                Surface(
                                                    onClick = { onJumpVoiceSec(audioJumpSec.toInt()) },
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = Color.Black.copy(alpha = 0.28f)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        Icon(Icons.Rounded.GraphicEq, null, tint = Color(0xFF93C5FD), modifier = Modifier.size(13.dp))
                                                        Text("الانتقال للثانية ${audioJumpSec / 60}:${(audioJumpSec % 60).toString().padStart(2, '0')}", color = Color(0xFFDBEAFE), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                                    }
                                                }
                                            }
                                            if (firstUrl != null) {
                                                Spacer(Modifier.height(6.dp))
                                                LinkPreviewCard(url = firstUrl, isMine = isMine)
                                            }
                                        }
                                    }

                                    if (item.edited && !item.deleted) {
                                        Text(
                                            text = "معدّلة",
                                            color = Color.White.copy(alpha = 0.72f),
                                            fontSize = 10.sp,
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
                                    }

                                    AnimatedVisibility(visible = isTranslating || !translatedText.isNullOrBlank()) {
                                        Row(
                                            modifier = Modifier
                                                .padding(top = 6.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(Color.Black.copy(alpha = 0.24f))
                                                .padding(horizontal = 8.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (isTranslating) {
                                                CircularProgressIndicator(
                                                    color = Color.White,
                                                    strokeWidth = 1.5.dp,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Text("جارٍ الترجمة...", color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp)
                                            } else {
                                                Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFF93C5FD), modifier = Modifier.size(12.dp))
                                                Text(translatedText.orEmpty(), color = Color.White, fontSize = 12.5.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (item.reactions.isNotEmpty()) {
                        ReactionPillsRow(
                            reactions = item.reactions,
                            currentUserId = currentUserId,
                            onToggleEmoji = onReact
                        )
                    }

                    // Mini seen receipt / ticks under mine
                    if (isMine && !isCallLog && isLastInGroup) {
                        Row(
                            modifier = Modifier.padding(top = 2.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(item.timeLabel, fontSize = 10.sp, color = ChatMutedText)
                            if (showReadReceiptAvatar && peerPhotoUrl.isNotBlank()) {
                                AsyncImage(
                                    model = peerPhotoUrl,
                                    contentDescription = "تمت القراءة",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(14.dp).clip(CircleShape)
                                )
                            } else if (item.status.isNotBlank()) {
                                MessageStatusTicks(item.status)
                            }
                        }
                    }
                }
            }
        }
        if (reactionBurstToken > 0 && reactionBurstEmoji.isNotBlank()) {
            Box(
                modifier = Modifier.align(if (isMine) Alignment.CenterEnd else Alignment.CenterStart)
            ) {
                ReactionBurstOverlay(
                    emoji = reactionBurstEmoji,
                    triggerId = reactionBurstToken.toLong(),
                    onFinished = {}
                )
            }
        }
    }
}

@Composable
fun AlbumBubble(
    items: List<DisplayMessageItem>,
    isMine: Boolean,
    showAvatar: Boolean,
    peerPhotoUrl: String,
    outgoingBrush: Brush,
    incomingBg: Color,
    onOpenImage: (Bitmap) -> Unit,
    onLongClick: (DisplayMessageItem) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = if (isMine) Arrangement.Absolute.Right else Arrangement.Absolute.Left,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!isMine) {
            if (showAvatar) {
                AsyncImage(
                    model = items.first().senderPhoto.ifBlank { peerPhotoUrl },
                    contentDescription = items.first().senderName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .padding(end = 7.dp)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1F1F22))
                )
            } else {
                Spacer(Modifier.width(35.dp))
            }
        }
        Box(
            modifier = Modifier
                .widthIn(max = 252.dp)
                .clip(RoundedCornerShape(18.dp))
                .then(if (isMine) Modifier.background(outgoingBrush) else Modifier.background(incomingBg))
                .padding(4.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                items.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        pair.forEach { msg ->
                            val bmp = remember(msg.mediaBase64) { MajlisMediaHelper.decodeImageBitmap(msg.mediaBase64) }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF1C1C1E))
                                    .clickable { if (bmp != null) onOpenImage(bmp) }
                            ) {
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "صورة في الألبوم",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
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
private fun SpoilerHiddenOverlay() {
    val tr = rememberInfiniteTransition(label = "spoilerShimmer")
    val alpha by tr.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "spoilerAlpha"
    )
    Row(
        modifier = Modifier
            .alpha(alpha)
            .padding(vertical = 4.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(Icons.Rounded.VisibilityOff, null, tint = Color.White, modifier = Modifier.size(18.dp))
        Text("رسالة مخفية • اضغط للكشف", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    }
}

@Composable
private fun LinkPreviewCard(url: String, isMine: Boolean) {
    val context = LocalContext.current
    val domain = remember(url) { extractDomain(url) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isMine) Color.Black.copy(alpha = 0.24f) else Color(0xFF333338))
            .clickable {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }.onFailure {
                    Toast.makeText(context, "تعذر فتح الرابط", Toast.LENGTH_SHORT).show()
                }
            }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF0084FF).copy(alpha = 0.25f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Link, null, tint = Color(0xFF60A5FA), modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = domain,
                color = Color.White,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = url,
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 11.sp,
                textDecoration = TextDecoration.Underline,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(Icons.Rounded.OpenInNew, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(15.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PollBubbleContent(
    poll: PollPayload,
    reactions: Map<String, String>,
    currentUserId: String,
    isMine: Boolean,
    onVote: (Int) -> Unit,
    onLongClick: () -> Unit
) {
    val totalVotes = remember(reactions) { reactions.values.count { it.startsWith("opt_") } }
    val myVote = reactions[currentUserId]
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF1F1F26),
        modifier = Modifier
            .widthIn(min = 230.dp, max = 282.dp)
            .border(1.dp, if (isMine) Color(0xFF6A5BFF) else Color(0xFF33333A), RoundedCornerShape(18.dp))
            .combinedClickable(onClick = {}, onLongClick = onLongClick)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Poll, null, tint = Color(0xFFF59E0B), modifier = Modifier.size(18.dp))
                Text("استطلاع رأي", color = Color(0xFFF59E0B), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Text(poll.question, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            poll.options.forEachIndexed { idx, opt ->
                val key = "opt_$idx"
                val count = reactions.values.count { it == key }
                val pct = if (totalVotes > 0) count.toFloat() / totalVotes.toFloat() else 0f
                val selected = myVote == key
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF2C2C34))
                        .border(
                            width = if (selected) 1.5.dp else 0.dp,
                            color = if (selected) Color(0xFF0084FF) else Color.Transparent,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { onVote(idx) }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(pct.coerceIn(0f, 1f))
                            .height(44.dp)
                            .background(Color(0xFF0084FF).copy(alpha = if (selected) 0.42f else 0.25f))
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (selected) "✓ $opt" else opt,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${(pct * 100).roundToInt()}%",
                            color = Color(0xFFD0D2D6),
                            fontSize = 12.sp,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    }
                }
            }
            Text("$totalVotes صوت", color = ChatMutedText, fontSize = 11.sp)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EventBubbleContent(
    event: EventPayload,
    reactions: Map<String, String>,
    currentUserId: String,
    onRsvp: (String) -> Unit,
    onRemind: () -> Unit,
    onLongClick: () -> Unit
) {
    val goingCount = reactions.values.count { it == "going" }
    val maybeCount = reactions.values.count { it == "maybe" }
    val myRsvp = reactions[currentUserId]
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF1F1F26),
        modifier = Modifier
            .widthIn(min = 230.dp, max = 282.dp)
            .border(1.dp, Color(0xFFEC4899).copy(alpha = 0.5f), RoundedCornerShape(18.dp))
            .combinedClickable(onClick = {}, onLongClick = onLongClick)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Event, null, tint = Color(0xFFEC4899), modifier = Modifier.size(18.dp))
                Text("حدث مجدول", color = Color(0xFFEC4899), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Surface(
                    onClick = onRemind,
                    shape = CircleShape,
                    color = Color(0xFF2D2D36),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = "تذكير", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }
            Text(event.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            if (event.dateLabel.isNotBlank() || event.location.isNotBlank()) {
                Text(
                    text = listOf(event.dateLabel, event.location).filter { it.isNotBlank() }.joinToString(" • "),
                    color = ChatMutedText,
                    fontSize = 12.5.sp
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    onClick = { onRsvp("going") },
                    shape = RoundedCornerShape(12.dp),
                    color = if (myRsvp == "going") Color(0xFF22C55E) else Color(0xFF2E2E36),
                    modifier = Modifier.weight(1f).height(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("قادم ($goingCount)", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Surface(
                    onClick = { onRsvp("maybe") },
                    shape = RoundedCornerShape(12.dp),
                    color = if (myRsvp == "maybe") Color(0xFFF59E0B) else Color(0xFF2E2E36),
                    modifier = Modifier.weight(1f).height(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("ربما ($maybeCount)", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AnimatedStickerBubble(raw: String, onLongClick: () -> Unit) {
    val tr = rememberInfiniteTransition(label = "stickerAnim")
    val bounce by tr.animateFloat(
        initialValue = 1f,
        targetValue = 1.16f,
        animationSpec = infiniteRepeatable(tween(520, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bounce"
    )
    val tilt by tr.animateFloat(
        initialValue = -8f,
        targetValue = 8f,
        animationSpec = infiniteRepeatable(tween(460, easing = LinearEasing), RepeatMode.Reverse),
        label = "tilt"
    )
    val emoji = raw.trim().ifBlank { "✨" }
    Box(
        modifier = Modifier
            .combinedClickable(onClick = {}, onLongClick = onLongClick)
            .padding(8.dp)
            .scale(bounce)
            .rotate(tilt)
    ) {
        Text(text = emoji, fontSize = 54.sp)
    }
}
