package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.calls.VoiceAudioEngine
import com.example.data.ChatMessage
import com.example.data.ChatThemePreset
import com.example.data.DirectMessage
import com.example.data.DirectThread
import com.example.data.DisappearOptions
import com.example.data.EncodedMediaPayload
import com.example.data.LocationAttachment
import com.example.data.Majlis
import com.example.data.MajlisMediaHelper
import com.example.data.MessageReplyDraft
import com.example.data.PublicProfile
import com.example.data.StatusLabels
import com.example.data.UiState
import com.example.data.VoiceNotePlayer
import com.example.data.VoiceNoteRecorder
import com.example.data.WhiteboardState
import com.example.ui.theme.CoralDestructive
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

@Composable
fun ChannelChatScreen(
    title: String,
    subtitle: String,
    currentUserId: String,
    messagesState: UiState<List<ChatMessage>>,
    pinnedText: String = "",
    pinnedSender: String = "",
    disappearAfterSec: Long = 0L,
    chatThemeKey: String = "default",
    isDarkTheme: Boolean = true,
    initialDraft: String = "",
    dataSaverMode: Boolean = false,
    onDraftChange: (String) -> Unit = {},
    onSelectChatTheme: (String) -> Unit = {},
    onTranslateText: (suspend (String) -> Result<String>)? = null,
    onExtractTextFromImage: (suspend (Bitmap) -> Result<String>)? = null,
    onBack: () -> Unit,
    onSend: (String, String, MessageReplyDraft?, EncodedMediaPayload?, LocationAttachment?, String, Boolean) -> Unit,
    onReact: (messageId: String, currentReactions: Map<String, String>, emoji: String) -> Unit = { _, _, _ -> },
    onPinMessage: (messageId: String, text: String, senderName: String) -> Unit = { _, _, _ -> },
    onSetDisappearTimer: (Long) -> Unit = {},
    onEditMessage: (messageId: String, newBody: String) -> Unit = { _, _ -> },
    onUnsendMessage: (messageId: String) -> Unit = {},
    onRestoreMessage: (messageId: String, originalBody: String) -> Unit = { _, _ -> },
    onSummarize: (List<String>) -> Unit = {},
    onNotice: (String) -> Unit = {},
    groupPeerPhotoUrls: List<String> = emptyList(),
    groupPeerNames: List<String> = emptyList(),
    groupMemberUids: List<String> = emptyList(),
    allProfiles: List<PublicProfile> = emptyList(),
    onGroupAudioCall: (() -> Unit)? = null,
    onGroupVideoCall: (() -> Unit)? = null,
    onGroupJoinCall: (() -> Unit)? = null,
    onGroupAddMember: ((PublicProfile) -> Unit)? = null,
    onGroupRename: ((String) -> Unit)? = null,
    onGroupRemoveMember: ((String) -> Unit)? = null,
    onGroupToggleAdmin: ((String, Boolean) -> Unit)? = null,
    onToggleBroadcast: ((Boolean) -> Unit)? = null,
    onForwardToUser: ((PublicProfile, DisplayMessageItem) -> Unit)? = null,
    onSaveToNotes: ((DisplayMessageItem) -> Unit)? = null,
    onTranscribeVoice: (suspend (String, String) -> Result<String>)? = null,
    onAskInlineHelper: (suspend (String, List<String>) -> Result<String>)? = null,
    observeWhiteboard: Flow<WhiteboardState?> = flowOf(null),
    onSaveWhiteboard: (String) -> Unit = {},
    groupMajlis: Majlis? = null,
    fontScale: Float = 1f,
    sharedNote: String = "",
    onUpdateSharedNote: (String) -> Unit = {},
    groupRulesAccepted: Boolean = true,
    onAcceptGroupRules: () -> Unit = {},
    onUpdateGameBody: (messageId: String, newBody: String) -> Unit = { _, _ -> },
    onPlaybackSpeedChanged: (Float) -> Unit = {}
) {
    val items = remember(messagesState) {
        (messagesState as? UiState.Success)?.data.orEmpty().map {
            DisplayMessageItem(
                id = it.id,
                senderId = it.senderId,
                senderName = it.senderName,
                senderPhoto = it.senderPhoto,
                body = it.body,
                kind = it.kind,
                timeLabel = formatChatTime(it.createdAt),
                reactions = it.reactions,
                replyToSender = it.replyToSender,
                replyToPreview = it.replyToPreview,
                mediaBase64 = it.mediaBase64,
                mediaMime = it.mediaMime,
                mediaName = it.mediaName,
                mediaDurationSec = it.mediaDurationSec,
                edited = it.edited,
                deleted = it.deleted,
                latitude = it.latitude,
                longitude = it.longitude,
                locationLabel = it.locationLabel,
                effect = it.effect,
                spoiler = it.spoiler,
                createdAtMillis = it.createdAt?.toDate()?.time ?: 0L
            )
        }
    }
    ChatScreenBody(
        title = title,
        subtitle = subtitle,
        isDirect = false,
        peerPhotoUrl = "",
        peerProfile = null,
        directThread = null,
        nickname = "",
        peerIsTyping = false,
        pinnedText = pinnedText,
        pinnedSender = pinnedSender,
        disappearAfterSec = disappearAfterSec,
        chatThemeKey = chatThemeKey,
        initialDraft = initialDraft,
        dataSaverMode = dataSaverMode,
        currentUserId = currentUserId,
        isLoading = messagesState is UiState.Loading,
        errorText = (messagesState as? UiState.Error)?.message,
        messages = items,
        onBack = onBack,
        onSend = onSend,
        onDraftChange = onDraftChange,
        onSelectChatTheme = onSelectChatTheme,
        onSaveNickname = {},
        onUpdateWatchState = { _, _, _, _ -> },
        onTranslateText = onTranslateText,
        onExtractTextFromImage = onExtractTextFromImage,
        onReact = onReact,
        onSetTyping = {},
        onPinMessage = onPinMessage,
        onSetDisappearTimer = onSetDisappearTimer,
        onEditMessage = onEditMessage,
        onUnsendMessage = onUnsendMessage,
        onRestoreMessage = onRestoreMessage,
        onSummarize = onSummarize,
        onBlockPeer = null,
        onReportPeer = null,
        onCallClick = onGroupAudioCall,
        onVideoCallClick = onGroupVideoCall,
        onNotice = onNotice,
        groupPeerPhotoUrls = groupPeerPhotoUrls,
        groupPeerNames = groupPeerNames,
        groupMemberUids = groupMemberUids,
        allProfiles = allProfiles,
        onJoinCallLog = { onGroupJoinCall?.invoke() },
        onGroupAddMember = onGroupAddMember,
        onGroupRename = onGroupRename,
        onGroupRemoveMember = onGroupRemoveMember,
        onGroupToggleAdmin = onGroupToggleAdmin,
        onToggleBroadcast = onToggleBroadcast,
        onForwardToUser = onForwardToUser,
        onSaveToNotes = onSaveToNotes,
        onTranscribeVoice = onTranscribeVoice,
        onAskInlineHelper = onAskInlineHelper,
        observeWhiteboard = observeWhiteboard,
        onSaveWhiteboard = onSaveWhiteboard,
        groupMajlis = groupMajlis,
        onDirectInviteToGroup = null,
        fontScale = fontScale,
        sharedNote = sharedNote,
        onUpdateSharedNote = onUpdateSharedNote,
        groupRulesAccepted = groupRulesAccepted,
        onAcceptGroupRules = onAcceptGroupRules,
        onUpdateGameBody = onUpdateGameBody,
        onPlaybackSpeedChanged = onPlaybackSpeedChanged
    )
}

@Composable
fun DirectChatScreen(
    title: String,
    subtitle: String,
    peerProfile: PublicProfile? = null,
    directThread: DirectThread? = null,
    nickname: String = "",
    peerPhotoUrl: String = "",
    peerIsTyping: Boolean = false,
    pinnedText: String = "",
    pinnedSender: String = "",
    disappearAfterSec: Long = 0L,
    chatThemeKey: String = "default",
    isDarkTheme: Boolean = true,
    initialDraft: String = "",
    dataSaverMode: Boolean = false,
    onDraftChange: (String) -> Unit = {},
    onSelectChatTheme: (String) -> Unit = {},
    onSaveNickname: (String) -> Unit = {},
    onUpdateWatchState: (String, String, Boolean, Long) -> Unit = { _, _, _, _ -> },
    onTranslateText: (suspend (String) -> Result<String>)? = null,
    onExtractTextFromImage: (suspend (Bitmap) -> Result<String>)? = null,
    currentUserId: String,
    messagesState: UiState<List<DirectMessage>>,
    onBack: () -> Unit,
    onSend: (String, String, MessageReplyDraft?, EncodedMediaPayload?, LocationAttachment?, String, Boolean) -> Unit,
    onReact: (messageId: String, currentReactions: Map<String, String>, emoji: String) -> Unit = { _, _, _ -> },
    onSetTyping: (Boolean) -> Unit = {},
    onPinMessage: (messageId: String, text: String, senderName: String) -> Unit = { _, _, _ -> },
    onSetDisappearTimer: (Long) -> Unit = {},
    onEditMessage: (messageId: String, newBody: String) -> Unit = { _, _ -> },
    onUnsendMessage: (messageId: String) -> Unit = {},
    onRestoreMessage: (messageId: String, originalBody: String) -> Unit = { _, _ -> },
    onSummarize: (List<String>) -> Unit = {},
    onBlockPeer: ((PublicProfile) -> Unit)? = null,
    onReportPeer: ((reason: String, details: String) -> Unit)? = null,
    onCallClick: () -> Unit,
    onVideoCallClick: (() -> Unit)? = null,
    onInviteToGroup: ((PublicProfile) -> Unit)? = null,
    onForwardToUser: ((PublicProfile, DisplayMessageItem) -> Unit)? = null,
    onSaveToNotes: ((DisplayMessageItem) -> Unit)? = null,
    onTranscribeVoice: (suspend (String, String) -> Result<String>)? = null,
    onAskInlineHelper: (suspend (String, List<String>) -> Result<String>)? = null,
    observeWhiteboard: Flow<WhiteboardState?> = flowOf(null),
    onSaveWhiteboard: (String) -> Unit = {},
    allProfiles: List<PublicProfile> = emptyList(),
    onNotice: (String) -> Unit = {},
    fontScale: Float = 1f,
    sharedNote: String = "",
    onUpdateSharedNote: (String) -> Unit = {},
    onUpdateGameBody: (messageId: String, newBody: String) -> Unit = { _, _ -> },
    onPlaybackSpeedChanged: (Float) -> Unit = {}
) {
    val items = remember(messagesState) {
        (messagesState as? UiState.Success)?.data.orEmpty().map {
            DisplayMessageItem(
                id = it.id,
                senderId = it.senderId,
                senderName = it.senderName,
                senderPhoto = it.senderPhoto,
                body = it.body,
                kind = it.kind,
                timeLabel = formatChatTime(it.createdAt),
                status = it.status,
                reactions = it.reactions,
                replyToSender = it.replyToSender,
                replyToPreview = it.replyToPreview,
                mediaBase64 = it.mediaBase64,
                mediaMime = it.mediaMime,
                mediaName = it.mediaName,
                mediaDurationSec = it.mediaDurationSec,
                edited = it.edited,
                deleted = it.deleted,
                latitude = it.latitude,
                longitude = it.longitude,
                locationLabel = it.locationLabel,
                effect = it.effect,
                spoiler = it.spoiler,
                createdAtMillis = it.createdAt?.toDate()?.time ?: 0L
            )
        }
    }
    ChatScreenBody(
        title = title,
        subtitle = subtitle,
        isDirect = true,
        peerPhotoUrl = peerPhotoUrl,
        peerProfile = peerProfile,
        directThread = directThread,
        nickname = nickname,
        peerIsTyping = peerIsTyping,
        pinnedText = pinnedText,
        pinnedSender = pinnedSender,
        disappearAfterSec = disappearAfterSec,
        chatThemeKey = chatThemeKey,
        initialDraft = initialDraft,
        dataSaverMode = dataSaverMode,
        currentUserId = currentUserId,
        isLoading = messagesState is UiState.Loading,
        errorText = (messagesState as? UiState.Error)?.message,
        messages = items,
        onBack = onBack,
        onSend = onSend,
        onDraftChange = onDraftChange,
        onSelectChatTheme = onSelectChatTheme,
        onSaveNickname = onSaveNickname,
        onUpdateWatchState = onUpdateWatchState,
        onTranslateText = onTranslateText,
        onExtractTextFromImage = onExtractTextFromImage,
        onReact = onReact,
        onSetTyping = onSetTyping,
        onPinMessage = onPinMessage,
        onSetDisappearTimer = onSetDisappearTimer,
        onEditMessage = onEditMessage,
        onUnsendMessage = onUnsendMessage,
        onRestoreMessage = onRestoreMessage,
        onSummarize = onSummarize,
        onBlockPeer = onBlockPeer,
        onReportPeer = onReportPeer,
        onCallClick = onCallClick,
        onVideoCallClick = onVideoCallClick,
        onNotice = onNotice,
        allProfiles = allProfiles,
        onJoinCallLog = { onCallClick() },
        onForwardToUser = onForwardToUser,
        onSaveToNotes = onSaveToNotes,
        onTranscribeVoice = onTranscribeVoice,
        onAskInlineHelper = onAskInlineHelper,
        observeWhiteboard = observeWhiteboard,
        onSaveWhiteboard = onSaveWhiteboard,
        onDirectInviteToGroup = onInviteToGroup,
        fontScale = fontScale,
        sharedNote = sharedNote,
        onUpdateSharedNote = onUpdateSharedNote,
        groupRulesAccepted = true,
        onAcceptGroupRules = {},
        onUpdateGameBody = onUpdateGameBody,
        onPlaybackSpeedChanged = onPlaybackSpeedChanged
    )
}

@Composable
private fun ChatScreenBody(
    title: String,
    subtitle: String,
    isDirect: Boolean,
    peerPhotoUrl: String,
    peerProfile: PublicProfile?,
    directThread: DirectThread?,
    nickname: String,
    peerIsTyping: Boolean,
    pinnedText: String,
    pinnedSender: String,
    disappearAfterSec: Long,
    chatThemeKey: String,
    initialDraft: String,
    dataSaverMode: Boolean,
    currentUserId: String,
    isLoading: Boolean,
    errorText: String?,
    messages: List<DisplayMessageItem>,
    onBack: () -> Unit,
    onSend: (String, String, MessageReplyDraft?, EncodedMediaPayload?, LocationAttachment?, String, Boolean) -> Unit,
    onDraftChange: (String) -> Unit,
    onSelectChatTheme: (String) -> Unit,
    onSaveNickname: (String) -> Unit,
    onUpdateWatchState: (String, String, Boolean, Long) -> Unit,
    onTranslateText: (suspend (String) -> Result<String>)?,
    onExtractTextFromImage: (suspend (Bitmap) -> Result<String>)?,
    onReact: (messageId: String, currentReactions: Map<String, String>, emoji: String) -> Unit,
    onSetTyping: (Boolean) -> Unit,
    onPinMessage: (messageId: String, text: String, senderName: String) -> Unit,
    onSetDisappearTimer: (Long) -> Unit,
    onEditMessage: (messageId: String, newBody: String) -> Unit,
    onUnsendMessage: (messageId: String) -> Unit,
    onRestoreMessage: (messageId: String, originalBody: String) -> Unit,
    onSummarize: (List<String>) -> Unit,
    onBlockPeer: ((PublicProfile) -> Unit)?,
    onReportPeer: ((reason: String, details: String) -> Unit)?,
    onCallClick: (() -> Unit)?,
    onVideoCallClick: (() -> Unit)?,
    onNotice: (String) -> Unit,
    groupPeerPhotoUrls: List<String> = emptyList(),
    groupPeerNames: List<String> = emptyList(),
    groupMemberUids: List<String> = emptyList(),
    allProfiles: List<PublicProfile> = emptyList(),
    onJoinCallLog: ((DisplayMessageItem) -> Unit)? = null,
    onGroupAddMember: ((PublicProfile) -> Unit)? = null,
    onGroupRename: ((String) -> Unit)? = null,
    onGroupRemoveMember: ((String) -> Unit)? = null,
    onGroupToggleAdmin: ((String, Boolean) -> Unit)? = null,
    onToggleBroadcast: ((Boolean) -> Unit)? = null,
    onForwardToUser: ((PublicProfile, DisplayMessageItem) -> Unit)? = null,
    onSaveToNotes: ((DisplayMessageItem) -> Unit)? = null,
    onTranscribeVoice: (suspend (String, String) -> Result<String>)? = null,
    onAskInlineHelper: (suspend (String, List<String>) -> Result<String>)? = null,
    observeWhiteboard: Flow<WhiteboardState?> = flowOf(null),
    onSaveWhiteboard: (String) -> Unit = {},
    groupMajlis: Majlis? = null,
    onDirectInviteToGroup: ((PublicProfile) -> Unit)? = null,
    fontScale: Float = 1f,
    sharedNote: String = "",
    onUpdateSharedNote: (String) -> Unit = {},
    groupRulesAccepted: Boolean = true,
    onAcceptGroupRules: () -> Unit = {},
    onUpdateGameBody: (messageId: String, newBody: String) -> Unit = { _, _ -> },
    onPlaybackSpeedChanged: (Float) -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val themePreset = ChatThemePreset.fromKey(chatThemeKey)
    val displayTitle = nickname.ifBlank { title }
    val listState = rememberLazyListState()
    val scrollShift by remember {
        derivedStateOf { ((listState.firstVisibleItemIndex * 18f) + (listState.firstVisibleItemScrollOffset / 18f)) % 220f }
    }
    val outgoingBrush = remember(themePreset, scrollShift) {
        if (themePreset.bubbleHex != 0L) {
            val c = Color(themePreset.bubbleHex)
            Brush.linearGradient(listOf(c, c.copy(alpha = 0.85f)))
        } else {
            val shift = (scrollShift / 220f).coerceIn(0f, 1f)
            val startColor = androidx.compose.ui.graphics.lerp(ChatOutgoingBlue, Color(0xFF3B82F6), shift * 0.35f)
            val endColor = androidx.compose.ui.graphics.lerp(ChatOutgoingPurple, Color(0xFF7C3AED), shift * 0.35f)
            Brush.linearGradient(listOf(startColor, endColor))
        }
    }

    var draft by remember { mutableStateOf(initialDraft) }
    var selectedEffect by remember { mutableStateOf("") }
    var spoilerArmed by remember { mutableStateOf(false) }
    var activeEffect by remember { mutableStateOf("") }
    var activeEffectTrigger by remember { mutableLongStateOf(0L) }
    var effectsInitialized by remember { mutableStateOf(false) }
    var lastSeenEffectMsgId by remember { mutableStateOf("") }
    var lastKnownMsgCount by remember { mutableIntStateOf(0) }
    var unreadBelowCount by remember { mutableIntStateOf(0) }

    var replyDraft by remember { mutableStateOf<MessageReplyDraft?>(null) }
    var selectedMsg by remember { mutableStateOf<DisplayMessageItem?>(null) }
    var editingMsg by remember { mutableStateOf<DisplayMessageItem?>(null) }
    var forwardMsg by remember { mutableStateOf<DisplayMessageItem?>(null) }
    var remindMsg by remember { mutableStateOf<DisplayMessageItem?>(null) }
    var undoDeleted by remember { mutableStateOf<Pair<String, String>?>(null) }

    var showAttachSheet by remember { mutableStateOf(false) }
    var showEmojiSheet by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }
    var showTimerDialog by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showEffectPicker by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showNicknameDialog by remember { mutableStateOf(false) }
    var showWatchDialog by remember { mutableStateOf(false) }
    var showPollDialog by remember { mutableStateOf(false) }
    var showEventDialog by remember { mutableStateOf(false) }
    var showWhiteboardDialog by remember { mutableStateOf(false) }
    var showAlbumDialog by remember { mutableStateOf(false) }
    var showSpinWheelDialog by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var showGroupAddDialog by remember { mutableStateOf(false) }
    var showGroupRenameDialog by remember { mutableStateOf(false) }
    var showGroupMembersDialog by remember { mutableStateOf(false) }
    var showDirectInviteDialog by remember { mutableStateOf(false) }
    var showCountdownDialog by remember { mutableStateOf(false) }
    var showTimeSlotDialog by remember { mutableStateOf(false) }
    var showGamePickerDialog by remember { mutableStateOf(false) }
    var showSharedNoteDialog by remember { mutableStateOf(false) }
    var partialQuoteTarget by remember { mutableStateOf<DisplayMessageItem?>(null) }
    var pendingEditBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var fullscreenBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var fullscreenItem by remember { mutableStateOf<DisplayMessageItem?>(null) }
    var burstMsgId by remember { mutableStateOf("") }
    var burstEmoji by remember { mutableStateOf("") }
    var burstToken by remember { mutableIntStateOf(0) }

    var showOcrDialog by remember { mutableStateOf(false) }
    var ocrLoading by remember { mutableStateOf(false) }
    var ocrText by remember { mutableStateOf("") }
    var ocrError by remember { mutableStateOf<String?>(null) }
    val translations = remember { mutableStateMapOf<String, String>() }
    val translatingIds = remember { mutableStateMapOf<String, Boolean>() }

    // Voice recording
    val recorder = remember(context) { VoiceNoteRecorder(context) }
    var isRecording by remember { mutableStateOf(false) }
    var isRecordingPaused by remember { mutableStateOf(false) }
    var micAmplitude by remember { mutableStateOf(0f) }
    var recordingSec by remember { mutableLongStateOf(0L) }
    val playingVoiceId by VoiceNotePlayer.playingId.collectAsStateWithLifecycle()
    val voiceProgress by VoiceNotePlayer.progress.collectAsStateWithLifecycle()

    LaunchedEffect(isRecording, isRecordingPaused) {
        if (isRecording) {
            var tick = 0
            while (isRecording) {
                if (!isRecordingPaused) {
                    micAmplitude = recorder.currentAmplitudeNormalized()
                    tick++
                    if (tick % 8 == 0) recordingSec++
                }
                delay(125L)
            }
        } else {
            recordingSec = 0L
            micAmplitude = 0f
            isRecordingPaused = false
        }
    }

    // Undo delete auto-hide after 5 seconds
    LaunchedEffect(undoDeleted) {
        if (undoDeleted != null) {
            delay(5000L)
            undoDeleted = null
        }
    }

    // Cleanup on leave
    DisposableEffect(Unit) {
        onDispose {
            onSetTyping(false)
            recorder.stopAndDiscard()
            VoiceNotePlayer.stop()
        }
    }

    val entries = remember(messages) { buildGroupedDisplayEntries(messages) }
    val stats = remember(messages, currentUserId) { computeChatStats(messages, currentUserId) }
    val isAtBottom by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: return@derivedStateOf true
            last >= (info.totalItemsCount - 2).coerceAtLeast(0)
        }
    }
    LaunchedEffect(isAtBottom) {
        if (isAtBottom) unreadBelowCount = 0
    }

    // Scroll & sound effects & message particle effects
    LaunchedEffect(messages.size) {
        if (messages.isEmpty()) {
            lastKnownMsgCount = 0
            return@LaunchedEffect
        }
        val latest = messages.last()
        if (!effectsInitialized) {
            effectsInitialized = true
            lastSeenEffectMsgId = latest.id
            lastKnownMsgCount = messages.size
            listState.scrollToItem((entries.size).coerceAtLeast(0))
            return@LaunchedEffect
        }
        if (messages.size > lastKnownMsgCount) {
            if (latest.senderId != currentUserId) playChatSound(context, isSend = false)
            if (latest.effect.isNotBlank() && latest.id != lastSeenEffectMsgId) {
                lastSeenEffectMsgId = latest.id
                activeEffect = latest.effect
                activeEffectTrigger = System.currentTimeMillis()
            }
            if (isAtBottom || latest.senderId == currentUserId) {
                listState.animateScrollToItem((entries.size).coerceAtLeast(0))
                unreadBelowCount = 0
            } else {
                unreadBelowCount += (messages.size - lastKnownMsgCount)
            }
        }
        lastKnownMsgCount = messages.size
    }

    val isGroupOwner = groupMajlis?.ownerId == currentUserId || (groupMajlis?.adminUids?.contains(currentUserId) == true)
    val isBroadcastReadOnly = !isDirect && (groupMajlis?.isBroadcast == true) && !isGroupOwner
    val lastReadMineId = remember(messages, currentUserId) {
        messages.lastOrNull { it.senderId == currentUserId && it.status == "read" && !it.deleted }?.id
    }

    val mentionSuggestions = remember(draft, allProfiles, groupMemberUids, isDirect, peerProfile) {
        val atIdx = draft.lastIndexOf('@')
        if (atIdx < 0) return@remember emptyList()
        val token = draft.substring(atIdx + 1)
        if (token.contains(" ")) return@remember emptyList()
        val pool = if (isDirect) listOfNotNull(peerProfile)
        else allProfiles.filter { it.userId in groupMemberUids && it.userId != currentUserId }
        pool.filter { token.isBlank() || it.displayName.contains(token, ignoreCase = true) }
    }
    val smartReplies = remember(messages.lastOrNull()?.id, currentUserId) {
        val last = messages.lastOrNull { !it.deleted && it.kind == "text" }
        if (last != null && last.senderId != currentUserId) detectSmartReplies(last.body) else emptyList()
    }
    val calcResult = remember(draft) { evaluateInlineCalculator(draft) }
    val emojiShortcodes = remember(draft) { suggestEmojisForShortcode(draft) }

    val triggerOcr: (Bitmap) -> Unit = { bmp ->
        val fn = onExtractTextFromImage
        if (fn != null) {
            showOcrDialog = true
            ocrLoading = true
            ocrText = ""
            ocrError = null
            scope.launch {
                val res = fn(bmp)
                ocrLoading = false
                if (res.isSuccess) ocrText = res.getOrDefault("")
                else ocrError = res.exceptionOrNull()?.localizedMessage ?: "تعذر قراءة النص"
            }
        }
    }

    val sendTextAction: (String) -> Unit = { textToSend ->
        val trimmed = textToSend.trim()
        if (trimmed.isNotBlank()) {
            val useSpoiler = spoilerArmed
            val useEffect = selectedEffect
            onSend(trimmed, "text", replyDraft, null, null, useEffect, useSpoiler)
            playChatSound(context, isSend = true)
            draft = ""
            onDraftChange("")
            replyDraft = null
            selectedEffect = ""
            spoilerArmed = false

            // Inline @مساعد AI invocation!
            if (trimmed.contains("@مساعد") && onAskInlineHelper != null) {
                val question = trimmed.replace("@مساعد", "").trim().ifBlank { "لخص أو أجب على آخر الرسائل" }
                val recentLines = messages.takeLast(8).filterNot { it.deleted }.map { "${it.senderName}: ${messagePreviewText(it)}" }
                scope.launch {
                    val res = onAskInlineHelper(question, recentLines)
                    res.onSuccess { reply ->
                        onSend("🤖 المساعد: ${reply.trim()}", "text", null, null, null, "", false)
                    }.onFailure { err ->
                        onNotice("تعذر رد المساعد: ${err.localizedMessage.orEmpty()}")
                    }
                }
            }
        }
    }

    // Launchers — open pre-send Image Editor (HD / View Once / Blur Brush)
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            BitmapFactory.decodeStream(stream)
                        }
                    }.getOrNull()
                }
                if (bmp != null) {
                    pendingEditBitmap = bmp
                } else {
                    onNotice("تعذر فتح الصورة")
                }
            }
        }
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp ->
        if (bmp != null) {
            pendingEditBitmap = bmp
        }
    }
    val fileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val res = MajlisMediaHelper.encodePickedFile(context, uri)
                res.onSuccess { payload ->
                    onSend(payload.name.ifBlank { "ملف مرفق" }, "file", replyDraft, payload, null, "", false)
                    playChatSound(context, isSend = true)
                    replyDraft = null
                }.onFailure { err ->
                    onNotice(err.localizedMessage ?: "الملف كبير جداً (الحد 150 KB)")
                }
            }
        }
    }
    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            if (recorder.start().isSuccess) isRecording = true
            else onNotice("تعذر بدء التسجيل الصوتي")
        } else {
            onNotice("يرجى السماح بصلاحية الميكروفون للتسجيل")
        }
    }
    val cameraPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) cameraLauncher.launch(null) else onNotice("يرجى السماح بصلاحية الكاميرا")
    }
    val locPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        val ok = res.values.any { it }
        if (ok) {
            MajlisLocationHelper.fetchCurrentLocation(context) { result ->
                result.onSuccess { loc ->
                    onSend("موقع مباشر", "location", replyDraft, null, loc, "", false)
                    playChatSound(context, isSend = true)
                    replyDraft = null
                }.onFailure { onNotice(it.localizedMessage ?: "تعذر جلب الموقع") }
            }
        } else {
            onNotice("يرجى السماح بصلاحية الموقع")
        }
    }

    val blurActive = selectedMsg != null
    Box(modifier = Modifier.fillMaxSize().background(ChatOledBlack)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (blurActive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(18.dp)
                    else Modifier
                )
        ) {
            // Top Bar with brighter Messenger Blue/Violet icons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ChatOledBlack)
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp).testTag("chat_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع", tint = ChatTopIconBlue, modifier = Modifier.size(25.dp))
                }
                if (isDirect) {
                    Box(modifier = Modifier.size(38.dp)) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1F1F22)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (peerPhotoUrl.isNotBlank()) {
                                AsyncImage(
                                    model = peerPhotoUrl,
                                    contentDescription = displayTitle,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                                )
                            } else {
                                Text(displayTitle.take(1).ifBlank { "م" }, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (StatusLabels.isActivelyOnline(peerProfile)) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .size(11.dp)
                                    .clip(CircleShape)
                                    .background(ChatOledBlack)
                                    .padding(2.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF22C55E))
                            )
                        }
                    }
                } else {
                    OverlappingGroupAvatar(groupName = displayTitle, photoUrls = groupPeerPhotoUrls, names = groupPeerNames, size = 38.dp)
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f).clickable { showInfoSheet = true }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(displayTitle, color = Color.White, fontSize = 16.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        if (peerProfile?.quietMode == true) Text("🌙", fontSize = 13.sp)
                        if (stats.streakDays > 0) {
                            Text("🔥${stats.streakDays}", color = Color(0xFFFFB020), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    val statusSub = when {
                        peerIsTyping -> "يكتب الآن..."
                        peerProfile?.activityStatus?.isNotBlank() == true -> peerProfile.activityStatus
                        isDirect -> StatusLabels.presenceText(peerProfile).ifBlank { subtitle }
                        else -> subtitle
                    }
                    if (statusSub.isNotBlank()) {
                        Text(statusSub, color = if (peerIsTyping) ChatTopIconBlue else ChatMutedText, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (onDirectInviteToGroup != null) {
                    IconButton(onClick = { showDirectInviteDialog = true }, modifier = Modifier.size(44.dp)) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = "تحويل لمجموعة", tint = ChatTopIconViolet, modifier = Modifier.size(22.dp))
                    }
                }
                if (onCallClick != null) {
                    IconButton(onClick = onCallClick, modifier = Modifier.size(44.dp).testTag("chat_audio_call_button")) {
                        Icon(Icons.Rounded.Call, contentDescription = "مكالمة صوتية", tint = ChatTopIconBlue, modifier = Modifier.size(23.dp))
                    }
                }
                if (onVideoCallClick != null) {
                    IconButton(onClick = onVideoCallClick, modifier = Modifier.size(44.dp).testTag("chat_video_call_button")) {
                        Icon(Icons.Rounded.Videocam, contentDescription = "مكالمة فيديو", tint = ChatTopIconBlue, modifier = Modifier.size(25.dp))
                    }
                }
                IconButton(onClick = { showInfoSheet = true }, modifier = Modifier.size(44.dp).testTag("chat_info_button")) {
                    Icon(Icons.Rounded.Info, contentDescription = "معلومات المحادثة والإحصائيات", tint = ChatTopIconViolet, modifier = Modifier.size(23.dp))
                }
            }

            // Banners (Pinned / Vanish / Broadcast)
            if (pinnedText.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF1A1A22))
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.PushPin, null, tint = ChatTopIconBlue, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (pinnedSender.isNotBlank()) "$pinnedSender: $pinnedText" else pinnedText,
                        color = Color.White,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            // Editable Shared Note Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF12151E))
                    .clickable { showSharedNoteDialog = true }
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .testTag("shared_note_bar"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.EditNote, null, tint = Color(0xFF60A5FA), modifier = Modifier.size(16.dp))
                Text(
                    text = sharedNote.ifBlank { "أضف ملاحظة مشتركة للمحادثة..." },
                    color = if (sharedNote.isBlank()) ChatMutedText else Color(0xFFE2E8F0),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            if (disappearAfterSec in 1L..30L) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF28173A))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.VisibilityOff, null, tint = Color(0xFFD8B4FE), modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("وضع الاختفاء مفعّل • تختفي الرسائل بعد $disappearAfterSec ث", color = Color(0xFFE9D5FF), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            } else if (!isDirect && groupMajlis?.isBroadcast == true) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF142238))
                        .padding(horizontal = 14.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.Campaign, null, tint = ChatTopIconBlue, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("قناة بث رسمية", color = Color(0xFF93C5FD), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }

            // Messages area
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    isLoading -> CircularProgressIndicator(color = ChatTopIconBlue, modifier = Modifier.align(Alignment.Center))
                    errorText != null -> Text(errorText, color = CoralDestructive, modifier = Modifier.align(Alignment.Center).padding(20.dp))
                    else -> {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier.fillMaxSize().testTag("chat_messages_list")
                        ) {
                            if (!isDirect && groupMajlis != null) {
                                item(key = "group_hero") {
                                    GroupChatHeroHeader(
                                        groupName = displayTitle,
                                        photoUrls = groupPeerPhotoUrls,
                                        names = groupPeerNames,
                                        onAdd = { showGroupAddDialog = true },
                                        onRename = { showGroupRenameDialog = true },
                                        onMembers = { showGroupMembersDialog = true }
                                    )
                                }
                            }
                            itemsIndexed(entries, key = { _, e -> e.stableKey }) { idx, entry ->
                                when (entry) {
                                    is ChatDisplayEntry.Album -> {
                                        val isMine = entry.items.first().senderId == currentUserId
                                        AlbumBubble(
                                            items = entry.items,
                                            isMine = isMine,
                                            showAvatar = !isMine,
                                            peerPhotoUrl = peerPhotoUrl,
                                            outgoingBrush = outgoingBrush,
                                            incomingBg = ChatIncomingGray,
                                            onOpenImage = { fullscreenBitmap = it },
                                            onLongClick = { selectedMsg = it }
                                        )
                                    }

                                    is ChatDisplayEntry.Single -> {
                                        val item = entry.item
                                        if (item.kind == "system") {
                                            SystemMessageBanner(item.body)
                                        } else {
                                            val prevSingle = (entries.getOrNull(idx - 1) as? ChatDisplayEntry.Single)?.item
                                            val nextSingle = (entries.getOrNull(idx + 1) as? ChatDisplayEntry.Single)?.item
                                            val isMine = item.senderId == currentUserId
                                            val isFirst = prevSingle?.senderId != item.senderId || prevSingle.kind == "system"
                                            val isLast = nextSingle?.senderId != item.senderId || nextSingle.kind == "system"
                                            MessageBubble(
                                                item = item,
                                                isMine = isMine,
                                                showSenderName = !isDirect && isFirst,
                                                showAvatar = !isMine && isLast,
                                                isFirstInGroup = isFirst,
                                                isLastInGroup = isLast,
                                                showReadReceiptAvatar = isDirect && item.id == lastReadMineId,
                                                peerPhotoUrl = peerPhotoUrl,
                                                isGroup = !isDirect,
                                                outgoingBrush = outgoingBrush,
                                                incomingBg = ChatIncomingGray,
                                                currentUserId = currentUserId,
                                                playingVoiceId = playingVoiceId,
                                                voiceProgress = voiceProgress,
                                                translatedText = translations[item.id],
                                                isTranslating = translatingIds[item.id] == true,
                                                onLongClick = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    selectedMsg = item
                                                },
                                                onSwipeReply = {
                                                    replyDraft = MessageReplyDraft(item.id, item.senderName, messagePreviewText(item))
                                                },
                                                onReact = { emoji ->
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    burstMsgId = item.id
                                                    burstEmoji = emoji
                                                    burstToken++
                                                    onReact(item.id, item.reactions, emoji)
                                                },
                                                onOpenImage = { bmp ->
                                                    fullscreenItem = item
                                                    fullscreenBitmap = bmp
                                                },
                                                onOpenImageWithItem = { imgItem, bmp ->
                                                    fullscreenItem = imgItem
                                                    fullscreenBitmap = bmp
                                                },
                                                onJoinCallLog = { onJoinCallLog?.invoke(item) },
                                                onTranscribeVoice = onTranscribeVoice,
                                                onNotice = onNotice,
                                                fontScale = fontScale,
                                                onUpdateGame = { newJson -> onUpdateGameBody(item.id, newJson) },
                                                onJumpVoiceSec = { sec ->
                                                    val lastVoice = messages.lastOrNull { it.kind == "voice" && !it.deleted && it.mediaBase64.isNotBlank() }
                                                    if (lastVoice != null) {
                                                        VoiceNotePlayer.togglePlay(
                                                            context = context,
                                                            scope = scope,
                                                            messageId = lastVoice.id,
                                                            base64 = lastVoice.mediaBase64,
                                                            senderName = lastVoice.senderName,
                                                            durationSec = lastVoice.mediaDurationSec,
                                                            startAtSec = sec.toLong()
                                                        )
                                                    } else {
                                                        onNotice("لا توجد رسالة صوتية للانتقال إليها")
                                                    }
                                                },
                                                onQuickCopy = { label, value ->
                                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                    cm.setPrimaryClip(ClipData.newPlainText(label, value))
                                                    Toast.makeText(context, "تم نسخ $label", Toast.LENGTH_SHORT).show()
                                                },
                                                reactionBurstToken = if (burstMsgId == item.id) burstToken else 0,
                                                reactionBurstEmoji = if (burstMsgId == item.id) burstEmoji else ""
                                            )
                                        }
                                    }
                                }
                            }
                            if (peerIsTyping) {
                                item(key = "peer_typing") { TypingIndicatorBubble(displayTitle) }
                            }
                        }
                    }
                }

                // Floating circular scroll-to-bottom ↓ button with unread counter badge
                if (!isAtBottom) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 14.dp, bottom = 14.dp)
                    ) {
                        Surface(
                            onClick = {
                                scope.launch {
                                    listState.animateScrollToItem((entries.size).coerceAtLeast(0))
                                    unreadBelowCount = 0
                                }
                            },
                            shape = CircleShape,
                            color = Color(0xFF26262E),
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .size(48.dp)
                                .border(1.dp, Color(0xFF3E3E48), CircleShape)
                                .testTag("scroll_to_bottom_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = "النزول للأسفل", tint = Color.White, modifier = Modifier.size(22.dp))
                            }
                        }
                        if (unreadBelowCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .clip(CircleShape)
                                    .background(ChatTopIconBlue)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(unreadBelowCount.coerceAtMost(99).toString(), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // 5-second Undo Delete Banner
                androidx.compose.animation.AnimatedVisibility(
                    visible = undoDeleted != null,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp)
                ) {
                    undoDeleted?.let { (msgId, originalBody) ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFF26262E),
                            shadowElevation = 8.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("تم حذف الرسالة", color = Color.White, fontSize = 13.5.sp)
                                TextButton(
                                    onClick = {
                                        onRestoreMessage(msgId, originalBody)
                                        undoDeleted = null
                                    }
                                ) {
                                    Icon(Icons.Rounded.Undo, null, tint = ChatTopIconBlue, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("تراجع", color = ChatTopIconBlue, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            replyDraft?.let { ReplyComposerPreview(it) { replyDraft = null } }

            ChatComposerBar(
                draft = draft,
                isRecording = isRecording,
                recordingSec = recordingSec,
                isReadOnlyBroadcast = isBroadcastReadOnly,
                spoilerArmed = spoilerArmed,
                selectedEffect = selectedEffect,
                mentionSuggestions = mentionSuggestions,
                onSelectMention = { name ->
                    val atIdx = draft.lastIndexOf('@')
                    val prefix = if (atIdx >= 0) draft.substring(0, atIdx) else draft
                    val next = "$prefix@$name "
                    draft = next
                    onDraftChange(next)
                },
                onDraftChange = { next ->
                    draft = next
                    onDraftChange(next)
                    onSetTyping(next.isNotBlank())
                },
                onSendText = { sendTextAction(draft) },
                onLongPressSendSchedule = { showScheduleDialog = true },
                onSendThumbsUp = { big ->
                    if (big) {
                        onSend("👍", "sticker", replyDraft, null, null, "", false)
                    } else {
                        onSend("👍", "text", replyDraft, null, null, "", false)
                    }
                    playChatSound(context, isSend = true)
                    replyDraft = null
                },
                onOpenAttach = { showAttachSheet = true },
                onTakeCamera = { cameraPermLauncher.launch(Manifest.permission.CAMERA) },
                onPickGallery = { galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                onToggleRecord = {
                    if (isRecording) {
                        isRecording = false
                        val res = recorder.stopAndEncode()
                        res.onSuccess { payload ->
                            onSend("رسالة صوتية", "voice", replyDraft, payload, null, "", false)
                            playChatSound(context, isSend = true)
                            replyDraft = null
                        }.onFailure { err ->
                            onNotice(err.localizedMessage ?: "تعذر حفظ التسجيل")
                        }
                    } else {
                        if (VoiceAudioEngine.hasMicPermission(context)) {
                            if (recorder.start().isSuccess) isRecording = true else onNotice("تعذر بدء التسجيل")
                        } else {
                            micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                },
                onCancelRecord = {
                    isRecording = false
                    recorder.stopAndDiscard()
                },
                onOpenEmojiSheet = { showEmojiSheet = true },
                onClearEffect = { selectedEffect = "" },
                onClearSpoiler = { spoilerArmed = false },
                isRecordingPaused = isRecordingPaused,
                micAmplitude = micAmplitude,
                smartReplies = smartReplies,
                calculatorResult = calcResult,
                emojiShortcodeSuggestions = emojiShortcodes,
                onTogglePauseRecord = {
                    val pausedNow = recorder.togglePause()
                    isRecordingPaused = pausedNow
                },
                onPickSmartReply = { reply -> sendTextAction(reply) },
                onInsertCalcResult = { res ->
                    val next = "$draft$res "
                    draft = next
                    onDraftChange(next)
                },
                onPickEmojiShortcode = { code, emoji ->
                    val idx = draft.lastIndexOf(code)
                    val next = if (idx >= 0) draft.substring(0, idx) + emoji + " " else draft + emoji
                    draft = next
                    onDraftChange(next)
                }
            )
        }

        MessageEffectOverlay(
            effect = activeEffect,
            triggerId = activeEffectTrigger,
            onFinished = { activeEffect = "" }
        )

        // Messenger-style Blur Long-Press Overlay (no close button, dismiss on outside tap)
        selectedMsg?.let { msg ->
            val bmp = remember(msg.mediaBase64) {
                if (msg.kind == "image" && msg.mediaBase64.isNotBlank()) MajlisMediaHelper.decodeImageBitmap(msg.mediaBase64) else null
            }
            MessengerLongPressOverlay(
                item = msg,
                isMine = msg.senderId == currentUserId,
                canTranslate = onTranslateText != null && msg.kind == "text" && msg.body.isNotBlank(),
                canOcr = onExtractTextFromImage != null && bmp != null,
                outgoingBrush = outgoingBrush,
                onDismiss = { selectedMsg = null },
                onReact = { emoji ->
                    burstMsgId = msg.id
                    burstEmoji = emoji
                    burstToken++
                    onReact(msg.id, msg.reactions, emoji)
                },
                onReply = { replyDraft = MessageReplyDraft(msg.id, msg.senderName, messagePreviewText(msg)) },
                onPartialQuote = { partialQuoteTarget = msg },
                onBump = {
                    val bumpText = "🔔 أعاد تذكيرك: ${messagePreviewText(msg)}"
                    onSend(bumpText, "text", MessageReplyDraft(msg.id, msg.senderName, messagePreviewText(msg)), null, null, "", false)
                    playChatSound(context, isSend = true)
                },
                onCopy = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("msg", msg.body))
                    Toast.makeText(context, "تم نسخ النص", Toast.LENGTH_SHORT).show()
                },
                onForward = { forwardMsg = msg },
                onTranslate = {
                    val fn = onTranslateText ?: return@MessengerLongPressOverlay
                    translatingIds[msg.id] = true
                    scope.launch {
                        val res = fn(msg.body)
                        translatingIds[msg.id] = false
                        res.onSuccess { translations[msg.id] = it }
                            .onFailure { onNotice("تعذرت الترجمة") }
                    }
                },
                onOcr = { if (bmp != null) triggerOcr(bmp) },
                onPin = { onPinMessage(msg.id, messagePreviewText(msg), msg.senderName) },
                onRemindMe = { remindMsg = msg },
                onSaveToNotes = {
                    onSaveToNotes?.invoke(msg)
                    onNotice("تم الحفظ في الرسائل المحفوظة")
                },
                onEdit = { editingMsg = msg },
                onUnsend = {
                    undoDeleted = msg.id to msg.body
                    onUnsendMessage(msg.id)
                }
            )
        }
    }

    // Sheets & Dialogs
    if (showAttachSheet) {
        AttachMediaDialog(
            onDismiss = { showAttachSheet = false },
            onPickImage = { galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onTakeCamera = { cameraPermLauncher.launch(Manifest.permission.CAMERA) },
            onPickFile = { fileLauncher.launch(arrayOf("*/*")) },
            onShareLocation = {
                if (MajlisLocationHelper.hasLocationPermission(context)) {
                    MajlisLocationHelper.fetchCurrentLocation(context) { result ->
                        result.onSuccess { loc ->
                            onSend("موقع مباشر", "location", replyDraft, null, loc, "", false)
                            playChatSound(context, isSend = true)
                            replyDraft = null
                        }.onFailure { onNotice(it.localizedMessage ?: "تعذر جلب الموقع") }
                    }
                } else {
                    locPermLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                }
            },
            onOpenWatchTogether = if (isDirect) ({ showWatchDialog = true }) else null,
            onOpenPoll = { showPollDialog = true },
            onOpenEvent = { showEventDialog = true },
            onOpenWhiteboard = { showWhiteboardDialog = true },
            onOpenAlbum = { showAlbumDialog = true },
            onOpenSpinWheel = { showSpinWheelDialog = true },
            onOpenCountdown = { showCountdownDialog = true },
            onOpenTimeSlot = { showTimeSlotDialog = true },
            onOpenGame = { showGamePickerDialog = true },
            spoilerArmed = spoilerArmed,
            onToggleSpoiler = { spoilerArmed = !spoilerArmed }
        )
    }

    if (showEmojiSheet) {
        EmojiAndStickersSheet(
            onSelectEmoji = { e ->
                val next = draft + e
                draft = next
                onDraftChange(next)
            },
            onSendAnimatedSticker = { stickerEmoji ->
                onSend(stickerEmoji, "sticker", replyDraft, null, null, "", false)
                playChatSound(context, isSend = true)
                replyDraft = null
            },
            onOpenEffectsPicker = { showEffectPicker = true },
            onDismiss = { showEmojiSheet = false }
        )
    }

    if (showInfoSheet) {
        ChatInfoAndStatsSheet(
            title = displayTitle,
            isDirect = isDirect,
            isGroupOwner = isGroupOwner,
            isBroadcast = groupMajlis?.isBroadcast == true,
            disappearAfterSec = disappearAfterSec,
            stats = stats,
            onDismiss = { showInfoSheet = false },
            onOpenTheme = { showThemeDialog = true },
            onOpenNickname = if (isDirect) ({ showNicknameDialog = true }) else null,
            onOpenTimer = { showTimerDialog = true },
            onToggleVanishMode = { enabled -> onSetDisappearTimer(if (enabled) 10L else 0L) },
            onToggleBroadcast = onToggleBroadcast,
            onOpenAlbum = { showAlbumDialog = true },
            onOpenSummarize = {
                onSummarize(messages.takeLast(30).filterNot { it.deleted }.map { "${it.senderName}: ${messagePreviewText(it)}" })
            },
            onBlock = if (peerProfile != null && onBlockPeer != null) ({ onBlockPeer(peerProfile) }) else null,
            onReport = if (onReportPeer != null) ({ showReportDialog = true }) else null,
            messages = messages,
            onOpenImage = { bmp -> fullscreenItem = null; fullscreenBitmap = bmp }
        )
    }

    if (showPollDialog) {
        PollComposerDialog(
            onDismiss = { showPollDialog = false },
            onCreatePoll = { poll ->
                showPollDialog = false
                onSend(poll.encode(), "poll", null, null, null, "", false)
                playChatSound(context, isSend = true)
            }
        )
    }

    if (showEventDialog) {
        EventComposerDialog(
            onDismiss = { showEventDialog = false },
            onCreateEvent = { ev ->
                showEventDialog = false
                onSend(ev.encode(), "event", null, null, null, "", false)
                playChatSound(context, isSend = true)
            }
        )
    }

    if (showWhiteboardDialog) {
        SharedWhiteboardDialog(
            observeBoard = observeWhiteboard,
            onSaveBoard = onSaveWhiteboard,
            onDismiss = { showWhiteboardDialog = false }
        )
    }

    if (showAlbumDialog) {
        SharedAlbumDialog(
            messages = messages,
            onOpenImage = { fullscreenBitmap = it },
            onDismiss = { showAlbumDialog = false }
        )
    }

    if (showSpinWheelDialog) {
        SpinWheelDialog(
            defaultOptions = if (isDirect) listOf(displayTitle, "أنا") else groupPeerNames + "أنا",
            onDismiss = { showSpinWheelDialog = false },
            onSendWinner = { winnerText ->
                showSpinWheelDialog = false
                onSend(winnerText, "text", null, null, null, "confetti", false)
                playChatSound(context, isSend = true)
            }
        )
    }

    if (showScheduleDialog) {
        val scheduledBody = draft.trim()
        ScheduleMessageDialog(
            onSchedule = { delayMs, label ->
                if (scheduledBody.isNotBlank()) {
                    draft = ""
                    onDraftChange("")
                    onNotice("تمت جدولة الرسالة للإرسال $label")
                    scope.launch {
                        delay(delayMs)
                        onSend(scheduledBody, "text", null, null, null, "", false)
                        playChatSound(context, isSend = true)
                    }
                }
            },
            onDismiss = { showScheduleDialog = false }
        )
    }

    forwardMsg?.let { msg ->
        ForwardMessageDialog(
            profiles = allProfiles,
            currentUserId = currentUserId,
            onForwardToUser = { user ->
                onForwardToUser?.invoke(user, msg)
                onNotice("تم توجيه الرسالة إلى ${user.displayName}")
            },
            onForwardToSaved = {
                onSaveToNotes?.invoke(msg)
                onNotice("تم الحفظ في الرسائل المحفوظة")
            },
            onDismiss = { forwardMsg = null }
        )
    }

    remindMsg?.let { msg ->
        RemindMeDialog(
            context = context,
            title = displayTitle,
            body = messagePreviewText(msg),
            openChatUid = peerProfile?.userId.orEmpty(),
            onScheduled = onNotice,
            onDismiss = { remindMsg = null }
        )
    }

    editingMsg?.let { msg ->
        var editText by remember(msg.id) { mutableStateOf(msg.body) }
        AlertDialog(
            onDismissRequest = { editingMsg = null },
            containerColor = Color(0xFF1C1C1E),
            title = { Text("تعديل الرسالة", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = editText,
                    onValueChange = { if (it.length <= 1500) editText = it },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            dismissButton = { TextButton(onClick = { editingMsg = null }) { Text("إلغاء", color = ChatMutedText) } },
            confirmButton = {
                Button(
                    onClick = {
                        onEditMessage(msg.id, editText.trim())
                        editingMsg = null
                    },
                    enabled = editText.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = ChatTopIconBlue)
                ) { Text("حفظ", fontWeight = FontWeight.Bold) }
            }
        )
    }

    if (showTimerDialog) {
        AlertDialog(
            onDismissRequest = { showTimerDialog = false },
            containerColor = Color(0xFF1C1C1E),
            title = { Text("مؤقت الرسائل المختفية", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DisappearOptions.options.forEach { (sec, label) ->
                        Surface(
                            onClick = { onSetDisappearTimer(sec); showTimerDialog = false },
                            shape = RoundedCornerShape(14.dp),
                            color = if (disappearAfterSec == sec) ChatTopIconBlue else Color(0xFF28282E),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.padding(horizontal = 14.dp)) {
                                Text(label, color = Color.White, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showTimerDialog = false }) { Text("إغلاق", color = ChatTopIconBlue) } }
        )
    }

    if (showReportDialog && onReportPeer != null) {
        var details by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            containerColor = Color(0xFF1C1C1E),
            title = { Text("الإبلاغ عن المحادثة", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    placeholder = { Text("اذكر سبب الإبلاغ...", color = ChatMutedText) },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            dismissButton = { TextButton(onClick = { showReportDialog = false }) { Text("إلغاء", color = ChatMutedText) } },
            confirmButton = {
                Button(
                    onClick = { onReportPeer("سلوك غير لائق", details.trim()); showReportDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralDestructive)
                ) { Text("إرسال البلاغ") }
            }
        )
    }

    if (showEffectPicker) {
        EffectPickerDialog(
            selectedEffect = selectedEffect,
            onDismiss = { showEffectPicker = false },
            onSelect = { selectedEffect = it; showEffectPicker = false }
        )
    }

    if (showThemeDialog) {
        ChatThemeDialog(
            currentKey = chatThemeKey,
            onDismiss = { showThemeDialog = false },
            onSelect = { onSelectChatTheme(it); showThemeDialog = false }
        )
    }

    if (showNicknameDialog) {
        NicknameDialog(
            peerName = title,
            currentNickname = nickname,
            onDismiss = { showNicknameDialog = false },
            onSave = { onSaveNickname(it); showNicknameDialog = false }
        )
    }

    if (showWatchDialog) {
        WatchTogetherDialog(
            peerName = displayTitle,
            thread = directThread,
            onDismiss = { showWatchDialog = false },
            onUpdateWatchState = onUpdateWatchState
        )
    }

    if (showOcrDialog) {
        OcrResultDialog(
            isLoading = ocrLoading,
            text = ocrText,
            error = ocrError,
            onDismiss = { showOcrDialog = false }
        )
    }

    fullscreenBitmap?.let { bmp ->
        val viewItem = fullscreenItem
        FullscreenImageViewerDialog(
            bitmap = bmp,
            onDismiss = {
                if (viewItem != null && viewItem.mediaName == "VIEW_ONCE" && !viewItem.reactions.values.contains("opened")) {
                    onReact(viewItem.id, viewItem.reactions, "opened")
                }
                fullscreenBitmap = null
                fullscreenItem = null
            },
            onExtractText = if (onExtractTextFromImage != null) ({ triggerOcr(it) }) else null,
            onForward = if (viewItem != null && viewItem.mediaName != "VIEW_ONCE") ({ forwardMsg = viewItem }) else null,
            onReply = if (viewItem != null) ({
                replyDraft = MessageReplyDraft(viewItem.id, viewItem.senderName, messagePreviewText(viewItem))
            }) else null
        )
    }

    pendingEditBitmap?.let { bmp ->
        ImageSendEditorDialog(
            initialBitmap = bmp,
            onSend = { edited, caption, hd, viewOnce ->
                pendingEditBitmap = null
                scope.launch {
                    val res = MajlisMediaHelper.encodeBitmapPayload(
                        context = context,
                        bitmap = edited,
                        name = if (viewOnce) "VIEW_ONCE" else "photo.jpg",
                        dataSaverEnabled = dataSaverMode,
                        hd = hd
                    )
                    res.onSuccess { payload ->
                        val bodyText = if (caption.isNotBlank()) caption.trim() else if (viewOnce) "صورة لمرة واحدة" else "صورة"
                        onSend(bodyText, "image", replyDraft, payload, null, "", spoilerArmed)
                        playChatSound(context, isSend = true)
                        replyDraft = null
                        spoilerArmed = false
                    }.onFailure { err ->
                        onNotice(err.localizedMessage ?: "تعذر تجهيز الصورة")
                    }
                }
            },
            onDismiss = { pendingEditBitmap = null }
        )
    }

    if (showCountdownDialog) {
        CountdownComposerDialog(
            onDismiss = { showCountdownDialog = false },
            onCreate = { cd ->
                showCountdownDialog = false
                onSend(cd.encode(), "countdown", null, null, null, "", false)
                playChatSound(context, isSend = true)
            }
        )
    }

    if (showTimeSlotDialog) {
        TimeSlotComposerDialog(
            onDismiss = { showTimeSlotDialog = false },
            onCreatePoll = { poll ->
                showTimeSlotDialog = false
                val encoded = (listOf(poll.question) + poll.options).joinToString("\n")
                onSend(encoded, "timeslot", null, null, null, "", false)
                playChatSound(context, isSend = true)
            }
        )
    }

    if (showGamePickerDialog) {
        GamePickerDialog(
            currentUserId = currentUserId,
            onDismiss = { showGamePickerDialog = false },
            onStartGame = { gm ->
                showGamePickerDialog = false
                onSend(gm.encode(), "game", null, null, null, "", false)
                playChatSound(context, isSend = true)
            }
        )
    }

    partialQuoteTarget?.let { target ->
        PartialQuoteDialog(
            originalText = target.body,
            onQuote = { snippet ->
                replyDraft = MessageReplyDraft(target.id, target.senderName, snippet)
            },
            onDismiss = { partialQuoteTarget = null }
        )
    }

    if (showSharedNoteDialog) {
        var noteText by remember(sharedNote) { mutableStateOf(sharedNote) }
        AlertDialog(
            onDismissRequest = { showSharedNoteDialog = false },
            containerColor = Color(0xFF1C1C22),
            title = { Text("ملاحظة المحادثة المشتركة", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { if (it.length <= 160) noteText = it },
                    placeholder = { Text("اكتب ملاحظة أو قرار مهم...", color = ChatMutedText) },
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            dismissButton = { TextButton(onClick = { showSharedNoteDialog = false }) { Text("إلغاء", color = ChatMutedText) } },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateSharedNote(noteText.trim())
                        showSharedNoteDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ChatTopIconBlue)
                ) { Text("حفظ", fontWeight = FontWeight.Bold) }
            }
        )
    }

    if (!isDirect && groupMajlis != null && !groupRulesAccepted) {
        GroupRulesWelcomeDialog(
            groupName = displayTitle,
            description = groupMajlis.description,
            onAccept = onAcceptGroupRules
        )
    }

    if (showGroupAddDialog && onGroupAddMember != null) {
        SearchAndInviteFriendDialog(
            title = "إضافة عضو للمجموعة",
            currentUserId = currentUserId,
            allProfiles = allProfiles,
            excludedUids = groupMemberUids.toSet(),
            singleSelectMode = true,
            onDismiss = { showGroupAddDialog = false },
            onSinglePick = { p -> onGroupAddMember(p); showGroupAddDialog = false }
        )
    }

    if (showDirectInviteDialog && onDirectInviteToGroup != null) {
        SearchAndInviteFriendDialog(
            title = "تحويل إلى مجموعة",
            currentUserId = currentUserId,
            allProfiles = allProfiles,
            excludedUids = setOfNotNull(peerProfile?.userId),
            singleSelectMode = true,
            onDismiss = { showDirectInviteDialog = false },
            onSinglePick = { p -> onDirectInviteToGroup(p); showDirectInviteDialog = false }
        )
    }

    if (showGroupRenameDialog && onGroupRename != null) {
        var newName by remember { mutableStateOf(displayTitle) }
        AlertDialog(
            onDismissRequest = { showGroupRenameDialog = false },
            containerColor = Color(0xFF1C1C1E),
            title = { Text("تغيير اسم المجموعة", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { if (it.length <= 40) newName = it },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            dismissButton = { TextButton(onClick = { showGroupRenameDialog = false }) { Text("إلغاء", color = ChatMutedText) } },
            confirmButton = {
                Button(
                    onClick = { onGroupRename(newName.trim()); showGroupRenameDialog = false },
                    enabled = newName.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = ChatTopIconBlue)
                ) { Text("حفظ") }
            }
        )
    }

    if (showGroupMembersDialog && groupMajlis != null) {
        GroupAdminMembersDialog(
            majlis = groupMajlis,
            currentUserId = currentUserId,
            allProfiles = allProfiles,
            onDismiss = { showGroupMembersDialog = false },
            onAddMember = { onGroupAddMember?.invoke(it) },
            onRemoveMember = { onGroupRemoveMember?.invoke(it) },
            onToggleAdmin = { uid, make -> onGroupToggleAdmin?.invoke(uid, make) }
        )
    }
}
