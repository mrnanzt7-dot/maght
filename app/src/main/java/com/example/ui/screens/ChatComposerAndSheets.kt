package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Reply
import androidx.compose.material.icons.rounded.SentimentSatisfiedAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ArabicTimeFormatter
import com.example.data.PublicProfile
import com.example.ui.theme.CoralDestructive
import kotlinx.coroutines.delay

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatComposerBar(
    draft: String,
    isRecording: Boolean,
    recordingSec: Long,
    isReadOnlyBroadcast: Boolean,
    spoilerArmed: Boolean,
    selectedEffect: String,
    mentionSuggestions: List<PublicProfile>,
    onSelectMention: (String) -> Unit,
    onDraftChange: (String) -> Unit,
    onSendText: () -> Unit,
    onLongPressSendSchedule: () -> Unit,
    onSendThumbsUp: (bigSticker: Boolean) -> Unit,
    onOpenAttach: () -> Unit,
    onTakeCamera: () -> Unit,
    onPickGallery: () -> Unit,
    onToggleRecord: () -> Unit,
    onCancelRecord: () -> Unit,
    onOpenEmojiSheet: () -> Unit,
    onClearEffect: () -> Unit,
    onClearSpoiler: () -> Unit,
    isRecordingPaused: Boolean = false,
    micAmplitude: Float = 0f,
    smartReplies: List<String> = emptyList(),
    calculatorResult: String? = null,
    emojiShortcodeSuggestions: List<Pair<String, String>> = emptyList(),
    onTogglePauseRecord: () -> Unit = {},
    onPickSmartReply: (String) -> Unit = {},
    onInsertCalcResult: (String) -> Unit = {},
    onPickEmojiShortcode: (String, String) -> Unit = { _, _ -> }
) {
    val haptics = LocalHapticFeedback.current
    var thumbPressed by remember { mutableStateOf(false) }
    var thumbGrown by remember { mutableStateOf(false) }
    val thumbScale by animateFloatAsState(
        targetValue = if (thumbGrown) 1.65f else if (thumbPressed) 1.3f else 1f,
        animationSpec = spring(dampingRatio = 0.55f),
        label = "thumbScale"
    )

    LaunchedEffect(thumbPressed) {
        if (thumbPressed) {
            delay(320L)
            if (thumbPressed) {
                thumbGrown = true
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        } else {
            thumbGrown = false
        }
    }

    if (isReadOnlyBroadcast) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF141418))
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(Icons.Rounded.Campaign, null, tint = ChatTopIconBlue, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("قناة بث • المشرف فقط يمكنه إرسال الرسائل", color = ChatMutedText, fontSize = 13.5.sp)
        }
        return
    }

    Column(modifier = Modifier.fillMaxWidth().background(ChatOledBlack)) {
        // Active chips (effect / spoiler)
        AnimatedVisibility(visible = selectedEffect.isNotBlank() || spoilerArmed) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (spoilerArmed) {
                    Surface(
                        onClick = onClearSpoiler,
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF10B981).copy(alpha = 0.22f)
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.VisibilityOff, null, tint = Color(0xFF34D399), modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("رسالة مخفية ✕", color = Color(0xFF34D399), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (selectedEffect.isNotBlank()) {
                    Surface(
                        onClick = onClearEffect,
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFA033FF).copy(alpha = 0.25f)
                    ) {
                        Text("تأثير مفعّل ✕", color = Color(0xFFD8B4FE), fontSize = 11.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                    }
                }
            }
        }

        // @mention autocomplete strip
        AnimatedVisibility(visible = mentionSuggestions.isNotEmpty() || draft.endsWith("@")) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF16161B))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "mention_ai") {
                    Surface(
                        onClick = { onSelectMention("مساعد") },
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF28204A)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFFA78BFA), modifier = Modifier.size(14.dp))
                            Text("@مساعد", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                items(mentionSuggestions.take(6), key = { it.userId }) { p ->
                    Surface(
                        onClick = { onSelectMention(p.displayName) },
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF26262C)
                    ) {
                        Text(
                            text = "@${p.displayName}",
                            color = Color.White,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Inline calculator instant answer chip
        AnimatedVisibility(visible = !calculatorResult.isNullOrBlank()) {
            calculatorResult?.let { result ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF131B26))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = { onInsertCalcResult(result) },
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF0084FF).copy(alpha = 0.25f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.Calculate, null, tint = Color(0xFF60A5FA), modifier = Modifier.size(16.dp))
                            Text("الناتج: $result  (اضغط للإدراج)", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // :emoji shortcode autocomplete strip
        AnimatedVisibility(visible = emojiShortcodeSuggestions.isNotEmpty()) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF16161B))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(emojiShortcodeSuggestions, key = { it.first }) { (code, emoji) ->
                    Surface(
                        onClick = { onPickEmojiShortcode(code, emoji) },
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF26262E)
                    ) {
                        Text(
                            text = "$emoji $code",
                            color = Color.White,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Smart reply suggestion chips
        AnimatedVisibility(visible = smartReplies.isNotEmpty() && draft.isBlank() && !isRecording) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(smartReplies, key = { it }) { reply ->
                    Surface(
                        onClick = { onPickSmartReply(reply) },
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFF1D2230),
                        modifier = Modifier.border(1.dp, Color(0xFF334155), RoundedCornerShape(18.dp))
                    ) {
                        Text(
                            text = reply,
                            color = Color(0xFFE2E8F0),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        if (isRecording) {
            val waveHistory = remember { mutableStateOf(List(16) { 0.2f }) }
            LaunchedEffect(micAmplitude, isRecordingPaused) {
                if (!isRecordingPaused) {
                    waveHistory.value = (waveHistory.value.drop(1) + micAmplitude.coerceIn(0.15f, 1f))
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onCancelRecord, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "إلغاء التسجيل", tint = CoralDestructive)
                }
                IconButton(
                    onClick = onTogglePauseRecord,
                    modifier = Modifier.size(48.dp).testTag("voice_pause_resume_button")
                ) {
                    Icon(
                        imageVector = if (isRecordingPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = if (isRecordingPaused) "استئناف التسجيل" else "إيقاف مؤقت",
                        tint = Color.White
                    )
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(if (isRecordingPaused) Color(0xFF26262C) else Color(0xFF2B1717))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(if (isRecordingPaused) Color(0xFFF59E0B) else CoralDestructive)
                    )
                    Text(
                        ArabicTimeFormatter.formatDuration(recordingSec),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Row(
                        modifier = Modifier.weight(1f).height(24.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        waveHistory.value.forEach { level ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height((level * 22f).coerceIn(4f, 22f).dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (isRecordingPaused) Color(0xFF9CA3AF) else CoralDestructive.copy(alpha = 0.85f))
                            )
                        }
                    }
                }
                Spacer(Modifier.width(6.dp))
                Surface(
                    onClick = onToggleRecord,
                    shape = CircleShape,
                    color = ChatTopIconBlue,
                    modifier = Modifier.size(48.dp).testTag("voice_stop_send_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Stop, contentDescription = "إرسال الصوتية", tint = Color.White)
                    }
                }
            }
            return@Column
        }

        // Physical RTL order guaranteed via explicit LTR row container:
        // [LEFT: 👍/Send] [CENTER: Pill(Smiley + Input)] [RIGHT: Mic, Gallery, Camera, +]
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // LEFT: Send button (when typing) OR growing long-press 👍
                if (draft.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .combinedClickable(
                                onClick = onSendText,
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onLongPressSendSchedule()
                                }
                            )
                            .testTag("chat_send_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "إرسال (اضغط مطولاً للجدولة)",
                            tint = ChatTopIconBlue,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = {
                                        thumbPressed = true
                                        tryAwaitRelease()
                                        val sendBig = thumbGrown
                                        thumbPressed = false
                                        onSendThumbsUp(sendBig)
                                    }
                                )
                            }
                            .testTag("chat_thumbs_up_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ThumbUp,
                            contentDescription = "إرسال إعجاب (اضغط مطولاً لتكبيره)",
                            tint = ChatTopIconBlue,
                            modifier = Modifier.size(26.dp).scale(thumbScale)
                        )
                    }
                }

                // CENTER: Dark pill with Smiley on LEFT + Arabic input pill
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 42.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xFF262628))
                        .padding(start = 2.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onOpenEmojiSheet,
                        modifier = Modifier.size(40.dp).testTag("chat_emoji_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SentimentSatisfiedAlt,
                            contentDescription = "ملصقات وإيموجي",
                            tint = ChatTopIconBlue,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        if (draft.isEmpty()) {
                            Text(
                                text = "رسالة...",
                                color = Color(0xFF9BA0A6),
                                fontSize = 15.5.sp,
                                textAlign = TextAlign.End,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        BasicTextField(
                            value = draft,
                            onValueChange = { if (it.length <= 1500) onDraftChange(it) },
                            textStyle = TextStyle(
                                color = Color.White,
                                fontSize = 15.5.sp,
                                textDirection = TextDirection.ContentOrRtl,
                                textAlign = TextAlign.End
                            ),
                            cursorBrush = SolidColor(ChatTopIconBlue),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { if (draft.isNotBlank()) onSendText() }),
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chat_message_input")
                        )
                    }
                }

                // RIGHT icons: Mic, Gallery, Camera, + (outermost right is +)
                IconButton(
                    onClick = onToggleRecord,
                    modifier = Modifier.size(42.dp).testTag("chat_mic_button")
                ) {
                    Icon(Icons.Rounded.Mic, contentDescription = "تسجيل صوتي", tint = ChatTopIconBlue, modifier = Modifier.size(24.dp))
                }
                IconButton(
                    onClick = onPickGallery,
                    modifier = Modifier.size(42.dp).testTag("chat_gallery_button")
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = "المعرض", tint = ChatTopIconBlue, modifier = Modifier.size(24.dp))
                }
                IconButton(
                    onClick = onTakeCamera,
                    modifier = Modifier.size(42.dp).testTag("chat_camera_button")
                ) {
                    Icon(Icons.Rounded.PhotoCamera, contentDescription = "الكاميرا", tint = ChatTopIconBlue, modifier = Modifier.size(24.dp))
                }
                IconButton(
                    onClick = onOpenAttach,
                    modifier = Modifier.size(42.dp).testTag("chat_attach_button")
                ) {
                    Icon(Icons.Rounded.AddCircle, contentDescription = "مرفقات وأدوات", tint = ChatTopIconBlue, modifier = Modifier.size(25.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmojiAndStickersSheet(
    onSelectEmoji: (String) -> Unit,
    onSendAnimatedSticker: (String) -> Unit,
    onOpenEffectsPicker: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("ملصقات متحركة", "إيموجي", "تأثيرات")
    val emojis = remember {
        listOf(
            "😀", "😂", "🥹", "😍", "😘", "😎", "🤩", "🥳", "😅", "😭",
            "😡", "😱", "🤔", "🤗", "😴", "🫡", "🙌", "👏", "🙏", "👍",
            "❤️", "💜", "💙", "🔥", "✨", "🎉", "💯", "👑", "🌹", "☕",
            "🎮", "⚽", "🚀", "🌟", "💫", "🎶", "📸", "💡", "💎", "🌙"
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF161618),
        contentColor = Color.White
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = Color(0xFF161618),
                contentColor = Color.White,
                indicator = { positions ->
                    if (selectedTab < positions.size) {
                        Box(
                            Modifier
                                .tabIndicatorOffset(positions[selectedTab])
                                .height(3.dp)
                                .background(ChatTopIconBlue)
                        )
                    }
                }
            ) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = {
                            Text(
                                label,
                                fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Normal,
                                color = if (selectedTab == idx) Color.White else ChatMutedText
                            )
                        }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            when (selectedTab) {
                0 -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth().height(250.dp).padding(horizontal = 14.dp)
                    ) {
                        items(LocalAnimatedStickers, key = { it.id }) { st ->
                            Surface(
                                onClick = { onSendAnimatedSticker(st.emoji); onDismiss() },
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xFF24242A)
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(st.emoji, fontSize = 30.sp)
                                    Text(st.label, color = ChatMutedText, fontSize = 11.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }

                1 -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(8),
                        modifier = Modifier.fillMaxWidth().height(250.dp).padding(horizontal = 10.dp)
                    ) {
                        items(emojis) { e ->
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .clickable { onSelectEmoji(e) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(e, fontSize = 24.sp)
                            }
                        }
                    }
                }

                else -> {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("أرسل رسالتك بتأثير بصري مميز", color = Color.White, fontWeight = FontWeight.Bold)
                        Surface(
                            onClick = { onDismiss(); onOpenEffectsPicker() },
                            shape = RoundedCornerShape(18.dp),
                            color = ChatTopIconBlue,
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("اختيار تأثير (قصاصات / قلوب / بالونات)", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text(
                            "ملاحظة: بحث GIF الخارجي يحتاج مفتاح Giphy/Tenor في الإعدادات السرية، وتتوفر حالياً ملصقات متحركة محلية.",
                            color = ChatMutedText,
                            fontSize = 11.5.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessageActionsSheet(
    item: DisplayMessageItem,
    isMine: Boolean,
    canTranslate: Boolean,
    canOcr: Boolean,
    onDismiss: () -> Unit,
    onReact: (String) -> Unit,
    onReply: () -> Unit,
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
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF161618),
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Quick reaction bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF24242A))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                QuickReactionEmojis.forEach { emoji ->
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .clickable { onReact(emoji); onDismiss() },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(emoji, fontSize = 23.sp)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            ActionSheetRow(Icons.Rounded.Reply, "رد") { onReply(); onDismiss() }
            if (item.kind == "text" && item.body.isNotBlank()) {
                ActionSheetRow(Icons.Rounded.ContentCopy, "نسخ النص") { onCopy(); onDismiss() }
            }
            ActionSheetRow(Icons.AutoMirrored.Rounded.Forward, "توجيه") { onForward(); onDismiss() }
            if (canTranslate) {
                ActionSheetRow(Icons.Rounded.Translate, "ترجمة الرسالة") { onTranslate(); onDismiss() }
            }
            if (canOcr) {
                ActionSheetRow(Icons.Rounded.DocumentScanner, "استخراج النص من الصورة") { onOcr(); onDismiss() }
            }
            ActionSheetRow(Icons.Rounded.PushPin, "تثبيت الرسالة") { onPin(); onDismiss() }
            ActionSheetRow(Icons.Rounded.NotificationsActive, "ذكّرني لاحقاً") { onRemindMe(); onDismiss() }
            ActionSheetRow(Icons.Rounded.BookmarkAdd, "حفظ في الرسائل المحفوظة") { onSaveToNotes(); onDismiss() }
            if (isMine && !item.deleted) {
                HorizontalDivider(color = Color(0xFF2B2B32), modifier = Modifier.padding(vertical = 4.dp))
                if (item.kind == "text") {
                    ActionSheetRow(Icons.Rounded.Edit, "تعديل") { onEdit(); onDismiss() }
                }
                ActionSheetRow(Icons.Rounded.DeleteOutline, "حذف الرسالة", CoralDestructive) { onUnsend(); onDismiss() }
            }
        }
    }
}

@Composable
private fun ActionSheetRow(
    icon: ImageVector,
    label: String,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(21.dp))
        Text(label, color = tint, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
