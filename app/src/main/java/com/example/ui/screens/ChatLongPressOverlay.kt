package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Reply
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CoralDestructive
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val ExtendedQuickEmojis = listOf(
    "😀", "😂", "🥹", "😍", "😘", "😎", "🤩", "🥳", "😅", "😭",
    "😡", "😱", "🤔", "🤗", "😴", "🫡", "🙌", "👏", "🙏", "👍",
    "👎", "❤️", "💜", "💙", "💚", "🔥", "✨", "🎉", "💯", "👑",
    "🌹", "☕", "🎮", "⚽", "🚀", "🌟", "💫", "🎶", "🤝", "⚡"
)

/**
 * Messenger-authentic full-screen long-press overlay rendered directly over the blurred chat:
 * - Emoji reaction bar with (+) button ABOVE the highlighted bubble
 * - Highlighted crisp message bubble CENTERED
 * - Compact vertical action menu BELOW (no Close button; tap outside anywhere to dismiss)
 */
@Composable
fun MessengerLongPressOverlay(
    item: DisplayMessageItem,
    isMine: Boolean,
    canTranslate: Boolean,
    canOcr: Boolean,
    outgoingBrush: Brush,
    onDismiss: () -> Unit,
    onReact: (String) -> Unit,
    onReply: () -> Unit,
    onPartialQuote: () -> Unit,
    onBump: () -> Unit,
    onCopy: () -> Unit,
    onForward: () -> Unit,
    onTranslate: () -> Unit,
    onOcr: () -> Unit,
    onPin: () -> Unit,
    onRemindMe: () -> Unit,
    onSaveToNotes: () -> Unit,
    onEdit: () -> Unit,
    onUnsend: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    var showMoreEmojis by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(item.id) { visible = true }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .testTag("long_press_overlay"),
        contentAlignment = Alignment.Center
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(150)) + scaleIn(
                initialScale = 0.90f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1) Emoji Reaction Bar ABOVE with (+) button
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = Color(0xFF202026),
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .border(0.75.dp, Color(0xFF3A3A44), RoundedCornerShape(28.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .testTag("reaction_bar_above")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        QuickReactionEmojis.take(6).forEach { emoji ->
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onReact(emoji)
                                        onDismiss()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(emoji, fontSize = 23.sp)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF32323A))
                                .clickable { showMoreEmojis = !showMoreEmojis }
                                .testTag("reaction_plus_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "إيموجي إضافي",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Expanded emoji grid when (+) tapped
                AnimatedVisibility(visible = showMoreEmojis) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color(0xFF1D1D23),
                        shadowElevation = 10.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 170.dp)
                            .border(0.75.dp, Color(0xFF3A3A44), RoundedCornerShape(20.dp))
                    ) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(8),
                            modifier = Modifier.padding(8.dp)
                        ) {
                            items(ExtendedQuickEmojis) { e ->
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onReact(e)
                                            onDismiss()
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(e, fontSize = 21.sp)
                                }
                            }
                        }
                    }
                }

                // 2) Highlighted Crisp Message Bubble CENTERED
                val previewText = remember(item) {
                    when {
                        item.deleted -> "تم حذف هذه الرسالة"
                        item.spoiler -> "رسالة مخفية"
                        item.kind == "text" || item.kind == "sticker" -> item.body
                        else -> messagePreviewText(item)
                    }
                }
                Box(
                    modifier = Modifier
                        .widthIn(min = 60.dp, max = 290.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .then(
                            if (isMine && !item.deleted) Modifier.background(outgoingBrush)
                            else Modifier.background(Color(0xFF2B2B30))
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = previewText,
                        color = Color.White,
                        fontSize = if (isJumboEmojiMessage(previewText)) 38.sp else 15.5.sp,
                        lineHeight = 22.sp,
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // 3) Compact Action Menu BELOW (tight vertical spacing, NO close button)
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF1E1E24),
                    shadowElevation = 14.dp,
                    modifier = Modifier
                        .widthIn(min = 210.dp, max = 250.dp)
                        .border(0.75.dp, Color(0xFF34343E), RoundedCornerShape(20.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .testTag("long_press_action_menu")
                ) {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        CompactMenuRow(Icons.Rounded.Reply, "رد") { onReply(); onDismiss() }
                        if (item.kind == "text" && item.body.length >= 6 && !item.deleted) {
                            CompactMenuRow(Icons.Rounded.FormatQuote, "اقتباس جزء") { onPartialQuote(); onDismiss() }
                        }
                        if (!item.deleted) {
                            CompactMenuRow(Icons.Rounded.Undo, "تذكير (Bump)") { onBump(); onDismiss() }
                        }
                        if (item.kind == "text" && item.body.isNotBlank()) {
                            CompactMenuRow(Icons.Rounded.ContentCopy, "نسخ") { onCopy(); onDismiss() }
                        }
                        CompactMenuRow(Icons.AutoMirrored.Rounded.Forward, "توجيه") { onForward(); onDismiss() }
                        if (canTranslate) {
                            CompactMenuRow(Icons.Rounded.Translate, "ترجمة") { onTranslate(); onDismiss() }
                        }
                        if (canOcr) {
                            CompactMenuRow(Icons.Rounded.DocumentScanner, "قراءة النص (OCR)") { onOcr(); onDismiss() }
                        }
                        CompactMenuRow(Icons.Rounded.PushPin, "تثبيت") { onPin(); onDismiss() }
                        CompactMenuRow(Icons.Rounded.NotificationsActive, "ذكّرني لاحقاً") { onRemindMe(); onDismiss() }
                        CompactMenuRow(Icons.Rounded.BookmarkAdd, "حفظ") { onSaveToNotes(); onDismiss() }
                        if (isMine && !item.deleted) {
                            HorizontalDivider(color = Color(0xFF2E2E38), modifier = Modifier.padding(vertical = 2.dp))
                            if (item.kind == "text") {
                                CompactMenuRow(Icons.Rounded.Edit, "تعديل") { onEdit(); onDismiss() }
                            }
                            CompactMenuRow(Icons.Rounded.DeleteOutline, "حذف", tint = CoralDestructive) {
                                onUnsend()
                                onDismiss()
                            }
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun CompactMenuRow(
    icon: ImageVector,
    label: String,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(19.dp))
        Text(
            text = label,
            color = tint,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Spring-bounce emoji reaction burst scattering 4 miniature copies around the bubble for ~900ms.
 */
@Composable
fun ReactionBurstOverlay(
    emoji: String,
    triggerId: Long,
    onFinished: () -> Unit
) {
    if (emoji.isBlank() || triggerId == 0L) return
    val progress = remember(triggerId) { Animatable(0f) }
    val popScale = remember(triggerId) { Animatable(0.4f) }

    LaunchedEffect(triggerId) {
        val job1 = launch {
            popScale.animateTo(1.28f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium))
            popScale.animateTo(1.0f, tween(180))
        }
        val job2 = launch {
            progress.animateTo(1f, tween(760, easing = FastOutSlowInEasing))
        }
        job1.join()
        job2.join()
        delay(80L)
        onFinished()
    }

    val p = progress.value
    val alpha = (1f - p * 1.1f).coerceIn(0f, 1f)
    val angles = listOf(-45.0, -135.0, 20.0, 160.0)

    Box(modifier = Modifier.size(110.dp), contentAlignment = Alignment.Center) {
        Text(
            text = emoji,
            fontSize = 36.sp,
            modifier = Modifier
                .scale(popScale.value)
                .alpha(alpha)
        )
        angles.forEachIndexed { idx, deg ->
            val rad = Math.toRadians(deg + idx * 7.0)
            val dist = (18f + 56f * p)
            val ox = (cos(rad) * dist).roundToInt()
            val oy = (sin(rad) * dist - (18f * p)).roundToInt()
            Text(
                text = emoji,
                fontSize = 18.sp,
                modifier = Modifier
                    .offset { IntOffset(ox, oy) }
                    .alpha((1f - p * 1.25f).coerceIn(0f, 1f))
            )
        }
    }
}
