package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Circle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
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
import com.example.ui.theme.MajlisOutline
import com.example.ui.theme.MajlisOutlineSubtle
import com.example.ui.theme.MajlisSurface
import com.example.ui.theme.MajlisSurfaceHigh
import com.example.ui.theme.MajlisSurfaceHighest
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.StatusDnd
import com.example.ui.theme.StatusOffline
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import kotlinx.coroutines.delay

private data class HomeChatRow(
    val uid: String,
    val title: String,
    val subtitle: String,
    val timeLabel: String,
    val photoUrl: String,
    val status: String,
    val isUnreadHighlight: Boolean,
    val lastSenderIsMe: Boolean = false,
    val lastMessageRead: Boolean = false,
    val isFavorite: Boolean,
    val isWork: Boolean = false,
    val draftText: String = "",
    val profile: PublicProfile?,
    val threadId: String? = null
)

private enum class InboxFilter(val label: String) {
    ALL("الكل"),
    UNREAD("غير مقروءة"),
    GROUPS("المجموعات"),
    WORK("العمل"),
    ONLINE("متصل الآن"),
    FAVORITES("المفضلون")
}

@Composable
fun DirectMessagesScreen(
    currentUserId: String,
    profilesState: UiState<List<PublicProfile>>,
    threadsState: UiState<List<DirectThread>>,
    callsState: UiState<List<CallSignal>> = UiState.Success(emptyList()),
    favoriteUids: Set<String> = emptySet(),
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
    onToggleWorkFolder: (String) -> Unit = {},
    onOpenMajlis: (Majlis) -> Unit = {},
    onJoinVoiceChannel: (Channel) -> Unit = {},
    onAnswerCall: (CallSignal) -> Unit = {},
    onDeclineCall: (CallSignal) -> Unit = {},
    onEndCall: (CallSignal) -> Unit = {},
    onOpenActiveCallScreen: () -> Unit = {},
    onUpdateNote: (String) -> Unit = {},
    onQuickStatusChange: (String) -> Unit = {},
    onPublishStory: (String, String, String) -> Unit = { _, _, _ -> },
    onDeleteStory: (String) -> Unit = {},
    onOpenAiAssistant: () -> Unit = {},
    onOpenRoomsTab: () -> Unit = {},
    onOpenSettingsTab: () -> Unit = {}
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    var query by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(InboxFilter.ALL) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var showComposeDialog by remember { mutableStateOf(false) }
    var showStatusMenu by remember { mutableStateOf(false) }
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
                compareByDescending<PublicProfile> { it.userId in favoriteUids }
                    .thenByDescending { StatusLabels.isActivelyOnline(it) }
                    .thenByDescending { it.bio.isNotBlank() }
                    .thenBy { it.displayName.lowercase() }
            )
    }
    val onlineCount = remember(otherProfiles) {
        otherProfiles.count { StatusLabels.isActivelyOnline(it) }
    }

    val allRows = remember(otherProfiles, threads, currentUserId, favoriteUids, workUids, drafts, nicknames) {
        val threadByPeer = mutableMapOf<String, DirectThread>()
        threads.forEach { thread ->
            val peerId = thread.participantUids.firstOrNull { it != currentUserId } ?: return@forEach
            threadByPeer[peerId] = thread
        }

        val combined = mutableListOf<HomeChatRow>()

        // Threads first (latest message order)
        threads.forEach { thread ->
            val peerId = thread.participantUids.firstOrNull { it != currentUserId } ?: return@forEach
            val profile = otherProfiles.firstOrNull { it.userId == peerId }
            val rawName = profile?.displayName ?: "عضو مجلس"
            val name = nicknames[peerId]?.takeIf { it.isNotBlank() } ?: rawName
            val snippetPrefix = if (thread.lastSenderId == currentUserId) "أنت: " else ""
            val snippet = (snippetPrefix + thread.lastMessage).ifBlank { "ابدأ المحادثة الآن" }
            val peerStatus = when {
                StatusLabels.isActivelyOnline(profile) -> if (profile?.status == "in_voice") "in_voice" else "online"
                profile?.status == "dnd" -> "dnd"
                else -> "offline"
            }
            val isFromMe = thread.lastSenderId == currentUserId
            val isRead = thread.lastMessageStatus == "read"
            combined.add(
                HomeChatRow(
                    uid = peerId,
                    title = name,
                    subtitle = snippet,
                    timeLabel = ArabicTimeFormatter.formatShortTime(thread.updatedAt),
                    photoUrl = profile?.photoUrl.orEmpty(),
                    status = peerStatus,
                    isUnreadHighlight = thread.lastSenderId.isNotBlank() && !isFromMe && !isRead,
                    lastSenderIsMe = isFromMe,
                    lastMessageRead = isRead,
                    isFavorite = peerId in favoriteUids,
                    isWork = peerId in workUids,
                    draftText = drafts["dm_$peerId"].orEmpty().trim(),
                    profile = profile,
                    threadId = thread.id
                )
            )
        }

        // Remaining people without threads yet
        otherProfiles.forEach { person ->
            if (person.userId !in threadByPeer) {
                val isOnlineNow = StatusLabels.isActivelyOnline(person)
                val sub = if (isOnlineNow) {
                    "متصل الآن • اضغط للمراسلة"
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
                        isUnreadHighlight = false,
                        lastSenderIsMe = false,
                        lastMessageRead = false,
                        isFavorite = person.userId in favoriteUids,
                        isWork = person.userId in workUids,
                        draftText = drafts["dm_${person.userId}"].orEmpty().trim(),
                        profile = person
                    )
                )
            }
        }
        combined
    }

    val unreadCount = remember(allRows) { allRows.count { it.isUnreadHighlight } }
    val workCount = remember(allRows) { allRows.count { it.isWork } }
    val filteredMajlises = remember(majlises, query) {
        if (query.isBlank()) majlises
        else majlises.filter {
            it.name.contains(query, ignoreCase = true) ||
                it.description.contains(query, ignoreCase = true)
        }
    }
    val rows = remember(allRows, query, activeFilter) {
        allRows
            .filter { row ->
                when (activeFilter) {
                    InboxFilter.ALL -> true
                    InboxFilter.ONLINE -> row.status == "online" || row.status == "in_voice"
                    InboxFilter.UNREAD -> row.isUnreadHighlight
                    InboxFilter.WORK -> row.isWork
                    InboxFilter.FAVORITES -> row.isFavorite
                    InboxFilter.GROUPS -> false
                }
            }
            .filter {
                query.isBlank() ||
                    it.title.contains(query, ignoreCase = true) ||
                    it.subtitle.contains(query, ignoreCase = true) ||
                    it.draftText.contains(query, ignoreCase = true) ||
                    (it.profile?.usernameTag?.contains(query, ignoreCase = true) == true)
            }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Clean Messenger-style Top Bar: [Avatar + bold single-line "مجلس"] ... [Compose pencil only]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { showStatusMenu = true }
                        .testTag("home_avatar_settings_button"),
                    contentAlignment = Alignment.Center
                ) {
                    AvatarCircle(
                        name = myProfile?.displayName ?: "م",
                        photoUrl = myProfile?.photoUrl.orEmpty(),
                        size = 38.dp,
                        status = myProfile?.status
                    )
                }

                DropdownMenu(
                    expanded = showStatusMenu,
                    onDismissRequest = { showStatusMenu = false },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    DropdownMenuItem(
                        text = { Text("متصل الآن", color = MaterialTheme.colorScheme.onSurface) },
                        leadingIcon = { Icon(Icons.Rounded.Circle, null, tint = StatusOnline, modifier = Modifier.size(12.dp)) },
                        onClick = { showStatusMenu = false; onQuickStatusChange("online") }
                    )
                    DropdownMenuItem(
                        text = { Text("مشغول", color = MaterialTheme.colorScheme.onSurface) },
                        leadingIcon = { Icon(Icons.Rounded.Circle, null, tint = StatusDnd, modifier = Modifier.size(12.dp)) },
                        onClick = { showStatusMenu = false; onQuickStatusChange("dnd") }
                    )
                    DropdownMenuItem(
                        text = { Text("مخفي", color = MaterialTheme.colorScheme.onSurface) },
                        leadingIcon = { Icon(Icons.Rounded.Circle, null, tint = StatusOffline, modifier = Modifier.size(12.dp)) },
                        onClick = { showStatusMenu = false; onQuickStatusChange("offline") }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    DropdownMenuItem(
                        text = { Text("نشر قصة جديدة (24 ساعة)", color = MaterialTheme.colorScheme.onSurface) },
                        leadingIcon = { Icon(Icons.Rounded.Add, null, tint = primary, modifier = Modifier.size(18.dp)) },
                        onClick = { showStatusMenu = false; showStoryComposer = true }
                    )
                    DropdownMenuItem(
                        text = { Text("مساعد مجلس الذكي", color = MaterialTheme.colorScheme.onSurface) },
                        leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, tint = primary, modifier = Modifier.size(18.dp)) },
                        onClick = { showStatusMenu = false; onOpenAiAssistant() }
                    )
                    DropdownMenuItem(
                        text = { Text("إعدادات الحساب والأيقونة", color = primary, fontWeight = FontWeight.Bold) },
                        leadingIcon = { Icon(Icons.Rounded.Settings, null, tint = primary, modifier = Modifier.size(18.dp)) },
                        onClick = { showStatusMenu = false; onOpenSettingsTab() }
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            Text(
                text = "مجلس",
                fontSize = 27.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Visible,
                modifier = Modifier.weight(1f).testTag("home_app_title")
            )

            IconButton(
                onClick = { showComposeDialog = true },
                modifier = Modifier.size(48.dp).testTag("home_compose_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.BorderColor,
                    contentDescription = "محادثة جديدة",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        // Clean dark gray (#1E1E1E) pill search bar
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(48.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(start = 14.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = "ابحث بالاسم أو اسأل المساعد",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                            color = MaterialTheme.colorScheme.onSurface,
                            textDirection = TextDirection.Rtl,
                            textAlign = TextAlign.Start
                        ),
                        cursorBrush = SolidColor(primary),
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
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else {
                    IconButton(
                        onClick = onOpenAiAssistant,
                        modifier = Modifier.size(48.dp).testTag("home_ai_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "مساعد مجلس الذكي",
                            tint = primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        if (profilesState is UiState.Loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = primary)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 92.dp)
            ) {
                // Active Call Banner if ringing / answered
                if (liveCall != null) {
                    val isIncoming = liveCall.calleeId == currentUserId
                    val peerName = if (isIncoming) liveCall.callerName else liveCall.calleeName
                    item(key = "live_call_banner") {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = primary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .clickable(onClick = onOpenActiveCallScreen)
                                .testTag("home_live_call_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AvatarCircle(peerName, "", size = 46.dp, speaking = true)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        peerName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = onPrimary,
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
                                        color = onPrimary.copy(alpha = 0.86f)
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

                // Merged Single Horizontal Row: Notes + 24h Stories + Active Friends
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
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item(key = "my_note_and_story_tile") {
                            val myNote = myProfile?.bio?.trim().orEmpty()
                            NoteAvatarTile(
                                name = "ملاحظتك",
                                photoUrl = myProfile?.photoUrl.orEmpty(),
                                bubbleText = myNote.ifBlank { "نشر ملاحظة" },
                                isMutedBubble = myNote.isBlank(),
                                showOnlineDot = false,
                                hasStoryRing = myStory != null,
                                showAddStoryBadge = true,
                                onAvatarClick = {
                                    if (myStory != null) viewingStory = myStory else showNoteDialog = true
                                },
                                onBubbleClick = { showNoteDialog = true },
                                onBadgeClick = { showStoryComposer = true },
                                modifier = Modifier.testTag("create_note_tile")
                            )
                        }

                        items(otherProfiles, key = { "note_${it.userId}" }) { person ->
                            val shortName = person.displayName.trim().substringBefore(" ").ifBlank { person.displayName }
                            val friendStory = storyByUser[person.userId]
                            NoteAvatarTile(
                                name = shortName,
                                photoUrl = person.photoUrl,
                                bubbleText = person.bio.trim().takeIf { it.isNotEmpty() },
                                isMutedBubble = false,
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
                            NoteAvatarTile(
                                name = shortName,
                                photoUrl = st.authorPhoto,
                                bubbleText = null,
                                isMutedBubble = false,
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

                // Chat Folders Row (الكل / غير مقروءة / المجموعات / العمل / متصل الآن / المفضلون)
                if (allRows.isNotEmpty() || majlises.isNotEmpty()) {
                    item(key = "inbox_filter_row") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(InboxFilter.entries) { filter ->
                                val selected = activeFilter == filter
                                val label = when (filter) {
                                    InboxFilter.UNREAD -> if (unreadCount > 0) "${filter.label} ($unreadCount)" else filter.label
                                    InboxFilter.GROUPS -> if (majlises.isNotEmpty()) "${filter.label} (${majlises.size})" else filter.label
                                    InboxFilter.WORK -> if (workCount > 0) "${filter.label} ($workCount)" else filter.label
                                    InboxFilter.ONLINE -> if (onlineCount > 0) "${filter.label} ($onlineCount)" else filter.label
                                    else -> filter.label
                                }
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        activeFilter = filter
                                    },
                                    label = { Text(label, maxLines = 1, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) },
                                    shape = RoundedCornerShape(20.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        selectedContainerColor = primaryContainer,
                                        selectedLabelColor = primary
                                    ),
                                    border = null,
                                    modifier = Modifier.testTag("inbox_filter_${filter.name.lowercase()}")
                                )
                            }
                        }
                    }
                }

                // Groups folder view vs Conversations List
                if (activeFilter == InboxFilter.GROUPS) {
                    if (filteredMajlises.isEmpty()) {
                        item(key = "empty_groups_folder") {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 40.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Rounded.Groups, null, tint = primary, modifier = Modifier.size(46.dp))
                                Spacer(Modifier.height(10.dp))
                                Text("لا توجد مجموعات مطابقة بعد", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(12.dp))
                                Button(
                                    onClick = onOpenRoomsTab,
                                    colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = onPrimary),
                                    shape = RoundedCornerShape(24.dp),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("إدارة أو إنشاء مجموعة", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
                        items(filteredMajlises, key = { "grp_${it.id}" }) { m ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenMajlis(m) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                                    .testTag("group_folder_item_${m.id}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(CircleShape)
                                        .background(primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Groups, contentDescription = null, tint = primary, modifier = Modifier.size(26.dp))
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(m.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        m.description.ifBlank { "${m.memberUids.size} أعضاء • رمز: ${m.inviteCode}" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text("فتح", style = MaterialTheme.typography.labelLarge, color = primary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else if (rows.isEmpty()) {
                    item(key = "empty_chats") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 28.dp, vertical = 40.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(70.dp)
                                    .clip(CircleShape)
                                    .background(primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Groups, null, tint = primary, modifier = Modifier.size(34.dp))
                            }
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = when {
                                    query.isNotBlank() -> "ما في نتائج مطابقة"
                                    activeFilter == InboxFilter.WORK -> "مجلد العمل فارغ"
                                    activeFilter == InboxFilter.UNREAD -> "لا توجد رسائل غير مقروءة"
                                    else -> "أصدقاؤك سيظهرون هنا"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (activeFilter == InboxFilter.WORK) {
                                    "اضغط مطولاً على أي محادثة لإضافتها إلى مجلد العمل."
                                } else {
                                    "ادعُ صاحبك أو افتح الغرف الصوتية، وأول ما يدخل يطلع هنا مع حالته وملاحظته."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            if (query.isBlank() && activeFilter == InboxFilter.ALL) {
                                Spacer(Modifier.height(20.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            val inviteText = if (!inviteCode.isNullOrBlank()) {
                                                "انضم إليّ في «${majlisName.orEmpty().ifBlank { "مجلس" }}» برمز الدعوة: $inviteCode"
                                            } else {
                                                "جرّب تطبيق «مجلس» للمراسلة والرنين السريع!"
                                            }
                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, inviteText)
                                            }
                                            context.startActivity(Intent.createChooser(intent, "مشاركة دعوة المجلس"))
                                        },
                                        shape = RoundedCornerShape(24.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = onPrimary),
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
                                        Text("الغرف الصوتية", color = primary, fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(rows, key = { it.threadId ?: "u_${it.uid}" }) { row ->
                        FlatMessengerChatRow(
                            row = row,
                            accentColor = primary,
                            onClick = { onOpenChat(row.uid) },
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                selectedRowForMenu = row
                            }
                        )
                    }
                }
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
            onPublish = { text, imageBase64, bgKey ->
                showStoryComposer = false
                onPublishStory(text, imageBase64, bgKey)
            }
        )
    }

    viewingStory?.let { story ->
        StoryViewerDialog(
            story = story,
            isMine = story.userId == currentUserId,
            onDismiss = { viewingStory = null },
            onDelete = { storyId -> onDeleteStory(storyId) }
        )
    }

    selectedRowForMenu?.let { row ->
        AlertDialog(
            onDismissRequest = { selectedRowForMenu = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(row.title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.profile?.let { peer ->
                        QuickMenuRow(Icons.Rounded.Call, "رنين فوري", primary) {
                            selectedRowForMenu = null
                            onCallMember(peer)
                        }
                    }
                    QuickMenuRow(
                        imageVector = if (row.isFavorite) Icons.Rounded.StarOutline else Icons.Rounded.Star,
                        label = if (row.isFavorite) "إزالة من المفضلة" else "تثبيت في المفضلة",
                        tint = MaterialTheme.colorScheme.onSurface
                    ) {
                        selectedRowForMenu = null
                        onToggleFavorite(row.uid)
                    }
                    QuickMenuRow(
                        imageVector = if (row.isWork) Icons.Rounded.WorkOutline else Icons.Rounded.Work,
                        label = if (row.isWork) "إزالة من مجلد العمل" else "إضافة لمجلد العمل",
                        tint = MaterialTheme.colorScheme.onSurface
                    ) {
                        selectedRowForMenu = null
                        onToggleWorkFolder(row.uid)
                    }
                    QuickMenuRow(Icons.Outlined.BorderColor, "فتح المحادثة", MaterialTheme.colorScheme.onSurface) {
                        selectedRowForMenu = null
                        onOpenChat(row.uid)
                    }
                    QuickMenuRow(Icons.Rounded.Share, "نسخ الاسم", MaterialTheme.colorScheme.onSurfaceVariant) {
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
}

@Composable
private fun NoteAvatarTile(
    name: String,
    photoUrl: String,
    bubbleText: String?,
    isMutedBubble: Boolean,
    showOnlineDot: Boolean,
    hasStoryRing: Boolean,
    showAddStoryBadge: Boolean,
    onAvatarClick: () -> Unit,
    onBubbleClick: () -> Unit,
    onBadgeClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .width(80.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onAvatarClick)
            .padding(vertical = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .width(80.dp)
                .height(112.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            // Circular Avatar with optional Messenger Blue 24h Story ring
            Box(modifier = Modifier.size(66.dp), contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(66.dp)
                        .clip(CircleShape)
                        .then(
                            if (hasStoryRing) Modifier.border(2.5.dp, primary, CircleShape).padding(3.5.dp)
                            else Modifier
                        )
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    if (photoUrl.isNotBlank()) {
                        AsyncImage(
                            model = photoUrl,
                            contentDescription = name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(CircleShape)
                        )
                    } else {
                        Text(
                            text = name.trim().take(1).ifBlank { "م" },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (showAddStoryBadge && onBadgeClick != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.background)
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(primary)
                            .clickable(onClick = onBadgeClick)
                            .testTag("add_story_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "إضافة قصة جديدة",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                } else if (showOnlineDot) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.background)
                            .padding(2.5.dp)
                            .clip(CircleShape)
                            .background(StatusOnline)
                    )
                }
            }

            // Floating Thought Bubble anchored cleanly above top edge of 66.dp avatar
            if (!bubbleText.isNullOrBlank()) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 68.dp)
                        .clickable(onClick = onBubbleClick),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .widthIn(max = 78.dp)
                            .border(0.75.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                    ) {
                        Text(
                            text = bubbleText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                lineHeight = 13.sp
                            ),
                            color = if (isMutedBubble) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                    // Tiny thought bubble dot floating right above the avatar edge
                    Box(
                        modifier = Modifier
                            .padding(start = 18.dp)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    )
                    Spacer(Modifier.height(2.dp))
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        Text(
            text = name,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FlatMessengerChatRow(
    row: HomeChatRow,
    accentColor: Color,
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
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag(if (row.threadId != null) "thread_row_${row.threadId}" else "member_row_${row.uid}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvatarCircle(
            name = row.title,
            photoUrl = row.photoUrl,
            size = 58.dp,
            status = row.status
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = row.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = if (row.isUnreadHighlight) FontWeight.ExtraBold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (row.isFavorite) {
                    Spacer(Modifier.width(5.dp))
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = "مفضل",
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (row.draftText.isNotBlank()) {
                    Text(
                        text = "مسودة: ",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CoralDestructive,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text(
                        text = row.draftText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = CoralDestructive.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                } else {
                    Text(
                        text = row.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (row.isUnreadHighlight) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (row.isUnreadHighlight) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (row.timeLabel.isNotBlank()) {
                        Text(
                            text = " · ${row.timeLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (row.isUnreadHighlight) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        when {
            row.isUnreadHighlight -> {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
            }
            row.lastSenderIsMe -> {
                Icon(
                    imageVector = if (row.lastMessageRead) Icons.Rounded.CheckCircle else Icons.Outlined.CheckCircle,
                    contentDescription = if (row.lastMessageRead) "تمت القراءة" else "تم الإرسال",
                    tint = if (row.lastMessageRead) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun QuickMenuRow(
    imageVector: androidx.compose.ui.graphics.vector.ImageVector,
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
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text("نشر ملاحظة", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "تظهر ملاحظتك فوق صورتك ليراها أصدقاؤك.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 60) note = it },
                    placeholder = { Text("مثلاً: فاضي نحكي شوي؟", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        focusedBorderColor = primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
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
                colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = onPrimary),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.testTag("save_note_button")
            ) {
                Text("نشر", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء", color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    val primary = MaterialTheme.colorScheme.primary
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text("رسالة أو مكالمة جديدة", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
        },
        text = {
            if (members.isEmpty()) {
                Text(
                    "لا يوجد أعضاء آخرون بعد. شارك رمز دعوتك ليظهر أصدقاؤك هنا.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    members.take(8).forEach { person ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable { onOpenChat(person.userId) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AvatarCircle(person.displayName, person.photoUrl, size = 40.dp, status = person.status)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                person.displayName,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            IconButton(
                                onClick = { onCallMember(person) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Rounded.Call, contentDescription = "رنين", tint = primary, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق", color = primary)
            }
        }
    )
}
