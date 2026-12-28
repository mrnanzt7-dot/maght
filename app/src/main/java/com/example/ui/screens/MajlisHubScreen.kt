package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.ActiveVoiceSession
import com.example.data.Channel
import com.example.data.Majlis
import com.example.data.MajlisMediaHelper
import com.example.data.PublicProfile
import com.example.data.StatusLabels
import com.example.data.StoryItem
import com.example.data.UiState
import com.example.ui.components.AvatarCircle
import com.example.ui.theme.CoralDestructive
import com.example.ui.theme.StatusOnline

private val GroupMessengerBlue = Color(0xFF0084FF)
private val GroupCardDark = Color(0xFF1C1C1E)
private val GroupPillDark = Color(0xFF262628)
private val GroupMutedText = Color(0xFF8E8E93)
private val PeopleAiFabBg = Color(0xFF1E1E22)

/**
 * People tab (الأشخاص) matching user's OLED Messenger screenshot:
 * - Bold white "الأشخاص" title
 * - Tall portrait story cards row ("إضافة إلى القصة" + friend stories)
 * - Filter pills ("X شخص نشط", "الكل", "المجموعات")
 * - Clean borderless active friends list OR full Groups list with audio/video call buttons
 */
@Composable
fun MajlisHubScreen(
    currentUserId: String,
    allProfiles: List<PublicProfile>,
    majlisesState: UiState<List<Majlis>>,
    selectedMajlis: Majlis?,
    channelsState: UiState<List<Channel>>,
    activeVoice: ActiveVoiceSession?,
    isBusy: Boolean,
    stories: List<StoryItem> = emptyList(),
    onSelectMajlis: (String) -> Unit,
    onOpenTextChannel: (Majlis, Channel) -> Unit,
    onJoinVoiceRoom: (Majlis, Channel) -> Unit,
    onCreateMajlis: (name: String, description: String, iconKey: String, onSuccess: () -> Unit) -> Unit,
    onCreateGroupFromFriends: (name: String, members: List<PublicProfile>, startCallType: String?) -> Unit = { _, _, _ -> },
    onJoinMajlisByCode: (code: String, onSuccess: () -> Unit) -> Unit = { _, _ -> },
    onCreateChannel: (name: String, kind: String, topic: String, onSuccess: () -> Unit) -> Unit = { _, _, _, _ -> },
    onAddMember: (Majlis, PublicProfile) -> Unit = { _, _ -> },
    onRemoveMember: (Majlis, String) -> Unit = { _, _ -> },
    onToggleAdmin: (Majlis, String, Boolean) -> Unit = { _, _, _ -> },
    onStartGroupCall: (Majlis, Channel?, Channel?, Boolean) -> Unit = { _, _, _, _ -> },
    onOpenChat: (String) -> Unit = {},
    onPublishStory: (text: String, imageBase64: String, bgKey: String, videoBase64: String, videoDurationSec: Long) -> Unit = { _, _, _, _, _ -> },
    onDeleteStory: (String) -> Unit = {},
    observeStoryViewers: (String) -> kotlinx.coroutines.flow.Flow<List<com.example.data.StoryViewer>> = { kotlinx.coroutines.flow.flowOf(emptyList()) },
    onStoryViewed: (StoryItem) -> Unit = {},
    onStoryReact: (StoryItem, String) -> Unit = { _, _ -> },
    onStoryReply: (StoryItem, String) -> Unit = { _, _ -> },
    onOpenAiAssistant: () -> Unit = {},
    myProfile: PublicProfile? = null,
    onOpenSettings: () -> Unit = {}
) {
    // filter: "active" | "all" | "groups"
    var activeFilter by remember { mutableStateOf("active") }
    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var showCreateStoryDialog by remember { mutableStateOf(false) }
    var viewingStory by remember { mutableStateOf<StoryItem?>(null) }

    val otherProfiles = remember(allProfiles, currentUserId) {
        allProfiles.filter { it.userId != currentUserId }
    }
    val onlineProfiles = remember(otherProfiles) {
        otherProfiles.filter { StatusLabels.isActivelyOnline(it) }
    }
    val majlises = (majlisesState as? UiState.Success)?.data.orEmpty()
    val channels = (channelsState as? UiState.Success)?.data.orEmpty()

    val displayedPeople = remember(activeFilter, onlineProfiles, otherProfiles) {
        when (activeFilter) {
            "active" -> onlineProfiles.ifEmpty { otherProfiles }
            else -> otherProfiles.sortedByDescending { StatusLabels.isActivelyOnline(it) }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 100.dp)
        ) {
            // Bold white "الأشخاص" top bar + subtle create-group icon
            item(key = "people_top_bar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 10.dp, top = 12.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "الأشخاص",
                        fontSize = 29.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        maxLines = 1,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("rooms_screen_title")
                    )
                    IconButton(
                        onClick = { showCreateGroupDialog = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("create_majlis_rail_button")
                    ) {
                        Icon(
                            Icons.Rounded.Groups,
                            contentDescription = "إنشاء مجموعة جديدة",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }

            // Tall Portrait Story Cards Row matching screenshot
            item(key = "people_stories_row") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "add_story_card") {
                        AddStoryPortraitCard(
                            myProfile = myProfile,
                            onClick = { showCreateStoryDialog = true }
                        )
                    }
                    items(stories, key = { it.id }) { story ->
                        FriendStoryPortraitCard(
                            story = story,
                            onClick = { viewingStory = story }
                        )
                    }
                }
            }

            // Filter pills row ("X شخص نشط" | "الكل" | "المجموعات")
            item(key = "people_filter_pills") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item(key = "pill_active") {
                        PeopleFilterPill(
                            label = if (onlineProfiles.isNotEmpty()) "${onlineProfiles.size} شخص نشط" else "النشطون",
                            selected = activeFilter == "active",
                            onClick = { activeFilter = "active" }
                        )
                    }
                    item(key = "pill_all") {
                        PeopleFilterPill(
                            label = "الكل",
                            selected = activeFilter == "all",
                            onClick = { activeFilter = "all" }
                        )
                    }
                    item(key = "pill_groups") {
                        PeopleFilterPill(
                            label = if (majlises.isNotEmpty()) "المجموعات (${majlises.size})" else "المجموعات",
                            selected = activeFilter == "groups",
                            onClick = { activeFilter = "groups" }
                        )
                    }
                }
            }

            if (activeFilter == "groups") {
                when (majlisesState) {
                    UiState.Loading -> item {
                        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = GroupMessengerBlue)
                        }
                    }
                    is UiState.Error -> item {
                        Text(majlisesState.message, color = CoralDestructive, modifier = Modifier.padding(20.dp))
                    }
                    is UiState.Success -> {
                        if (majlises.isEmpty()) {
                            item { EmptyGroupsOledState(onCreate = { showCreateGroupDialog = true }) }
                        } else {
                            items(majlises, key = { it.id }) { majlis ->
                                val peerProfiles = majlis.memberUids
                                    .filter { it != currentUserId }
                                    .mapNotNull { uid -> allProfiles.firstOrNull { it.userId == uid } }
                                val isSelected = selectedMajlis?.id == majlis.id
                                val textCh = if (isSelected) channels.firstOrNull { it.kind == "text" } else null
                                val voiceCh = if (isSelected) channels.firstOrNull { it.kind == "voice" } else null
                                val isActiveHere = activeVoice?.majlisId == majlis.id

                                GroupThreadRow(
                                    majlis = majlis,
                                    peerProfiles = peerProfiles,
                                    isActiveCall = isActiveHere,
                                    onOpenChat = {
                                        onSelectMajlis(majlis.id)
                                        val fallbackText = textCh ?: Channel(id = "general", majlisId = majlis.id, name = "العام", kind = "text")
                                        onOpenTextChannel(majlis, fallbackText)
                                    },
                                    onStartAudioCall = {
                                        onSelectMajlis(majlis.id)
                                        onStartGroupCall(majlis, textCh, voiceCh, false)
                                    },
                                    onStartVideoCall = {
                                        onSelectMajlis(majlis.id)
                                        onStartGroupCall(majlis, textCh, voiceCh, true)
                                    }
                                )
                            }
                        }
                    }
                }
            } else {
                if (displayedPeople.isEmpty()) {
                    item(key = "people_empty") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp, horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                "لا يوجد أشخاص حالياً",
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "شارك رمز QR الخاص بك من القائمة لإضافة أصدقائك.",
                                color = GroupMutedText,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    items(displayedPeople, key = { it.userId }) { person ->
                        PersonActiveRow(
                            profile = person,
                            onClick = { onOpenChat(person.userId) }
                        )
                    }
                }
            }
        }

        // Floating circular AI swirl button at bottom-end matching screenshot
        Surface(
            onClick = onOpenAiAssistant,
            shape = CircleShape,
            color = PeopleAiFabBg,
            shadowElevation = 6.dp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 18.dp)
                .size(56.dp)
                .testTag("people_ai_fab")
        ) {
            Box(contentAlignment = Alignment.Center) {
                AiSwirlRingIcon(size = 30.dp)
            }
        }
    }

    if (showCreateGroupDialog) {
        CreateGroupByFriendsDialog(
            currentUserId = currentUserId,
            allProfiles = allProfiles,
            isBusy = isBusy,
            onDismiss = { showCreateGroupDialog = false },
            onCreate = { name, members, callType ->
                showCreateGroupDialog = false
                onCreateGroupFromFriends(name, members, callType)
            }
        )
    }

    if (showCreateStoryDialog) {
        StoryComposerDialog(
            onDismiss = { showCreateStoryDialog = false },
            onPublish = { text: String, img: String, bg: String, video: String, dur: Long ->
                showCreateStoryDialog = false
                onPublishStory(text, img, bg, video, dur)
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
            onDelete = { storyId ->
                onDeleteStory(storyId)
                viewingStory = null
            },
            observeViewers = observeStoryViewers,
            onStoryViewed = onStoryViewed,
            onReact = onStoryReact,
            onReply = onStoryReply
        )
    }
}

@Composable
private fun PeopleFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = if (selected) GroupPillDark else Color.Transparent,
        modifier = Modifier.height(48.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        ) {
            Text(
                text = label,
                color = if (selected) Color.White else GroupMutedText,
                fontSize = 15.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AddStoryPortraitCard(
    myProfile: PublicProfile?,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(width = 108.dp, height = 160.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF1A1A1D))
            .clickable(onClick = onClick)
            .testTag("people_add_story_card")
    ) {
        val photoUrl = myProfile?.photoUrl.orEmpty()
        if (photoUrl.isNotBlank()) {
            AsyncImage(
                model = photoUrl,
                contentDescription = "إضافة إلى القصة",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.25f), Color.Black.copy(alpha = 0.65f))
                        )
                    )
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
                .size(36.dp)
                .clip(CircleShape)
                .background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.Black, modifier = Modifier.size(22.dp))
        }
        Text(
            text = "إضافة إلى\nالقصة",
            color = Color.White,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 17.sp,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
        )
    }
}

@Composable
private fun FriendStoryPortraitCard(
    story: StoryItem,
    onClick: () -> Unit
) {
    val bmp = remember(story.imageBase64) {
        if (story.imageBase64.isNotBlank()) MajlisMediaHelper.decodeImageBitmap(story.imageBase64) else null
    }
    val gradientColors = storyGradientColors(story.bgColorKey)
    Box(
        modifier = Modifier
            .size(width = 108.dp, height = 160.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(gradientColors))
            .clickable(onClick = onClick)
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = story.authorName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (story.text.isNotBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 42.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = story.text,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.25f), Color.Transparent, Color.Black.copy(alpha = 0.65f))
                    )
                )
        )
        if (story.mediaType == "video" || story.videoBase64.isNotBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.58f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "قصة فيديو",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
                .size(38.dp)
                .clip(CircleShape)
                .border(2.5.dp, GroupMessengerBlue, CircleShape)
                .padding(2.dp)
                .clip(CircleShape)
                .background(Color(0xFF1F1F22)),
            contentAlignment = Alignment.Center
        ) {
            if (story.authorPhoto.isNotBlank()) {
                AsyncImage(
                    model = story.authorPhoto,
                    contentDescription = story.authorName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = story.authorName.take(1).ifBlank { "م" },
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
        }
        Text(
            text = story.authorName.ifBlank { "عضو مجلس" },
            color = Color.White,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 16.sp,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
        )
    }
}

@Composable
private fun PersonActiveRow(
    profile: PublicProfile,
    onClick: () -> Unit
) {
    val isOnline = StatusLabels.isActivelyOnline(profile)
    val subtitle = when {
        profile.bio.isNotBlank() -> profile.bio
        isOnline -> "نشط الآن"
        else -> StatusLabels.presenceText(profile)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvatarCircle(
            name = profile.displayName,
            photoUrl = profile.photoUrl,
            size = 52.dp,
            status = if (isOnline) "online" else profile.status
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = profile.displayName.ifBlank { "عضو مجلس" },
                color = Color.White,
                fontSize = 16.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = GroupMutedText,
                fontSize = 13.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GroupThreadRow(
    majlis: Majlis,
    peerProfiles: List<PublicProfile>,
    isActiveCall: Boolean,
    onOpenChat: () -> Unit,
    onStartAudioCall: () -> Unit,
    onStartVideoCall: () -> Unit
) {
    val firstOnline = peerProfiles.any { StatusLabels.isActivelyOnline(it) }
    val subtitle = when {
        isActiveCall -> "مكالمة جماعية جارية • اضغط للانضمام"
        peerProfiles.isNotEmpty() -> {
            val names = peerProfiles.take(2).joinToString("، ") { it.displayName.substringBefore(" ") }
            "${majlis.memberUids.size} أعضاء • $names"
        }
        else -> "${majlis.memberUids.size} أعضاء"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpenChat)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("server_rail_${majlis.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OverlappingGroupAvatar(
            groupName = majlis.name,
            photoUrls = peerProfiles.map { it.photoUrl },
            names = peerProfiles.map { it.displayName },
            size = 56.dp,
            isOnline = firstOnline || isActiveCall
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = majlis.name,
                color = Color.White,
                fontSize = 16.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = if (isActiveCall) StatusOnline else GroupMutedText,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onStartAudioCall, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Rounded.Call, contentDescription = "مكالمة صوتية جماعية", tint = Color(0xFF5B7BFF), modifier = Modifier.size(22.dp))
        }
        IconButton(onClick = onStartVideoCall, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Rounded.Videocam, contentDescription = "مكالمة فيديو جماعية", tint = Color(0xFF5B7BFF), modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
fun OverlappingGroupAvatar(
    groupName: String,
    photoUrls: List<String>,
    names: List<String> = emptyList(),
    size: Dp = 44.dp,
    isOnline: Boolean = false
) {
    val backUrl = photoUrls.getOrNull(0).orEmpty()
    val frontUrl = photoUrls.getOrNull(1).orEmpty()
    val backName = names.getOrNull(0) ?: groupName
    val frontName = names.getOrNull(1) ?: groupName

    Box(modifier = Modifier.size(size)) {
        if (photoUrls.size >= 2) {
            val circleSize = size * 0.68f
            MiniCircleAvatar(name = backName, photoUrl = backUrl, size = circleSize, modifier = Modifier.align(Alignment.TopStart))
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(circleSize + 3.dp)
                    .clip(CircleShape)
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                MiniCircleAvatar(name = frontName, photoUrl = frontUrl, size = circleSize)
            }
        } else {
            AvatarCircle(name = backName, photoUrl = backUrl, size = size, status = if (isOnline) "online" else null)
        }
        if (isOnline && photoUrls.size >= 2) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = 2.dp, y = (-2).dp)
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(Color.Black)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(StatusOnline)
            )
        }
    }
}

@Composable
private fun MiniCircleAvatar(
    name: String,
    photoUrl: String,
    size: Dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(0xFF2C2C2E)),
        contentAlignment = Alignment.Center
    ) {
        if (photoUrl.isNotBlank()) {
            AsyncImage(model = photoUrl, contentDescription = name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Text(text = name.take(1).ifBlank { "م" }, color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.38f).sp)
        }
    }
}

@Composable
private fun EmptyGroupsOledState(onCreate: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(GroupPillDark),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Groups, null, tint = GroupMessengerBlue, modifier = Modifier.size(36.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text("ابدأ مجموعة جديدة", fontSize = 20.sp, color = Color.White, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text("اختر أصدقاءك للحديث أو لبدء مكالمة جماعية.", style = MaterialTheme.typography.bodyMedium, color = GroupMutedText)
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onCreate,
            colors = ButtonDefaults.buttonColors(containerColor = GroupMessengerBlue, contentColor = Color.White),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("إنشاء مجموعة ودعوة أصدقاء", fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * Searchable friend picker used to start a group, add someone mid-chat, or add someone mid-call.
 */
@Composable
fun SearchAndInviteFriendDialog(
    title: String = "دعوة صديق إلى المجموعة",
    confirmLabel: String = "إنشاء المجموعة",
    currentUserId: String,
    allProfiles: List<PublicProfile>,
    excludedUids: Set<String> = emptySet(),
    singleSelectMode: Boolean = false,
    showGroupNameField: Boolean = false,
    defaultGroupName: String = "",
    onDismiss: () -> Unit,
    onSinglePick: (PublicProfile) -> Unit = {},
    onMultiConfirm: (groupName: String, picked: List<PublicProfile>, startCallType: String?) -> Unit = { _, _, _ -> }
) {
    var search by remember { mutableStateOf("") }
    var groupName by remember { mutableStateOf(defaultGroupName) }
    val selected = remember { mutableStateListOf<PublicProfile>() }

    val candidates = remember(allProfiles, currentUserId, excludedUids, search) {
        allProfiles
            .filter { it.userId != currentUserId && it.userId !in excludedUids }
            .filter {
                search.isBlank() ||
                    it.displayName.contains(search.trim(), ignoreCase = true) ||
                    it.usernameTag.contains(search.trim(), ignoreCase = true)
            }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GroupCardDark,
        title = { Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (showGroupNameField) {
                    OutlinedTextField(
                        value = groupName,
                        onValueChange = { if (it.length <= 60) groupName = it },
                        placeholder = { Text("اسم المجموعة (اختياري)", color = GroupMutedText) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = GroupMessengerBlue,
                            unfocusedBorderColor = Color(0xFF3A3A3C),
                            cursorColor = GroupMessengerBlue
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("ابحث عن صديق بالاسم...", color = GroupMutedText) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, tint = GroupMutedText) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = GroupMessengerBlue,
                        unfocusedBorderColor = Color(0xFF3A3A3C),
                        cursorColor = GroupMessengerBlue
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("invite_friend_search_input")
                )

                if (candidates.isEmpty()) {
                    Text("لا يوجد أصدقاء مطابقون للبحث حالياً.", color = GroupMutedText, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 12.dp))
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 270.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(candidates, key = { it.userId }) { person ->
                            val isSelected = selected.any { it.userId == person.userId }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) GroupMessengerBlue.copy(alpha = 0.22f) else GroupPillDark,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        if (singleSelectMode) onSinglePick(person)
                                        else if (isSelected) selected.removeAll { it.userId == person.userId }
                                        else selected.add(person)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AvatarCircle(
                                        name = person.displayName,
                                        photoUrl = person.photoUrl,
                                        size = 42.dp,
                                        status = if (StatusLabels.isActivelyOnline(person)) "online" else person.status
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(person.displayName, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(StatusLabels.presenceText(person), color = GroupMutedText, fontSize = 12.sp, maxLines = 1)
                                    }
                                    Icon(
                                        imageVector = if (singleSelectMode) Icons.Rounded.PersonAdd else if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.Add,
                                        contentDescription = if (isSelected) "محدد" else "اختيار",
                                        tint = if (isSelected || singleSelectMode) GroupMessengerBlue else GroupMutedText,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء", color = GroupMutedText) }
        },
        confirmButton = {
            if (!singleSelectMode) {
                Button(
                    onClick = { onMultiConfirm(groupName, selected.toList(), null) },
                    enabled = selected.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = GroupMessengerBlue, contentColor = Color.White),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Text(confirmLabel, fontWeight = FontWeight.Bold)
                }
            } else {
                TextButton(onClick = onDismiss) { Text("إغلاق", color = Color.White) }
            }
        }
    )
}

@Composable
private fun CreateGroupByFriendsDialog(
    currentUserId: String,
    allProfiles: List<PublicProfile>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onCreate: (name: String, members: List<PublicProfile>, callType: String?) -> Unit
) {
    SearchAndInviteFriendDialog(
        title = "إنشاء مجموعة جديدة",
        confirmLabel = if (isBusy) "جاري الإنشاء..." else "إنشاء",
        currentUserId = currentUserId,
        allProfiles = allProfiles,
        singleSelectMode = false,
        showGroupNameField = true,
        onDismiss = onDismiss,
        onMultiConfirm = { name, picked, callType -> onCreate(name, picked, callType) }
    )
}
