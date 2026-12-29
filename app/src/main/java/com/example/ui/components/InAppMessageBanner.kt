package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.calls.InAppMessagePayload
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val BannerSurface = Color(0xF51A1A23)
private val BannerBorder = Color(0xFF353546)
private val BannerPrimaryBlue = Color(0xFF0084FF)
private val BannerAccentBg = Color(0xFF1F2E4D)
private val BannerAccentBorder = Color(0xFF355086)
private val BannerAccentText = Color(0xFF7BB8FF)
private val BannerInputBg = Color(0xFF262633)
private val BannerInputBorder = Color(0xFF424863)

/**
 * Messenger-authentic floating in-app message banner:
 * - Circular sender avatar with a miniature Majlis app icon badge at bottom corner.
 * - Single clean card with zero duplicated top header text.
 * - Swipe upward smoothly to dismiss.
 * - "رد سريع" smoothly transforms the bottom section into a direct inline reply input + send button.
 */
@Composable
fun InAppMessageBanner(
    payload: InAppMessagePayload?,
    onOpenChat: (InAppMessagePayload) -> Unit,
    onSendQuickReply: (InAppMessagePayload, String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = payload != null,
        enter = slideInVertically(
            initialOffsetY = { -it - 40 },
            animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
        ) + fadeIn(tween(180)),
        exit = slideOutVertically(
            targetOffsetY = { -it - 40 },
            animationSpec = tween(220)
        ) + fadeOut(tween(180)),
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        val current = payload ?: return@AnimatedVisibility
        val scope = rememberCoroutineScope()
        val density = LocalDensity.current
        val haptics = LocalHapticFeedback.current
        val dismissThresholdPx = with(density) { 42.dp.toPx() }
        val dragOffsetY = remember(current.id) { Animatable(0f) }

        var isReplying by remember(current.id) { mutableStateOf(false) }
        var replyDraft by remember(current.id) { mutableStateOf("") }
        var sendingState by remember(current.id) { mutableStateOf(false) }
        val focusRequester = remember(current.id) { FocusRequester() }

        LaunchedEffect(current.id) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }

        // Auto-dismiss after 5.5s when not actively typing a quick reply
        LaunchedEffect(current.id, isReplying, sendingState) {
            if (!isReplying && !sendingState) {
                delay(5_500L)
                onDismiss()
            }
        }

        LaunchedEffect(isReplying) {
            if (isReplying) {
                delay(120L)
                runCatching { focusRequester.requestFocus() }
            }
        }

        fun submitReply() {
            val clean = replyDraft.trim()
            if (clean.isEmpty() || sendingState) return
            sendingState = true
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onSendQuickReply(current, clean)
        }

        val dragAlpha = (1f - (abs(dragOffsetY.value.coerceAtMost(0f)) / (dismissThresholdPx * 3.2f)))
            .coerceIn(0.35f, 1f)

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = BannerSurface,
            shadowElevation = 18.dp,
            border = BorderStroke(0.9.dp, BannerBorder),
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(0, dragOffsetY.value.roundToInt()) }
                .alpha(dragAlpha)
                .pointerInput(current.id) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            scope.launch {
                                if (dragOffsetY.value <= -dismissThresholdPx) {
                                    dragOffsetY.animateTo(-dismissThresholdPx * 4f, tween(160))
                                    onDismiss()
                                } else {
                                    dragOffsetY.animateTo(
                                        0f,
                                        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                                    )
                                }
                            }
                        },
                        onDragCancel = {
                            scope.launch {
                                dragOffsetY.animateTo(0f, spring())
                            }
                        },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            val next = (dragOffsetY.value + dragAmount).coerceAtMost(18f)
                            scope.launch { dragOffsetY.snapTo(next) }
                        }
                    )
                }
                .testTag("in_app_message_banner")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, start = 12.dp, end = 6.dp, bottom = 6.dp)
            ) {
                // Header row: circular sender avatar + tiny Majlis badge, single clean sender name & preview
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onOpenChat(current) }
                        .padding(end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BadgedSenderAvatar(
                        name = current.senderName,
                        photoUrl = current.senderPhotoUrl
                    )

                    Spacer(Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = current.senderName.ifBlank { "عضو مجلس" },
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Text(
                                text = "• الآن",
                                color = Color(0xFF9CA3AF),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = current.messageText,
                            color = Color(0xFFE5E7EB),
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("banner_dismiss_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "إغلاق الإشعار",
                            tint = Color(0xFF9CA3AF),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))

                // Bottom area: smoothly morphs from action buttons -> inline direct reply box
                AnimatedContent(
                    targetState = isReplying,
                    transitionSpec = {
                        (fadeIn(tween(180)) + slideInVertically { it / 3 })
                            .togetherWith(fadeOut(tween(140)) + slideOutVertically { -it / 3 })
                    },
                    label = "banner_reply_morph"
                ) { replyMode ->
                    if (!replyMode) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 60.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Quick Reply trigger
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(BannerAccentBg)
                                    .border(0.8.dp, BannerAccentBorder, RoundedCornerShape(18.dp))
                                    .clickable { isReplying = true }
                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                                    .testTag("banner_quick_reply_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Reply,
                                        contentDescription = null,
                                        tint = BannerAccentText,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "رد سريع",
                                        color = BannerAccentText,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            // Open chat button
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { onOpenChat(current) }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                                    .testTag("banner_open_chat_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "فتح المحادثة",
                                    color = Color(0xFFD1D5DB),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    } else {
                        // Direct inline reply input field + send button
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 4.dp, end = 2.dp, top = 4.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 42.dp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(BannerInputBg)
                                    .border(0.9.dp, BannerInputBorder, RoundedCornerShape(22.dp))
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (replyDraft.isEmpty()) {
                                    Text(
                                        text = "اكتب ردك لـ ${current.senderName.ifBlank { "المرسل" }}...",
                                        color = Color(0xFF8C92A3),
                                        fontSize = 13.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = replyDraft,
                                    onValueChange = { replyDraft = it },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        color = Color.White,
                                        fontSize = 13.5.sp
                                    ),
                                    cursorBrush = SolidColor(BannerPrimaryBlue),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                    keyboardActions = KeyboardActions(onSend = { submitReply() }),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(focusRequester)
                                        .testTag("banner_reply_input")
                                )
                            }

                            val canSend = replyDraft.isNotBlank() && !sendingState
                            IconButton(
                                onClick = { submitReply() },
                                enabled = canSend,
                                modifier = Modifier.testTag("banner_send_reply_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(if (canSend) BannerPrimaryBlue else Color(0xFF2E2E3D)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = "إرسال الرد",
                                        tint = if (canSend) Color.White else Color(0xFF7B8090),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            IconButton(
                                onClick = {
                                    isReplying = false
                                    replyDraft = ""
                                },
                                modifier = Modifier.testTag("banner_cancel_reply_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "إلغاء الرد",
                                    tint = Color(0xFF9CA3AF),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Subtle swipe-up handle indicator
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .size(width = 34.dp, height = 3.5.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0xFF474759))
                )
            }
        }
    }
}

@Composable
private fun BadgedSenderAvatar(
    name: String,
    photoUrl: String
) {
    Box(modifier = Modifier.size(50.dp)) {
        if (photoUrl.isNotBlank()) {
            AsyncImage(
                model = photoUrl,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(48.dp)
                    .align(Alignment.Center)
                    .clip(CircleShape)
                    .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
            )
        } else {
            val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "م"
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .align(Alignment.Center)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF3B82F6), Color(0xFF6366F1))
                        )
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initial,
                    color = Color.White,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Small circular Majlis app icon badge at bottom corner
        Box(
            modifier = Modifier
                .size(19.dp)
                .align(Alignment.BottomEnd)
                .clip(CircleShape)
                .background(BannerSurface)
                .padding(1.8.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.majlis_app_icon_1798447189305),
                contentDescription = "مجلس",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        }
    }
}
