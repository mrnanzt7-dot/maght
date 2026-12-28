package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RemoveRedEye
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.ArabicTimeFormatter
import com.example.data.CallSignal
import com.example.data.Channel
import com.example.data.DirectThread
import com.example.data.Majlis
import com.example.data.PublicProfile
import com.example.data.StatusLabels
import com.example.data.StoryItem
import com.example.data.UiState
import com.example.ui.components.AvatarCircle
import com.example.ui.theme.CoralDestructive
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusOnline
import kotlinx.coroutines.delay

// Exact dark OLED surface tokens matched to the user's reference design
private val OledBlack = Color(0xFF000000)
private val SearchPillBg = Color(0xFF262626)
private val SearchHintColor = Color(0xFF9BA0A6)
private val NotePillBg = Color(0xFF323234)
private val AddStoryBadgeBg = Color(0xFF303032)
private val ActiveCallPillBg = Color(0xFF1E8E4E)
private val LastActivePillBg = Color(0xFF142A1B)
private val LastActivePillText = Color(0xFF5EE07F)
private val MessengerBlue = Color(0xFF0084FF)
private val RowSubtitleGray = Color(0xFFA8ABB0)
private val StoryLabelColor = Color(0xFFE4E6EB)
private val RedBadgeColor = Color(0xFFFF3B30)
private val AiFabBg = Color(0xFF222224)

private data class HomeChatRow(
    val uid: String,
    val title: String,
    val subtitle: String,
    val timeLabel: String,
    val photoUrl: String,
    val status: String,
    val lastActivePill: String = "",
    val isUnreadHighlight: Boolean,
    val lastSenderIsMe: Boolean = false,
    val lastMessageRead: Boolean = false,
    val isFavorite: Boolean,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val isRequest: Boolean = false,
    val isWork: Boolean = false,
    val isMissedCallReplyPrompt: Boolean = false,
    val isThumbsUpOnly: Boolean = false,
    val draftText: String = "",
    val profile: PublicProfile?,
    val threadId: String? = null
)

private fun formatLastActiveShort(profile: PublicProfile?): String {
    val millis = profile?.lastSeenAt?.toDate()?.time ?: return ""
    val diffMin = ((System.currentTimeMillis() - millis) / 60_000L).coerceAtLeast(1L)
    return when {
        diffMin < 60L -> "${diffMin} د"
        diffMin < 1440L -> "${diffMin / 60L} س"
        else -> ""
    }
}

@Composable
fun DirectMessagesScreen(
    currentUserId: String,
    profilesState: UiState<List<PublicProfile>>,
    threadsState: UiState<List<DirectThread>>,
    callsState: UiState<List<CallSignal>> = UiState.Success(emptyList()),
    favoriteUids: Set<String> = emptySet(),
    pinnedChatUids: Set<String> = emptySet(),
    archivedUids: Set<String> = emptySet(),
    acceptedRequestUids: Set<String> = emptySet(),
    savedMessagesCount: Int = 0,
    workUids: Set<String> = emptySet(),
    drafts: Map<String, String> = emptyMap(),
    nicknames: Map<String, String> = emptyMap(),
    majlises: List<Majlis> = emptyList(),
    blockedUids: Set<String> = emptySet(),
    stories: List<StoryItem> = emptyList(),
    voiceChannels: List<Channel> = emptyList(),
    activeVoiceChannelId: String? = null,
    inviteCode: String? = null,
    majlisName: String? = null,
    onOpenChat: (String) -> Unit,
    onCallMember: (PublicProfile) -> Unit,
    onToggleFavorite: (String) -> Unit = {},
    onTogglePinChat: (String) -> Unit = {},
    onSetArchived: (String, Boolean) -> Unit = { _, _ -> },
    onAcceptRequest: (String) -> Unit = {},
    onDeclineRequest: (String) -> Unit = {},
    onOpenSavedMessages: () -> Unit = {},
    onToggleWorkFolder: (String) -> Unit = {},
    onOpenMajlis: (Majlis) -> Unit = {},
    onJoinVoiceChannel: (Channel) -> Unit = {},
    onAnswerCall: (CallSignal) -> Unit = {},
    onDeclineCall: (CallSignal) -> Unit = {},
    onEndCall: (CallSignal) -> Unit = {},
    onOpenActiveCallScreen: () -> Unit = {},
    onUpdateNote: (String) -> Unit = {},
    onQuickStatusChange: (String) -> Unit = {},
    onPublishStory: (String, String, String, String, Long) -> Unit = { _, _, _, _, _ -> },
    onDeleteStory: (String) -> Unit = {},
    observeStoryViewers: (String) -> kotlinx.coroutines.flow.Flow<List<com.example.data.StoryViewer>> = { kotlinx.coroutines.flow.flowOf(emptyList()) },
    onStoryViewed: (StoryItem) -> Unit = {},
    onStoryReact: (StoryItem, String) -> Unit = { _, _ -> },
    onStoryReply: (StoryItem, String) -> Unit = { _, _ -> },
    onOpenAiAssistant: () -> Unit = {},
    onOpenRoomsTab: () -> Unit = {},
    onOpenSettingsTab: () -> Unit = {},
    globalAnnouncement: com.example.data.GlobalAnnouncement? = null,
    lockedChatUids: Set<String> = emptySet(),
    isDecoyMode: Boolean = false,
    onToggleLockChat: (String) -> Unit = {},
    onFetchPeekMessages: (suspend (String) -> List<com.example.data.DirectMessage>)? = null,
    onQuickStatusText: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    var showLockedOnly by remember { mutableStateOf(false) }
    var unreadOnlyFilter by remember { mutableStateOf(false) }
    var dismissedAnnText by remember { mutableStateOf("") }
    var peekRow by remember { mutableStateOf<HomeChatRow?>(null) }
    var peekLoading by remember { mutableStateOf(false) }
    var peekMessages by remember { mutableStateOf<List<com.example.data.DirectMessage>>(emptyList()) }

    var query by remember { mutableStateOf("") }
    var showNoteDialog by remember { mutableStateOf(false) }
    var showComposeDialog by remember { mutableStateOf(false) }
    var showArchivedDialog by remember { mutableStateOf(false) }
    var showRequestsDialog by remember { mutableStateOf(false) }
    var selectedRowForMenu by remember { mutableStateOf<HomeChatRow?>(null) }
    var showStoryComposer by remember { mutableStateOf(false) }
    var viewingStory by remember { mutableStateOf<StoryItem?>(null) }

    val allProfiles = (profilesState as? UiState.Success)?.data.orEmpty()
    val myProfile = allProfiles.firstOrNull { it.userId == currentUserId }
    val threads = (threadsState as? UiState.Success)?.data.orEmpty()
        .filter { t -> t.participantUids.none { it != currentUserId && it in blockedUids } }
    val visibleStories = remember(stories, blockedUids) {
        stories.filter { it.userId !in blockedUids }
    }
    val calls = (callsState as? UiState.Success)?.data.orEmpty()
    val liveCall = calls.firstOrNull { it.status == "ringing" || it.status == "answered" }
    val missedCallsCount = remember(calls, currentUserId) {
        calls.count { it.calleeId == currentUserId && (it.status == "missed" || it.status == "ringing") }
    }
    val latestCallByPeer = remember(calls, currentUserId) {
        val map = mutableMapOf<String, CallSignal>()
        calls.forEach { c ->
            val peerId = if (c.callerId == currentUserId) c.calleeId else c.callerId
            if (peerId.isNotBlank() && peerId !in map) {
                map[peerId] = c
            }
        }
        map
    }

    var activeElapsedSec by remember(liveCall?.id, liveCall?.status) { mutableLongStateOf(0L) }
    LaunchedEffect(liveCall?.id, liveCall?.status) {
        if (liveCall?.status == "answered") {
            val baseMillis = liveCall.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
            while (true) {
                activeElapsedSec = ((System.currentTimeMillis() - baseMillis) / 1000L).coerceAtLeast(0L)
                delay(1000L)
            }
        } else {
            activeElapsedSec = 0L
        }
    }

    val otherProfiles = remember(allProfiles, currentUserId, favoriteUids, blockedUids) {
        allProfiles
            .filter { it.userId != currentUserId && it.userId !in blockedUids }
            .sortedWith(
                compareByDescending<PublicProfile> { it.status == "in_voice" }
                    .thenByDescending { StatusLabels.isActivelyOnline(it) }
                    .thenByDescending { it.userId in favoriteUids }
                    .thenByDescending { it.bio.isNotBlank() }
                    .thenBy { it.displayName.lowercase() }
            )
    }

    val allRows = remember(otherProfiles, threads, latestCallByPeer, currentUserId, favoriteUids, pinnedChatUids, archivedUids, acceptedRequestUids, workUids, drafts, nicknames) {
        val threadByPeer = mutableMapOf<String, DirectThread>()
        threads.forEach { thread ->
            val peerId = thread.participantUids.firstOrNull { it != currentUserId } ?: return@forEach
            threadByPeer[peerId] = thread
        }

        val combined = mutableListOf<HomeChatRow>()

        // Pinned chats (max 3) first, then favorites, then latest threads
        threads
            .sortedWith(
                compareByDescending<DirectThread> { t ->
                    val peerId = t.participantUids.firstOrNull { it != currentUserId }.orEmpty()
                    peerId in pinnedChatUids
                }.thenByDescending { t ->
                    val peerId = t.participantUids.firstOrNull { it != currentUserId }.orEmpty()
                    peerId in favoriteUids
                }.thenByDescending { it.updatedAt?.toDate()?.time ?: 0L }
            )
            .forEach { thread ->
                val peerId = thread.participantUids.firstOrNull { it != currentUserId } ?: return@forEach
                val profile = otherProfiles.firstOrNull { it.userId == peerId }
                val rawName = profile?.displayName ?: "عضو مجلس"
                val name = nicknames[peerId]?.takeIf { it.isNotBlank() } ?: rawName
                val isFromMe = thread.lastSenderId == currentUserId
                val isRead = thread.lastMessageStatus == "read"
                val rawMsg = thread.lastMessage.trim()
                val isThumbsUp = rawMsg == "👍"
                val latestCall = latestCallByPeer[peerId]
                val callTime = latestCall?.updatedAt?.toDate()?.time ?: 0L
                val threadTime = thread.updatedAt?.toDate()?.time ?: 0L
                val showMissedCall = latestCall != null &&
                    (latestCall.status == "missed" || latestCall.status == "declined") &&
                    callTime >= threadTime

                val snippet = when {
                    showMissedCall && latestCall?.calleeId == currentUserId ->
                        "وردتك مكالمة صوتية من $name لم يتم الرد..."
                    showMissedCall ->
                        "انتهت المكالمة."
                    isThumbsUp ->
                        if (isFromMe) "أنت: " else ""
                    else -> {
                        val prefix = if (isFromMe) "أنت: " else ""
                        (prefix + rawMsg).ifBlank { "ابدأ المحادثة الآن" }
                    }
                }
                val isOnlineNow = StatusLabels.isActivelyOnline(profile)
                val peerStatus = when {
                    isOnlineNow -> if (profile?.status == "in_voice") "in_voice" else "online"
                    profile?.status == "dnd" -> "dnd"
                    else -> "offline"
                }
                combined.add(
                    HomeChatRow(
                        uid = peerId,
                        title = name,
                        subtitle = snippet,
                        timeLabel = ArabicTimeFormatter.formatShortTime(
                            if (showMissedCall) latestCall?.updatedAt else thread.updatedAt
                        ),
                        photoUrl = profile?.photoUrl.orEmpty(),
                        status = peerStatus,
                        lastActivePill = if (!isOnlineNow) formatLastActiveShort(profile) else "",
                        isUnreadHighlight = thread.lastSenderId.isNotBlank() && !isFromMe && !isRead,
                        lastSenderIsMe = isFromMe && !showMissedCall,
                        lastMessageRead = isRead,
                        isFavorite = peerId in favoriteUids,
                        isPinned = peerId in pinnedChatUids,
                        isArchived = peerId in archivedUids,
                        isRequest = !isFromMe && thread.lastSenderId.isNotBlank() &&
                            peerId !in acceptedRequestUids && peerId !in favoriteUids &&
                            peerId !in pinnedChatUids && thread.lastMessageStatus != "read",
                        isWork = peerId in workUids,
                        isMissedCallReplyPrompt = showMissedCall,
                        isThumbsUpOnly = isThumbsUp && !showMissedCall,
                        draftText = drafts["dm_$peerId"].orEmpty().trim(),
                        profile = profile,
                        threadId = thread.id
                    )
                )
            }

        // Remaining members without threads yet
        otherProfiles.forEach { person ->
            if (person.userId !in threadByPeer) {
                val isOnlineNow = StatusLabels.isActivelyOnline(person)
                val sub = if (isOnlineNow) {
                    "متصل الآن"
                } else {
                    StatusLabels.presenceText(person).ifBlank { "اضغط لبدء المحادثة" }
                }
                val name = nicknames[person.userId]?.takeIf { it.isNotBlank() } ?: person.displayName
                val peerStatus = when {
                    isOnlineNow -> if (person.status == "in_voice") "in_voice" else "online"
                    person.status == "dnd" -> "dnd"
                    else -> "offline"
                }
                combined.add(
                    HomeChatRow(
                        uid = person.userId,
                        title = name,
                        subtitle = sub,
                        timeLabel = "",
                        photoUrl = person.photoUrl,
                        status = peerStatus,
                        lastActivePill = if (!isOnlineNow) formatLastActiveShort(person) else "",
                        isUnreadHighlight = false,
                        lastSenderIsMe = false,
                        lastMessageRead = false,
                        isFavorite = person.userId in favoriteUids,
                        isPinned = person.userId in pinnedChatUids,
                        isArchived = person.userId in archivedUids,
                        isWork = person.userId in workUids,
                        draftText = drafts["dm_${person.userId}"].orEmpty().trim(),
                        profile = person
                    )
                )
            }
        }
        combined
    }

    val requestRows = remember(allRows) { allRows.filter { it.isRequest && !it.isArchived } }
    val archivedRows = remember(allRows) { allRows.filter { it.isArchived } }
    val unreadCount = remember(allRows) { allRows.count { it.isUnreadHighlight && !it.isArchived && !it.isRequest } }
    val topBadgeCount = unreadCount + missedCallsCount + requestRows.size

    val rows = remember(allRows, query, lockedChatUids, showLockedOnly, isDecoyMode, unreadOnlyFilter) {
        allRows
            .filter { !it.isArchived && !it.isRequest }
            .filter { row ->
                val isLocked = row.uid in lockedChatUids
                if (isDecoyMode) !isLocked
                else if (showLockedOnly) isLocked
                else !isLocked
            }
            .filter { !unreadOnlyFilter || it.isUnreadHighlight }
            .filter {
                query.isBlank() ||
                    it.title.contains(query, ignoreCase = true) ||
                    it.subtitle.contains(query, ignoreCase = true) ||
                    it.draftText.contains(query, ignoreCase = true) ||
                    (it.profile?.usernameTag?.contains(query, ignoreCase = true) == true)
            }
            .sortedByDescending { it.isPinned }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Exact Top Bar: bold white "مجلس" on Start (Right in RTL), Compose + Rooms/Badge on End (Left in RTL)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 8.dp, top = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "مجلس",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    letterSpacing = (-0.5).sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Visible,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_app_title")
                )

                IconButton(
                    onClick = { showComposeDialog = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("home_compose_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.BorderColor,
                        contentDescription = "محادثة جديدة",
                        tint = Color.White,
                        modifier = Modifier.size(25.dp)
                    )
                }

                Box(contentAlignment = Alignment.Center) {
                    IconButton(
                        onClick = onOpenRoomsTab,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("home_rooms_shortcut_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Groups,
                                contentDescription = "الغرف والمجالس",
                                tint = OledBlack,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    if (topBadgeCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = (-4).dp, y = 4.dp)
                                .size(width = 20.dp, height = 20.dp)
                                .clip(CircleShape)
                                .background(RedBadgeColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = topBadgeCount.coerceAtMost(9).toString(),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 2. Exact Pill Search Bar (#262626): Search glass on right (start), right-aligned text
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = SearchPillBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .height(44.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = SearchHintColor,
                        modifier = Modifier.size(23.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (query.isEmpty()) {
                            Text(
                                text = "اسأل المساعد أو ابحث",
                                color = SearchHintColor,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Normal,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    textDirection = TextDirection.Rtl,
                                    textAlign = TextAlign.Start
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = Color.White,
                                fontSize = 16.sp,
                                textDirection = TextDirection.Rtl,
                                textAlign = TextAlign.Start
                            ),
                            cursorBrush = SolidColor(MessengerBlue),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dm_search_input")
                        )
                    }
                    if (query.isNotEmpty()) {
                        IconButton(
                            onClick = { query = "" },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "مسح البحث",
                                tint = SearchHintColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // Global Admin Announcement Banner from Firestore
            if (globalAnnouncement != null && globalAnnouncement.active && globalAnnouncement.message.isNotBlank() && dismissedAnnText != globalAnnouncement.message) {
                Surface(
                    color = Color(0xFF1A2540),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("📢", fontSize = 15.sp)
                        Text(
                            text = globalAnnouncement.message,
                            color = Color(0xFFE0F2FE),
                            fontSize = 12.5.sp,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { dismissedAnnText = globalAnnouncement.message }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "إخفاء", tint = Color(0xFF93C5FD), modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            if (profilesState is UiState.Loading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MessengerBlue)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 104.dp)
                ) {
                    // Active Call Banner only when ringing or in call
                    if (liveCall != null) {
                        val isIncoming = liveCall.calleeId == currentUserId
                        val peerName = if (isIncoming) liveCall.callerName else liveCall.calleeName
                        item(key = "live_call_banner") {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MessengerBlue,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable(onClick = onOpenActiveCallScreen)
                                    .testTag("home_live_call_banner")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AvatarCircle(peerName, "", size = 44.dp, speaking = true)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            peerName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = when {
                                                liveCall.status == "ringing" && isIncoming -> "يرن عليك الآن..."
                                                liveCall.status == "ringing" -> "جاري الرنين..."
                                                else -> "متصل • ${ArabicTimeFormatter.formatDuration(activeElapsedSec)}"
                                            },
                                            fontFamily = if (liveCall.status == "answered") JetBrainsMonoFontFamily else null,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.88f)
                                        )
                                    }
                                    if (liveCall.status == "ringing" && isIncoming) {
                                        FilledIconButton(
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onDeclineCall(liveCall)
                                            },
                                            modifier = Modifier.size(48.dp),
                                            colors = IconButtonDefaults.filledIconButtonColors(
                                                containerColor = CoralDestructive,
                                                contentColor = Color.White
                                            )
                                        ) {
                                            Icon(Icons.Rounded.CallEnd, contentDescription = "رفض")
                                        }
                                        Spacer(Modifier.width(6.dp))
                                        FilledIconButton(
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onAnswerCall(liveCall)
                                            },
                                            modifier = Modifier.size(48.dp),
                                            colors = IconButtonDefaults.filledIconButtonColors(
                                                containerColor = StatusOnline,
                                                contentColor = Color(0xFF04140A)
                                            )
                                        ) {
                                            Icon(Icons.Rounded.Call, contentDescription = "رد")
                                        }
                                    } else {
                                        FilledIconButton(
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onEndCall(liveCall)
                                            },
                                            modifier = Modifier.size(48.dp),
                                            colors = IconButtonDefaults.filledIconButtonColors(
                                                containerColor = CoralDestructive,
                                                contentColor = Color.White
                                            )
                                        ) {
                                            Icon(Icons.Rounded.CallEnd, contentDescription = "إنهاء")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 3. Single Horizontal Notes & Stories Row (NO extra filter chips below!)
                    item(key = "stories_and_notes_strip") {
                        val storyByUser = remember(visibleStories) {
                            visibleStories.groupBy { it.userId }.mapValues { it.value.first() }
                        }
                        val myStory = storyByUser[currentUserId]
                        val storyOnlyPeers = remember(visibleStories, otherProfiles, currentUserId) {
                            val profileIds = otherProfiles.map { it.userId }.toSet()
                            visibleStories
                                .filter { it.userId != currentUserId && it.userId !in profileIds }
                                .distinctBy { it.userId }
                        }

                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            item(key = "my_note_and_story_tile") {
                                val myNote = myProfile?.bio?.trim().orEmpty()
                                ReferenceStoryTile(
                                    name = "إضافة قصة",
                                    photoUrl = myProfile?.photoUrl.orEmpty(),
                                    bubbleText = myNote.ifBlank { "الأجواء اليوم..." },
                                    isInCallBadge = false,
                                    showOnlineDot = false,
                                    hasStoryRing = myStory != null,
                                    showAddStoryBadge = true,
                                    onAvatarClick = {
                                        if (myStory != null) viewingStory = myStory else showStoryComposer = true
                                    },
                                    onBubbleClick = { showNoteDialog = true },
                                    onBadgeClick = { showStoryComposer = true },
                                    modifier = Modifier.testTag("create_note_tile")
                                )
                            }

                            items(otherProfiles, key = { "note_${it.userId}" }) { person ->
                                val shortName = person.displayName.trim().substringBefore(" ").ifBlank { person.displayName }
                                val friendStory = storyByUser[person.userId]
                                val isInVoice = person.status == "in_voice"
                                ReferenceStoryTile(
                                    name = shortName,
                                    photoUrl = person.photoUrl,
                                    bubbleText = if (isInVoice) null else person.bio.trim().takeIf { it.isNotEmpty() },
                                    isInCallBadge = isInVoice,
                                    showOnlineDot = StatusLabels.isActivelyOnline(person),
                                    hasStoryRing = friendStory != null,
                                    showAddStoryBadge = false,
                                    onAvatarClick = {
                                        if (friendStory != null) viewingStory = friendStory
                                        else onOpenChat(person.userId)
                                    },
                                    onBubbleClick = { onOpenChat(person.userId) },
                                    onBadgeClick = null,
                                    modifier = Modifier.testTag("active_note_${person.userId}")
                                )
                            }

                            items(storyOnlyPeers, key = { "st_only_${it.id}" }) { st ->
                                val shortName = st.authorName.trim().substringBefore(" ").ifBlank { st.authorName }
                                ReferenceStoryTile(
                                    name = shortName,
                                    photoUrl = st.authorPhoto,
                                    bubbleText = null,
                                    isInCallBadge = false,
                                    showOnlineDot = false,
                                    hasStoryRing = true,
                                    showAddStoryBadge = false,
                                    onAvatarClick = { viewingStory = st },
                                    onBubbleClick = { viewingStory = st },
                                    onBadgeClick = null,
                                    modifier = Modifier.testTag("story_only_${st.userId}")
                                )
                            }
                        }
                    }

                    // Quick folders: Saved Messages, Message Requests, Archived Chats
                    if (query.isBlank()) {
                        item(key = "home_quick_folders") {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xFF141418))
                                        .clickable(onClick = onOpenSavedMessages)
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                        .testTag("home_saved_messages_row"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier.size(36.dp).clip(CircleShape).background(MessengerBlue),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Bookmark, null, tint = Color.White, modifier = Modifier.size(19.dp))
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Text("الرسائل المحفوظة", color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    if (savedMessagesCount > 0) {
                                        Text("$savedMessagesCount", color = RowSubtitleGray, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                // Quick Status Chips
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(vertical = 4.dp)
                                ) {
                                    items(listOf("يشرب قهوة ☕", "جاهز للعب 🎮", "بطارية ضعيفة 🪫")) { st ->
                                        Surface(
                                            onClick = { onQuickStatusText(st) },
                                            shape = RoundedCornerShape(16.dp),
                                            color = Color(0xFF1A1A22)
                                        ) {
                                            Text(
                                                text = st,
                                                color = Color(0xFFD1D5DB),
                                                fontSize = 12.sp,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                    if (!isDecoyMode && lockedChatUids.isNotEmpty()) {
                                        item(key = "locked_toggle") {
                                            Surface(
                                                onClick = { showLockedOnly = !showLockedOnly },
                                                shape = RoundedCornerShape(16.dp),
                                                color = if (showLockedOnly) MessengerBlue else Color(0xFF231C2B)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(Icons.Rounded.Lock, null, tint = Color.White, modifier = Modifier.size(13.dp))
                                                    Text(if (showLockedOnly) "عرض الكل" else "مقفلة (${lockedChatUids.size})", color = Color.White, fontSize = 12.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                                if (requestRows.isNotEmpty() || archivedRows.isNotEmpty()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        if (requestRows.isNotEmpty()) {
                                            Surface(
                                                onClick = { showRequestsDialog = true },
                                                shape = RoundedCornerShape(14.dp),
                                                color = Color(0xFF1D1A2B),
                                                modifier = Modifier.weight(1f).height(46.dp).testTag("home_requests_folder")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(Icons.Rounded.MarkEmailUnread, null, tint = Color(0xFFA78BFA), modifier = Modifier.size(18.dp))
                                                    Text("طلبات (${requestRows.size})", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                                }
                                            }
                                        }
                                        if (archivedRows.isNotEmpty()) {
                                            Surface(
                                                onClick = { showArchivedDialog = true },
                                                shape = RoundedCornerShape(14.dp),
                                                color = Color(0xFF16161A),
                                                modifier = Modifier.weight(1f).height(46.dp).testTag("home_archived_folder")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(Icons.Rounded.Archive, null, tint = RowSubtitleGray, modifier = Modifier.size(18.dp))
                                                    Text("المؤرشفة (${archivedRows.size})", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 4. Clean Borderless Messenger Chat List with Swipe-to-Archive
                    if (rows.isEmpty()) {
                        item(key = "empty_chats") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 28.dp, vertical = 48.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(CircleShape)
                                        .background(SearchPillBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Groups, null, tint = MessengerBlue, modifier = Modifier.size(34.dp))
                                }
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    text = if (query.isNotBlank()) "ما في نتائج مطابقة" else "أصدقاؤك سيظهرون هنا",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "ادعُ صاحبك أو افتح الغرف الصوتية، وأول ما يدخل يظهر هنا فوراً.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = RowSubtitleGray,
                                    textAlign = TextAlign.Center
                                )
                                if (query.isBlank()) {
                                    Spacer(Modifier.height(18.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                val inviteText = if (!inviteCode.isNullOrBlank()) {
                                                    "انضم إليّ في «${majlisName.orEmpty().ifBlank { "مجلس" }}» برمز الدعوة: $inviteCode"
                                                } else {
                                                    "جرّب تطبيق «مجلس» للمراسلة والمكالمات!"
                                                }
                                                val intent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_TEXT, inviteText)
                                                }
                                                context.startActivity(Intent.createChooser(intent, "مشاركة دعوة المجلس"))
                                            },
                                            shape = RoundedCornerShape(24.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MessengerBlue,
                                                contentColor = Color.White
                                            ),
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) {
                                            Icon(Icons.Rounded.Share, null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("دعوة صديق", fontWeight = FontWeight.Bold, maxLines = 1)
                                        }
                                        OutlinedButton(
                                            onClick = onOpenRoomsTab,
                                            shape = RoundedCornerShape(24.dp),
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) {
                                            Text("الغرف", color = MessengerBlue, fontWeight = FontWeight.Bold, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        items(rows, key = { it.threadId ?: "u_${it.uid}" }) { row ->
                            SwipeArchiveChatRow(
                                row = row,
                                onClick = { onOpenChat(row.uid) },
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    selectedRowForMenu = row
                                },
                                onArchive = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSetArchived(row.uid, true)
                                }
                            )
                        }
                    }
                }
            }
        }

        // Floating unread filter chip
        if (unreadCount > 0 || unreadOnlyFilter) {
            Surface(
                onClick = { unreadOnlyFilter = !unreadOnlyFilter },
                shape = RoundedCornerShape(22.dp),
                color = if (unreadOnlyFilter) MessengerBlue else Color(0xFF1F2937),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 16.dp, bottom = 18.dp)
                    .testTag("home_unread_filter_chip")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.MarkEmailUnread, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Text(
                        text = if (unreadOnlyFilter) "عرض الكل" else "غير مقروءة ($unreadCount)",
                        color = Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 5. Floating Circular AI Swirl Button at Bottom-Left (End in RTL) matching reference screenshot
        Surface(
            onClick = onOpenAiAssistant,
            shape = CircleShape,
            color = AiFabBg,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 14.dp)
                .size(54.dp)
                .shadow(10.dp, CircleShape)
                .border(0.75.dp, Color.White.copy(alpha = 0.08f), CircleShape)
                .testTag("home_ai_fab_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                AiSwirlRingIcon(size = 30.dp)
            }
        }
    }

    if (showNoteDialog) {
        NoteComposerDialog(
            initialNote = myProfile?.bio.orEmpty(),
            onDismiss = { showNoteDialog = false },
            onSave = { note ->
                showNoteDialog = false
                onUpdateNote(note)
            }
        )
    }

    if (showComposeDialog) {
        NewMessageDialog(
            members = otherProfiles,
            onDismiss = { showComposeDialog = false },
            onOpenChat = { uid ->
                showComposeDialog = false
                onOpenChat(uid)
            },
            onCallMember = { peer ->
                showComposeDialog = false
                onCallMember(peer)
            }
        )
    }

    if (showStoryComposer) {
        StoryComposerDialog(
            onDismiss = { showStoryComposer = false },
            onPublish = { text, imageBase64, bgKey, videoBase64, videoDur ->
                showStoryComposer = false
                onPublishStory(text, imageBase64, bgKey, videoBase64, videoDur)
            }
        )
    }

    viewingStory?.let { story ->
        val authorList = remember(stories, story.userId) {
            stories.filter { it.userId == story.userId }.sortedBy { it.createdAt?.seconds ?: 0L }
        }
        StoryViewerDialog(
            story = story,
            authorStories = authorList.ifEmpty { listOf(story) },
            isMine = story.userId == currentUserId,
            onDismiss = { viewingStory = null },
            onDelete = { storyId -> onDeleteStory(storyId) },
            observeViewers = observeStoryViewers,
            onStoryViewed = onStoryViewed,
            onReact = onStoryReact,
            onReply = onStoryReply
        )
    }

    selectedRowForMenu?.let { row ->
        AlertDialog(
            onDismissRequest = { selectedRowForMenu = null },
            containerColor = Color(0xFF1C1C1E),
            title = {
                Text(row.title, color = Color.White, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.profile?.let { peer ->
                        QuickMenuRow(Icons.Rounded.Call, "رنين فوري", MessengerBlue) {
                            selectedRowForMenu = null
                            onCallMember(peer)
                        }
                    }
                    QuickMenuRow(
                        imageVector = Icons.Rounded.PushPin,
                        label = if (row.isPinned) "إلغاء التثبيت (بحد أقصى 3)" else "تثبيت بالأعلى (بحد أقصى 3)",
                        tint = Color.White
                    ) {
                        selectedRowForMenu = null
                        onTogglePinChat(row.uid)
                    }
                    QuickMenuRow(
                        imageVector = if (row.isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                        label = if (row.isArchived) "إخراج من الأرشيف" else "أرشفة المحادثة",
                        tint = Color.White
                    ) {
                        selectedRowForMenu = null
                        onSetArchived(row.uid, !row.isArchived)
                    }
                    QuickMenuRow(
                        imageVector = if (row.isFavorite) Icons.Rounded.StarOutline else Icons.Rounded.Star,
                        label = if (row.isFavorite) "إزالة من المفضلة" else "إضافة للمفضلة",
                        tint = Color.White
                    ) {
                        selectedRowForMenu = null
                        onToggleFavorite(row.uid)
                    }
                    QuickMenuRow(
                        imageVector = if (row.isWork) Icons.Rounded.WorkOutline else Icons.Rounded.Work,
                        label = if (row.isWork) "إزالة من العمل" else "تصنيف ضمن العمل",
                        tint = Color.White
                    ) {
                        selectedRowForMenu = null
                        onToggleWorkFolder(row.uid)
                    }
                    if (onFetchPeekMessages != null && row.threadId != null) {
                        QuickMenuRow(Icons.Rounded.RemoveRedEye, "معاينة سريعة بدون قراءة", Color(0xFF60A5FA)) {
                            val target = row
                            selectedRowForMenu = null
                            peekRow = target
                            peekLoading = true
                            peekMessages = emptyList()
                            scope.launch {
                                peekMessages = onFetchPeekMessages(target.threadId)
                                peekLoading = false
                            }
                        }
                    }
                    if (!isDecoyMode) {
                        val isLocked = row.uid in lockedChatUids
                        QuickMenuRow(Icons.Rounded.Lock, if (isLocked) "إلغاء قفل المحادثة" else "قفل وإخفاء المحادثة", Color(0xFFA78BFA)) {
                            selectedRowForMenu = null
                            onToggleLockChat(row.uid)
                        }
                    }
                    QuickMenuRow(Icons.Outlined.BorderColor, "فتح المحادثة", Color.White) {
                        selectedRowForMenu = null
                        onOpenChat(row.uid)
                    }
                    QuickMenuRow(Icons.Rounded.Share, "نسخ الاسم", RowSubtitleGray) {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("name", row.title))
                        Toast.makeText(context, "تم نسخ الاسم", Toast.LENGTH_SHORT).show()
                        selectedRowForMenu = null
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedRowForMenu = null }) {
                    Text("إغلاق", color = primary)
                }
            }
        )
    }

    // Peek & Pop preview dialog (read messages without marking as read)
    peekRow?.let { target ->
        AlertDialog(
            onDismissRequest = { peekRow = null },
            containerColor = Color(0xFF161822),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.RemoveRedEye, null, tint = Color(0xFF60A5FA))
                    Text("معاينة: ${target.title}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            },
            text = {
                if (peekLoading) {
                    Box(Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MessengerBlue, modifier = Modifier.size(28.dp))
                    }
                } else if (peekMessages.isEmpty()) {
                    Text("لا توجد رسائل حديثة.", color = RowSubtitleGray)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        peekMessages.forEach { m ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (m.senderId == currentUserId) Color(0xFF1D4ED8) else Color(0xFF26262E),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = m.body.ifBlank { if (m.kind == "voice") "رسالة صوتية" else "مرفق" },
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }
                        Text("لن تظهر علامة «تمت القراءة» للطرف الآخر.", color = RowSubtitleGray, fontSize = 11.sp)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { peekRow = null }) { Text("إغلاق", color = RowSubtitleGray) }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val uid = target.uid
                        peekRow = null
                        onOpenChat(uid)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MessengerBlue)
                ) { Text("فتح المحادثة") }
            }
        )
    }

    if (showArchivedDialog) {
        AlertDialog(
            onDismissRequest = { showArchivedDialog = false },
            containerColor = Color(0xFF1C1C1E),
            title = { Text("المحادثات المؤرشفة (${archivedRows.size})", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                if (archivedRows.isEmpty()) {
                    Text("لا توجد محادثات مؤرشفة حالياً.", color = RowSubtitleGray)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        archivedRows.forEach { arch ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(SearchPillBg)
                                    .clickable {
                                        showArchivedDialog = false
                                        onOpenChat(arch.uid)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AvatarCircle(arch.title, arch.photoUrl, size = 38.dp, status = arch.status)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(arch.title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    Text(arch.subtitle, color = RowSubtitleGray, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { onSetArchived(arch.uid, false) }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Rounded.Unarchive, contentDescription = "إلغاء الأرشفة", tint = MessengerBlue)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showArchivedDialog = false }) { Text("إغلاق", color = MessengerBlue) }
            }
        )
    }

    if (showRequestsDialog) {
        AlertDialog(
            onDismissRequest = { showRequestsDialog = false },
            containerColor = Color(0xFF1C1C1E),
            title = { Text("طلبات المراسلة (${requestRows.size})", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                if (requestRows.isEmpty()) {
                    Text("لا توجد طلبات مراسلة جديدة.", color = RowSubtitleGray)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "لن يظهر للمرسل أنك قرأت الرسالة حتى تضغط «قبول».",
                            color = RowSubtitleGray,
                            fontSize = 12.sp
                        )
                        requestRows.forEach { req ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(SearchPillBg)
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AvatarCircle(req.title, req.photoUrl, size = 38.dp, status = req.status)
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(req.title, color = Color.White, fontWeight = FontWeight.Bold)
                                        Text(req.subtitle, color = RowSubtitleGray, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            onAcceptRequest(req.uid)
                                            showRequestsDialog = false
                                            onOpenChat(req.uid)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = MessengerBlue, contentColor = Color.White),
                                        modifier = Modifier.weight(1f).height(44.dp)
                                    ) { Text("قبول", fontWeight = FontWeight.Bold) }
                                    OutlinedButton(
                                        onClick = { onDeclineRequest(req.uid) },
                                        modifier = Modifier.weight(1f).height(44.dp)
                                    ) { Text("تجاهل", color = CoralDestructive, fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRequestsDialog = false }) { Text("إغلاق", color = MessengerBlue) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeArchiveChatRow(
    row: HomeChatRow,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onArchive: () -> Unit
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart || value == SwipeToDismissBoxValue.StartToEnd) {
                onArchive()
                false
            } else {
                false
            }
        }
    )
    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF1F2F4D))
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(Icons.Rounded.Archive, contentDescription = "أرشفة", tint = Color.White)
            }
        },
        content = {
            Box(modifier = Modifier.background(OledBlack)) {
                ReferenceChatRow(row = row, onClick = onClick, onLongClick = onLongClick)
            }
        }
    )
}

@Composable
fun AiSwirlRingIcon(size: Dp) {
    val petalColors = remember {
        listOf(
            Color(0xFF9B6BFF),
            Color(0xFF7B6CFF),
            Color(0xFF5D7DFF),
            Color(0xFF4CA5FF),
            Color(0xFF7F5AF0),
            Color(0xFFAB6CFF),
            Color(0xFFC084FC),
            Color(0xFF8B5CF6)
        )
    }
    Canvas(modifier = Modifier.size(size)) {
        val radius = this.size.minDimension / 2f
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val count = petalColors.size
        val arcSize = radius * 0.72f
        val stroke = Stroke(width = radius * 0.28f, cap = StrokeCap.Round)
        for (i in 0 until count) {
            val angleDeg = i * (360f / count)
            val rad = Math.toRadians(angleDeg.toDouble())
            val startX = center.x + (radius * 0.42f * Math.cos(rad)).toFloat()
            val startY = center.y + (radius * 0.42f * Math.sin(rad)).toFloat()
            drawArc(
                color = petalColors[i],
                startAngle = angleDeg - 18f,
                sweepAngle = 58f,
                useCenter = false,
                topLeft = Offset(startX - arcSize / 2f, startY - arcSize / 2f),
                size = Size(arcSize, arcSize),
                style = stroke
            )
        }
    }
}

@Composable
private fun ReferenceStoryTile(
    name: String,
    photoUrl: String,
    bubbleText: String?,
    isInCallBadge: Boolean,
    showOnlineDot: Boolean,
    hasStoryRing: Boolean,
    showAddStoryBadge: Boolean,
    onAvatarClick: () -> Unit,
    onBubbleClick: () -> Unit,
    onBadgeClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .width(82.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onAvatarClick)
            .padding(vertical = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .width(82.dp)
                .height(94.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            // Circular 68.dp avatar
            Box(
                modifier = Modifier.size(68.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .then(
                            if (hasStoryRing) {
                                Modifier
                                    .border(2.5.dp, MessengerBlue, CircleShape)
                                    .padding(3.5.dp)
                            } else {
                                Modifier
                            }
                        )
                        .clip(CircleShape)
                        .background(Color(0xFF1F1F22)),
                    contentAlignment = Alignment.Center
                ) {
                    if (photoUrl.isNotBlank()) {
                        AsyncImage(
                            model = photoUrl,
                            contentDescription = name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    } else {
                        Text(
                            text = name.trim().take(1).ifBlank { "م" },
                            fontSize = 24.sp,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Bottom-end '+' badge on Your Story OR bottom-start green online dot on friends
                if (showAddStoryBadge && onBadgeClick != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 2.dp, y = 2.dp)
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(OledBlack)
                            .padding(2.5.dp)
                            .clip(CircleShape)
                            .background(AddStoryBadgeBg)
                            .clickable(onClick = onBadgeClick)
                            .testTag("add_story_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "إضافة قصة جديدة",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                } else if (showOnlineDot) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .offset(x = (-1).dp, y = 1.dp)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(OledBlack)
                            .padding(3.dp)
                            .clip(CircleShape)
                            .background(StatusOnline)
                    )
                }
            }

            // Green "اتصال" pill at top edge (matching reference screenshot) OR floating dark note bubble
            if (isInCallBadge) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ActiveCallPillBg,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                        .border(1.5.dp, OledBlack, RoundedCornerShape(12.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Call,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = "اتصال",
                            color = Color.White,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else if (!bubbleText.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = NotePillBg,
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .widthIn(max = 80.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onBubbleClick)
                ) {
                    Text(
                        text = bubbleText,
                        color = Color(0xFFE4E6EB),
                        fontSize = 11.sp,
                        lineHeight = 13.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Text(
            text = name,
            color = StoryLabelColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReferenceChatRow(
    row: HomeChatRow,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 16.dp, vertical = 9.dp)
            .testTag(if (row.threadId != null) "thread_row_${row.threadId}" else "member_row_${row.uid}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 1. Start (Right in RTL): 60.dp Avatar with Open-to-Chat glowing ring + green online dot OR last-active pill
        val openToChatActive = (row.profile?.openToChatUntilMillis ?: 0L) > System.currentTimeMillis()
        Box(modifier = Modifier.size(60.dp)) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .then(
                        if (openToChatActive) {
                            Modifier.border(
                                2.5.dp,
                                Brush.sweepGradient(listOf(Color(0xFF0084FF), Color(0xFF22C55E), Color(0xFF0084FF))),
                                CircleShape
                            ).padding(2.5.dp)
                        } else {
                            Modifier
                        }
                    )
                    .clip(CircleShape)
                    .background(Color(0xFF1F1F22)),
                contentAlignment = Alignment.Center
            ) {
                if (row.photoUrl.isNotBlank()) {
                    AsyncImage(
                        model = row.photoUrl,
                        contentDescription = row.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                } else {
                    Text(
                        text = row.title.trim().take(1).ifBlank { "م" },
                        fontSize = 22.sp,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (row.status == "online" || row.status == "in_voice") {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = (-1).dp, y = 1.dp)
                        .size(17.dp)
                        .clip(CircleShape)
                        .background(OledBlack)
                        .padding(3.dp)
                        .clip(CircleShape)
                        .background(StatusOnline)
                )
            } else if (row.lastActivePill.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = LastActivePillBg,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = (-2).dp, y = 1.dp)
                        .border(2.dp, OledBlack, RoundedCornerShape(10.dp))
                ) {
                    Text(
                        text = row.lastActivePill,
                        color = LastActivePillText,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
        }

        Spacer(Modifier.width(14.dp))

        // 2. Center: Crisp white name + optional pin icon, preview line (with blue prompt on missed calls or thumbs up icon)
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = row.title,
                    fontSize = 17.sp,
                    color = Color.White,
                    fontWeight = if (row.isUnreadHighlight) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (row.profile?.quietMode == true) {
                    Spacer(Modifier.width(5.dp))
                    Text("🌙", fontSize = 13.sp)
                }
                if (row.isPinned || row.isFavorite) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = if (row.isPinned) "مثبتة" else "مفضلة",
                        tint = if (row.isPinned) MessengerBlue else Color(0xFFD0D2D6),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            if (row.profile?.activityStatus?.isNotBlank() == true) {
                Text(
                    text = row.profile.activityStatus,
                    fontSize = 11.5.sp,
                    color = MessengerBlue,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(3.dp))

            when {
                row.draftText.isNotBlank() -> {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = CoralDestructive, fontWeight = FontWeight.SemiBold)) {
                                append("مسودة: ")
                            }
                            append(row.draftText)
                        },
                        fontSize = 14.5.sp,
                        color = CoralDestructive.copy(alpha = 0.9f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                row.isThumbsUpOnly -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (row.lastSenderIsMe) {
                            Text(
                                text = "أنت:",
                                fontSize = 14.5.sp,
                                color = RowSubtitleGray
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ThumbUp,
                            contentDescription = "إعجاب",
                            tint = MessengerBlue,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                row.isMissedCallReplyPrompt -> {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = RowSubtitleGray)) {
                                append(row.subtitle)
                            }
                            withStyle(SpanStyle(color = MessengerBlue, fontWeight = FontWeight.Medium)) {
                                append(" • هل تريد الرد؟")
                            }
                        },
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                else -> {
                    Text(
                        text = row.subtitle,
                        fontSize = 14.5.sp,
                        color = if (row.isUnreadHighlight) Color.White else RowSubtitleGray,
                        fontWeight = if (row.isUnreadHighlight) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(Modifier.width(10.dp))

        // 3. End (Left in RTL): Timestamp stacked above mini seen-receipt avatar or blue unread dot
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (row.timeLabel.isNotBlank()) {
                Text(
                    text = row.timeLabel,
                    fontSize = 12.5.sp,
                    color = if (row.isUnreadHighlight) MessengerBlue else RowSubtitleGray,
                    fontWeight = if (row.isUnreadHighlight) FontWeight.SemiBold else FontWeight.Normal
                )
            }

            when {
                row.isUnreadHighlight -> {
                    Box(
                        modifier = Modifier
                            .size(11.dp)
                            .clip(CircleShape)
                            .background(MessengerBlue)
                    )
                }

                row.lastSenderIsMe && row.lastMessageRead -> {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF2B2B2E)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (row.photoUrl.isNotBlank()) {
                            AsyncImage(
                                model = row.photoUrl,
                                contentDescription = "تمت القراءة",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                            )
                        } else {
                            Text(
                                text = row.title.trim().take(1).ifBlank { "م" },
                                fontSize = 8.sp,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                row.lastSenderIsMe -> {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = "تم الإرسال",
                        tint = RowSubtitleGray,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickMenuRow(
    imageVector: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(imageVector, null, tint = tint, modifier = Modifier.size(20.dp))
        Text(label, color = tint, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun NoteComposerDialog(
    initialNote: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var note by remember { mutableStateOf(initialNote) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1C1C1E),
        title = {
            Text("ملاحظتك", color = Color.White, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "تظهر ملاحظتك فوق صورتك ليراها أصدقاؤك.",
                    style = MaterialTheme.typography.bodySmall,
                    color = RowSubtitleGray
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 60) note = it },
                    placeholder = { Text("الأجواء اليوم...", color = RowSubtitleGray) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = MessengerBlue,
                        unfocusedBorderColor = Color(0xFF3A3A3C)
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("note_input_field")
                )
                if (initialNote.isNotBlank()) {
                    TextButton(
                        onClick = { onSave("") },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("حذف الملاحظة الحالية", color = CoralDestructive)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(note.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = MessengerBlue, contentColor = Color.White),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.testTag("save_note_button")
            ) {
                Text("نشر", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء", color = RowSubtitleGray)
            }
        }
    )
}

@Composable
private fun NewMessageDialog(
    members: List<PublicProfile>,
    onDismiss: () -> Unit,
    onOpenChat: (String) -> Unit,
    onCallMember: (PublicProfile) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1C1C1E),
        title = {
            Text("رسالة أو مكالمة جديدة", color = Color.White, fontWeight = FontWeight.Bold)
        },
        text = {
            if (members.isEmpty()) {
                Text(
                    "لا يوجد أعضاء آخرون بعد. شارك رمز دعوتك ليظهر أصدقاؤك هنا.",
                    style = MaterialTheme.typography.bodySmall,
                    color = RowSubtitleGray
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    members.take(8).forEach { person ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(SearchPillBg)
                                .clickable { onOpenChat(person.userId) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AvatarCircle(person.displayName, person.photoUrl, size = 40.dp, status = person.status)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                person.displayName,
                                color = Color.White,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            IconButton(
                                onClick = { onCallMember(person) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Rounded.Call, contentDescription = "رنين", tint = MessengerBlue, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق", color = MessengerBlue)
            }
        }
    )
}
