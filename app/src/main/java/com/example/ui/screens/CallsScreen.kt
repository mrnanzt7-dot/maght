package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.calls.CallAudioState
import com.example.data.ArabicTimeFormatter
import com.example.data.CallSignal
import com.example.data.Channel
import com.example.data.PublicProfile
import com.example.data.StatusLabels
import com.example.data.StoryItem
import com.example.data.UiState
import com.example.ui.theme.CoralDestructive
import com.example.ui.theme.StatusOnline

private val NotifOledBlack = Color(0xFF000000)
private val NotifBlue = Color(0xFF0084FF)
private val NotifMuted = Color(0xFF9BA0A6)
private val NotifAiFabBg = Color(0xFF1E1E22)
private val NotifLastSeenBg = Color(0xFF103018)
private val NotifLastSeenText = Color(0xFF4ADE80)

private sealed interface NotifEntry {
    val key: String
    val timeMillis: Long
    val isNew: Boolean

    data class IncomingCall(val call: CallSignal, override val timeMillis: Long) : NotifEntry {
        override val key: String = "in_${call.id}"
        override val isNew: Boolean = true
    }

    data class CallActivity(val call: CallSignal, override val timeMillis: Long, override val isNew: Boolean) : NotifEntry {
        override val key: String = "call_${call.id}"
    }

    data class StoryActivity(val story: StoryItem, override val timeMillis: Long, override val isNew: Boolean) : NotifEntry {
        override val key: String = "story_${story.id}"
    }

    data class FriendActivity(val profile: PublicProfile, override val timeMillis: Long) : NotifEntry {
        override val key: String = "friend_${profile.userId}"
        override val isNew: Boolean = false
    }
}

/**
 * Notifications tab (الإشعارات) matching user's OLED Messenger screenshot.
 * Driven 100% by real Firestore calls, stories, and profiles.
 */
@Composable
fun CallsScreen(
    currentUserId: String,
    profilesState: UiState<List<PublicProfile>>,
    callsState: UiState<List<CallSignal>>,
    stories: List<StoryItem> = emptyList(),
    favoriteUids: Set<String> = emptySet(),
    voiceChannels: List<Channel> = emptyList(),
    activeVoiceChannelId: String? = null,
    callAudioState: CallAudioState = CallAudioState.IDLE,
    callAudioDetail: String = "",
    callMuted: Boolean = false,
    callSpeakerOn: Boolean = true,
    hasMicPermission: Boolean = true,
    sortMode: String = "online",
    inviteCode: String? = null,
    majlisName: String? = null,
    onSortModeChange: (String) -> Unit = {},
    onCallMember: (PublicProfile) -> Unit,
    onVideoCallMember: (PublicProfile) -> Unit = onCallMember,
    onOpenActiveCallScreen: () -> Unit = {},
    onJoinVoiceChannel: (Channel) -> Unit = {},
    onAnswerCall: (CallSignal) -> Unit,
    onDeclineCall: (CallSignal) -> Unit,
    onEndCall: (CallSignal) -> Unit,
    onToggleCallMute: () -> Unit = {},
    onToggleCallSpeaker: () -> Unit = {},
    onReconnectCallAudio: () -> Unit = {},
    onRequestMicPermission: () -> Unit = {},
    onOpenChat: (String) -> Unit = {},
    onOpenRoomsTab: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenAiAssistant: () -> Unit = {},
    onToggleFavorite: (String) -> Unit = {},
    onQuickStatusChange: (String) -> Unit = {}
) {
    val allProfiles = (profilesState as? UiState.Success)?.data.orEmpty()
    val allCalls = (callsState as? UiState.Success)?.data.orEmpty()
    val dismissedKeys = remember { mutableStateListOf<String>() }

    val now = System.currentTimeMillis()
    val entries = remember(allCalls, stories, allProfiles, currentUserId, dismissedKeys.size) {
        val result = mutableListOf<NotifEntry>()
        val recentCutoff = now - 24L * 60L * 60L * 1000L

        allCalls.forEach { call ->
            val ts = call.updatedAt?.toDate()?.time ?: call.createdAt?.toDate()?.time ?: 0L
            if (call.status == "ringing" && call.calleeId == currentUserId) {
                result += NotifEntry.IncomingCall(call, now)
            } else {
                result += NotifEntry.CallActivity(call, ts, isNew = ts >= recentCutoff || call.status == "missed")
            }
        }

        stories
            .filter { it.userId != currentUserId }
            .forEach { story ->
                val ts = story.createdAt?.toDate()?.time ?: 0L
                result += NotifEntry.StoryActivity(story, ts, isNew = true)
            }

        allProfiles
            .filter { it.userId != currentUserId }
            .sortedByDescending { it.lastSeenAt?.toDate()?.time ?: 0L }
            .take(12)
            .forEach { profile ->
                val ts = profile.lastSeenAt?.toDate()?.time ?: 0L
                result += NotifEntry.FriendActivity(profile, ts)
            }

        result.filterNot { it.key in dismissedKeys }
    }

    val newItems = remember(entries) { entries.filter { it.isNew }.sortedByDescending { it.timeMillis } }
    val olderItems = remember(entries) { entries.filterNot { it.isNew }.sortedByDescending { it.timeMillis } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NotifOledBlack)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Bold white "الإشعارات" header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "الإشعارات",
                    fontSize = 29.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("notifications_screen_title")
                )
            }

            when {
                callsState is UiState.Loading && profilesState is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = NotifBlue)
                    }
                }
                newItems.isEmpty() && olderItems.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Rounded.NotificationsNone,
                            contentDescription = null,
                            tint = NotifMuted,
                            modifier = Modifier.size(54.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "لا توجد إشعارات جديدة حالياً",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "ستظهر هنا المكالمات والقصص ونشاط أصدقائك.",
                            color = NotifMuted,
                            fontSize = 14.sp
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 100.dp)
                    ) {
                        if (newItems.isNotEmpty()) {
                            item(key = "notif_sec_new") {
                                Text(
                                    text = "جديدة",
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                                )
                            }
                            items(newItems, key = { it.key }) { item ->
                                when (item) {
                                    is NotifEntry.IncomingCall -> {
                                        NotificationActionRow(
                                            name = item.call.callerName.ifBlank { "عضو مجلس" },
                                            photoUrl = item.call.callerPhoto,
                                            subtitle = if (item.call.kind == "voice_invite") "يدعوك إلى مكالمة جماعية." else "يتصل بك الآن...",
                                            actionLabel = "رد",
                                            showBlueDot = true,
                                            onPrimaryAction = { onAnswerCall(item.call) },
                                            onDismiss = {
                                                dismissedKeys += item.key
                                                onDeclineCall(item.call)
                                            },
                                            onClick = onOpenActiveCallScreen
                                        )
                                    }
                                    is NotifEntry.CallActivity -> {
                                        val isIncoming = item.call.calleeId == currentUserId
                                        val peerId = if (isIncoming) item.call.callerId else item.call.calleeId
                                        val peerName = if (isIncoming) item.call.callerName else item.call.calleeName
                                        val peerPhoto = allProfiles.firstOrNull { it.userId == peerId }?.photoUrl
                                            ?: if (isIncoming) item.call.callerPhoto else item.call.calleePhoto
                                        val timeTxt = ArabicTimeFormatter.formatRelative(item.call.updatedAt ?: item.call.createdAt)
                                        val desc = when (item.call.status) {
                                            "missed" -> "مكالمة فائتة. $timeTxt"
                                            "declined" -> "تم رفض المكالمة. $timeTxt"
                                            "answered" -> "مكالمة جارية. $timeTxt"
                                            else -> "انتهت المكالمة. $timeTxt"
                                        }
                                        val peerProfile = allProfiles.firstOrNull { it.userId == peerId }
                                        if (item.call.status == "missed" && peerProfile != null) {
                                            NotificationActionRow(
                                                name = peerName.ifBlank { "عضو مجلس" },
                                                photoUrl = peerPhoto,
                                                subtitle = desc,
                                                actionLabel = "رد",
                                                showBlueDot = true,
                                                onPrimaryAction = { onCallMember(peerProfile) },
                                                onDismiss = { dismissedKeys += item.key },
                                                onClick = { onOpenChat(peerId) }
                                            )
                                        } else if (item.call.status == "answered") {
                                            NotificationActionRow(
                                                name = peerName.ifBlank { "عضو مجلس" },
                                                photoUrl = peerPhoto,
                                                subtitle = desc,
                                                actionLabel = "فتح",
                                                showBlueDot = true,
                                                onPrimaryAction = onOpenActiveCallScreen,
                                                onDismiss = { onEndCall(item.call) },
                                                onClick = onOpenActiveCallScreen
                                            )
                                        } else {
                                            NotificationSimpleRow(
                                                name = peerName.ifBlank { "عضو مجلس" },
                                                photoUrl = peerPhoto,
                                                subtitle = desc,
                                                lastActiveBadge = null,
                                                isOnline = peerProfile?.let { StatusLabels.isActivelyOnline(it) } == true,
                                                showBlueDot = true,
                                                onClick = { if (peerId.isNotBlank()) onOpenChat(peerId) }
                                            )
                                        }
                                    }
                                    is NotifEntry.StoryActivity -> {
                                        val timeTxt = ArabicTimeFormatter.formatRelative(item.story.createdAt)
                                        NotificationSimpleRow(
                                            name = item.story.authorName.ifBlank { "عضو مجلس" },
                                            photoUrl = item.story.authorPhoto,
                                            subtitle = "أضاف إلى قصته. $timeTxt",
                                            lastActiveBadge = null,
                                            isOnline = allProfiles.firstOrNull { it.userId == item.story.userId }
                                                ?.let { StatusLabels.isActivelyOnline(it) } == true,
                                            showBlueDot = true,
                                            onClick = { onOpenChat(item.story.userId) }
                                        )
                                    }
                                    is NotifEntry.FriendActivity -> Unit
                                }
                            }
                        }

                        if (olderItems.isNotEmpty()) {
                            item(key = "notif_sec_older") {
                                Text(
                                    text = "قديمة",
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 8.dp)
                                )
                            }
                            items(olderItems, key = { it.key }) { item ->
                                when (item) {
                                    is NotifEntry.CallActivity -> {
                                        val isIncoming = item.call.calleeId == currentUserId
                                        val peerId = if (isIncoming) item.call.callerId else item.call.calleeId
                                        val peerName = if (isIncoming) item.call.callerName else item.call.calleeName
                                        val peerPhoto = allProfiles.firstOrNull { it.userId == peerId }?.photoUrl
                                            ?: if (isIncoming) item.call.callerPhoto else item.call.calleePhoto
                                        val timeTxt = ArabicTimeFormatter.formatRelative(item.call.updatedAt ?: item.call.createdAt)
                                        NotificationSimpleRow(
                                            name = peerName.ifBlank { "عضو مجلس" },
                                            photoUrl = peerPhoto,
                                            subtitle = "انتهت المكالمة. $timeTxt",
                                            lastActiveBadge = null,
                                            isOnline = false,
                                            showBlueDot = true,
                                            onClick = { if (peerId.isNotBlank()) onOpenChat(peerId) }
                                        )
                                    }
                                    is NotifEntry.FriendActivity -> {
                                        val isOnline = StatusLabels.isActivelyOnline(item.profile)
                                        val timeTxt = ArabicTimeFormatter.formatRelative(item.profile.lastSeenAt)
                                        val badge = if (!isOnline && item.profile.lastSeenAt != null) {
                                            shortAgoBadge(item.profile.lastSeenAt.toDate().time)
                                        } else null
                                        NotificationSimpleRow(
                                            name = item.profile.displayName.ifBlank { "عضو مجلس" },
                                            photoUrl = item.profile.photoUrl,
                                            subtitle = "متاح على مجلس. اضغط للدردشة." + if (timeTxt.isNotBlank()) " $timeTxt" else "",
                                            lastActiveBadge = badge,
                                            isOnline = isOnline,
                                            showBlueDot = true,
                                            onClick = { onOpenChat(item.profile.userId) }
                                        )
                                    }
                                    else -> Unit
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating circular AI swirl button at bottom-end matching screenshot
        Surface(
            onClick = onOpenAiAssistant,
            shape = CircleShape,
            color = NotifAiFabBg,
            shadowElevation = 6.dp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 18.dp)
                .size(56.dp)
                .testTag("notifications_ai_fab")
        ) {
            Box(contentAlignment = Alignment.Center) {
                AiSwirlRingIcon(size = 30.dp)
            }
        }
    }
}

@Composable
private fun NotificationActionRow(
    name: String,
    photoUrl: String,
    subtitle: String,
    actionLabel: String,
    showBlueDot: Boolean,
    onPrimaryAction: () -> Unit,
    onDismiss: () -> Unit,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NotificationAvatar(name = name, photoUrl = photoUrl, isOnline = false, badgeText = null)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                color = Color.White,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = Color(0xFFD1D5DB),
                fontSize = 13.5.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Button(
            onClick = onPrimaryAction,
            colors = ButtonDefaults.buttonColors(containerColor = NotifBlue, contentColor = Color.White),
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
            modifier = Modifier.height(48.dp)
        ) {
            Text(actionLabel, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Rounded.Close, contentDescription = "تجاهل", tint = NotifMuted, modifier = Modifier.size(20.dp))
        }
        if (showBlueDot) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(NotifBlue)
            )
        }
    }
}

@Composable
private fun NotificationSimpleRow(
    name: String,
    photoUrl: String,
    subtitle: String,
    lastActiveBadge: String?,
    isOnline: Boolean,
    showBlueDot: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NotificationAvatar(name = name, photoUrl = photoUrl, isOnline = isOnline, badgeText = lastActiveBadge)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                color = Color.White,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = NotifMuted,
                fontSize = 13.5.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(10.dp))
        if (showBlueDot) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(NotifBlue)
            )
        }
    }
}

@Composable
private fun NotificationAvatar(
    name: String,
    photoUrl: String,
    isOnline: Boolean,
    badgeText: String?
) {
    Box(modifier = Modifier.size(56.dp)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(Color(0xFF1F1F22)),
            contentAlignment = Alignment.Center
        ) {
            if (photoUrl.isNotBlank()) {
                AsyncImage(
                    model = photoUrl,
                    contentDescription = name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = name.trim().take(1).ifBlank { "م" },
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        if (isOnline) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(NotifOledBlack)
                    .padding(2.5.dp)
                    .clip(CircleShape)
                    .background(StatusOnline)
            )
        } else if (!badgeText.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .clip(RoundedCornerShape(8.dp))
                    .background(NotifLastSeenBg)
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            ) {
                Text(
                    text = badgeText,
                    color = NotifLastSeenText,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

private fun shortAgoBadge(tsMillis: Long): String? {
    val diffMin = ((System.currentTimeMillis() - tsMillis) / 60_000L).coerceAtLeast(1L)
    return when {
        diffMin < 60L -> "$diffMin د"
        diffMin < 1440L -> "${diffMin / 60L} س"
        else -> null
    }
}
